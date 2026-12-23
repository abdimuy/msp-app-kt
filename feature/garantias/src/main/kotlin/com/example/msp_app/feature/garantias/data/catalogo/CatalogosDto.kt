package com.example.msp_app.feature.garantias.data.catalogo

import com.example.msp_app.feature.garantias.domain.model.AccionDeGarantia
import com.example.msp_app.feature.garantias.domain.model.CatalogoDeGarantias
import com.example.msp_app.feature.garantias.domain.model.EtapaYOrigen
import com.example.msp_app.feature.garantias.domain.model.MotivoNoEntrega
import com.example.msp_app.feature.garantias.domain.model.OrigenDeFolio
import com.google.gson.Gson
import com.google.gson.JsonParseException
import com.google.gson.annotations.SerializedName
import java.time.Instant

/**
 * Las partes de `GET /v2/garantias/catalogos` que la app usa.
 *
 * El servidor manda más listas (rutas, dictámenes, desenlaces, etiquetas de
 * ubicación...); Gson ignora lo que no está declarado aquí. Todo es anulable:
 * una lista ausente se lee como vacía y no tumba la pantalla.
 */
internal data class CatalogosDto(
    @SerializedName("transiciones") val transiciones: List<TransicionDto>? = null,
    @SerializedName("etapas_detalle") val etapasDetalle: List<ValorDto>? = null,
    @SerializedName("motivos_no_entrega") val motivosNoEntrega: List<ValorDto>? = null
)

/** Una fila de `SiguientesPorAvanzar(etapa, origen)` del servidor. */
internal data class TransicionDto(
    @SerializedName("origen") val origen: String? = null,
    @SerializedName("etapa") val etapa: String? = null,
    @SerializedName("siguientes") val siguientes: List<String>? = null
)

/** `{codigo, etiqueta}`: el código viaja en los comandos, la etiqueta se pinta. */
internal data class ValorDto(
    @SerializedName("codigo") val codigo: String? = null,
    @SerializedName("etiqueta") val etiqueta: String? = null
)

/**
 * Traduce el JSON del catálogo al dominio.
 *
 * ## Qué se descarta, y por qué no se rellena
 *
 * - Una transición con un origen que el teléfono no conoce se omite: no hay
 *   [OrigenDeFolio] al que colgarla.
 * - Un destino sin etiqueta en `etapas_detalle` se omite: pintar el código
 *   crudo (`pendiente_recoleccion`) sería texto inventado por el teléfono.
 * - Un motivo sin código o sin etiqueta se omite por la misma razón.
 *
 * Ninguna de las tres pasa con el servidor actual (sus listas salen de las
 * mismas tablas del dominio); es tolerancia, no un respaldo.
 */
internal object TraduccionDeCatalogo {

    private val gson = Gson()

    /** `null` si el texto no es un catálogo legible; nunca un catálogo a medias. */
    fun desde(json: String, actualizadoEn: Instant?): CatalogoDeGarantias? {
        val dto = try {
            gson.fromJson(json, CatalogosDto::class.java)
        } catch (_: JsonParseException) {
            null
        } ?: return null
        return dto.toDomain(actualizadoEn)
    }

    private fun CatalogosDto.toDomain(actualizadoEn: Instant?): CatalogoDeGarantias {
        val etiquetas = etapasDetalle.orEmpty()
            .mapNotNull { valor -> valor.toPar() }
            .toMap()
        val acciones = transiciones.orEmpty()
            .mapNotNull { transicion -> transicion.toEntrada(etiquetas) }
            .toMap()
        val motivos = motivosNoEntrega.orEmpty().mapNotNull { valor ->
            valor.toPar()?.let { (codigo, etiqueta) -> MotivoNoEntrega(codigo, etiqueta) }
        }
        return CatalogoDeGarantias(
            porEtapaYOrigen = acciones,
            motivosNoEntrega = motivos,
            actualizadoEn = actualizadoEn
        )
    }

    private fun ValorDto.toPar(): Pair<String, String>? {
        val c = codigo?.takeIf { it.isNotBlank() } ?: return null
        val e = etiqueta?.takeIf { it.isNotBlank() } ?: return null
        return c to e
    }

    private fun TransicionDto.toEntrada(
        etiquetas: Map<String, String>
    ): Pair<EtapaYOrigen, List<AccionDeGarantia>>? {
        val desde = etapa?.takeIf { it.isNotBlank() } ?: return null
        val deOrigen = OrigenDeFolio.entries.firstOrNull { it.wireValue == origen } ?: return null
        val salidas = siguientes.orEmpty().mapNotNull { destino ->
            etiquetas[destino]?.let { AccionDeGarantia(etapaDestino = destino, etiqueta = it) }
        }
        if (salidas.isEmpty()) return null
        return EtapaYOrigen(desde, deOrigen) to salidas
    }
}
