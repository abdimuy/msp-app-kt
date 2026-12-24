package com.example.msp_app.feature.garantias.ui.components

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.msp_app.core.designsystem.theme.MspTheme
import com.example.msp_app.feature.garantias.domain.model.Ubicacion
import com.example.msp_app.feature.garantias.ui.TextosDeGarantias

private val TAMANO_ICONO = 32.dp

/**
 * La ubicación de una acción de garantía: se pide sola al abrir la pantalla y,
 * si no llega, la acción se guarda igual y la oficina lo ve. Tres estados: buscando, lista (con precisión) y
 * sin ubicación (ícono neutro, nunca un check) con "Toca para intentar de nuevo"
 * y el acceso a los ajustes del teléfono.
 *
 * Es la misma pieza en registrar, recolectar, entregar, no entregado y vincular:
 * la regla y su aspecto no se repiten pantalla por pantalla.
 */
@Composable
fun FilaDeUbicacion(
    ubicacion: Ubicacion?,
    pidiendo: Boolean,
    onReintentar: () -> Unit,
    modifier: Modifier = Modifier,
    onAbrirAjustes: (() -> Unit)? = null
) {
    val colors = MspTheme.colors
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(MspTheme.spacing.sm)
    ) {
        EtiquetaDeSeccion(texto = TextosDeGarantias.UBICACION_TITULO)
        TarjetaDeGarantia(onClick = if (pidiendo || ubicacion != null) null else onReintentar) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(MspTheme.spacing.md),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(TAMANO_ICONO)
                        .clip(MspTheme.shapes.chip)
                        .background(
                            if (ubicacion != null) colors.statusPaidTint else colors.surface2
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (ubicacion != null) Icons.Default.Check else Icons.Default.LocationOn,
                        contentDescription = null,
                        tint = if (ubicacion != null) colors.statusPaid else colors.onSurfaceMuted
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(MspTheme.spacing.xs)) {
                    Text(
                        text = when {
                            pidiendo -> TextosDeGarantias.ESPERANDO_UBICACION
                            ubicacion != null -> TextosDeGarantias.UBICACION_LISTA
                            else -> TextosDeGarantias.SIN_UBICACION
                        },
                        style = MspTheme.type.cardTitle,
                        color = colors.onSurface
                    )
                    val detalle = when {
                        pidiendo -> null
                        ubicacion != null -> ubicacion.precisionMetros?.let {
                            "${TextosDeGarantias.PRECISION_PREFIJO} $it m"
                        } ?: "${ubicacion.latitud}, ${ubicacion.longitud}"
                        else -> TextosDeGarantias.SIN_UBICACION_REINTENTAR
                    }
                    if (detalle != null) {
                        Text(
                            text = detalle,
                            style = MspTheme.type.caption,
                            color = colors.onSurfaceMuted
                        )
                    }
                }
            }
        }
        if (ubicacion == null && !pidiendo && onAbrirAjustes != null) {
            AccionDeTexto(texto = TextosDeGarantias.ABRIR_AJUSTES, onClick = onAbrirAjustes)
        }
    }
}

/** El texto que acompaña al botón bloqueado cuando falta la ubicación. */
@Composable
fun AvisoFaltaUbicacion(falta: Boolean) {
    if (!falta) return
    Text(
        text = TextosDeGarantias.FALTA_LA_UBICACION,
        style = MspTheme.type.caption,
        color = MspTheme.colors.onSurfaceMuted
    )
}

/**
 * Devuelve la acción "pedir ubicación": si falta el permiso lo pide al sistema y
 * luego llama a [alTenerPermiso]; si ya lo hay, llama directo. Se usa al abrir
 * la pantalla y al tocar "intentar de nuevo".
 */
@Composable
fun rememberPedirUbicacion(alTenerPermiso: () -> Unit): () -> Unit {
    val context = LocalContext.current
    val lanzador = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { alTenerPermiso() }
    return remember(context, lanzador, alTenerPermiso) {
        {
            if (tienePermisoDeUbicacion(context)) {
                alTenerPermiso()
            } else {
                lanzador.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    )
                )
            }
        }
    }
}

/** Abre los ajustes de la app (permiso negado) para que el cobrador lo active. */
@Composable
fun rememberAbrirAjustes(): () -> Unit {
    val context = LocalContext.current
    return remember(context) {
        {
            context.startActivity(
                Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", context.packageName, null)
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }
}

private fun tienePermisoDeUbicacion(context: Context): Boolean = listOf(
    Manifest.permission.ACCESS_FINE_LOCATION,
    Manifest.permission.ACCESS_COARSE_LOCATION
).any { context.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }
