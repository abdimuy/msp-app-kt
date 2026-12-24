@file:Suppress("TooManyFunctions") // secciones y estados de la bandeja de garantías.

package com.example.msp_app.feature.garantias.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.example.msp_app.core.common.time.AppTime
import com.example.msp_app.core.designsystem.component.ChipStatus
import com.example.msp_app.core.designsystem.component.MspPrimaryFieldButton
import com.example.msp_app.core.designsystem.component.MspStatusChip
import com.example.msp_app.core.designsystem.theme.MspTheme
import com.example.msp_app.feature.garantias.application.FolioEnBandeja
import com.example.msp_app.feature.garantias.domain.model.EstadoLocalDeFolio
import com.example.msp_app.feature.garantias.ui.components.AvisoDeGarantia
import com.example.msp_app.feature.garantias.ui.components.BarraDeAccion
import com.example.msp_app.feature.garantias.ui.components.EncabezadoDeGarantia
import com.example.msp_app.feature.garantias.ui.components.EstadoVacioDeGarantia
import com.example.msp_app.feature.garantias.ui.components.EtiquetaDeSeccion
import com.example.msp_app.feature.garantias.ui.components.TarjetaDeGarantia

private val ALTO_DE_FILA = 50.dp
private const val LARGO_DEL_ID_LOCAL = 8
private val ALTO_SKELETON = 88.dp

private enum class GrupoBandeja {
    POR_ENTREGAR,
    POR_RECOLECTAR,
    EN_OFICINA
}

/**
 * El contenido de la bandeja (`app-misfolios.png` y `app-estados.png`): puro, sin ViewModel ni Hilt.
 *
 * Agrupa los folios en Por entregar, Por recolectar y En la oficina, muestra
 * el aviso ámbar de envíos detenidos o sin conexión, y mantiene fijo el botón
 * "Abrir folio" al fondo.
 */
@Composable
fun BandejaDeGarantiasContenido(
    state: BandejaUiState,
    onAtras: () -> Unit,
    onAbrirFolio: () -> Unit,
    onFolio: (String) -> Unit,
    onRecargar: () -> Unit,
    modifier: Modifier = Modifier,
    onVerCerrados: () -> Unit = {}
) {
    val foliosConProblema = state.folios.filter { it.tieneProblema }
    Column(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = MspTheme.spacing.md),
            verticalArrangement = Arrangement.spacedBy(MspTheme.spacing.md)
        ) {
            EncabezadoDeGarantia(titulo = TextosDeGarantias.TITULO_BANDEJA, onAtras = onAtras)
            if (!state.cargando && !state.fallo && state.folios.isNotEmpty()) {
                val etiquetaAbiertos = if (state.folios.size == 1) {
                    "1 garantía abierta"
                } else {
                    "${state.folios.size} garantías abiertas"
                }
                Text(
                    text = etiquetaAbiertos,
                    style = MspTheme.type.caption,
                    color = MspTheme.colors.onSurfaceMuted
                )
            }
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when {
                    state.fallo -> AvisoDeGarantiaConReintento(onRecargar = onRecargar)
                    state.cargando && state.folios.isEmpty() -> CargandoSkeletons()
                    state.folios.isEmpty() -> Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        EstadoVacioDeGarantia(
                            titulo = TextosDeGarantias.SIN_FOLIOS,
                            pie = TextosDeGarantias.SIN_FOLIOS_PIE
                        )
                    }
                    else -> ListaAgrupadaDeFolios(
                        state = state,
                        foliosConProblema = foliosConProblema,
                        onFolio = onFolio,
                        onVerCerrados = onVerCerrados
                    )
                }
            }
        }
        BarraDeAccion {
            MspPrimaryFieldButton(
                text = TextosDeGarantias.NUEVO_FOLIO,
                onClick = onAbrirFolio,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun CargandoSkeletons() {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(MspTheme.spacing.sm)
    ) {
        repeat(2) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(ALTO_SKELETON)
                    .clip(MspTheme.shapes.tile)
                    .background(MspTheme.colors.surface2)
            )
        }
    }
}

@Composable
private fun ListaAgrupadaDeFolios(
    state: BandejaUiState,
    foliosConProblema: List<FolioEnBandeja>,
    onFolio: (String) -> Unit,
    onVerCerrados: () -> Unit
) {
    val porEntregar = state.folios.filter { it.grupo() == GrupoBandeja.POR_ENTREGAR }
    val porRecolectar = state.folios.filter { it.grupo() == GrupoBandeja.POR_RECOLECTAR }
    val enOficina = state.folios.filter { it.grupo() == GrupoBandeja.EN_OFICINA }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(MspTheme.spacing.sm)
    ) {
        if (foliosConProblema.isNotEmpty()) {
            item(key = "aviso-detenidos") {
                val primero = foliosConProblema.first()
                val folioTexto = primero.folioLegible
                    ?: primero.folio.folioId
                    ?: primero.folio.id.take(LARGO_DEL_ID_LOCAL)
                val titulo = if (foliosConProblema.size == 1) {
                    "1 envío detenido"
                } else {
                    "${foliosConProblema.size} envíos detenidos"
                }
                AvisoAmbarBandeja(
                    titulo = titulo,
                    subtitulo = "$folioTexto · ${TextosDeGarantias.AVISA_A_OFICINA}",
                    onClick = { onFolio(primero.folio.id) }
                )
            }
        } else if (state.sinSenal) {
            item(key = "aviso-sin-senal") {
                AvisoDeGarantia(texto = TextosDeGarantias.SIN_CONEXION_AVISO)
            }
        }
        if (porEntregar.isNotEmpty()) {
            item(key = "header-entregar") {
                EtiquetaDeSeccion(
                    texto = "${TextosDeGarantias.GRUPO_POR_ENTREGAR} · ${porEntregar.size}"
                )
            }
            items(items = porEntregar, key = { it.folio.id }) { folio ->
                FilaDeFolio(folio = folio, onClic = { onFolio(folio.folio.id) })
            }
        }
        if (porRecolectar.isNotEmpty()) {
            item(key = "header-recolectar") {
                EtiquetaDeSeccion(
                    texto = "${TextosDeGarantias.GRUPO_POR_RECOLECTAR} · ${porRecolectar.size}"
                )
            }
            items(items = porRecolectar, key = { it.folio.id }) { folio ->
                FilaDeFolio(folio = folio, onClic = { onFolio(folio.folio.id) })
            }
        }
        if (enOficina.isNotEmpty()) {
            item(key = "header-oficina") {
                EtiquetaDeSeccion(
                    texto = "${TextosDeGarantias.GRUPO_EN_OFICINA} · ${enOficina.size}"
                )
            }
            items(items = enOficina, key = { it.folio.id }) { folio ->
                FilaDeFolio(folio = folio, onClic = { onFolio(folio.folio.id) })
            }
        }
        item(key = "ver-cerrados") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = ALTO_DE_FILA)
                    .clip(MspTheme.shapes.chip)
                    .clickable(onClick = onVerCerrados),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = TextosDeGarantias.VER_CERRADOS,
                    style = MspTheme.type.buttonSmall,
                    color = MspTheme.colors.brand
                )
            }
        }
    }
}

@Composable
private fun AvisoAmbarBandeja(titulo: String, subtitulo: String, onClick: () -> Unit) {
    val colors = MspTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MspTheme.shapes.tile)
            .background(colors.statusPendingTint)
            .clickable(onClick = onClick)
            .padding(MspTheme.spacing.md),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(MspTheme.spacing.xs)) {
            Text(
                text = titulo,
                style = MspTheme.type.cardTitle,
                color = colors.onSurface
            )
            Text(
                text = subtitulo,
                style = MspTheme.type.caption,
                color = colors.onSurfaceMuted
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = colors.statusPending
        )
    }
}

@Composable
private fun AvisoDeGarantiaConReintento(onRecargar: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(MspTheme.spacing.sm)) {
        AvisoDeGarantia(texto = TextosDeGarantias.NO_SE_PUDO_LEER, esError = true)
        MspPrimaryFieldButton(
            text = TextosDeGarantias.RECARGAR,
            onClick = onRecargar,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun FilaDeFolio(folio: FolioEnBandeja, onClic: () -> Unit) {
    TarjetaDeGarantia(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = ALTO_DE_FILA),
        onClick = onClic,
        conRelleno = false
    ) {
        Column(
            modifier = Modifier.padding(MspTheme.spacing.md),
            verticalArrangement = Arrangement.spacedBy(MspTheme.spacing.xs)
        ) {
            val codigoFolio = folio.folioLegible
                ?: folio.folio.folioId
                ?: folio.folio.id.take(LARGO_DEL_ID_LOCAL)
            Text(
                text = folio.clienteNombre ?: codigoFolio,
                style = MspTheme.type.listTitle,
                color = MspTheme.colors.onSurface
            )
            val subtitulo = listOfNotNull(
                codigoFolio.takeIf { folio.clienteNombre != null },
                folio.articuloPrincipal,
                TextosDeGarantias.textoDe(folio.folio.origen).takeIf {
                    folio.articuloPrincipal == null
                },
                AppTime.formatForDisplay(folio.folio.abiertoEn)
            ).joinToString(" · ")
            Text(
                text = subtitulo,
                style = MspTheme.type.caption,
                color = MspTheme.colors.onSurfaceMuted
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val (chipStatus, chipTexto) = folio.chipEstado()
                MspStatusChip(status = chipStatus, text = chipTexto)
                if (folio.tienePendientes) {
                    Text(
                        text = "${TextosDeGarantias.PENDIENTES}: " +
                            "${folio.comandosPendientes + folio.fotosPendientes}",
                        style = MspTheme.type.caption,
                        color = MspTheme.colors.statusPartial
                    )
                }
            }
            folio.ultimoError?.let { error ->
                Text(
                    text = error,
                    style = MspTheme.type.caption,
                    color = MspTheme.colors.danger
                )
            }
        }
    }
}

private fun FolioEnBandeja.grupo(): GrupoBandeja = when (grupoApp?.lowercase()) {
    "por_entregar" -> GrupoBandeja.POR_ENTREGAR
    "en_oficina" -> GrupoBandeja.EN_OFICINA
    else -> GrupoBandeja.POR_RECOLECTAR
}

private fun FolioEnBandeja.chipEstado(): Pair<ChipStatus, String> = when (grupo()) {
    GrupoBandeja.POR_ENTREGAR -> ChipStatus.Paid to TextosDeGarantias.LISTO_PARA_ENTREGAR
    GrupoBandeja.EN_OFICINA -> ChipStatus.Promise to TextosDeGarantias.EN_LA_OFICINA
    GrupoBandeja.POR_RECOLECTAR ->
        folio.estadoLocal.aChip() to TextosDeGarantias.textoDe(folio.estadoLocal)
}

private fun EstadoLocalDeFolio.aChip(): ChipStatus = when (this) {
    EstadoLocalDeFolio.PENDIENTE_ENVIO -> ChipStatus.Pending
    EstadoLocalDeFolio.ABIERTO -> ChipStatus.Promise
    EstadoLocalDeFolio.RECHAZADO -> ChipStatus.Overdue
}
