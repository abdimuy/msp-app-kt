package com.example.msp_app.core.database.dao.garantiav2

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.msp_app.core.database.entities.garantiav2.GarantiaFolioSeguidoEntity
import kotlinx.coroutines.flow.Flow

/**
 * Los folios que este teléfono abrió o tocó (`garantia_folios_seguidos`).
 *
 * [marcarAbierto] es la bisagra de D4: mientras `FOLIO_ID` esté en `NULL`, los
 * comandos del folio no pueden salir; cuando `abrir_folio` responde, esta fila
 * guarda el `id` del servidor y [GarantiaComandoDao.resolverFolio] se lo pasa a
 * todos los comandos que lo esperaban.
 */
@Dao
interface GarantiaFolioDao {

    /** `REPLACE`: la referencia local es estable, así que reescribir no duplica. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun guardar(folio: GarantiaFolioSeguidoEntity)

    /**
     * Igual que [guardar], pero **no pisa** una fila que ya existe.
     *
     * La usa el alta transaccional del folio. Si el trabajador ya está enviando
     * ese `abrir_folio`, la fila tiene su `FOLIO_ID` y su estado local; un
     * `REPLACE` los volvería a `NULL` y el comando siguiente quedaría esperando
     * un id que el servidor ya había devuelto.
     */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun guardarSiFalta(folio: GarantiaFolioSeguidoEntity)

    /** La bandeja de "mis folios", del más reciente al más viejo. */
    @Query("SELECT * FROM garantia_folios_seguidos ORDER BY ABIERTO_EN DESC")
    suspend fun todos(): List<GarantiaFolioSeguidoEntity>

    @Query("SELECT * FROM garantia_folios_seguidos WHERE ID = :id")
    suspend fun porId(id: String): GarantiaFolioSeguidoEntity?

    @Query("SELECT * FROM garantia_folios_seguidos WHERE FOLIO_ID = :folioId")
    suspend fun porFolioId(folioId: String): GarantiaFolioSeguidoEntity?

    /**
     * El folio ya existe en el servidor. No toca [GarantiaFolioSeguidoEntity.ORIGEN]
     * ni los datos del cliente: sólo resuelve el id y el estado local.
     */
    @Query(
        "UPDATE garantia_folios_seguidos " +
            "SET FOLIO_ID = :folioId, ESTADO_LOCAL = 'abierto', " +
            "ULTIMO_ERROR = NULL, ACTUALIZADO_EN = :ahora " +
            "WHERE ID = :id"
    )
    suspend fun marcarAbierto(id: String, folioId: String, ahora: String)

    /**
     * La venta que se ligó al folio. Toca sólo esas dos columnas: el trabajador
     * de la cola puede marcar el folio abierto al mismo tiempo y no debe
     * perder su `FOLIO_ID` por un reemplazo de la fila entera.
     */
    @Query(
        "UPDATE garantia_folios_seguidos " +
            "SET VENTA_ID = :ventaId, VENTA_FOLIO = :ventaFolio, ACTUALIZADO_EN = :ahora " +
            "WHERE ID = :id"
    )
    suspend fun marcarVenta(id: String, ventaId: Int, ventaFolio: String, ahora: String)

    /** Deshace [marcarVenta] cuando el servidor rechazó la vinculación. */
    @Query(
        "UPDATE garantia_folios_seguidos " +
            "SET VENTA_ID = NULL, VENTA_FOLIO = NULL, ACTUALIZADO_EN = :ahora WHERE ID = :id"
    )
    suspend fun quitarVenta(id: String, ahora: String)

    /** `pendiente_envio`, `abierto` o `rechazado`, con su último error. */
    @Query(
        "UPDATE garantia_folios_seguidos " +
            "SET ESTADO_LOCAL = :estado, ULTIMO_ERROR = :error, ACTUALIZADO_EN = :ahora " +
            "WHERE ID = :id"
    )
    suspend fun marcarEstado(id: String, estado: String, error: String?, ahora: String)

    /**
     * El folio más reciente, no rechazado, que este teléfono abrió para una
     * venta (por su folio). Se observa: la pantalla de la venta cambia de
     * "Abrir" a "Ver" en cuanto el folio se guarda.
     */
    @Query(
        "SELECT * FROM garantia_folios_seguidos " +
            "WHERE CLIENTE_ID = :clienteId AND VENTA_FOLIO = :ventaFolio " +
            "AND ESTADO_LOCAL != 'rechazado' ORDER BY ABIERTO_EN DESC LIMIT 1"
    )
    fun observarDeLaVenta(clienteId: Int, ventaFolio: String): Flow<GarantiaFolioSeguidoEntity?>

    @Query("SELECT COUNT(*) FROM garantia_folios_seguidos WHERE ESTADO_LOCAL = 'pendiente_envio'")
    suspend fun pendientesDeEnvio(): Int

    /**
     * "Descartar" un `abrir` rechazado: el folio nunca existió en el servidor y
     * ya no le queda ningún comando, así que deja de seguirse.
     */
    @Query("DELETE FROM garantia_folios_seguidos WHERE ID = :id")
    suspend fun eliminar(id: String)
}
