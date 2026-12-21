package com.example.msp_app.feature.garantias.application

import com.example.msp_app.core.common.time.AppClock
import com.example.msp_app.feature.garantias.di.GarantiasReloj
import com.example.msp_app.feature.garantias.domain.model.ComandoNuevo
import com.example.msp_app.feature.garantias.domain.model.EstadoDeComando
import com.example.msp_app.feature.garantias.domain.model.EstadoLocalDeFolio
import com.example.msp_app.feature.garantias.domain.model.OperacionDeGarantia
import com.example.msp_app.feature.garantias.domain.model.RutasDeGarantia
import com.example.msp_app.feature.garantias.domain.model.Ubicacion
import com.example.msp_app.feature.garantias.domain.port.ColaDeComandosPort
import com.example.msp_app.feature.garantias.domain.port.CuerposDeComandoPort
import com.example.msp_app.feature.garantias.domain.port.EncoladoDeGarantiasPort
import com.example.msp_app.feature.garantias.domain.port.FoliosSeguidosPort
import com.example.msp_app.feature.garantias.domain.port.GeneradorDeClavesPort
import javax.inject.Inject

/**
 * Encola la entrega de un folio sin firma y con ubicación opcional (D7).
 *
 * Si el GPS no llegó en 30 s, la entrega se guarda igual sin coordenadas para
 * que el cobrador no quede atorado en casa del cliente y la oficina lo vea como
 * "Sin ubicación" en la auditoría.
 */
@Suppress("LongParameterList") // las seis piezas son la entrega completa; ninguna es opcional.
class EntregarGarantia @Inject constructor(
    private val folios: FoliosSeguidosPort,
    private val cola: ColaDeComandosPort,
    private val cuerpos: CuerposDeComandoPort,
    private val claves: GeneradorDeClavesPort,
    private val encolado: EncoladoDeGarantiasPort,
    @GarantiasReloj private val reloj: AppClock
) {

    /**
     * @param ubicacion el GPS del cobrador, o `null` si no llegó en 30 s.
     */
    suspend fun ejecutar(folioRef: String, ubicacion: Ubicacion?): ResultadoDeCaptura {
        val fallo = validar(folioRef)
        if (fallo != null) return ResultadoDeCaptura.Bloqueado(fallo)

        val ahora = reloj.now()
        val cuerpo = cuerpos.entregaSinFirma(ahora, ubicacion)
        cola.encolar(
            ComandoNuevo(
                clave = claves.nueva(),
                operacion = OperacionDeGarantia.ENTREGAR,
                metodo = METODO_POST,
                ruta = RutasDeGarantia.ENTREGAR,
                cuerpo = cuerpo.texto,
                contentType = cuerpo.tipoDeContenido,
                deviceCreatedAt = ahora,
                folioRef = folioRef
            )
        )

        encolado.encolar()
        return ResultadoDeCaptura.Encolado(folioRef)
    }

    private suspend fun validar(folioRef: String): FalloDeCaptura? {
        val folio = folios.porId(folioRef) ?: return FalloDeCaptura.FOLIO_DESCONOCIDO
        if (folio.estadoLocal == EstadoLocalDeFolio.RECHAZADO) return FalloDeCaptura.FOLIO_RECHAZADO
        val yaHayEntregaPendiente = cola.delFolio(folioRef).any {
            it.operacion == OperacionDeGarantia.ENTREGAR && it.estado == EstadoDeComando.PENDIENTE
        }
        if (yaHayEntregaPendiente) return FalloDeCaptura.ENTREGA_YA_PENDIENTE
        return null
    }

    private companion object {
        const val METODO_POST = "POST"
    }
}
