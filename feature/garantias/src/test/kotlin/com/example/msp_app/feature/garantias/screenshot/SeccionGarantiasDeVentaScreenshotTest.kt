package com.example.msp_app.feature.garantias.screenshot

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import com.example.msp_app.core.designsystem.component.MspCard
import com.example.msp_app.core.designsystem.theme.MspTheme
import com.example.msp_app.feature.garantias.ui.ContratoDeVentasDelCliente
import com.example.msp_app.feature.garantias.ui.GarantiaDeVenta
import com.example.msp_app.feature.garantias.ui.components.SeccionGarantiasDeVentaContenido
import org.junit.Test

/**
 * La sección de la ficha del cliente (`app-desdecliente.png`): una venta que
 * admite folio ("Garantía") y otra con el folio abierto ("Ver folio").
 */
class SeccionGarantiasDeVentaScreenshotTest : GarantiasScreenshotTest() {

    @Test
    fun `seccion de garantias de venta light normal`() = capture(
        name = "garantias_ficha_ventas_light_1_0"
    ) {
        Column(
            modifier = Modifier.padding(MspTheme.spacing.md),
            verticalArrangement = Arrangement.spacedBy(MspTheme.spacing.md)
        ) {
            listOf(
                "Venta del 14 mar 2026" to GarantiaDeVenta.Abrible(24037, 118233),
                "Venta del 2 ago 2025" to
                    GarantiaDeVenta.ConFolio(ContratoDeVentasDelCliente.GARANTIA_ABIERTA)
            ).forEach { (titulo, garantia) ->
                MspCard {
                    Column(modifier = Modifier.padding(MspTheme.spacing.md)) {
                        Text(
                            text = titulo,
                            style = MspTheme.type.cardTitle,
                            color = MspTheme.colors.onSurface
                        )
                        SeccionGarantiasDeVentaContenido(
                            garantia = garantia,
                            onAbrirGarantia = { _, _ -> },
                            onVerFolio = {}
                        )
                    }
                }
            }
        }
    }
}
