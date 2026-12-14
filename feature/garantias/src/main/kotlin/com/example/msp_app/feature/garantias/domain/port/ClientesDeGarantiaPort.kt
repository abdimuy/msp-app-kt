package com.example.msp_app.feature.garantias.domain.port

import com.example.msp_app.feature.garantias.domain.model.ClienteDeGarantia

/**
 * El padrón de clientes que el teléfono ya sincronizó, para encontrar al
 * cliente por nombre.
 *
 * Sólo busca. Las ventas del cliente, con su estado de cuenta y su vigencia,
 * vienen del servidor por [VentasDelClientePort]; el teléfono no las calcula.
 */
interface ClientesDeGarantiaPort {

    /**
     * Los clientes cuyo nombre contiene [nombre], como máximo [limite].
     *
     * Query en blanco devuelve lista vacía: no se ofrece el padrón entero.
     */
    suspend fun buscar(nombre: String, limite: Int = LIMITE_POR_DEFECTO): List<ClienteDeGarantia>

    companion object {
        /** Suficiente para elegir entre homónimos sin llenar la pantalla. */
        const val LIMITE_POR_DEFECTO: Int = 20
    }
}
