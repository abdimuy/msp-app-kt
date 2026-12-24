package com.example.msp_app.feature.garantias.domain.port

import com.example.msp_app.feature.garantias.domain.model.EstadoDeComando
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

/**
 * Los comandos de un folio, observados: emite el estado de cada uno (por su id
 * local) cada vez que la cola cambia.
 *
 * El detalle lo usa para enterarse de que el trabajador terminó un comando del
 * folio —lo mandó, el servidor lo rechazó o lo dejó detenido— y releer el folio
 * sin que el cobrador tenga que salir y volver a entrar.
 */
interface CambiosDeLaColaPort {
    fun delFolio(folioRef: String): Flow<Map<Long, EstadoDeComando>>

    /**
     * Cuántas fotos esperan subir (de todos los folios). El "Por enviar" del
     * detalle también las cuenta: cuando baja, el detalle se relee.
     */
    fun fotosPendientes(): Flow<Int> = emptyFlow()
}
