package com.example.msp_app.feature.garantias.domain.model

import com.example.msp_app.feature.garantias.domain.ReglasDeEntrega

/**
 * Un artículo del folio. Cada uno se manda en su **propio** comando
 * `agregar_articulo` de la misma cola, después de que `abrir` devuelva el `id`
 * del servidor (D4).
 *
 * [clave] es la clave o identificador físico del artículo (máximo 50
 * caracteres en el contrato del servidor, `maxLength:"50"`); [articuloId] es el
 * id de Microsip cuando el artículo sale de una venta. La descripción es
 * obligatoria para el servidor (`warranty_article_description_required`) y
 * admite hasta 500 caracteres. Un artículo de piso exige clave; uno de una
 * venta puede no tenerla, porque Microsip no siempre la registra.
 */
data class ArticuloNuevo(
    val clave: String,
    val descripcion: String,
    val articuloId: Int? = null
)

/**
 * Lo que el cobrador capturó para abrir un folio.
 *
 * Un folio de [OrigenDeFolio.PISO] no lleva cliente ni venta. Uno de
 * [OrigenDeFolio.CLIENTE] sólo manda `cliente_id` y `venta_id`: el servidor
 * toma de la venta el estado de cuenta, la vigencia y el domicilio, e ignora
 * esos campos si el teléfono los manda. La única excepción es [calle]: viaja
 * sólo cuando el cliente no tiene calle en Microsip
 * ([ClienteConVentas.requiereCalle]). El teléfono **nunca** manda el GPS del
 * cobrador como si fuera la ubicación del cliente (D5).
 *
 * El folio y cada artículo se encolan como comandos de la misma cola: los
 * artículos esperan al `id` del folio (D4).
 */
data class AperturaDeGarantia(
    val origen: OrigenDeFolio,
    val descripcion: String,
    val articulos: List<ArticuloNuevo>,
    val clienteId: Int? = null,
    val ventaId: Int? = null,
    val requiereCalle: Boolean = false,
    val calle: String? = null,
    val ventaFolio: String? = null,
    val sinVenta: Boolean = false,
    /** El GPS del cobrador al abrir: obligatorio, va en el folio y en cada artículo. */
    val ubicacion: Ubicacion? = null
) {
    /**
     * Un folio de cliente necesita al cliente y **una** de tres formas de dar
     * la venta: su [ventaId] (se leyó de la lista del servidor), su [ventaFolio]
     * (el cobrador la tiene en su cuenta pero el servidor no se pudo leer) o
     * [sinVenta] (se vincula después). Sin ninguna, no se puede encolar.
     */
    val datosDeClienteCompletos: Boolean
        get() = origen == OrigenDeFolio.PISO ||
            (clienteId != null && (ventaId != null || !ventaFolio.isNullOrBlank() || sinVenta))

    /**
     * El `venta_folio` que viaja en el cuerpo: sólo cuando **no** hay [ventaId]
     * ni [sinVenta]. El servidor responde 422 si llegan `venta_id` y
     * `venta_folio` juntos; con [ventaId] el folio sólo se guarda en el
     * teléfono ([ventaFolio]) para reconocer la venta sin señal.
     *
     * Un folio de más de [MAX_VENTA_FOLIO] caracteres no cabe en el campo del
     * servidor: se manda el folio sin venta y la oficina la vincula después.
     */
    val ventaFolioParaEnviar: String?
        get() = ventaFolio?.trim()?.takeIf {
            it.isNotEmpty() &&
                it.codePointCount(0, it.length) <= MAX_VENTA_FOLIO &&
                ventaId == null &&
                !sinVenta
        }

    companion object {
        /** `maxLength` de `venta_folio` en `POST /v2/garantias`. */
        const val MAX_VENTA_FOLIO: Int = 20
    }
}

/**
 * Una foto recién tomada, todavía en `filesDir`.
 *
 * [clave] se genera **una sola vez**, al tomar la foto, y es también el `id` de
 * la imagen en el servidor. Regenerarla en un reintento crearía una segunda
 * imagen para la misma evidencia (D5).
 *
 * [mime] es el tipo real del archivo (`image/jpeg` o `image/png`); el servidor
 * lo valida contra su lista y además mira los bytes.
 */
data class FotoDeCaptura(
    val clave: String,
    val rutaArchivo: String,
    val mime: String
)

/**
 * La recolección de un artículo: avanzarlo a `recolectado` y subir sus fotos.
 *
 * [ubicacion] es el GPS del cobrador y es **obligatorio** al guardar: toda
 * acción de garantía desde el teléfono lleva la ubicación de ese momento
 * (decisión del dueño). Sin ella el caso de uso bloquea con `SIN_UBICACION`.
 *
 * [folioRef] y [articuloRef] son referencias locales que la cola resuelve
 * cuando el servidor devuelve los ids (D4). Las fotos esperan al evento que
 * crea este comando.
 *
 * [etapaDestino] es la acción que el cobrador eligió, tal como la publica el
 * catálogo del servidor (`AccionDeGarantia.etapaDestino`) o el respaldo de la
 * captura. El teléfono no la deduce de la etapa actual (D2).
 */
data class RecoleccionDeGarantia(
    val folioRef: String,
    val articuloRef: String,
    val etapaDestino: String,
    val ubicacion: Ubicacion? = null,
    val fotos: List<FotoDeCaptura> = emptyList()
)

/**
 * La firma de conformidad ya escrita en disco, lista para viajar en el
 * multipart de la entrega.
 *
 * [tamanoBytes] es el del PNG en disco, no el del `Bitmap` en memoria. La regla
 * del servidor es 1 MB y [ReglasDeEntrega] la aplica antes de encolar.
 */
data class FirmaDeConformidad(
    val rutaArchivo: String,
    val tamanoBytes: Int,
    val mime: String = ReglasDeEntrega.MIME_DE_LA_FIRMA
)

/**
 * La entrega de un folio: GPS **obligatorio** y firma del cliente.
 *
 * [ubicacion] no es anulable a propósito. Un comando de entrega encolado sin
 * GPS daría 422 para siempre (`warranty_delivery_gps_required`) y el cobrador
 * ya no podría corregirlo desde el teléfono (D5, mutante A8). La pantalla
 * deshabilita el botón con "Esperando ubicación" hasta que haya coordenadas.
 */
data class EntregaDeGarantia(
    val folioRef: String,
    val ubicacion: Ubicacion,
    val firma: FirmaDeConformidad
)
