package com.example.msp_app.feature.garantias.domain

/**
 * El servidor contestó un status no-2xx al leer el detalle de un folio.
 *
 * Retrofit lanza `HttpException` desde el adaptador; la capa de aplicación no
 * puede ver ese tipo sin depender de `data.http`, así que el adaptador lo
 * traduce a este fallo de dominio y conserva sólo el status. Así la pantalla
 * distingue un 403 ("Sin permiso") de la falta de señal real.
 */
class FalloDelServidor(
    val status: Int,
    cause: Throwable? = null
) : Exception("el servidor respondió $status", cause) {

    /** La sesión no alcanza para leer este folio. */
    val sinPermiso: Boolean
        get() = status == NO_AUTORIZADO || status == PROHIBIDO

    companion object {
        private const val NO_AUTORIZADO = 401
        private const val PROHIBIDO = 403
    }
}
