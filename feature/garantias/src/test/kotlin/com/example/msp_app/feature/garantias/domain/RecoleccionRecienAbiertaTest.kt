package com.example.msp_app.feature.garantias.domain

import com.example.msp_app.feature.garantias.domain.model.ComandoDeGarantia
import com.example.msp_app.feature.garantias.domain.model.EstadoDeComando
import com.example.msp_app.feature.garantias.domain.model.EstadoLocalDeFolio
import com.example.msp_app.feature.garantias.domain.model.OperacionDeGarantia
import com.example.msp_app.feature.garantias.domain.model.OrigenDeFolio
import com.example.msp_app.feature.garantias.ui.GarantiasFixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * "Recolectar" sin la lista del servidor se admite sólo en el estado exacto
 * que el contrato garantiza: folio de cliente recién abierto, artículo que el
 * servidor todavía no recibió, sin otro avance ni envíos trabados. Cada prueba
 * quita una condición y espera `null`.
 */
class RecoleccionRecienAbiertaTest {

    private val folioDeCliente = GarantiasFixtures.folio(origen = OrigenDeFolio.CLIENTE)

    private val recienAbierto: List<ComandoDeGarantia> = listOf(
        GarantiasFixtures.comando(id = 1, operacion = OperacionDeGarantia.ABRIR_FOLIO),
        GarantiasFixtures.comando(
            id = 2,
            articuloRef = ARTICULO,
            operacion = OperacionDeGarantia.AGREGAR_ARTICULO
        )
    )

    @Test
    fun `folio de cliente recien abierto admite recolectar a recolectado`() {
        val accion = RecoleccionRecienAbierta.accionPara(
            folioDeCliente,
            recienAbierto,
            ARTICULO,
            null
        )

        assertEquals(RecoleccionRecienAbierta.ACCION, accion)
        assertEquals("avanzar_articulo", accion?.accion)
        assertEquals("recolectado", accion?.etapaDestino)
    }

    @Test
    fun `folio de piso no`() {
        val piso = folioDeCliente.copy(origen = OrigenDeFolio.PISO)

        assertNull(RecoleccionRecienAbierta.accionPara(piso, recienAbierto, ARTICULO, null))
    }

    @Test
    fun `folio rechazado no`() {
        val rechazado = folioDeCliente.copy(estadoLocal = EstadoLocalDeFolio.RECHAZADO)

        assertNull(RecoleccionRecienAbierta.accionPara(rechazado, recienAbierto, ARTICULO, null))
    }

    @Test
    fun `un articulo que el servidor ya recibio espera la lista del servidor`() {
        val enviado = recienAbierto.map {
            if (it.operacion == OperacionDeGarantia.AGREGAR_ARTICULO) {
                it.copy(estado = EstadoDeComando.ENVIADO)
            } else {
                it
            }
        }

        assertNull(RecoleccionRecienAbierta.accionPara(folioDeCliente, enviado, ARTICULO, null))
    }

    @Test
    fun `con un avance del articulo ya en la cola no`() {
        val conAvance = recienAbierto + GarantiasFixtures.comando(id = 3, articuloRef = ARTICULO)

        assertNull(RecoleccionRecienAbierta.accionPara(folioDeCliente, conAvance, ARTICULO, null))
    }

    @Test
    fun `un avance detenido detras de un rechazo no cuenta como en cola`() {
        val rechazado = GarantiasFixtures.comando(
            id = 1,
            estado = EstadoDeComando.RECHAZADO,
            articuloRef = ARTICULO
        )
        val detenido = GarantiasFixtures.comando(
            id = 2,
            estado = EstadoDeComando.DETENIDO,
            articuloRef = ARTICULO,
            ultimoError = "Artículo rechazado"
        )
        val esperaReintentar = detenido.copy(
            ultimoError = SalidaDeComandos.MOTIVO_INTENTOS_AGOTADOS
        )

        assertFalse(RecoleccionRecienAbierta.hayAvanceEnCola(listOf(rechazado, detenido), ARTICULO))
        assertTrue(
            RecoleccionRecienAbierta.hayAvanceEnCola(listOf(rechazado, esperaReintentar), ARTICULO)
        )
        assertTrue(
            RecoleccionRecienAbierta.hayAvanceEnCola(
                listOf(detenido.copy(id = 3, estado = EstadoDeComando.PENDIENTE)),
                ARTICULO
            )
        )
    }

    @Test
    fun `con un envio detenido o rechazado en el folio no`() {
        listOf(EstadoDeComando.DETENIDO, EstadoDeComando.RECHAZADO).forEach { estado ->
            val trabado = listOf(recienAbierto[0].copy(estado = estado), recienAbierto[1])

            assertNull(
                estado.name,
                RecoleccionRecienAbierta.accionPara(folioDeCliente, trabado, ARTICULO, null)
            )
        }
    }

    @Test
    fun `si el servidor dice que el folio ya no esta abierto ni en proceso no`() {
        assertEquals(
            RecoleccionRecienAbierta.ACCION,
            RecoleccionRecienAbierta.accionPara(
                folioDeCliente,
                recienAbierto,
                ARTICULO,
                "en_proceso"
            )
        )
        assertNull(
            RecoleccionRecienAbierta.accionPara(
                folioDeCliente,
                recienAbierto,
                ARTICULO,
                "cancelado"
            )
        )
    }

    private companion object {
        const val ARTICULO = "articulo-local-1"
    }
}
