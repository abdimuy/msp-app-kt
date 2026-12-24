package com.example.msp_app.feature.garantias.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.msp_app.core.common.time.AppClock
import com.example.msp_app.feature.garantias.application.FalloDeVentas
import com.example.msp_app.feature.garantias.application.LeerVentasDelCliente
import com.example.msp_app.feature.garantias.application.VentasLeidas
import com.example.msp_app.feature.garantias.di.GarantiasIoDispatcher
import com.example.msp_app.feature.garantias.di.GarantiasReloj
import com.example.msp_app.feature.garantias.domain.UnaGarantiaPorVenta
import com.example.msp_app.feature.garantias.domain.model.BandaDelServidor
import com.example.msp_app.feature.garantias.domain.model.EstadoLocalDeFolio
import com.example.msp_app.feature.garantias.domain.model.FolioSeguido
import com.example.msp_app.feature.garantias.domain.model.VentaDeGarantia
import com.example.msp_app.feature.garantias.domain.port.FoliosSeguidosPort
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** Lo que el detalle de una venta del teléfono ofrece sobre su garantía. */
sealed interface EntradaDeGarantiaDeVenta {

    /** La venta no tiene folio conocido: **Abrir garantía**. Es el estado de arranque. */
    data object Abrir : EntradaDeGarantiaDeVenta

    /**
     * La venta ya tiene un folio: **Ver garantía**. [referencia] es la
     * referencia local del folio si este teléfono lo abrió, o el `id` del
     * servidor si lo abrió otro; el detalle entiende las dos. [folioLegible] es
     * el `GA-…` cuando el servidor lo dijo.
     */
    data class Ver(
        val referencia: String,
        val folioLegible: String?,
        val estado: EstadoDeLaGarantia = EstadoDeLaGarantia.ABIERTA,
        /** La banda que mandó el servidor (o la última que bajó); `null` si no se sabe. */
        val banda: BandaDelServidor? = null
    ) : EntradaDeGarantiaDeVenta
}

/**
 * Cómo está la garantía de la venta, en una palabra para el dock.
 *
 * [POR_ENVIAR] y [RECHAZADA] sólo las conoce este teléfono; [ABIERTA] es lo que
 * el servidor dice de una garantía que sigue abierta (no publica una etapa en la
 * lista de ventas).
 */
enum class EstadoDeLaGarantia { POR_ENVIAR, ABIERTA, RECHAZADA }

/** "Nueva garantía" o el estado de la existente: el renglón del menú del dock. */
fun EntradaDeGarantiaDeVenta.rotuloDelMenu(): String = when (this) {
    EntradaDeGarantiaDeVenta.Abrir -> TextosDeGarantias.NUEVO_FOLIO
    is EntradaDeGarantiaDeVenta.Ver -> when (estado) {
        EstadoDeLaGarantia.POR_ENVIAR -> "${TextosDeGarantias.GARANTIA} · por enviar"
        EstadoDeLaGarantia.RECHAZADA -> "${TextosDeGarantias.GARANTIA} · revisar"
        EstadoDeLaGarantia.ABIERTA ->
            folioLegible?.let { "${TextosDeGarantias.GARANTIA} $it · abierta" }
                ?: "${TextosDeGarantias.GARANTIA} · abierta"
    }
}

/** La lista del servidor ya leída: la venta de este detalle (o `null`) y cuándo se leyó. */
internal data class LecturaDeLaVenta(val venta: VentaDeGarantia?, val leidaEn: Instant)

/**
 * "Abrir garantía" o "Ver garantía" en el detalle de una venta del teléfono.
 *
 * ## Funciona sin señal
 *
 * El estado arranca en [EntradaDeGarantiaDeVenta.Abrir] y se decide con lo que
 * el teléfono sabe: los folios que él abrió para esa venta
 * ([FoliosSeguidosPort.delaVenta], por el folio de la venta). La lista del
 * servidor se lee **además**, con un tiempo máximo, y sólo corrige lo local
 * cuando nombra la venta: ahí manda, porque sabe si la garantía sigue abierta
 * (un folio cerrado vuelve a ofrecer **Abrir**) y si la abrió otro teléfono.
 *
 * Una lectura del servidor **anterior** al folio local no puede decir "no hay
 * folio": se leyó antes de que existiera.
 */
@HiltViewModel
class GarantiaDeLaVentaViewModel @Inject constructor(
    private val folios: FoliosSeguidosPort,
    private val leerVentas: LeerVentasDelCliente,
    @GarantiasReloj private val reloj: AppClock,
    @GarantiasIoDispatcher private val io: CoroutineDispatcher
) : ViewModel() {

    private val venta = MutableStateFlow<Pair<Int, String>?>(null)
    private val lectura = MutableStateFlow<LecturaDeLaVenta?>(null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val state: StateFlow<EntradaDeGarantiaDeVenta> = venta
        .flatMapLatest { clave ->
            if (clave == null) {
                flowOf(EntradaDeGarantiaDeVenta.Abrir)
            } else {
                combine(folios.delaVenta(clave.first, clave.second), lectura) { local, remota ->
                    decidir(local, remota)
                }
            }
        }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(SUSCRIPCION_MS),
            EntradaDeGarantiaDeVenta.Abrir
        )

    /** Pide la lista del servidor una vez por venta; los folios locales se observan solos. */
    fun cargar(clienteId: Int, ventaFolio: String, releer: Boolean = false) {
        val clave = clienteId to ventaFolio.trim()
        val misma = venta.value == clave
        // `releer`: al volver a la pantalla el servidor pudo cerrar o abrir la garantía.
        if (misma && !releer) return
        venta.value = clave
        if (!misma) lectura.value = null
        viewModelScope.launch {
            val leidas = withTimeoutOrNull(ESPERA_MS) {
                withContext(io) { leerVentas.ejecutar(clienteId) }
            }
            if (venta.value != clave) return@launch
            val deLaRed = (leidas as? VentasLeidas.Listas)?.let { it.cliente to reloj.now() }
            // Sin señal (o sin respuesta a tiempo) se pinta lo último que bajó,
            // con la hora en que bajó: la regla de [decidir] no cambia.
            val sinSenal = leidas == null ||
                (leidas as? VentasLeidas.Fallo)?.fallo == FalloDeVentas.SIN_SENAL
            val lecturaUsada = deLaRed ?: if (sinSenal) {
                withContext(io) { leerVentas.ultimaGuardada(clienteId) }
                    ?.let { it.cliente to it.leidaEn }
            } else {
                null
            }
            if (venta.value != clave) return@launch
            val nueva = lecturaUsada?.let { (cliente, leidaEn) ->
                LecturaDeLaVenta(
                    venta = cliente.ventas.firstOrNull { it.folio.trim() == clave.second },
                    leidaEn = leidaEn
                )
            }
            // Sin señal al releer se queda lo último que se supo, no se borra.
            if (nueva != null || !misma) lectura.value = nueva
        }
    }

    internal companion object {
        private const val SUSCRIPCION_MS = 5_000L
        private const val ESPERA_MS = 5_000L

        /** La regla de decisión, sin Flow, para que la prueba la ejerza directo. */
        internal fun decidir(
            local: FolioSeguido?,
            remota: LecturaDeLaVenta?
        ): EntradaDeGarantiaDeVenta {
            val delServidor = remota?.venta
            val abierta = delServidor?.garantiaAbierta
            return when {
                // Un folio que el servidor todavía no confirmó (sigue en la
                // cola) no sale en ninguna lectura: sin él se abriría otro.
                local != null && local.folioId == null ->
                    EntradaDeGarantiaDeVenta.Ver(local.id, null, estadoDe(local))
                abierta != null -> {
                    val referencia = when {
                        local?.folioId == abierta.id -> local.id
                        abierta.id.isNotBlank() -> abierta.id
                        else -> local?.id
                    }
                    referencia?.let {
                        EntradaDeGarantiaDeVenta.Ver(
                            referencia = it,
                            folioLegible = abierta.folio.ifBlank { null },
                            banda = abierta.banda
                        )
                    }
                        ?: EntradaDeGarantiaDeVenta.Abrir
                }
                // El servidor nombra la venta y no tiene folio abierto: el
                // local ya se cerró, salvo que sea posterior a la lectura.
                delServidor != null && (local == null || !UnaGarantiaPorVenta.bloquea(local, delServidor, remota.leidaEn)) ->
                    EntradaDeGarantiaDeVenta.Abrir
                local != null -> EntradaDeGarantiaDeVenta.Ver(local.id, null, estadoDe(local))
                else -> EntradaDeGarantiaDeVenta.Abrir
            }
        }

        /** Sólo un folio que aún no tiene `id` del servidor está "por enviar". */
        private fun estadoDe(local: FolioSeguido): EstadoDeLaGarantia = when {
            local.estadoLocal == EstadoLocalDeFolio.RECHAZADO -> EstadoDeLaGarantia.RECHAZADA
            local.folioId == null -> EstadoDeLaGarantia.POR_ENVIAR
            else -> EstadoDeLaGarantia.ABIERTA
        }
    }
}
