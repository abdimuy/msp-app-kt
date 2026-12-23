package com.example.msp_app.core.common.sync.pendingwork.domain.ports

/** Pide una pasada de la cola de captura de garantías v2 (`PendingGarantiasV2Worker`). */
interface GarantiasV2WorkEnqueuer {
    fun enqueue()
}
