package com.example.msp_app.feature.garantias.data.adapter

import androidx.room.withTransaction
import com.example.msp_app.core.common.time.AppClock
import com.example.msp_app.core.common.time.AppTime
import com.example.msp_app.core.database.AppDatabase
import com.example.msp_app.core.database.dao.garantiav2.GarantiaComandoDao
import com.example.msp_app.core.database.dao.garantiav2.GarantiaFolioDao
import com.example.msp_app.feature.garantias.di.GarantiasReloj
import com.example.msp_app.feature.garantias.domain.model.ComandoNuevo
import com.example.msp_app.feature.garantias.domain.model.FolioSeguido
import com.example.msp_app.feature.garantias.domain.port.AperturasDeFolioPort
import javax.inject.Inject

/**
 * El alta de un folio sobre Room, en **una sola transacción**.
 *
 * ## Qué se escribe junto
 *
 * 1. La fila de "mis folios", que la bandeja muestra como "Pendiente de envío".
 * 2. El comando `abrir_folio`, que el trabajador enviará primero.
 * 3. Un comando `agregar_articulo` por artículo, en el orden elegido; cada uno
 *    espera la referencia local del folio.
 *
 * Si cualquiera de las escrituras falla, Room revierte las demás. Antes
 * eran tres transacciones separadas: una muerte del proceso entre la primera y
 * la segunda dejaba un folio visible sin comando, o un `abrir` sin su artículo,
 * y el cobrador veía un folio que nunca iba a llegar al servidor.
 *
 * ## Por qué la fila del folio no se reemplaza
 *
 * [GarantiaFolioDao.guardarSiFalta] usa `IGNORE`. Si el trabajador ya está
 * enviando ese folio, la fila tiene su `FOLIO_ID` y su estado local; pisarla
 * con `REPLACE` volvería a `NULL` el id que el servidor ya había devuelto.
 */
class RoomAperturasDeFolioAdapter @Inject constructor(
    private val db: AppDatabase,
    private val folios: GarantiaFolioDao,
    private val comandos: GarantiaComandoDao,
    @GarantiasReloj private val reloj: AppClock
) : AperturasDeFolioPort {

    override suspend fun guardar(
        folio: FolioSeguido,
        abrir: ComandoNuevo,
        articulos: List<ComandoNuevo>
    ) {
        db.withTransaction {
            val ahora = AppTime.toWireFormat(reloj.now())
            folios.guardarSiFalta(folio.aEntidad())
            comandos.insertar(abrir.aEntidad(ahora))
            articulos.forEach { comandos.insertar(it.aEntidad(ahora)) }
        }
    }
}
