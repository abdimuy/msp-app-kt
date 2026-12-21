package com.example.msp_app.feature.garantias.data.adapter

import androidx.room.withTransaction
import com.example.msp_app.core.common.time.AppTime
import com.example.msp_app.core.database.AppDatabase
import com.example.msp_app.core.database.dao.garantiav2.GarantiaComandoDao
import com.example.msp_app.core.database.dao.garantiav2.GarantiaFolioDao
import com.example.msp_app.core.database.dao.garantiav2.GarantiaFotoDao
import com.example.msp_app.feature.garantias.domain.SalidaDeComandos
import com.example.msp_app.feature.garantias.domain.model.ComandoDeGarantia
import com.example.msp_app.feature.garantias.domain.model.OperacionDeGarantia
import com.example.msp_app.feature.garantias.domain.port.DescarteDeFolio
import com.example.msp_app.feature.garantias.domain.port.ReintentoDeFolioPort
import java.time.Instant
import javax.inject.Inject

/**
 * "Reintentar" y "Descartar" de un folio sobre Room, cada uno en **una sola
 * transacción**.
 *
 * ## Por qué alcanza con volver a `pendiente`
 *
 * `ProcesadorDeLaCola` recorre cada folio por `ID`: el artículo sale antes que
 * la recolección y la recolección antes que sus fotos. Por eso este adaptador
 * no ordena nada: sólo devuelve las filas a la cola.
 *
 * ## Por qué un rechazado no se reactiva
 *
 * Antes "Reintentar" devolvía a `pendiente` también los `rechazado`, y un 422
 * se reenviaba con la misma clave y los mismos bytes para siempre. El rechazo
 * de negocio es definitivo: se muestra con el mensaje del servidor y la única
 * salida es [descartar]. Qué cae de cada lado lo decide [SalidaDeComandos].
 */
class RoomReintentoDeFolioAdapter @Inject constructor(
    private val db: AppDatabase,
    private val comandos: GarantiaComandoDao,
    private val fotos: GarantiaFotoDao,
    private val folios: GarantiaFolioDao
) : ReintentoDeFolioPort {

    override suspend fun reactivar(folioRef: String, ahora: Instant): Int = db.withTransaction {
        val reintentables = SalidaDeComandos.reintentables(delFolio(folioRef))
        if (reintentables.isEmpty()) return@withTransaction 0
        val texto = AppTime.toWireFormat(ahora)
        val ids = reintentables.map { it.id }
        val reactivados = comandos.reactivarDetenidos(ids, texto)
        fotos.reactivarDeComandos(ids, reintentables.mapNotNull { it.eventoRef }, texto)
        reactivados
    }

    override suspend fun descartar(folioRef: String): DescarteDeFolio = db.withTransaction {
        val descartables = SalidaDeComandos.descartables(delFolio(folioRef))
        if (descartables.isEmpty()) return@withTransaction DescarteDeFolio(0, emptyList(), false)
        val ids = descartables.map { it.id }
        val fotosDescartadas = fotos.deComandos(ids, descartables.mapNotNull { it.eventoRef })
        fotosDescartadas.forEach { fotos.eliminar(it.CLAVE) }
        val borrados = comandos.eliminarSinSalida(ids)
        val folioEliminado = descartables.any { it.operacion == OperacionDeGarantia.ABRIR_FOLIO } &&
            comandos.cuantosDelFolio(folioRef) == 0
        if (folioEliminado) folios.eliminar(folioRef)
        DescarteDeFolio(
            comandos = borrados,
            rutasDeFotos = fotosDescartadas.map { it.RUTA_ARCHIVO },
            folioEliminado = folioEliminado
        )
    }

    private suspend fun delFolio(folioRef: String): List<ComandoDeGarantia> =
        comandos.delFolio(folioRef).map { it.aComando() }
}
