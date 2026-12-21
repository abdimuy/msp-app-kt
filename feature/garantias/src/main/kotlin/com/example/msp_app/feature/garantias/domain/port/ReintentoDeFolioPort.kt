package com.example.msp_app.feature.garantias.domain.port

import java.time.Instant

/**
 * Las dos salidas de un folio con envíos que no llegaron.
 *
 * - [reactivar] ("Reintentar"): devuelve a la cola los comandos `detenido` que
 *   no dependen de un rechazo, con sus fotos. Nada se reescribe salvo el estado
 *   (D3): el orden sigue siendo el de la cola y el reenvío lleva la misma clave.
 *   Un `rechazado` **nunca** vuelve por aquí: el servidor ya dijo que no, y
 *   mandar los mismos bytes con la misma clave repetiría el rechazo para
 *   siempre.
 * - [descartar] ("Descartar"): borra los comandos rechazados y los detenidos que
 *   dependen de ellos, con sus fotos. Si lo descartado es el `abrir`, el folio
 *   nunca existió en el servidor y deja de seguirse.
 *
 * Cada una corre en una sola transacción. La regla de qué cae en cada lado
 * vive en `SalidaDeComandos`.
 */
interface ReintentoDeFolioPort {

    /** Devuelve cuántos comandos volvieron a `pendiente`. */
    suspend fun reactivar(folioRef: String, ahora: Instant): Int

    /**
     * Devuelve qué se borró, con las rutas de las fotos que salieron de la
     * cola para que el llamador borre también sus archivos.
     */
    suspend fun descartar(folioRef: String): DescarteDeFolio
}

/** Lo que dejó "Descartar": cuántos comandos salieron y qué archivos quedaron huérfanos. */
data class DescarteDeFolio(
    val comandos: Int,
    val rutasDeFotos: List<String>,
    val folioEliminado: Boolean
)
