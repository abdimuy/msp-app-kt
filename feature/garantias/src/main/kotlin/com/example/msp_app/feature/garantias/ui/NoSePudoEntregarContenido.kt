package com.example.msp_app.feature.garantias.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.msp_app.core.designsystem.component.MspPrimaryFieldButton
import com.example.msp_app.core.designsystem.theme.MspTheme
import com.example.msp_app.feature.garantias.ui.components.AvisoDeGarantia
import com.example.msp_app.feature.garantias.ui.components.AvisoFaltaUbicacion
import com.example.msp_app.feature.garantias.ui.components.BarraDeAccion
import com.example.msp_app.feature.garantias.ui.components.CampoDeGarantia
import com.example.msp_app.feature.garantias.ui.components.EncabezadoDeGarantia
import com.example.msp_app.feature.garantias.ui.components.EtiquetaDeSeccion
import com.example.msp_app.feature.garantias.ui.components.FilaDeUbicacion
import com.example.msp_app.feature.garantias.ui.components.OpcionDeGarantia
import com.example.msp_app.feature.garantias.ui.components.rememberAbrirAjustes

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
    modifier: Modifier = Modifier,
    onPedirUbicacion: () -> Unit = {}
) {
    Column(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = MspTheme.spacing.md),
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
                CampoDeGarantia(
                    etiqueta = TextosDeGarantias.NOTA_NO_ENTREGADO,
                    valor = state.nota,
                    onValor = onNota,
                    marcador = TextosDeGarantias.OPCIONAL,
                    lineas = 3
                )
                FilaDeUbicacion(
                    ubicacion = state.ubicacion,
                    pidiendo = state.pidiendoUbicacion,
                    onReintentar = onPedirUbicacion,
                    onAbrirAjustes = rememberAbrirAjustes()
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
        }
        BarraDeAccion {
            AvisoFaltaUbicacion(falta = !state.pidiendoUbicacion && state.ubicacion == null)
            MspPrimaryFieldButton(
                text = TextosDeGarantias.REGISTRAR,
                onClick = onRegistrar,
                enabled = state.sePuedeRegistrar,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun ListaDeMotivos(state: NoSePudoEntregarUiState, onMotivo: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(MspTheme.spacing.sm)) {
        state.motivos.forEach { motivo ->
            OpcionDeGarantia(
                titulo = motivo.etiqueta,
                elegida = state.motivoElegido == motivo.codigo,
                onElegir = { onMotivo(motivo.codigo) },
                habilitada = !state.guardando
            )
        }
    }
}
