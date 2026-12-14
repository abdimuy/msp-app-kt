package com.example.msp_app.feature.garantias.domain.port

import java.time.Instant

/**
 * Vuelve a poner en cola lo que un folio dejó detenido o rechazado.
 *
 * Una sola transacción: los comandos `detenido`/`rechazado` del folio, las
 * fotos rechazadas que dependen de ellos y, si el `abrir` había rechazado el
 * folio, su estado local. Nada se reescribe salvo el estado (D3), así que el
 * orden de envío sigue siendo el de la cola y el reenvío lleva la misma clave.
 */
interface ReintentoDeFolioPort {

    /** Devuelve cuántos comandos volvieron a `pendiente`. */
    suspend fun reactivar(folioRef: String, ahora: Instant): Int
}
