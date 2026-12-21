package com.example.msp_app.feature.garantias.application

import com.example.msp_app.core.common.time.AppClock
import com.example.msp_app.feature.garantias.di.GarantiasReloj
import com.example.msp_app.feature.garantias.domain.port.ReintentoDeFolioPort
import javax.inject.Inject

/**
 * Descarta los comandos rechazados (y sus dependientes detenidos) de un folio.
 *
 * Lo rechazado no se reenvía porque el servidor ya devolvió un fallo definitivo
 * (422/409): se muestra con el motivo del servidor y el cobrador puede
 * descartarlo para limpiar el aviso.
 */
class DescartarRechazado @Inject constructor(
    private val reintento: ReintentoDeFolioPort,
    @GarantiasReloj private val reloj: AppClock
) {

    /** Devuelve cuántos comandos fueron descartados. */
    suspend fun ejecutar(folioRef: String): Int =
        reintento.descartarRechazados(folioRef, reloj.now())
}
