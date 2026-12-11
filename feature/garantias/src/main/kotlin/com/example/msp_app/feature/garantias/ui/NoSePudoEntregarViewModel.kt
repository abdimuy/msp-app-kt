package com.example.msp_app.feature.garantias.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.msp_app.feature.garantias.application.FalloDeCaptura
import com.example.msp_app.feature.garantias.application.RegistrarNoEntregado
import com.example.msp_app.feature.garantias.application.ResultadoDeCaptura
import com.example.msp_app.feature.garantias.di.GarantiasIoDispatcher
import com.example.msp_app.feature.garantias.domain.model.CatalogoDeGarantias
import com.example.msp_app.feature.garantias.domain.model.MotivoNoEntrega
import com.example.msp_app.feature.garantias.domain.model.Ubicacion
import com.example.msp_app.feature.garantias.domain.port.CatalogoDeGarantiasPort
import com.example.msp_app.feature.garantias.domain.port.UbicacionDeGarantiaPort
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Estado de la pantalla "No se pudo entregar". */
data class NoSePudoEntregarUiState(
    val motivos: List<MotivoNoEntrega> = CatalogoDeGarantias.MOTIVOS_NO_ENTREGA_RESPALDO,
    val motivoElegido: String = CatalogoDeGarantias.MOTIVOS_NO_ENTREGA_RESPALDO.first().codigo,
    val nota: String = "",
    val guardando: Boolean = false,
    val fallo: FalloDeCaptura? = null,
    val falloTecnico: Boolean = false,
    val registrado: Boolean = false
)

/**
 * Registra "No se pudo entregar" (`POST /v2/garantias/{id}/no-entregado`) con
 * motivo del catálogo `motivos_no_entrega`, nota opcional y ubicación opcional.
 */
@HiltViewModel
class NoSePudoEntregarViewModel @Inject constructor(
    private val registrar: RegistrarNoEntregado,
    private val catalogo: CatalogoDeGarantiasPort,
    private val ubicacionPort: UbicacionDeGarantiaPort,
    savedStateHandle: SavedStateHandle,
    @GarantiasIoDispatcher private val io: CoroutineDispatcher
) : ViewModel() {

    val folioRef: String = checkNotNull(savedStateHandle.get<String>(GarantiasV2Rutas.ARG_FOLIO)) {
        "NoSePudoEntregarViewModel sin ${GarantiasV2Rutas.ARG_FOLIO} en el SavedStateHandle"
    }

    private val mutable = MutableStateFlow(NoSePudoEntregarUiState())
    val state: StateFlow<NoSePudoEntregarUiState> = mutable.asStateFlow()

    private var ubicacion: Ubicacion? = null

    init {
        cargarMotivos()
        pedirUbicacion()
    }

    @Suppress("TooGenericExceptionCaught")
    private fun cargarMotivos() {
        viewModelScope.launch {
            val leido = try {
                withContext(io) { catalogo.leer() }
            } catch (_: Exception) {
                CatalogoDeGarantias.SIN_CATALOGO
            }
            val motivos = leido.motivosNoEntrega.ifEmpty {
                CatalogoDeGarantias.MOTIVOS_NO_ENTREGA_RESPALDO
            }
            mutable.value = mutable.value.copy(
                motivos = motivos,
                motivoElegido = motivos.first().codigo
            )
        }
    }

    @Suppress("TooGenericExceptionCaught")
    private fun pedirUbicacion() {
        viewModelScope.launch {
            ubicacion = try {
                ubicacionPort.ubicacionActual()
            } catch (_: Exception) {
                null
            }
        }
    }

    fun elegirMotivo(codigo: String) {
        mutable.value = mutable.value.copy(motivoElegido = codigo, fallo = null)
    }

    fun cambiarNota(valor: String) {
        mutable.value = mutable.value.copy(nota = valor, fallo = null)
    }

    @Suppress("TooGenericExceptionCaught")
    fun registrar() {
        val actual = mutable.value
        if (actual.guardando) return
        mutable.value = actual.copy(guardando = true, fallo = null, falloTecnico = false)
        viewModelScope.launch {
            val resultado = try {
                withContext(io) {
                    registrar.ejecutar(
                        folioRef = folioRef,
                        motivo = actual.motivoElegido,
                        nota = actual.nota,
                        ubicacion = ubicacion
                    )
                }
            } catch (_: Exception) {
                mutable.value = mutable.value.copy(guardando = false, falloTecnico = true)
                return@launch
            }
            mutable.value = when (resultado) {
                is ResultadoDeCaptura.Encolado ->
                    mutable.value.copy(guardando = false, registrado = true)
                is ResultadoDeCaptura.Bloqueado ->
                    mutable.value.copy(guardando = false, fallo = resultado.fallo)
            }
        }
    }

    fun registradoNavegado() {
        mutable.value = mutable.value.copy(registrado = false)
    }
}
