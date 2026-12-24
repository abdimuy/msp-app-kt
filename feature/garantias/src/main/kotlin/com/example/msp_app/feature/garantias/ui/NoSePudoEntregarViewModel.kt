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
import com.example.msp_app.feature.garantias.domain.port.alGuardar
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Estado de la pantalla "No se pudo entregar".
 *
 * Los motivos salen **sólo** del catálogo `motivos_no_entrega` del servidor.
 * Sin catálogo ([sinCatalogo]) no hay motivos que ofrecer y no se registra: el
 * teléfono no inventa valores (D2).
 */
data class NoSePudoEntregarUiState(
    val cargando: Boolean = true,
    val motivos: List<MotivoNoEntrega> = emptyList(),
    val motivoElegido: String? = null,
    val nota: String = "",
    val guardando: Boolean = false,
    val fallo: FalloDeCaptura? = null,
    val falloTecnico: Boolean = false,
    val registrado: Boolean = false,
    val ubicacion: Ubicacion? = null,
    val pidiendoUbicacion: Boolean = true
) {
    /** Ya se leyó el catálogo y no trae motivos. */
    val sinCatalogo: Boolean
        get() = !cargando && motivos.isEmpty()

    /** Hace falta un motivo elegido del catálogo. */
    val sePuedeRegistrar: Boolean
        get() = motivoElegido != null && !guardando && !registrado
}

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

    private var pidiendoGps = false

    init {
        cargarMotivos()
        if (ubicacionPort.tienePermiso()) pedirUbicacion()
    }

    @Suppress("TooGenericExceptionCaught")
    private fun cargarMotivos() {
        viewModelScope.launch {
            val leido = try {
                withContext(io) { catalogo.leer() }
            } catch (_: Exception) {
                CatalogoDeGarantias.SIN_CATALOGO
            }
            // Sin preselección: el cobrador elige el motivo. Preseleccionar el
            // primero registraba ese motivo aunque nadie lo hubiera escogido.
            mutable.value = mutable.value.copy(
                cargando = false,
                motivos = leido.motivosNoEntrega
            )
        }
    }

    /** Pide el GPS (se llama al abrir y al reintentar): sin él se registra igual. */
    @Suppress("TooGenericExceptionCaught")
    fun pedirUbicacion() {
        if (pidiendoGps) return
        pidiendoGps = true
        mutable.value = mutable.value.copy(pidiendoUbicacion = true)
        viewModelScope.launch {
            val leida = try {
                ubicacionPort.ubicacionActual()
            } catch (_: Exception) {
                null
            }
            pidiendoGps = false
            mutable.value = mutable.value.copy(pidiendoUbicacion = false, ubicacion = leida)
        }
    }

    fun elegirMotivo(codigo: String) {
        mutable.value = mutable.value.copy(motivoElegido = codigo, fallo = null)
    }

    fun cambiarNota(valor: String) {
        mutable.value = mutable.value.copy(nota = valor, fallo = null)
    }

    /**
     * Ya se encoló un "No se pudo entregar" desde esta pantalla. No vuelve a
     * `false` (a diferencia de [NoSePudoEntregarUiState.registrado], que la ruta
     * suelta al navegar): un toque tardío nunca encola un segundo registro.
     */
    private var yaRegistrado = false

    @Suppress("TooGenericExceptionCaught")
    fun registrar() {
        val actual = mutable.value
        if (actual.guardando || actual.registrado || yaRegistrado) return
        val motivo = actual.motivoElegido
        if (motivo == null) {
            mutable.value = actual.copy(fallo = FalloDeCaptura.SIN_MOTIVO)
            return
        }
        mutable.value = actual.copy(guardando = true, fallo = null, falloTecnico = false)
        viewModelScope.launch(NonCancellable) {
            val resultado = try {
                val ubicacionDeAhora = ubicacionPort.alGuardar(actual.ubicacion)
                withContext(io) {
                    registrar.ejecutar(
                        folioRef = folioRef,
                        motivo = motivo,
                        nota = actual.nota,
                        ubicacion = ubicacionDeAhora
                    )
                }
            } catch (_: Exception) {
                mutable.value = mutable.value.copy(guardando = false, falloTecnico = true)
                return@launch
            }
            mutable.value = when (resultado) {
                is ResultadoDeCaptura.Encolado -> {
                    yaRegistrado = true
                    mutable.value.copy(guardando = false, registrado = true)
                }
                is ResultadoDeCaptura.Bloqueado ->
                    mutable.value.copy(guardando = false, fallo = resultado.fallo)
            }
        }
    }

    fun registradoNavegado() {
        mutable.value = mutable.value.copy(registrado = false)
    }
}
