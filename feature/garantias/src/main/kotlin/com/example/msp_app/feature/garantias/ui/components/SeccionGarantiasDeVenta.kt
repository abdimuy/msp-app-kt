package com.example.msp_app.feature.garantias.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.msp_app.core.designsystem.theme.MspTheme
import com.example.msp_app.feature.garantias.ui.GarantiaDeVenta
import com.example.msp_app.feature.garantias.ui.GarantiasDeVentasViewModel
import com.example.msp_app.feature.garantias.ui.TextosDeGarantias

/**
 * "Garantía" o "Garantía GA-… · Ver folio" en una venta de la ficha del
 * cliente (`app-desdecliente.png`).
 *
 * Vive en `:feature:garantias` para que `:app` no tenga lógica de garantías:
 * la ficha sólo coloca esto con el cliente y el folio de la venta, y navega con
 * lo que recibe. Lee `GET /v2/garantias/clientes/{cliente_id}/ventas` una vez
 * por cliente ([GarantiasDeVentasViewModel]); mientras no hay respuesta, o si
 * la venta no está entre las que publica el servidor, no pinta nada.
 *
 * Provee su propio [MspTheme]: la ficha de `:app` monta `MspappTheme`, y leer
 * tokens Msp sin envolverlos revienta.
 */
@Composable
fun SeccionGarantiasDeVenta(
    clienteId: Int,
    folio: String,
    onAbrirGarantia: (clienteId: Int, ventaId: Int) -> Unit,
    onVerFolio: (folioId: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val viewModel: GarantiasDeVentasViewModel =
        hiltViewModel(key = "garantias-de-ventas-$clienteId")
    LaunchedEffect(clienteId) { viewModel.cargar(clienteId) }
    val cliente by viewModel.cliente.collectAsStateWithLifecycle()
    MspTheme {
        SeccionGarantiasDeVentaContenido(
            garantia = GarantiasDeVentasViewModel.garantiaDe(cliente, folio),
            onAbrirGarantia = onAbrirGarantia,
            onVerFolio = onVerFolio,
            modifier = modifier
        )
    }
}

/** La sección sin ViewModel, para las capturas. */
@Composable
fun SeccionGarantiasDeVentaContenido(
    garantia: GarantiaDeVenta,
    onAbrirGarantia: (clienteId: Int, ventaId: Int) -> Unit,
    onVerFolio: (folioId: String) -> Unit,
    modifier: Modifier = Modifier
) {
    when (garantia) {
        GarantiaDeVenta.SinDato -> Unit
        is GarantiaDeVenta.ConFolio -> FolioAbiertoDeVenta(
            garantia = garantia.garantia,
            onVerFolio = onVerFolio,
            modifier = modifier
        )
        is GarantiaDeVenta.Abrible -> Row(
            modifier = modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            AccionDeTexto(
                texto = TextosDeGarantias.GARANTIA,
                onClick = { onAbrirGarantia(garantia.clienteId, garantia.ventaId) }
            )
        }
    }
}
