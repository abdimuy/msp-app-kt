package com.example.msp_app.feature.garantias.data.http

import com.example.msp_app.core.common.time.AppTime
import com.example.msp_app.feature.garantias.domain.model.ArticuloDeVenta
import com.example.msp_app.feature.garantias.domain.model.ClienteConVentas
import com.example.msp_app.feature.garantias.domain.model.DomicilioDeGarantia
import com.example.msp_app.feature.garantias.domain.model.EstadoDeCuentaDeVenta
import com.example.msp_app.feature.garantias.domain.model.GarantiaAbierta
import com.example.msp_app.feature.garantias.domain.model.VentaDeGarantia
import com.google.gson.annotations.SerializedName

/**
 * La respuesta de `GET /v2/garantias/clientes/{cliente_id}/ventas`, con los
 * nombres de campo del contrato (`docs/garantias-contrato-diseno.md`, punto 4).
 *
 * Todos los campos son anulables con default: Gson no respeta los defaults de
 * Kotlin y un campo que el servidor omite (el domicilio sin código postal, el
 * artículo sin clave, la venta sin garantía abierta) llega como `null`.
 */
data class VentasDelClienteDto(
    @SerializedName("cliente") val cliente: ClienteDeVentasDto? = null,
    @SerializedName("ventas") val ventas: List<VentaParaGarantiaDto>? = null
)

data class ClienteDeVentasDto(
    @SerializedName("cliente_id") val clienteId: Int? = null,
    @SerializedName("nombre") val nombre: String? = null,
    @SerializedName("domicilio") val domicilio: DomicilioDeClienteDto? = null
)

data class DomicilioDeClienteDto(
    @SerializedName("calle") val calle: String? = null,
    @SerializedName("numero_exterior") val numeroExterior: String? = null,
    @SerializedName("colonia") val colonia: String? = null,
    @SerializedName("localidad") val localidad: String? = null,
    @SerializedName("ciudad") val ciudad: String? = null,
    @SerializedName("codigo_postal") val codigoPostal: String? = null
)

data class VentaParaGarantiaDto(
    @SerializedName("venta_id") val ventaId: Int? = null,
    @SerializedName("folio") val folio: String? = null,
    @SerializedName("fecha") val fecha: String? = null,
    @SerializedName("estado_cuenta") val estadoCuenta: CodigoEtiquetaDto? = null,
    @SerializedName("vigencia_hasta") val vigenciaHasta: String? = null,
    @SerializedName("garantia_vigente") val garantiaVigente: Boolean? = null,
    @SerializedName("articulos") val articulos: List<ArticuloVendidoDto>? = null,
    @SerializedName("garantia_abierta") val garantiaAbierta: FolioRefDto? = null
)

data class CodigoEtiquetaDto(
    @SerializedName("codigo") val codigo: String? = null,
    @SerializedName("etiqueta") val etiqueta: String? = null
)

data class ArticuloVendidoDto(
    @SerializedName("articulo_id") val articuloId: Int? = null,
    @SerializedName("clave") val clave: String? = null,
    @SerializedName("nombre") val nombre: String? = null,
    @SerializedName("unidades") val unidades: String? = null
)

data class FolioRefDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("folio") val folio: String? = null
)

/**
 * Traduce la respuesta al dominio sin decidir nada: la vigencia, el estado de
 * cuenta y la garantía abierta se copian tal como vienen.
 *
 * Una venta sin `venta_id` o un artículo sin `articulo_id` se descartan: sin
 * esa llave no hay nada que mandar al abrir. Una garantía abierta sin `id` se
 * conserva **como abierta** con id vacío: perderla dejaría abrir un segundo
 * folio que el servidor rechazaría con 409.
 */
fun VentasDelClienteDto.aDominio(clienteIdPedido: Int): ClienteConVentas = ClienteConVentas(
    clienteId = cliente?.clienteId ?: clienteIdPedido,
    nombre = cliente?.nombre.orEmpty(),
    domicilio = cliente?.domicilio.aDominio(),
    ventas = ventas.orEmpty().mapNotNull { it.aDominio() }
)

private fun DomicilioDeClienteDto?.aDominio(): DomicilioDeGarantia = DomicilioDeGarantia(
    calle = this?.calle.orEmpty(),
    numeroExterior = this?.numeroExterior.orEmpty(),
    colonia = this?.colonia.orEmpty(),
    localidad = this?.localidad.orEmpty(),
    ciudad = this?.ciudad.orEmpty(),
    codigoPostal = this?.codigoPostal.orEmpty()
)

private fun VentaParaGarantiaDto.aDominio(): VentaDeGarantia? {
    val id = ventaId ?: return null
    return VentaDeGarantia(
        ventaId = id,
        folio = folio.orEmpty(),
        fecha = AppTime.parseWireDateOrNull(fecha),
        estadoDeCuenta = EstadoDeCuentaDeVenta(
            codigo = estadoCuenta?.codigo.orEmpty(),
            etiqueta = estadoCuenta?.etiqueta.orEmpty()
        ),
        vigenciaHasta = AppTime.parseWireDateOrNull(vigenciaHasta),
        garantiaVigente = garantiaVigente == true,
        articulos = articulos.orEmpty().mapNotNull { it.aDominio() },
        garantiaAbierta = garantiaAbierta?.let {
            GarantiaAbierta(id = it.id.orEmpty(), folio = it.folio.orEmpty())
        }
    )
}

private fun ArticuloVendidoDto.aDominio(): ArticuloDeVenta? {
    val id = articuloId ?: return null
    return ArticuloDeVenta(
        articuloId = id,
        clave = clave?.takeIf { it.isNotBlank() },
        nombre = nombre.orEmpty(),
        unidades = unidades.orEmpty()
    )
}
