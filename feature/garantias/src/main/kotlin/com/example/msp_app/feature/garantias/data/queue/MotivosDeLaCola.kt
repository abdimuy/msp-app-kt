package com.example.msp_app.feature.garantias.data.queue

import com.example.msp_app.feature.garantias.domain.ResultadoDeLaLlamada
import com.example.msp_app.feature.garantias.domain.SalidaDeComandos

/**
 * Los textos que la cola escribe en `ULTIMO_ERROR` y que la pantalla muestra
 * tal cual.
 *
 * Son constantes y no literales repartidos por el código por la misma razón
 * que [com.example.msp_app.feature.garantias.domain.BloqueoDeEntrega]: el
 * cobrador ve el mismo mensaje en la bandeja, en el detalle y en el aviso del
 * trabajador, y una prueba puede comparar el texto exacto.
 *
 * Ninguno de estos motivos es un rechazo definitivo salvo que la cola lo
 * decida: [SIN_RED], [TOKEN_VENCIDO], [SIN_REFERENCIAS], [SIN_RESPUESTA] y
 * [SIN_RESOLVER] se reintentan; [SIN_CUERPO], [FIRMA_ILEGIBLE],
 * [FOTO_ILEGIBLE] y los de comando detenido no, porque el dato o la referencia
 * no puede aparecer solo.
 *
 * Son textos de pantalla: español, mayúscula inicial y de dos a cuatro
 * palabras, sin punto final.
 */
internal object MotivosDeLaCola {

    /** El teléfono no alcanzó el servidor; se reintenta con los mismos bytes. */
    const val SIN_RED: String = "Sin conexión"

    /** El token venció y el cliente ya lo renovó una vez; se reintenta después. */
    const val TOKEN_VENCIDO: String = "Sesión vencida"

    /** El comando anterior del folio todavía no devolvió el id que este necesita. */
    const val SIN_REFERENCIAS: String = "Falta identificador"

    /** `abrir` respondió 2xx pero sin el `id` del folio. */
    const val SIN_ID_DE_FOLIO: String = "Falta el número de garantía"

    /** El servidor aceptó el comando pero el detalle todavía no lo cuenta. */
    const val SIN_RESOLVER: String = "Cambio no registrado"

    /** El GET del detalle respondió un status que no es de red. */
    const val SIN_RESPUESTA: String = "Sin respuesta"

    /** La fila no tiene un cuerpo que se pueda mandar. */
    const val SIN_CUERPO: String = "Cuerpo inválido"

    /** El PNG de la firma ya no está en el teléfono. */
    const val FIRMA_ILEGIBLE: String = "Falta la firma"

    /** El archivo de una foto ya no está en el teléfono. */
    const val FOTO_ILEGIBLE: String = "Falta la foto"

    /** El servidor rechazó el envío sin un `detail` legible. */
    const val RECHAZO_SIN_DETALLE: String = "Rechazo sin detalle"

    /** Los comandos detrás de un `abrir` rechazado ya no pueden viajar. */
    const val APERTURA_RECHAZADA: String = "Apertura rechazada"

    /** Los comandos detrás de un artículo rechazado ya no pueden viajar. */
    const val ARTICULO_RECHAZADO: String = "Artículo rechazado"

    /** Los comandos detrás de un `iniciar-proceso` rechazado ya no pueden viajar. */
    const val INICIO_RECHAZADO: String = "Inicio rechazado"

    /** Los comandos detrás de una vinculación rechazada ya no pueden viajar. */
    const val VINCULACION_RECHAZADA: String = "Vinculación rechazada"

    /** Los comandos detrás de una entrega rechazada ya no pueden viajar. */
    const val ENTREGA_RECHAZADA: String = "Entrega rechazada"

    /**
     * El trabajador agotó sus intentos sin terminar la pasada. A diferencia de
     * los otros motivos de detención, éste sí se reintenta desde el detalle.
     */
    const val INTENTOS_AGOTADOS: String = SalidaDeComandos.MOTIVO_INTENTOS_AGOTADOS

    /**
     * El comando quedó detrás de otro del mismo folio que está detenido
     * esperando "Reintentar". Se reintenta con él, en el mismo orden.
     */
    const val DETRAS_DE_UN_DETENIDO: String = SalidaDeComandos.MOTIVO_DETRAS_DE_UN_DETENIDO

    /** Una foto cuyo evento quedó detrás de un rechazo ya no puede subir. */
    const val FOTO_DETENIDA: String = "Foto detenida"
}

/**
 * El motivo que se guarda para un intento fallido.
 *
 * Prefiere el `detail` del servidor, que está escrito para el cobrador; si no
 * vino, usa [MotivosDeLaCola.RECHAZO_SIN_DETALLE]. Un fallo de red no trae
 * `detail` y se nombra con [MotivosDeLaCola.SIN_RED].
 */
internal fun motivoDe(resultado: ResultadoDeLaLlamada): String = when (resultado) {
    is ResultadoDeLaLlamada.FalloDeRed -> MotivosDeLaCola.SIN_RED
    is ResultadoDeLaLlamada.Respuesta ->
        resultado.detalle ?: MotivosDeLaCola.RECHAZO_SIN_DETALLE
}
