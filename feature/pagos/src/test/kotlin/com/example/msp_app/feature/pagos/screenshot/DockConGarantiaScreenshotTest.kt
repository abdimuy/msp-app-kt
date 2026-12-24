package com.example.msp_app.feature.pagos.screenshot

import com.example.msp_app.core.designsystem.theme.FontSizeLevel
import com.example.msp_app.feature.pagos.ui.DestinoDeLaCuenta
import com.example.msp_app.feature.pagos.ui.DetalleClienteContent
import com.example.msp_app.feature.pagos.ui.DetalleClienteUiState
import com.example.msp_app.feature.pagos.ui.DetalleVentaContent
import com.example.msp_app.feature.pagos.ui.DetalleVentaUiState
import com.example.msp_app.feature.pagos.ui.GarantiaV2DeLaVenta
import com.example.msp_app.feature.pagos.ui.PagosFixtures
import com.example.msp_app.feature.pagos.ui.components.AccionDeGarantia
import com.example.msp_app.feature.pagos.ui.components.CuerpoDeAbono
import org.junit.Test

/**
 * El dock anclado con la celda **Más** y su punto, en los dos detalles.
 *
 * Con la captura de garantías encendida el detalle de venta es
 * Abonar | Visita | Más y el de cliente lleva "Más" en lugar de los tres puntos
 * pelados. Los goldens sin garantía (`pagos_venta_*`, `pagos_cliente_*`) no se
 * tocan: la bandera apagada deja el dock de hoy.
 */
class DockConGarantiaScreenshotTest : PagosScreenshotTest() {

    private val nueva = AccionDeGarantia("Nueva garantía", onAbrir = {}, conEstado = false)
    private val abierta = AccionDeGarantia(
        "Garantía G-123 · abierta",
        onAbrir = {},
        conEstado = true
    )
    private val delCliente = AccionDeGarantia(
        "Garantía",
        onAbrir = {},
        conEstado = true,
        apoyo = "1 abierta"
    )

    @Test
    fun `venta nueva light normal`() = venta("nueva", nueva, dark = false, FontSizeLevel.NORMAL)

    @Test
    fun `venta abierta light normal`() = venta(
        "abierta",
        abierta,
        dark = false,
        FontSizeLevel.NORMAL
    )

    @Test
    fun `venta abierta dark normal`() = venta("abierta", abierta, dark = true, FontSizeLevel.NORMAL)

    @Test
    fun `venta abierta light grande`() = venta(
        "abierta",
        abierta,
        dark = false,
        FontSizeLevel.GRANDE
    )

    @Test
    fun `venta abierta light muy grande`() =
        venta("abierta", abierta, dark = false, FontSizeLevel.MUY_GRANDE)

    @Test
    fun `venta abierta dark muy grande`() =
        venta("abierta", abierta, dark = true, FontSizeLevel.MUY_GRANDE)

    @Test
    fun `cliente abierta light normal`() = cliente(delCliente, dark = false, FontSizeLevel.NORMAL)

    @Test
    fun `cliente abierta dark normal`() = cliente(delCliente, dark = true, FontSizeLevel.NORMAL)

    @Test
    fun `cliente abierta light muy grande`() =
        cliente(delCliente, dark = false, FontSizeLevel.MUY_GRANDE)

    @Test
    fun `cliente nueva light normal`() = cliente(nueva, dark = false, FontSizeLevel.NORMAL)

    @Test
    fun `hoja de garantia marca la venta que ya tiene garantia`() {
        val ventas = PagosFixtures.detalleCliente().ventas
        listOf(false, true).forEach { oscuro ->
            capture(name = "pagos_hoja_garantia_${tema(oscuro)}_1_0", dark = oscuro) {
                CuerpoDeAbono(
                    cuentas = ventas,
                    elegida = null,
                    onElegir = {},
                    onContinuar = {},
                    destino = DestinoDeLaCuenta.GARANTIA,
                    garantias = mapOf(ventas.last().ventaId to "Garantía GA-013816 · abierta")
                )
            }
        }
    }

    private fun venta(
        estado: String,
        garantia: AccionDeGarantia,
        dark: Boolean,
        nivel: FontSizeLevel
    ) = capture(
        name = "pagos_venta_garantia_${estado}_${tema(dark)}_${sufijoDe(nivel)}",
        dark = dark,
        nivel = nivel
    ) {
        DetalleVentaContent(
            state = DetalleVentaUiState(cargando = false, detalle = ventaDelMock()),
            onAtras = {},
            onRegistrarAbono = {},
            onRegistrarVisita = {},
            onUsarLiquidacion = {},
            onVerAbonos = {},
            onVerGarantia = {},
            garantiaV2 = GarantiaV2DeLaVenta { garantia }
        )
    }

    private fun cliente(garantia: AccionDeGarantia, dark: Boolean, nivel: FontSizeLevel) = capture(
        name = "pagos_cliente_garantia_${if (garantia.conEstado) "abierta" else "nueva"}_" +
            "${tema(dark)}_${sufijoDe(nivel)}",
        dark = dark,
        nivel = nivel
    ) {
        DetalleClienteContent(
            state = DetalleClienteUiState(
                cargando = false,
                detalle = PagosFixtures.detalleCliente()
            ),
            onAtras = {},
            onAbrirVenta = {},
            onRegistrarAbono = {},
            onRegistrarVisita = {},
            onAlternarTema = {},
            onAlternarPrivacidad = {},
            garantia = garantia
        )
    }

    private fun tema(dark: Boolean) = if (dark) "dark" else "light"
}
