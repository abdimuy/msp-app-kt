package com.example.msp_app.core.sync.pendingwork.data.enqueuers

import android.content.Context
import com.example.msp_app.core.common.sync.pendingwork.domain.ports.GarantiasV2WorkEnqueuer
import com.example.msp_app.workmanager.enqueuePendingGarantiasV2Worker

class GarantiasV2WorkManagerEnqueuer(
    private val context: Context
) : GarantiasV2WorkEnqueuer {
    override fun enqueue() {
        enqueuePendingGarantiasV2Worker(context)
    }
}
