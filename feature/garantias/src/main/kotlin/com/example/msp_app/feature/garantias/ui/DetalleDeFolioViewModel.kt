package com.example.msp_app.feature.garantias.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.msp_app.feature.garantias.application.CambiosDelFolio
import com.example.msp_app.feature.garantias.application.DescartarRechazados
import com.example.msp_app.feature.garantias.application.DetalleDelFolio
import com.example.msp_app.feature.garantias.application.EstadoDeLaLectura
import com.example.msp_app.feature.garantias.application.FalloDeCaptura
import com.example.msp_app.feature.garantias.application.FalloDeVentas
import com.example.msp_app.feature.garantias.application.LeerDetalleDeFolio
import com.example.msp_app.feature.garantias.application.LeerVentasDelCliente
import com.example.msp_app.feature.garantias.application.ReintentarFolio
import com.example.msp_app.feature.garantias.application.ResultadoDeCaptura
import com.example.msp_app.feature.garantias.application.VentasLeidas
import com.example.msp_app.feature.garantias.application.VincularVentaDeGarantia
import com.example.msp_app.feature.garantias.di.GarantiasIoDispatcher
import com.example.msp_app.feature.garantias.domain.FalloDelServidor
import com.example.msp_app.feature.garantias.domain.model.EstadoDeComando
import com.example.msp_app.feature.garantias.domain.model.Ubicacion
import com.example.msp_app.feature.garantias.domain.model.VentaDeGarantia
import com.example.msp_app.feature.garantias.domain.port.CambiosDeLaColaPort
import com.example.msp_app.feature.garantias.domain.port.CatalogoDeGarantiasPort
import com.example.msp_app.feature.garantias.domain.port.GarantiasRemotasPort
import com.example.msp_app.feature.garantias.domain.port.UbicacionDeGarantiaPort
import com.example.msp_app.feature.garantias.domain.port.alGuardar
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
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
    val folioDescartado: Boolean = false,
    val vinculacion: VinculacionUiState? = null
)

/**
 * La hoja "Vincular venta": las ventas del cliente que mandó el servidor y la
 * que el cobrador eligió. Una venta con garantía abierta no se puede elegir
 * (el servidor respondería 409 `warranty_sale_has_open_folio`).
 */
data class VinculacionUiState(
    val cargando: Boolean = true,
    val ventas: List<VentaDeGarantia> = emptyList(),
    val fallo: FalloDeVentas? = null,
    val ventaElegidaId: Int? = null,
    val guardando: Boolean = false,
    val falloDeCaptura: FalloDeCaptura? = null,
    val falloTecnico: Boolean = false,
    /** El GPS del cobrador: se pide solo al abrir la hoja; si no llega, se vincula igual. */
    val ubicacion: Ubicacion? = null,
    val pidiendoUbicacion: Boolean = true
)

/**
 * El detalle de un folio con su línea de tiempo.
 *
 * La referencia local llega por [GarantiasV2Rutas.ARG_FOLIO] y vive en el
 * `SavedStateHandle`: la cámara y el GPS pueden matar el proceso, y un destino
 * tiene que volver con su argumento intacto. No se reenvía la navegación a
 * parámetros del Composable porque el `NavHost` anidado ya la entrega por acá.
 *
 * ## La pantalla se refresca sola
 *
 * Antes el detalle se leía una vez al entrar: si el trabajador mandaba o el
 * servidor rechazaba un comando con la pantalla abierta, el cobrador seguía
 * viendo "pendiente". Ahora se observan los comandos del folio en Room
 * ([CambiosDeLaColaPort]) y, cuando alguno sale de `pendiente`, se vuelve a
 * leer el folio —también del servidor— sin tapar lo ya pintado con "Cargando".
 */
@HiltViewModel
// Parámetros: lectura, red, catálogo, salidas, vinculación, cola, argumento y
// dispatcher. Funciones: una por acción que la pantalla del detalle ofrece.
@Suppress("LongParameterList", "TooManyFunctions")
class DetalleDeFolioViewModel @Inject constructor(
    private val leerDetalle: LeerDetalleDeFolio,
    private val remotas: GarantiasRemotasPort,
    private val reintentarFolio: ReintentarFolio,
    private val descartarRechazados: DescartarRechazados,
    private val leerVentas: LeerVentasDelCliente,
    private val vincularVenta: VincularVentaDeGarantia,
    private val catalogo: CatalogoDeGarantiasPort,
    private val cambios: CambiosDeLaColaPort,
    private val ubicacionPort: UbicacionDeGarantiaPort,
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

    /**
     * La referencia local que se observa en la cola. Arranca con el argumento
     * y, si se entró por el `id` del servidor, pasa a la referencia local en
     * cuanto la lectura la conoce: los comandos se guardan con ésa.
     */
    private val refObservada = MutableStateFlow(folioRef)

    init {
        observarLaCola()
        observarLasFotos()
    }

    /**
     * Vuelve a leer el folio.
     *
     * Una base que no abre no puede tumbar la composición: la compuerta del
     * grafo de `:app` compone esta pantalla con Room vacío y sin señal.
     */
    fun cargar() = leer(mostrarCarga = true)

    /**
     * La lectura en curso. Cada lectura nueva cancela la anterior: el Flow de
     * la cola dispara una por cada comando que termina, y una lectura vieja que
     * contestara después pintaría un estado anterior encima del nuevo.
     */
    private var lectura: Job? = null

    @Suppress("TooGenericExceptionCaught") // leer la base no puede tumbar el detalle.
    private fun leer(mostrarCarga: Boolean) {
        if (mostrarCarga) mutable.value = mutable.value.copy(cargando = true, fallo = false)
        lectura?.cancel()
        lectura = viewModelScope.launch {
            try {
                val detalle = withContext(io) { leerDetalle.ejecutar(folioRef) }
                val motivos = runCatching {
                    withContext(io) { catalogo.leer() }.motivosNoEntrega
                        .associate { it.codigo to it.etiqueta }
                }.getOrDefault(emptyMap())
                mutable.value = mutable.value.copy(
                    cargando = false,
                    fallo = false,
                    detalle = detalle,
                    motivosNoEntrega = motivos
                )
                if (detalle.tieneFolioLocal) detalle.folio?.id?.let { refObservada.value = it }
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

    /**
     * Abre la hoja "Vincular venta" y lee las ventas del cliente del servidor.
     * Sólo si el detalle ofrece la acción: el servidor es quien decide.
     */
    fun abrirVinculacion() {
        val detalle = mutable.value.detalle ?: return
        if (!detalle.seOfreceVincular) return
        val clienteId = detalle.detalle?.clienteId ?: detalle.folio?.clienteId ?: return
        val capturado = (detalle.detalle?.ventaFolioCapturado ?: detalle.folio?.ventaFolio)
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
        mutable.value = mutable.value.copy(vinculacion = VinculacionUiState())
        viewModelScope.launch {
            // La venta que se capturó al abrir va primero: puede ser de cualquier
            // antigüedad y no salir en la lista general. Si esa lectura falla
            // (servidor sin la consulta, sin señal) la lista general sigue.
            val buscada = capturado?.let { folio ->
                (
                    withContext(
                        io
                    ) { leerVentas.ejecutarPorFolio(clienteId, folio) } as? VentasLeidas.Listas
                    )
                    ?.cliente?.ventas
                    ?.filter { it.folio.trim() == folio }
            }.orEmpty()
            val leidas = withContext(io) { leerVentas.ejecutar(clienteId) }
            val actual = mutable.value.vinculacion ?: return@launch
            mutable.value = mutable.value.copy(
                vinculacion = when {
                    leidas is VentasLeidas.Listas -> actual.copy(
                        cargando = false,
                        ventas = conLaBuscadaPrimero(buscada, leidas.cliente.ventas),
                        fallo = null
                    )
                    buscada.isNotEmpty() -> actual.copy(cargando = false, ventas = buscada, fallo = null)
                    leidas is VentasLeidas.Fallo -> actual.copy(cargando = false, fallo = leidas.fallo)
                    else -> actual
                }
            )
        }
    }

    private var pidiendoGps = false

    /** Pide el GPS de la hoja "Vincular venta" (al abrirla y al reintentar). */
    @Suppress("TooGenericExceptionCaught")
    fun pedirUbicacionDeVinculacion() {
        val hoja = mutable.value.vinculacion ?: return
        if (pidiendoGps) return
        pidiendoGps = true
        mutable.value = mutable.value.copy(vinculacion = hoja.copy(pidiendoUbicacion = true))
        viewModelScope.launch {
            val leida = try {
                ubicacionPort.ubicacionActual()
            } catch (cancelada: CancellationException) {
                throw cancelada
            } catch (_: Exception) {
                null
            }
            pidiendoGps = false
            val actual = mutable.value.vinculacion ?: return@launch
            mutable.value = mutable.value.copy(
                vinculacion = actual.copy(pidiendoUbicacion = false, ubicacion = leida)
            )
        }
    }

    fun cerrarVinculacion() {
        mutable.value = mutable.value.copy(vinculacion = null)
    }

    /** Marca la venta que se va a vincular; una con garantía abierta no se elige. */
    fun elegirVentaParaVincular(ventaId: Int) {
        val hoja = mutable.value.vinculacion ?: return
        val venta = hoja.ventas.firstOrNull { it.ventaId == ventaId } ?: return
        if (venta.garantiaAbierta != null) return
        mutable.value = mutable.value.copy(
            vinculacion = hoja.copy(ventaElegidaId = ventaId, falloDeCaptura = null)
        )
    }

    /** Encola "Vincular venta" y, ya encolada, cierra la hoja y relee el folio. */
    @Suppress("TooGenericExceptionCaught") // escribir la cola no puede colgar la hoja.
    fun vincular() {
        val hoja = mutable.value.vinculacion ?: return
        if (hoja.guardando) return
        val elegida = hoja.ventas.firstOrNull { it.ventaId == hoja.ventaElegidaId }
        mutable.value = mutable.value.copy(
            vinculacion = hoja.copy(guardando = true, falloDeCaptura = null, falloTecnico = false)
        )
        viewModelScope.launch(NonCancellable) {
            val resultado = try {
                // La ubicación de ese momento, no la de cuando se abrió la hoja.
                val ubicacionDeAhora = ubicacionPort.alGuardar(hoja.ubicacion)
                withContext(io) {
                    vincularVenta.ejecutar(
                        refObservada.value,
                        elegida?.ventaId ?: SIN_VENTA,
                        elegida?.folio.orEmpty(),
                        ubicacionDeAhora
                    )
                }
            } catch (cancelada: CancellationException) {
                throw cancelada
            } catch (_: Exception) {
                null
            }
            when (resultado) {
                is ResultadoDeCaptura.Encolado -> {
                    mutable.value = mutable.value.copy(vinculacion = null)
                    cargar()
                }
                is ResultadoDeCaptura.Bloqueado -> mutable.value = mutable.value.copy(
                    vinculacion = hoja.copy(guardando = false, falloDeCaptura = resultado.fallo)
                )
                null -> mutable.value = mutable.value.copy(
                    vinculacion = hoja.copy(guardando = false, falloTecnico = true)
                )
            }
        }
    }

    /** Devuelve a la cola lo detenido del folio y vuelve a leer el detalle. */
    fun reintentar() {
        viewModelScope.launch {
            runCatching { withContext(io) { reintentarFolio.ejecutar(refObservada.value) } }
            cargar()
        }
    }

    /**
     * Borra lo que el servidor rechazó (y lo que dependía de ello). Si era el
     * `abrir`, el folio deja de existir en el teléfono y la pantalla se cierra
     * con [DetalleDeFolioUiState.folioDescartado].
     */
    fun descartar() {
        viewModelScope.launch {
            val descarte = runCatching {
                withContext(io) { descartarRechazados.ejecutar(refObservada.value) }
            }.getOrNull()
            if (descarte?.folioEliminado == true) {
                mutable.value = mutable.value.copy(folioDescartado = true)
            } else {
                cargar()
            }
        }
    }

    /**
     * Relee el folio cuando un comando suyo **termina**: estaba `pendiente` y
     * ya no (enviado, rechazado, detenido o descartado). Lo que pase en otros
     * folios o un `anotarIntento` que no cambia el estado no dispara nada.
     *
     * Una base que no abre no tumba la pantalla: el `catch` deja de observar y
     * el detalle se queda con lo último que leyó, como antes.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun observarLaCola() {
        viewModelScope.launch {
            var anterior: Map<Long, EstadoDeComando>? = null
            var refAnterior: String? = null
            refObservada
                .flatMapLatest { ref -> cambios.delFolio(ref).map { ref to it } }
                .distinctUntilChanged()
                .catch { /* sin base no hay refresco; queda lo último leído */ }
                .collect { (ref, actual) ->
                    val previo = anterior.takeIf { ref == refAnterior }
                    anterior = actual
                    refAnterior = ref
                    if (previo != null && CambiosDelFolio.terminoAlguno(previo, actual)) {
                        leer(mostrarCarga = false)
                    }
                }
        }
    }

    /**
     * Una foto que termina de subir baja el "Por enviar" del detalle: se relee
     * cuando la cuenta de fotos pendientes **baja** (subir una no la sube).
     */
    private fun observarLasFotos() {
        viewModelScope.launch {
            var anterior: Int? = null
            cambios.fotosPendientes()
                .catch { /* sin base no hay refresco; queda lo último leído */ }
                .collect { actual ->
                    val previo = anterior
                    anterior = actual
                    if (previo != null && actual < previo) leer(mostrarCarga = false)
                }
        }
    }

    private companion object {
        /** Sin venta elegida: el caso de uso lo bloquea con `SIN_VENTA_ELEGIDA`. */
        const val SIN_VENTA = 0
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

/** La venta buscada por su folio va primero y no se repite si también sale en la lista. */
private fun conLaBuscadaPrimero(
    buscada: List<VentaDeGarantia>,
    lista: List<VentaDeGarantia>
): List<VentaDeGarantia> =
    buscada + lista.filter { venta -> buscada.none { it.ventaId == venta.ventaId } }
