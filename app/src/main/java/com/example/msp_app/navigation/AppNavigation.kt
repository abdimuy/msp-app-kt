package com.example.msp_app.navigation

import android.os.Build
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.msp_app.MspApplication
import com.example.msp_app.components.ModernSpinner
import com.example.msp_app.core.appgate.VersionVerdict
import com.example.msp_app.core.appgate.ui.VersionBlockedScreen
import com.example.msp_app.core.appgate.ui.VersionGateViewModel
import com.example.msp_app.core.common.sync.pendingwork.domain.models.SyncContext
import com.example.msp_app.core.context.LocalAuthViewModel
import com.example.msp_app.core.sync.cobranza.CobranzaSyncObserver
import com.example.msp_app.core.sync.cobranza.CobranzaSyncProvider
import com.example.msp_app.core.sync.cobranza.UserContext
import com.example.msp_app.core.sync.pendingwork.VisitsReconcileObserver
import com.example.msp_app.core.sync.pendingwork.di.PendingWorkSyncFactory
import com.example.msp_app.core.ubicacion.UbicacionPorRuta
import com.example.msp_app.core.utils.ResultState
import com.example.msp_app.data.captura.ReanudarCapturasAlVolver
import com.example.msp_app.data.models.auth.User
import com.example.msp_app.feature.collectionreport.ui.CollectionReportScreen
import com.example.msp_app.feature.collectionreport.ui.tier2.CollectionReportScreenTier2
import com.example.msp_app.feature.collectionreport.ui.tier2.ReportTier
import com.example.msp_app.feature.collectionreport.ui.tier2.rememberReportTier
import com.example.msp_app.feature.configuracion.ui.ConfiguracionScreen
import com.example.msp_app.feature.usodedatos.ui.UsoDeDatosRutas
import com.example.msp_app.feature.usodedatos.ui.UsoDeDatosScreen
import com.example.msp_app.features.auth.screens.LoginScreen
import com.example.msp_app.features.auth.viewModels.AuthViewModel
import com.example.msp_app.features.camionetaAssignment.presentation.screens.CamionetaAssignmentScreen
import com.example.msp_app.features.camionetaAssignment.presentation.viewmodels.CamionetaAssignmentViewModel
import com.example.msp_app.features.cart.screens.CartScreen
import com.example.msp_app.features.common.NoModulesScreen
import com.example.msp_app.features.deviceProtection.DeviceBlockedScreen
import com.example.msp_app.features.deviceProtection.DeviceProtectionManager
import com.example.msp_app.features.guarantees.screens.CreateGuaranteeScreen
import com.example.msp_app.features.guarantees.screens.GuaranteeDetailScreen
import com.example.msp_app.features.guarantees.screens.GuaranteeListScreen
import com.example.msp_app.features.guarantees.screens.GuaranteeScreen
import com.example.msp_app.features.home.screens.HomeScreen
import com.example.msp_app.features.payments.screens.PaymentTicketScreen
import com.example.msp_app.features.productsInventory.screens.ProductDetailsScreen
import com.example.msp_app.features.productsInventory.screens.ProductsCatalogScreen
import com.example.msp_app.features.routes.screens.RouteMapScreen
import com.example.msp_app.features.sales.screens.EditSaleScreen
import com.example.msp_app.features.sales.screens.NewSaleScreen
import com.example.msp_app.features.sales.screens.SaleDescriptionScreen
import com.example.msp_app.features.sales.screens.SaleDetailsListScreen
import com.example.msp_app.features.sales.screens.SaleDetailsScreen
import com.example.msp_app.features.sales.screens.SaleMapScreen
import com.example.msp_app.features.sales.screens.UnifiedSalesScreen
import com.example.msp_app.features.transfers.presentation.create.NewTransferScreen
import com.example.msp_app.features.transfers.presentation.create.NewTransferViewModel
import com.example.msp_app.features.transfers.presentation.detail.TransferDetailScreen
import com.example.msp_app.features.transfers.presentation.detail.TransferDetailViewModel
import com.example.msp_app.features.transfers.presentation.list.TransfersListScreen
import com.example.msp_app.features.transfers.presentation.list.TransfersListViewModel
import com.example.msp_app.features.visit.screens.VisitTicketScreen
import com.example.msp_app.navigation.menu.CatalogoDelMenu
import com.example.msp_app.navigation.menu.MenuDeLaApp
import com.example.msp_app.ui.theme.ThemeController
import com.example.msp_app.workmanager.enqueueDiaDeCobro
import kotlinx.coroutines.launch

sealed class Screen(val route: String) {
    object Loading : Screen("loading")
    object NoModules : Screen("no_modules")
    object Login : Screen("login")
    object Home : Screen("home")

    /**
     * El detalle de venta **legado**.
     *
     * Desde la Task 21 ya no es la puerta de ninguna lista. Hasta hace poco se
     * llegaba también por el "⋯" del detalle de venta nuevo; el dueño lo quitó
     * ("no quiero volver a verla nunca más") y la única puerta que queda es "Ver
     * los N abonos" dentro de esa misma pantalla — donde vive la
     * **condonación** —cuya lógica este plan declaró intacta— junto con el mapa
     * de la venta, los productos, la garantía y el historial completo.
     *
     * ## Qué id espera esta ruta, y quién le manda otro
     *
     * `SaleDetailsScreen` resuelve su argumento con `SaleDao.getById`, que filtra
     * **`DOCTO_CC_ACR_ID`** (la llave primaria de `sales`). Eso es lo que la ruta
     * necesita, y lo que le manda el llamador nuevo —`destinosDeCobranza`, en el
     * `onVerAbonos` de `:feature:pagos`—.
     *
     * La lista "otras ventas del cliente" (`SaleDetailsScreen`) navegaba con
     * `saleItem.DOCTO_CC_ID`; ahora pasa por
     * [com.example.msp_app.features.sales.SaleIdSpaces.forSaleRow], que entrega
     * la PK. Ese archivo tiene el mapeo completo de qué id pide cada consumidor,
     * medido contra la columna por la que filtra cada consulta.
     *
     * **Ya no queda ningún llamador mandando otro id.** El último era
     * `GuaranteesScreen.kt:108`, que resolvía con `SaleDao.getById` (la PK) un
     * `saleId` que la ruta `guarantee/{saleId}` trae como `DOCTO_CC_ID` — las
     * garantías están indexadas por crédito. Se arregló donde correspondía, en la
     * consulta (`SaleDetailsViewModel.loadSaleDetailsByCreditId` →
     * `SaleDao.findByDoctoCcId`) y no en el argumento: ese argumento es el que la
     * garantía necesita, y cambiarlo habría arreglado la venta rompiendo la
     * garantía.
     */
    object SaleDetails : Screen("sales/sale_details/{saleId}") {
        fun createRoute(saleId: Int) = "sales/sale_details/$saleId"
    }

    // Ruta unificada del reporte de cobranza (Plan 5). El literal "daily_reports" se
    // CONSERVA a propósito (deep links / drawer / hábito de usuarios): solo cambió el
    // destino (ahora `:feature:collectionReport`), no el string. El antiguo
    // `WeeklyReport("weekly_reports")` se eliminó — el semanal es el toggle "Semana" del
    // reporte unificado.
    object DailyReport : Screen("daily_reports")

    object SaleMap : Screen("sales/sale_details/map/{saleId}") {
        fun createRoute(saleId: Int) = "sales/sale_details/map/$saleId"
    }

    object PaymentTicket : Screen("payment_ticket/{paymentId}") {
        fun createRoute(paymentId: String) = "payment_ticket/$paymentId"
    }

    /**
     * El ticket de visita LEGADO (recuperado el 2026-09-29, decisión del
     * dueño). No es la pantalla nueva de la Task 20 (`:feature:visitas`,
     * `VisitasRutas.TICKET`): en el legado los tres papeles se elegían a mano
     * (visita, cliente moroso, no pago) porque en Microsip eran tres tickets
     * distintos, y la pantalla nueva todavía no los tiene — ver
     * `DestinosDeCobranzaGraph.navegarAlTicketLegadoDeLaVisita`, que es a
     * dónde llega hoy "registrar visita", igual que el abono llega a
     * [PaymentTicket].
     *
     * Lleva el **`DOCTO_CC_ACR_ID`** de la venta de la visita, el mismo
     * espacio que [SaleDetails] y [Forgiveness]: `VisitTicketScreen` resuelve
     * su argumento con `SaleDetailsViewModel.loadSaleDetails`
     * (`SaleDao.getById`, la PK de `sales`), y `VisitEntity.IMPTE_DOCTO_CC_ID`
     * —de donde sale este id— ya se escribe en ese mismo espacio
     * (`RegistroDeVisitaAdapter.cuentaDeLaVisita`, `venta.DOCTO_CC_ACR_ID`).
     */
    object VisitTicket : Screen("visit_ticket/{saleId}") {
        fun createRoute(saleId: String) = "visit_ticket/$saleId"
    }

    object Guarantee : Screen("guarantee/{saleId}") {
        fun createRoute(saleId: String) = "guarantee/$saleId"
    }

    /**
     * La condonación, como destino propio.
     *
     * Hasta hoy la única puerta era el detalle de venta legado
     * ([SaleDetails]) → "Ver los N abonos" → el botón rojo "Condonación", que
     * abría [com.example.msp_app.features.forgiveness.components.NewForgivenessDialog]
     * como un diálogo montado dentro de esa pantalla. El dueño la quiere
     * también desde el detalle de venta NUEVO (`:feature:pagos`), que no
     * puede depender de `:app` ni montar ese diálogo directamente — así que
     * esta ruta es la puerta común: cualquier llamador manda el `ventaId` y
     * llega aquí, sin que el módulo nuevo sepa que `NewForgivenessDialog`
     * existe.
     *
     * **La captura NO se reescribe.** Este destino sólo resuelve la [Sale] por
     * su id y monta el mismo diálogo con `show = true`; toda la lógica de
     * condonar —prellenar `SALDO_REST`, validar `> 0` y `<= SALDO_REST`,
     * escribir el `Payment` con `FORMA_COBRO_ID = Constants.CONDONACION_ID` y
     * arrancar `UpdateLocationService`— sigue viviendo donde vivía.
     *
     * ## Qué id espera esta ruta
     *
     * El **`DOCTO_CC_ACR_ID`**, el mismo espacio que [SaleDetails] y que
     * [com.example.msp_app.feature.pagos.ui.PagosRutas.ARG_VENTA_ID]: es lo que
     * [com.example.msp_app.features.sales.viewmodels.SaleDetailsViewModel.loadSaleDetails]
     * resuelve (`SaleDao.getById`, la PK de `sales`), y lo que
     * `DetalleVentaViewModel.ventaId` ya trae resuelto del lado nuevo. **No**
     * es el `DOCTO_CC_ID` del crédito — confundir los dos espacios ya costó un
     * defecto de producción en este mismo plan (commit `721c5551`).
     */
    object Forgiveness : Screen("forgiveness/{saleId}") {
        fun createRoute(saleId: Int) = "forgiveness/$saleId"
    }

    object RouteMap : Screen("route_map")
    object ProductsCatalog : Screen("products_catalog")
    object SaleHome : Screen("sale_home")

    object ProductDetails : Screen("productDetails/{productId}") {
        fun createRoute(productId: String) = "productDetails/$productId"
    }

    object NewSale : Screen("new_sale")
    object SaleDetailsList : Screen("sales/details_list")

    object SaleDescripction : Screen("saleDescription/{localSaleId}") {
        fun creatRoute(localSaleId: String) = "saleDescription/$localSaleId"
    }

    object EditSale : Screen("editSale/{localSaleId}") {
        fun createRoute(localSaleId: String) = "editSale/$localSaleId"
    }

    object Cart : Screen("cart")

    // Transfers routes
    object TransfersList : Screen("transfers")
    object TransferDetail : Screen("transfers/{transferId}") {
        fun createRoute(transferId: Int) = "transfers/$transferId"
    }
    object NewTransfer : Screen("transfers/new?warehouseId={warehouseId}") {
        fun createRoute(warehouseId: Int = 0) = "transfers/new?warehouseId=$warehouseId"
    }

    // Camioneta Assignment route
    object CamionetaAssignment : Screen("camioneta_assignment")

    // Device Protection
    object DeviceBlocked : Screen("device_blocked")

    // Compuerta de versión mínima (Bloque C). Mismo molde que [DeviceBlocked]:
    // pantalla sin salida a la que se llega con `popUpTo(0) { inclusive = true }`,
    // fuera de cualquier `MenuDeLaApp`.
    object VersionBlocked : Screen("version_blocked")

    // Guarantee routes
    object GuaranteeList : Screen("guarantee_list")
    object CreateGuarantee : Screen("create_guarantee")
    object GuaranteeDetail : Screen("guarantee_detail/{guaranteeId}") {
        fun createRoute(guaranteeId: Int) = "guarantee_detail/$guaranteeId"
    }

    // Pantalla de Configuración (spec 2026-08-10-configuracion-tamano-letra-design.md). Ítem
    // global del menú, fuera de los grupos por `MODULOS` — ver `MenuDeLaApp`.
    object Configuracion : Screen("configuracion")
}

@RequiresApi(Build.VERSION_CODES.S)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppNavigation() {
    val authViewModel: AuthViewModel = viewModel()
    val currentUser by authViewModel.currentUser.collectAsState()
    val userDataState by authViewModel.userData.collectAsState()
    val navController = rememberNavController()
    val context = LocalContext.current
    val deviceProtection = remember { DeviceProtectionManager(context) }

    // Global device protection listener — monitors revocation while user is inside the app
    LaunchedEffect(userDataState) {
        val userData = (userDataState as? ResultState.Success<User?>)?.data ?: return@LaunchedEffect
        if (!userData.DEVICE_PROTECTION_ENABLED) return@LaunchedEffect

        val isAuthorized = deviceProtection.isDeviceAuthorized(userData)
        val currentRoute = navController.currentDestination?.route

        if (!isAuthorized && currentRoute != Screen.DeviceBlocked.route &&
            currentRoute != Screen.Loading.route && currentRoute != Screen.Login.route
        ) {
            deviceProtection.clearLocalAuthorization(userData.ID)
            navController.navigate(Screen.DeviceBlocked.route) {
                popUpTo(0) { inclusive = true }
            }
        }
    }

    // Compuerta de versión mínima (Bloque C) — hermana del watcher de arriba y
    // con la misma forma: vigila mientras el usuario ya está dentro y manda a
    // una pantalla sin salida.
    //
    // Tres diferencias deliberadas con el bloqueo por dispositivo:
    //   - se evalúa aunque NO haya sesión: una app demasiado vieja no debe
    //     poder ni intentar hablarle al servidor, y por eso el watcher vive
    //     fuera del `LaunchedEffect(userDataState)`;
    //   - `null` (todavía no se leyó la caché) NO bloquea — no saber no es lo
    //     mismo que saber que hay que bloquear;
    //   - se excluye únicamente la propia ruta de bloqueo. `Loading`/`Login`
    //     SÍ se interrumpen: si la versión ya no sirve, dejar entrar a la
    //     pantalla de login solo produce un error de red confuso.
    val versionGateViewModel: VersionGateViewModel = hiltViewModel()
    val versionVerdict by versionGateViewModel.verdict.collectAsState()

    LaunchedEffect(versionVerdict) {
        if (versionVerdict != VersionVerdict.BLOCKED) return@LaunchedEffect
        if (navController.currentDestination?.route == Screen.VersionBlocked.route) {
            return@LaunchedEffect
        }
        navController.navigate(Screen.VersionBlocked.route) {
            popUpTo(0) { inclusive = true }
        }
    }

    // Session pending-work sync — keyed on user.ID so Firestore snapshot
    // churn on userDataState does not re-fire this. The heavy lifting runs
    // on MspApplication.applicationScope so it survives cancellation of this
    // LaunchedEffect (e.g. from recomposition). A process-scoped gate inside
    // the use case enforces idempotency.
    LaunchedEffect(
        key1 = (userDataState as? ResultState.Success<User?>)?.data?.ID
    ) {
        val user = (userDataState as? ResultState.Success<User?>)?.data ?: return@LaunchedEffect
        val userId = user.ID.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
        val syncCtx = SyncContext(
            userId = userId,
            userEmail = user.EMAIL.takeIf { it.isNotBlank() }
        )
        val app = context.applicationContext as MspApplication
        app.applicationScope.launch {
            try {
                PendingWorkSyncFactory.createUseCase(app).execute(syncCtx)
            } catch (t: Throwable) {
                // Defense in depth: never let an exception escape to the UI layer.
                Log.e("SessionSync", "Unexpected error in session-sync", t)
            }
        }
    }

    val authedUserData = (userDataState as? ResultState.Success<User?>)?.data

    // Task 11 — visitas reconciler triggers (app open, periodic, connectivity).
    // Gated on "authenticated", not on ZONA_CLIENTE_ID like the cobranza block
    // below: a pending visita can exist for a collector with no zone assigned
    // yet. See VisitsReconcileObserver's KDoc for why it is not merged into
    // CobranzaSyncObserver.
    if (authedUserData != null) {
        VisitsReconcileObserver()
        // E-APP-119 (D15): visitas y garantías capturadas sin escribir se
        // reanudan al volver a la app, en primer plano.
        ReanudarCapturasAlVolver()
    }

    // Drive the cobranza incremental sync (ventas + pagos) while the user is
    // authenticated and has a zona assigned. The manager polls every 30 s
    // and reacts to connectivity changes; the observer ties its lifecycle
    // to the host's ON_START/ON_STOP.
    //
    // FECHA_CARGA_INICIAL (Firestore) marca el inicio de la ventana visible
    // del cobrador: se envía como `?desde=` al backend para conservar las
    // saldadas con pago en ventana, y dispara el prune local cuando cambia.
    if (authedUserData != null && authedUserData.ZONA_CLIENTE_ID > 0) {
        val zonaActual = authedUserData.ZONA_CLIENTE_ID
        val fechaCargaInicialIso = authedUserData.FECHA_CARGA_INICIAL
            ?.toDate()?.toInstant()?.toString()
        val cobranzaSyncManager = remember { CobranzaSyncProvider.get(context) }
        // Empuja el contexto vigente al provider en cada cambio. Como el
        // manager lee `currentContext.value` en cada tick, este push es
        // suficiente para que el siguiente sync use la zona/fecha nueva
        // — sin reconstruir el manager (rompería el ciclo del observer).
        LaunchedEffect(zonaActual, fechaCargaInicialIso) {
            CobranzaSyncProvider.setContext(
                UserContext(
                    zona = zonaActual,
                    fechaCargaInicial = authedUserData.FECHA_CARGA_INICIAL
                        ?.toDate()?.toInstant()
                )
            )
        }
        // El día de cobro (franja del detalle de venta): su propio worker, aparte
        // del sync de pagos y saldos. Se programa por zona; el worker baja una
        // vez al día y, si falla, deja lo guardado.
        LaunchedEffect(zonaActual) { enqueueDiaDeCobro(context, zonaActual) }
        // Cuando FECHA_CARGA_INICIAL avanza (típicamente al cambiar de
        // semana) las saldadas cuyos pagos quedaron fuera de la nueva
        // ventana deben evictarse sin esperar al siguiente tick — el sync
        // incremental no propaga estas bajas porque el row del backend
        // no cambió.
        LaunchedEffect(fechaCargaInicialIso) {
            val iso = fechaCargaInicialIso ?: return@LaunchedEffect
            runCatching { cobranzaSyncManager.pruneSaldadasFueraDeVentana(iso) }
                .onFailure { Log.w("AppNavigation", "prune saldadas falló: ${it.message}") }
        }
        CobranzaSyncObserver(cobranzaSyncManager)
    }

    CompositionLocalProvider(LocalAuthViewModel provides authViewModel) {
        Box(modifier = Modifier.fillMaxSize()) {
            NavHost(
                navController = navController,
                startDestination = Screen.Loading.route
            ) {
                composable(Screen.Loading.route) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        ModernSpinner(size = 80.dp)
                    }

                    LaunchedEffect(currentUser, userDataState) {
                        when {
                            currentUser == null -> {
                                navController.navigate(Screen.Login.route) {
                                    popUpTo(Screen.Loading.route) { inclusive = true }
                                }
                            }

                            userDataState is ResultState.Success -> {
                                val userData = (userDataState as ResultState.Success<User?>).data

                                // Device protection check
                                if (userData != null && userData.DEVICE_PROTECTION_ENABLED) {
                                    val isAuthorized = deviceProtection.isDeviceAuthorized(userData)
                                    if (!isAuthorized) {
                                        // Check local cache for offline support
                                        val locallyAuthorized =
                                            deviceProtection.isLocallyAuthorized(userData.ID)
                                        if (!locallyAuthorized) {
                                            deviceProtection.registerAsPending(userData)
                                            navController.navigate(Screen.DeviceBlocked.route) {
                                                popUpTo(Screen.Loading.route) { inclusive = true }
                                            }
                                            return@LaunchedEffect
                                        }
                                    }
                                }

                                val modulos = userData?.MODULOS ?: emptyList()

                                val destination = when {
                                    modulos.isEmpty() -> Screen.NoModules.route
                                    modulos.contains("COBRO") -> Screen.Home.route
                                    modulos.contains("VENTAS") -> Screen.SaleHome.route
                                    modulos.contains("ALMACEN") -> Screen.TransfersList.route
                                    modulos.contains(
                                        "GARANTIAS"
                                    ) -> CatalogoDelMenu.rutaDeGarantias()
                                    else -> Screen.NoModules.route
                                }

                                navController.navigate(destination) {
                                    popUpTo(Screen.Loading.route) { inclusive = true }
                                }
                            }
                        }
                    }
                }

                composable(Screen.NoModules.route) {
                    NoModulesScreen(navController = navController)
                }

                composable(Screen.DeviceBlocked.route) {
                    DeviceBlockedScreen(
                        deviceLabel = deviceProtection.deviceLabel,
                        onLogout = {
                            val userData = (userDataState as? ResultState.Success<User?>)?.data
                            userData?.let { deviceProtection.clearLocalAuthorization(it.ID) }
                            authViewModel.logout()
                            navController.navigate(Screen.Login.route) {
                                popUpTo(0) { inclusive = true }
                            }
                        }
                    )

                    // Listen for authorization changes in real-time
                    LaunchedEffect(userDataState) {
                        val userData = (userDataState as? ResultState.Success<User?>)?.data
                        if (userData != null && deviceProtection.isDeviceAuthorized(userData)) {
                            val modulos = userData.MODULOS
                            val destination = when {
                                modulos.isEmpty() -> Screen.NoModules.route
                                modulos.contains("COBRO") -> Screen.Home.route
                                modulos.contains("VENTAS") -> Screen.SaleHome.route
                                modulos.contains("ALMACEN") -> Screen.TransfersList.route
                                modulos.contains("GARANTIAS") -> CatalogoDelMenu.rutaDeGarantias()
                                else -> Screen.NoModules.route
                            }
                            navController.navigate(destination) {
                                popUpTo(Screen.DeviceBlocked.route) { inclusive = true }
                            }
                        }
                    }
                }

                composable(Screen.VersionBlocked.route) {
                    // Se pasa la MISMA instancia que usa el watcher de arriba (la de
                    // la Activity): un `hiltViewModel()` aquí adentro se acotaría al
                    // `NavBackStackEntry` y crearía un segundo ViewModel que
                    // reencolaría la descarga por su cuenta.
                    VersionBlockedScreen(viewModel = versionGateViewModel)

                    // Salida legítima sin cerrar sesión: la oficina agregó este
                    // teléfono a la lista de exentos, o retiró el mínimo. Mismo
                    // patrón que el listener de autorización de [DeviceBlocked].
                    LaunchedEffect(versionVerdict) {
                        if (versionVerdict != null && versionVerdict != VersionVerdict.BLOCKED) {
                            navController.navigate(Screen.Loading.route) {
                                popUpTo(0) { inclusive = true }
                            }
                        }
                    }
                }

                composable(Screen.Login.route) {
                    LoginScreen(
                        onLoginSuccess = {
                            navController.navigate(Screen.Loading.route) {
                                popUpTo(Screen.Login.route) { inclusive = true }
                            }
                        }
                    )
                }

                composable(Screen.Home.route) {
                    HomeScreen(navController = navController)
                }

                composable(Screen.SaleDetails.route) { backStackEntry ->
                    val saleId = backStackEntry.arguments?.getString("saleId")?.toIntOrNull()
                    if (saleId != null) {
                        SaleDetailsScreen(
                            saleId = saleId,
                            navController = navController
                        )
                    } else {
                        // Sin argumento no hay venta que pintar: se vuelve por donde
                        // se entró en vez de mandar a una lista que ya no existe.
                        navController.popBackStack()
                    }
                }

                composable(Screen.DailyReport.route) {
                    // Reporte de cobranza unificado (Día/Semana en un solo tablero). El menú
                    // lateral se cablea aquí: `MenuDeLaApp` provee `openDrawer`, que se pasa como
                    // `onMenuClick` al botón de menú del propio encabezado del reporte. La
                    // selección Tier 1 / Tier 2 sigue el `fontScale` del SO (accesibilidad "Muy
                    // grande") vía [rememberReportTier].
                    //
                    // `onThemeChanged` (fix defecto visual, íconos de barra de estado): el reporte
                    // tiene su PROPIO tema local (`state.darkTheme`, desacoplado de
                    // `ThemeController` por diseño — ver KDoc de `CollectionReportScreen`); sin
                    // este cableo la barra de sistema se queda con la apariencia de ANTES de
                    // entrar al reporte y los íconos se vuelven invisibles si el reporte cambia a
                    // oscuro mientras el resto de la app sigue en claro. `DisposableEffect`
                    // restaura la apariencia al tema real de la app (`isDarkMode`) al SALIR de esta
                    // ruta, para que el reporte no deje los íconos "pegados" a su último estado al
                    // navegar a otra pantalla.
                    DisposableEffect(Unit) {
                        onDispose {
                            ThemeController.reportStatusBarAppearanceDark(
                                ThemeController.isDarkMode
                            )
                        }
                    }
                    MenuDeLaApp(navController = navController) { openDrawer ->
                        when (rememberReportTier()) {
                            ReportTier.TIER_2 -> CollectionReportScreenTier2(
                                navController = navController,
                                onMenuClick = openDrawer,
                                onThemeChanged = ThemeController::reportStatusBarAppearanceDark
                            )

                            ReportTier.TIER_1 -> CollectionReportScreen(
                                navController = navController,
                                onMenuClick = openDrawer,
                                onThemeChanged = ThemeController::reportStatusBarAppearanceDark
                            )
                        }
                    }
                }

                composable(Screen.SaleMap.route) { backStackEntry ->
                    val saleId = backStackEntry.arguments?.getString("saleId")?.toIntOrNull()
                    if (saleId != null) {
                        SaleMapScreen(navController = navController, saleId = saleId)
                    }
                }

                composable(Screen.PaymentTicket.route) { backStackEntry ->
                    val paymentId = backStackEntry.arguments?.getString("paymentId")
                    if (paymentId != null) {
                        PaymentTicketScreen(
                            paymentId = paymentId,
                            navController = navController
                        )
                    }
                }

                composable(Screen.VisitTicket.route) { backStackEntry ->
                    val saleIdString = backStackEntry.arguments?.getString("saleId")
                    val saleId = saleIdString?.toIntOrNull()
                    if (saleId != null) {
                        VisitTicketScreen(saleId = saleId, navController = navController)
                    }
                }

                composable(Screen.Guarantee.route) { backStackEntry ->
                    val saleIdString = backStackEntry.arguments?.getString("saleId")
                    val saleId = saleIdString?.toIntOrNull()
                    if (saleId != null) {
                        GuaranteeScreen(saleId = saleId, navController = navController)
                    }
                }

                composable(Screen.RouteMap.route) {
                    RouteMapScreen(navController = navController)
                }

                composable(Screen.ProductsCatalog.route) {
                    ProductsCatalogScreen(navController = navController)
                }

                composable(Screen.SaleHome.route) {
                    UnifiedSalesScreen(navController = navController)
                }

                composable("productDetails/{productId}") { backStackEntry ->
                    val productId = backStackEntry.arguments?.getString("productId")
                    ProductDetailsScreen(
                        productId = productId.toString(),
                        navController = navController
                    )
                }

                composable(Screen.NewSale.route) {
                    NewSaleScreen(navController = navController)
                }

                composable(Screen.SaleDetailsList.route) {
                    SaleDetailsListScreen(navController = navController)
                }

                composable("saleDescription/{localSaleId}") { backStackEntry ->
                    val localSaleId = backStackEntry.arguments?.getString("localSaleId")
                    SaleDescriptionScreen(
                        localSaleId = localSaleId.toString(),
                        navController = navController
                    )
                }

                composable(Screen.EditSale.route) { backStackEntry ->
                    val localSaleId = backStackEntry.arguments?.getString("localSaleId")
                    if (localSaleId != null) {
                        EditSaleScreen(
                            localSaleId = localSaleId,
                            navController = navController
                        )
                    }
                }

                composable(Screen.Cart.route) {
                    CartScreen(
                        navController = navController
                    )
                }

                // Transfers routes
                composable(Screen.TransfersList.route) {
                    val viewModel: TransfersListViewModel = viewModel()
                    TransfersListScreen(
                        viewModel = viewModel,
                        navController = navController,
                        onTransferClick = { transferId ->
                            navController.navigate(Screen.TransferDetail.createRoute(transferId))
                        },
                        onCreateTransferClick = { warehouseId ->
                            navController.navigate(Screen.NewTransfer.createRoute(warehouseId))
                        }
                    )
                }

                composable(Screen.NewTransfer.route) { backStackEntry ->
                    val warehouseId = backStackEntry.arguments?.getString("warehouseId")?.toIntOrNull() ?: 0
                    val viewModel: NewTransferViewModel = viewModel()
                    NewTransferScreen(
                        viewModel = viewModel,
                        navController = navController,
                        preselectedWarehouseId = warehouseId
                    )
                }

                composable(Screen.TransferDetail.route) { backStackEntry ->
                    val transferId = backStackEntry.arguments?.getString(
                        "transferId"
                    )?.toIntOrNull()
                    if (transferId != null) {
                        val viewModel: TransferDetailViewModel = viewModel()
                        TransferDetailScreen(
                            transferId = transferId,
                            viewModel = viewModel,
                            navController = navController
                        )
                    }
                }

                // Guarantee routes
                composable(Screen.GuaranteeList.route) {
                    GuaranteeListScreen(navController = navController)
                }

                composable(Screen.CreateGuarantee.route) {
                    CreateGuaranteeScreen(navController = navController)
                }

                composable(Screen.GuaranteeDetail.route) { backStackEntry ->
                    val guaranteeId =
                        backStackEntry.arguments?.getString("guaranteeId")?.toIntOrNull()
                    if (guaranteeId != null) {
                        GuaranteeDetailScreen(
                            guaranteeId = guaranteeId,
                            navController = navController
                        )
                    }
                }

                // Camioneta Assignment route
                composable(Screen.CamionetaAssignment.route) {
                    val viewModel: CamionetaAssignmentViewModel = viewModel()
                    CamionetaAssignmentScreen(
                        navController = navController,
                        viewModel = viewModel
                    )
                }

                // Cobranza y visitas (Tasks 16-20), cableadas por la Task 21.
                // El grafo vive en `DestinosDeCobranzaGraph.kt` para que un test
                // pueda montarlo con un `TestNavHostController` y afirmar destino y
                // argumentos sobre EL MISMO código que corre en la app.
                destinosDeCobranza(navController, context)

                // Pantalla de Configuración (Task 3, spec
                // 2026-08-10-configuracion-tamano-letra-design.md). Se apila sobre la pantalla
                // vigente (sin `popUpTo`) — su propio header lleva el affordance de regreso
                // (`navController.popBackStack()`), no un drawer/hamburguesa, así que no se envuelve
                // en `MenuDeLaApp` (mismo criterio que `RouteMapScreen`/`GuaranteeListScreen`,
                // pantallas simples que no re-abren el menú).
                // "Uso de datos" (E-APP-175): se apila como Configuración, con su propio regreso.
                composable(UsoDeDatosRutas.USO_DE_DATOS) {
                    UsoDeDatosScreen(navController = navController)
                }

                composable(Screen.Configuracion.route) {
                    ConfiguracionScreen(
                        navController = navController,
                        // "Cerrar sesión" vive aquí desde el menú lateral nuevo (spec §2.1.4).
                        onCerrarSesion = { authViewModel.logout() }
                    )
                }
            }
            UbicacionPorRuta(navController)
        }
    }
}
