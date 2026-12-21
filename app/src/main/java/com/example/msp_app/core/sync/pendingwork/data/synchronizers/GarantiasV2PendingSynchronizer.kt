package com.example.msp_app.core.sync.pendingwork.data.synchronizers

import com.example.msp_app.core.common.sync.pendingwork.domain.models.SyncContext
import com.example.msp_app.core.common.sync.pendingwork.domain.models.SyncResult
import com.example.msp_app.core.common.sync.pendingwork.domain.ports.GarantiasV2WorkEnqueuer
import com.example.msp_app.core.common.sync.pendingwork.domain.ports.PendingWorkSynchronizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Barrido de sesión para la cola de garantías v2 (`PendingGarantiasV2Worker`).
 *
 * Si quedan comandos o fotos pendientes al abrir la app, vuelve a encolar el
 * trabajador único (`ExistingWorkPolicy.KEEP`) para que la cola no dependa de
 * volver a capturar algo.
 */
class GarantiasV2PendingSynchronizer(
    private val fetchPendingCount: suspend () -> Int,
    private val enqueuer: GarantiasV2WorkEnqueuer
) : PendingWorkSynchronizer {

    override val name: String = NAME

    override suspend fun sync(context: SyncContext): SyncResult = withContext(Dispatchers.IO) {
        val count = fetchPendingCount()
        if (count <= 0) return@withContext SyncResult.NothingPending

        val enqueued = runCatching { enqueuer.enqueue() }.isSuccess
        SyncResult.Enqueued(
            itemCount = count,
            workRequestCount = if (enqueued) 1 else 0
        )
    }

    companion object {
        const val NAME: String = "GARANTIAS_V2"
    }
}
