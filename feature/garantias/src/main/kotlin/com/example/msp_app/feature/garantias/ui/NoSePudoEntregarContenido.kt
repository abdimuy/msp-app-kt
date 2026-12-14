package com.example.msp_app.feature.garantias.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.msp_app.core.designsystem.component.MspCard
import com.example.msp_app.core.designsystem.theme.MspTheme
import com.example.msp_app.feature.garantias.ui.components.AvisoDeGarantia
import com.example.msp_app.feature.garantias.ui.components.EncabezadoDeGarantia
import com.example.msp_app.feature.garantias.ui.components.EtiquetaDeSeccion

private val ALTO_MINIMO_FILA = 50.dp

/**
 * Pantalla "No se pudo entregar" (`app-noentregado.png`).
 *
 * Pinta los motivos del catálogo `motivos_no_entrega`, una nota opcional y
 * el botón "Registrar", que encola `POST /v2/garantias/{id}/no-entregado`.
 * Sin catálogo lo dice y el botón queda apagado.
 */
@Composable
fun NoSePudoEntregarContenido(
    subtitulo: String,
    state: NoSePudoEntregarUiState,
    onMotivo: (String) -> Unit,
    onNota: (String) -> Unit,
    onRegistrar: () -> Unit,
    onAtras: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(MspTheme.spacing.md)
    ) {
        EncabezadoDeGarantia(
            titulo = TextosDeGarantias.TITULO_NO_ENTREGADO,
            onAtras = onAtras
        )
        if (subtitulo.isNotBlank()) {
            Text(
                text = subtitulo,
                style = MspTheme.type.caption,
                color = MspTheme.colors.onSurfaceMuted
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(MspTheme.spacing.md)
        ) {
            EtiquetaDeSeccion(texto = TextosDeGarantias.QUE_PASO)
            if (state.sinCatalogo) {
                AvisoDeGarantia(texto = TextosDeGarantias.SIN_CATALOGO, esError = true)
            } else {
                ListaDeMotivos(state = state, onMotivo = onMotivo)
            }
            EtiquetaDeSeccion(texto = TextosDeGarantias.NOTA_NO_ENTREGADO)
            OutlinedTextField(
                value = state.nota,
                onValueChange = onNota,
                placeholder = { Text(text = TextosDeGarantias.OPCIONAL) },
                minLines = 3,
                enabled = !state.guardando,
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                text = TextosDeGarantias.PIE_NO_ENTREGADO,
                style = MspTheme.type.caption,
                color = MspTheme.colors.onSurfaceMuted
            )
            state.fallo?.let { fallo ->
                AvisoDeGarantia(texto = TextosDeGarantias.textoDe(fallo), esError = true)
            }
            if (state.falloTecnico) {
                AvisoDeGarantia(
                    texto = TextosDeGarantias.NO_SE_PUDO_GUARDAR,
                    esError = true
                )
            }
        }
        val colorDelBoton = if (state.sePuedeRegistrar) {
            MspTheme.colors.danger
        } else {
            MspTheme.colors.onSurfaceMuted
        }
        OutlinedButton(
            onClick = onRegistrar,
            enabled = state.sePuedeRegistrar,
            border = BorderStroke(1.dp, colorDelBoton),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = ALTO_MINIMO_FILA)
        ) {
            Text(
                text = TextosDeGarantias.REGISTRAR,
                style = MspTheme.type.buttonSmall,
                color = colorDelBoton
            )
        }
    }
}

@Composable
private fun ListaDeMotivos(state: NoSePudoEntregarUiState, onMotivo: (String) -> Unit) {
    MspCard {
        Column {
            state.motivos.forEach { motivo ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = ALTO_MINIMO_FILA)
                        .clickable(enabled = !state.guardando) {
                            onMotivo(motivo.codigo)
                        },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(MspTheme.spacing.sm)
                ) {
                    RadioButton(
                        selected = state.motivoElegido == motivo.codigo,
                        onClick = { onMotivo(motivo.codigo) },
                        enabled = !state.guardando
                    )
                    Text(
                        text = motivo.etiqueta,
                        style = MspTheme.type.body,
                        color = MspTheme.colors.onSurface
                    )
                }
            }
        }
    }
}
