package com.example.msp_app.feature.pagos.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import com.example.msp_app.core.designsystem.theme.FontSizeLevel
import com.example.msp_app.core.designsystem.theme.LocalFontSizeLevel
import com.example.msp_app.core.designsystem.theme.MspTheme
import com.example.msp_app.core.testing.RobolectricTestBase
import com.example.msp_app.feature.pagos.screenshot.BandasDePrueba
import com.example.msp_app.feature.pagos.ui.components.AccionDeGarantia
import com.example.msp_app.feature.pagos.ui.components.BANDA_DE_GARANTIA_TAG
import com.example.msp_app.feature.pagos.ui.components.BandaDeGarantia
import com.example.msp_app.feature.pagos.ui.components.TRAMO_ENCENDIDO_TAG
import com.example.msp_app.feature.pagos.ui.components.TonoDeGarantia
import com.example.msp_app.feature.pagos.ui.components.bandaDelCliente
import com.example.msp_app.feature.pagos.ui.components.nombreCorto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.robolectric.annotation.Config

/**
 * **La banda de garantía** en el detalle de venta y de cliente.
 *
 * Con la bandera `GARANTIAS_V2` apagada `:app` pasa `garantiaV2 = null` y no
 * hay banda; encendida, la banda aparece con lo que mandó el servidor y abre
 * la garantía al tocarla. El color lo miran los goldens `pagos_*_banda_*`.
 */
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class LaBandaDeGarantiaTest : RobolectricTestBase() {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val accionAbierta =
        AccionDeGarantia("Garantía GA-1 · abierta", onAbrir = {}, conEstado = true)

    // --- Detalle de venta ---------------------------------------------------------

    @Test
    fun `con la bandera apagada la venta no tiene banda`() {
        venta(garantiaV2 = null)

        composeTestRule.onAllNodesWithTag(BANDA_DE_GARANTIA_TAG).assertCountEquals(0)
    }

    /** Control positivo del de arriba: encendida y con garantía, la banda sí está. */
    @Test
    fun `con garantia abierta la venta pinta la banda con su texto y sus pasos`() {
        venta(GarantiaV2DeLaVenta(banda = { BandasDePrueba.enCurso }) { accionAbierta })

        composeTestRule.onNodeWithTag(BANDA_DE_GARANTIA_TAG).assertExists()
        composeTestRule.onNodeWithText("Garantía en la oficina").assertExists()
        composeTestRule.onNodeWithText("No te toca nada por ahora · paso 3 de 5").assertExists()
        composeTestRule.onAllNodesWithTag(TRAMO_ENCENDIDO_TAG, useUnmergedTree = true)
            .assertCountEquals(3)
    }

    @Test
    fun `encendida pero sin garantia abierta no hay banda`() {
        venta(GarantiaV2DeLaVenta(banda = { null }) { accionAbierta })

        composeTestRule.onAllNodesWithTag(BANDA_DE_GARANTIA_TAG).assertCountEquals(0)
    }

    @Test
    fun `tocar la banda de la venta abre la garantia`() {
        var abiertas = 0
        venta(
            GarantiaV2DeLaVenta(banda = { BandasDePrueba.enCurso }) {
                accionAbierta.copy(onAbrir = { abiertas += 1 })
            }
        )

        composeTestRule.onNodeWithTag(BANDA_DE_GARANTIA_TAG).performClick()

        assertEquals(1, abiertas)
    }

    @Test
    fun `a letra grande la banda sigue pintando su texto completo`() {
        venta(
            GarantiaV2DeLaVenta(banda = { BandasDePrueba.lista }) { accionAbierta },
            nivel = FontSizeLevel.MUY_GRANDE
        )

        composeTestRule.onNodeWithText(
            "Te toca entregarla en tu visita · paso 4 de 5"
        ).assertExists()
    }

    // --- Detalle de cliente -------------------------------------------------------

    @Test
    fun `sin garantias abiertas el cliente no tiene banda`() {
        cliente(emptyList())

        composeTestRule.onAllNodesWithTag(BANDA_DE_GARANTIA_TAG).assertCountEquals(0)
    }

    @Test
    fun `con una garantia el cliente pinta su banda con el nombre del articulo y la abre`() {
        val abiertas = mutableListOf<String>()
        cliente(listOf(BandasDePrueba.enCurso), onAbrir = { abiertas += it })

        composeTestRule.onNodeWithText("Refrigerador en la oficina").assertExists()
        composeTestRule.onNodeWithTag(BANDA_DE_GARANTIA_TAG).performClick()

        assertEquals(listOf("8d0c"), abiertas)
    }

    @Test
    fun `con dos garantias el cliente resume y no abre ninguna al tocar`() {
        val abiertas = mutableListOf<String>()
        cliente(
            listOf(BandasDePrueba.enCurso, BandasDePrueba.porEnviar),
            onAbrir = { abiertas += it }
        )

        composeTestRule.onNodeWithText("2 garantías abiertas").assertExists()
        composeTestRule.onNodeWithText(
            "Refrigerador en la oficina · Sala por enviar"
        ).assertExists()
        composeTestRule.onNodeWithTag(BANDA_DE_GARANTIA_TAG).performClick()

        // Tocar abre la hoja para elegir; no salta a ninguna de las dos.
        assertEquals(emptyList<String>(), abiertas)
    }

    @Test
    fun `el nombre corto sale del producto, luego del articulo, y sin venta lo dice`() {
        val ventas = PagosFixtures.detalleCliente().ventas
        assertEquals("Refrigerador", nombreCorto(BandasDePrueba.enCurso, ventas))
        assertEquals(
            "Lavadora",
            nombreCorto(
                BandasDePrueba.enCurso.copy(ventaFolio = "S999", articulo = "LAVADORA 19 KG"),
                ventas
            )
        )
        assertEquals(
            "Sin venta",
            nombreCorto(BandasDePrueba.enCurso.copy(ventaFolio = null), ventas)
        )
    }

    @Test
    fun `el resumen toma el tono de la mas urgente`() {
        val resumen = bandaDelCliente(
            listOf(BandasDePrueba.enCurso, BandasDePrueba.atencion, BandasDePrueba.porEnviar),
            emptyList()
        )
        assertEquals(TonoDeGarantia.ATENCION, resumen?.tono)
        assertNull(bandaDelCliente(emptyList<BandaDeGarantia>(), emptyList()))
    }

    private fun venta(
        garantiaV2: GarantiaV2DeLaVenta?,
        nivel: FontSizeLevel = FontSizeLevel.NORMAL
    ) {
        composeTestRule.setContent {
            val densidad = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(densidad.density, nivel.nominalScale),
                LocalFontSizeLevel provides nivel
            ) {
                MspTheme(darkTheme = false, animateColors = false) {
                    Box {
                        DetalleVentaContent(
                            state = DetalleVentaUiState(
                                cargando = false,
                                detalle = PagosFixtures.detalleVenta()
                            ),
                            onAtras = {},
                            onRegistrarAbono = {},
                            onRegistrarVisita = {},
                            onUsarLiquidacion = {},
                            onVerAbonos = {},
                            onVerGarantia = {},
                            garantiaV2 = garantiaV2
                        )
                    }
                }
            }
        }
    }

    private fun cliente(bandas: List<BandaDeGarantia>, onAbrir: (String) -> Unit = {}) {
        composeTestRule.setContent {
            MspTheme(animateColors = false) {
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
                    garantiasAbiertas = GarantiasEnElCliente(bandas = bandas, onAbrir = onAbrir)
                )
            }
        }
    }
}
