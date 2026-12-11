package com.example.msp_app.feature.garantias.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.msp_app.core.common.time.AppTime
import com.example.msp_app.core.designsystem.component.ChipStatus
import com.example.msp_app.core.designsystem.component.MspCard
import com.example.msp_app.core.designsystem.component.MspPrimaryFieldButton
import com.example.msp_app.core.designsystem.component.MspStatusChip
import com.example.msp_app.core.designsystem.component.PrimaryFieldButtonVariant
import com.example.msp_app.core.designsystem.theme.MspTheme
import com.example.msp_app.feature.garantias.domain.model.FolioRemoto
import com.example.msp_app.feature.garantias.ui.components.AvisoDeGarantia
import com.example.msp_app.feature.garantias.ui.components.EncabezadoDeGarantia
import com.example.msp_app.feature.garantias.ui.components.EstadoVacioDeGarantia

private val ALTO_DE_FILA = 50.dp

/**
 * Pantalla de historial "Entregados y cerrados" dentro de `:feature:garantias`.
 *
 * Muestra los folios terminados del cobrador filtrados por `Entregados` o
 * `Cerrados`. Al tocar un folio abre el mismo detalle en modo sólo lectura.
 */
@Composable
fun HistorialGarantiasContenido(
    state: HistorialGarantiasUiState,
    onFiltro: (FiltroHistorial) -> Unit,
    onFolio: (String) -> Unit,
    onRecargar: () -> Unit,
    onAtras: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(MspTheme.spacing.md)
    ) {
        EncabezadoDeGarantia(
            titulo = TextosDeGarantias.TITULO_HISTORIAL,
            onAtras = onAtras
        )
        Row(horizontalArrangement = Arrangement.spacedBy(MspTheme.spacing.sm)) {
            FiltroHistorial.entries.forEach { filtro ->
                val titulo = when (filtro) {
                    FiltroHistorial.ENTREGADOS -> TextosDeGarantias.FILTRO_ENTREGADOS
                    FiltroHistorial.CERRADOS -> TextosDeGarantias.FILTRO_CERRADOS
                }
                MspPrimaryFieldButton(
                    text = titulo,
                    onClick = { onFiltro(filtro) },
                    modifier = Modifier.weight(1f),
                    variant = if (filtro == state.filtro) {
                        PrimaryFieldButtonVariant.Primary
                    } else {
                        PrimaryFieldButtonVariant.Ghost
                    }
                )
            }
        }
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when {
                state.fallo -> Column(
                    verticalArrangement = Arrangement.spacedBy(MspTheme.spacing.sm)
                ) {
                    AvisoDeGarantia(texto = TextosDeGarantias.NO_SE_PUDO_LEER, esError = true)
                    MspPrimaryFieldButton(
                        text = TextosDeGarantias.RECARGAR,
                        onClick = onRecargar,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                state.cargando -> Text(
                    text = TextosDeGarantias.CARGANDO,
                    style = MspTheme.type.caption,
                    color = MspTheme.colors.onSurfaceMuted
                )
                state.folios.isEmpty() -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    EstadoVacioDeGarantia(
                        titulo = TextosDeGarantias.SIN_HISTORIAL,
                        pie = TextosDeGarantias.SIN_FOLIOS
                    )
                }
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(MspTheme.spacing.sm)
                ) {
                    items(items = state.folios, key = { it.id }) { folio ->
                        FilaHistorialFolio(folio = folio, onClick = { onFolio(folio.id) })
                    }
                }
            }
        }
    }
}

@Composable
private fun FilaHistorialFolio(folio: FolioRemoto, onClick: () -> Unit) {
    MspCard(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = ALTO_DE_FILA),
        onClick = onClick
    ) {
        Column(
            modifier = Modifier.padding(MspTheme.spacing.md),
            verticalArrangement = Arrangement.spacedBy(MspTheme.spacing.xs)
        ) {
            Text(
                text = folio.folio.ifBlank { folio.id },
                style = MspTheme.type.listTitle,
                color = MspTheme.colors.onSurface
            )
            Text(
                text = "${TextosDeGarantias.textoDe(folio.origen)} · " +
                    AppTime.formatForDisplay(folio.creadoEn),
                style = MspTheme.type.caption,
                color = MspTheme.colors.onSurfaceMuted
            )
            MspStatusChip(
                status = ChipStatus.Paid,
                text = folio.estado.replace('_', ' ').replaceFirstChar { it.uppercase() }
            )
        }
    }
}
