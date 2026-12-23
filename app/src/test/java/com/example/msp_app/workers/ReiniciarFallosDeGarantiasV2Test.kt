package com.example.msp_app.workers

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * "Reintentar" desde el detalle pone en cero los fallos seguidos que guarda
 * `PendingGarantiasV2Worker`: si no, tras llegar al tope la siguiente corrida
 * que fallara volvería a detener todo de inmediato.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [33])
class ReiniciarFallosDeGarantiasV2Test {

    @Test
    fun `reintentar pone en cero los fallos seguidos del trabajador`() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        preferenciasDeFallos(context).edit()
            .putInt(LLAVE_FALLOS_GARANTIAS_V2, MAX_INTENTOS_GARANTIAS_V2)
            .commit()

        reiniciarFallosDeGarantiasV2(context)

        assertEquals(0, preferenciasDeFallos(context).getInt(LLAVE_FALLOS_GARANTIAS_V2, -1))
    }
}
