package com.example.msp_app.feature.garantias.application

import com.example.msp_app.core.common.time.AppClock
import com.example.msp_app.feature.garantias.di.GarantiasReloj
import com.example.msp_app.feature.garantias.domain.model.ComandoNuevo
import com.example.msp_app.feature.garantias.domain.model.EstadoLocalDeFolio
import com.example.msp_app.feature.garantias.domain.model.OperacionDeGarantia
import com.example.msp_app.feature.garantias.domain.model.OrigenDeFolio
import com.example.msp_app.feature.garantias.domain.model.RutasDeGarantia
import com.example.msp_app.feature.garantias.domain.model.Ubicacion
import com.example.msp_app.feature.garantias.domain.port.ColaDeComandosPort
import com.example.msp_app.feature.garantias.domain.port.CuerposDeComandoPort
import com.example.msp_app.feature.garantias.domain.port.EncoladoDeGarantiasPort
import com.example.msp_app.feature.garantias.domain.port.FoliosSeguidosPort
import com.example.msp_app.feature.garantias.domain.port.GeneradorDeClavesPort
import javax.inject.Inject

/**
 * Encola el registro de "No se pudo entregar" (`POST /v2/garantias/{id}/no-entregado`).
 *
 * No cancela ni cambia el estado del folio: sigue en `listo_entrega` para
 * poder reintentar después y deja el evento `entrega_fallida` en la línea de
 * tiempo.
 */
@Suppress("LongParameterList")
class RegistrarNoEntregado @Inject constructor(
    private val folios: FoliosSeguidosPort,
    private val cola: ColaDeComandosPort,
    private val cuerpos: CuerposDeComandoPort,
    private val claves: GeneradorDeClavesPort,
    private val encolado: EncoladoDeGarantiasPort,
    @GarantiasReloj private val reloj: AppClock
) {

    suspend fun ejecutar(
        folioRef: String,
        motivo: String,
        nota: String?,
        ubicacion: Ubicacion?
    ): ResultadoDeCaptura {
        if (ubicacion == null) return ResultadoDeCaptura.Bloqueado(FalloDeCaptura.SIN_UBICACION)
        val fallo = validar(folioRef, motivo, nota)
        if (fallo != null) return ResultadoDeCaptura.Bloqueado(fallo)

        val ahora = reloj.now()
        val cuerpo = cuerpos.noEntregado(motivo, nota, ahora, ubicacion)
        cola.encolar(
            ComandoNuevo(
                clave = claves.nueva(),
                operacion = OperacionDeGarantia.NO_ENTREGADO,
                metodo = METODO_POST,
                ruta = RutasDeGarantia.NO_ENTREGADO,
                cuerpo = cuerpo.texto,
                contentType = cuerpo.tipoDeContenido,
                deviceCreatedAt = ahora,
                folioRef = folioRef
            )
        )
        encolado.encolar()
        return ResultadoDeCaptura.Encolado(folioRef)
    }

    private suspend fun validar(folioRef: String, motivo: String, nota: String?): FalloDeCaptura? {
        val folio = folios.porId(folioRef) ?: return FalloDeCaptura.FOLIO_DESCONOCIDO
        return when {
            folio.estadoLocal == EstadoLocalDeFolio.RECHAZADO -> FalloDeCaptura.FOLIO_RECHAZADO
            folio.origen != OrigenDeFolio.CLIENTE -> FalloDeCaptura.FOLIO_DE_PISO
            motivo.isBlank() -> FalloDeCaptura.SIN_MOTIVO
            nota != null && nota.trim().length > MAX_NOTA_LARGO -> FalloDeCaptura.NOTA_MUY_LARGA
            else -> null
        }
    }

    private companion object {
        const val METODO_POST = "POST"
        const val MAX_NOTA_LARGO = 500
    }
}
