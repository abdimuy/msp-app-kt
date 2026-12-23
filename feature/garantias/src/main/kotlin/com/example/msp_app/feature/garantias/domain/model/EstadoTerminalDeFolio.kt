package com.example.msp_app.feature.garantias.domain.model

/**
 * Los estados terminados de un folio que el historial del cobrador consulta.
 *
 * No lleva el literal del servidor: ese vive en la capa de datos
 * (`EstadosDeFolioDelServidor`), que es la única que habla el contrato. Así ni
 * el dominio ni la pantalla cargan valores de cable.
 */
enum class EstadoTerminalDeFolio {
    ENTREGADO,
    CERRADO
}
