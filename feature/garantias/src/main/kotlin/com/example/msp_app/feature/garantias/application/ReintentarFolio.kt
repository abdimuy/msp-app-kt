package com.example.msp_app.feature.garantias.application

import com.example.msp_app.core.common.time.AppClock
import com.example.msp_app.feature.garantias.di.GarantiasReloj
import com.example.msp_app.feature.garantias.domain.port.EncoladoDeGarantiasPort
import com.example.msp_app.feature.garantias.domain.port.ReintentoDeFolioPort
import javax.inject.Inject

/**
 * "Reintentar" del detalle del folio.
 *
 * Devuelve a la cola los comandos `detenido` del folio que no dependen de un
 * rechazo (con sus fotos) y **después** despierta al trabajador, para que la
 * pasada ya los vea. Un `rechazado` no vuelve: su salida es
 * [DescartarRechazados].
 */
class ReintentarFolio @Inject constructor(
    private val reintento: ReintentoDeFolioPort,
    private val encolado: EncoladoDeGarantiasPort,
    @GarantiasReloj private val reloj: AppClock
) {

    /** Devuelve cuántos comandos volvieron a la cola. */
    suspend fun ejecutar(folioRef: String): Int {
        val reactivados = reintento.reactivar(folioRef, reloj.now())
        encolado.reiniciarIntentos()
        encolado.encolar()
        return reactivados
    }
}
