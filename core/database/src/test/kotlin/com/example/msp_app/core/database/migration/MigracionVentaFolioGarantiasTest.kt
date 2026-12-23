package com.example.msp_app.core.database.migration

import android.content.Context
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.example.msp_app.core.database.AppDatabase
import com.example.msp_app.core.database.migrations.MIGRATION_40_41
import com.example.msp_app.core.testing.RobolectricTestBase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

private const val VERSION_ANTERIOR = 40
private const val VERSION_NUEVA = 41
private const val MIGRATION_DB = "migration-venta-folio-garantias-test.db"

/**
 * La migración 40→41 agrega `VENTA_FOLIO` a `garantia_folios_seguidos` y no
 * toca nada más.
 *
 * Se afirma:
 * 1. El resultado valida contra el `41.json` de Room.
 * 2. La columna nueva existe, es anulable y las filas previas la traen en `NULL`
 *    con el resto de sus valores intactos (control positivo: hay filas).
 * 3. El SQL de toda otra tabla e índice queda igual.
 * 4. La migración está registrada en el camino real de producción.
 */
class MigracionVentaFolioGarantiasTest : RobolectricTestBase() {

    @get:Rule
    val migrationTestHelper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java
    )

    @Test
    fun `venta folio nace anulable y las filas previas conservan todo lo demas`() {
        val (filasAntes, esquemaAntes) =
            migrationTestHelper.createDatabase(MIGRATION_DB, VERSION_ANTERIOR).use { db ->
                sembrarFolio(db, "folio-1", folioId = "srv-1", clienteId = 7, ventaId = 99)
                sembrarFolio(db, "folio-2", folioId = null, clienteId = null, ventaId = null)
                volcado(db) to esquema(db)
            }
        assertEquals("control positivo: hay filas que comparar", 2, filasAntes.size)

        val migrada = migrationTestHelper.runMigrationsAndValidate(
            MIGRATION_DB,
            VERSION_NUEVA,
            true,
            MIGRATION_40_41
        )
        val columnas = migrada.query("PRAGMA table_info(`garantia_folios_seguidos`)").use { c ->
            buildMap {
                while (c.moveToNext()) {
                    put(
                        c.getString(c.getColumnIndexOrThrow("name")),
                        c.getInt(c.getColumnIndexOrThrow("notnull"))
                    )
                }
            }
        }
        val filasDespues = volcado(migrada)
        val ventaFolios = migrada.query(
            "SELECT VENTA_FOLIO FROM garantia_folios_seguidos"
        ).use { c ->
            buildList { while (c.moveToNext()) add(c.getString(0)) }
        }
        val esquemaDespues = esquema(migrada)
        migrada.close()

        assertTrue("VENTA_FOLIO existe", columnas.containsKey("VENTA_FOLIO"))
        assertEquals("VENTA_FOLIO es anulable", 0, columnas.getValue("VENTA_FOLIO"))
        assertEquals(listOf<String?>(null, null), ventaFolios)
        assertEquals("las filas previas no cambian", filasAntes, filasDespues)
        val sinLaTabla = { m: Map<String, String?> -> m.filterKeys { it != "garantia_folios_seguidos" } }
        assertEquals(
            "ninguna otra tabla ni índice cambia",
            sinLaTabla(esquemaAntes),
            sinLaTabla(esquemaDespues)
        )
    }

    @Test
    fun `venta folio la migracion 40 a 41 esta registrada en el camino real`() {
        migrationTestHelper.createDatabase(MIGRATION_DB, VERSION_ANTERIOR).use { db ->
            sembrarFolio(db, "folio-1", folioId = "srv-1", clienteId = 7, ventaId = 99)
        }
        val context = ApplicationProvider.getApplicationContext<Context>()
        val abierta = AppDatabase.buildDatabase(context, context.getDatabasePath(MIGRATION_DB).path)
            .allowMainThreadQueries()
            .build()
        try {
            val db = abierta.openHelper.writableDatabase
            assertEquals(VERSION_NUEVA, db.version)
            db.execSQL(
                "UPDATE garantia_folios_seguidos SET VENTA_FOLIO = 'ABC-123' WHERE ID = 'folio-1'"
            )
            db.query(
                "SELECT ID, FOLIO_ID, VENTA_ID, VENTA_FOLIO FROM garantia_folios_seguidos"
            ).use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("folio-1", c.getString(0))
                assertEquals("srv-1", c.getString(1))
                assertEquals(99, c.getInt(2))
                assertEquals("ABC-123", c.getString(3))
            }
        } finally {
            abierta.close()
        }
    }

    private fun sembrarFolio(
        db: SupportSQLiteDatabase,
        id: String,
        folioId: String?,
        clienteId: Int?,
        ventaId: Int?
    ) {
        db.execSQL(
            "INSERT INTO garantia_folios_seguidos " +
                "(ID, FOLIO_ID, ORIGEN, CLIENTE_ID, VENTA_ID, ESTADO_LOCAL, ABIERTO_EN, ACTUALIZADO_EN, ULTIMO_ERROR) " +
                "VALUES (?, ?, 'cliente', ?, ?, 'abierto', '2026-12-01T10:00:00Z', '2026-12-01T10:00:00Z', NULL)",
            arrayOf(id, folioId, clienteId, ventaId)
        )
    }

    private fun volcado(db: SupportSQLiteDatabase): List<String> = db.query(
        "SELECT ID || '|' || ifnull(FOLIO_ID,'~') || '|' || ORIGEN || '|' || ifnull(CLIENTE_ID,'~') || '|' || " +
            "ifnull(VENTA_ID,'~') || '|' || ESTADO_LOCAL || '|' || ABIERTO_EN || '|' || ACTUALIZADO_EN " +
            "FROM garantia_folios_seguidos ORDER BY ID"
    ).use { c -> buildList { while (c.moveToNext()) add(c.getString(0)) } }

    private fun esquema(db: SupportSQLiteDatabase): Map<String, String?> = db.query(
        "SELECT name, sql FROM sqlite_master WHERE name NOT LIKE 'sqlite_%' AND name != 'room_master_table'"
    ).use { c -> buildMap { while (c.moveToNext()) put(c.getString(0), c.getString(1)) } }
}
