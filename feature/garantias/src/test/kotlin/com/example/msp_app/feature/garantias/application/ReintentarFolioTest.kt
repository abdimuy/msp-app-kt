package com.example.msp_app.feature.garantias.application

import com.example.msp_app.core.testing.time.FakeClock
import com.example.msp_app.feature.garantias.domain.port.EncoladoDeGarantiasPort
import com.example.msp_app.feature.garantias.ui.ReintentoFalso
import java.time.Instant
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * El reintento devuelve el folio a la cola **antes** de despertar al
 * trabajador: al revés, la pasada correría sin ver los comandos reactivados.
 */
class ReintentarFolioTest {

    @Test
    fun `reactiva el folio, reinicia los intentos y despues despierta al trabajador`() = runTest {
        val bitacora = mutableListOf<String>()
        val encolado = object : EncoladoDeGarantiasPort {
            override fun encolar() {
                bitacora += "encolar"
            }

            override fun reiniciarIntentos() {
                bitacora += "reiniciar"
            }
        }
        val caso = ReintentarFolio(
            reintento = ReintentoFalso(bitacora),
            encolado = encolado,
            reloj = FakeClock(Instant.parse("2026-12-14T10:00:00Z"))
        )

        val reactivados = caso.ejecutar("folio-local-1")

        assertEquals(1, reactivados)
        assertEquals(listOf("reactivar:folio-local-1", "reiniciar", "encolar"), bitacora)
    }
}
