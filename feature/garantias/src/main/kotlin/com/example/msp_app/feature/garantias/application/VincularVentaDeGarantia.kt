package com.example.msp_app.feature.garantias.application

import com.example.msp_app.core.common.time.AppClock
import com.example.msp_app.feature.garantias.di.GarantiasReloj
import com.example.msp_app.feature.garantias.domain.SalidaDeComandos
import com.example.msp_app.feature.garantias.domain.model.ComandoNuevo
import com.example.msp_app.feature.garantias.domain.model.EstadoDeComando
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
 * Encola "Vincular venta" (`POST /v2/garantias/{id}/vincular-venta`): liga a
 * una venta del cliente un folio que se abrió sin ella.
 *
 * El teléfono **no decide** si el folio admite la vinculación: la pantalla sólo
 * ofrece el botón cuando el servidor lista `vincular_venta` en
 * `acciones_disponibles`. Acá sólo se evita lo que daría un rechazo seguro: un
 * folio que no es de este teléfono o que ya se rechazó, una venta sin elegir y
 * una segunda vinculación mientras la primera sigue en la cola.
 *
 * Los errores del servidor (`warranty_sale_already_linked`, la venta de otro
 * cliente, `warranty_sale_has_open_folio`) vuelven por la cola como rechazo con
 * su mensaje.
 */
@Suppress("LongParameterList")
class VincularVentaDeGarantia @Inject constructor(
    private val folios: FoliosSeguidosPort,
    private val cola: ColaDeComandosPort,
    private val cuerpos: CuerposDeComandoPort,
    private val claves: GeneradorDeClavesPort,
    private val encolado: EncoladoDeGarantiasPort,
    @GarantiasReloj private val reloj: AppClock
) {

    suspend fun ejecutar(
        folioRef: String,
        ventaId: Int,
        ventaFolio: String,
        ubicacion: Ubicacion?
    ): ResultadoDeCaptura {
        if (ubicacion == null) return ResultadoDeCaptura.Bloqueado(FalloDeCaptura.SIN_UBICACION)
        val fallo = validar(folioRef, ventaId)
        if (fallo != null) return ResultadoDeCaptura.Bloqueado(fallo)

        val ahora = reloj.now()
        val clave = claves.nueva()
        val cuerpo = cuerpos.vinculacion(ventaId, ahora, ubicacion)
        cola.encolar(
            ComandoNuevo(
                clave = clave,
                operacion = OperacionDeGarantia.VINCULAR_VENTA,
                metodo = METODO_POST,
                ruta = RutasDeGarantia.VINCULAR_VENTA,
                cuerpo = cuerpo.texto,
                contentType = cuerpo.tipoDeContenido,
                deviceCreatedAt = ahora,
                folioRef = folioRef
            )
        )
        // Ya en la cola: la venta queda ligada en el teléfono para que su ficha
        // muestre "Ver" aunque no haya señal.
        folios.marcarVenta(folioRef, ventaId, ventaFolio.trim(), ahora)
        encolado.encolar()
        return ResultadoDeCaptura.Encolado(folioRef)
    }

    private suspend fun validar(folioRef: String, ventaId: Int): FalloDeCaptura? {
        val folio = folios.porId(folioRef)
        return when {
            folio == null -> FalloDeCaptura.FOLIO_DESCONOCIDO
            folio.estadoLocal == EstadoLocalDeFolio.RECHAZADO -> FalloDeCaptura.FOLIO_RECHAZADO
            folio.origen != OrigenDeFolio.CLIENTE -> FalloDeCaptura.FOLIO_DE_PISO
            ventaId <= 0 -> FalloDeCaptura.SIN_VENTA_ELEGIDA
            vinculacionEnCola(folioRef) -> FalloDeCaptura.VINCULACION_YA_EN_COLA
            else -> null
        }
    }

    private suspend fun vinculacionEnCola(folioRef: String): Boolean {
        val comandos = cola.delFolio(folioRef)
        val reintentables = SalidaDeComandos.reintentables(comandos).map { it.id }.toSet()
        return comandos.any {
            it.operacion == OperacionDeGarantia.VINCULAR_VENTA &&
                (it.estado == EstadoDeComando.PENDIENTE || it.id in reintentables)
        }
    }

    private companion object {
        const val METODO_POST = "POST"
    }
}
