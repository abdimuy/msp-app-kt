package com.example.msp_app.feature.garantias.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.msp_app.feature.garantias.di.GarantiasIoDispatcher
import com.example.msp_app.feature.garantias.domain.model.EstadoTerminalDeFolio
import com.example.msp_app.feature.garantias.domain.model.FolioRemoto
import com.example.msp_app.feature.garantias.domain.port.GarantiasRemotasPort
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Los dos filtros del historial "Ver entregados y cerrados".
 *
 * El literal que viaja al servidor no vive aquí: la pantalla sólo dice qué
 * estado terminado pide y la capa de datos lo traduce al contrato.
 */
enum class FiltroHistorial(val estado: EstadoTerminalDeFolio) {
    ENTREGADOS(EstadoTerminalDeFolio.ENTREGADO),
    CERRADOS(EstadoTerminalDeFolio.CERRADO)
}

data class HistorialGarantiasUiState(
    val filtro: FiltroHistorial = FiltroHistorial.ENTREGADOS,
    val cargando: Boolean = true,
    val folios: List<FolioRemoto> = emptyList(),
    val fallo: Boolean = false
)

/**
 * Historial de folios terminados del cobrador (`GET /v2/garantias?mios=true&estado=...`).
 */
@HiltViewModel
class HistorialGarantiasViewModel @Inject constructor(
    private val remotas: GarantiasRemotasPort,
    @GarantiasIoDispatcher private val io: CoroutineDispatcher
) : ViewModel() {

    private val mutable = MutableStateFlow(HistorialGarantiasUiState())
    val state: StateFlow<HistorialGarantiasUiState> = mutable.asStateFlow()

    fun cargar(filtro: FiltroHistorial = mutable.value.filtro) {
        mutable.value = mutable.value.copy(filtro = filtro, cargando = true, fallo = false)
        viewModelScope.launch {
            try {
                val items = withContext(io) {
                    remotas.listarPorEstado(mios = true, estado = filtro.estado)
                }
                mutable.value = mutable.value.copy(cargando = false, folios = items)
            } catch (cancelada: CancellationException) {
                throw cancelada
            } catch (_: Exception) {
                mutable.value = mutable.value.copy(cargando = false, fallo = true)
            }
        }
    }

    fun elegirFiltro(filtro: FiltroHistorial) {
        if (filtro == mutable.value.filtro && !mutable.value.fallo) return
        cargar(filtro)
    }
}
