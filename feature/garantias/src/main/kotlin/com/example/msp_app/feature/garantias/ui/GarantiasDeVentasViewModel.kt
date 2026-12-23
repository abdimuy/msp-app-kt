package com.example.msp_app.feature.garantias.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.msp_app.feature.garantias.application.LeerVentasDelCliente
import com.example.msp_app.feature.garantias.application.VentasLeidas
import com.example.msp_app.feature.garantias.di.GarantiasIoDispatcher
import com.example.msp_app.feature.garantias.domain.model.ClienteConVentas
import com.example.msp_app.feature.garantias.domain.model.GarantiaAbierta
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Lo que la ficha del cliente pinta en una venta, según el servidor. */
sealed interface GarantiaDeVenta {

    /** Todavía no llega la respuesta, o no se pudo leer: no se pinta nada. */
    data object SinDato : GarantiaDeVenta

    /** La venta admite un folio: botón **Garantía**. */
    data class Abrible(val clienteId: Int, val ventaId: Int) : GarantiaDeVenta

    /** La venta ya tiene un folio abierto: chip con el folio y **Ver folio**. */
    data class ConFolio(val garantia: GarantiaAbierta) : GarantiaDeVenta
}

/**
 * Las garantías de las ventas de un cliente, para la ficha.
 *
 * Lee `GET /v2/garantias/clientes/{cliente_id}/ventas` una vez por cliente —el
 * mismo endpoint de "abrir folio"— y responde, por folio de venta, si se puede
 * abrir una garantía o si ya tiene una abierta. La ficha (`:app`) sólo pasa el
 * folio que ya pinta; el `venta_id` que se manda al abrir sale de la respuesta
 * del servidor, no de Room.
 *
 * Se empata por **folio** porque Room no guarda el `DOCTO_PV_ID` de la venta
 * (su `DOCTO_CC_ID` es el cargo) y el servidor publica `venta_id` =
 * `DOCTOS_PV.DOCTO_PV_ID`. El folio de Room ya es el de `DOCTOS_PV`: con él se
 * leen los artículos (`products.FOLIO = sales.FOLIO`). Una venta que no está
 * entre las 20 más recientes que publica el servidor queda [GarantiaDeVenta.SinDato].
 */
@HiltViewModel
class GarantiasDeVentasViewModel @Inject constructor(
    private val leerVentas: LeerVentasDelCliente,
    @GarantiasIoDispatcher private val io: CoroutineDispatcher
) : ViewModel() {

    private val mutable = MutableStateFlow<ClienteConVentas?>(null)
    val cliente: StateFlow<ClienteConVentas?> = mutable.asStateFlow()

    private var pedido: Int? = null

    /** Lee las ventas de [clienteId] una sola vez; otro cliente las vuelve a leer. */
    fun cargar(clienteId: Int) {
        if (pedido == clienteId) return
        pedido = clienteId
        mutable.value = null
        viewModelScope.launch {
            val leidas = withContext(io) { leerVentas.ejecutar(clienteId) }
            if (pedido == clienteId && leidas is VentasLeidas.Listas) {
                mutable.value = leidas.cliente
            }
        }
    }

    companion object {
        /** La venta con [folio] dentro de lo que publicó el servidor. */
        fun garantiaDe(cliente: ClienteConVentas?, folio: String): GarantiaDeVenta {
            val buscado = folio.trim()
            if (buscado.isEmpty()) return GarantiaDeVenta.SinDato
            val venta = cliente?.ventas?.firstOrNull { it.folio.trim() == buscado }
                ?: return GarantiaDeVenta.SinDato
            return venta.garantiaAbierta?.let { GarantiaDeVenta.ConFolio(it) }
                ?: GarantiaDeVenta.Abrible(cliente.clienteId, venta.ventaId)
        }
    }
}
