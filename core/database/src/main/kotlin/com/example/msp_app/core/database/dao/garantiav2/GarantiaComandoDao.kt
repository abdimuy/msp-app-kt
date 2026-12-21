package com.example.msp_app.core.database.dao.garantiav2

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.example.msp_app.core.database.entities.garantiav2.GarantiaComandoPendienteEntity
import kotlinx.coroutines.flow.Flow

/**
 * La cola de comandos de garantías (`garantia_comandos_pendientes`).
 *
 * ## Lo que estas consultas NO hacen
 *
 * No hay ningún `UPDATE` que toque `CLAVE`, `CUERPO`, `CONTENT_TYPE`,
 * `DEVICE_CREATED_AT` ni `RUTA`. Es la garantía de D3: un comando encolado no
 * se edita. Las únicas escrituras son de estado y de resolución de ids
 * (`FOLIO_ID`, `ARTICULO_ID`, `EVENTO_ID`), que el servidor devuelve después,
 * y el borrado de lo que el servidor rechazó cuando el cobrador lo descarta.
 *
 * ## Por qué el orden es por [GarantiaComandoPendienteEntity.ID]
 *
 * Es el autoincremental local y refleja el orden en que el cobrador guardó.
 * [pendientesDelFolio] lo usa para que un comando no adelante a su anterior
 * en el mismo folio.
 */
@Dao
interface GarantiaComandoDao {

    /** Devuelve el id local con el que después se resuelven sus dependientes. */
    @Insert
    suspend fun insertar(comando: GarantiaComandoPendienteEntity): Long

    /** El comando y sus fotos se guardan juntos en una transacción (D3). */
    @Insert
    suspend fun insertarTodos(comandos: List<GarantiaComandoPendienteEntity>): List<Long>

    /** Todo lo que todavía puede viajar, en orden global de encolado. */
    @Query("SELECT * FROM garantia_comandos_pendientes WHERE ESTADO = 'pendiente' ORDER BY ID ASC")
    suspend fun pendientes(): List<GarantiaComandoPendienteEntity>

    /** Los comandos de un folio, en el orden en que se guardaron. */
    @Query(
        "SELECT * FROM garantia_comandos_pendientes " +
            "WHERE FOLIO_REF = :folioRef ORDER BY ID ASC"
    )
    suspend fun delFolio(folioRef: String): List<GarantiaComandoPendienteEntity>

    @Query("SELECT * FROM garantia_comandos_pendientes WHERE CLAVE = :clave")
    suspend fun porClave(clave: String): GarantiaComandoPendienteEntity?

    @Query("SELECT COUNT(*) FROM garantia_comandos_pendientes WHERE ESTADO = 'pendiente'")
    suspend fun pendientesCount(): Int

    @Query(
        "UPDATE garantia_comandos_pendientes " +
            "SET ESTADO = 'enviado', ULTIMO_ERROR = NULL, ACTUALIZADO_EN = :ahora " +
            "WHERE ID = :id"
    )
    suspend fun marcarEnviado(id: Long, ahora: String)

    @Query(
        "UPDATE garantia_comandos_pendientes " +
            "SET ESTADO = 'rechazado', ULTIMO_ERROR = :error, ACTUALIZADO_EN = :ahora " +
            "WHERE ID = :id"
    )
    suspend fun marcarRechazado(id: Long, error: String, ahora: String)

    @Query(
        "UPDATE garantia_comandos_pendientes " +
            "SET ESTADO = 'detenido', ULTIMO_ERROR = :error, ACTUALIZADO_EN = :ahora " +
            "WHERE ID = :id"
    )
    suspend fun marcarDetenido(id: Long, error: String, ahora: String)

    @Query(
        "UPDATE garantia_comandos_pendientes " +
            "SET INTENTOS = INTENTOS + 1, ULTIMO_ERROR = :error, ACTUALIZADO_EN = :ahora " +
            "WHERE ID = :id"
    )
    suspend fun anotarIntento(id: Long, error: String, ahora: String)

    /**
     * Los comandos de un folio, observados: Room vuelve a emitir cada vez que
     * la tabla cambia. El detalle lo usa para releer el folio cuando un
     * comando suyo sale de `pendiente` (enviado, rechazado, detenido o
     * descartado), en vez de quedarse con lo que leyó al abrir.
     */
    @Query(
        "SELECT * FROM garantia_comandos_pendientes " +
            "WHERE FOLIO_REF = :folioRef ORDER BY ID ASC"
    )
    fun observarDelFolio(folioRef: String): Flow<List<GarantiaComandoPendienteEntity>>

    /**
     * "Reintentar" del detalle: los comandos [ids] —detenidos que no dependen
     * de un rechazo— vuelven a `pendiente` y se limpia su error. Sólo toca
     * estado (D3): la clave, el cuerpo y la ruta siguen congelados, así que el
     * reenvío es el mismo comando para el servidor. El orden lo sigue dando el
     * `ID`. El `AND ESTADO = 'detenido'` es la red: un `rechazado` nunca vuelve
     * a la cola por esta puerta, aunque alguien pase su id.
     */
    @Query(
        "UPDATE garantia_comandos_pendientes " +
            "SET ESTADO = 'pendiente', ULTIMO_ERROR = NULL, ACTUALIZADO_EN = :ahora " +
            "WHERE ID IN (:ids) AND ESTADO = 'detenido'"
    )
    suspend fun reactivarDetenidos(ids: List<Long>, ahora: String): Int

    /**
     * "Descartar" del detalle: borra los comandos [ids] —rechazados y los
     * detenidos que dependen de ellos—. Es la única forma en que una fila sale
     * de la cola sin haberse enviado, y sólo la pide el cobrador. Nunca borra
     * un `pendiente` ni un `enviado`.
     */
    @Query(
        "DELETE FROM garantia_comandos_pendientes " +
            "WHERE ID IN (:ids) AND ESTADO IN ('rechazado', 'detenido')"
    )
    suspend fun eliminarSinSalida(ids: List<Long>): Int

    /** Cuántos comandos le quedan a un folio, de cualquier estado. */
    @Query("SELECT COUNT(*) FROM garantia_comandos_pendientes WHERE FOLIO_REF = :folioRef")
    suspend fun cuantosDelFolio(folioRef: String): Int

    /**
     * Propaga el `id` del servidor a todos los comandos que esperaban el folio
     * local [folioRef]. Sólo escribe donde todavía está en `NULL`, para que un
     * reintento no pueda cambiar un id ya resuelto.
     */
    @Query(
        "UPDATE garantia_comandos_pendientes " +
            "SET FOLIO_ID = :folioId, ACTUALIZADO_EN = :ahora " +
            "WHERE FOLIO_REF = :folioRef AND FOLIO_ID IS NULL"
    )
    suspend fun resolverFolio(folioRef: String, folioId: String, ahora: String): Int

    /**
     * El `articulo_ref` del servidor se busca por `clave_idempotencia` en el
     * detalle (D4), nunca por orden ni por fecha. Se propaga a todo comando que
     * use esa misma referencia local.
     */
    @Query(
        "UPDATE garantia_comandos_pendientes " +
            "SET ARTICULO_ID = :articuloId, ACTUALIZADO_EN = :ahora " +
            "WHERE ARTICULO_REF = :articuloRef AND ARTICULO_ID IS NULL"
    )
    suspend fun resolverArticulo(articuloRef: String, articuloId: String, ahora: String): Int

    /** Igual que [resolverArticulo], para el evento que creó una recolección. */
    @Query(
        "UPDATE garantia_comandos_pendientes " +
            "SET EVENTO_ID = :eventoId, ACTUALIZADO_EN = :ahora " +
            "WHERE EVENTO_REF = :eventoRef AND EVENTO_ID IS NULL"
    )
    suspend fun resolverEvento(eventoRef: String, eventoId: String, ahora: String): Int
}
