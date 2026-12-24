package com.example.msp_app.feature.garantias.data.http

import com.example.msp_app.core.common.time.AppTime
import com.example.msp_app.feature.garantias.domain.model.AperturaDeGarantia
import com.example.msp_app.feature.garantias.domain.model.ArticuloNuevo
import com.example.msp_app.feature.garantias.domain.model.CuerpoDeComando
import com.example.msp_app.feature.garantias.domain.model.FirmaDeConformidad
import com.example.msp_app.feature.garantias.domain.model.Ubicacion
import com.example.msp_app.feature.garantias.domain.port.CuerposDeComandoPort
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.time.Instant
import javax.inject.Inject

/**
 * Arma los cinco cuerpos de la captura con los nombres de campo del API.
 *
 * ## Una sola vez
 *
 * El caso de uso llama a este adaptador **al encolar** y guarda el texto que
 * recibe. La cola no vuelve a pasar por acá: regenerar el cuerpo en un reintento
 * cambiaría la hora (`device_created_at`) o el orden de las llaves y el servidor
 * respondería 409 `warranty_idempotency_key_mismatch` para siempre (D3, mutante
 * A2).
 *
 * ## Lo que no se manda
 *
 * Un folio de [com.example.msp_app.feature.garantias.domain.model.OrigenDeFolio.PISO]
 * no lleva una sola llave de cliente ni de domicilio: el servidor responde 422
 * (`warranty_customer_not_allowed`) si las recibe. Uno de cliente lleva
 * `cliente_id` y `venta_id`, y `calle` sólo cuando Microsip no la tiene. El
 * adaptador escribe cada campo opcional **sólo** cuando tiene valor.
 *
 * Las coordenadas del cobrador no se mueven: la apertura no las manda nunca
 * (D5) y el avance sólo las manda si la captura las tiene.
 */
internal class CuerposDeCapturaAdapter @Inject constructor() : CuerposDeComandoPort {

    override fun apertura(apertura: AperturaDeGarantia, deviceCreatedAt: Instant): CuerpoDeComando {
        val cuerpo = JsonObject().apply {
            addProperty("device_created_at", AppTime.toWireFormat(deviceCreatedAt))
            addProperty("origen", apertura.origen.wireValue)
            addProperty("description", apertura.descripcion)
            apertura.clienteId?.let { addProperty("cliente_id", it) }
            apertura.ventaId?.let { addProperty("venta_id", it) }
            // Exactamente uno de `venta_id`, `venta_folio` o ninguno: con los
            // dos el servidor responde 422. El folio lo resuelve el servidor y,
            // si no lo encuentra, abre el folio "por vincular".
            apertura.ventaFolioParaEnviar?.let { addProperty("venta_folio", it) }
            // Dónde estaba el cobrador al abrir (va al evento del folio; nunca es
            // el domicilio del cliente, D5).
            apertura.ubicacion?.let {
                addProperty("gps_lat", it.latitud)
                addProperty("gps_lon", it.longitud)
            }
            // El servidor toma de la venta el estado de cuenta, la vigencia y
            // el domicilio, e ignora esos campos si llegan. La calle es la
            // única excepción: viaja sólo si Microsip no la tiene.
            if (apertura.requiereCalle && !apertura.calle.isNullOrBlank()) {
                addProperty("calle", apertura.calle.trim())
            }
        }
        return CuerpoDeComando(cuerpo.toString(), CuerpoDeGarantia.TIPO_JSON)
    }

    override fun articulo(
        articulo: ArticuloNuevo,
        deviceCreatedAt: Instant,
        ubicacion: Ubicacion?
    ): CuerpoDeComando {
        val cuerpo = JsonObject().apply {
            addProperty("device_created_at", AppTime.toWireFormat(deviceCreatedAt))
            ubicacion?.let {
                addProperty("gps_lat", it.latitud)
                addProperty("gps_lon", it.longitud)
            }
            addProperty("clave", articulo.clave)
            addProperty("description", articulo.descripcion)
            articulo.articuloId?.let { addProperty("articulo_id", it) }
        }
        return CuerpoDeComando(cuerpo.toString(), CuerpoDeGarantia.TIPO_JSON)
    }

    override fun leerArticulo(cuerpo: String): ArticuloNuevo? {
        val json = runCatching { JsonParser.parseString(cuerpo) }.getOrNull()
            ?.takeIf { it.isJsonObject }
            ?.asJsonObject
            ?: return null
        val descripcion = json.textoDe("description") ?: return null
        return ArticuloNuevo(
            clave = json.textoDe("clave").orEmpty(),
            descripcion = descripcion,
            articuloId = runCatching { json.get("articulo_id")?.asInt }.getOrNull()
        )
    }

    private fun JsonObject.textoDe(campo: String): String? =
        get(campo)?.takeIf { it.isJsonPrimitive }?.asString

    override fun avance(
        etapaDestino: String,
        deviceCreatedAt: Instant,
        ubicacion: Ubicacion?
    ): CuerpoDeComando {
        val cuerpo = JsonObject().apply {
            addProperty("device_created_at", AppTime.toWireFormat(deviceCreatedAt))
            addProperty("etapa_destino", etapaDestino)
            if (ubicacion != null) {
                addProperty("gps_lat", ubicacion.latitud)
                addProperty("gps_lon", ubicacion.longitud)
            }
        }
        return CuerpoDeComando(cuerpo.toString(), CuerpoDeGarantia.TIPO_JSON)
    }

    override fun inicioDeProceso(deviceCreatedAt: Instant, ubicacion: Ubicacion?): CuerpoDeComando {
        val cuerpo = JsonObject().apply {
            addProperty("device_created_at", AppTime.toWireFormat(deviceCreatedAt))
            if (ubicacion != null) {
                addProperty("gps_lat", ubicacion.latitud)
                addProperty("gps_lon", ubicacion.longitud)
            }
        }
        return CuerpoDeComando(cuerpo.toString(), CuerpoDeGarantia.TIPO_JSON)
    }

    override fun entrega(
        deviceCreatedAt: Instant,
        ubicacion: Ubicacion,
        firma: FirmaDeConformidad
    ): CuerpoDeComando {
        val datos = CuerpoDeGarantia.datosDeEntrega(
            deviceCreatedAt = AppTime.toWireFormat(deviceCreatedAt),
            ubicacion = ubicacion,
            rutaDeLaFirma = firma.rutaArchivo
        )
        return CuerpoDeComando(datos.aJson(), CuerpoDeGarantia.TIPO_MULTIPART)
    }

    override fun entregaSinFirma(deviceCreatedAt: Instant, ubicacion: Ubicacion?): CuerpoDeComando {
        val datos = CuerpoDeGarantia.datosDeEntrega(
            deviceCreatedAt = AppTime.toWireFormat(deviceCreatedAt),
            ubicacion = ubicacion,
            rutaDeLaFirma = null
        )
        return CuerpoDeComando(datos.aJson(), CuerpoDeGarantia.TIPO_MULTIPART)
    }

    override fun vinculacion(
        ventaId: Int,
        deviceCreatedAt: Instant,
        ubicacion: Ubicacion?
    ): CuerpoDeComando {
        val cuerpo = JsonObject().apply {
            addProperty("venta_id", ventaId)
            addProperty("device_created_at", AppTime.toWireFormat(deviceCreatedAt))
            if (ubicacion != null) {
                addProperty("gps_lat", ubicacion.latitud)
                addProperty("gps_lon", ubicacion.longitud)
            }
        }
        return CuerpoDeComando(cuerpo.toString(), CuerpoDeGarantia.TIPO_JSON)
    }

    override fun noEntregado(
        motivo: String,
        nota: String?,
        deviceCreatedAt: Instant,
        ubicacion: Ubicacion?
    ): CuerpoDeComando {
        val cuerpo = JsonObject().apply {
            addProperty("motivo", motivo)
            if (!nota.isNullOrBlank()) {
                addProperty("nota", nota.trim())
            }
            addProperty("device_created_at", AppTime.toWireFormat(deviceCreatedAt))
            if (ubicacion != null) {
                addProperty("gps_lat", ubicacion.latitud)
                addProperty("gps_lon", ubicacion.longitud)
            }
        }
        return CuerpoDeComando(cuerpo.toString(), CuerpoDeGarantia.TIPO_JSON)
    }
}
