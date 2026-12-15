package com.example.msp_app.features.sales.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.NavHostController
import com.example.msp_app.BuildConfig
import com.example.msp_app.core.common.time.AppClock
import com.example.msp_app.core.common.time.AppTime
import com.example.msp_app.core.utils.ResultState
import com.example.msp_app.data.models.sale.Sale
import com.example.msp_app.feature.garantias.ui.GarantiasV2Rutas
import com.example.msp_app.feature.garantias.ui.components.SeccionGarantiasDeVenta
import com.example.msp_app.features.products.viewmodels.ProductsViewModel
import com.example.msp_app.features.sales.SaleIdSpaces
import com.example.msp_app.features.sales.components.CustomMap
import com.example.msp_app.features.sales.components.guaranteeSection.GuaranteeSection
import com.example.msp_app.features.sales.components.paymentshistorysection.PaymentsHistory
import com.example.msp_app.features.sales.components.sale_item.SaleItem
import com.example.msp_app.features.sales.components.saleactionssection.SaleActionSection
import com.example.msp_app.features.sales.components.saleclientdetailssection.SaleClientDetailsSection
import com.example.msp_app.features.sales.components.saleclientsettlement.SaleClienteSettlement
import com.example.msp_app.features.sales.components.saleproductssection.SaleProductsSection
import com.example.msp_app.features.sales.components.salesummarybar.PaymentProgressCard
import com.example.msp_app.features.sales.viewmodels.SaleDetailsViewModel
import com.example.msp_app.features.sales.viewmodels.SalesViewModel
import com.example.msp_app.navigation.Screen
import com.example.msp_app.navigation.menu.MenuDeLaApp
import com.example.msp_app.ui.theme.ThemeController
import java.time.Duration
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first

@Composable
fun SaleDetailsScreen(saleId: Int, navController: NavHostController) {
    val viewModel: SaleDetailsViewModel = viewModel()
    val salesViewModel: SalesViewModel = viewModel()

    val state by viewModel.saleState.collectAsState()

    LaunchedEffect(Unit) {
        viewModel.loadSaleDetails(saleId)

        val saleSuccess = viewModel.saleState
            .filterIsInstance<ResultState.Success<Sale>>()
            .first()

        saleSuccess.data.CLIENTE_ID.let { clientId ->
            salesViewModel.getSalesByClientId(clientId)
        }
        // El argumento de la ruta es el `DOCTO_CC_ACR_ID` (lo exige `loadSaleDetails` de
        // arriba, que resuelve con `SaleDao.getById`). `overdue_payments_view` indexa por
        // `sales.DOCTO_CC_ID`, así que el id sale de la venta YA CARGADA, no de la ruta:
        // los dos consumidores de este `LaunchedEffect` piden columnas distintas.
        salesViewModel.getOverduePaymentBySaleId(SaleIdSpaces.forOverdueView(saleSuccess.data))
    }

    MenuDeLaApp(
        navController = navController
    ) { openDrawer ->
        Scaffold { paddingValues ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
            ) {
                when (val result = state) {
                    is ResultState.Idle, is ResultState.Offline -> {
                        Text("No hay datos")
                    }

                    is ResultState.Loading -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }

                    is ResultState.Error -> {
                        Text("Error: ${result.message}")
                    }

                    is ResultState.Success -> {
                        val sale = result.data
                        if (sale != null) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                            ) {
                                SaleDetailsContent(
                                    sale = sale,
                                    navController = navController,
                                    openDrawer = openDrawer
                                )
                            }
                        } else {
                            Text("No se encontró la venta")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SaleDetailsContent(sale: Sale, navController: NavController, openDrawer: () -> Unit) {
    val isDark = ThemeController.isDarkMode

    val productsViewModel: ProductsViewModel = viewModel()
    val salesViewModel: SalesViewModel = viewModel()
    val productsState by productsViewModel.productsByFolioState.collectAsState()
    val salesByClientIdState by salesViewModel.salesByClientState.collectAsState()
    val overduePaymentBySaleState by salesViewModel.overduePaymentBySaleState.collectAsState()

    LaunchedEffect(sale.FOLIO) {
        productsViewModel.getProductsByFolio(sale.FOLIO)
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .padding(bottom = 20.dp)
            .background(
                MaterialTheme.colorScheme.background
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight()
        ) {
            CustomMap(
                onClick = {
                    navController.navigate(
                        Screen.SaleMap.createRoute(saleId = SaleIdSpaces.forSalePayments(sale))
                    )
                }
            )

            SaleClientDetailsSection(
                sale,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(top = 100.dp)
            )

            IconButton(
                onClick = openDrawer,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
                    .background(
                        MaterialTheme.colorScheme.background.copy(alpha = 0.9f),
                        shape = CircleShape
                    )
            ) {
                Icon(Icons.Default.Menu, contentDescription = "Menú")
            }
        }
        Spacer(Modifier.height(10.dp))
        SaleClienteSettlement(
            sale
        )

        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "Otras ventas del cliente",
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        when (val result = salesByClientIdState) {
            is ResultState.Idle, is ResultState.Offline -> {
                Text("No hay ventas del cliente")
            }

            is ResultState.Loading -> {
                Text("Cargando ventas del cliente...")
            }

            is ResultState.Error -> {
                Text("Error: ${result.message}")
            }

            is ResultState.Success -> {
                if (result.data.size <= 1) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(100.dp)
                            .padding(horizontal = 16.dp)
                            .background(
                                Color.LightGray.copy(alpha = 0.5f),
                                shape = RoundedCornerShape(16.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("No hay otras ventas del cliente")
                    }
                } else {
                    result.data.forEach { saleItem ->
                        if (saleItem.DOCTO_CC_ID == sale.DOCTO_CC_ID) return@forEach
                        SaleItem(
                            sale = saleItem,
                            onClick = {
                                navController.navigate(
                                    Screen.SaleDetails.createRoute(
                                        saleId = SaleIdSpaces.forSaleRow(saleItem)
                                    )
                                )
                            },
                            navController = navController
                        )
                        GarantiaDeLaVenta(saleItem.CLIENTE_ID, saleItem.FOLIO, navController)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(26.dp))
        OutlinedCard(
            elevation = CardDefaults.cardElevation(defaultElevation = if (isDark) 0.dp else 6.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.background
            ),
            border = BorderStroke(
                width = 1.dp,
                color = if (isDark) Color.Gray else Color.Transparent
            ),
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .background(Color.White, RoundedCornerShape(16.dp))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 24.dp, horizontal = 16.dp)
            ) {
                Text(
                    text = "Productos",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(16.dp))
                when (val result = productsState) {
                    is ResultState.Idle, is ResultState.Offline -> {
                        Text("No hay productos")
                    }

                    is ResultState.Loading -> {
                        Text("Cargando productos...")
                    }

                    is ResultState.Error -> {
                        Text("Error: ${result.message}")
                    }

                    is ResultState.Success -> {
                        if (result.data.isEmpty()) {
                            Text("No se encontraron productos para esta venta")
                        } else {
                            SaleProductsSection(products = result.data)
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        GuaranteeSection(
            sale,
            navController
        )

        GarantiaDeLaVenta(sale.CLIENTE_ID, sale.FOLIO, navController)

        Spacer(modifier = Modifier.height(24.dp))

        // Payment progress with overdue badges
        val overdueCount = when (overduePaymentBySaleState) {
            is ResultState.Success -> {
                (overduePaymentBySaleState as ResultState.Success).data
                    ?.NUM_PAGOS_ATRASADOS?.toInt()
            }
            else -> null
        }
        val lastPaymentText = when (overduePaymentBySaleState) {
            is ResultState.Success -> {
                (overduePaymentBySaleState as ResultState.Success).data
                    ?.FECHA_ULT_PAGO?.let { formatElapsedTime(it) }
            }
            else -> null
        }

        PaymentProgressCard(
            precioTotal = sale.PRECIO_TOTAL,
            saldoRest = sale.SALDO_REST,
            overduePayments = overdueCount,
            lastPaymentText = lastPaymentText
        )

        Spacer(modifier = Modifier.height(20.dp))

        SaleActionSection(
            sale,
            navController
        )

        Spacer(modifier = Modifier.height(24.dp))

        Column(
            modifier = Modifier.fillMaxWidth(0.92f),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                "Historial de pagos",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp,
                textAlign = TextAlign.Left
            )
            Spacer(modifier = Modifier.height(8.dp))
            PaymentsHistory(sale, navController)
        }
    }
}

/**
 * Renders "Hace X" (elapsed time since the last payment) for the overdue-payments card.
 *
 * **Zone-consistency audit (Task 9):** both operands of [Duration.between] must be in the
 * SAME zone or the elapsed value is meaningless. Before this migration, `lastPaymentDateTime`
 * came from `Instant.parse(...).atZone(ZoneId.systemDefault())` (device zone) and `now` came
 * from a bare `LocalDateTime.now()` (also implicitly device zone via
 * `Clock.systemDefaultZone()`) — self-consistent only by accident, and it made the rendered
 * elapsed string depend on the device's configured timezone. Both sides now go through
 * [AppTime]'s business zone ([AppTime.toBusinessDateTime] / [AppTime.nowInBusinessZone]), so
 * the result is deterministic and independent of the device's zone. [clock] follows the same
 * seam as [com.example.msp_app.features.payments.newpayment.currentPaymentTimestamp]: this is
 * a top-level function called directly from the `SaleDetailsContent` composable (no owning
 * ViewModel for this calculation), so a default-parameter [AppClock] is the minimum-viable
 * testable seam rather than plumbing a clock through `SaleDetailsViewModel`, which has no other
 * "now" concept.
 */
fun formatElapsedTime(lastPaymentDateIso: String, clock: AppClock = AppClock.System): String {
    val lastPaymentInstant = AppTime.parseWireFormatOrNull(lastPaymentDateIso)
        ?: return "Sin datos"
    val lastPaymentDateTime = AppTime.toBusinessDateTime(lastPaymentInstant)

    val now = AppTime.nowInBusinessZone(clock)
    val duration = Duration.between(lastPaymentDateTime, now)
    val totalMinutes = duration.toMinutes()
    val totalHours = duration.toHours()
    val totalDays = duration.toDays()
    val weeks = totalDays / 7
    val months = totalDays / 30
    val years = totalDays / 365

    val elapsed = when {
        years > 0 -> "$years año${if (years > 1) "s" else ""}"
        months > 0 -> "$months mes${if (months > 1) "es" else ""}"
        weeks > 0 -> "$weeks semana${if (weeks > 1) "s" else ""}"
        totalDays > 0 -> "$totalDays día${if (totalDays > 1) "s" else ""}"
        totalHours > 0 -> "${totalHours % 24} hora${if ((totalHours % 24) > 1) "s" else ""}"
        totalMinutes > 0 -> "${totalMinutes % 60} minuto${if ((totalMinutes % 60) > 1) "s" else ""}"
        else -> "unos segundos"
    }

    return "Hace $elapsed"
}

/**
 * "Garantía" / "Ver folio" de garantías v2 en una venta. La sección y lo que
 * decide viven en `:feature:garantias`; aquí sólo se coloca y se navega. La
 * captura v2 sólo está registrada en devlocal (`BuildConfig.GARANTIAS_V2`).
 */
@Composable
private fun GarantiaDeLaVenta(clienteId: Int, folio: String, navController: NavController) {
    if (!BuildConfig.GARANTIAS_V2) return
    SeccionGarantiasDeVenta(
        clienteId = clienteId,
        folio = folio,
        onAbrirGarantia = { cliente, venta ->
            navController.navigate(GarantiasV2Rutas.entradaAbrirDesdeVenta(cliente, venta))
        },
        onVerFolio = { folioId ->
            navController.navigate(GarantiasV2Rutas.entradaVerFolio(folioId))
        },
        modifier = Modifier.fillMaxWidth(0.92f)
    )
}
