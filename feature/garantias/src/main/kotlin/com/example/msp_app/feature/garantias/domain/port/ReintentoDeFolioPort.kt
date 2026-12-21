package com.example.msp_app.feature.garantias.domain.port

import java.time.Instant

/**
 * Recuperación de la cola de un folio:
 * - [reactivar] vuelve a `pendiente` sólo los comandos `detenido` (nunca los `rechazado`).
 * - [descartarRechazados] elimina los comandos rechazados (y sus dependientes detenidos)
 *   junto con sus fotos rechazadas y limpia el estado/error del folio en una sola transacción.
 */
interface ReintentoDeFolioPort {

    /** Devuelve cuántos comandos detenidos volvieron a `pendiente`. */
    suspend fun reactivar(folioRef: String, ahora: Instant): Int

    /** Descarta lo rechazado del folio (sin reenviarlo) y devuelve cuántos comandos eliminó. */
    suspend fun descartarRechazados(folioRef: String, ahora: Instant): Int
}
