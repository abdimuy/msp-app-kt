package com.example.msp_app.feature.garantias.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.example.msp_app.core.designsystem.component.ChipStatus
import com.example.msp_app.core.designsystem.component.MspStatusChip
import com.example.msp_app.core.designsystem.theme.MspTheme

private val ALTO_TOCABLE_BOTON = 50.dp

/**
 * Sección "Garantías de esta venta" para la ficha del cliente (`app-desdecliente.png`).
 *
 * Vive dentro de `:feature:garantias` para que `:app` (`features/sales`) no
 * contenga lógica de garantías: sólo coloca este composable y navega a la ruta
 * de garantías cuando se toca "Garantía" o "Ver folio".
 */
@Composable
fun SeccionGarantiasDeVenta(
    folioAbierto: String?,
    onAbrirGarantia: () -> Unit,
    onVerFolio: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (folioAbierto != null) {
            MspStatusChip(
                status = ChipStatus.Promise,
                text = "Garantía $folioAbierto"
            )
            Box(
                modifier = Modifier
                    .heightIn(min = ALTO_TOCABLE_BOTON)
                    .clip(MspTheme.shapes.chip)
                    .clickable { onVerFolio(folioAbierto) }
                    .padding(horizontal = MspTheme.spacing.sm),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Ver folio",
                    style = MspTheme.type.buttonSmall,
                    color = MspTheme.colors.brand
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .heightIn(min = ALTO_TOCABLE_BOTON)
                    .clip(MspTheme.shapes.chip)
                    .clickable(onClick = onAbrirGarantia)
                    .padding(horizontal = MspTheme.spacing.sm),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Garantía",
                    style = MspTheme.type.buttonSmall,
                    color = MspTheme.colors.brand
                )
            }
        }
    }
}
