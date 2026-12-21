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
 * La primera recolección de un folio inicia el proceso antes de avanzar.
 *
 * ## Qué protege
 *
 * El servidor rechaza `avanzar` mientras el folio siga `abierto` (D4). Si el
 * teléfono no encola `iniciar-proceso` antes del avance, la primera
 * recolección queda con 422 para siempre. La prueba también cuida el otro
 * extremo: una recolección nueva de un folio ya iniciado **no** vuelve a mandar
 * `iniciar-proceso`.
 */
class RecolectarGarantiaTest {

    @Test
    fun `la primera recoleccion inicia el proceso antes del avance`() = runTest {
        val mundo = Mundo()

        val resultado = mundo.recolectar.ejecutar(recoleccion())

        assertEquals(ResultadoDeCaptura.Encolado(FOLIO), resultado)
        assertEquals(
            listOf(OperacionDeGarantia.INICIAR_PROCESO, OperacionDeGarantia.AVANZAR_ARTICULO),
            mundo.cola.encolados.map { it.operacion }
        )
        val inicio = mundo.cola.encolados[0]
        val avance = mundo.cola.encolados[1]
        assertEquals(RutasDeGarantia.INICIAR_PROCESO, inicio.ruta)
        assertEquals(RutasDeGarantia.AVANZAR_ARTICULO, avance.ruta)
        assertEquals(FOLIO, inicio.folioRef)
        // Cada comando lleva su propia clave: compartirla haría que el
        // servidor respondiera `warranty_idempotency_key_mismatch`.
        assertTrue(inicio.clave != avance.clave)
        assertEquals(listOf("clave-1", "clave-2"), mundo.cola.encolados.map { it.clave })
    }

    @Test
    fun `una segunda recoleccion no vuelve a iniciar el proceso`() = runTest {
        val mundo = Mundo(
            comandos = listOf(
                GarantiasFixtures.comando(id = 1).copy(
                    operacion = OperacionDeGarantia.INICIAR_PROCESO,
                    ruta = RutasDeGarantia.INICIAR_PROCESO,
                    estado = EstadoDeComando.ENVIADO
                ),
                GarantiasFixtures.comando(id = 2)
            )
        )

        mundo.recolectar.ejecutar(recoleccion())

        assertEquals(
            listOf(OperacionDeGarantia.AVANZAR_ARTICULO),
            mundo.cola.encolados.map { it.operacion }
        )
    }

    @Test
    fun `un folio con recoleccion previa no vuelve a iniciar el proceso`() = runTest {
        val mundo = Mundo(comandos = listOf(GarantiasFixtures.comando(id = 1)))

        mundo.recolectar.ejecutar(recoleccion())

        assertEquals(
            listOf(OperacionDeGarantia.AVANZAR_ARTICULO),
            mundo.cola.encolados.map { it.operacion }
        )
    }

    @Test
    fun `un folio con inicio en proceso sin avance no vuelve a iniciar el proceso`() = runTest {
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
    fun `un folio ya en_proceso en el ultimo detalle conocido no encola iniciar-proceso`() =
        runTest {
            val mundo = Mundo()

            mundo.recolectar.ejecutar(recoleccion().copy(estadoDelFolio = "en_proceso"))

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
        folioRef = FOLIO,
        articuloRef = ARTICULO,
        etapaDestino = "recolectado",
        fotos = listOf(FotoDeCaptura("foto-1", "fotos/foto-1.jpg", "image/jpeg"))
    )

    private class Mundo(comandos: List<ComandoDeGarantia> = emptyList()) {
        val cola = ColaFalsa(comandos.toMutableList())
        private val folios = FoliosFalsos(
            mutableListOf(
                GarantiasFixtures.folio(estadoLocal = EstadoLocalDeFolio.ABIERTO)
            )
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
}
