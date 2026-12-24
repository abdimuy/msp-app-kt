@file:Suppress("TooManyFunctions") // una pieza por bloque del detalle.

package com.example.msp_app.feature.garantias.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.example.msp_app.core.common.time.AppTime
import com.example.msp_app.core.designsystem.component.MspPrimaryFieldButton
import com.example.msp_app.core.designsystem.theme.MspTheme
import com.example.msp_app.feature.garantias.application.ArticuloDelFolio
import com.example.msp_app.feature.garantias.application.ComandoDetenido
import com.example.msp_app.feature.garantias.application.DetalleDelFolio
import com.example.msp_app.feature.garantias.application.EstadoDeLaLectura
import com.example.msp_app.feature.garantias.domain.model.EventoDeGarantia
import com.example.msp_app.feature.garantias.domain.model.VentaDeGarantia
import com.example.msp_app.feature.garantias.ui.components.AccionDeTexto
import com.example.msp_app.feature.garantias.ui.components.AvisoDeGarantia
import com.example.msp_app.feature.garantias.ui.components.AvisoFaltaUbicacion
import com.example.msp_app.feature.garantias.ui.components.BarraDeAccion
import com.example.msp_app.feature.garantias.ui.components.EncabezadoDeGarantia
import com.example.msp_app.feature.garantias.ui.components.EstadoVacioDeGarantia
import com.example.msp_app.feature.garantias.ui.components.EtiquetaDeSeccion
import com.example.msp_app.feature.garantias.ui.components.FilaDeDato
import com.example.msp_app.feature.garantias.ui.components.FilaDeUbicacion
import com.example.msp_app.feature.garantias.ui.components.OpcionDeGarantia
import com.example.msp_app.feature.garantias.ui.components.TarjetaDeGarantia
import com.example.msp_app.feature.garantias.ui.components.rememberAbrirAjustes

/**
 * El contenido del detalle: puro, sin ViewModel ni Hilt.
 *
 * Nunca deja la pantalla en blanco. Un folio sin señal, uno pendiente de envío
 * o uno rechazado pintan igual: encabezado, aviso, contadores de pendientes y
 * los artículos que el teléfono conoce. Lo que cambia es qué acciones se
 * ofrecen, no si hay algo que ver (D5).
 *
 * Las imágenes de la línea de tiempo **no se descargan**: el módulo no tiene un
 * cargador autenticado y una URL pelada daría 401. Se pinta el metadato —tipo,
 * descripción y fecha— y se declara la limitación en el reporte.
 */
@Composable
fun DetalleDeFolioContenido(
    state: DetalleDeFolioUiState,
    onRecolectar: (String) -> Unit,
    onEntregar: () -> Unit,
    onRecargar: () -> Unit,
    onAtras: () -> Unit,
    modifier: Modifier = Modifier,
    onReintentar: () -> Unit = onRecargar,
    onDescartar: () -> Unit = {},
    vinculacion: AccionesDeVinculacion = AccionesDeVinculacion()
) {
    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(MspTheme.spacing.md)
    ) {
        EncabezadoDeGarantia(
            titulo = TextosDeGarantias.TITULO_DETALLE,
            onAtras = onAtras,
            modifier = Modifier.padding(horizontal = MspTheme.spacing.md)
        )
        when {
            state.fallo -> AvisoDeGarantiaConReintento(
                onRecargar = onRecargar,
                modifier = Modifier.padding(horizontal = MspTheme.spacing.md)
            )
            state.cargando -> Text(
                text = TextosDeGarantias.CARGANDO,
                style = MspTheme.type.caption,
                color = MspTheme.colors.onSurfaceMuted,
                modifier = Modifier.padding(horizontal = MspTheme.spacing.md)
            )
            state.detalle == null -> EstadoVacioDeGarantia(
                titulo = TextosDeGarantias.FOLIO_DESCONOCIDO,
                pie = TextosDeGarantias.SIN_FOLIOS_PIE,
                modifier = Modifier.padding(horizontal = MspTheme.spacing.md)
            )
            else -> CuerpoDelDetalle(
                state = state,
                onRecolectar = onRecolectar,
                onEntregar = onEntregar,
                onReintentar = onReintentar,
                onDescartar = onDescartar,
                vinculacion = vinculacion
            )
        }
    }
}

/** Los callbacks de "Vincular venta", juntos para no pasar de ocho parámetros sueltos. */
class AccionesDeVinculacion(
    val onAbrir: () -> Unit = {},
    val onCerrar: () -> Unit = {},
    val onElegirVenta: (Int) -> Unit = {},
    val onVincular: () -> Unit = {},
    val onPedirUbicacion: () -> Unit = {}
)

/** El folio con su estado, su línea de tiempo y sus artículos. */
@Composable
private fun ColumnScope.CuerpoDelDetalle(
    state: DetalleDeFolioUiState,
    onRecolectar: (String) -> Unit,
    onEntregar: () -> Unit,
    onReintentar: () -> Unit,
    onDescartar: () -> Unit,
    vinculacion: AccionesDeVinculacion
) {
    val detalle = state.detalle ?: return
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .weight(1f)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = MspTheme.spacing.md),
        verticalArrangement = Arrangement.spacedBy(MspTheme.spacing.md)
    ) {
        // Un rechazo del servidor no se reintenta: se muestra su mensaje y la
        // única salida es descartarlo. Lo detenido sin rechazo sí se reintenta.
        if (detalle.rechazados.isNotEmpty() && !state.soloLectura) {
            AvisoDetenidoConAccion(
                titulo = TextosDeGarantias.ENVIO_RECHAZADO,
                subtitulo = detalle.rechazados.first().motivo,
                accion = TextosDeGarantias.DESCARTAR,
                onAccion = onDescartar
            )
        }
        if (detalle.detenidos.isNotEmpty()) {
            AvisoDetenidoConAccion(
                titulo = TextosDeGarantias.ENVIO_DETENIDO,
                subtitulo = detalle.detenidos.first().motivo,
                accion = TextosDeGarantias.REINTENTAR,
                onAccion = onReintentar
            )
        }
        CabeceraDelFolio(state = state)
        if (detalle.ventaPorVincular) VentaPorVincular(detalle)
        state.vinculacion?.let { hoja ->
            HojaDeVinculacion(
                hoja = hoja,
                onElegirVenta = vinculacion.onElegirVenta,
                onVincular = vinculacion.onVincular,
                onCerrar = vinculacion.onCerrar,
                onPedirUbicacion = vinculacion.onPedirUbicacion
            )
        }
        detalle.motivo?.let { AvisoDeGarantia(texto = it, esError = true) }
        Detenidos(detenidos = detalle.rechazados + detalle.detenidos)
        Articulos(
            articulos = detalle.articulos,
            onRecolectar = onRecolectar,
            soloLectura = state.soloLectura
        )
        LineaDeTiempo(
            eventos = detalle.eventos,
            imagenes = state.imagenes,
            motivosNoEntrega = state.motivosNoEntrega
        )
    }
    val ofreceVincular = !state.soloLectura && state.vinculacion == null && detalle.seOfreceVincular
    val ofreceEntregar = !state.soloLectura && detalle.seOfreceEntregar
    if (ofreceVincular || ofreceEntregar) {
        BarraDeAccion {
            if (ofreceVincular) {
                MspPrimaryFieldButton(
                    text = TextosDeGarantias.VINCULAR_VENTA,
                    onClick = vinculacion.onAbrir,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (ofreceEntregar) {
                MspPrimaryFieldButton(
                    text = TextosDeGarantias.ENTREGAR,
                    onClick = onEntregar,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    } else {
        Spacer(Modifier.navigationBarsPadding())
    }
}

@Composable
private fun AvisoDetenidoConAccion(
    titulo: String,
    subtitulo: String,
    accion: String,
    onAccion: () -> Unit
) {
    val colors = MspTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MspTheme.shapes.tile)
            .background(colors.statusPendingTint)
            .padding(MspTheme.spacing.md),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(MspTheme.spacing.xs)
        ) {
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
        Box(
            modifier = Modifier
                .heightIn(min = 50.dp)
                .clip(MspTheme.shapes.chip)
                .clickable(onClick = onAccion)
                .padding(horizontal = MspTheme.spacing.sm),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = accion,
                style = MspTheme.type.buttonSmall,
                color = colors.statusPending
            )
        }
    }
}

/** La identificación del folio y por qué no está completo, si no lo está. */
@Composable
private fun CabeceraDelFolio(state: DetalleDeFolioUiState) {
    val detalle = state.detalle ?: return
    Column(verticalArrangement = Arrangement.spacedBy(MspTheme.spacing.xs)) {
        if (detalle.estado != EstadoDeLaLectura.DISPONIBLE) {
            AvisoDeGarantia(texto = TextosDeGarantias.textoDe(detalle.estado))
        }
        val clienteNombre = detalle.detalle?.clienteNombre?.takeIf { it.isNotBlank() }
        if (clienteNombre != null) {
            Text(
                text = clienteNombre,
                style = MspTheme.type.cardTitle,
                color = MspTheme.colors.onSurface
            )
        }
        val folio = detalle.folio
        if (folio != null) {
            FilaDeDato(
                etiqueta = TextosDeGarantias.ORIGEN,
                valor = TextosDeGarantias.textoDe(folio.origen)
            )
            FilaDeDato(
                etiqueta = TextosDeGarantias.PENDIENTES,
                valor = (detalle.comandosPendientes + detalle.fotosPendientes).toString()
            )
        }
        if (detalle.detalle?.estaCerrado == true) {
            AvisoDeGarantia(texto = TextosDeGarantias.FOLIO_CERRADO)
        }
        BarraDeCincoPasos(pasoActual = pasoDeProgreso(detalle))
    }
}

/** "Venta por vincular" y, si se capturó, el folio de venta que se intentó. */
@Composable
private fun VentaPorVincular(detalle: DetalleDelFolio) {
    Column(verticalArrangement = Arrangement.spacedBy(MspTheme.spacing.xs)) {
        AvisoDeGarantia(texto = TextosDeGarantias.VENTA_POR_VINCULAR)
        val capturado = detalle.detalle?.ventaFolioCapturado ?: detalle.folio?.ventaFolio
        if (!capturado.isNullOrBlank()) {
            FilaDeDato(etiqueta = TextosDeGarantias.VENTA_CAPTURADA, valor = capturado)
        }
    }
}

/** Las ventas del cliente para ligar al folio; una con garantía abierta no se elige. */
@Composable
private fun HojaDeVinculacion(
    hoja: VinculacionUiState,
    onElegirVenta: (Int) -> Unit,
    onVincular: () -> Unit,
    onCerrar: () -> Unit,
    onPedirUbicacion: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(MspTheme.spacing.sm)) {
        EtiquetaDeSeccion(texto = TextosDeGarantias.ELIGE_LA_VENTA)
        when {
            hoja.cargando -> AvisoDeGarantia(texto = TextosDeGarantias.CARGANDO_VENTAS)
            hoja.fallo != null ->
                AvisoDeGarantia(texto = TextosDeGarantias.textoDe(hoja.fallo), esError = true)
            hoja.ventas.isEmpty() ->
                AvisoDeGarantia(texto = TextosDeGarantias.SIN_VENTAS_PARA_VINCULAR)
            else -> Column(verticalArrangement = Arrangement.spacedBy(MspTheme.spacing.sm)) {
                hoja.ventas.forEach { venta ->
                    FilaDeVentaParaVincular(
                        venta = venta,
                        elegida = venta.ventaId == hoja.ventaElegidaId,
                        onElegir = onElegirVenta
                    )
                }
            }
        }
        FilaDeUbicacion(
            ubicacion = hoja.ubicacion,
            pidiendo = hoja.pidiendoUbicacion,
            onReintentar = onPedirUbicacion,
            onAbrirAjustes = rememberAbrirAjustes()
        )
        hoja.falloDeCaptura?.let {
            AvisoDeGarantia(texto = TextosDeGarantias.textoDe(it), esError = true)
        }
        if (hoja.falloTecnico) {
            AvisoDeGarantia(texto = TextosDeGarantias.NO_SE_PUDO_GUARDAR, esError = true)
        }
        AvisoFaltaUbicacion(falta = hoja.ubicacion == null && !hoja.pidiendoUbicacion)
        MspPrimaryFieldButton(
            text = if (hoja.guardando) TextosDeGarantias.GUARDANDO else TextosDeGarantias.VINCULAR,
            onClick = onVincular,
            enabled = hoja.ventaElegidaId != null && !hoja.guardando &&
                hoja.ubicacion != null && !hoja.pidiendoUbicacion,
            modifier = Modifier.fillMaxWidth()
        )
        AccionDeTexto(texto = TextosDeGarantias.CANCELAR, onClick = onCerrar)
    }
}

@Composable
private fun FilaDeVentaParaVincular(
    venta: VentaDeGarantia,
    elegida: Boolean,
    onElegir: (Int) -> Unit
) {
    OpcionDeGarantia(
        titulo = TextosDeVenta.tituloDeVenta(venta.fecha, venta.folio),
        pie = venta.garantiaAbierta?.let { "${TextosDeGarantias.GARANTIA} ${it.folio}" }
            ?: TextosDeVenta.pieDeVenta(venta.folio, venta.articulos.size),
        elegida = elegida,
        onElegir = { onElegir(venta.ventaId) },
        habilitada = venta.garantiaAbierta == null
    )
}

private val PASOS_GARANTIA = listOf(
    TextosDeGarantias.PASO_ABIERTO,
    TextosDeGarantias.PASO_RECOLECTADO,
    TextosDeGarantias.PASO_EN_OFICINA,
    TextosDeGarantias.PASO_LISTO,
    TextosDeGarantias.PASO_ENTREGADO
)

private const val PASO_ABIERTO_IDX = 0
private const val PASO_ENTREGADO_IDX = 4

private fun pasoDeProgreso(
    detalle: com.example.msp_app.feature.garantias.application.DetalleDelFolio
): Int {
    val numero = detalle.detalle?.seguimiento?.pasoApp?.numero ?: return PASO_ABIERTO_IDX
    return (numero - 1).coerceIn(PASO_ABIERTO_IDX, PASO_ENTREGADO_IDX)
}

@Composable
private fun BarraDeCincoPasos(pasoActual: Int) {
    val colors = MspTheme.colors
    TarjetaDeGarantia(conRelleno = false) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(MspTheme.spacing.md),
            verticalArrangement = Arrangement.spacedBy(MspTheme.spacing.sm)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(MspTheme.spacing.xs)
            ) {
                PASOS_GARANTIA.indices.forEach { indice ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(6.dp)
                            .clip(MspTheme.shapes.chip)
                            .background(if (indice <= pasoActual) colors.brand else colors.surface2)
                    )
                }
            }
            // Un solo rótulo —el paso actual— y no cinco: a 360 dp "Recolectado"
            // no cabe en una quinta parte del ancho y se partía a media palabra.
            Text(
                text = "${PASOS_GARANTIA[pasoActual]} · paso ${pasoActual + 1} de " +
                    "${PASOS_GARANTIA.size}",
                style = MspTheme.type.cardTitle,
                color = colors.onSurface
            )
        }
    }
}

/** Los comandos que no llegaron: los rechazados primero, después los detenidos. */
@Composable
private fun Detenidos(detenidos: List<ComandoDetenido>) {
    if (detenidos.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(MspTheme.spacing.sm)) {
        EtiquetaDeSeccion(texto = TextosDeGarantias.DETENIDOS)
        detenidos.forEach { detenido ->
            TarjetaDeGarantia(modifier = Modifier.fillMaxWidth(), conRelleno = false) {
                Column(
                    modifier = Modifier.padding(MspTheme.spacing.md),
                    verticalArrangement = Arrangement.spacedBy(MspTheme.spacing.xs)
                ) {
                    Text(
                        text = TextosDeGarantias.textoDe(detenido.operacion),
                        style = MspTheme.type.cardTitle,
                        color = MspTheme.colors.onSurface
                    )
                    Text(
                        text = detenido.motivo,
                        style = MspTheme.type.caption,
                        color = MspTheme.colors.onSurfaceMuted
                    )
                }
            }
        }
    }
}

/** La línea de tiempo del folio, con el metadato de cada evento. */
@Composable
private fun LineaDeTiempo(
    eventos: List<EventoDeGarantia>,
    imagenes: Map<String, EstadoDeImagen>,
    motivosNoEntrega: Map<String, String> = emptyMap()
) {
    Column(verticalArrangement = Arrangement.spacedBy(MspTheme.spacing.sm)) {
        EtiquetaDeSeccion(texto = TextosDeGarantias.LINEA_DE_TIEMPO)
        if (eventos.isEmpty()) {
            Text(
                text = TextosDeGarantias.SIN_EVENTOS,
                style = MspTheme.type.caption,
                color = MspTheme.colors.onSurfaceMuted
            )
        } else {
            eventos.forEach { evento ->
                FilaDeEvento(
                    evento = evento,
                    imagenes = imagenes,
                    motivosNoEntrega = motivosNoEntrega
                )
            }
        }
    }
}

/** Una entrada de la línea de tiempo. */
@Composable
private fun FilaDeEvento(
    evento: EventoDeGarantia,
    imagenes: Map<String, EstadoDeImagen>,
    motivosNoEntrega: Map<String, String>
) {
    TarjetaDeGarantia(modifier = Modifier.fillMaxWidth(), conRelleno = false) {
        Column(
            modifier = Modifier.padding(MspTheme.spacing.md),
            verticalArrangement = Arrangement.spacedBy(MspTheme.spacing.xs)
        ) {
            Text(
                text = TextosDeGarantias.tituloDelEvento(evento.etiqueta, evento.tipo),
                style = MspTheme.type.cardTitle,
                color = MspTheme.colors.onSurface
            )
            listOfNotNull(evento.detalle, evento.descripcion).map { it.trim() }
                .filter { it.isNotEmpty() }.distinct().forEach { linea ->
                    Text(
                        text = linea,
                        style = MspTheme.type.caption,
                        color = MspTheme.colors.onSurface
                    )
                }
            Text(
                text = listOf(
                    evento.usuario.takeIf { it.isNotBlank() },
                    AppTime.formatForDisplay(
                        // La hora en que pasó (la del aparato o la oficina), no la de la copia en el servidor.
                        evento.deviceCreatedAt.takeIf { it != java.time.Instant.EPOCH } ?: evento.creadoEn
                    )
                ).joinToString(" · "),
                style = MspTheme.type.caption,
                color = MspTheme.colors.onSurfaceMuted
            )
            evento.motivo?.takeIf { it.isNotBlank() }?.let { motivo ->
                Text(
                    text = motivosNoEntrega[motivo] ?: motivo,
                    style = MspTheme.type.caption,
                    color = MspTheme.colors.onSurfaceMuted
                )
            }
            TransicionDelEvento(evento = evento)
            if (evento.imagenes.isNotEmpty()) {
                Text(
                    text = "${TextosDeGarantias.IMAGENES}: ${evento.imagenes.size}",
                    style = MspTheme.type.caption,
                    color = MspTheme.colors.onSurfaceMuted
                )
                evento.imagenes.forEach { imagen ->
                    ImagenDeEvento(
                        tipo = imagen.tipo,
                        estado = imagenes[imagen.id] ?: EstadoDeImagen.Cargando
                    )
                }
            }
        }
    }
}

/** Muestra una imagen de un evento con estado de carga, bitmap o error corto. */
@Composable
private fun ImagenDeEvento(tipo: String, estado: EstadoDeImagen) {
    val etiqueta = TextosDeGarantias.textoDeImagen(tipo)
    Column(verticalArrangement = Arrangement.spacedBy(MspTheme.spacing.xs)) {
        Text(
            text = etiqueta,
            style = MspTheme.type.caption,
            color = MspTheme.colors.onSurfaceMuted
        )
        when (estado) {
            EstadoDeImagen.Cargando -> Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(ALTO_IMAGEN)
                    .clip(RoundedCornerShape(RADIO_IMAGEN))
                    .background(MspTheme.colors.background),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(modifier = Modifier.size(TAMANO_SPINNER))
            }
            is EstadoDeImagen.Lista -> {
                val bitmap = remember(estado.bytes) {
                    BitmapFactory.decodeByteArray(estado.bytes, 0, estado.bytes.size)
                        ?.asImageBitmap()
                }
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap,
                        contentDescription = etiqueta,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(ALTO_IMAGEN)
                            .clip(RoundedCornerShape(RADIO_IMAGEN))
                    )
                } else {
                    Text(
                        text = TextosDeGarantias.ERROR_AL_CARGAR_IMAGEN,
                        style = MspTheme.type.caption,
                        color = MspTheme.colors.danger
                    )
                }
            }
            is EstadoDeImagen.Error -> Text(
                text = estado.mensaje,
                style = MspTheme.type.caption,
                color = MspTheme.colors.danger
            )
        }
    }
}

private val ALTO_IMAGEN = 160.dp
private val RADIO_IMAGEN = 8.dp
private val TAMANO_SPINNER = 24.dp

/** De qué etapa a qué etapa movió el evento, cuando el servidor lo dice. */
@Composable
private fun TransicionDelEvento(evento: EventoDeGarantia) {
    val desde = evento.etapaDesde
    val hasta = evento.etapaHasta
    if (desde.isNullOrBlank() && hasta.isNullOrBlank()) return
    Row(horizontalArrangement = Arrangement.spacedBy(MspTheme.spacing.sm)) {
        FilaDeDato(
            etiqueta = TextosDeGarantias.ETAPA,
            valor = "${TextosDeGarantias.etapa(
                desde.orEmpty()
            )} → ${TextosDeGarantias.etapa(hasta.orEmpty())}"
        )
    }
}

/** Los artículos del folio, cada uno con su acción de recolección. */
@Composable
private fun Articulos(
    articulos: List<ArticuloDelFolio>,
    onRecolectar: (String) -> Unit,
    soloLectura: Boolean = false
) {
    Column(verticalArrangement = Arrangement.spacedBy(MspTheme.spacing.sm)) {
        EtiquetaDeSeccion(texto = TextosDeGarantias.ARTICULOS)
        if (articulos.isEmpty()) {
            Text(
                text = TextosDeGarantias.SIN_ARTICULOS,
                style = MspTheme.type.caption,
                color = MspTheme.colors.onSurfaceMuted
            )
        } else {
            articulos.forEach { articulo ->
                FilaDeArticulo(
                    articulo = articulo,
                    onRecolectar = onRecolectar,
                    soloLectura = soloLectura
                )
            }
        }
    }
}

/**
 * Un artículo con su clave, su descripción, su etapa y, si el servidor lo lista
 * en `acciones_disponibles`, su botón de recolección con la etiqueta del servidor.
 */
@Composable
private fun FilaDeArticulo(
    articulo: ArticuloDelFolio,
    onRecolectar: (String) -> Unit,
    soloLectura: Boolean = false
) {
    val referencia = articulo.articuloRef
    TarjetaDeGarantia(modifier = Modifier.fillMaxWidth(), conRelleno = false) {
        Column(
            modifier = Modifier.padding(MspTheme.spacing.md),
            verticalArrangement = Arrangement.spacedBy(MspTheme.spacing.xs)
        ) {
            Text(
                text = articulo.remoto.descripcion,
                style = MspTheme.type.listTitle,
                color = MspTheme.colors.onSurface
            )
            FilaDeDato(
                etiqueta = TextosDeGarantias.CLAVE_DEL_ARTICULO,
                valor = articulo.remoto.clave
            )
            FilaDeDato(
                etiqueta = TextosDeGarantias.ETAPA,
                valor = TextosDeGarantias.etapa(articulo.remoto.etapa)
            )
            articulo.remoto.rutaArticulo?.tipoEtiqueta?.takeIf { it.isNotBlank() }?.let { tipo ->
                FilaDeDato(etiqueta = "Ruta", valor = tipo)
            }
            val recoleccion = articulo.recoleccion
            if (!soloLectura && referencia != null && recoleccion != null) {
                MspPrimaryFieldButton(
                    text = recoleccion.etiqueta.ifBlank { TextosDeGarantias.RECOLECTAR },
                    onClick = { onRecolectar(referencia) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

/** El aviso de la lectura que falló, con su botón de reintento. */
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
