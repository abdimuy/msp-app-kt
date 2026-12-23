package com.example.msp_app.feature.pagos.ui

import android.content.Context
import android.provider.Settings
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import com.example.msp_app.core.testing.RobolectricTestBase
import com.example.msp_app.core.testing.telemetry.RecordingTelemetry
import com.example.msp_app.core.testing.time.FakeClock
import com.example.msp_app.feature.pagos.application.CargarDetalleVenta
import com.example.msp_app.feature.pagos.application.DerivarEstadoDelPeriodo
import com.example.msp_app.feature.pagos.application.ResolverVentanaDeCobro
import com.example.msp_app.feature.pagos.application.ReunirCobranzaDelCliente
import com.example.msp_app.feature.pagos.data.fake.FakeDiaDeCobroPort
import com.example.msp_app.feature.pagos.data.fake.FakeGarantiasPort
import com.example.msp_app.feature.pagos.data.fake.FakeLiquidacionPort
import com.example.msp_app.feature.pagos.data.fake.FakePagosPort
import com.example.msp_app.feature.pagos.data.fake.FakePeriodoDeCobroPort
import com.example.msp_app.feature.pagos.data.fake.FakePrivacidadPort
import com.example.msp_app.feature.pagos.data.fake.FakeProductosPort
import com.example.msp_app.feature.pagos.data.fake.FakeTemaDeLaAppPort
import com.example.msp_app.feature.pagos.data.fake.FakeVentasPort
import com.example.msp_app.feature.pagos.data.fake.FakeVisitasPort
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.robolectric.annotation.Config

/**
 * **La ranura de garantías v2 del detalle de venta.**
 *
 * `:feature:pagos` no conoce garantías: `:app` le pasa [GarantiaV2DeLaVenta] y
 * el detalle sólo la coloca con el cliente y el folio **de esta venta**. Se
 * cobra que (1) con la ranura puesta se pinta con el cliente y el folio de la
 * venta, no con otros, y (2) sin ella (garantías v2 apagadas) el detalle no
 * pinta nada nuevo.
 */
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class GarantiaV2EnElDetalleDeVentaTest : RobolectricTestBase() {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val clock = FakeClock(PagosFixtures.AHORA)
    private val telemetria = RecordingTelemetry(clock)
    private val ventasPort = FakeVentasPort()
    private val pagosPort = FakePagosPort()

    @Before
    fun sembrarLaVentaYApagarAnimaciones() {
        ventasPort.ventas = PagosFixtures.datosDeVentas()
        pagosPort.pagos = PagosFixtures.pagosDeLaVenta()
        Settings.Global.putFloat(
            ApplicationProvider.getApplicationContext<Context>().contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            0f
        )
    }

    private fun viewModel(ventaId: Int) = DetalleVentaViewModel(
        savedStateHandle = SavedStateHandle(mapOf(PagosRutas.ARG_VENTA_ID to ventaId)),
        cargarDetalleVenta = CargarDetalleVenta(
            ventasPort = ventasPort,
            garantiasPort = FakeGarantiasPort(),
            productosPort = FakeProductosPort(),
            reunirCobranzaDelCliente = ReunirCobranzaDelCliente(
                ventasPort = ventasPort,
                pagosPort = pagosPort,
                visitasPort = FakeVisitasPort(),
                liquidacionPort = FakeLiquidacionPort(),
                resolverVentanaDeCobro = ResolverVentanaDeCobro(FakePeriodoDeCobroPort(), clock),
                derivarEstadoDelPeriodo = DerivarEstadoDelPeriodo(telemetria)
            ),
            clock = clock
        ),
        tema = FakeTemaDeLaAppPort(),
        privacidad = FakePrivacidadPort(),
        diaDeCobro = FakeDiaDeCobroPort(),
        telemetry = telemetria,
        io = Dispatchers.Unconfined
    )

    private fun montar(garantiaV2: GarantiaV2DeLaVenta?) {
        composeTestRule.setContent {
            DetalleVentaScreen(
                viewModel = viewModel(ventaId = PagosFixtures.VENTA_EN_PROMESA),
                onAtras = {},
                onRegistrarAbono = {},
                onRegistrarVisita = { _, _ -> },
                onVerAbonos = {},
                onVerGarantia = {},
                onVerUbicacion = { _, _, _ -> },
                onCondonar = {},
                garantiaV2 = garantiaV2
            )
        }
    }

    @Test
    fun `con la ranura puesta se pinta con el cliente y el folio de la venta`() {
        var recibido: VentaParaGarantia? = null

        montar(
            GarantiaV2DeLaVenta { venta ->
                recibido = venta
                Text(text = "slot", modifier = Modifier.testTag(TAG_DE_LA_RANURA))
            }
        )

        composeTestRule.onNodeWithTag(TAG_DE_LA_RANURA).assertExists()
        val venta = PagosFixtures.datosDeVentas().first { it.ventaId == PagosFixtures.VENTA_EN_PROMESA }
        assertEquals(venta.clienteId, recibido?.clienteId)
        assertEquals(venta.folio, recibido?.folio)
        // El nombre y la fecha viajan con la venta: la captura los muestra sin señal.
        assertEquals(venta.clienteNombre, recibido?.clienteNombre)
        assertEquals(venta.fechaVenta?.toString(), recibido?.fecha)
    }

    @Test
    fun `sin la ranura garantias v2 apagado no se pinta nada nuevo`() {
        montar(garantiaV2 = null)

        composeTestRule.onNodeWithTag(TAG_DE_LA_RANURA).assertDoesNotExist()
    }

    private companion object {
        const val TAG_DE_LA_RANURA = "garantia-v2-slot"
    }
}
