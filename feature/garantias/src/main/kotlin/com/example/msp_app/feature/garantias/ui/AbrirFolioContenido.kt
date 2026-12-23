@file:Suppress("TooManyFunctions") // una pieza por bloque del formulario.

package com.example.msp_app.feature.garantias.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.msp_app.core.designsystem.component.ChipStatus
import com.example.msp_app.core.designsystem.component.MspCard
import com.example.msp_app.core.designsystem.component.MspPrimaryFieldButton
import com.example.msp_app.core.designsystem.component.MspStatusChip
import com.example.msp_app.core.designsystem.theme.MspTheme
import com.example.msp_app.feature.garantias.application.FalloDeVentas
import com.example.msp_app.feature.garantias.domain.model.ArticuloDeVenta
import com.example.msp_app.feature.garantias.domain.model.ClienteConVentas
import com.example.msp_app.feature.garantias.domain.model.ClienteDeGarantia
import com.example.msp_app.feature.garantias.domain.model.OrigenDeFolio
import com.example.msp_app.feature.garantias.domain.model.VentaDeGarantia
import com.example.msp_app.feature.garantias.ui.components.AccionDeTexto
import com.example.msp_app.feature.garantias.ui.components.AvisoDeGarantia
import com.example.msp_app.feature.garantias.ui.components.CampoDeGarantia
import com.example.msp_app.feature.garantias.ui.components.EncabezadoDeGarantia
import com.example.msp_app.feature.garantias.ui.components.EtiquetaDeSeccion
import com.example.msp_app.feature.garantias.ui.components.FolioAbiertoDeVenta

private val ALTO_DE_FILA = 50.dp

/**
 * El contenido de "abrir folio" (`app-abrir.png` y `app-abrir-de-piso.png`):
 * puro, sin ViewModel ni Hilt.
 *
 * **De cliente**: 1 · Cliente, 2 · Venta, 3 · Artículos con falla (con la
 * vigencia), 4 · ¿Qué le pasó?. Las ventas, sus artículos, el estado de cuenta,
 * la vigencia y la garantía abierta son los que mandó el servidor; esta
 * pantalla sólo los pinta. Una venta con garantía abierta muestra su folio y
 * **Ver folio** en lugar del botón de elegir.
 *
 * **De piso**: clave, descripción y ¿qué le pasó?.
 */
@Suppress("LongParameterList") // cada callback corresponde a un control del formulario.
@Composable
fun AbrirFolioContenido(
    state: AbrirFolioUiState,
    onOrigen: (OrigenDeFolio) -> Unit,
    onBusqueda: (String) -> Unit,
    onCliente: (ClienteDeGarantia) -> Unit,
    onDescripcion: (String) -> Unit,
    onClave: (String) -> Unit,
    onDescripcionDelArticulo: (String) -> Unit,
    onGuardar: () -> Unit,
    onAtras: () -> Unit,
    modifier: Modifier = Modifier,
    onCambiarCliente: () -> Unit = {},
    onVenta: (Int) -> Unit = {},
    onAlternarArticulo: (Int) -> Unit = {},
    onCalle: (String) -> Unit = {},
    onRecargarVentas: () -> Unit = {},
    onVerFolio: (String) -> Unit = {},
    onSinVenta: () -> Unit = {},
    onElegirLaVentaLocal: () -> Unit = {}
) {
    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(MspTheme.spacing.md)
    ) {
        EncabezadoDeGarantia(titulo = TextosDeGarantias.TITULO_ABRIR, onAtras = onAtras)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(MspTheme.spacing.md)
        ) {
            val acciones = AccionesDeCliente(
                onBusqueda = onBusqueda,
                onCliente = onCliente,
                onCambiarCliente = onCambiarCliente,
                onVenta = onVenta,
                onAlternarArticulo = onAlternarArticulo,
                onCalle = onCalle,
                onRecargarVentas = onRecargarVentas,
                onVerFolio = onVerFolio,
                onDescripcion = onDescripcion,
                onClave = onClave,
                onDescripcionDelArticulo = onDescripcionDelArticulo,
                onSinVenta = onSinVenta,
                onElegirLaVentaLocal = onElegirLaVentaLocal
            )
            if (state.entradaDeVenta) {
                FlujoDeVenta(state = state, acciones = acciones)
            } else {
                Origen(origen = state.origen, onOrigen = onOrigen)
                if (state.origen == OrigenDeFolio.CLIENTE) {
                    FlujoDeCliente(state = state, acciones = acciones)
                } else {
                    FlujoDePiso(
                        state = state,
                        onClave = onClave,
                        onDescripcionDelArticulo = onDescripcionDelArticulo,
                        onDescripcion = onDescripcion
                    )
                }
            }
            state.fallo?.let { fallo ->
                AvisoDeGarantia(texto = TextosDeGarantias.textoDe(fallo), esError = true)
            }
            if (state.falloTecnico) {
                AvisoDeGarantia(texto = TextosDeGarantias.NO_SE_PUDO_GUARDAR, esError = true)
            }
        }
        MspPrimaryFieldButton(
            text = textoBotonAbrir(state),
            onClick = onGuardar,
            enabled = !state.guardando && !state.cargandoVentas,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/** Los callbacks del flujo de cliente, juntos para no arrastrar diez parámetros. */
@Suppress("LongParameterList") // un callback por control del flujo de cliente.
private class AccionesDeCliente(
    val onBusqueda: (String) -> Unit,
    val onCliente: (ClienteDeGarantia) -> Unit,
    val onCambiarCliente: () -> Unit,
    val onVenta: (Int) -> Unit,
    val onAlternarArticulo: (Int) -> Unit,
    val onCalle: (String) -> Unit,
    val onRecargarVentas: () -> Unit,
    val onVerFolio: (String) -> Unit,
    val onDescripcion: (String) -> Unit,
    val onClave: (String) -> Unit,
    val onDescripcionDelArticulo: (String) -> Unit,
    val onSinVenta: () -> Unit,
    val onElegirLaVentaLocal: () -> Unit
)

private fun textoBotonAbrir(state: AbrirFolioUiState): String = when {
    state.guardando -> TextosDeGarantias.GUARDANDO
    state.origen == OrigenDeFolio.CLIENTE && state.articulosSeleccionados.isNotEmpty() ->
        TextosDeVenta.abrirConArticulos(state.articulosSeleccionados.size)
    else -> TextosDeGarantias.GUARDAR_FOLIO
}

/** Qué mueble es: de un cliente o de la tienda, cada uno con su aclaración. */
@Composable
private fun Origen(origen: OrigenDeFolio, onOrigen: (OrigenDeFolio) -> Unit) {
    MspCard {
        Column(
            modifier = Modifier.padding(
                horizontal = MspTheme.spacing.xs,
                vertical = MspTheme.spacing.xs
            )
        ) {
            OpcionDeOrigen(
                titulo = TextosDeGarantias.MUEBLE_DE_CLIENTE,
                pie = TextosDeGarantias.MUEBLE_DE_CLIENTE_PIE,
                elegida = origen == OrigenDeFolio.CLIENTE,
                onElegir = { onOrigen(OrigenDeFolio.CLIENTE) }
            )
            HorizontalDivider(color = MspTheme.colors.outline)
            OpcionDeOrigen(
                titulo = TextosDeGarantias.MUEBLE_DE_TIENDA,
                pie = TextosDeGarantias.MUEBLE_DE_TIENDA_PIE,
                elegida = origen == OrigenDeFolio.PISO,
                onElegir = { onOrigen(OrigenDeFolio.PISO) }
            )
        }
    }
}

@Composable
private fun OpcionDeOrigen(titulo: String, pie: String, elegida: Boolean, onElegir: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = ALTO_DE_FILA)
            .clickable(onClick = onElegir),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MspTheme.spacing.sm)
    ) {
        RadioButton(selected = elegida, onClick = onElegir)
        Column(modifier = Modifier.weight(1f)) {
            Text(text = titulo, style = MspTheme.type.cardTitle, color = MspTheme.colors.onSurface)
            Text(text = pie, style = MspTheme.type.caption, color = MspTheme.colors.onSurfaceMuted)
        }
    }
}

/**
 * La captura desde el detalle de una venta: el cliente y la venta ya se
 * conocen, así que sólo se pide el artículo y la falla. Con la lista del
 * servidor que nombra la venta se eligen sus artículos; sin ella (sin señal, o
 * la venta no sale) el artículo se escribe a mano.
 */
@Composable
private fun FlujoDeVenta(state: AbrirFolioUiState, acciones: AccionesDeCliente) {
    Column(verticalArrangement = Arrangement.spacedBy(MspTheme.spacing.md)) {
        EncabezadoDeLaVenta(
            nombre = state.nombreDelCliente,
            folio = state.ventaFolioLocal.orEmpty(),
            fecha = state.ventaFecha
        )
        val cliente = state.ventasDelCliente
        val venta = cliente?.ventas?.firstOrNull { it.folio.trim() == state.ventaFolioLocal }
        val abierta = venta?.garantiaAbierta
        when {
            state.cargandoVentas -> AvisoDeGarantia(texto = TextosDeGarantias.CARGANDO_ARTICULOS)
            abierta != null -> {
                AvisoDeGarantia(
                    texto = "${TextosDeGarantias.VENTA_CON_GARANTIA_ABIERTA} ${abierta.folio}",
                    esError = true
                )
                FolioAbiertoDeVenta(garantia = abierta, onVerFolio = acciones.onVerFolio)
            }
            cliente != null && state.ventaElegida != null ->
                ArticulosDeLaVenta(state = state, cliente = cliente, acciones = acciones)
            state.capturaLibre -> CapturaLibre(
                state = state,
                cliente = cliente,
                acciones = acciones
            )
            state.falloDeVentas != null ->
                AvisoDeGarantia(
                    texto = TextosDeGarantias.textoDe(state.falloDeVentas),
                    esError = true
                )
        }
    }
}

/** Cliente y venta de la que se abre la garantía; sólo se leen. */
@Composable
private fun EncabezadoDeLaVenta(nombre: String, folio: String, fecha: String?) {
    MspCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = MspTheme.spacing.md, vertical = MspTheme.spacing.sm),
            verticalArrangement = Arrangement.spacedBy(MspTheme.spacing.xs)
        ) {
            if (nombre.isNotBlank()) {
                Text(
                    text = nombre,
                    style = MspTheme.type.cardTitle,
                    color = MspTheme.colors.onSurface
                )
            }
            Text(
                text = TextosDeVenta.lineaDeLaVenta(folio, fecha),
                style = MspTheme.type.caption,
                color = MspTheme.colors.onSurfaceMuted
            )
        }
    }
}

@Composable
private fun FlujoDeCliente(state: AbrirFolioUiState, acciones: AccionesDeCliente) {
    Column(verticalArrangement = Arrangement.spacedBy(MspTheme.spacing.md)) {
        EtiquetaDeSeccion(texto = TextosDeGarantias.SECCION_CLIENTE)
        val elegido = state.clienteElegido
        if (elegido != null) {
            TarjetaClienteElegido(
                nombre = state.ventasDelCliente?.nombre?.ifBlank { null } ?: elegido.nombre,
                lugar = state.ventasDelCliente?.let(::lugarDelCliente).orEmpty(),
                onCambiar = acciones.onCambiarCliente
            )
        } else {
            BusquedaDeCliente(state = state, acciones = acciones)
            return@Column
        }

        val ventas = state.ventasDelCliente
        when {
            state.cargandoVentas -> AvisoDeGarantia(texto = TextosDeGarantias.CARGANDO_VENTAS)
            // En captura libre el fallo no es un error: se avisa que la
            // vigencia la revisa la oficina y el folio se abre igual.
            state.falloDeVentas != null && !state.capturaLibre -> FalloAlLeerVentas(
                texto = TextosDeGarantias.textoDe(state.falloDeVentas),
                onRecargar = acciones.onRecargarVentas
            )
            ventas != null && ventas.ventas.isEmpty() ->
                AvisoDeGarantia(texto = TextosDeGarantias.SIN_VENTAS)
            ventas != null -> VentasYArticulos(state = state, cliente = ventas, acciones = acciones)
        }
        if (!state.cargandoVentas) {
            OpcionesSinLista(state = state, acciones = acciones)
            if (state.capturaLibre) {
                CapturaLibre(
                    state = state,
                    cliente = ventas,
                    acciones = acciones
                )
            }
        }
    }
}

/**
 * Las salidas cuando la venta no está en la lista del servidor: la venta del
 * detalle (sólo si la lista no la nombra) y "Sin venta", que abre el folio y
 * se vincula después.
 */
@Composable
private fun OpcionesSinLista(state: AbrirFolioUiState, acciones: AccionesDeCliente) {
    val libreConVenta = state.capturaLibre && !state.sinVenta
    MspCard {
        Column(
            modifier = Modifier.padding(
                horizontal = MspTheme.spacing.xs,
                vertical = MspTheme.spacing.xs
            )
        ) {
            if (state.ofreceLaVentaLocal) {
                OpcionDeVenta(
                    texto = "${TextosDeGarantias.VENTA_CAPTURADA} ${state.ventaFolioLocal}",
                    elegida = libreConVenta,
                    onElegir = acciones.onElegirLaVentaLocal
                )
                HorizontalDivider(color = MspTheme.colors.outline)
            }
            OpcionDeVenta(
                texto = TextosDeGarantias.SIN_VENTA,
                elegida = state.sinVenta,
                onElegir = acciones.onSinVenta
            )
        }
    }
}

@Composable
private fun OpcionDeVenta(texto: String, elegida: Boolean, onElegir: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = ALTO_DE_FILA)
            .clickable(onClick = onElegir),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MspTheme.spacing.sm)
    ) {
        RadioButton(selected = elegida, onClick = onElegir)
        Text(text = texto, style = MspTheme.type.cardTitle, color = MspTheme.colors.onSurface)
    }
}

/** Artículo escrito a mano, calle si falta y la falla, sin la lista del servidor. */
@Composable
private fun CapturaLibre(
    state: AbrirFolioUiState,
    cliente: ClienteConVentas?,
    acciones: AccionesDeCliente
) {
    if (state.vigenciaEnOficina) {
        AvisoDeGarantia(
            texto = if (state.falloDeVentas == FalloDeVentas.SIN_SENAL) {
                TextosDeGarantias.SIN_SENAL_VIGENCIA
            } else {
                TextosDeGarantias.VIGENCIA_EN_OFICINA
            }
        )
    }
    if (state.falloDeVentas != null && !state.entradaDeVenta) {
        AccionDeTexto(texto = TextosDeGarantias.RECARGAR, onClick = acciones.onRecargarVentas)
    }
    EtiquetaDeSeccion(texto = TextosDeGarantias.ARTICULO_CON_FALLA)
    MspCard {
        Column(verticalArrangement = Arrangement.spacedBy(MspTheme.spacing.sm)) {
            CampoDeGarantia(
                etiqueta = TextosDeGarantias.CLAVE_OPCIONAL,
                valor = state.claveDelArticulo,
                onValor = acciones.onClave
            )
            CampoDeGarantia(
                etiqueta = TextosDeGarantias.DESCRIPCION_CORTA,
                valor = state.descripcionDelArticulo,
                onValor = acciones.onDescripcionDelArticulo
            )
        }
    }
    if (cliente?.requiereCalle == true) {
        CampoDeGarantia(
            etiqueta = TextosDeGarantias.CALLE,
            valor = state.calle,
            onValor = acciones.onCalle
        )
    }
    EtiquetaDeSeccion(texto = tituloDeLaFalla(state))
    CampoDeGarantia(
        etiqueta = TextosDeGarantias.DESCRIPCION_DEL_FOLIO_MARCADOR,
        valor = state.descripcion,
        onValor = acciones.onDescripcion,
        lineas = 3
    )
}

private fun tituloDeLaFalla(state: AbrirFolioUiState): String = if (state.entradaDeVenta) {
    TextosDeGarantias.DESCRIPCION_DEL_FOLIO
} else {
    TextosDeGarantias.SECCION_QUE_PASO
}

@Composable
private fun VentasYArticulos(
    state: AbrirFolioUiState,
    cliente: ClienteConVentas,
    acciones: AccionesDeCliente
) {
    EtiquetaDeSeccion(texto = TextosDeGarantias.SECCION_VENTA)
    state.garantiaAbiertaAlGuardar?.let {
        AvisoDeGarantia(
            texto = "${TextosDeGarantias.VENTA_CON_GARANTIA_ABIERTA} ${it.folio}",
            esError = true
        )
    }
    SeccionDeVentas(
        ventas = cliente.ventas,
        ventaElegidaId = state.ventaElegidaId,
        onVenta = acciones.onVenta,
        onVerFolio = acciones.onVerFolio
    )
    ArticulosDeLaVenta(state = state, cliente = cliente, acciones = acciones)
}

/** Los artículos de la venta elegida, su vigencia, la calle si falta y la falla. */
@Composable
private fun ArticulosDeLaVenta(
    state: AbrirFolioUiState,
    cliente: ClienteConVentas,
    acciones: AccionesDeCliente
) {
    val venta = state.ventaElegida ?: return
    EtiquetaDeSeccion(
        texto = if (state.entradaDeVenta) {
            TextosDeGarantias.ARTICULOS_CON_FALLA
        } else {
            TextosDeGarantias.SECCION_ARTICULOS_FALLA
        }
    )
    SeccionDeArticulosDeVenta(
        articulos = venta.articulos,
        seleccionados = state.articulosSeleccionados,
        onAlternar = acciones.onAlternarArticulo
    )
    Vigencia(venta = venta)

    if (cliente.requiereCalle) {
        CampoDeGarantia(
            etiqueta = TextosDeGarantias.CALLE,
            valor = state.calle,
            onValor = acciones.onCalle
        )
    }

    EtiquetaDeSeccion(texto = tituloDeLaFalla(state))
    CampoDeGarantia(
        etiqueta = TextosDeGarantias.DESCRIPCION_DEL_FOLIO_MARCADOR,
        valor = state.descripcion,
        onValor = acciones.onDescripcion,
        lineas = 3
    )
}

@Composable
private fun BusquedaDeCliente(state: AbrirFolioUiState, acciones: AccionesDeCliente) {
    CampoDeGarantia(
        etiqueta = TextosDeGarantias.BUSCAR_CLIENTE,
        valor = state.busquedaDeCliente,
        onValor = acciones.onBusqueda
    )
    when {
        state.clientes.isNotEmpty() -> state.clientes.forEach { cliente ->
            CoincidenciaDeCliente(cliente = cliente, onCliente = acciones.onCliente)
        }
        state.busquedaDeCliente.isNotBlank() -> Text(
            text = TextosDeGarantias.SIN_CLIENTES,
            style = MspTheme.type.caption,
            color = MspTheme.colors.onSurfaceMuted
        )
    }
}

@Composable
private fun FalloAlLeerVentas(texto: String, onRecargar: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(MspTheme.spacing.xs)) {
        AvisoDeGarantia(texto = texto, esError = true)
        AccionDeTexto(texto = TextosDeGarantias.RECARGAR, onClick = onRecargar)
    }
}

/** Vigente en verde; vencida en ámbar y sin bloquear: abrir fuera de vigencia se permite. */
@Composable
private fun Vigencia(venta: VentaDeGarantia) {
    val hasta = venta.vigenciaHasta ?: return
    Text(
        text = if (venta.garantiaVigente) {
            "${TextosDeGarantias.VIGENTE_HASTA} ${FechasDeGarantia.corta(hasta)}"
        } else {
            "${TextosDeGarantias.VENCIDA_EL} ${FechasDeGarantia.corta(hasta)}"
        },
        style = MspTheme.type.caption,
        color = if (venta.garantiaVigente) {
            MspTheme.colors.statusPaid
        } else {
            MspTheme.colors.statusPartial
        }
    )
}

@Composable
private fun FlujoDePiso(
    state: AbrirFolioUiState,
    onClave: (String) -> Unit,
    onDescripcionDelArticulo: (String) -> Unit,
    onDescripcion: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(MspTheme.spacing.md)) {
        EtiquetaDeSeccion(texto = TextosDeGarantias.ARTICULO_DE_PISO)
        MspCard {
            Column(verticalArrangement = Arrangement.spacedBy(MspTheme.spacing.sm)) {
                CampoDeGarantia(
                    etiqueta = TextosDeGarantias.CLAVE_CORTA,
                    valor = state.claveDelArticulo,
                    onValor = onClave
                )
                CampoDeGarantia(
                    etiqueta = TextosDeGarantias.DESCRIPCION_CORTA,
                    valor = state.descripcionDelArticulo,
                    onValor = onDescripcionDelArticulo
                )
            }
        }
        EtiquetaDeSeccion(texto = TextosDeGarantias.DESCRIPCION_DEL_FOLIO)
        CampoDeGarantia(
            etiqueta = TextosDeGarantias.DESCRIPCION_DEL_FOLIO_MARCADOR,
            valor = state.descripcion,
            onValor = onDescripcion,
            lineas = 3
        )
    }
}

/** Colonia y ciudad, como las manda el servidor; sin rotular el lugar. */
private fun lugarDelCliente(cliente: ClienteConVentas): String =
    listOf(cliente.domicilio.colonia, cliente.domicilio.ciudad)
        .filter { it.isNotBlank() }
        .joinToString(", ")

@Composable
private fun TarjetaClienteElegido(nombre: String, lugar: String, onCambiar: () -> Unit) {
    MspCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = MspTheme.spacing.md, end = MspTheme.spacing.xs)
                .padding(vertical = MspTheme.spacing.sm),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(MspTheme.spacing.xs)
            ) {
                Text(
                    text = nombre,
                    style = MspTheme.type.cardTitle,
                    color = MspTheme.colors.onSurface
                )
                if (lugar.isNotBlank()) {
                    Text(
                        text = lugar,
                        style = MspTheme.type.caption,
                        color = MspTheme.colors.onSurfaceMuted
                    )
                }
            }
            AccionDeTexto(texto = TextosDeGarantias.CAMBIAR, onClick = onCambiar)
        }
    }
}

@Composable
private fun SeccionDeVentas(
    ventas: List<VentaDeGarantia>,
    ventaElegidaId: Int?,
    onVenta: (Int) -> Unit,
    onVerFolio: (String) -> Unit
) {
    MspCard {
        Column(
            modifier = Modifier.padding(
                horizontal = MspTheme.spacing.xs,
                vertical = MspTheme.spacing.xs
            ),
            verticalArrangement = Arrangement.spacedBy(MspTheme.spacing.xs)
        ) {
            ventas.forEachIndexed { indice, venta ->
                if (indice > 0) HorizontalDivider(color = MspTheme.colors.outline)
                FilaDeVenta(
                    venta = venta,
                    elegida = venta.ventaId == ventaElegidaId,
                    onVenta = onVenta,
                    onVerFolio = onVerFolio
                )
            }
        }
    }
}

@Composable
private fun FilaDeVenta(
    venta: VentaDeGarantia,
    elegida: Boolean,
    onVenta: (Int) -> Unit,
    onVerFolio: (String) -> Unit
) {
    val abierta = venta.garantiaAbierta
    Column(verticalArrangement = Arrangement.spacedBy(MspTheme.spacing.xs)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = ALTO_DE_FILA)
                .clickable(enabled = abierta == null) { onVenta(venta.ventaId) },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MspTheme.spacing.sm)
        ) {
            RadioButton(
                selected = elegida,
                onClick = { onVenta(venta.ventaId) },
                enabled = abierta == null
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = TextosDeVenta.tituloDeVenta(venta.fecha, venta.folio),
                    style = MspTheme.type.cardTitle,
                    color = MspTheme.colors.onSurface
                )
                Text(
                    text = TextosDeVenta.pieDeVenta(venta.folio, venta.articulos.size),
                    style = MspTheme.type.caption,
                    color = MspTheme.colors.onSurfaceMuted
                )
            }
            if (venta.estadoDeCuenta.etiqueta.isNotBlank()) {
                MspStatusChip(
                    status = if (venta.estadoDeCuenta.liquidada) {
                        ChipStatus.Paid
                    } else {
                        ChipStatus.Partial
                    },
                    text = venta.estadoDeCuenta.etiqueta
                )
            }
        }
        if (abierta != null) {
            FolioAbiertoDeVenta(
                garantia = abierta,
                onVerFolio = onVerFolio,
                modifier = Modifier.padding(
                    start = MspTheme.spacing.sm,
                    bottom = MspTheme.spacing.xs
                )
            )
        }
    }
}

@Composable
private fun SeccionDeArticulosDeVenta(
    articulos: List<ArticuloDeVenta>,
    seleccionados: Set<Int>,
    onAlternar: (Int) -> Unit
) {
    MspCard {
        Column(
            modifier = Modifier.padding(
                horizontal = MspTheme.spacing.xs,
                vertical = MspTheme.spacing.xs
            ),
            verticalArrangement = Arrangement.spacedBy(MspTheme.spacing.xs)
        ) {
            articulos.forEachIndexed { indice, articulo ->
                if (indice > 0) HorizontalDivider(color = MspTheme.colors.outline)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = ALTO_DE_FILA)
                        .clickable { onAlternar(articulo.articuloId) },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(MspTheme.spacing.sm)
                ) {
                    Checkbox(
                        checked = articulo.articuloId in seleccionados,
                        onCheckedChange = { onAlternar(articulo.articuloId) }
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = articulo.nombre,
                            style = MspTheme.type.cardTitle,
                            color = MspTheme.colors.onSurface
                        )
                        articulo.clave?.let {
                            Text(
                                text = it,
                                style = MspTheme.type.caption,
                                color = MspTheme.colors.onSurfaceMuted
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CoincidenciaDeCliente(
    cliente: ClienteDeGarantia,
    onCliente: (ClienteDeGarantia) -> Unit
) {
    MspCard(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = ALTO_DE_FILA),
        onClick = { onCliente(cliente) }
    ) {
        Text(
            text = cliente.nombre,
            modifier = Modifier.padding(MspTheme.spacing.md),
            style = MspTheme.type.listTitle,
            color = MspTheme.colors.onSurface
        )
    }
}
