package com.example.msp_app.feature.pagos.screenshot

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.msp_app.core.designsystem.theme.FontSizeLevel
import com.example.msp_app.feature.pagos.ui.DetalleClienteContent
import com.example.msp_app.feature.pagos.ui.DetalleClienteUiState
import com.example.msp_app.feature.pagos.ui.DetalleVentaContent
import com.example.msp_app.feature.pagos.ui.DetalleVentaUiState
import com.example.msp_app.feature.pagos.ui.GarantiaV2DeLaVenta
import com.example.msp_app.feature.pagos.ui.GarantiasEnElCliente
import com.example.msp_app.feature.pagos.ui.PagosFixtures
import com.example.msp_app.feature.pagos.ui.components.AccionDeGarantia
import com.example.msp_app.feature.pagos.ui.components.BandaDeGarantia
import com.example.msp_app.feature.pagos.ui.components.BandaDeGarantiaEnPantalla
import com.example.msp_app.feature.pagos.ui.components.CuerpoDeGarantiasAbiertas
import com.example.msp_app.feature.pagos.ui.components.TonoDeGarantia
import com.example.msp_app.feature.pagos.ui.components.bandaDelCliente
import org.junit.Test

/**
 * La banda de garantía en el detalle de venta y en el de cliente, por tono.
 * Referencia de lenguaje visual: la banda de la promesa de `pagos_venta_light_1_0`.
 */
class BandaDeGarantiaScreenshotTest : PagosScreenshotTest() {

    private val accion =
        AccionDeGarantia("Garantía GA-002781 · abierta", onAbrir = {}, conEstado = true)

    @Test
    fun `venta en curso light normal`() = venta("en_curso", BandasDePrueba.enCurso)

    @Test
    fun `venta lista light normal`() = venta("lista", BandasDePrueba.lista)

    @Test
    fun `venta atencion light normal`() = venta("atencion", BandasDePrueba.atencion)

    @Test
    fun `venta por enviar light normal`() = venta("por_enviar", BandasDePrueba.porEnviar)

    @Test
    fun `venta en curso dark normal`() = venta("en_curso", BandasDePrueba.enCurso, dark = true)

    @Test
    fun `venta te toca light muy grande`() =
        venta("te_toca", BandasDePrueba.teToca, nivel = FontSizeLevel.MUY_GRANDE)

    @Test
    fun `cliente con una garantia light normal`() = cliente("una", listOf(BandasDePrueba.enCurso))

    @Test
    fun `cliente con dos garantias light normal`() =
        cliente("dos", listOf(BandasDePrueba.enCurso, BandasDePrueba.porEnviar))

    /**
     * A 2.0 la banda del cliente cae debajo del pliegue en la pantalla entera:
     * se fotografía sola, para ver que el resumen se parte por palabras.
     */
    @Test
    fun `banda del cliente con dos garantias light muy grande`() = capture(
        name = "pagos_cliente_banda_dos_sola_light_2_0",
        nivel = FontSizeLevel.MUY_GRANDE
    ) {
        Box(Modifier.padding(16.dp)) {
            BandaDeGarantiaEnPantalla(
                banda = checkNotNull(
                    bandaDelCliente(
                        listOf(BandasDePrueba.enCurso, BandasDePrueba.porEnviar),
                        PagosFixtures.detalleCliente().ventas
                    )
                ),
                onTocar = {}
            )
        }
    }

    @Test
    fun `hoja de garantias abiertas light normal`() =
        capture(name = "pagos_hoja_garantias_abiertas_light_1_0") {
            CuerpoDeGarantiasAbiertas(
                bandas = listOf(BandasDePrueba.enCurso, BandasDePrueba.porEnviar),
                ventas = PagosFixtures.detalleCliente().ventas,
                onAbrir = {}
            )
        }

    private fun venta(
        tono: String,
        banda: BandaDeGarantia,
        dark: Boolean = false,
        nivel: FontSizeLevel = FontSizeLevel.NORMAL
    ) = capture(
        name = "pagos_venta_banda_${tono}_${if (dark) "dark" else "light"}_${sufijoDe(nivel)}",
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
            garantiaV2 = GarantiaV2DeLaVenta(banda = { banda }) { accion }
        )
    }

    private fun cliente(
        cuantas: String,
        bandas: List<BandaDeGarantia>,
        nivel: FontSizeLevel = FontSizeLevel.NORMAL
    ) = capture(
        name = "pagos_cliente_banda_${cuantas}_light_${sufijoDe(nivel)}",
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
            garantia = AccionDeGarantia(
                "Garantía",
                onAbrir = {},
                conEstado = true,
                apoyo = "1 abierta"
            ),
            garantiasAbiertas = GarantiasEnElCliente(bandas = bandas)
        )
    }
}

/** Bandas como las redacta `:feature:garantias` (ver `BandasDeGarantia`). */
internal object BandasDePrueba {
    val enCurso = BandaDeGarantia(
        titulo = "Garantía en la oficina",
        subtitulo = "No te toca nada por ahora · paso 3 de 5",
        tono = TonoDeGarantia.EN_CURSO,
        paso = 3,
        pasosTotal = 5,
        referencia = "8d0c",
        ventaFolio = "V-5188",
        estadoCorto = "en la oficina"
    )
    val teToca = BandaDeGarantia(
        titulo = "Garantía abierta",
        subtitulo = "Te toca recolectarlo · paso 1 de 5",
        tono = TonoDeGarantia.TE_TOCA,
        paso = 1,
        pasosTotal = 5,
        referencia = "3f1e",
        ventaFolio = "V-5188",
        estadoCorto = "por recolectar"
    )
    val lista = BandaDeGarantia(
        titulo = "Listo para entregar",
        subtitulo = "Te toca entregarla en tu visita · paso 4 de 5",
        tono = TonoDeGarantia.LISTA,
        paso = 4,
        pasosTotal = 5,
        referencia = "8d0c",
        ventaFolio = "V-5188",
        estadoCorto = "por entregar"
    )
    val atencion = BandaDeGarantia(
        titulo = "Garantía en la oficina",
        subtitulo = "No te toca nada por ahora · paso 3 de 5",
        tono = TonoDeGarantia.ATENCION,
        paso = 3,
        pasosTotal = 5,
        referencia = "8d0c",
        ventaFolio = "V-5188",
        estadoCorto = "en la oficina"
    )
    val porEnviar = BandaDeGarantia(
        titulo = "Garantía por enviar",
        subtitulo = "Se manda sola al tener señal",
        tono = TonoDeGarantia.POR_ENVIAR,
        paso = 1,
        pasosTotal = 5,
        referencia = "local-1",
        ventaFolio = "V-5021",
        estadoCorto = "por enviar"
    )
}
