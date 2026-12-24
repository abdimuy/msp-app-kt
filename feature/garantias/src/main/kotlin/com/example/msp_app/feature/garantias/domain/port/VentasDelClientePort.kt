package com.example.msp_app.feature.garantias.domain.port

import com.example.msp_app.feature.garantias.domain.model.ClienteConVentas
import com.example.msp_app.feature.garantias.domain.model.LecturaGuardada

/**
 * Las ventas de un cliente para abrir un folio desde ellas
 * (`GET /v2/garantias/clientes/{cliente_id}/ventas`).
 *
 * Es una lectura en línea: artículos, vigencia, estado de cuenta y garantía
 * abierta los decide el servidor. El adaptador lanza `IOException` sin señal y
 * `FalloDelServidor` con el status cuando el servidor responde un error.
 */
interface VentasDelClientePort {

    suspend fun ventas(clienteId: Int): ClienteConVentas

    /** La misma forma, con sólo la venta de ese [folio] (0 o 1), de cualquier antigüedad. */
    suspend fun ventaPorFolio(clienteId: Int, folio: String): ClienteConVentas

    /**
     * La última lectura de [ventas] que salió bien, o `null` si nunca hubo una
     * en este teléfono. No toca la red: es lo que se pinta sin señal.
     */
    suspend fun ultimaLectura(clienteId: Int): LecturaGuardada? = null
}
