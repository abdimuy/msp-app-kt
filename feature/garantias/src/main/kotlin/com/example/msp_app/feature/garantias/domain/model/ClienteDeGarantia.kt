package com.example.msp_app.feature.garantias.domain.model

/** Un artículo perteneciente a una venta del cliente. */
data class ArticuloDeVenta(
    val clave: String,
    val descripcion: String,
    val articuloId: Int? = null
)

/** Una venta del cliente mostrada al abrir un folio desde venta. */
data class VentaDeGarantia(
    val ventaId: Int,
    val folio: String,
    val fecha: String,
    val total: Double,
    val estadoDeCuenta: EstadoDeCuenta,
    val articulos: List<ArticuloDeVenta> = emptyList()
)

/**
 * El cliente del padrón con lo que un folio de origen [OrigenDeFolio.CLIENTE]
 * necesita para su `POST /v2/garantias`.
 */
data class ClienteDeGarantia(
    val clienteId: Int,
    val nombre: String,
    val ventaId: Int?,
    val estadoDeCuenta: EstadoDeCuenta,
    val calle: String,
    val ciudad: String,
    val ventas: List<VentaDeGarantia> = emptyList()
) {
    /** Sin venta no hay `venta_id` que mandar y el servidor responde 422. */
    val sePuedeUsar: Boolean
        get() = ventaId != null || ventas.isNotEmpty()
}
