package com.example.msp_app.feature.garantias.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.msp_app.feature.garantias.application.DescartarRechazado
import com.example.msp_app.feature.garantias.application.DetalleDelFolio
import com.example.msp_app.feature.garantias.application.EstadoDeLaLectura
import com.example.msp_app.feature.garantias.application.LeerDetalleDeFolio
import com.example.msp_app.feature.garantias.application.ReintentarFolio
import com.example.msp_app.feature.garantias.di.GarantiasIoDispatcher
import com.example.msp_app.feature.garantias.domain.FalloDelServidor
import com.example.msp_app.feature.garantias.domain.port.CatalogoDeGarantiasPort
import com.example.msp_app.feature.garantias.domain.port.ColaDeComandosPort
import com.example.msp_app.feature.garantias.domain.port.GarantiasRemotasPort
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * El estado de descarga de una imagen de la línea de tiempo.
 */
sealed interface EstadoDeImagen {
    data object Cargando : EstadoDeImagen

    class Lista(val bytes: ByteArray) : EstadoDeImagen {
        override fun equals(other: Any?): Boolean =
            this === other || (other is Lista && bytes.contentEquals(other.bytes))

        override fun hashCode(): Int = bytes.contentHashCode()
    }

    data class Error(val mensaje: String) : EstadoDeImagen
}

/**
 * Lo que pinta el detalle de un folio.
 *
 * [detalle] es `null` sólo mientras carga o cuando la lectura misma reventó; un
 * folio que no existe, uno sin señal y uno rechazado se pintan igual, porque
 * [LeerDetalleDeFolio] siempre devuelve la verdad local (D5).
 */
data class DetalleDeFolioUiState(
    val cargando: Boolean = true,
    val detalle: DetalleDelFolio? = null,
    val fallo: Boolean = false,
    val soloLectura: Boolean = false,
    val imagenes: Map<String, EstadoDeImagen> = emptyMap(),
    val motivosNoEntrega: Map<String, String> = emptyMap(),
    val descartado: Boolean = false
)

/**
 * El detalle de un folio con su línea de tiempo.
 *
 * La referencia local llega por [GarantiasV2Rutas.ARG_FOLIO] y vive en el
 * `SavedStateHandle`: la cámara y el GPS pueden matar el proceso, y un destino
 * tiene que volver con su argumento intacto. No se reenvía la navegación a
 * parámetros del Composable porque el `NavHost` anidado ya la entrega por acá.
 */
@HiltViewModel
@Suppress("LongParameterList") // colaboradores del detalle y recuperación.
class DetalleDeFolioViewModel @Inject constructor(
    private val leerDetalle: LeerDetalleDeFolio,
    private val remotas: GarantiasRemotasPort,
    private val cola: ColaDeComandosPort,
    private val reintentarFolio: ReintentarFolio,
    private val descartarRechazado: DescartarRechazado,
    private val catalogo: CatalogoDeGarantiasPort,
    savedStateHandle: SavedStateHandle,
    @GarantiasIoDispatcher private val io: CoroutineDispatcher
) : ViewModel() {

    /** La referencia **local** del folio; es la llave de toda la pantalla. */
    val folioRef: String = checkNotNull(savedStateHandle.get<String>(GarantiasV2Rutas.ARG_FOLIO)) {
        "DetalleDeFolioViewModel sin ${GarantiasV2Rutas.ARG_FOLIO} en el SavedStateHandle"
    }

    private val soloLectura: Boolean =
        savedStateHandle.get<Boolean>(GarantiasV2Rutas.ARG_SOLO_LECTURA) ?: false

    private val mutable = MutableStateFlow(DetalleDeFolioUiState(soloLectura = soloLectura))
    val state: StateFlow<DetalleDeFolioUiState> = mutable.asStateFlow()

    init {
        observarCola()
    }

    private fun observarCola() {
        viewModelScope.launch {
            cola.observarDelFolio(folioRef)
                .map { lista -> lista.map { Triple(it.id, it.estado, it.folioId) } }
                .distinctUntilChanged()
                .drop(1)
                .collect { refrescarSinParpadeo() }
        }
    }

    /**
     * Vuelve a leer el folio.
     *
     * Una base que no abre no puede tumbar la composición: la compuerta del
     * grafo de `:app` compone esta pantalla con Room vacío y sin señal.
     */
    @Suppress("TooGenericExceptionCaught") // leer la base no puede tumbar el detalle.
    fun cargar() {
        mutable.value = mutable.value.copy(cargando = true, fallo = false)
        viewModelScope.launch {
            try {
                val detalle = withContext(io) { leerDetalle.ejecutar(folioRef) }
                val motivos = runCatching {
                    withContext(io) { catalogo.leer() }.motivosNoEntrega
                        .associate { it.codigo to it.etiqueta }
                }.getOrDefault(emptyMap())
                mutable.value = mutable.value.copy(
                    cargando = false,
                    detalle = detalle,
                    motivosNoEntrega = motivos
                )
                if (detalle.estado == EstadoDeLaLectura.DISPONIBLE) {
                    descargarImagenes(detalle)
                }
            } catch (cancelada: CancellationException) {
                throw cancelada
            } catch (_: Exception) {
                mutable.value = mutable.value.copy(cargando = false, fallo = true)
            }
        }
    }

    @Suppress("TooGenericExceptionCaught") // un refresco en segundo plano no borra lo visible.
    private suspend fun refrescarSinParpadeo() {
        try {
            val detalle = withContext(io) { leerDetalle.ejecutar(folioRef) }
            mutable.value = mutable.value.copy(cargando = false, detalle = detalle, fallo = false)
            if (detalle.estado == EstadoDeLaLectura.DISPONIBLE) {
                descargarImagenes(detalle)
            }
        } catch (cancelada: CancellationException) {
            throw cancelada
        } catch (_: Exception) {
            // Conserva el último estado visible.
        }
    }

    /** Devuelve a la cola los comandos detenidos del folio y vuelve a leer el detalle. */
    fun reintentar() {
        viewModelScope.launch {
            runCatching { withContext(io) { reintentarFolio.ejecutar(folioRef) } }
            cargar()
        }
    }

    /** Descarta los comandos rechazados del folio (sin reenviar) y refresca o cierra si era local. */
    fun descartar() {
        viewModelScope.launch {
            runCatching { withContext(io) { descartarRechazado.ejecutar(folioRef) } }
            val detalle = runCatching { withContext(io) { leerDetalle.ejecutar(folioRef) } }
                .getOrNull()
            if (detalle == null || detalle.estado == EstadoDeLaLectura.NO_ENCONTRADO) {
                mutable.value = mutable.value.copy(descartado = true)
            } else {
                mutable.value = mutable.value.copy(cargando = false, detalle = detalle)
            }
        }
    }

    fun descartadoNavegado() {
        mutable.value = mutable.value.copy(descartado = false)
    }

    @Suppress("TooGenericExceptionCaught") // una imagen caída no tumba el detalle.
    private fun descargarImagenes(detalle: DetalleDelFolio) {
        val folioId = detalle.detalle?.id?.takeIf { it.isNotBlank() } ?: return
        detalle.eventos.forEach { evento ->
            evento.imagenes.forEach { imagen ->
                if (mutable.value.imagenes[imagen.id] is EstadoDeImagen.Lista) return@forEach
                mutable.value = mutable.value.copy(
                    imagenes = mutable.value.imagenes + (imagen.id to EstadoDeImagen.Cargando)
                )
                viewModelScope.launch {
                    val estado = try {
                        val bytes = withContext(io) {
                            remotas.imagen(folioId, evento.id, imagen.id)
                        }
                        EstadoDeImagen.Lista(bytes)
                    } catch (cancelada: CancellationException) {
                        throw cancelada
                    } catch (fallo: FalloDelServidor) {
                        val mensaje = if (fallo.sinPermiso) {
                            TextosDeGarantias.SIN_PERMISO
                        } else {
                            TextosDeGarantias.ERROR_AL_CARGAR_IMAGEN
                        }
                        EstadoDeImagen.Error(mensaje)
                    } catch (_: Exception) {
                        EstadoDeImagen.Error(TextosDeGarantias.ERROR_AL_CARGAR_IMAGEN)
                    }
                    mutable.value = mutable.value.copy(
                        imagenes = mutable.value.imagenes + (imagen.id to estado)
                    )
                }
            }
        }
    }
}
