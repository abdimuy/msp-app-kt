package com.example.msp_app.feature.garantias.application

import com.example.msp_app.core.testing.time.FakeClock
import com.example.msp_app.feature.garantias.domain.model.EstadoLocalDeFolio
import com.example.msp_app.feature.garantias.domain.model.FolioSeguido
import com.example.msp_app.feature.garantias.domain.model.OperacionDeGarantia
import com.example.msp_app.feature.garantias.domain.model.OrigenDeFolio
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
 * "No se pudo entregar" (`POST /v2/garantias/{id}/no-entregado`).
 *
 * Lo que protege: que el comando se encole con la ruta, la hora del reloj y la
 * referencia local del folio, que despierte al trabajador, y que lo que el
 * servidor rechazaría con 422 para siempre (sin motivo, nota de más de 500
 * caracteres) se bloquee antes de entrar a la cola.
 */
class RegistrarNoEntregadoTest {

    private class Mundo(
        val caso: RegistrarNoEntregado,
        val cola: ColaFalsa,
        val encolado: EncoladoFalso
    )

    private fun mundo(folios: List<FolioSeguido> = listOf(folio())): Mundo {
        val cola = ColaFalsa()
        val encolado = EncoladoFalso()
        val caso = RegistrarNoEntregado(
            folios = FoliosFalsos(folios.toMutableList()),
            cola = cola,
            cuerpos = CuerposFalsos(),
            claves = ClavesFalsas(),
            encolado = encolado,
            reloj = FakeClock(GarantiasFixtures.AHORA)
        )
        return Mundo(caso, cola, encolado)
    }

    @Test
    fun `encola el no entregado del folio y despierta al trabajador`() = runTest {
        val m = mundo()

        val resultado = m.caso.ejecutar(
            FOLIO,
            "no_habia_nadie",
            "regresan el lunes",
            GarantiasFixtures.UBICACION
        )

        assertEquals(ResultadoDeCaptura.Encolado(FOLIO), resultado)
        val comando = m.cola.encolados.single()
        assertEquals(OperacionDeGarantia.NO_ENTREGADO, comando.operacion)
        assertEquals("POST", comando.metodo)
        assertEquals(RutasDeGarantia.NO_ENTREGADO, comando.ruta)
        assertEquals(FOLIO, comando.folioRef)
        assertEquals("clave-1", comando.clave)
        assertEquals(GarantiasFixtures.AHORA, comando.deviceCreatedAt)
        assertEquals("""{"motivo":"no_habia_nadie","nota":"regresan el lunes"}""", comando.cuerpo)
        assertEquals(1, m.encolado.veces)
    }

    @Test
    fun `un folio que el telefono no sigue no encola`() = runTest {
        val m = mundo(folios = emptyList())

        val resultado = m.caso.ejecutar(FOLIO, "otro", null, GarantiasFixtures.UBICACION)

        assertEquals(ResultadoDeCaptura.Bloqueado(FalloDeCaptura.FOLIO_DESCONOCIDO), resultado)
        assertNada(m)
    }

    @Test
    fun `un folio rechazado no encola`() = runTest {
        val m = mundo(folios = listOf(folio(estado = EstadoLocalDeFolio.RECHAZADO)))

        val resultado = m.caso.ejecutar(FOLIO, "otro", null, GarantiasFixtures.UBICACION)

        assertEquals(ResultadoDeCaptura.Bloqueado(FalloDeCaptura.FOLIO_RECHAZADO), resultado)
        assertNada(m)
    }

    @Test
    fun `un folio de piso no registra no entregado`() = runTest {
        val m = mundo(folios = listOf(folio().copy(origen = OrigenDeFolio.PISO)))

        val resultado = m.caso.ejecutar(FOLIO, "no_habia_nadie", null, GarantiasFixtures.UBICACION)

        assertEquals(ResultadoDeCaptura.Bloqueado(FalloDeCaptura.FOLIO_DE_PISO), resultado)
        assertNada(m)
    }

    @Test
    fun `sin motivo no encola`() = runTest {
        val m = mundo()

        val resultado = m.caso.ejecutar(FOLIO, "  ", null, GarantiasFixtures.UBICACION)

        assertEquals(ResultadoDeCaptura.Bloqueado(FalloDeCaptura.SIN_MOTIVO), resultado)
        assertNada(m)
    }

    @Test
    fun `una nota de mas de 500 caracteres no encola y una de 500 si`() = runTest {
        val larga = mundo()
        val justa = mundo()

        val rechazo = larga.caso.ejecutar(
            FOLIO,
            "otro",
            "a".repeat(501),
            GarantiasFixtures.UBICACION
        )
        val aceptada = justa.caso.ejecutar(
            FOLIO,
            "otro",
            "a".repeat(500),
            GarantiasFixtures.UBICACION
        )

        assertEquals(ResultadoDeCaptura.Bloqueado(FalloDeCaptura.NOTA_MUY_LARGA), rechazo)
        assertNada(larga)
        assertEquals(ResultadoDeCaptura.Encolado(FOLIO), aceptada)
        assertEquals(1, justa.cola.encolados.size)
    }

    private fun assertNada(m: Mundo) {
        assertTrue(m.cola.encolados.isEmpty())
        assertEquals(0, m.encolado.veces)
    }

    private fun folio(estado: EstadoLocalDeFolio = EstadoLocalDeFolio.ABIERTO): FolioSeguido =
        GarantiasFixtures.folio(
            id = FOLIO,
            folioId = "folio-servidor-1",
            origen = OrigenDeFolio.CLIENTE,
            estadoLocal = estado
        )

    private companion object {
        const val FOLIO = "folio-local-1"
    }

    @Test
    fun `sin ubicacion el no entregado no se encola`() = runTest {
        val m = mundo()

        val resultado = m.caso.ejecutar(FOLIO, "otro", null, null)

        assertEquals(ResultadoDeCaptura.Bloqueado(FalloDeCaptura.SIN_UBICACION), resultado)
        assertTrue(m.cola.encolados.isEmpty())
    }
}
