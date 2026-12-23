package com.example.msp_app.feature.garantias.application

/**
 * Por qué una captura no se encoló.
 *
 * Es un enum y no un texto para que la pantalla sea la única que decide cómo se
 * dice (`ui/TextosDeGarantias`) y la prueba compare el bloqueo exacto sin
 * depender de la redacción. Cada valor corresponde a una regla del servidor o a
 * una validación que evita encolar un comando que moriría en 422.
 */
enum class FalloDeCaptura {
    /** El folio no dice qué le pasó al artículo (`warranty_description_required`). */
    SIN_DESCRIPCION,

    /**
     * La descripción del folio pasa del máximo del servidor
     * (`maxLength:"500"`); encolarla daría 422 para siempre.
     */
    DESCRIPCION_MUY_LARGA,

    /** El primer artículo no tiene clave física. */
    SIN_CLAVE_DEL_ARTICULO,

    /**
     * La clave del artículo pasa del máximo del servidor
     * (`maxLength:"50"`); encolarla daría 422 para siempre.
     */
    CLAVE_DEL_ARTICULO_MUY_LARGA,

    /** El artículo no se describe (`warranty_article_description_required`). */
    SIN_DESCRIPCION_DEL_ARTICULO,

    /**
     * La descripción del artículo pasa del máximo del servidor
     * (`maxLength:"500"`); encolarla daría 422 para siempre.
     */
    DESCRIPCION_DEL_ARTICULO_MUY_LARGA,

    /** Un folio de cliente sin cliente o sin venta. */
    SIN_DATOS_DEL_CLIENTE,

    /** No se eligió ningún artículo de la venta. */
    SIN_ARTICULOS,

    /**
     * El cliente no tiene calle en Microsip y el cobrador no la escribió
     * (`warranty_address_required`).
     */
    SIN_CALLE,

    /** El folio local ya no está: se borró o nunca existió en este teléfono. */
    FOLIO_DESCONOCIDO,

    /** El folio se rechazó al abrirse: sus comandos dependientes quedan detenidos. */
    FOLIO_RECHAZADO,

    /** La recolección no trae una etapa de destino. */
    SIN_ACCION,

    /** La entrega sin GPS daría 422 para siempre (`warranty_delivery_gps_required`). */
    SIN_UBICACION,

    /** La entrega sin firma daría 422 (`warranty_signature_required`). */
    SIN_FIRMA,

    /** La cámara devolvió un archivo que no es una imagen de las que el servidor acepta. */
    FOTO_NO_GUARDADA,

    /** La recolección exige al menos una foto del artículo (D8). */
    SIN_FOTOS,

    /** "No se pudo entregar" requiere elegir un motivo del catálogo. */
    SIN_MOTIVO,

    /** La nota de "No se pudo entregar" supera los 500 caracteres. */
    NOTA_MUY_LARGA,

    /** El PNG de la firma está vacío. */
    FIRMA_VACIA,

    /** El PNG pasa del megabyte que acepta el servidor. */
    FIRMA_MUY_GRANDE,

    /** El PNG no se pudo escribir en `filesDir`. */
    FIRMA_NO_GUARDADA,

    /**
     * El folio ya tiene una entrega en la cola que no salió (pendiente o
     * detenida). Una segunda llevaría **otra** clave de idempotencia y el
     * servidor no podría reconocerla como la misma entrega.
     */
    ENTREGA_YA_EN_COLA,

    /**
     * El artículo ya tiene un avance detenido en la cola, esperando
     * "Reintentar". Otro avance saldría después del viejo y uno de los dos
     * llegaría sobre la etapa ya cambiada: rechazo seguro.
     */
    AVANCE_YA_EN_COLA,

    /**
     * Entrega o "No se pudo entregar" sobre un folio de piso: un artículo de
     * piso nunca se entrega a un cliente.
     */
    FOLIO_DE_PISO,

    /** "Vincular venta" sin haber elegido una venta de la lista del servidor. */
    SIN_VENTA_ELEGIDA,

    /**
     * El folio ya tiene una vinculación en la cola que no salió (pendiente o
     * detenida). Una segunda llevaría **otra** clave y el servidor respondería
     * `warranty_sale_already_linked` a la que llegue después.
     */
    VINCULACION_YA_EN_COLA
}

/**
 * Lo que devuelve una captura: o quedó en la cola, o no se tocó nada.
 *
 * No hay un tercer estado "a medias": cada caso de uso escribe en una sola
 * transacción y devuelve [Encolado] con la referencia local del folio para que
 * la pantalla navegue a su detalle.
 */
sealed interface ResultadoDeCaptura {

    /** El comando (y sus fotos) quedaron guardados y el trabajador fue despertado. */
    data class Encolado(val folioRef: String) : ResultadoDeCaptura

    /** No se encoló nada; la pantalla explica [fallo]. */
    data class Bloqueado(val fallo: FalloDeCaptura) : ResultadoDeCaptura
}
