@file:Suppress("TooManyFunctions") // una pieza por bloque de la recolección.

package com.example.msp_app.feature.garantias.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.exifinterface.media.ExifInterface
import com.example.msp_app.core.designsystem.component.MspPrimaryFieldButton
import com.example.msp_app.core.designsystem.theme.MspTheme
import com.example.msp_app.feature.garantias.domain.model.AccionDeGarantia
import com.example.msp_app.feature.garantias.domain.model.FotoDeCaptura
import com.example.msp_app.feature.garantias.ui.components.AvisoDeGarantia
import com.example.msp_app.feature.garantias.ui.components.AvisoFaltaUbicacion
import com.example.msp_app.feature.garantias.ui.components.BarraDeAccion
import com.example.msp_app.feature.garantias.ui.components.EncabezadoDeGarantia
import com.example.msp_app.feature.garantias.ui.components.EtiquetaDeSeccion
import com.example.msp_app.feature.garantias.ui.components.FilaDeUbicacion
import com.example.msp_app.feature.garantias.ui.components.OpcionDeGarantia
import com.example.msp_app.feature.garantias.ui.components.TarjetaDeGarantia
import com.example.msp_app.feature.garantias.ui.components.rememberAbrirAjustes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val TAMANO_MINIATURA_FOTO = 96.dp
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
    modifier: Modifier = Modifier,
    leerFoto: suspend (String) -> ByteArray? = { null }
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
                        onQuitarFoto = onQuitarFoto,
                        leerFoto = leerFoto
                    )
                    FilaDeUbicacion(
                        ubicacion = state.ubicacion,
                        pidiendo = state.pidiendoUbicacion,
                        onReintentar = onPedirUbicacion,
                        onAbrirAjustes = rememberAbrirAjustes()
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
            AvisoFaltaUbicacion(falta = state.ubicacion == null && !state.pidiendoUbicacion)
            if (!state.sePuedeGuardar && !state.guardando && !state.guardado) {
                Text(
                    text = if (state.accionElegida == null) {
                        TextosDeGarantias.FALTA_UNA_ACCION
                    } else {
                        TextosDeGarantias.FALTA_UNA_FOTO
                    },
                    style = MspTheme.type.caption,
                    color = MspTheme.colors.onSurfaceMuted
                )
            }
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
    onQuitarFoto: (String) -> Unit,
    leerFoto: suspend (String) -> ByteArray?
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
                        leerFoto = leerFoto,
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
private fun MiniaturaDeFoto(
    foto: FotoDeCaptura,
    leerFoto: suspend (String) -> ByteArray?,
    onQuitar: () -> Unit
) {
    val colors = MspTheme.colors
    Box(
        modifier = Modifier
            .size(TAMANO_MINIATURA_FOTO)
            .clip(MspTheme.shapes.tile)
            .background(colors.surface2)
    ) {
        val imagen by produceState<ImageBitmap?>(initialValue = null, foto.rutaArchivo) {
            value = leerFoto(foto.rutaArchivo)?.let { bytes ->
                withContext(Dispatchers.Default) { miniaturaDe(bytes) }
            }
        }
        imagen?.let {
            Image(
                bitmap = it,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize().clip(MspTheme.shapes.tile)
            )
        }
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(MspTheme.spacing.xs)
                .size(TAMANO_BOTON_QUITAR)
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

/**
 * La foto reducida para la miniatura: se decodifica con un muestreo que la
 * deja cerca de [LADO_MINIATURA_PX] y se endereza según su EXIF. `null` si los
 * bytes no son una imagen.
 */
private fun miniaturaDe(bytes: ByteArray): ImageBitmap? {
    val limites = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, limites)
    if (limites.outWidth <= 0 || limites.outHeight <= 0) return null
    var muestreo = 1
    while (minOf(limites.outWidth, limites.outHeight) / (muestreo * 2) >= LADO_MINIATURA_PX) {
        muestreo *= 2
    }
    val bitmap = BitmapFactory.decodeByteArray(
        bytes,
        0,
        bytes.size,
        BitmapFactory.Options().apply { inSampleSize = muestreo }
    ) ?: return null
    val grados = runCatching {
        when (
            ExifInterface(bytes.inputStream()).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        ) {
            ExifInterface.ORIENTATION_ROTATE_90 -> GIRO_90_GRADOS
            ExifInterface.ORIENTATION_ROTATE_180 -> GIRO_180_GRADOS
            ExifInterface.ORIENTATION_ROTATE_270 -> GIRO_270_GRADOS
            else -> 0f
        }
    }.getOrDefault(0f)
    val derecho = if (grados == 0f) {
        bitmap
    } else {
        Bitmap.createBitmap(
            bitmap,
            0,
            0,
            bitmap.width,
            bitmap.height,
            Matrix().apply { postRotate(grados) },
            true
        )
    }
    return derecho.asImageBitmap()
}

private const val LADO_MINIATURA_PX = 256
private const val GIRO_90_GRADOS = 90f
private const val GIRO_180_GRADOS = 180f
private const val GIRO_270_GRADOS = 270f
