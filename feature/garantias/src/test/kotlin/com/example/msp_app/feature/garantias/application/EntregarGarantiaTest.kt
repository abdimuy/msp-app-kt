package com.example.msp_app.feature.garantias.application

import com.example.msp_app.core.testing.time.FakeClock
import com.example.msp_app.feature.garantias.domain.model.ComandoDeGarantia
import com.example.msp_app.feature.garantias.domain.model.EstadoDeComando
import com.example.msp_app.feature.garantias.domain.model.EstadoLocalDeFolio
import com.example.msp_app.feature.garantias.domain.model.OperacionDeGarantia
import com.example.msp_app.feature.garantias.domain.model.OrigenDeFolio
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
 * La entrega del folio y su última puerta: **una sola entrega en la cola**.
 *
 * Cada entrega nace con su propia clave de idempotencia; una segunda encolada
 * mientras la primera no salió viajaría con otra clave y el servidor no podría
 * reconocerla como la misma entrega. La pantalla también lo evita, pero el caso
 * de uso no puede depender de eso.
 */
class EntregarGarantiaTest {

    private class Mundo(
        val caso: EntregarGarantia,
        val cola: ColaFalsa,
        val encolado: EncoladoFalso
    )

    private fun mundo(
        comandos: List<ComandoDeGarantia> = emptyList(),
        origen: OrigenDeFolio = OrigenDeFolio.CLIENTE
    ): Mundo {
        val cola = ColaFalsa(comandos.toMutableList())
        val encolado = EncoladoFalso()
        val caso = EntregarGarantia(
            folios = FoliosFalsos(
                mutableListOf(
                    GarantiasFixtures.folio(
                        folioId = "folio-servidor-1",
                        origen = origen,
                        estadoLocal = EstadoLocalDeFolio.ABIERTO
                    )
                )
            ),
            cola = cola,
            cuerpos = CuerposFalsos(),
            claves = ClavesFalsas(),
            encolado = encolado,
            reloj = FakeClock(GarantiasFixtures.AHORA)
        )
        return Mundo(caso, cola, encolado)
    }

    private fun entrega(id: Long, estado: EstadoDeComando) = GarantiasFixtures.comando(
        id = id,
        folioRef = FOLIO,
        estado = estado,
        operacion = OperacionDeGarantia.ENTREGAR
    )

    @Test
    fun `encola la entrega y despierta al trabajador`() = runTest {
        val m = mundo()

        val resultado = m.caso.ejecutar(FOLIO, GarantiasFixtures.UBICACION)

        assertEquals(ResultadoDeCaptura.Encolado(FOLIO), resultado)
        assertEquals(OperacionDeGarantia.ENTREGAR, m.cola.encolados.single().operacion)
        assertEquals(1, m.encolado.veces)
    }

    @Test
    fun `un folio de piso no se entrega aunque la pantalla lo pida`() = runTest {
        val m = mundo(origen = OrigenDeFolio.PISO)

        val resultado = m.caso.ejecutar(FOLIO, GarantiasFixtures.UBICACION)

        assertEquals(ResultadoDeCaptura.Bloqueado(FalloDeCaptura.FOLIO_DE_PISO), resultado)
        assertTrue(m.cola.encolados.isEmpty())
        assertEquals(0, m.encolado.veces)
    }

    @Test
    fun `una segunda entrega con la primera pendiente no se encola`() = runTest {
        val m = mundo(listOf(entrega(id = 7, estado = EstadoDeComando.PENDIENTE)))

        val resultado = m.caso.ejecutar(FOLIO, GarantiasFixtures.UBICACION)

        // La entrega que pidió el cobrador ya está en la cola: se responde
        // Encolado (vuelve al detalle) sin encolar otra.
        assertEquals(ResultadoDeCaptura.Encolado(FOLIO), resultado)
        assertTrue("no se encoló una segunda clave", m.cola.encolados.isEmpty())
        assertEquals(0, m.encolado.veces)
    }

    @Test
    fun `una entrega detenida que espera reintentar tambien bloquea la segunda`() = runTest {
        val m = mundo(listOf(entrega(id = 7, estado = EstadoDeComando.DETENIDO)))

        val resultado = m.caso.ejecutar(FOLIO, GarantiasFixtures.UBICACION)

        assertEquals(ResultadoDeCaptura.Bloqueado(FalloDeCaptura.ENTREGA_YA_EN_COLA), resultado)
        assertTrue(m.cola.encolados.isEmpty())
    }

    @Test
    fun `una entrega ya rechazada por el servidor no impide capturar otra`() = runTest {
        val m = mundo(listOf(entrega(id = 7, estado = EstadoDeComando.RECHAZADO)))

        val resultado = m.caso.ejecutar(FOLIO, GarantiasFixtures.UBICACION)

        assertEquals(ResultadoDeCaptura.Encolado(FOLIO), resultado)
    }

    @Test
    fun `otro comando pendiente del folio no bloquea la entrega`() = runTest {
        val m = mundo(listOf(GarantiasFixtures.comando(id = 3, folioRef = FOLIO)))

        val resultado = m.caso.ejecutar(FOLIO, GarantiasFixtures.UBICACION)

        assertEquals(ResultadoDeCaptura.Encolado(FOLIO), resultado)
    }

    private companion object {
        const val FOLIO = "folio-local-1"
    }

    /** Toda acción lleva la ubicación: sin ella no se encola (control positivo: las demás pruebas). */
    @Test
    fun `sin ubicacion la entrega no se encola`() = runTest {
        val m = mundo()

        val resultado = m.caso.ejecutar(FOLIO, null)

        assertEquals(ResultadoDeCaptura.Bloqueado(FalloDeCaptura.SIN_UBICACION), resultado)
        assertTrue(m.cola.encolados.isEmpty())
        assertEquals(0, m.encolado.veces)
    }
}
