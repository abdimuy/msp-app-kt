package com.example.msp_app.feature.garantias.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.msp_app.core.designsystem.component.MspThemeRevealHost
import com.example.msp_app.core.designsystem.theme.MspTheme
import com.example.msp_app.core.designsystem.theme.rememberMspReducedMotion
import com.example.msp_app.feature.garantias.ui.components.rememberPedirUbicacion

/**
 * La captura de garantías v2: la pantalla que `:app` registra.
 *
 * ## Un solo destino en `:app`, cuatro pantallas adentro
 *
 * `:app` registra únicamente [GarantiasV2Rutas.INICIO]; las otras cuatro
 * pantallas —abrir folio, detalle, recolección y entrega— viven en el `NavHost`
 * **anidado** que arma esta pantalla. `ReglaDelOrigenTest` fija el conjunto
 * exacto de destinos de `:app` y una ruta nueva registrada ahí lo pone rojo.
 *
 * ## Provee el tema, y lo provee animado
 *
 * `:app` monta `MspappTheme`, no `MspTheme`; una pantalla de un módulo `feature`
 * que lea tokens Msp sin envolverlos revienta al abrirse. El envoltorio es
 * [MspThemeRevealHost] y no un `MspTheme` pelado: el sol/luna de la app tiene
 * que sentirse igual en todas las pantallas nuevas, y
 * `CadaPantallaConTemaAnimaElCambioTest` lo exige por escaneo de fuentes. Hoy
 * esta pantalla no pinta el toggle —de ahí el `onToggleTheme` inerte—.
 *
 * ## Se pinta a sangre
 *
 * El fondo va antes del inset para que el color llegue debajo de la barra de
 * estado, y el inset corre sólo el contenido: con `enableEdgeToEdge()` la
 * ventana del sistema queda encima y se come los taps del encabezado.
 */
@Composable
fun GarantiasV2Screen(
    onAtras: () -> Unit,
    modifier: Modifier = Modifier,
    entrada: EntradaDeGarantias = EntradaDeGarantias.Bandeja,
    onRegistrada: () -> Unit = onAtras
) {
    MspThemeRevealHost(
        onToggleTheme = {},
        reducedMotion = rememberMspReducedMotion(),
        tema = { animateColors, contenido ->
            MspTheme(animateColors = animateColors, content = contenido)
        }
    ) {
        MarcoDeGarantias(modifier = modifier) {
            val nav = rememberNavController()
            // La primera pantalla de la pila no tiene a dónde volver dentro
            // de este NavHost: "Volver" sale a la pantalla de `:app` que entró.
            val volver: () -> Unit = {
                if (nav.previousBackStackEntry != null) nav.popBackStack() else onAtras()
            }
            NavHost(
                navController = nav,
                startDestination = inicioDe(entrada),
                modifier = Modifier.fillMaxSize()
            ) {
                composable(GarantiasV2Rutas.INICIO) {
                    RutaDeBandeja(
                        onAtras = onAtras,
                        onAbrirFolio = { nav.navigate(GarantiasV2Rutas.ABRIR) },
                        onFolio = { folioRef -> nav.navigate(GarantiasV2Rutas.folio(folioRef)) },
                        onVerCerrados = { nav.navigate(GarantiasV2Rutas.HISTORIAL) }
                    )
                }
                composable(GarantiasV2Rutas.HISTORIAL) {
                    RutaDeHistorial(
                        onAtras = volver,
                        onFolio = { folioRef ->
                            nav.navigate(GarantiasV2Rutas.folio(folioRef, soloLectura = true))
                        }
                    )
                }
                composable(
                    route = GarantiasV2Rutas.ABRIR_CON_VENTA,
                    arguments = argumentosDeAbrir(entrada)
                ) { pila ->
                    RutaDeAbrirFolio(
                        clienteId = pila.arguments?.getInt(GarantiasV2Rutas.ARG_CLIENTE)
                            ?: GarantiasV2Rutas.SIN_ID,
                        ventaId = pila.arguments?.getInt(GarantiasV2Rutas.ARG_VENTA)
                            ?: GarantiasV2Rutas.SIN_ID,
                        ventaFolio = pila.arguments?.getString(GarantiasV2Rutas.ARG_VENTA_FOLIO),
                        clienteNombre = pila.arguments
                            ?.getString(GarantiasV2Rutas.ARG_CLIENTE_NOMBRE).orEmpty(),
                        ventaFecha = pila.arguments?.getString(GarantiasV2Rutas.ARG_VENTA_FECHA),
                        sinVenta = pila.arguments?.getBoolean(GarantiasV2Rutas.ARG_SIN_VENTA)
                            ?: false,
                        onAtras = volver,
                        onFolioCreado = { folioRef ->
                            // Desde el detalle de una venta o de un cliente se vuelve
                            // a donde se estaba (la fila ya dice "Ver garantía"); desde
                            // la bandeja se abre el detalle de la garantía nueva.
                            if (entradaDesdeDetalle(entrada)) {
                                onRegistrada()
                            } else {
                                nav.navigate(GarantiasV2Rutas.folio(folioRef)) {
                                    popUpTo(GarantiasV2Rutas.ABRIR_CON_VENTA) { inclusive = true }
                                }
                            }
                        },
                        onVerFolio = { folioId -> nav.navigate(GarantiasV2Rutas.folio(folioId)) }
                    )
                }
                composable(
                    route = GarantiasV2Rutas.FOLIO,
                    arguments = argumentosDelFolio(entrada)
                ) {
                    RutaDeDetalleDeFolio(
                        onAtras = volver,
                        onRecolectar = { folioRef, articuloRef ->
                            nav.navigate(GarantiasV2Rutas.recolectar(folioRef, articuloRef))
                        },
                        onEntregar = { folioRef ->
                            nav.navigate(GarantiasV2Rutas.entregar(folioRef))
                        }
                    )
                }
                composable(
                    route = GarantiasV2Rutas.RECOLECTAR,
                    arguments = listOf(
                        navArgument(GarantiasV2Rutas.ARG_FOLIO) { type = NavType.StringType },
                        navArgument(GarantiasV2Rutas.ARG_ARTICULO) { type = NavType.StringType }
                    )
                ) {
                    RutaDeRecoleccion(
                        onAtras = volver,
                        onGuardado = { nav.popBackStack() }
                    )
                }
                composable(
                    route = GarantiasV2Rutas.ENTREGAR,
                    arguments = listOf(
                        navArgument(GarantiasV2Rutas.ARG_FOLIO) { type = NavType.StringType }
                    )
                ) { entrada ->
                    val folioRef =
                        entrada.arguments?.getString(GarantiasV2Rutas.ARG_FOLIO).orEmpty()
                    RutaDeEntrega(
                        onAtras = volver,
                        onGuardado = { nav.popBackStack() },
                        onNoSePudoEntregar = {
                            nav.navigate(GarantiasV2Rutas.noEntregado(folioRef))
                        }
                    )
                }
                composable(
                    route = GarantiasV2Rutas.NO_ENTREGADO,
                    arguments = listOf(
                        navArgument(GarantiasV2Rutas.ARG_FOLIO) { type = NavType.StringType }
                    )
                ) {
                    RutaDeNoSePudoEntregar(
                        onAtras = volver,
                        onRegistrado = {
                            nav.popBackStack(GarantiasV2Rutas.FOLIO, inclusive = false)
                        }
                    )
                }
            }
        }
    }
}

/** Entró desde el detalle de una venta o de un cliente, no desde la bandeja. */
internal fun entradaDesdeDetalle(entrada: EntradaDeGarantias): Boolean =
    entrada is EntradaDeGarantias.AbrirDesdeVentaLocal ||
        entrada is EntradaDeGarantias.AbrirSinVentaDeCliente

/**
 * El marco de todas las pantallas de garantías: el fondo llega a los bordes y
 * el contenido se corre bajo la barra de estado. La barra de navegación del
 * sistema (gestos o tres botones) la respeta cada pantalla: su `BarraDeAccion`
 * se pinta hasta el borde y levanta los botones por encima de ella; las que no
 * tienen botones agregan el inset al final. Sin eso el botón de abajo quedaba
 * tapado.
 */
@Composable
internal fun MarcoDeGarantias(modifier: Modifier = Modifier, contenido: @Composable () -> Unit) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MspTheme.colors.background)
            .statusBarsPadding()
    ) {
        contenido()
    }
}

/** La bandeja de "mis garantías": la primera lectura la dispara su ruta. */
@Composable
private fun RutaDeBandeja(
    onAtras: () -> Unit,
    onAbrirFolio: () -> Unit,
    onFolio: (String) -> Unit,
    onVerCerrados: () -> Unit,
    viewModel: BandejaDeGarantiasViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.cargar() }
    BandejaDeGarantiasContenido(
        state = state,
        onAtras = onAtras,
        onAbrirFolio = onAbrirFolio,
        onFolio = onFolio,
        onRecargar = viewModel::cargar,
        onVerCerrados = onVerCerrados
    )
}

@Composable
private fun RutaDeHistorial(
    onAtras: () -> Unit,
    onFolio: (String) -> Unit,
    viewModel: HistorialGarantiasViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.cargar() }
    HistorialGarantiasContenido(
        state = state,
        onFiltro = viewModel::elegirFiltro,
        onFolio = onFolio,
        onRecargar = { viewModel.cargar() },
        onAtras = onAtras
    )
}

/**
 * El alta de un folio; al encolarse navega a su detalle. Con [clienteId] y
 * [ventaId] (desde la ficha del cliente) arranca con los dos ya elegidos.
 */
@Composable
private fun RutaDeAbrirFolio(
    clienteId: Int,
    ventaId: Int,
    ventaFolio: String?,
    clienteNombre: String,
    ventaFecha: String?,
    sinVenta: Boolean,
    onAtras: () -> Unit,
    onFolioCreado: (String) -> Unit,
    onVerFolio: (String) -> Unit,
    viewModel: AbrirFolioViewModel = hiltViewModel()
) {
    val pedirUbicacion = rememberPedirUbicacion { viewModel.pedirUbicacion() }
    LaunchedEffect(Unit) { pedirUbicacion() }
    LaunchedEffect(clienteId, ventaId, ventaFolio, clienteNombre, ventaFecha, sinVenta) {
        when {
            clienteId > 0 && sinVenta -> viewModel.abrirSinVentaDeCliente(clienteId, clienteNombre)
            clienteId > 0 && ventaId > 0 -> viewModel.abrirDesdeVenta(clienteId, ventaId)
            clienteId > 0 && !ventaFolio.isNullOrBlank() ->
                viewModel.abrirDesdeVentaLocal(clienteId, ventaFolio, clienteNombre, ventaFecha)
        }
    }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val creado = state.folioCreado
    if (creado != null) {
        LaunchedEffect(creado) {
            onFolioCreado(creado)
            viewModel.folioNavegado()
        }
    }
    AbrirFolioContenido(
        state = state,
        onOrigen = viewModel::elegirOrigen,
        onBusqueda = viewModel::cambiarBusqueda,
        onCliente = viewModel::elegirCliente,
        onDescripcion = viewModel::cambiarDescripcion,
        onClave = viewModel::cambiarClaveDelArticulo,
        onDescripcionDelArticulo = viewModel::cambiarDescripcionDelArticulo,
        onGuardar = viewModel::guardar,
        onAtras = onAtras,
        onCambiarCliente = viewModel::cambiarCliente,
        onVenta = viewModel::elegirVenta,
        onAlternarArticulo = viewModel::alternarArticulo,
        onCalle = viewModel::cambiarCalle,
        onRecargarVentas = viewModel::recargarVentas,
        onVerFolio = onVerFolio,
        onSinVenta = viewModel::elegirSinVenta,
        onElegirLaVentaLocal = viewModel::elegirLaVentaLocal,
        onPedirUbicacion = pedirUbicacion
    )
}

/** El detalle del folio; se relee al volver de una recolección o entrega. */
@Composable
private fun RutaDeDetalleDeFolio(
    onAtras: () -> Unit,
    onRecolectar: (folioRef: String, articuloRef: String) -> Unit,
    onEntregar: (folioRef: String) -> Unit,
    viewModel: DetalleDeFolioViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.cargar() }
    val pedirUbicacion = rememberPedirUbicacion { viewModel.pedirUbicacionDeVinculacion() }
    // Descartar un `abrir` rechazado borra el folio del teléfono: no queda
    // nada que pintar y se vuelve a la bandeja.
    if (state.folioDescartado) {
        LaunchedEffect(Unit) { onAtras() }
    }
    DetalleDeFolioContenido(
        state = state,
        onRecolectar = { articuloRef -> onRecolectar(viewModel.folioRef, articuloRef) },
        onEntregar = { onEntregar(viewModel.folioRef) },
        onReintentar = viewModel::reintentar,
        onDescartar = viewModel::descartar,
        onRecargar = viewModel::cargar,
        onAtras = onAtras,
        vinculacion = AccionesDeVinculacion(
            onAbrir = {
                viewModel.abrirVinculacion()
                pedirUbicacion()
            },
            onPedirUbicacion = pedirUbicacion,
            onCerrar = viewModel::cerrarVinculacion,
            onElegirVenta = viewModel::elegirVentaParaVincular,
            onVincular = viewModel::vincular
        )
    )
}

/**
 * La recolección de un artículo.
 *
 * La cámara vive acá y no en el ViewModel: el contrato `TakePicture()` necesita
 * `android.net.Uri` y el ViewModel sólo publica el `content://` en su estado. Al
 * terminar, vuelve al detalle.
 */
@Composable
private fun RutaDeRecoleccion(
    onAtras: () -> Unit,
    onGuardado: () -> Unit,
    viewModel: RecoleccionViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val camara = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (ok) viewModel.fotoTomada() else viewModel.fotoCancelada()
    }
    LaunchedEffect(Unit) { viewModel.cargar() }
    val pedirUbicacion = rememberPedirUbicacion { viewModel.pedirUbicacion() }
    LaunchedEffect(Unit) { pedirUbicacion() }
    val destino = state.destinoDeFoto
    if (destino != null) {
        LaunchedEffect(destino) { camara.launch(Uri.parse(destino)) }
    }
    val guardado = state.guardado
    if (guardado) {
        LaunchedEffect(guardado) {
            onGuardado()
            viewModel.guardadoNavegado()
        }
    }
    RecoleccionContenido(
        state = state,
        onAccion = viewModel::elegirAccion,
        onTomarFoto = viewModel::tomarFoto,
        onQuitarFoto = viewModel::quitarFoto,
        onPedirUbicacion = pedirUbicacion,
        onGuardar = viewModel::guardar,
        onAtras = onAtras,
        leerFoto = viewModel::leerFoto
    )
}

/**
 * La entrega sin firma (D7).
 *
 * Espera hasta 30 s por la ubicación; si no llega, permite guardar igual y
 * ofrece "No se pudo entregar".
 */
@Composable
private fun RutaDeEntrega(
    onAtras: () -> Unit,
    onGuardado: () -> Unit,
    onNoSePudoEntregar: () -> Unit,
    viewModel: EntregaViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val pedirUbicacion = rememberPedirUbicacion { viewModel.pedirUbicacion() }
    LaunchedEffect(Unit) { pedirUbicacion() }
    val guardado = state.guardado
    if (guardado) {
        LaunchedEffect(guardado) {
            onGuardado()
            viewModel.guardadoNavegado()
        }
    }
    EntregaContenido(
        state = state,
        onPedirUbicacion = pedirUbicacion,
        onGuardar = viewModel::guardar,
        onNoSePudoEntregar = onNoSePudoEntregar,
        onAtras = onAtras
    )
}

@Composable
private fun RutaDeNoSePudoEntregar(
    onAtras: () -> Unit,
    onRegistrado: () -> Unit,
    viewModel: NoSePudoEntregarViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val pedirUbicacion = rememberPedirUbicacion { viewModel.pedirUbicacion() }
    LaunchedEffect(Unit) { pedirUbicacion() }
    val registrado = state.registrado
    if (registrado) {
        LaunchedEffect(registrado) {
            onRegistrado()
            viewModel.registradoNavegado()
        }
    }
    NoSePudoEntregarContenido(
        subtitulo = viewModel.folioRef,
        state = state,
        onMotivo = viewModel::elegirMotivo,
        onNota = viewModel::cambiarNota,
        onRegistrar = viewModel::registrar,
        onAtras = onAtras,
        onPedirUbicacion = pedirUbicacion
    )
}
