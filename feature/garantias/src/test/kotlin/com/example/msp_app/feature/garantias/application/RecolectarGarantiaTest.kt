package com.example.msp_app.feature.garantias.application

import com.example.msp_app.core.testing.time.FakeClock
import com.example.msp_app.feature.garantias.domain.model.ComandoDeGarantia
import com.example.msp_app.feature.garantias.domain.model.EstadoDeComando
import com.example.msp_app.feature.garantias.domain.model.EstadoLocalDeFolio
import com.example.msp_app.feature.garantias.domain.model.FotoDeCaptura
import com.example.msp_app.feature.garantias.domain.model.OperacionDeGarantia
import com.example.msp_app.feature.garantias.domain.model.RecoleccionDeGarantia
import com.example.msp_app.feature.garantias.domain.model.RutasDeGarantia
import com.example.msp_app.feature.garantias.ui.ClavesFalsas
import com.example.msp_app.feature.garantias.ui.ColaFalsa
import com.example.msp_app.feature.garantias.ui.CuerposFalsos
import com.example.msp_app.feature.garantias.ui.EncoladoFalso
import com.example.msp_app.feature.garantias.ui.FoliosFalsos
import com.example.msp_app.feature.garantias.ui.GarantiasFixtures
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Recolectar encola **un** `avanzar_articulo` y nada más.
 *
 * ## Qué protege
 *
 * Sobre un folio de cliente `abierto` con el artículo `registrado`, el servidor
 * hace `iniciar_proceso` + `pendiente_recoleccion` + `recolectado` en una sola
 * transacción ("Recolectar en domicilio" del contrato). Si el teléfono encolara
 * además `iniciar-proceso`, mandaría un comando de más que puede fallar y
 * detener el folio con el avance detrás. Las pruebas cuidan que ni la primera
 * recolección ni una con un `iniciar-proceso` viejo en la cola encolen otro.
 */
class RecolectarGarantiaTest {

    @Test
    fun `la primera recoleccion encola solo el avance a recolectado`() = runTest {
        val mundo = Mundo()

        val resultado = mundo.recolectar.ejecutar(recoleccion())

        assertEquals(ResultadoDeCaptura.Encolado(FOLIO), resultado)
        val avance = mundo.cola.encolados.single()
        assertEquals(OperacionDeGarantia.AVANZAR_ARTICULO, avance.operacion)
        assertEquals(RutasDeGarantia.AVANZAR_ARTICULO, avance.ruta)
        assertEquals(ARTICULO, avance.articuloRef)
        assertEquals("""{"etapa":"recolectado"}""", avance.cuerpo)
        assertTrue(
            mundo.cola.encolados.none { it.operacion == OperacionDeGarantia.INICIAR_PROCESO }
        )
    }

    @Test
    fun `recolectar justo despues de abrir sin senal encola solo el avance detras del alta`() =
        runTest {
            val mundo = Mundo(
                comandos = listOf(
                    GarantiasFixtures.comando(
                        id = 1,
                        folioRef = FOLIO,
                        operacion = OperacionDeGarantia.ABRIR_FOLIO
                    ),
                    GarantiasFixtures.comando(
                        id = 2,
                        folioRef = FOLIO,
                        articuloRef = ARTICULO,
                        operacion = OperacionDeGarantia.AGREGAR_ARTICULO
                    )
                ),
                estadoLocal = EstadoLocalDeFolio.PENDIENTE_ENVIO
            )

            mundo.recolectar.ejecutar(recoleccion())

            assertEquals(
                listOf(OperacionDeGarantia.AVANZAR_ARTICULO),
                mundo.cola.encolados.map { it.operacion }
            )
        }

    @Test
    fun `un iniciar-proceso viejo en la cola no hace encolar otro`() = runTest {
        val mundo = Mundo(
            comandos = listOf(
                GarantiasFixtures.comando(id = 1).copy(
                    operacion = OperacionDeGarantia.INICIAR_PROCESO,
                    ruta = RutasDeGarantia.INICIAR_PROCESO,
                    estado = EstadoDeComando.PENDIENTE
                )
            )
        )

        mundo.recolectar.ejecutar(recoleccion())

        assertEquals(
            listOf(OperacionDeGarantia.AVANZAR_ARTICULO),
            mundo.cola.encolados.map { it.operacion }
        )
    }

    @Test
    fun `con un avance pendiente del mismo articulo no encola un segundo`() = runTest {
        val mundo = Mundo(
            comandos = listOf(
                GarantiasFixtures.comando(id = 1, folioRef = FOLIO, articuloRef = ARTICULO)
            )
        )

        val resultado = mundo.recolectar.ejecutar(recoleccion())

        assertEquals(ResultadoDeCaptura.Encolado(FOLIO), resultado)
        assertTrue(mundo.cola.encolados.isEmpty())
    }

    @Test
    fun `con un avance detenido del mismo articulo se bloquea y no encola otro`() = runTest {
        val mundo = Mundo(
            comandos = listOf(
                GarantiasFixtures.comando(
                    id = 1,
                    folioRef = FOLIO,
                    articuloRef = ARTICULO,
                    estado = EstadoDeComando.DETENIDO
                )
            )
        )

        val resultado = mundo.recolectar.ejecutar(recoleccion())

        assertEquals(ResultadoDeCaptura.Bloqueado(FalloDeCaptura.AVANCE_YA_EN_COLA), resultado)
        assertTrue(mundo.cola.encolados.isEmpty())
    }

    @Test
    fun `un avance detenido detras de un rechazo no bloquea recolectar otra vez`() = runTest {
        val mundo = Mundo(
            comandos = listOf(
                GarantiasFixtures.comando(
                    id = 1,
                    folioRef = FOLIO,
                    articuloRef = ARTICULO,
                    estado = EstadoDeComando.RECHAZADO
                ),
                GarantiasFixtures.comando(
                    id = 2,
                    folioRef = FOLIO,
                    articuloRef = ARTICULO,
                    estado = EstadoDeComando.DETENIDO,
                    ultimoError = "Artículo rechazado"
                )
            )
        )

        val resultado = mundo.recolectar.ejecutar(recoleccion())

        assertEquals(ResultadoDeCaptura.Encolado(FOLIO), resultado)
        assertEquals(1, mundo.cola.encolados.size)
    }

    @Test
    fun `un avance ya enviado del mismo articulo no impide recolectar`() = runTest {
        val mundo = Mundo(
            comandos = listOf(
                GarantiasFixtures.comando(
                    id = 1,
                    folioRef = FOLIO,
                    articuloRef = ARTICULO,
                    estado = EstadoDeComando.ENVIADO
                )
            )
        )

        mundo.recolectar.ejecutar(recoleccion())

        assertEquals(
            listOf(OperacionDeGarantia.AVANZAR_ARTICULO),
            mundo.cola.encolados.map { it.operacion }
        )
    }

    private fun recoleccion(): RecoleccionDeGarantia = RecoleccionDeGarantia(
        ubicacion = GarantiasFixtures.UBICACION,
        folioRef = FOLIO,
        articuloRef = ARTICULO,
        etapaDestino = "recolectado",
        fotos = listOf(FotoDeCaptura("foto-1", "fotos/foto-1.jpg", "image/jpeg"))
    )

    private class Mundo(
        comandos: List<ComandoDeGarantia> = emptyList(),
        estadoLocal: EstadoLocalDeFolio = EstadoLocalDeFolio.ABIERTO
    ) {
        val cola = ColaFalsa(comandos.toMutableList())
        private val folios = FoliosFalsos(
            mutableListOf(GarantiasFixtures.folio(estadoLocal = estadoLocal))
        )
        val recolectar = RecolectarGarantia(
            folios = folios,
            cola = cola,
            cuerpos = CuerposFalsos(),
            claves = ClavesFalsas(),
            encolado = EncoladoFalso(),
            reloj = FakeClock(GarantiasFixtures.AHORA)
        )
    }

    private companion object {
        const val FOLIO = "folio-local-1"
        const val ARTICULO = "articulo-local-1"
    }

    @Test
    fun `sin ubicacion la recoleccion no se encola`() = runTest {
        val mundo = Mundo()

        val resultado = mundo.recolectar.ejecutar(recoleccion().copy(ubicacion = null))

        assertEquals(ResultadoDeCaptura.Bloqueado(FalloDeCaptura.SIN_UBICACION), resultado)
        assertTrue(mundo.cola.encolados.isEmpty())
    }
}
