package com.example.msp_app.feature.garantias.data.http

import com.example.msp_app.feature.garantias.domain.model.EstadoTerminalDeFolio

/**
 * Los literales de `estado` que acepta `GET /v2/garantias?estado=...`.
 *
 * Son valores de cable del contrato de `msp-api`, no texto de usuario: por eso
 * viven aquí y no en el enum del filtro de la pantalla.
 */
internal object EstadosDeFolioDelServidor {

    const val ENTREGADO: String = "entregado"
    const val CERRADO: String = "cerrado"

    fun de(estado: EstadoTerminalDeFolio): String = when (estado) {
        EstadoTerminalDeFolio.ENTREGADO -> ENTREGADO
        EstadoTerminalDeFolio.CERRADO -> CERRADO
    }
}
