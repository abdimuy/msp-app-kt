package com.example.msp_app.feature.garantias.ui

import android.net.Uri
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument

/**
 * Las rutas de `:feature:garantias` (captura de garantías v2).
 *
 * Es un sistema **distinto** del legado que vive en `:app`
 * (`features/guarantees`, rutas `garantias/nueva`, sin `Idempotency-Key`).
 * Ese sigue funcionando como hoy y esta pantalla no lee ni escribe sus tablas.
 *
 * ## Sólo [ENTRADA] entra al grafo de `:app`
 *
 * El grafo de `:app` registra un único destino de garantías v2 ([ENTRADA]);
 * las pantallas internas viven en el `NavHost` **anidado** que arma
 * [GarantiasV2Screen]. No es capricho: `ReglaDelOrigenTest` fija el conjunto
 * exacto de destinos de `:app` y una ruta nueva registrada ahí lo pone rojo.
 * [ENTRADA] lleva dos argumentos opcionales para que la ficha del cliente abra
 * directo "abrir folio" con cliente y venta ([entradaAbrirDesdeVenta]) o el
 * detalle de un folio ([entradaVerFolio]); sin argumentos abre la bandeja. Las
 * demás constantes sólo viajan dentro del `NavHost` anidado.
 *
 * Se expone como extensión de [NavGraphBuilder] —igual que
 * `destinoDeRegistrarVisita`— para que `:app` cablee el grafo sin conocer los
 * Composables internos.
 */
object GarantiasV2Rutas {

    /** Entrada de la captura: la bandeja de "mis folios". Sin argumentos. */
    const val INICIO: String = "garantias-v2"

    /** El alta de un folio nuevo. */
    const val ABRIR: String = "garantias-v2/abrir"

    /** El cliente con el que "abrir folio" arranca (opcional, `-1` sin él). */
    const val ARG_CLIENTE: String = "clienteId"

    /** La venta con la que "abrir folio" arranca (opcional, `-1` sin ella). */
    const val ARG_VENTA: String = "ventaId"

    /**
     * El folio de la venta del teléfono con la que "abrir folio" arranca
     * (opcional). Es el `sales.FOLIO` del detalle de venta, no un `venta_id`.
     */
    const val ARG_VENTA_FOLIO: String = "ventaFolio"

    /** El nombre del cliente de la venta del detalle (opcional): se ve aun sin señal. */
    const val ARG_CLIENTE_NOMBRE: String = "clienteNombre"

    /** La fecha de la venta del detalle, `AAAA-MM-DD` (opcional). */
    const val ARG_VENTA_FECHA: String = "ventaFecha"

    /** `true` cuando la venta no está en el teléfono: el cliente viene del detalle. */
    const val ARG_SIN_VENTA: String = "sinVenta"

    /** El `id` del servidor de un folio a abrir directo (opcional). */
    const val ARG_FOLIO_ID: String = "folioId"

    /**
     * El patrón con que se registra "abrir folio": [ABRIR] sin argumentos
     * también lo resuelve, porque los dos son opcionales.
     */
    const val ABRIR_CON_VENTA: String =
        "$ABRIR?$ARG_CLIENTE={$ARG_CLIENTE}&$ARG_VENTA={$ARG_VENTA}" +
            "&$ARG_VENTA_FOLIO={$ARG_VENTA_FOLIO}&$ARG_CLIENTE_NOMBRE={$ARG_CLIENTE_NOMBRE}" +
            "&$ARG_VENTA_FECHA={$ARG_VENTA_FECHA}&$ARG_SIN_VENTA={$ARG_SIN_VENTA}"

    /** El destino que registra `:app`; sin argumentos abre la bandeja. */
    const val ENTRADA: String =
        "$INICIO/entrada?$ARG_CLIENTE={$ARG_CLIENTE}&$ARG_VENTA={$ARG_VENTA}" +
            "&$ARG_VENTA_FOLIO={$ARG_VENTA_FOLIO}&$ARG_FOLIO_ID={$ARG_FOLIO_ID}" +
            "&$ARG_CLIENTE_NOMBRE={$ARG_CLIENTE_NOMBRE}&$ARG_VENTA_FECHA={$ARG_VENTA_FECHA}" +
            "&$ARG_SIN_VENTA={$ARG_SIN_VENTA}"

    /** La bandeja (con "Nueva garantía"): [ENTRADA] sin argumentos. Es a donde lleva el menú. */
    const val BANDEJA: String = "$INICIO/entrada"

    /** Valor de [ARG_CLIENTE] y [ARG_VENTA] cuando no vienen. */
    const val SIN_ID: Int = -1

    /** El nombre del argumento con la referencia **local** del folio. */
    const val ARG_FOLIO: String = "folioRef"

    /** El nombre del argumento con la referencia **local** del artículo. */
    const val ARG_ARTICULO: String = "articuloRef"

    /** Cuando es `true`, el detalle se abre en modo sólo lectura (historial). */
    const val ARG_SOLO_LECTURA: String = "soloLectura"

    /** Historial de folios entregados y cerrados del cobrador. */
    const val HISTORIAL: String = "garantias-v2/historial"

    /** El detalle de un folio, con su línea de tiempo. */
    const val FOLIO: String = "garantias-v2/folio/{$ARG_FOLIO}?$ARG_SOLO_LECTURA={$ARG_SOLO_LECTURA}"

    /** La recolección de un artículo: fotos y GPS. */
    const val RECOLECTAR: String = "garantias-v2/folio/{$ARG_FOLIO}/recolectar/{$ARG_ARTICULO}"

    /** La entrega de un folio: sin firma, ubicación (timeout 30 s) y opción no entregado. */
    const val ENTREGAR: String = "garantias-v2/folio/{$ARG_FOLIO}/entregar"

    /** Registro cuando no se pudo entregar un folio. */
    const val NO_ENTREGADO: String = "garantias-v2/folio/{$ARG_FOLIO}/no-entregado"

    /** La ruta del detalle de [folioRef]. */
    fun folio(folioRef: String, soloLectura: Boolean = false): String =
        "garantias-v2/folio/$folioRef?$ARG_SOLO_LECTURA=$soloLectura"

    /** La ruta de la recolección de [articuloRef] dentro de [folioRef]. */
    fun recolectar(folioRef: String, articuloRef: String): String =
        "garantias-v2/folio/$folioRef/recolectar/$articuloRef"

    /** La ruta de la entrega de [folioRef]. */
    fun entregar(folioRef: String): String = "garantias-v2/folio/$folioRef/entregar"

    /** La ruta de "No se pudo entregar" para [folioRef]. */
    fun noEntregado(folioRef: String): String = "garantias-v2/folio/$folioRef/no-entregado"

    /** La ruta para abrir un folio preseleccionando cliente y venta desde la ficha. */
    fun abrirDesdeVenta(clienteId: Int, ventaId: Int): String =
        "$ABRIR?$ARG_CLIENTE=$clienteId&$ARG_VENTA=$ventaId"

    /** Desde `:app`: "abrir folio" con cliente y venta ya elegidos. */
    fun entradaAbrirDesdeVenta(clienteId: Int, ventaId: Int): String =
        "$INICIO/entrada?$ARG_CLIENTE=$clienteId&$ARG_VENTA=$ventaId"

    /**
     * Desde `:app`, en el detalle de una venta **del teléfono**: "abrir folio"
     * con el cliente y el folio de la venta. El `venta_id` del servidor no se
     * conoce acá; el formulario lo busca en la lista del servidor y, si no hay
     * señal o la venta no sale, el folio viaja con `venta_folio`.
     */
    fun entradaAbrirDesdeVentaLocal(
        clienteId: Int,
        ventaFolio: String,
        clienteNombre: String = "",
        ventaFecha: String? = null
    ): String = buildString {
        append("$INICIO/entrada?$ARG_CLIENTE=$clienteId&$ARG_VENTA_FOLIO=${Uri.encode(ventaFolio)}")
        if (clienteNombre.isNotBlank()) {
            append("&$ARG_CLIENTE_NOMBRE=${Uri.encode(clienteNombre)}")
        }
        if (!ventaFecha.isNullOrBlank()) append("&$ARG_VENTA_FECHA=${Uri.encode(ventaFecha)}")
    }

    /**
     * Desde `:app`, en el detalle de un cliente con "No está en el teléfono":
     * la garantía del cliente sin venta, que se vincula después.
     */
    fun entradaAbrirSinVenta(clienteId: Int, clienteNombre: String = ""): String = buildString {
        append("$INICIO/entrada?$ARG_CLIENTE=$clienteId&$ARG_SIN_VENTA=true")
        if (clienteNombre.isNotBlank()) {
            append("&$ARG_CLIENTE_NOMBRE=${Uri.encode(clienteNombre)}")
        }
    }

    /** Desde `:app`: el detalle del folio [folioId] (el `id` del servidor). */
    fun entradaVerFolio(folioId: String): String =
        "$INICIO/entrada?$ARG_FOLIO_ID=${Uri.encode(folioId)}"
}

/** Dónde arranca la captura cuando se entra desde fuera de la bandeja. */
sealed interface EntradaDeGarantias {
    data object Bandeja : EntradaDeGarantias
    data class AbrirDesdeVenta(val clienteId: Int, val ventaId: Int) : EntradaDeGarantias
    data class AbrirDesdeVentaLocal(
        val clienteId: Int,
        val ventaFolio: String,
        val clienteNombre: String = "",
        val ventaFecha: String? = null
    ) : EntradaDeGarantias
    data class AbrirSinVentaDeCliente(
        val clienteId: Int,
        val clienteNombre: String = ""
    ) : EntradaDeGarantias
    data class VerFolio(val folioId: String) : EntradaDeGarantias
}

/** Registra el destino de la captura de garantías v2 en el grafo de navegación. */
fun NavGraphBuilder.destinoDeGarantiasV2(onAtras: () -> Unit, onRegistrada: () -> Unit = onAtras) {
    composable(
        route = GarantiasV2Rutas.ENTRADA,
        arguments = listOf(
            navArgument(GarantiasV2Rutas.ARG_CLIENTE) {
                type = NavType.IntType
                defaultValue = GarantiasV2Rutas.SIN_ID
            },
            navArgument(GarantiasV2Rutas.ARG_VENTA) {
                type = NavType.IntType
                defaultValue = GarantiasV2Rutas.SIN_ID
            },
            navArgument(GarantiasV2Rutas.ARG_VENTA_FOLIO) {
                type = NavType.StringType
                nullable = true
                defaultValue = null
            },
            navArgument(GarantiasV2Rutas.ARG_FOLIO_ID) {
                type = NavType.StringType
                nullable = true
                defaultValue = null
            },
            navArgument(GarantiasV2Rutas.ARG_CLIENTE_NOMBRE) {
                type = NavType.StringType
                nullable = true
                defaultValue = null
            },
            navArgument(GarantiasV2Rutas.ARG_VENTA_FECHA) {
                type = NavType.StringType
                nullable = true
                defaultValue = null
            },
            navArgument(GarantiasV2Rutas.ARG_SIN_VENTA) {
                type = NavType.BoolType
                defaultValue = false
            }
        )
    ) { entrada ->
        val args = entrada.arguments
        GarantiasV2Screen(
            onAtras = onAtras,
            entrada = entradaDe(
                clienteId = args?.getInt(GarantiasV2Rutas.ARG_CLIENTE) ?: GarantiasV2Rutas.SIN_ID,
                ventaId = args?.getInt(GarantiasV2Rutas.ARG_VENTA) ?: GarantiasV2Rutas.SIN_ID,
                folioId = args?.getString(GarantiasV2Rutas.ARG_FOLIO_ID),
                ventaFolio = args?.getString(GarantiasV2Rutas.ARG_VENTA_FOLIO),
                clienteNombre = args?.getString(GarantiasV2Rutas.ARG_CLIENTE_NOMBRE),
                ventaFecha = args?.getString(GarantiasV2Rutas.ARG_VENTA_FECHA),
                sinVenta = args?.getBoolean(GarantiasV2Rutas.ARG_SIN_VENTA) ?: false
            ),
            onRegistrada = onRegistrada
        )
    }
}

/** Traduce los argumentos de [GarantiasV2Rutas.ENTRADA] a dónde arrancar. */
@Suppress("LongParameterList") // un parámetro por argumento de la ruta ENTRADA.
internal fun entradaDe(
    clienteId: Int,
    ventaId: Int,
    folioId: String?,
    ventaFolio: String? = null,
    clienteNombre: String? = null,
    ventaFecha: String? = null,
    sinVenta: Boolean = false
): EntradaDeGarantias = when {
    !folioId.isNullOrBlank() -> EntradaDeGarantias.VerFolio(folioId)
    clienteId > 0 && sinVenta ->
        EntradaDeGarantias.AbrirSinVentaDeCliente(clienteId, clienteNombre.orEmpty())
    clienteId > 0 && ventaId > 0 -> EntradaDeGarantias.AbrirDesdeVenta(clienteId, ventaId)
    clienteId > 0 && !ventaFolio.isNullOrBlank() ->
        EntradaDeGarantias.AbrirDesdeVentaLocal(
            clienteId = clienteId,
            ventaFolio = ventaFolio,
            clienteNombre = clienteNombre.orEmpty(),
            ventaFecha = ventaFecha?.takeIf { it.isNotBlank() }
        )
    else -> EntradaDeGarantias.Bandeja
}

/**
 * Dónde arranca el `NavHost` anidado. En navigation 2.7 un destino inicial con
 * argumentos los toma de sus `defaultValue`, que [argumentosDeAbrir] y
 * [argumentosDelFolio] llenan con los de [entrada].
 */
internal fun inicioDe(entrada: EntradaDeGarantias): String = when (entrada) {
    EntradaDeGarantias.Bandeja -> GarantiasV2Rutas.INICIO
    is EntradaDeGarantias.AbrirDesdeVenta,
    is EntradaDeGarantias.AbrirDesdeVentaLocal,
    is EntradaDeGarantias.AbrirSinVentaDeCliente -> GarantiasV2Rutas.ABRIR_CON_VENTA
    is EntradaDeGarantias.VerFolio -> GarantiasV2Rutas.FOLIO
}

internal fun argumentosDeAbrir(entrada: EntradaDeGarantias) = listOf(
    navArgument(GarantiasV2Rutas.ARG_CLIENTE) {
        type = NavType.IntType
        defaultValue = (entrada as? EntradaDeGarantias.AbrirDesdeVenta)?.clienteId
            ?: (entrada as? EntradaDeGarantias.AbrirDesdeVentaLocal)?.clienteId
            ?: (entrada as? EntradaDeGarantias.AbrirSinVentaDeCliente)?.clienteId
            ?: GarantiasV2Rutas.SIN_ID
    },
    navArgument(GarantiasV2Rutas.ARG_VENTA) {
        type = NavType.IntType
        defaultValue = (entrada as? EntradaDeGarantias.AbrirDesdeVenta)?.ventaId
            ?: GarantiasV2Rutas.SIN_ID
    },
    navArgument(GarantiasV2Rutas.ARG_VENTA_FOLIO) {
        type = NavType.StringType
        nullable = true
        defaultValue = (entrada as? EntradaDeGarantias.AbrirDesdeVentaLocal)?.ventaFolio
    },
    navArgument(GarantiasV2Rutas.ARG_CLIENTE_NOMBRE) {
        type = NavType.StringType
        nullable = true
        defaultValue = (entrada as? EntradaDeGarantias.AbrirDesdeVentaLocal)?.clienteNombre
            ?: (entrada as? EntradaDeGarantias.AbrirSinVentaDeCliente)?.clienteNombre
    },
    navArgument(GarantiasV2Rutas.ARG_VENTA_FECHA) {
        type = NavType.StringType
        nullable = true
        defaultValue = (entrada as? EntradaDeGarantias.AbrirDesdeVentaLocal)?.ventaFecha
    },
    navArgument(GarantiasV2Rutas.ARG_SIN_VENTA) {
        type = NavType.BoolType
        defaultValue = entrada is EntradaDeGarantias.AbrirSinVentaDeCliente
    }
)

internal fun argumentosDelFolio(entrada: EntradaDeGarantias) = listOf(
    navArgument(GarantiasV2Rutas.ARG_FOLIO) {
        type = NavType.StringType
        (entrada as? EntradaDeGarantias.VerFolio)?.let { defaultValue = it.folioId }
    },
    navArgument(GarantiasV2Rutas.ARG_SOLO_LECTURA) {
        type = NavType.BoolType
        defaultValue = false
    }
)
