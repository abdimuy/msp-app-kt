package com.example.msp_app.workers

import com.example.msp_app.feature.garantias.domain.port.ProcesadorDeGarantias
import com.example.msp_app.feature.garantias.domain.port.ResultadoDeLaCola
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Lo que decide cada corrida de `PendingGarantiasV2Worker`.
 *
 * Lo que protege: que al llegar al tope de intentos la cola **no** se quede
 * varada en `pendiente` sin aviso, sino que lo pendiente pase a `detenido` para
 * que el detalle lo ofrezca con "Reintentar". Antes de ese tope, un fallo se
 * reintenta y no toca la cola.
 */
class PasadaDeGarantiasTest {

    private class ProcesadorFalso(
        private val falla: Exception? = null,
        private val resultado: ResultadoDeLaCola = ResultadoDeLaCola()
    ) : ProcesadorDeGarantias {
        var detenciones = 0

        override suspend fun procesar(): ResultadoDeLaCola {
            falla?.let { throw it }
            return resultado
        }

        override suspend fun detenerPorIntentosAgotados(): Int {
            detenciones++
            return 2
        }
    }

    @Test
    fun `sin trabajo pendiente la corrida termina`() = runTest {
        val desenlace = pasadaDeGarantias(ProcesadorFalso(), fallosPrevios = 0)

        assertEquals(DesenlaceDeLaPasada.Terminada, desenlace)
    }

    @Test
    fun `con trabajo pendiente la corrida pide otra`() = runTest {
        val procesador = ProcesadorFalso(resultado = ResultadoDeLaCola(comandosPendientes = 1))

        val desenlace = pasadaDeGarantias(procesador, fallosPrevios = 0)

        assertEquals(DesenlaceDeLaPasada.QuedaTrabajo, desenlace)
    }

    @Test
    fun `un fallo antes del tope se reintenta sin tocar la cola`() = runTest {
        val procesador = ProcesadorFalso(falla = IllegalStateException("la base no abre"))

        val desenlace = pasadaDeGarantias(procesador, fallosPrevios = MAX_INTENTOS_GARANTIAS_V2 - 1)

        assertTrue(desenlace is DesenlaceDeLaPasada.Fallo)
        assertEquals(0, procesador.detenciones)
    }

    @Test
    fun `al agotar los intentos lo pendiente queda detenido y no varado`() = runTest {
        val procesador = ProcesadorFalso(falla = IllegalStateException("la base no abre"))

        val desenlace = pasadaDeGarantias(procesador, fallosPrevios = MAX_INTENTOS_GARANTIAS_V2)

        assertEquals(1, procesador.detenciones)
        assertEquals(2, (desenlace as DesenlaceDeLaPasada.Agotada).detenidos)
    }

    @Test
    fun `retries por trabajo en cola no cuentan como fallos para el tope`() = runTest {
        val conTrabajo = ProcesadorFalso(resultado = ResultadoDeLaCola(comandosPendientes = 1))
        var fallos = 0
        repeat(MAX_INTENTOS_GARANTIAS_V2 * 2) {
            fallos = siguientesFallos(pasadaDeGarantias(conTrabajo, fallos), fallos)
        }
        val quePerdioLaBase = ProcesadorFalso(falla = IllegalStateException("la base no abre"))

        val desenlace = pasadaDeGarantias(quePerdioLaBase, fallos)

        assertTrue(desenlace is DesenlaceDeLaPasada.Fallo)
        assertEquals(0, quePerdioLaBase.detenciones)
    }

    @Test
    fun `los fallos seguidos si llegan al tope`() = runTest {
        val falla = ProcesadorFalso(falla = IllegalStateException("la base no abre"))
        var fallos = 0
        repeat(MAX_INTENTOS_GARANTIAS_V2) {
            fallos = siguientesFallos(pasadaDeGarantias(falla, fallos), fallos)
        }

        val desenlace = pasadaDeGarantias(falla, fallos)

        assertTrue(desenlace is DesenlaceDeLaPasada.Agotada)
        assertEquals(0, siguientesFallos(desenlace, fallos))
    }
}
