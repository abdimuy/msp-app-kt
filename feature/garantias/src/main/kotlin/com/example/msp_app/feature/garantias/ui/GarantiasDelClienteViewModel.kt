package com.example.msp_app.feature.garantias.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.msp_app.feature.garantias.application.LeerVentasDelCliente
import com.example.msp_app.feature.garantias.application.VentasLeidas
import com.example.msp_app.feature.garantias.di.GarantiasIoDispatcher
import com.example.msp_app.feature.garantias.domain.model.EstadoLocalDeFolio
import com.example.msp_app.feature.garantias.domain.model.FolioSeguido
import com.example.msp_app.feature.garantias.domain.port.FoliosSeguidosPort
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** Las garantías abiertas de un cliente: cuántas, y cuántas de ellas aún no salieron. */
data class GarantiasDelCliente(
    val abiertas: Int = 0,
    val porEnviar: Int = 0,
    /** Por folio de la venta: qué garantía ya tiene y a cuál se abre al tocarla. */
    val porVenta: Map<String, GarantiaDeUnaVenta> = emptyMap()
)

/** La garantía que una venta ya tiene: [rotulo] para la hoja y [referencia] para abrirla. */
data class GarantiaDeUnaVenta(val rotulo: String, val referencia: String)

/**
 * Cuántas garantías abiertas tiene un cliente, para el menú de su detalle.
 *
 * Con señal manda el servidor (las ventas del cliente que traen una garantía
 * abierta) y se suman las que este teléfono guardó y todavía no salieron. Sin
 * señal se cuentan las que este teléfono sigue, sin las rechazadas.
 */
@HiltViewModel
class GarantiasDelClienteViewModel @Inject constructor(
    private val folios: FoliosSeguidosPort,
    private val leerVentas: LeerVentasDelCliente,
    @GarantiasIoDispatcher private val io: CoroutineDispatcher
) : ViewModel() {

    private val mutable = MutableStateFlow(GarantiasDelCliente())
    val state: StateFlow<GarantiasDelCliente> = mutable.asStateFlow()

    fun cargar(clienteId: Int) {
        viewModelScope.launch {
            val locales = withContext(io) { folios.todos() }
                .filter { it.clienteId == clienteId && it.estadoLocal != EstadoLocalDeFolio.RECHAZADO }
            val porEnviar = locales.count { it.folioId == null }
            mutable.value = GarantiasDelCliente(
                abiertas = locales.size,
                porEnviar = porEnviar,
                porVenta = delTelefono(locales)
            )
            val leidas = withTimeoutOrNull(ESPERA_MS) {
                withContext(io) { leerVentas.ejecutar(clienteId) }
            } as? VentasLeidas.Listas ?: return@launch
            val delServidor = leidas.cliente.ventas.filter { it.garantiaAbierta != null }
            val deServidor = delServidor.associate { venta ->
                val abierta = checkNotNull(venta.garantiaAbierta)
                val local = locales.firstOrNull { it.folioId == abierta.id }
                venta.folio.trim() to GarantiaDeUnaVenta(
                    rotulo = if (abierta.folio.isBlank()) {
                        "Garantía abierta"
                    } else {
                        "Garantía ${abierta.folio} · abierta"
                    },
                    referencia = local?.id ?: abierta.id
                )
            }
            mutable.value = GarantiasDelCliente(
                abiertas = delServidor.size + porEnviar,
                porEnviar = porEnviar,
                // Lo que este teléfono guardó y no ha salido manda sobre la lista.
                porVenta = deServidor + delTelefono(
                    locales.filter {
                        // Por enviar, o ya abierta pero fuera de las 20 ventas de la lista.
                        it.folioId == null ||
                            leidas.cliente.ventas.none { v -> v.folio.trim() == it.ventaFolio?.trim() }
                    }
                )
            )
        }
    }

    private fun delTelefono(locales: List<FolioSeguido>): Map<String, GarantiaDeUnaVenta> =
        locales.mapNotNull { local ->
            local.ventaFolio?.trim()?.takeIf { it.isNotEmpty() }?.let { folio ->
                folio to GarantiaDeUnaVenta(
                    rotulo = if (local.folioId == null) {
                        "Garantía · por enviar"
                    } else {
                        "Garantía abierta"
                    },
                    referencia = local.id
                )
            }
        }.toMap()

    private companion object {
        const val ESPERA_MS = 5_000L
    }
}
