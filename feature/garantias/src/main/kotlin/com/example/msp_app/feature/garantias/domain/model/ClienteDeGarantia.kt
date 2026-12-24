package com.example.msp_app.feature.garantias.domain.model

import java.time.Instant
import java.time.LocalDate

/**
 * Un cliente del padrón que el teléfono ya sincronizó, tal como lo encuentra
 * la búsqueda por nombre de "abrir folio".
 *
 * Sólo lleva lo necesario para elegirlo. Las ventas, la vigencia, el estado de
 * cuenta y el domicilio **no** se calculan en el teléfono: llegan de
 * `GET /v2/garantias/clientes/{cliente_id}/ventas` ([ClienteConVentas]).
 */
data class ClienteDeGarantia(
    val clienteId: Int,
    val nombre: String
)

/**
 * El estado de cuenta de una venta tal como lo publica el servidor.
 *
 * [codigo] es `liquidada` o `saldo_pendiente`; [etiqueta] es el texto que se
 * pinta. El teléfono no lo deduce del saldo: los montos ni siquiera viajan.
 */
data class EstadoDeCuentaDeVenta(
    val codigo: String,
    val etiqueta: String
) {
    /** Sólo decide el color del chip; el texto es [etiqueta]. */
    val liquidada: Boolean
        get() = codigo == CODIGO_LIQUIDADA

    companion object {
        const val CODIGO_LIQUIDADA: String = "liquidada"
    }
}

/**
 * Un artículo vendido en la venta.
 *
 * [articuloId] es el id de Microsip y es la llave para elegirlo: la [clave] no
 * siempre viene (el servidor la omite si el artículo no la tiene).
 */
data class ArticuloDeVenta(
    val articuloId: Int,
    val clave: String?,
    val nombre: String,
    val unidades: String
)

/**
 * El folio de garantía que la venta ya tiene abierto (ni cerrado ni cancelado).
 *
 * [banda] es lo que el servidor decidió pintar de él en el detalle de venta y
 * de cliente (contrato, "Banda de garantía"); `null` cuando el servidor no la
 * mandó (versión anterior del API).
 */
data class GarantiaAbierta(
    val id: String,
    val folio: String,
    val banda: BandaDelServidor? = null
)

/** El color de la banda, tal como lo manda el servidor (`tono`). */
enum class TonoDeGarantia(val wireValue: String) {
    EN_CURSO("en_curso"),
    TE_TOCA("te_toca"),
    LISTA("lista"),
    ATENCION("atencion");

    companion object {
        /** Un `tono` desconocido o ausente se pinta como [EN_CURSO]: nunca tumba la lectura. */
        fun deWire(valor: String?): TonoDeGarantia =
            entries.firstOrNull { it.wireValue == valor?.trim() } ?: EN_CURSO
    }
}

/**
 * La banda de una garantía abierta: paso, etiqueta, color y lo que le toca al
 * cobrador. **Todo lo decide el servidor**; el teléfono sólo la pinta.
 *
 * [estado] es el grupo de la lista de garantías (`por_recolectar`,
 * `en_oficina`, `por_entregar`, `terminado`). [teToca] vacío significa que al
 * cobrador no le toca nada.
 */
data class BandaDelServidor(
    val estado: String,
    val paso: Int,
    val pasosTotal: Int,
    val etiqueta: String,
    val desde: Instant?,
    val diasEnFase: Int,
    val detenido: Boolean,
    val tono: TonoDeGarantia,
    val teToca: String
)

/**
 * Una venta del cliente para abrir un folio desde ella.
 *
 * [vigenciaHasta] y [garantiaVigente] los calcula el servidor (fecha de la
 * venta + 12 meses). Abrir fuera de vigencia no se bloquea; la pantalla sólo
 * lo muestra. Con [garantiaAbierta] la venta no admite otro folio: se ofrece
 * "Ver folio" en su lugar.
 */
data class VentaDeGarantia(
    val ventaId: Int,
    val folio: String,
    val fecha: LocalDate?,
    val estadoDeCuenta: EstadoDeCuentaDeVenta,
    val vigenciaHasta: LocalDate?,
    val garantiaVigente: Boolean,
    val articulos: List<ArticuloDeVenta>,
    val garantiaAbierta: GarantiaAbierta? = null
)

/**
 * La respuesta de `GET /v2/garantias/clientes/{cliente_id}/ventas`: el cliente
 * con su domicilio principal en Microsip y sus 20 ventas más recientes.
 *
 * Un domicilio sin [DomicilioDeGarantia.calle] es el único caso en que el
 * teléfono manda la calle al abrir ([requiereCalle]); todo lo demás lo toma el
 * servidor de la venta.
 */
data class ClienteConVentas(
    val clienteId: Int,
    val nombre: String,
    val domicilio: DomicilioDeGarantia,
    val ventas: List<VentaDeGarantia>,
    /** Folios de cliente abiertos que todavía no tienen venta (`garantias_por_vincular`). */
    val porVincular: List<GarantiaAbierta> = emptyList()
) {
    val requiereCalle: Boolean
        get() = domicilio.calle.isBlank()
}

/**
 * La última lectura de las ventas del cliente que el teléfono guardó, y
 * cuándo se leyó: lo que se pinta sin señal.
 */
data class LecturaGuardada(
    val cliente: ClienteConVentas,
    val leidaEn: Instant
)
