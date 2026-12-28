package com.example.msp_app.feature.garantias.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.msp_app.core.common.time.AppClock
import com.example.msp_app.feature.garantias.application.AbrirFolioDeGarantia
import com.example.msp_app.feature.garantias.application.FalloDeCaptura
import com.example.msp_app.feature.garantias.application.FalloDeVentas
import com.example.msp_app.feature.garantias.application.LeerVentasDelCliente
import com.example.msp_app.feature.garantias.application.ResultadoDeCaptura
import com.example.msp_app.feature.garantias.application.VentasLeidas
import com.example.msp_app.feature.garantias.di.GarantiasIoDispatcher
import com.example.msp_app.feature.garantias.di.GarantiasReloj
import com.example.msp_app.feature.garantias.domain.UnaGarantiaPorVenta
import com.example.msp_app.feature.garantias.domain.model.AperturaDeGarantia
import com.example.msp_app.feature.garantias.domain.model.ArticuloNuevo
import com.example.msp_app.feature.garantias.domain.model.ClienteConVentas
import com.example.msp_app.feature.garantias.domain.model.ClienteDeGarantia
import com.example.msp_app.feature.garantias.domain.model.GarantiaAbierta
import com.example.msp_app.feature.garantias.domain.model.OrigenDeFolio
import com.example.msp_app.feature.garantias.domain.model.Ubicacion
import com.example.msp_app.feature.garantias.domain.model.VentaDeGarantia
import com.example.msp_app.feature.garantias.domain.port.ClientesDeGarantiaPort
import com.example.msp_app.feature.garantias.domain.port.FoliosSeguidosPort
import com.example.msp_app.feature.garantias.domain.port.UbicacionDeGarantiaPort
import com.example.msp_app.feature.garantias.domain.port.alGuardar
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Lo que pinta el formulario de "abrir folio".
 *
 * De cliente: [clientes] son las coincidencias de la búsqueda en el padrón;
 * al elegir uno se leen sus ventas del servidor ([ventasDelCliente]) con sus
 * artículos, vigencia, estado de cuenta y garantía abierta. El teléfono no
 * calcula ninguno de esos datos.
 *
 * [garantiaAbiertaAlGuardar] es el folio que el servidor reportó abierto para la
 * venta justo al guardar: la pantalla lo muestra con "Ver folio" en lugar de
 * abrir otro (la misma regla que el 409 `warranty_sale_has_open_folio`).
 *
 * [folioCreado] es la referencia local del folio recién encolado: la pantalla la
 * consume una sola vez para navegar a su detalle y la limpia con
 * [AbrirFolioViewModel.folioNavegado].
 */
data class AbrirFolioUiState(
    val origen: OrigenDeFolio = OrigenDeFolio.CLIENTE,
    val descripcion: String = "",
    val claveDelArticulo: String = "",
    val descripcionDelArticulo: String = "",
    val busquedaDeCliente: String = "",
    val clientes: List<ClienteDeGarantia> = emptyList(),
    val clienteElegido: ClienteDeGarantia? = null,
    val cargandoVentas: Boolean = false,
    val ventasDelCliente: ClienteConVentas? = null,
    val falloDeVentas: FalloDeVentas? = null,
    val ventaElegidaId: Int? = null,
    val articulosSeleccionados: Set<Int> = emptySet(),
    val calle: String = "",
    val garantiaAbiertaAlGuardar: GarantiaAbierta? = null,
    val guardando: Boolean = false,
    val fallo: FalloDeCaptura? = null,
    val falloTecnico: Boolean = false,
    val folioCreado: String? = null,
    val ventaFolioLocal: String? = null,
    val ventaFueraDeLista: Boolean = false,
    val sinVenta: Boolean = false,
    val desdeVentaLocal: Boolean = false,
    val ventaFecha: String? = null,
    val desdeCliente: Boolean = false,
    /** El GPS del cobrador: se pide solo al abrir; si no llega, se registra igual. */
    val ubicacion: Ubicacion? = null,
    val pidiendoUbicacion: Boolean = true
) {
    /** Sin ubicación: no bloquea, la pantalla avisa que la oficina lo verá. */
    val sinUbicacion: Boolean
        get() = ubicacion == null && !pidiendoUbicacion

    /** El cliente (y la venta, si la hay) vienen del detalle: no se cambian ni se buscan. */
    val entradaFija: Boolean
        get() = desdeVentaLocal || desdeCliente

    /**
     * La captura se abrió desde el detalle de un cliente con "No está en el
     * teléfono": garantía de ese cliente, sin venta (se vincula después), con el
     * artículo escrito a mano. Sin pestañas, sin búsqueda y sin "Cambiar".
     */
    val entradaDeCliente: Boolean
        get() = desdeCliente && clienteElegido != null

    /** La venta elegida, tal como la mandó el servidor. */
    val ventaElegida: VentaDeGarantia?
        get() = ventasDelCliente?.ventas?.firstOrNull { it.ventaId == ventaElegidaId }

    /**
     * El folio se abre sin la lista del servidor: la venta es la del detalle
     * ([ventaFolioLocal], que no salió en la lista o no se pudo leer) o el
     * cobrador eligió [sinVenta]. Los artículos se escriben a mano.
     */
    val capturaLibre: Boolean
        get() = origen == OrigenDeFolio.CLIENTE &&
            clienteElegido != null &&
            ventaElegida == null &&
            !cargandoVentas &&
            (sinVenta || ventaFueraDeLista)

    /**
     * La captura se abrió desde el detalle de una venta: siempre es una
     * garantía de ese cliente y esa venta, sin pestañas de origen, sin cambiar
     * de cliente y sin "Sin venta". El nombre sale del teléfono.
     */
    val entradaDeVenta: Boolean
        get() = desdeVentaLocal && ventaFolioLocal != null

    /** El nombre que se ve en el encabezado: el del teléfono, o el del servidor si faltó. */
    val nombreDelCliente: String
        get() = clienteElegido?.nombre?.ifBlank { null }
            ?: ventasDelCliente?.nombre.orEmpty()

    /** La venta del detalle se ofrece como opción cuando no hay lista que la nombre. */
    val ofreceLaVentaLocal: Boolean
        get() = ventaFueraDeLista && ventaFolioLocal != null

    /** Nada de la vigencia se leyó: la oficina la revisa. */
    val vigenciaEnOficina: Boolean
        get() = capturaLibre && !sinVenta
}

/**
 * El alta de un folio de garantía: `abrir_folio` y sus artículos.
 *
 * ## Las reglas son del servidor
 *
 * Las ventas del cliente, sus artículos, la vigencia, el estado de cuenta y si
 * la venta ya tiene una garantía abierta salen de
 * `GET /v2/garantias/clientes/{cliente_id}/ventas`. El ViewModel sólo guarda la
 * elección del cobrador (venta y artículos) y arma la apertura con ella.
 *
 * ## Una garantía abierta por venta
 *
 * Una venta con garantía abierta no se puede elegir: la pantalla ofrece "Ver
 * folio". Como el folio pudo abrirse desde otro teléfono entre que se leyó la
 * lista y se guardó, [guardar] vuelve a leer las ventas antes de encolar; si no
 * hay señal (o tarda más de [ESPERA_DE_CONFIRMACION_MS]) se encola igual y la
 * cola rechaza el 409 con el mensaje del servidor.
 *
 * ## Sin la lista del servidor
 *
 * Desde el detalle de una venta del teléfono ([abrirDesdeVentaLocal]) el
 * folio se abre aunque no haya lista: si el servidor la entrega y trae esa
 * venta, se usa tal cual (venta, artículos, vigencia); si no hay señal, tarda
 * más de [ESPERA_DE_LA_LISTA_MS] o la venta no sale entre las que publica, el
 * folio viaja con el folio de la venta (`venta_folio`) y los artículos que el
 * cobrador escribe. Desde la búsqueda de cliente, "Sin venta" ([elegirSinVenta])
 * abre el folio sin venta y se vincula después.
 *
 * ## La búsqueda de cliente no bloquea
 *
 * [buscarClientes] corre en el despachador de E/S y descarta su resultado si la
 * consulta cambió mientras viajaba: una búsqueda vieja no puede pisar a una
 * nueva. Lo mismo la lectura de ventas si el cobrador cambió de cliente.
 */
@HiltViewModel
@Suppress("TooManyFunctions") // una función por control de la captura.
class AbrirFolioViewModel @Inject constructor(
    private val abrirFolio: AbrirFolioDeGarantia,
    private val clientes: ClientesDeGarantiaPort,
    private val leerVentas: LeerVentasDelCliente,
    private val folios: FoliosSeguidosPort,
    private val ubicacionPort: UbicacionDeGarantiaPort,
    @GarantiasIoDispatcher private val io: CoroutineDispatcher,
    @GarantiasReloj private val reloj: AppClock = AppClock.System
) : ViewModel() {

    private val mutable = MutableStateFlow(AbrirFolioUiState())
    val state: StateFlow<AbrirFolioUiState> = mutable.asStateFlow()

    private var pidiendoGps = false

    /** Cuándo se leyó la lista de ventas del servidor (null si no se pudo). */
    private var ventasLeidasEn: java.time.Instant? = null

    init {
        // Sin permiso se queda en "Buscando…" hasta que la ruta pida de nuevo.
        if (ubicacionPort.tienePermiso()) pedirUbicacion()
    }

    /** Pide el GPS (al abrir la captura y al reintentar). Sin él se registra igual. */
    @Suppress("TooGenericExceptionCaught")
    fun pedirUbicacion() {
        if (pidiendoGps) return
        pidiendoGps = true
        mutable.value = mutable.value.copy(pidiendoUbicacion = true)
        viewModelScope.launch {
            val leida = try {
                ubicacionPort.ubicacionActual()
            } catch (cancelada: CancellationException) {
                throw cancelada
            } catch (_: Exception) {
                null
            }
            pidiendoGps = false
            mutable.value = mutable.value.copy(pidiendoUbicacion = false, ubicacion = leida)
        }
    }

    fun elegirOrigen(origen: OrigenDeFolio) {
        if (mutable.value.entradaFija) return
        mutable.value = mutable.value.copy(origen = origen, fallo = null)
    }

    fun cambiarDescripcion(valor: String) {
        mutable.value = mutable.value.copy(descripcion = valor)
    }

    fun cambiarClaveDelArticulo(valor: String) {
        mutable.value = mutable.value.copy(claveDelArticulo = valor)
    }

    fun cambiarDescripcionDelArticulo(valor: String) {
        mutable.value = mutable.value.copy(descripcionDelArticulo = valor)
    }

    fun cambiarCalle(valor: String) {
        mutable.value = mutable.value.copy(calle = valor)
    }

    /** Busca por nombre y deja las coincidencias en [AbrirFolioUiState.clientes]. */
    fun cambiarBusqueda(valor: String) {
        if (mutable.value.entradaFija) return
        mutable.value = mutable.value.copy(busquedaDeCliente = valor, clienteElegido = null)
        buscarClientes(valor)
    }

    /** El cobrador eligió un cliente: se leen sus ventas del servidor. */
    fun elegirCliente(cliente: ClienteDeGarantia) {
        mutable.value = mutable.value.copy(
            clienteElegido = cliente,
            busquedaDeCliente = cliente.nombre,
            clientes = emptyList(),
            ventasDelCliente = null,
            ventaElegidaId = null,
            articulosSeleccionados = emptySet(),
            garantiaAbiertaAlGuardar = null,
            falloDeVentas = null,
            ventaFolioLocal = null,
            ventaFueraDeLista = false,
            sinVenta = false,
            fallo = null
        )
        cargarVentas(cliente.clienteId, ventaPreferida = null)
    }

    /**
     * Abre el formulario con cliente y venta ya elegidos (desde la ficha del
     * cliente). El nombre llega con la respuesta del servidor.
     */
    fun abrirDesdeVenta(clienteId: Int, ventaId: Int) {
        if (mutable.value.clienteElegido?.clienteId == clienteId) return
        mutable.value = AbrirFolioUiState(
            origen = OrigenDeFolio.CLIENTE,
            clienteElegido = ClienteDeGarantia(clienteId = clienteId, nombre = ""),
            ventaElegidaId = ventaId
        )
        cargarVentas(clienteId, ventaPreferida = ventaId)
    }

    /**
     * Abre el formulario desde el detalle de una venta **del teléfono**: se
     * conocen el cliente y el folio de la venta, no su `venta_id` del servidor.
     * La lista del servidor se intenta, pero no se exige (ver el KDoc).
     */
    fun abrirDesdeVentaLocal(
        clienteId: Int,
        ventaFolio: String,
        clienteNombre: String = "",
        ventaFecha: String? = null
    ) {
        val estado = mutable.value
        val folio = ventaFolio.trim()
        if (estado.clienteElegido?.clienteId == clienteId && estado.ventaFolioLocal == folio) return
        mutable.value = AbrirFolioUiState(
            origen = OrigenDeFolio.CLIENTE,
            clienteElegido = ClienteDeGarantia(clienteId = clienteId, nombre = clienteNombre.trim()),
            ventaFolioLocal = folio,
            desdeVentaLocal = true,
            ventaFecha = ventaFecha?.takeIf { it.isNotBlank() }
        )
        cargarVentas(clienteId, ventaPreferida = null, ventaFolio = folio)
        // Lo que el teléfono sigue en Room vale sin señal: si la venta ya tiene una
        // garantía iniciada aquí, se dice de entrada y no se deja registrar otra.
        viewModelScope.launch {
            // Con señal manda el servidor: se espera (poco) a que la lista diga si la
            // garantía local ya se cerró.
            withTimeoutOrNull(ESPERA_DE_LA_LISTA_MS) { mutable.first { !it.cargandoVentas } }
            val existente = garantiaDelTelefono(clienteId, folio)
            if (mutable.value.ventaFolioLocal == folio) {
                mutable.value = mutable.value.copy(garantiaAbiertaAlGuardar = existente)
            }
        }
    }

    /**
     * La garantía que este teléfono ya sigue para la venta [ventaFolio] (por
     * enviar o abierta; las rechazadas no cuentan), o `null`. Es la mitad de la
     * regla "una garantía por venta" que no depende de la señal.
     */
    private suspend fun garantiaDelTelefono(clienteId: Int, ventaFolio: String): GarantiaAbierta? =
        withContext(io) { folios.delaVenta(clienteId, ventaFolio).first() }?.takeIf { local ->
            val delServidor = mutable.value.ventasDelCliente?.ventas
                ?.firstOrNull { it.folio.trim() == ventaFolio.trim() }
            UnaGarantiaPorVenta.bloquea(local, delServidor, ventasLeidasEn)
        }?.let { local ->
            GarantiaAbierta(
                id = local.id,
                folio = if (local.folioId == null) "por enviar" else "abierta"
            )
        }

    /**
     * Abre el formulario desde el detalle de un cliente cuando la venta no está
     * en el teléfono: cliente preelegido, sin venta y con el artículo a mano. El
     * nombre sale del teléfono; las ventas se leen sólo para saber si el cliente
     * necesita la calle.
     */
    fun abrirSinVentaDeCliente(clienteId: Int, clienteNombre: String = "") {
        val estado = mutable.value
        if (estado.desdeCliente && estado.clienteElegido?.clienteId == clienteId) return
        mutable.value = AbrirFolioUiState(
            origen = OrigenDeFolio.CLIENTE,
            clienteElegido = ClienteDeGarantia(clienteId = clienteId, nombre = clienteNombre.trim()),
            sinVenta = true,
            desdeCliente = true
        )
        cargarVentas(clienteId, ventaPreferida = null)
    }

    /** "Sin venta · se vincula después": el folio se abre con el cliente solo. */
    fun elegirSinVenta() {
        if (mutable.value.entradaFija) return
        mutable.value = mutable.value.copy(
            sinVenta = true,
            ventaElegidaId = null,
            articulosSeleccionados = emptySet(),
            garantiaAbiertaAlGuardar = null,
            fallo = null
        )
    }

    /** Vuelve a la venta del detalle cuando no hay lista que la nombre. */
    fun elegirLaVentaLocal() {
        if (mutable.value.ventaFolioLocal == null) return
        mutable.value = mutable.value.copy(
            sinVenta = false,
            ventaElegidaId = null,
            articulosSeleccionados = emptySet(),
            fallo = null
        )
    }

    /** Vuelve a pedir las ventas después de un fallo ("Volver a cargar"). */
    fun recargarVentas() {
        val cliente = mutable.value.clienteElegido ?: return
        cargarVentas(
            cliente.clienteId,
            ventaPreferida = mutable.value.ventaElegidaId,
            ventaFolio = mutable.value.ventaFolioLocal
        )
    }

    /** Limpia el cliente elegido para buscar otro ("Cambiar"). */
    fun cambiarCliente() {
        if (mutable.value.entradaFija) return
        mutable.value = mutable.value.copy(
            clienteElegido = null,
            cargandoVentas = false,
            ventasDelCliente = null,
            falloDeVentas = null,
            ventaElegidaId = null,
            articulosSeleccionados = emptySet(),
            calle = "",
            garantiaAbiertaAlGuardar = null,
            busquedaDeCliente = "",
            clientes = emptyList(),
            fallo = null,
            ventaFolioLocal = null,
            ventaFueraDeLista = false,
            sinVenta = false
        )
    }

    /** Elige una venta. Una venta con garantía abierta no se elige: se ve su folio. */
    fun elegirVenta(ventaId: Int) {
        val venta = mutable.value.ventasDelCliente?.ventas?.firstOrNull { it.ventaId == ventaId }
            ?: return
        if (venta.garantiaAbierta != null) return
        mutable.value = mutable.value.copy(
            ventaElegidaId = ventaId,
            sinVenta = false,
            articulosSeleccionados = seleccionInicial(venta),
            garantiaAbiertaAlGuardar = null,
            fallo = null
        )
    }

    /** Marca o desmarca un artículo con falla de la venta elegida. */
    fun alternarArticulo(articuloId: Int) {
        val actuales = mutable.value.articulosSeleccionados
        mutable.value = mutable.value.copy(
            articulosSeleccionados = if (articuloId in actuales) {
                actuales - articuloId
            } else {
                actuales + articuloId
            },
            fallo = null
        )
    }

    /**
     * Encola el folio y sus artículos.
     *
     * El caso de uso ya valida el contrato del servidor; acá sólo se traduce el
     * resultado a estado. Una base que no abre no puede dejar el formulario
     * colgado con "Guardando": se anota como fallo técnico.
     */
    @Suppress("TooGenericExceptionCaught") // escribir la cola no puede colgar el formulario.
    fun guardar() {
        val actual = mutable.value
        if (actual.guardando) return
        mutable.value = actual.copy(
            guardando = true,
            fallo = null,
            falloTecnico = false,
            garantiaAbiertaAlGuardar = null
        )
        viewModelScope.launch(NonCancellable) {
            if (actual.origen == OrigenDeFolio.CLIENTE && ventaYaTieneGarantiaEnElTelefono(actual)) {
                return@launch
            }
            if (actual.origen == OrigenDeFolio.CLIENTE && ventaYaTieneGarantia(actual)) {
                return@launch
            }
            val resultado = try {
                // La ubicación de ese momento, no la de cuando se abrió la captura.
                val ubicacionDeAhora = ubicacionPort.alGuardar(actual.ubicacion)
                withContext(io) {
                    abrirFolio.ejecutar(apertura(actual).copy(ubicacion = ubicacionDeAhora))
                }
            } catch (_: Exception) {
                mutable.value = mutable.value.copy(guardando = false, falloTecnico = true)
                return@launch
            }
            mutable.value = when (resultado) {
                is ResultadoDeCaptura.Encolado ->
                    mutable.value.copy(guardando = false, folioCreado = resultado.folioRef)
                is ResultadoDeCaptura.Bloqueado ->
                    mutable.value.copy(guardando = false, fallo = resultado.fallo)
            }
        }
    }

    /** La pantalla ya navegó al detalle; se suelta la referencia para no repetir. */
    fun folioNavegado() {
        mutable.value = mutable.value.copy(folioCreado = null)
    }

    /**
     * Lee las ventas. Con [ventaFolio] (la venta del detalle) la espera es
     * corta y un fallo no bloquea: el folio se abre con el `venta_folio`.
     */
    private fun cargarVentas(clienteId: Int, ventaPreferida: Int?, ventaFolio: String? = null) {
        mutable.value = mutable.value.copy(cargandoVentas = true, falloDeVentas = null)
        viewModelScope.launch {
            val leidas = if (ventaFolio == null) {
                withContext(io) { leerVentas.ejecutar(clienteId) }
            } else {
                withTimeoutOrNull(ESPERA_DE_LA_LISTA_MS) {
                    withContext(io) { leerVentas.ejecutar(clienteId) }
                } ?: VentasLeidas.Fallo(FalloDeVentas.SIN_SENAL)
            }
            if (mutable.value.clienteElegido?.clienteId != clienteId) return@launch
            mutable.value = when (leidas) {
                is VentasLeidas.Listas -> {
                    ventasLeidasEn = reloj.now()
                    conVentas(leidas.cliente, ventaPreferida, ventaFolio)
                }
                is VentasLeidas.Fallo -> mutable.value.copy(
                    cargandoVentas = false,
                    falloDeVentas = leidas.fallo,
                    ventaFueraDeLista = ventaFolio != null && leidas.fallo != FalloDeVentas.SIN_PERMISO
                )
            }
        }
    }

    /**
     * Deja elegida la venta preferida si se puede abrir; si no, la primera que
     * no tenga garantía abierta. La venta preferida con garantía abierta queda
     * sin elegir: la pantalla la muestra con su folio.
     */
    private fun conVentas(
        cliente: ClienteConVentas,
        ventaPreferida: Int?,
        ventaFolio: String? = null
    ): AbrirFolioUiState {
        val abribles = cliente.ventas.filter { it.garantiaAbierta == null }
        // Desde el detalle de una venta del teléfono se busca esa venta por su
        // folio; si no sale en la lista, el folio se abre con `venta_folio`.
        val delDetalle = ventaFolio?.let { buscado ->
            cliente.ventas.firstOrNull { it.folio.trim() == buscado }
        }
        // Si el cobrador eligió "Sin venta", volver a cargar no le elige una.
        val venta = when {
            mutable.value.sinVenta -> null
            ventaFolio != null -> delDetalle?.takeIf { it.garantiaAbierta == null }
            ventaPreferida != null -> abribles.firstOrNull { it.ventaId == ventaPreferida }
            else -> abribles.firstOrNull()
        }
        return mutable.value.copy(
            clienteElegido = ClienteDeGarantia(
                cliente.clienteId,
                mutable.value.clienteElegido?.nombre?.ifBlank { null } ?: cliente.nombre
            ),
            cargandoVentas = false,
            falloDeVentas = null,
            ventasDelCliente = cliente,
            ventaElegidaId = venta?.ventaId,
            ventaFueraDeLista = ventaFolio != null && delDetalle == null,
            articulosSeleccionados = venta?.let { seleccionInicial(it) } ?: emptySet()
        )
    }

    /** Antes de encolar: ¿este teléfono ya sigue una garantía de esta venta? Sin señal también. */
    private suspend fun ventaYaTieneGarantiaEnElTelefono(actual: AbrirFolioUiState): Boolean {
        val clienteId = actual.clienteElegido?.clienteId ?: return false
        val ventaFolio = (
            actual.ventaElegida?.folio ?: actual.ventaFolioLocal.takeUnless {
                actual.sinVenta
            }
            )
            ?.trim()?.takeIf { it.isNotEmpty() } ?: return false
        val existente = garantiaDelTelefono(clienteId, ventaFolio) ?: return false
        mutable.value = mutable.value.copy(guardando = false, garantiaAbiertaAlGuardar = existente)
        return true
    }

    /**
     * Relee las ventas antes de encolar. Si la venta elegida ya tiene una
     * garantía abierta, la pantalla la muestra y no se encola nada. Sin señal
     * se sigue: la cola rechazará el 409 con el mensaje del servidor.
     */
    private suspend fun ventaYaTieneGarantia(actual: AbrirFolioUiState): Boolean {
        val clienteId = actual.ventasDelCliente?.clienteId
        val ventaId = actual.ventaElegidaId
        if (clienteId == null || ventaId == null) return false
        val leidas = withTimeoutOrNull(ESPERA_DE_CONFIRMACION_MS) {
            withContext(io) { leerVentas.ejecutar(clienteId) }
        } as? VentasLeidas.Listas
        val abierta = leidas?.cliente?.ventas
            ?.firstOrNull { it.ventaId == ventaId }
            ?.garantiaAbierta
        if (leidas == null || abierta == null) return false
        mutable.value = mutable.value.copy(
            guardando = false,
            ventasDelCliente = leidas.cliente,
            ventaElegidaId = null,
            articulosSeleccionados = emptySet(),
            garantiaAbiertaAlGuardar = abierta
        )
        return true
    }

    @Suppress("TooGenericExceptionCaught") // el padrón es un adorno; no puede tumbar el alta.
    private fun buscarClientes(nombre: String) {
        viewModelScope.launch {
            val encontrados = try {
                withContext(io) { clientes.buscar(nombre) }
            } catch (_: Exception) {
                emptyList()
            }
            if (mutable.value.busquedaDeCliente == nombre) {
                mutable.value = mutable.value.copy(clientes = encontrados)
            }
        }
    }

    private fun apertura(actual: AbrirFolioUiState): AperturaDeGarantia =
        if (actual.origen == OrigenDeFolio.CLIENTE && actual.capturaLibre) {
            aperturaLibre(actual)
        } else if (actual.origen == OrigenDeFolio.CLIENTE) {
            val venta = actual.ventaElegida
            AperturaDeGarantia(
                origen = OrigenDeFolio.CLIENTE,
                descripcion = actual.descripcion.trim(),
                articulos = venta?.articulos.orEmpty()
                    .filter { it.articuloId in actual.articulosSeleccionados }
                    .map {
                        ArticuloNuevo(
                            clave = it.clave.orEmpty(),
                            descripcion = it.nombre,
                            articuloId = it.articuloId
                        )
                    },
                clienteId = actual.ventasDelCliente?.clienteId,
                ventaId = venta?.ventaId,
                ventaFolio = venta?.folio,
                requiereCalle = actual.ventasDelCliente?.requiereCalle == true,
                calle = actual.calle.trim().takeIf { it.isNotEmpty() }
            )
        } else {
            AperturaDeGarantia(
                origen = OrigenDeFolio.PISO,
                descripcion = actual.descripcion.trim(),
                articulos = listOf(
                    ArticuloNuevo(
                        clave = actual.claveDelArticulo.trim(),
                        descripcion = actual.descripcionDelArticulo.trim()
                    )
                )
            )
        }

    /**
     * El folio sin lista del servidor: el cliente, la venta por su folio (o
     * ninguna) y un artículo escrito a mano. La clave del artículo es opcional.
     */
    private fun aperturaLibre(actual: AbrirFolioUiState): AperturaDeGarantia = AperturaDeGarantia(
        origen = OrigenDeFolio.CLIENTE,
        descripcion = actual.descripcion.trim(),
        articulos = listOf(
            ArticuloNuevo(
                clave = actual.claveDelArticulo.trim(),
                descripcion = actual.descripcionDelArticulo.trim()
            )
        ),
        clienteId = actual.clienteElegido?.clienteId,
        ventaFolio = actual.ventaFolioLocal.takeUnless { actual.sinVenta },
        sinVenta = actual.sinVenta,
        requiereCalle = actual.ventasDelCliente?.requiereCalle == true,
        calle = actual.calle.trim().takeIf { it.isNotEmpty() }
    )

    /** Una venta de un solo artículo lo deja marcado; con más, elige el cobrador. */
    private fun seleccionInicial(venta: VentaDeGarantia): Set<Int> =
        venta.articulos.singleOrNull()?.let { setOf(it.articuloId) } ?: emptySet()

    private companion object {
        /** Lo más que se espera la confirmación antes de encolar sin ella. */
        const val ESPERA_DE_CONFIRMACION_MS = 5_000L

        /** Lo más que se espera la lista cuando el folio puede abrirse sin ella. */
        const val ESPERA_DE_LA_LISTA_MS = 4_000L
    }
}
