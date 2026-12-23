package com.example.msp_app.feature.garantias.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.msp_app.feature.garantias.application.LeerVentasDelCliente
import com.example.msp_app.feature.garantias.application.VentasLeidas
import com.example.msp_app.feature.garantias.di.GarantiasIoDispatcher
import com.example.msp_app.feature.garantias.domain.model.EstadoLocalDeFolio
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
data class GarantiasDelCliente(val abiertas: Int = 0, val porEnviar: Int = 0)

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
            mutable.value = GarantiasDelCliente(abiertas = locales.size, porEnviar = porEnviar)
            val leidas = withTimeoutOrNull(ESPERA_MS) {
                withContext(io) { leerVentas.ejecutar(clienteId) }
            } as? VentasLeidas.Listas ?: return@launch
            val delServidor = leidas.cliente.ventas.count { it.garantiaAbierta != null }
            mutable.value = GarantiasDelCliente(
                abiertas = delServidor + porEnviar,
                porEnviar = porEnviar
            )
        }
    }

    private companion object {
        const val ESPERA_MS = 5_000L
    }
}
