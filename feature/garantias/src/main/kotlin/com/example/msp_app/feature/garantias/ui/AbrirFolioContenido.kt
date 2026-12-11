@file:Suppress("TooManyFunctions") // una pieza por bloque del formulario.

package com.example.msp_app.feature.garantias.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.msp_app.core.designsystem.component.ChipStatus
import com.example.msp_app.core.designsystem.component.MspCard
import com.example.msp_app.core.designsystem.component.MspPrimaryFieldButton
import com.example.msp_app.core.designsystem.component.MspStatusChip
import com.example.msp_app.core.designsystem.component.PrimaryFieldButtonVariant
import com.example.msp_app.core.designsystem.theme.MspTheme
import com.example.msp_app.feature.garantias.domain.model.ArticuloDeVenta
import com.example.msp_app.feature.garantias.domain.model.ClienteDeGarantia
import com.example.msp_app.feature.garantias.domain.model.EstadoDeCuenta
import com.example.msp_app.feature.garantias.domain.model.OrigenDeFolio
import com.example.msp_app.feature.garantias.domain.model.VentaDeGarantia
import com.example.msp_app.feature.garantias.ui.components.AvisoDeGarantia
import com.example.msp_app.feature.garantias.ui.components.CampoDeGarantia
import com.example.msp_app.feature.garantias.ui.components.EncabezadoDeGarantia
import com.example.msp_app.feature.garantias.ui.components.EtiquetaDeSeccion

private val ALTO_DE_FILA = 50.dp

/**
 * El contenido de "abrir folio" (`app-abrir.png` y `app-abrir-de-piso.png`):
 * puro, sin ViewModel ni Hilt.
 *
 * Soporta dos modos: **De cliente** (1 · Cliente, 2 · Venta, 3 · Artículos con
 * falla, 4 · ¿Qué le pasó?) y **De piso** (Clave, Descripción, ¿Qué le pasó?).
 */
@Suppress("LongParameterList") // cada callback corresponde a un control del formulario.
@Composable
fun AbrirFolioContenido(
    state: AbrirFolioUiState,
    onOrigen: (OrigenDeFolio) -> Unit,
    onBusqueda: (String) -> Unit,
    onCliente: (ClienteDeGarantia) -> Unit,
    onDomicilio: (CampoDelDomicilio, String) -> Unit,
    onDescripcion: (String) -> Unit,
    onClave: (String) -> Unit,
    onDescripcionDelArticulo: (String) -> Unit,
    onVigencia: (String) -> Unit,
    onGuardar: () -> Unit,
    onAtras: () -> Unit,
    modifier: Modifier = Modifier,
    onCambiarCliente: () -> Unit = {},
    onVenta: (Int) -> Unit = {},
    onAlternarArticulo: (String) -> Unit = {}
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
            Origen(origen = state.origen, onOrigen = onOrigen)
            if (state.origen == OrigenDeFolio.CLIENTE) {
                FlujoDeCliente(
                    state = state,
                    onBusqueda = onBusqueda,
                    onCliente = onCliente,
                    onCambiarCliente = onCambiarCliente,
                    onVenta = onVenta,
                    onAlternarArticulo = onAlternarArticulo,
                    onDomicilio = onDomicilio,
                    onClave = onClave,
                    onDescripcionDelArticulo = onDescripcionDelArticulo,
                    onVigencia = onVigencia,
                    onDescripcion = onDescripcion
                )
            } else {
                FlujoDePiso(
                    state = state,
                    onClave = onClave,
                    onDescripcionDelArticulo = onDescripcionDelArticulo,
                    onDescripcion = onDescripcion
                )
            }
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
        MspPrimaryFieldButton(
            text = textoBotonAbrir(state),
            onClick = onGuardar,
            enabled = !state.guardando,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

private fun textoBotonAbrir(state: AbrirFolioUiState): String {
    if (state.guardando) return TextosDeGarantias.GUARDANDO
    if (state.origen == OrigenDeFolio.CLIENTE && state.articulosSeleccionados.isNotEmpty()) {
        val count = state.articulosSeleccionados.size
        return if (count == 1) {
            "Abrir folio con 1 artículo"
        } else {
            "Abrir folio con $count artículos"
        }
    }
    return TextosDeGarantias.GUARDAR_FOLIO
}

@Composable
private fun Origen(origen: OrigenDeFolio, onOrigen: (OrigenDeFolio) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(MspTheme.spacing.sm)) {
        listOf(OrigenDeFolio.CLIENTE, OrigenDeFolio.PISO).forEach { candidato ->
            MspPrimaryFieldButton(
                text = TextosDeGarantias.textoDe(candidato),
                onClick = { onOrigen(candidato) },
                modifier = Modifier.weight(1f),
                variant = if (candidato == origen) {
                    PrimaryFieldButtonVariant.Primary
                } else {
                    PrimaryFieldButtonVariant.Ghost
                }
            )
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun FlujoDeCliente(
    state: AbrirFolioUiState,
    onBusqueda: (String) -> Unit,
    onCliente: (ClienteDeGarantia) -> Unit,
    onCambiarCliente: () -> Unit,
    onVenta: (Int) -> Unit,
    onAlternarArticulo: (String) -> Unit,
    onDomicilio: (CampoDelDomicilio, String) -> Unit,
    onClave: (String) -> Unit,
    onDescripcionDelArticulo: (String) -> Unit,
    onVigencia: (String) -> Unit,
    onDescripcion: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(MspTheme.spacing.md)) {
        EtiquetaDeSeccion(texto = TextosDeGarantias.SECCION_CLIENTE)
        if (state.clienteElegido != null) {
            TarjetaClienteElegido(
                cliente = state.clienteElegido,
                onCambiar = onCambiarCliente
            )
        } else {
            CampoDeGarantia(
                etiqueta = TextosDeGarantias.BUSCAR_CLIENTE,
                valor = state.busquedaDeCliente,
                onValor = onBusqueda
            )
            when {
                state.clientes.isNotEmpty() -> state.clientes.forEach { cliente ->
                    CoincidenciaDeCliente(cliente = cliente, onCliente = onCliente)
                }
                state.busquedaDeCliente.isNotBlank() -> Text(
                    text = TextosDeGarantias.SIN_CLIENTES,
                    style = MspTheme.type.caption,
                    color = MspTheme.colors.onSurfaceMuted
                )
            }
        }

        val ventas = state.clienteElegido?.ventas.orEmpty()
        if (ventas.isNotEmpty()) {
            EtiquetaDeSeccion(texto = TextosDeGarantias.SECCION_VENTA)
            SeccionDeVentas(
                ventas = ventas,
                ventaElegidaId = state.ventaElegidaId,
                onVenta = onVenta
            )
        }

        val ventaActual = ventas.firstOrNull { it.ventaId == state.ventaElegidaId }
        EtiquetaDeSeccion(texto = TextosDeGarantias.SECCION_ARTICULOS_FALLA)
        if (ventaActual != null && ventaActual.articulos.isNotEmpty()) {
            SeccionDeArticulosDeVenta(
                articulos = ventaActual.articulos,
                seleccionados = state.articulosSeleccionados,
                onAlternar = onAlternarArticulo
            )
        } else {
            CampoDeGarantia(
                etiqueta = TextosDeGarantias.CLAVE_DEL_ARTICULO,
                valor = state.claveDelArticulo,
                onValor = onClave
            )
            CampoDeGarantia(
                etiqueta = TextosDeGarantias.DESCRIPCION_DEL_ARTICULO,
                valor = state.descripcionDelArticulo,
                onValor = onDescripcionDelArticulo
            )
        }

        if (state.vigencia.isNotBlank()) {
            Text(
                text = "Garantía vigente hasta ${state.vigencia}",
                style = MspTheme.type.caption,
                color = MspTheme.colors.statusPaid
            )
        } else {
            CampoDeGarantia(
                etiqueta = TextosDeGarantias.VIGENCIA,
                valor = state.vigencia,
                onValor = onVigencia
            )
        }

        EtiquetaDeSeccion(texto = TextosDeGarantias.SECCION_QUE_PASO)
        CampoDeGarantia(
            etiqueta = TextosDeGarantias.DESCRIPCION_DEL_FOLIO_MARCADOR,
            valor = state.descripcion,
            onValor = onDescripcion,
            lineas = 3
        )

        if (state.clienteElegido != null && ventas.isEmpty()) {
            SeccionDomicilioManual(state = state, onDomicilio = onDomicilio)
        }
    }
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

@Composable
private fun TarjetaClienteElegido(cliente: ClienteDeGarantia, onCambiar: () -> Unit) {
    MspCard {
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
                    text = cliente.nombre,
                    style = MspTheme.type.cardTitle,
                    color = MspTheme.colors.onSurface
                )
                val ubicacionTexto = listOf(cliente.calle, cliente.ciudad)
                    .filter { it.isNotBlank() }
                    .joinToString(", ")
                if (ubicacionTexto.isNotBlank()) {
                    Text(
                        text = ubicacionTexto,
                        style = MspTheme.type.caption,
                        color = MspTheme.colors.onSurfaceMuted
                    )
                }
                if (!cliente.sePuedeUsar) {
                    Text(
                        text = TextosDeGarantias.SIN_VENTA,
                        style = MspTheme.type.caption,
                        color = MspTheme.colors.danger
                    )
                }
            }
            Box(
                modifier = Modifier
                    .heightIn(min = ALTO_DE_FILA)
                    .clip(MspTheme.shapes.chip)
                    .clickable(onClick = onCambiar)
                    .padding(horizontal = MspTheme.spacing.sm),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = TextosDeGarantias.CAMBIAR,
                    style = MspTheme.type.buttonSmall,
                    color = MspTheme.colors.brand
                )
            }
        }
    }
}

@Composable
private fun SeccionDeVentas(
    ventas: List<VentaDeGarantia>,
    ventaElegidaId: Int?,
    onVenta: (Int) -> Unit
) {
    MspCard {
        Column(verticalArrangement = Arrangement.spacedBy(MspTheme.spacing.xs)) {
            ventas.forEach { venta ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = ALTO_DE_FILA)
                        .clickable { onVenta(venta.ventaId) },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(MspTheme.spacing.sm)
                ) {
                    RadioButton(
                        selected = venta.ventaId == ventaElegidaId,
                        onClick = { onVenta(venta.ventaId) }
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Venta ${venta.fecha}",
                            style = MspTheme.type.cardTitle,
                            color = MspTheme.colors.onSurface
                        )
                        Text(
                            text = "Folio ${venta.folio}",
                            style = MspTheme.type.caption,
                            color = MspTheme.colors.onSurfaceMuted
                        )
                    }
                    MspStatusChip(
                        status = if (venta.estadoDeCuenta == EstadoDeCuenta.LIQUIDADA) {
                            ChipStatus.Paid
                        } else {
                            ChipStatus.Pending
                        },
                        text = TextosDeGarantias.textoDe(venta.estadoDeCuenta)
                    )
                }
            }
        }
    }
}

@Composable
private fun SeccionDeArticulosDeVenta(
    articulos: List<ArticuloDeVenta>,
    seleccionados: Set<String>,
    onAlternar: (String) -> Unit
) {
    MspCard {
        Column(verticalArrangement = Arrangement.spacedBy(MspTheme.spacing.xs)) {
            articulos.forEach { articulo ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = ALTO_DE_FILA)
                        .clickable { onAlternar(articulo.clave) },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(MspTheme.spacing.sm)
                ) {
                    Checkbox(
                        checked = articulo.clave in seleccionados,
                        onCheckedChange = { onAlternar(articulo.clave) }
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = articulo.descripcion,
                            style = MspTheme.type.cardTitle,
                            color = MspTheme.colors.onSurface
                        )
                        Text(
                            text = articulo.clave,
                            style = MspTheme.type.caption,
                            color = MspTheme.colors.onSurfaceMuted
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SeccionDomicilioManual(
    state: AbrirFolioUiState,
    onDomicilio: (CampoDelDomicilio, String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(MspTheme.spacing.sm)) {
        EtiquetaDeSeccion(texto = TextosDeGarantias.DOMICILIO)
        CampoDeGarantia(
            etiqueta = TextosDeGarantias.CALLE,
            valor = state.domicilio.calle,
            onValor = { onDomicilio(CampoDelDomicilio.CALLE, it) }
        )
        CampoDeGarantia(
            etiqueta = TextosDeGarantias.NUMERO,
            valor = state.domicilio.numeroExterior,
            onValor = { onDomicilio(CampoDelDomicilio.NUMERO, it) },
            teclado = KeyboardType.Number
        )
        CampoDeGarantia(
            etiqueta = TextosDeGarantias.COLONIA,
            valor = state.domicilio.colonia,
            onValor = { onDomicilio(CampoDelDomicilio.COLONIA, it) }
        )
        CampoDeGarantia(
            etiqueta = TextosDeGarantias.LOCALIDAD,
            valor = state.domicilio.localidad,
            onValor = { onDomicilio(CampoDelDomicilio.LOCALIDAD, it) }
        )
        CampoDeGarantia(
            etiqueta = TextosDeGarantias.CIUDAD,
            valor = state.domicilio.ciudad,
            onValor = { onDomicilio(CampoDelDomicilio.CIUDAD, it) }
        )
        CampoDeGarantia(
            etiqueta = TextosDeGarantias.CODIGO_POSTAL,
            valor = state.domicilio.codigoPostal,
            onValor = { onDomicilio(CampoDelDomicilio.CODIGO_POSTAL, it) },
            teclado = KeyboardType.Number
        )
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
        Column(
            modifier = Modifier.padding(MspTheme.spacing.md),
            verticalArrangement = Arrangement.spacedBy(MspTheme.spacing.xs)
        ) {
            Text(
                text = cliente.nombre,
                style = MspTheme.type.listTitle,
                color = MspTheme.colors.onSurface
            )
            Text(
                text = TextosDeGarantias.textoDe(cliente.estadoDeCuenta),
                style = MspTheme.type.caption,
                color = MspTheme.colors.onSurfaceMuted
            )
            if (!cliente.sePuedeUsar) {
                Text(
                    text = TextosDeGarantias.SIN_VENTA,
                    style = MspTheme.type.caption,
                    color = MspTheme.colors.danger
                )
            }
        }
    }
}
