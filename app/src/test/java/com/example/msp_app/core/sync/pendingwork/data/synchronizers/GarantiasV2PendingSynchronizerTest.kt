package com.example.msp_app.core.sync.pendingwork.data.synchronizers

import com.example.msp_app.core.common.sync.pendingwork.domain.models.SyncContext
import com.example.msp_app.core.common.sync.pendingwork.domain.models.SyncResult
import com.example.msp_app.core.common.sync.pendingwork.domain.ports.GarantiasV2WorkEnqueuer
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class GarantiasV2PendingSynchronizerTest {

    @Test
    fun `sin pendientes devuelve NothingPending y no encola`() = runTest {
        var veces = 0
        val synchronizer = GarantiasV2PendingSynchronizer(
            fetchPendingCount = { 0 },
            enqueuer = object : GarantiasV2WorkEnqueuer {
                override fun enqueue() {
                    veces++
                }
            }
        )

        val resultado = synchronizer.sync(
            SyncContext(userId = "u-1", userEmail = "cobrador@msp.com")
        )

        assertEquals(SyncResult.NothingPending, resultado)
        assertEquals(0, veces)
    }

    @Test
    fun `con pendientes encola el worker de garantias v2 una vez`() = runTest {
        var veces = 0
        val synchronizer = GarantiasV2PendingSynchronizer(
            fetchPendingCount = { 3 },
            enqueuer = object : GarantiasV2WorkEnqueuer {
                override fun enqueue() {
                    veces++
                }
            }
        )

        val resultado = synchronizer.sync(
            SyncContext(userId = "u-1", userEmail = "cobrador@msp.com")
        )

        assertEquals(SyncResult.Enqueued(itemCount = 3, workRequestCount = 1), resultado)
        assertEquals(1, veces)
    }
}
