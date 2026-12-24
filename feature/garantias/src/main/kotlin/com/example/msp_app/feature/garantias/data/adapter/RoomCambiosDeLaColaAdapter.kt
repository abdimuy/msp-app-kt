package com.example.msp_app.feature.garantias.data.adapter

import com.example.msp_app.core.database.dao.garantiav2.GarantiaComandoDao
import com.example.msp_app.core.database.dao.garantiav2.GarantiaFotoDao
import com.example.msp_app.feature.garantias.domain.model.EstadoDeComando
import com.example.msp_app.feature.garantias.domain.port.CambiosDeLaColaPort
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * [CambiosDeLaColaPort] sobre el `Flow` de Room.
 *
 * Room re-emite ante **cualquier** escritura en la tabla (también los
 * `anotarIntento` de otros folios); el `distinctUntilChanged` sobre el mapa de
 * estados deja pasar sólo lo que de verdad cambió para este folio.
 */
class RoomCambiosDeLaColaAdapter @Inject constructor(
    private val dao: GarantiaComandoDao,
    private val fotos: GarantiaFotoDao
) : CambiosDeLaColaPort {

    override fun delFolio(folioRef: String): Flow<Map<Long, EstadoDeComando>> =
        dao.observarDelFolio(folioRef)
            .map { filas -> filas.associate { it.ID to it.aComando().estado } }
            .distinctUntilChanged()

    override fun fotosPendientes(): Flow<Int> = fotos.observarPendientes().distinctUntilChanged()
}
