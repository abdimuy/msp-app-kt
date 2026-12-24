package com.example.msp_app.feature.garantias.screenshot

import androidx.compose.runtime.Composable
import com.example.msp_app.core.designsystem.theme.FontSizeLevel
import com.example.msp_app.feature.garantias.application.FalloDeCaptura
import com.example.msp_app.feature.garantias.application.FalloDeVentas
import com.example.msp_app.feature.garantias.domain.model.ClienteDeGarantia
import com.example.msp_app.feature.garantias.domain.model.OrigenDeFolio
import com.example.msp_app.feature.garantias.ui.AbrirFolioContenido
import com.example.msp_app.feature.garantias.ui.AbrirFolioUiState
import com.example.msp_app.feature.garantias.ui.ContratoDeVentasDelCliente
import org.junit.Test

/**
 * "Abrir folio" (`app-abrir.png`, `app-abrir-de-piso.png`) con los datos del
 * ejemplo del contrato de `GET /v2/garantias/clientes/{id}/ventas`.
 *
 * Los estados de cliente: con artículos elegidos, con una garantía abierta
 * (chip con el folio y **Ver folio**, y el aviso cuando la relectura al guardar
 * la encontró) y el error al leer las ventas con **Volver a cargar**.
 */
class AbrirFolioScreenshotTest : GarantiasScreenshotTest() {

    private val elegido = ClienteDeGarantia(
        clienteId = ContratoDeVentasDelCliente.CLIENTE_ID,
        nombre = "JOSÉ LUIS RAMÍREZ OCHOA"
    )

    private val conArticulos = AbrirFolioUiState(
        origen = OrigenDeFolio.CLIENTE,
        clienteElegido = elegido,
        ventasDelCliente = ContratoDeVentasDelCliente.cliente(),
        ventaElegidaId = ContratoDeVentasDelCliente.VENTA_LIQUIDADA,
        articulosSeleccionados = setOf(5012),
        descripcion = "Costura abierta en el respaldo"
    )

    private val desdeLaVenta = AbrirFolioUiState(
        origen = OrigenDeFolio.CLIENTE,
        clienteElegido = elegido,
        ventaFolioLocal = "S00118233",
        desdeVentaLocal = true,
        ventaFecha = "2026-03-14",
        ventasDelCliente = ContratoDeVentasDelCliente.cliente(),
        ventaElegidaId = ContratoDeVentasDelCliente.VENTA_LIQUIDADA,
        articulosSeleccionados = setOf(5012),
        descripcion = "Costura abierta en el respaldo"
    )

    private val desdeLaVentaSinSenal = AbrirFolioUiState(
        origen = OrigenDeFolio.CLIENTE,
        clienteElegido = elegido,
        ventaFolioLocal = "S00118233",
        desdeVentaLocal = true,
        ventaFecha = "2026-03-14",
        falloDeVentas = FalloDeVentas.SIN_SENAL,
        ventaFueraDeLista = true,
        descripcionDelArticulo = "Lavadora blanca 19 kg"
    )

    private val sinVentaDelCliente = AbrirFolioUiState(
        origen = OrigenDeFolio.CLIENTE,
        clienteElegido = elegido,
        sinVenta = true,
        desdeCliente = true,
        descripcionDelArticulo = "Lavadora blanca 19 kg"
    )

    @Test
    fun `abrir garantia de un cliente sin venta`() = capture(
        name = "garantias_abrir_sin_venta_cliente_light_1_0"
    ) { Abrir(sinVentaDelCliente) }

    @Test
    fun `abrir garantia desde la venta con articulos`() {
        capture(name = "garantias_abrir_desde_venta_light_1_0") { Abrir(desdeLaVenta) }
        capture(name = "garantias_abrir_desde_venta_dark_1_0", dark = true) {
            Abrir(desdeLaVenta)
        }
        capture(
            name = "garantias_abrir_desde_venta_light_2_0",
            nivel = FontSizeLevel.MUY_GRANDE
        ) { Abrir(desdeLaVenta) }
    }

    @Test
    fun `abrir garantia desde la venta sin senal escribe el articulo`() = capture(
        name = "garantias_abrir_desde_venta_sin_senal_light_1_0"
    ) { Abrir(desdeLaVentaSinSenal) }

    @Test
    fun `abrir folio origen piso en toda la matriz`() = matrizDe("garantias_abrir_piso") {
        Abrir(AbrirFolioUiState(origen = OrigenDeFolio.PISO))
    }

    @Test
    fun `abrir folio con fallo light normal`() = capture(
        name = "garantias_abrir_fallo_light_1_0"
    ) {
        Abrir(
            AbrirFolioUiState(origen = OrigenDeFolio.PISO, fallo = FalloDeCaptura.SIN_DESCRIPCION)
        )
    }

    @Test
    fun `abrir folio de cliente con articulos`() {
        capture(name = "garantias_abrir_con_articulos_light_1_0") { Abrir(conArticulos) }
        capture(name = "garantias_abrir_con_articulos_dark_1_0", dark = true) {
            Abrir(conArticulos)
        }
        capture(
            name = "garantias_abrir_con_articulos_light_2_0",
            nivel = FontSizeLevel.MUY_GRANDE
        ) { Abrir(conArticulos) }
    }

    @Test
    fun `abrir folio con garantia abierta light normal`() = capture(
        name = "garantias_abrir_garantia_abierta_light_1_0"
    ) {
        Abrir(
            AbrirFolioUiState(
                origen = OrigenDeFolio.CLIENTE,
                clienteElegido = elegido,
                ventasDelCliente = ContratoDeVentasDelCliente.clienteConAmbasAbiertas(),
                ventaElegidaId = null,
                garantiaAbiertaAlGuardar = ContratoDeVentasDelCliente.clienteConAmbasAbiertas()
                    .ventas.first().garantiaAbierta
            )
        )
    }

    @Test
    fun `abrir folio con error al leer ventas light normal`() = capture(
        name = "garantias_abrir_error_light_1_0"
    ) {
        Abrir(
            AbrirFolioUiState(
                origen = OrigenDeFolio.CLIENTE,
                clienteElegido = elegido,
                falloDeVentas = FalloDeVentas.SIN_SENAL
            )
        )
    }

    @Composable
    private fun Abrir(state: AbrirFolioUiState) {
        AbrirFolioContenido(
            state = state,
            onOrigen = {},
            onBusqueda = {},
            onCliente = {},
            onDescripcion = {},
            onClave = {},
            onDescripcionDelArticulo = {},
            onGuardar = {},
            onAtras = {}
        )
    }

    private fun matrizDe(nombre: String, contenido: @Composable () -> Unit) {
        listOf(false, true).forEach { dark ->
            listOf(
                FontSizeLevel.NORMAL,
                FontSizeLevel.GRANDE,
                FontSizeLevel.MUY_GRANDE
            ).forEach { nivel ->
                capture(
                    name = "${nombre}_${if (dark) "dark" else "light"}_${sufijoDe(nivel)}",
                    dark = dark,
                    nivel = nivel,
                    content = contenido
                )
            }
        }
    }
}
