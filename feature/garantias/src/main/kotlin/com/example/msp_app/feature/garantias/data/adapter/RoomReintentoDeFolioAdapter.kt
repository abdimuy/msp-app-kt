package com.example.msp_app.feature.garantias.data.adapter

import androidx.room.withTransaction
import com.example.msp_app.core.common.time.AppTime
import com.example.msp_app.core.database.AppDatabase
import com.example.msp_app.core.database.dao.garantiav2.GarantiaComandoDao
import com.example.msp_app.core.database.dao.garantiav2.GarantiaFolioDao
import com.example.msp_app.core.database.dao.garantiav2.GarantiaFotoDao
import com.example.msp_app.feature.garantias.domain.model.EstadoLocalDeFolio
import com.example.msp_app.feature.garantias.domain.port.ReintentoDeFolioPort
import java.time.Instant
import javax.inject.Inject

/**
 * El reintento de un folio sobre Room, en **una sola transacción**.
 *
 * ## Por qué alcanza con volver a `pendiente`
 *
 * `ProcesadorDeLaCola` recorre cada folio por `ID`: el `abrir` sale antes que
 * el artículo y la recolección antes que sus fotos. Si el reenvío vuelve a
 * rechazarse, el procesador detiene otra vez lo que depende de él. Por eso
 * este adaptador no ordena ni decide nada: sólo devuelve las filas a la cola.
 *
 * ## El folio rechazado
 *
 * Sólo un `abrir` rechazado marca el folio `rechazado`. Si se reactiva, el
 * folio vuelve a `pendiente_envio` (o a `abierto` si ya tenía id del
 * servidor): de lo contrario la captura seguiría bloqueada con
 * `FOLIO_RECHAZADO` aunque el `abrir` esté otra vez en cola.
 */
class RoomReintentoDeFolioAdapter @Inject constructor(
    private val db: AppDatabase,
    private val comandos: GarantiaComandoDao,
    private val fotos: GarantiaFotoDao,
    private val folios: GarantiaFolioDao
) : ReintentoDeFolioPort {

    override suspend fun reactivar(folioRef: String, ahora: Instant): Int = db.withTransaction {
        val texto = AppTime.toWireFormat(ahora)
        val reactivados = comandos.reactivarDelFolio(folioRef, texto)
        fotos.reactivarDelFolio(folioRef, texto)
        val folio = folios.porId(folioRef)
        if (folio != null && folio.ESTADO_LOCAL == EstadoLocalDeFolio.RECHAZADO.wireValue) {
            val estado = if (folio.FOLIO_ID == null) {
                EstadoLocalDeFolio.PENDIENTE_ENVIO
            } else {
                EstadoLocalDeFolio.ABIERTO
            }
            folios.marcarEstado(folioRef, estado.wireValue, null, texto)
        }
        reactivados
    }
}
