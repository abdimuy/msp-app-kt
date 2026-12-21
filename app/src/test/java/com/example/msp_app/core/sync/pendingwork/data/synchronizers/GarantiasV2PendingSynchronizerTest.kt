package com.example.msp_app.core.sync.pendingwork.data.synchronizers

import com.example.msp_app.core.common.sync.pendingwork.domain.models.SyncContext
import com.example.msp_app.core.common.sync.pendingwork.domain.models.SyncResult
import com.example.msp_app.core.common.sync.pendingwork.domain.ports.GarantiasV2WorkEnqueuer
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * El barrido de sesión de la cola de garantías v2: una sola pasada encolada si
 * hay algo `pendiente`, ninguna si no hay nada.
 */
class GarantiasV2PendingSynchronizerTest {

    private class EncoladorContador : GarantiasV2WorkEnqueuer {
        var veces = 0
        override fun enqueue() {
            veces++
        }
    }

    private val contexto = SyncContext(userId = "u1", userEmail = "rosa.jimenez@example.com")

    @Test
    fun `sin pendientes no encola nada`() = runTest {
        val encolador = EncoladorContador()

        val resultado = GarantiasV2PendingSynchronizer({ 0 }, encolador).sync(contexto)

        assertEquals(SyncResult.NothingPending, resultado)
        assertEquals(0, encolador.veces)
    }

    @Test
    fun `con pendientes encola una sola pasada`() = runTest {
        val encolador = EncoladorContador()

        val resultado = GarantiasV2PendingSynchronizer({ 7 }, encolador).sync(contexto)

        assertEquals(SyncResult.Enqueued(itemCount = 7, workRequestCount = 1), resultado)
        assertEquals(1, encolador.veces)
    }
}
