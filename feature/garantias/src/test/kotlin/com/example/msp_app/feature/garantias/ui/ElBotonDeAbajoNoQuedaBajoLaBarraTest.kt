package com.example.msp_app.feature.garantias.ui

import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.msp_app.core.designsystem.theme.MspTheme
import com.example.msp_app.core.testing.RobolectricTestBase
import com.example.msp_app.feature.garantias.domain.model.OrigenDeFolio
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.robolectric.annotation.Config

/**
 * **"Registrar garantía" no queda debajo de la barra de navegación del sistema.**
 *
 * El dueño lo vio en el teléfono: la barra de gestos o de tres botones tapaba
 * el botón de abajo de la captura. Mismo mecanismo de prueba que
 * `LaHojaDelAbonoNoQuedaBajoLaBarraTest` de `:feature:pagos`: se mide dónde cae
 * el botón ANTES de despachar el inset de la barra y DESPUÉS, contra la misma
 * composición. Si el inset nunca llegara, las dos medidas coincidirían y la
 * prueba se pondría roja: ése es el control positivo.
 */
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class ElBotonDeAbajoNoQuedaBajoLaBarraTest : RobolectricTestBase() {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `el boton sube cuando llega el inset de la barra de navegacion`() {
        composeTestRule.setContent {
            MspTheme(animateColors = false) {
                Box(modifier = Modifier.fillMaxSize()) {
                    AbrirFolioContenido(
                        state = AbrirFolioUiState(origen = OrigenDeFolio.PISO),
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
            }
        }
        composeTestRule.waitForIdle()

        val antes = fondoDelBoton()
        despacharInsetDeNavegacion()
        val despues = fondoDelBoton()

        val barra = with(composeTestRule.density) { ALTO_DE_LA_BARRA.roundToPx() }
        val alto = composeTestRule.activity.window.decorView.height
        assertTrue(
            "el botón no subió al despachar el inset (antes=$antes, despues=$despues): " +
                "la medición no prueba nada",
            antes - despues >= barra - TOLERANCIA_EN_PX
        )
        assertTrue(
            "el botón termina en y=$despues y la barra arranca en y=${alto - barra}",
            despues <= alto - barra + TOLERANCIA_EN_PX
        )
    }

    private fun fondoDelBoton(): Float {
        composeTestRule.waitForIdle()
        return composeTestRule.onNodeWithTag(GUARDAR_GARANTIA_TAG)
            .fetchSemanticsNode().boundsInWindow.bottom
    }

    private fun despacharInsetDeNavegacion() {
        val barra = with(composeTestRule.density) { ALTO_DE_LA_BARRA.roundToPx() }
        val insets = WindowInsetsCompat.Builder()
            .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 0, barra))
            .build()
        val raiz = composeTestRule.activity.window.decorView
        composeTestRule.runOnUiThread {
            vistasDeCompose(raiz).forEach { ViewCompat.dispatchApplyWindowInsets(it, insets) }
        }
        composeTestRule.waitForIdle()
    }

    private fun vistasDeCompose(raiz: View): List<View> {
        val encontradas = mutableListOf<View>()
        if (raiz.javaClass.simpleName == "AndroidComposeView") encontradas += raiz
        if (raiz is ViewGroup) {
            for (i in 0 until raiz.childCount) encontradas += vistasDeCompose(raiz.getChildAt(i))
        }
        return encontradas
    }

    private companion object {
        /** Los 48 dp del modo de tres botones donde el dueño midió el defecto. */
        val ALTO_DE_LA_BARRA = 48.dp
        const val TOLERANCIA_EN_PX = 0.5f
    }
}
