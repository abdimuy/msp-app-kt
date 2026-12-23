package com.example.msp_app.core.sync.pendingwork.data.synchronizers

import com.example.msp_app.core.common.sync.pendingwork.domain.models.SyncContext
import com.example.msp_app.core.common.sync.pendingwork.domain.models.SyncResult
import com.example.msp_app.core.common.sync.pendingwork.domain.ports.GarantiasV2WorkEnqueuer
import com.example.msp_app.core.common.sync.pendingwork.domain.ports.PendingWorkSynchronizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * El barrido de sesión de la cola de garantías v2: en cada apertura de la app,
 * si quedan comandos o fotos `pendiente`, pide una pasada de
 * `PendingGarantiasV2Worker`.
 *
 * Gemelo de [GuaranteeEventsPendingSynchronizer]: la cola es una sola y la
 * procesa un solo trabajo único (`KEEP`), así que se encola una vez aunque haya
 * muchas filas. Sin este barrido, un trabajador que terminó en `failure` dejaba
 * la cola varada hasta la siguiente captura.
 *
 * Lo `detenido` y lo `rechazado` no cuentan: sólo salen con "Reintentar" o
 * "Descartar" desde el detalle.
 */
class GarantiasV2PendingSynchronizer(
    private val fetchPendingCount: suspend () -> Int,
    private val enqueuer: GarantiasV2WorkEnqueuer
) : PendingWorkSynchronizer {

    override val name: String = NAME

    override suspend fun sync(context: SyncContext): SyncResult = withContext(Dispatchers.IO) {
        val pending = fetchPendingCount()
        if (pending <= 0) return@withContext SyncResult.NothingPending

        val enqueued = runCatching { enqueuer.enqueue() }.isSuccess
        SyncResult.Enqueued(
            itemCount = pending,
            workRequestCount = if (enqueued) 1 else 0
        )
    }

    companion object {
        const val NAME: String = "GARANTIAS_V2"
    }
}
