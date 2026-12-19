package com.example.msp_app.feature.garantias.data.clientes

import com.example.msp_app.core.database.dao.ClienteDao
import com.example.msp_app.feature.garantias.domain.model.ClienteDeGarantia
import com.example.msp_app.feature.garantias.domain.port.ClientesDeGarantiaPort
import javax.inject.Inject

/**
 * La búsqueda por nombre en el padrón de clientes del teléfono.
 *
 * Antes este adaptador también armaba la venta, el estado de cuenta (sumando
 * `SALDO_REST` de Room) y la calle del cliente. Eso ya no vive acá: las ventas
 * con sus artículos, la vigencia, el estado de cuenta y la garantía abierta
 * llegan de `GET /v2/garantias/clientes/{cliente_id}/ventas`, que es la regla
 * del servidor. El padrón sólo sirve para encontrar al cliente.
 */
class ClientesDeGarantiaAdapter @Inject constructor(
    private val clientes: ClienteDao
) : ClientesDeGarantiaPort {

    override suspend fun buscar(nombre: String, limite: Int): List<ClienteDeGarantia> {
        if (nombre.isBlank()) return emptyList()
        return clientes.searchByNombre(nombre.trim())
            .take(limite)
            .map { ClienteDeGarantia(clienteId = it.CLIENTE_ID, nombre = it.NOMBRE) }
    }
}
