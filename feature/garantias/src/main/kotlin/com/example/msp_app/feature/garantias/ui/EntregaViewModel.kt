package com.example.msp_app.feature.garantias.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.msp_app.feature.garantias.application.EntregarGarantia
import com.example.msp_app.feature.garantias.application.FalloDeCaptura
import com.example.msp_app.feature.garantias.application.LeerDetalleDeFolio
import com.example.msp_app.feature.garantias.application.ResultadoDeCaptura
import com.example.msp_app.feature.garantias.di.GarantiasIoDispatcher
import com.example.msp_app.feature.garantias.domain.ReglasDeEntrega
import com.example.msp_app.feature.garantias.domain.model.Ubicacion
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
import kotlinx.coroutines.withTimeoutOrNull

/** Un artículo mostrado en la tarjeta "Se entrega". */
data class ArticuloDeEntregaUi(
    val descripcion: String,
    val detalleEtapa: String
)

/**
 * Lo que pinta la entrega sin firma (D7).
 *
 * Mientras [pidiendoUbicacion] está activo (hasta 30 s), el botón espera; si
 * llega el GPS o vence el tiempo, se habilita "Guardar entrega" y, si no hubo
 * ubicación, se muestra el aviso ámbar "Sin ubicación".
 *
 * [sePuedeEntregar] sale del servidor: `entregar` en las `acciones_disponibles`
 * del folio y folio de cliente. Mientras no se sepa (o sea `false`), no se
 * ofrecen ni "Guardar entrega" ni "No se pudo entregar".
 */
data class EntregaUiState(
    val subtitulo: String = "",
    val sePuedeEntregar: Boolean = false,
    val articulos: List<ArticuloDeEntregaUi> = emptyList(),
    val ubicacion: Ubicacion? = null,
    val pidiendoUbicacion: Boolean = true,
    val tiempoAgotadoUbicacion: Boolean = false,
    val guardando: Boolean = false,
    val fallo: FalloDeCaptura? = null,
    val falloTecnico: Boolean = false,
    val guardado: Boolean = false
)

/**
 * La entrega de un folio: sin firma, con GPS (timeout 30 s) y opción "No se pudo entregar".
 */
@HiltViewModel
class EntregaViewModel @Inject constructor(
    private val entregar: EntregarGarantia,
    private val leerDetalle: LeerDetalleDeFolio,
    private val ubicacionPort: UbicacionDeGarantiaPort,
    savedStateHandle: SavedStateHandle,
    @GarantiasIoDispatcher private val io: CoroutineDispatcher
) : ViewModel() {

    /** La referencia **local** del folio que se está entregando. */
    val folioRef: String = checkNotNull(savedStateHandle.get<String>(GarantiasV2Rutas.ARG_FOLIO)) {
        "EntregaViewModel sin ${GarantiasV2Rutas.ARG_FOLIO} en el SavedStateHandle"
    }

    private val mutable = MutableStateFlow(EntregaUiState())
    val state: StateFlow<EntregaUiState> = mutable.asStateFlow()

    /** Guarda si hay una lectura de GPS en vuelo, aparte del estado que se pinta. */
    private var pidiendo = false

    /**
     * Ya se encoló una entrega desde esta pantalla. No vuelve a `false` (a
     * diferencia de [EntregaUiState.guardado], que la ruta suelta al navegar):
     * un segundo toque nunca encola una segunda entrega.
     */
    private var yaEncolado = false

    init {
        cargarDetalle()
        if (ubicacionPort.tienePermiso()) pedirUbicacion()
    }

    @Suppress("TooGenericExceptionCaught") // cargar artículos es informativo; no bloquea entregar.
    private fun cargarDetalle() {
        viewModelScope.launch {
            val detalle = try {
                withContext(io) { leerDetalle.ejecutar(folioRef) }
            } catch (_: Exception) {
                return@launch
            }
            val folioTexto = detalle.detalle?.folio
                ?: detalle.folio?.folioId
                ?: detalle.folio?.id.orEmpty()
            val articulos = detalle.articulos.map {
                ArticuloDeEntregaUi(
                    descripcion = it.remoto.descripcion.ifBlank { it.remoto.clave },
                    detalleEtapa = TextosDeGarantias.etapa(
                        it.remoto.etapa
                    ).ifBlank { it.remoto.clave }
                )
            }
            mutable.value = mutable.value.copy(
                subtitulo = folioTexto,
                articulos = articulos,
                sePuedeEntregar = detalle.sePuedeEntregar
            )
        }
    }

    /**
     * Pide el GPS esperando hasta [ReglasDeEntrega.TIMEOUT_UBICACION_MS] (30 s).
     * Si no llega, deja guardar sin ubicación (D7).
     */
    fun pedirUbicacion() {
        if (pidiendo) return
        pidiendo = true
        mutable.value = mutable.value.copy(
            pidiendoUbicacion = true,
            tiempoAgotadoUbicacion = false,
            fallo = null
        )
        viewModelScope.launch {
            val ubicacion = withTimeoutOrNull(ReglasDeEntrega.TIMEOUT_UBICACION_MS) {
                ubicacionPort.ubicacionActual()
            }
            pidiendo = false
            mutable.value = mutable.value.copy(
                pidiendoUbicacion = false,
                ubicacion = ubicacion,
                tiempoAgotadoUbicacion = ubicacion == null
            )
        }
    }

    /** Encola la entrega sin firma (con la ubicación disponible o `null`). */
    @Suppress("TooGenericExceptionCaught") // escribir la cola no puede colgar la entrega.
    fun guardar() {
        val actual = mutable.value
        val bloqueado = actual.guardando ||
            actual.guardado ||
            yaEncolado ||
            !actual.sePuedeEntregar ||
            !ReglasDeEntrega.sePuedeEntregarSinFirma(actual.pidiendoUbicacion)
        if (bloqueado) return
        mutable.value = actual.copy(guardando = true, fallo = null, falloTecnico = false)
        viewModelScope.launch(NonCancellable) {
            val resultado = try {
                val ubicacionDeAhora = ubicacionPort.alGuardar(actual.ubicacion)
                withContext(io) { entregar.ejecutar(folioRef, ubicacionDeAhora) }
            } catch (_: Exception) {
                mutable.value = mutable.value.copy(guardando = false, falloTecnico = true)
                return@launch
            }
            mutable.value = when (resultado) {
                is ResultadoDeCaptura.Encolado -> {
                    yaEncolado = true
                    mutable.value.copy(guardando = false, guardado = true)
                }
                is ResultadoDeCaptura.Bloqueado ->
                    mutable.value.copy(guardando = false, fallo = resultado.fallo)
            }
        }
    }

    /** La ruta ya volvió al detalle; se suelta la señal para no repetirla. */
    fun guardadoNavegado() {
        mutable.value = mutable.value.copy(guardado = false)
    }
}
