package com.example.msp_app.feature.garantias.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.msp_app.feature.garantias.ui.EntradaDeGarantiaDeVenta
import com.example.msp_app.feature.garantias.ui.GarantiaDeLaVentaViewModel
import com.example.msp_app.feature.garantias.ui.GarantiasDelCliente
import com.example.msp_app.feature.garantias.ui.GarantiasDelClienteViewModel

/**
 * Lo que el dock del detalle de una venta del teléfono dice de su garantía:
 * "Nueva garantía", "Garantía · por enviar" o "Garantía G-123 · abierta".
 *
 * Vive acá para que `:feature:pagos` no conozca garantías: `:app` llama esta
 * función y le pasa el resultado al dock. Funciona sin señal
 * ([GarantiaDeLaVentaViewModel]): un folio local que todavía no salió manda.
 */
@Composable
fun estadoDeLaGarantiaDeLaVenta(clienteId: Int, ventaFolio: String): EntradaDeGarantiaDeVenta {
    val viewModel: GarantiaDeLaVentaViewModel =
        hiltViewModel(key = "garantia-de-la-venta-$clienteId-$ventaFolio")
    // Cada vez que la pantalla vuelve a primer plano se relee: el escritorio pudo cerrarla.
    LifecycleResumeEffect(clienteId, ventaFolio) {
        viewModel.cargar(clienteId, ventaFolio, releer = true)
        onPauseOrDispose { }
    }
    val entrada by viewModel.state.collectAsStateWithLifecycle()
    return entrada
}

/**
 * Cuántas garantías abiertas tiene el cliente, para el renglón "Garantía" del
 * menú de su detalle. Se vuelve a contar cada vez que el detalle reaparece.
 */
@Composable
fun garantiasDelCliente(clienteId: Int): GarantiasDelCliente {
    val viewModel: GarantiasDelClienteViewModel =
        hiltViewModel(key = "garantias-del-cliente-$clienteId")
    LifecycleResumeEffect(clienteId) {
        viewModel.cargar(clienteId)
        onPauseOrDispose { }
    }
    val estado by viewModel.state.collectAsStateWithLifecycle()
    return estado
}
