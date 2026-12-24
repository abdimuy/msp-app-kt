package com.example.msp_app.feature.pagos.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import com.example.msp_app.core.designsystem.theme.FontSizeLevel
import com.example.msp_app.core.designsystem.theme.LocalFontSizeLevel
import com.example.msp_app.core.designsystem.theme.MspTheme
import com.example.msp_app.core.testing.RobolectricTestBase
import com.example.msp_app.feature.pagos.domain.model.FichaDelCliente
import com.example.msp_app.feature.pagos.domain.model.SenalDeFicha
import com.example.msp_app.feature.pagos.ui.components.AccionDeGarantia
import com.example.msp_app.feature.pagos.ui.components.CTA_CONDONAR_TAG
import com.example.msp_app.feature.pagos.ui.components.CTA_PRIMARIO_TAG
import com.example.msp_app.feature.pagos.ui.components.CTA_VISITA_TAG
import com.example.msp_app.feature.pagos.ui.components.CuerpoDeAbono
import com.example.msp_app.feature.pagos.ui.components.DISTINTIVO_DE_MAS_TAG
import com.example.msp_app.feature.pagos.ui.components.GARANTIA_DE_LA_OPCION_TAG
import com.example.msp_app.feature.pagos.ui.components.MENU_CONDONAR_TAG
import com.example.msp_app.feature.pagos.ui.components.MENU_DEL_DOCK_TAG
import com.example.msp_app.feature.pagos.ui.components.MENU_GARANTIA_TAG
import com.example.msp_app.feature.pagos.ui.components.MENU_NOTAS_TAG
import com.example.msp_app.feature.pagos.ui.components.OPCION_SIN_VENTA_TAG
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.robolectric.annotation.Config

/**
 * **"Garantía" en el dock anclado del detalle de venta y del de cliente.**
 *
 * `:feature:pagos` no conoce garantías: recibe un [AccionDeGarantia] ya hecho
 * (texto, estado, a dónde va) y sólo lo coloca. Se cobra aquí que:
 *
 *  1. con la captura v2 encendida, la venta se ve **Abonar · Visita · Más**, con
 *     Condonar y Garantía dentro del menú;
 *  2. apagada, el dock es **el de hoy** —Abonar, Visita, "Cond."— sin "Más";
 *  3. a letra grande (2.0) sigue en **una sola fila** y ninguna palabra se parte;
 *  4. el punto de "Más" sale sólo cuando adentro hay algo con estado;
 *  5. el cliente trae "Garantía" en su menú y la hoja ofrece "No está en el
 *     teléfono".
 *
 * El COLOR del punto no se prueba (en Robolectric no hay píxeles): lo mira el
 * golden `pagos_venta_garantia_*`.
 */
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class LaGarantiaEnElDockTest : RobolectricTestBase() {

    @get:Rule
    val composeTestRule = createComposeRule()

    // --- Detalle de venta ---------------------------------------------------------

    @Test
    fun `con garantia el dock de la venta es Abonar Visita Mas y Condonar baja al menu`() {
        venta(garantia = accion("Nueva garantía"))

        composeTestRule.onNodeWithTag(CTA_PRIMARIO_TAG).assertExists()
        composeTestRule.onNodeWithTag(CTA_VISITA_TAG).assertExists()
        composeTestRule.onNodeWithTag(MENU_DEL_DOCK_TAG).assertExists()
        composeTestRule.onNodeWithText("Más").assertExists()
        composeTestRule.onAllNodesWithTag(CTA_CONDONAR_TAG).assertCountEquals(0)

        composeTestRule.onNodeWithTag(MENU_DEL_DOCK_TAG).performClick()
        composeTestRule.onNodeWithTag(MENU_GARANTIA_TAG).assertExists()
        composeTestRule.onNodeWithTag(MENU_CONDONAR_TAG).assertExists()
        composeTestRule.onNodeWithText("Nueva garantía").assertExists()
    }

    /** Control positivo del de arriba: cerrado, el menú no pinta renglones. */
    @Test
    fun `con el menu cerrado no hay renglon de garantia`() {
        venta(garantia = accion("Nueva garantía"))

        composeTestRule.onAllNodesWithTag(MENU_GARANTIA_TAG).assertCountEquals(0)
    }

    @Test
    fun `una garantia por enviar se lee por enviar en su renglon`() {
        venta(garantia = accion("Garantía · por enviar", conEstado = true))
        composeTestRule.onNodeWithTag(MENU_DEL_DOCK_TAG).performClick()
        composeTestRule.onNodeWithText("Garantía · por enviar").assertExists()
    }

    @Test
    fun `una garantia abierta se lee con su numero y su estado en su renglon`() {
        venta(garantia = accion("Garantía G-123 · abierta", conEstado = true))
        composeTestRule.onNodeWithTag(MENU_DEL_DOCK_TAG).performClick()
        composeTestRule.onNodeWithText("Garantía G-123 · abierta").assertExists()
    }

    @Test
    fun `tocar Garantia y Condonar en el menu llama a cada una`() {
        var garantias = 0
        var condonadas = 0
        venta(
            garantia = accion("Nueva garantía", onAbrir = { garantias += 1 }),
            onCondonar = { condonadas += 1 }
        )

        composeTestRule.onNodeWithTag(MENU_DEL_DOCK_TAG).performClick()
        composeTestRule.onNodeWithTag(MENU_GARANTIA_TAG).performClick()
        assertEquals(1, garantias)
        assertEquals("tocar Garantía condonó", 0, condonadas)

        composeTestRule.onNodeWithTag(MENU_DEL_DOCK_TAG).performClick()
        composeTestRule.onNodeWithTag(MENU_CONDONAR_TAG).performClick()
        assertEquals(1, condonadas)
        assertEquals("tocar Condonar abrió la garantía", 1, garantias)
    }

    /** La bandera apagada deja el dock de HOY: Abonar, Visita y "Cond.", sin "Más". */
    @Test
    fun `sin garantia el dock de la venta es el de hoy`() {
        venta(garantia = null)

        composeTestRule.onNodeWithTag(CTA_CONDONAR_TAG).assertExists()
        composeTestRule.onAllNodesWithTag(MENU_DEL_DOCK_TAG).assertCountEquals(0)
        composeTestRule.onAllNodesWithTag(MENU_GARANTIA_TAG).assertCountEquals(0)
        assertEquals(
            "apareció la palabra Más con la captura apagada",
            0,
            composeTestRule.onAllNodesWithText("Más").fetchSemanticsNodes().size
        )
    }

    @Test
    fun `a 2_0 el dock de la venta sigue en una sola fila y nada se parte`() {
        venta(garantia = accion("Nueva garantía"), nivel = FontSizeLevel.MUY_GRANDE)

        val cta = composeTestRule.onNodeWithTag(CTA_PRIMARIO_TAG).getUnclippedBoundsInRoot()
        val visita = composeTestRule.onNodeWithTag(CTA_VISITA_TAG).getUnclippedBoundsInRoot()
        val mas = composeTestRule.onNodeWithTag(MENU_DEL_DOCK_TAG).getUnclippedBoundsInRoot()
        assertTrue(
            "el dock se apiló: Visita ${visita.top} vs CTA ${cta.bottom}",
            visita.top < cta.bottom
        )
        assertTrue("Más se fue a otro renglón", mas.top < cta.bottom)
        assertTrue("Más no va a la derecha de Visita", mas.left >= visita.right)
        assertTrue("Más se sale de la pantalla: ${mas.right}", mas.right.value <= 360f)
        assertEquals("Más se partió", 1, renglonesDe("Más"))
        assertEquals("Visita se partió", 1, renglonesDe("Visita"))
        assertEquals("el CTA se partió", 1, renglonesDe("Abonar"))
    }

    @Test
    fun `el punto de Mas sale con una garantia con estado`() {
        venta(garantia = accion("Garantía G-123 · abierta", conEstado = true))
        assertEquals(1, puntosDeMas())
    }

    /** Control positivo del de arriba: sin estado no hay punto. */
    @Test
    fun `el punto de Mas no sale con una garantia sin estado`() {
        venta(garantia = accion("Nueva garantía", conEstado = false))
        assertEquals("el punto salió sin nada que decir", 0, puntosDeMas())
    }

    // --- Detalle de cliente -----------------------------------------------------------

    @Test
    fun `el menu del cliente trae Garantia junto a Condonar y Notas`() {
        cliente(garantia = AccionDeGarantia("Nueva garantía", onAbrir = {}, conEstado = false))

        composeTestRule.onNodeWithTag(MENU_DEL_DOCK_TAG).performClick()
        composeTestRule.onNodeWithTag(MENU_GARANTIA_TAG).assertExists()
        composeTestRule.onNodeWithTag(MENU_CONDONAR_TAG).assertExists()
        composeTestRule.onNodeWithTag(MENU_NOTAS_TAG).assertExists()
    }

    /** Sin garantía el menú del cliente es el de hoy: Condonar y Notas, tres puntos pelados. */
    @Test
    fun `sin garantia el menu del cliente es el de hoy`() {
        cliente(garantia = null)

        composeTestRule.onNodeWithTag(MENU_DEL_DOCK_TAG).performClick()
        composeTestRule.onAllNodesWithTag(MENU_GARANTIA_TAG).assertCountEquals(0)
        composeTestRule.onNodeWithTag(MENU_CONDONAR_TAG).assertExists()
        composeTestRule.onNodeWithTag(MENU_NOTAS_TAG).assertExists()
        assertEquals(
            "apareció la palabra Más con la captura apagada",
            0,
            composeTestRule.onAllNodesWithText("Más").fetchSemanticsNodes().size
        )
    }

    @Test
    fun `el dato de las abiertas dice cuantas y cuantas faltan por enviar`() {
        assertEquals(
            "Nueva garantía",
            accionDeGarantiaDelCliente(ResumenDeGarantias(), {}).texto
        )
        assertFalse(accionDeGarantiaDelCliente(ResumenDeGarantias(), {}).conEstado)
        val una = accionDeGarantiaDelCliente(ResumenDeGarantias(abiertas = 1), {})
        assertEquals("1 abierta", una.apoyo)
        assertTrue(una.conEstado)
        assertEquals(
            "2 abiertas · 1 por enviar",
            accionDeGarantiaDelCliente(ResumenDeGarantias(abiertas = 2, porEnviar = 1), {}).apoyo
        )
    }

    @Test
    fun `una venta elegida abre la captura de esa venta con cliente nombre y fecha`() {
        val detalle = PagosFixtures.detalleCliente()
        val venta = detalle.ventas.first()
        var recibida: VentaParaGarantia? = null
        var sinVenta = 0

        abrirGarantia(
            GarantiaV2DelCliente(
                resumen = { ResumenDeGarantias() },
                onDeVenta = { recibida = it },
                onSinVenta = { _, _ -> sinVenta += 1 }
            ),
            detalle,
            venta.ventaId
        )

        assertEquals(detalle.clienteId, recibida?.clienteId)
        assertEquals(venta.folio, recibida?.folio)
        assertEquals(detalle.nombre, recibida?.clienteNombre)
        assertEquals(0, sinVenta)
    }

    @Test
    fun `no esta en el telefono abre la captura sin venta con el cliente puesto`() {
        val detalle = PagosFixtures.detalleCliente()
        var cliente: Pair<Int, String>? = null
        var deVenta: VentaParaGarantia? = null

        abrirGarantia(
            GarantiaV2DelCliente(
                resumen = { ResumenDeGarantias() },
                onDeVenta = { deVenta = it },
                onSinVenta = { id, nombre -> cliente = id to nombre }
            ),
            detalle,
            SIN_VENTA_EN_EL_TELEFONO
        )

        assertEquals(detalle.clienteId to detalle.nombre, cliente)
        assertNull("abrió la captura de una venta", deVenta)
    }

    @Test
    fun `la hoja de garantia ofrece No esta en el telefono y se puede elegir`() {
        var elegida: Int? = null
        composeTestRule.setContent {
            MspTheme(darkTheme = false, animateColors = false) {
                CuerpoDeAbono(
                    cuentas = PagosFixtures.detalleCliente().ventas,
                    elegida = elegida,
                    onElegir = { elegida = it },
                    onContinuar = {},
                    destino = DestinoDeLaCuenta.GARANTIA
                )
            }
        }

        composeTestRule.onNodeWithText("¿De cuál venta?").assertExists()
        composeTestRule.onNodeWithTag(OPCION_SIN_VENTA_TAG).performClick()
        assertEquals(SIN_VENTA_EN_EL_TELEFONO, elegida)
    }

    /** Control positivo: la hoja de ABONO no ofrece "No está en el teléfono". */
    @Test
    fun `la hoja de abono no ofrece No esta en el telefono`() {
        composeTestRule.setContent {
            MspTheme(darkTheme = false, animateColors = false) {
                CuerpoDeAbono(
                    cuentas = PagosFixtures.detalleCliente().ventas,
                    elegida = null,
                    onElegir = {},
                    onContinuar = {}
                )
            }
        }

        composeTestRule.onAllNodesWithTag(OPCION_SIN_VENTA_TAG).assertCountEquals(0)
    }

    @Test
    fun `una nota con advertencia tambien enciende el punto de Mas con la captura encendida`() {
        cliente(
            garantia = AccionDeGarantia("Nueva garantía", onAbrir = {}, conEstado = false),
            ficha = FichaDelCliente(senales = setOf(SenalDeFicha.HAY_PERRO))
        )

        assertEquals(1, puntosDeMas())
    }

    @Test
    fun `la hoja marca la venta que ya tiene garantia y no las demas`() {
        val ventas = PagosFixtures.detalleCliente().ventas
        composeTestRule.setContent {
            MspTheme(darkTheme = false, animateColors = false) {
                CuerpoDeAbono(
                    cuentas = ventas,
                    elegida = null,
                    onElegir = {},
                    onContinuar = {},
                    destino = DestinoDeLaCuenta.GARANTIA,
                    garantias = mapOf(ventas.first().ventaId to "Garantía abierta")
                )
            }
        }

        composeTestRule.onAllNodesWithTag(GARANTIA_DE_LA_OPCION_TAG, useUnmergedTree = true)
            .assertCountEquals(1)
        composeTestRule.onNodeWithText("Garantía abierta", useUnmergedTree = true).assertExists()
    }

    /** Control positivo: sin mapa, ninguna venta lleva marca. */
    @Test
    fun `sin garantias existentes la hoja no marca ninguna venta`() {
        composeTestRule.setContent {
            MspTheme(darkTheme = false, animateColors = false) {
                CuerpoDeAbono(
                    cuentas = PagosFixtures.detalleCliente().ventas,
                    elegida = null,
                    onElegir = {},
                    onContinuar = {},
                    destino = DestinoDeLaCuenta.GARANTIA
                )
            }
        }

        composeTestRule.onAllNodesWithTag(GARANTIA_DE_LA_OPCION_TAG, useUnmergedTree = true)
            .assertCountEquals(0)
    }

    @Test
    fun `elegir una venta con garantia abre esa garantia y no la captura`() {
        val detalle = PagosFixtures.detalleCliente()
        val venta = detalle.ventas.first()
        var vista: String? = null
        var capturas = 0

        abrirGarantia(
            GarantiaV2DelCliente(
                resumen = { ResumenDeGarantias() },
                onDeVenta = { capturas += 1 },
                onSinVenta = { _, _ -> capturas += 1 },
                onVerGarantia = { vista = it }
            ),
            detalle,
            venta.ventaId,
            mapOf(venta.folio.trim() to GarantiaExistente("Garantía abierta", "local-7"))
        )

        assertEquals("local-7", vista)
        assertEquals("abrió la captura de una venta que ya tiene garantía", 0, capturas)
    }

    // --- Armado -----------------------------------------------------------------------

    private fun accion(texto: String, conEstado: Boolean = false, onAbrir: () -> Unit = {}) =
        AccionDeGarantia(texto = texto, onAbrir = onAbrir, conEstado = conEstado)

    private fun puntosDeMas(): Int = composeTestRule
        .onAllNodesWithTag(DISTINTIVO_DE_MAS_TAG, useUnmergedTree = true)
        .fetchSemanticsNodes().size

    private fun renglonesDe(texto: String): Int {
        val nodo = composeTestRule.onNodeWithText(
            texto,
            useUnmergedTree = true
        ).fetchSemanticsNode()
        val resultados = mutableListOf<TextLayoutResult>()
        nodo.config[SemanticsActions.GetTextLayoutResult].action?.invoke(resultados)
        return resultados.single().lineCount
    }

    private fun venta(
        garantia: AccionDeGarantia?,
        nivel: FontSizeLevel = FontSizeLevel.NORMAL,
        onCondonar: () -> Unit = {}
    ) {
        composeTestRule.setContent {
            Escala(nivel) {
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
                            onCondonar = onCondonar,
                            garantiaV2 = garantia?.let { dada ->
                                GarantiaV2DeLaVenta { dada }
                            }
                        )
                    }
                }
            }
        }
    }

    private fun cliente(garantia: AccionDeGarantia?, ficha: FichaDelCliente? = FichaDelCliente()) {
        composeTestRule.setContent {
            MspTheme(animateColors = false) {
                DetalleClienteContent(
                    state = DetalleClienteUiState(
                        cargando = false,
                        detalle = PagosFixtures.detalleCliente().copy(ficha = ficha)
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
        }
    }

    @Composable
    private fun Escala(nivel: FontSizeLevel, contenido: @Composable () -> Unit) {
        val densidad = LocalDensity.current
        CompositionLocalProvider(
            LocalDensity provides Density(densidad.density, nivel.nominalScale),
            LocalFontSizeLevel provides nivel,
            content = contenido
        )
    }
}
