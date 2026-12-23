@file:Suppress("TooManyFunctions") // una pieza por bloque de la recolección.

package com.example.msp_app.feature.garantias.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.example.msp_app.core.designsystem.component.MspPrimaryFieldButton
import com.example.msp_app.core.designsystem.theme.MspTheme
import com.example.msp_app.feature.garantias.domain.model.AccionDeGarantia
import com.example.msp_app.feature.garantias.domain.model.FotoDeCaptura
import com.example.msp_app.feature.garantias.domain.model.Ubicacion
import com.example.msp_app.feature.garantias.ui.components.AvisoDeGarantia
import com.example.msp_app.feature.garantias.ui.components.BarraDeAccion
import com.example.msp_app.feature.garantias.ui.components.EncabezadoDeGarantia
import com.example.msp_app.feature.garantias.ui.components.EtiquetaDeSeccion
import com.example.msp_app.feature.garantias.ui.components.OpcionDeGarantia
import com.example.msp_app.feature.garantias.ui.components.TarjetaDeGarantia

private val TAMANO_MINIATURA_FOTO = 96.dp
private val TAMANO_ICONO_UBICACION = 32.dp
private val TAMANO_BOTON_QUITAR = 28.dp

/**
 * El contenido de la recolección (`app-recolectar.png`): puro, sin ViewModel ni Hilt.
 *
 * Exige al menos una foto del artículo para poder guardar (D8). La ubicación es
 * opcional y muestra su precisión cuando está disponible.
 */
@Composable
fun RecoleccionContenido(
    state: RecoleccionUiState,
    onAccion: (String) -> Unit,
    onTomarFoto: () -> Unit,
    onQuitarFoto: (String) -> Unit,
    onPedirUbicacion: () -> Unit,
    onGuardar: () -> Unit,
    onAtras: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = MspTheme.spacing.md),
            verticalArrangement = Arrangement.spacedBy(MspTheme.spacing.md)
        ) {
            EncabezadoDeGarantia(titulo = TextosDeGarantias.TITULO_RECOLECCION, onAtras = onAtras)
            if (state.subtitulo.isNotBlank()) {
                Text(
                    text = state.subtitulo,
                    style = MspTheme.type.caption,
                    color = MspTheme.colors.onSurfaceMuted
                )
            }
            if (state.cargando) {
                Text(
                    text = TextosDeGarantias.CARGANDO,
                    style = MspTheme.type.caption,
                    color = MspTheme.colors.onSurfaceMuted
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(MspTheme.spacing.md)
                ) {
                    if (state.articuloDescripcion.isNotBlank() || state.articuloClave.isNotBlank()) {
                        TarjetaArticuloRecolectar(state = state)
                    }
                    if (state.acciones.size > 1 || state.acciones.isEmpty()) {
                        SeccionDeAcciones(state = state, onAccion = onAccion)
                    }
                    SeccionDeFotos(
                        fotos = state.fotos,
                        onTomarFoto = onTomarFoto,
                        onQuitarFoto = onQuitarFoto
                    )
                    SeccionDeUbicacion(
                        ubicacion = state.ubicacion,
                        pidiendoUbicacion = state.pidiendoUbicacion,
                        onPedirUbicacion = onPedirUbicacion
                    )
                    Text(
                        text = TextosDeGarantias.PIE_RECOLECCION,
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
        }
        BarraDeAccion {
            MspPrimaryFieldButton(
                text = if (state.guardando) {
                    TextosDeGarantias.GUARDANDO_RECOLECCION
                } else {
                    TextosDeGarantias.GUARDAR_RECOLECCION
                },
                onClick = onGuardar,
                enabled = state.sePuedeGuardar,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun TarjetaArticuloRecolectar(state: RecoleccionUiState) {
    TarjetaDeGarantia {
        Column(verticalArrangement = Arrangement.spacedBy(MspTheme.spacing.xs)) {
            Text(
                text = state.articuloDescripcion.ifBlank { state.articuloClave },
                style = MspTheme.type.cardTitle,
                color = MspTheme.colors.onSurface
            )
            val detalle = listOfNotNull(
                state.articuloClave.takeIf { it.isNotBlank() }?.let { "Clave $it" },
                state.falla.takeIf { it.isNotBlank() }?.let { "Falla: $it" }
            ).joinToString(" · ")
            if (detalle.isNotBlank()) {
                Text(
                    text = detalle,
                    style = MspTheme.type.caption,
                    color = MspTheme.colors.onSurfaceMuted
                )
            }
        }
    }
}

@Composable
private fun SeccionDeAcciones(state: RecoleccionUiState, onAccion: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(MspTheme.spacing.sm)) {
        EtiquetaDeSeccion(texto = TextosDeGarantias.ACCION)
        if (state.acciones.isEmpty()) {
            AvisoDeGarantia(texto = TextosDeGarantias.SIN_ACCIONES)
        } else {
            state.acciones.forEach { accion ->
                BotonDeAccion(
                    accion = accion,
                    elegida = accion.etapaDestino == state.accionElegida,
                    onAccion = onAccion
                )
            }
        }
    }
}

@Composable
private fun BotonDeAccion(accion: AccionDeGarantia, elegida: Boolean, onAccion: (String) -> Unit) {
    OpcionDeGarantia(
        titulo = accion.etiqueta,
        elegida = elegida,
        onElegir = { onAccion(accion.etapaDestino) }
    )
}

@Composable
private fun SeccionDeFotos(
    fotos: List<FotoDeCaptura>,
    onTomarFoto: () -> Unit,
    onQuitarFoto: (String) -> Unit
) {
    val titulo = if (fotos.isEmpty()) {
        TextosDeGarantias.FOTOS_DEL_ARTICULO
    } else {
        "${TextosDeGarantias.FOTOS_DEL_ARTICULO} · ${fotos.size}"
    }
    Column(verticalArrangement = Arrangement.spacedBy(MspTheme.spacing.sm)) {
        EtiquetaDeSeccion(texto = titulo)
        TarjetaDeGarantia {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(MspTheme.spacing.sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                fotos.forEach { foto ->
                    MiniaturaDeFoto(
                        foto = foto,
                        onQuitar = { onQuitarFoto(foto.clave) }
                    )
                }
                Box(
                    modifier = Modifier
                        .size(TAMANO_MINIATURA_FOTO)
                        .clip(MspTheme.shapes.tile)
                        .background(MspTheme.colors.brandTint)
                        .border(1.dp, MspTheme.colors.brand, MspTheme.shapes.tile)
                        .clickable(onClick = onTomarFoto),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = TextosDeGarantias.TOMAR_FOTO,
                        style = MspTheme.type.buttonSmall,
                        color = MspTheme.colors.brand
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniaturaDeFoto(foto: FotoDeCaptura, onQuitar: () -> Unit) {
    val colors = MspTheme.colors
    Box(
        modifier = Modifier
            .size(TAMANO_MINIATURA_FOTO)
            .clip(MspTheme.shapes.tile)
            .background(colors.surface2)
            .padding(MspTheme.spacing.xs)
    ) {
        Text(
            text = foto.rutaArchivo.substringAfterLast('/'),
            style = MspTheme.type.caption,
            color = colors.onSurfaceMuted,
            modifier = Modifier.align(Alignment.BottomStart)
        )
        Box(
            modifier = Modifier
                .size(TAMANO_BOTON_QUITAR)
                .align(Alignment.TopEnd)
                .clip(MspTheme.shapes.chip)
                .background(colors.onSurface.copy(alpha = 0.7f))
                .clickable(onClick = onQuitar),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = TextosDeGarantias.QUITAR,
                tint = colors.surface
            )
        }
    }
}

@Composable
private fun SeccionDeUbicacion(
    ubicacion: Ubicacion?,
    pidiendoUbicacion: Boolean,
    onPedirUbicacion: () -> Unit
) {
    val colors = MspTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(MspTheme.spacing.sm)) {
        EtiquetaDeSeccion(texto = TextosDeGarantias.UBICACION_TITULO)
        TarjetaDeGarantia(onClick = if (pidiendoUbicacion) null else onPedirUbicacion) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(MspTheme.spacing.md),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(TAMANO_ICONO_UBICACION)
                        .clip(MspTheme.shapes.chip)
                        .background(
                            if (ubicacion != null) colors.statusPaidTint else colors.surface2
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = if (ubicacion != null) colors.statusPaid else colors.onSurfaceMuted
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(MspTheme.spacing.xs)) {
                    Text(
                        text = when {
                            pidiendoUbicacion -> TextosDeGarantias.ESPERANDO_UBICACION
                            ubicacion != null -> TextosDeGarantias.UBICACION_LISTA
                            else -> TextosDeGarantias.SIN_UBICACION
                        },
                        style = MspTheme.type.cardTitle,
                        color = colors.onSurface
                    )
                    if (ubicacion != null) {
                        val precision = ubicacion.precisionMetros?.let {
                            "${TextosDeGarantias.PRECISION_PREFIJO} $it m"
                        } ?: "${ubicacion.latitud}, ${ubicacion.longitud}"
                        Text(
                            text = precision,
                            style = MspTheme.type.caption,
                            color = colors.onSurfaceMuted
                        )
                    }
                }
            }
        }
    }
}
