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
import com.example.msp_app.feature.garantias.domain.model.GarantiaAbierta
import com.example.msp_app.feature.garantias.ui.TextosDeGarantias

private val ALTO_TOCABLE = 50.dp

/**
 * El chip "Garantía GA-002781" con **Ver garantía**, para una venta que ya tiene
 * una garantía abierta. Se usa en "abrir folio" y en la ficha del cliente.
 *
 * Sin `id` (respuesta incompleta del servidor) se pinta sólo el chip: no hay a
 * dónde navegar, pero la venta sigue sin admitir otro folio.
 */
@Composable
fun FolioAbiertoDeVenta(
    garantia: GarantiaAbierta,
    onVerFolio: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        MspStatusChip(status = ChipStatus.Promise, text = "Garantía ${garantia.folio}")
        if (garantia.id.isNotBlank()) {
            AccionDeTexto(
                texto = TextosDeGarantias.VER_GARANTIA,
                onClick = { onVerFolio(garantia.id) }
            )
        }
    }
}

/** Un enlace de texto con área tocable de 50 dp, como "Cambiar" o "Ver garantía". */
@Composable
fun AccionDeTexto(texto: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .heightIn(min = ALTO_TOCABLE)
            .clip(MspTheme.shapes.chip)
            .clickable(onClick = onClick)
            .padding(horizontal = MspTheme.spacing.sm),
        contentAlignment = Alignment.Center
    ) {
        Text(text = texto, style = MspTheme.type.buttonSmall, color = MspTheme.colors.brand)
    }
}
