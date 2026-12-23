package com.example.msp_app.feature.garantias.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.msp_app.feature.garantias.application.AbrirFolioDeGarantia
import com.example.msp_app.feature.garantias.application.FalloDeCaptura
import com.example.msp_app.feature.garantias.application.FalloDeVentas
import com.example.msp_app.feature.garantias.application.LeerVentasDelCliente
import com.example.msp_app.feature.garantias.application.ResultadoDeCaptura
import com.example.msp_app.feature.garantias.application.VentasLeidas
import com.example.msp_app.feature.garantias.di.GarantiasIoDispatcher
import com.example.msp_app.feature.garantias.domain.model.AperturaDeGarantia
import com.example.msp_app.feature.garantias.domain.model.ArticuloNuevo
import com.example.msp_app.feature.garantias.domain.model.ClienteConVentas
import com.example.msp_app.feature.garantias.domain.model.ClienteDeGarantia
import com.example.msp_app.feature.garantias.domain.model.GarantiaAbierta
import com.example.msp_app.feature.garantias.domain.model.OrigenDeFolio
import com.example.msp_app.feature.garantias.domain.model.VentaDeGarantia
import com.example.msp_app.feature.garantias.domain.port.ClientesDeGarantiaPort
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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
    val folioCreado: String? = null
) {
    /** La venta elegida, tal como la mandó el servidor. */
    val ventaElegida: VentaDeGarantia?
        get() = ventasDelCliente?.ventas?.firstOrNull { it.ventaId == ventaElegidaId }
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
    @GarantiasIoDispatcher private val io: CoroutineDispatcher
) : ViewModel() {

    private val mutable = MutableStateFlow(AbrirFolioUiState())
    val state: StateFlow<AbrirFolioUiState> = mutable.asStateFlow()

    fun elegirOrigen(origen: OrigenDeFolio) {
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

    /** Vuelve a pedir las ventas después de un fallo ("Volver a cargar"). */
    fun recargarVentas() {
        val cliente = mutable.value.clienteElegido ?: return
        cargarVentas(cliente.clienteId, ventaPreferida = mutable.value.ventaElegidaId)
    }

    /** Limpia el cliente elegido para buscar otro ("Cambiar"). */
    fun cambiarCliente() {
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
            fallo = null
        )
    }

    /** Elige una venta. Una venta con garantía abierta no se elige: se ve su folio. */
    fun elegirVenta(ventaId: Int) {
        val venta = mutable.value.ventasDelCliente?.ventas?.firstOrNull { it.ventaId == ventaId }
            ?: return
        if (venta.garantiaAbierta != null) return
        mutable.value = mutable.value.copy(
            ventaElegidaId = ventaId,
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
        viewModelScope.launch {
            if (actual.origen == OrigenDeFolio.CLIENTE && ventaYaTieneGarantia(actual)) {
                return@launch
            }
            val resultado = try {
                withContext(io) { abrirFolio.ejecutar(apertura(actual)) }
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

    private fun cargarVentas(clienteId: Int, ventaPreferida: Int?) {
        mutable.value = mutable.value.copy(cargandoVentas = true, falloDeVentas = null)
        viewModelScope.launch {
            val leidas = withContext(io) { leerVentas.ejecutar(clienteId) }
            if (mutable.value.clienteElegido?.clienteId != clienteId) return@launch
            mutable.value = when (leidas) {
                is VentasLeidas.Listas -> conVentas(leidas.cliente, ventaPreferida)
                is VentasLeidas.Fallo -> mutable.value.copy(
                    cargandoVentas = false,
                    falloDeVentas = leidas.fallo
                )
            }
        }
    }

    /**
     * Deja elegida la venta preferida si se puede abrir; si no, la primera que
     * no tenga garantía abierta. La venta preferida con garantía abierta queda
     * sin elegir: la pantalla la muestra con su folio.
     */
    private fun conVentas(cliente: ClienteConVentas, ventaPreferida: Int?): AbrirFolioUiState {
        val abribles = cliente.ventas.filter { it.garantiaAbierta == null }
        val venta = if (ventaPreferida != null) {
            abribles.firstOrNull { it.ventaId == ventaPreferida }
        } else {
            abribles.firstOrNull()
        }
        return mutable.value.copy(
            clienteElegido = ClienteDeGarantia(cliente.clienteId, cliente.nombre),
            cargandoVentas = false,
            falloDeVentas = null,
            ventasDelCliente = cliente,
            ventaElegidaId = venta?.ventaId,
            articulosSeleccionados = venta?.let { seleccionInicial(it) } ?: emptySet()
        )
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
        if (actual.origen == OrigenDeFolio.CLIENTE) {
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

    /** Una venta de un solo artículo lo deja marcado; con más, elige el cobrador. */
    private fun seleccionInicial(venta: VentaDeGarantia): Set<Int> =
        venta.articulos.singleOrNull()?.let { setOf(it.articuloId) } ?: emptySet()

    private companion object {
        /** Lo más que se espera la confirmación antes de encolar sin ella. */
        const val ESPERA_DE_CONFIRMACION_MS = 5_000L
    }
}
