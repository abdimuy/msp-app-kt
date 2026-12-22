package com.example.msp_app.feature.garantias.domain

import com.example.msp_app.feature.garantias.domain.model.EstadoDeComando
import com.example.msp_app.feature.garantias.domain.model.OperacionDeGarantia
import com.example.msp_app.feature.garantias.ui.GarantiasFixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Qué se reintenta y qué sólo se descarta.
 *
 * La regla nueva: un rechazo del servidor (4xx de negocio) **no** se reintenta
 * —los mismos bytes con la misma clave darían el mismo rechazo para siempre—;
 * se descarta, y con él lo que quedó detenido detrás. Lo detenido sin rechazo
 * (intentos agotados) sí se reintenta.
 */
class SalidaDeComandosTest {

    private fun comando(
        id: Long,
        operacion: OperacionDeGarantia,
        estado: EstadoDeComando,
        articuloRef: String? = null
    ) = GarantiasFixtures.comando(
        id = id,
        operacion = operacion,
        estado = estado,
        articuloRef = articuloRef
    )

    @Test
    fun `un rechazado nunca es reintentable`() {
        val comandos = listOf(
            comando(1, OperacionDeGarantia.ENTREGAR, EstadoDeComando.RECHAZADO)
        )

        assertTrue(SalidaDeComandos.reintentables(comandos).isEmpty())
        assertEquals(listOf(1L), SalidaDeComandos.descartables(comandos).map { it.id })
    }

    @Test
    fun `lo detenido detras de un abrir rechazado se descarta con el`() {
        val comandos = listOf(
            comando(1, OperacionDeGarantia.ABRIR_FOLIO, EstadoDeComando.RECHAZADO),
            comando(2, OperacionDeGarantia.AGREGAR_ARTICULO, EstadoDeComando.DETENIDO, "a"),
            comando(3, OperacionDeGarantia.AVANZAR_ARTICULO, EstadoDeComando.DETENIDO, "a")
        )

        assertEquals(listOf(1L, 2L, 3L), SalidaDeComandos.descartables(comandos).map { it.id })
        assertTrue(SalidaDeComandos.reintentables(comandos).isEmpty())
    }

    @Test
    fun `un articulo rechazado arrastra solo lo de su articulo`() {
        val comandos = listOf(
            comando(1, OperacionDeGarantia.AGREGAR_ARTICULO, EstadoDeComando.RECHAZADO, "a"),
            comando(2, OperacionDeGarantia.AVANZAR_ARTICULO, EstadoDeComando.DETENIDO, "a"),
            comando(3, OperacionDeGarantia.AVANZAR_ARTICULO, EstadoDeComando.DETENIDO, "b"),
            comando(4, OperacionDeGarantia.ENTREGAR, EstadoDeComando.PENDIENTE)
        )

        assertEquals(listOf(1L, 2L), SalidaDeComandos.descartables(comandos).map { it.id })
        assertEquals(listOf(3L), SalidaDeComandos.reintentables(comandos).map { it.id })
    }

    @Test
    fun `lo detenido por intentos agotados se reintenta`() {
        val comandos = listOf(
            comando(1, OperacionDeGarantia.ABRIR_FOLIO, EstadoDeComando.ENVIADO),
            comando(2, OperacionDeGarantia.ENTREGAR, EstadoDeComando.DETENIDO)
        )

        assertTrue(SalidaDeComandos.descartables(comandos).isEmpty())
        assertEquals(listOf(2L), SalidaDeComandos.reintentables(comandos).map { it.id })
    }

    @Test
    fun `un rechazo posterior no arrastra a un detenido anterior`() {
        val comandos = listOf(
            comando(1, OperacionDeGarantia.AVANZAR_ARTICULO, EstadoDeComando.DETENIDO, "a"),
            comando(2, OperacionDeGarantia.AVANZAR_ARTICULO, EstadoDeComando.RECHAZADO, "a")
        )

        assertEquals(listOf(2L), SalidaDeComandos.descartables(comandos).map { it.id })
        assertEquals(listOf(1L), SalidaDeComandos.reintentables(comandos).map { it.id })
    }

    @Test
    fun `una recoleccion capturada despues del rechazo y detenida por la cola se reintenta`() {
        val comandos = listOf(
            comando(3, OperacionDeGarantia.AVANZAR_ARTICULO, EstadoDeComando.RECHAZADO, "a"),
            comando(4, OperacionDeGarantia.AVANZAR_ARTICULO, EstadoDeComando.DETENIDO, "b")
                .copy(ultimoError = SalidaDeComandos.MOTIVO_INTENTOS_AGOTADOS),
            comando(5, OperacionDeGarantia.AVANZAR_ARTICULO, EstadoDeComando.DETENIDO, "a")
                .copy(ultimoError = "Artículo rechazado"),
            comando(6, OperacionDeGarantia.AVANZAR_ARTICULO, EstadoDeComando.DETENIDO, "a")
                .copy(ultimoError = SalidaDeComandos.MOTIVO_DETRAS_DE_UN_DETENIDO),
            comando(7, OperacionDeGarantia.AVANZAR_ARTICULO, EstadoDeComando.DETENIDO, "a")
                .copy(ultimoError = SalidaDeComandos.MOTIVO_INTENTOS_AGOTADOS)
        )

        // El 5 sí quedó detrás del rechazo; el 6 y el 7 llegaron después.
        assertEquals(listOf(3L, 5L), SalidaDeComandos.descartables(comandos).map { it.id })
        assertEquals(listOf(4L, 6L, 7L), SalidaDeComandos.reintentables(comandos).map { it.id })
    }
}
