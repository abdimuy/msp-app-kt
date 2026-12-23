package com.example.msp_app.feature.garantias.application

import com.example.msp_app.feature.garantias.domain.model.EstadoDeComando

/**
 * Cuándo vale la pena releer el detalle de un folio.
 *
 * Un comando **terminó** cuando en la foto anterior estaba `pendiente` y en la
 * nueva ya no: el servidor lo tomó, lo rechazó, la cola lo detuvo o el cobrador
 * lo descartó (ya no está). Un comando nuevo o un intento anotado no cuentan:
 * no cambian lo que el servidor sabe del folio.
 */
object CambiosDelFolio {

    fun terminoAlguno(
        antes: Map<Long, EstadoDeComando>,
        despues: Map<Long, EstadoDeComando>
    ): Boolean = antes.any { (id, estado) ->
        estado == EstadoDeComando.PENDIENTE && despues[id] != EstadoDeComando.PENDIENTE
    }
}
