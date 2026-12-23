@file:Suppress("TooManyFunctions") // una pieza por bloque de la entrega.

package com.example.msp_app.feature.garantias.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.example.msp_app.core.designsystem.component.MspPrimaryFieldButton
import com.example.msp_app.core.designsystem.theme.MspTheme
import com.example.msp_app.feature.garantias.domain.ReglasDeEntrega
import com.example.msp_app.feature.garantias.domain.model.Ubicacion
import com.example.msp_app.feature.garantias.ui.components.AvisoDeGarantia
import com.example.msp_app.feature.garantias.ui.components.BarraDeAccion
import com.example.msp_app.feature.garantias.ui.components.EncabezadoDeGarantia
import com.example.msp_app.feature.garantias.ui.components.EtiquetaDeSeccion
import com.example.msp_app.feature.garantias.ui.components.TarjetaDeGarantia

private val ALTO_BOTON_SECUNDARIO = 50.dp
private val TAMANO_ICONO_ESTADO = 32.dp

/**
 * El contenido de la entrega sin firma (`app-entregar.png` y `app-entregar-sin-gps.png`).
 *
 * Muestra los artículos a entregar, el estado de la ubicación (esperando, lista con
 * precisión o "Sin ubicación" tras 30 s) y las acciones "Guardar entrega" y
 * "No se pudo entregar".
 */
@Composable
fun EntregaContenido(
    state: EntregaUiState,
    onPedirUbicacion: () -> Unit,
    onGuardar: () -> Unit,
    onNoSePudoEntregar: () -> Unit,
    onAtras: () -> Unit,
    modifier: Modifier = Modifier
) {
    val puedeGuardar = state.sePuedeEntregar &&
        ReglasDeEntrega.sePuedeEntregarSinFirma(state.pidiendoUbicacion) &&
        !state.guardando &&
        !state.guardado

    Column(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = MspTheme.spacing.md),
            verticalArrangement = Arrangement.spacedBy(MspTheme.spacing.md)
        ) {
            EncabezadoDeGarantia(titulo = TextosDeGarantias.TITULO_ENTREGA, onAtras = onAtras)
            if (state.subtitulo.isNotBlank()) {
                Text(
                    text = state.subtitulo,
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
                if (state.articulos.isNotEmpty()) {
                    SeccionDeArticulosAEntregar(articulos = state.articulos)
                }
                SeccionDeUbicacionSinFirma(
                    ubicacion = state.ubicacion,
                    pidiendoUbicacion = state.pidiendoUbicacion,
                    onPedirUbicacion = onPedirUbicacion
                )
                Text(
                    text = TextosDeGarantias.NOTA_SIN_FIRMA,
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
        if (state.sePuedeEntregar) {
            BarraDeAccion {
                AccionesDeEntrega(
                    state = state,
                    puedeGuardar = puedeGuardar,
                    onGuardar = onGuardar,
                    onNoSePudoEntregar = onNoSePudoEntregar
                )
            }
        } else {
            Spacer(Modifier.navigationBarsPadding())
        }
    }
}

/**
 * "Guardar entrega" y "No se pudo entregar". Sólo se pintan cuando el servidor
 * lista `entregar` para un folio de cliente ([EntregaUiState.sePuedeEntregar]).
 */
@Composable
private fun AccionesDeEntrega(
    state: EntregaUiState,
    puedeGuardar: Boolean,
    onGuardar: () -> Unit,
    onNoSePudoEntregar: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(MspTheme.spacing.md)) {
        MspPrimaryFieldButton(
            text = when {
                state.guardando -> TextosDeGarantias.GUARDANDO_ENTREGA
                state.pidiendoUbicacion -> TextosDeGarantias.ESPERANDO_UBICACION
                else -> TextosDeGarantias.GUARDAR_ENTREGA
            },
            onClick = onGuardar,
            enabled = puedeGuardar,
            modifier = Modifier.fillMaxWidth()
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = ALTO_BOTON_SECUNDARIO)
                .clip(MspTheme.shapes.chip)
                .clickable(enabled = !state.guardando, onClick = onNoSePudoEntregar),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = TextosDeGarantias.NO_SE_PUDO_ENTREGAR,
                style = MspTheme.type.buttonSmall,
                color = MspTheme.colors.onSurfaceMuted
            )
        }
    }
}

@Composable
private fun SeccionDeArticulosAEntregar(articulos: List<ArticuloDeEntregaUi>) {
    Column(verticalArrangement = Arrangement.spacedBy(MspTheme.spacing.sm)) {
        EtiquetaDeSeccion(texto = TextosDeGarantias.SE_ENTREGA)
        TarjetaDeGarantia {
            Column(verticalArrangement = Arrangement.spacedBy(MspTheme.spacing.sm)) {
                articulos.forEach { articulo ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(MspTheme.spacing.xs)
                        ) {
                            Text(
                                text = articulo.descripcion,
                                style = MspTheme.type.cardTitle,
                                color = MspTheme.colors.onSurface
                            )
                            Text(
                                text = articulo.detalleEtapa,
                                style = MspTheme.type.caption,
                                color = MspTheme.colors.onSurfaceMuted
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = MspTheme.colors.statusPaid
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SeccionDeUbicacionSinFirma(
    ubicacion: Ubicacion?,
    pidiendoUbicacion: Boolean,
    onPedirUbicacion: () -> Unit
) {
    val colors = MspTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(MspTheme.spacing.sm)) {
        EtiquetaDeSeccion(texto = TextosDeGarantias.UBICACION_TITULO)
        when {
            pidiendoUbicacion -> TarjetaDeGarantia {
                Text(
                    text = TextosDeGarantias.ESPERANDO_UBICACION,
                    style = MspTheme.type.caption,
                    color = colors.onSurfaceMuted
                )
            }
            ubicacion != null -> TarjetaDeGarantia {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(MspTheme.spacing.md),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(TAMANO_ICONO_ESTADO)
                            .clip(MspTheme.shapes.chip)
                            .background(colors.statusPaidTint),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = colors.statusPaid
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(MspTheme.spacing.xs)) {
                        Text(
                            text = TextosDeGarantias.UBICACION_LISTA,
                            style = MspTheme.type.cardTitle,
                            color = colors.onSurface
                        )
                        val precisionTexto = ubicacion.precisionMetros?.let {
                            "${TextosDeGarantias.PRECISION_PREFIJO} $it m"
                        } ?: "${ubicacion.latitud}, ${ubicacion.longitud}"
                        Text(
                            text = precisionTexto,
                            style = MspTheme.type.caption,
                            color = colors.onSurfaceMuted
                        )
                    }
                }
            }
            else -> Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MspTheme.shapes.tile)
                    .background(colors.statusPendingTint)
                    .clickable(onClick = onPedirUbicacion)
                    .padding(MspTheme.spacing.md)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(MspTheme.spacing.xs)) {
                    Text(
                        text = TextosDeGarantias.SIN_UBICACION,
                        style = MspTheme.type.cardTitle,
                        color = colors.onSurface
                    )
                    Text(
                        text = TextosDeGarantias.SIN_UBICACION_AVISO,
                        style = MspTheme.type.caption,
                        color = colors.onSurfaceMuted
                    )
                }
            }
        }
    }
}
