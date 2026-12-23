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
import com.example.msp_app.core.designsystem.component.ChipStatus
import com.example.msp_app.core.designsystem.component.MspStatusChip
import com.example.msp_app.core.designsystem.theme.MspTheme
import com.example.msp_app.feature.garantias.ui.EntradaDeGarantiaDeVenta
import com.example.msp_app.feature.garantias.ui.GarantiaDeLaVentaViewModel
import com.example.msp_app.feature.garantias.ui.TextosDeGarantias

/**
 * "Abrir garantía" o "Ver garantía" en el detalle de una venta del teléfono
 * (la pantalla nueva de `:feature:pagos`, no la de ventas locales).
 *
 * Vive acá para que `:feature:pagos` no conozca garantías: `:app` la coloca en
 * la ranura que el detalle le deja y navega con lo que recibe. Funciona sin
 * señal ([GarantiaDeLaVentaViewModel]).
 *
 * Provee su propio [MspTheme] por la misma razón que la sección de la ficha.
 */
@Composable
fun EntradaDeGarantiaDeVenta(
    clienteId: Int,
    ventaFolio: String,
    onAbrirGarantia: (clienteId: Int, ventaFolio: String) -> Unit,
    onVerGarantia: (referencia: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val viewModel: GarantiaDeLaVentaViewModel =
        hiltViewModel(key = "garantia-de-la-venta-$clienteId-$ventaFolio")
    LaunchedEffect(clienteId, ventaFolio) { viewModel.cargar(clienteId, ventaFolio) }
    val entrada by viewModel.state.collectAsStateWithLifecycle()
    MspTheme {
        EntradaDeGarantiaDeVentaContenido(
            entrada = entrada,
            onAbrir = { onAbrirGarantia(clienteId, ventaFolio) },
            onVer = onVerGarantia,
            modifier = modifier
        )
    }
}

/** La entrada sin ViewModel, para las capturas. */
@Composable
fun EntradaDeGarantiaDeVentaContenido(
    entrada: EntradaDeGarantiaDeVenta,
    onAbrir: () -> Unit,
    onVer: (referencia: String) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = if (entrada is EntradaDeGarantiaDeVenta.Ver) {
            Arrangement.SpaceBetween
        } else {
            Arrangement.End
        },
        verticalAlignment = Alignment.CenterVertically
    ) {
        when (entrada) {
            EntradaDeGarantiaDeVenta.Abrir ->
                AccionDeTexto(texto = TextosDeGarantias.ABRIR_GARANTIA, onClick = onAbrir)
            is EntradaDeGarantiaDeVenta.Ver -> {
                MspStatusChip(
                    status = ChipStatus.Promise,
                    text = entrada.folioLegible?.let { "${TextosDeGarantias.GARANTIA} $it" }
                        ?: TextosDeGarantias.GARANTIA_ABIERTA
                )
                AccionDeTexto(
                    texto = TextosDeGarantias.VER_GARANTIA,
                    onClick = { onVer(entrada.referencia) }
                )
            }
        }
    }
}
