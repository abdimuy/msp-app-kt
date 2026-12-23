package com.example.msp_app.core.database.migration

import android.content.Context
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.example.msp_app.core.database.AppDatabase
import com.example.msp_app.core.database.migrations.MIGRATION_39_40
import com.example.msp_app.core.testing.RobolectricTestBase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Las dos versiones entre las que corre la migración de garantías v2: 39→40. */
private const val VERSION_ANTERIOR = 39
private const val VERSION_NUEVA = 40

/** La versión a la que llega el camino real de producción hoy (la 40→41 va después). */
private const val VERSION_ACTUAL = 41
private val MIGRACION_NUEVA = MIGRATION_39_40

/** Tablas de usuario de la versión anterior (las de 39.json, la base de la flota 2.21.0). */
private const val TABLAS_ANTES = 30
private const val MIGRATION_DB = "migration-garantias-v2-test.db"

/** Columnas esperadas, en el orden que las declara la migración (y el 40.json). */
private val COLUMNAS_ESPERADAS: Map<String, List<String>> = mapOf(
    "garantia_catalogos_cache" to listOf("ID", "CUERPO", "ACTUALIZADO_EN"),
    "garantia_comandos_pendientes" to listOf(
        "ID", "CLAVE", "OPERACION", "METODO", "RUTA", "CUERPO", "CONTENT_TYPE",
        "DEVICE_CREATED_AT", "ESTADO", "ULTIMO_ERROR", "FOLIO_REF", "FOLIO_ID",
        "ARTICULO_REF", "ARTICULO_ID", "EVENTO_REF", "EVENTO_ID", "INTENTOS",
        "CREADO_EN", "ACTUALIZADO_EN"
    ),
    "garantia_folios_seguidos" to listOf(
        "ID", "FOLIO_ID", "ORIGEN", "CLIENTE_ID", "VENTA_ID", "ESTADO_LOCAL",
        "ABIERTO_EN", "ACTUALIZADO_EN", "ULTIMO_ERROR"
    ),
    "garantia_fotos_pendientes" to listOf(
        "CLAVE", "COMANDO_ID", "FOLIO_REF", "FOLIO_ID", "EVENTO_REF", "EVENTO_ID",
        "RUTA_ARCHIVO", "MIME", "ESTADO", "INTENTOS", "ULTIMO_ERROR", "CREADO_EN",
        "ACTUALIZADO_EN", "SUBIDA_EN"
    )
)
private val TABLAS_NUEVAS = COLUMNAS_ESPERADAS.keys.sorted()

/** Índice → (columna, ¿único?). Los autoíndices de las llaves primarias no cuentan. */
private val INDICES_ESPERADOS: Map<String, Pair<String, Boolean>> = mapOf(
    "index_garantia_folios_seguidos_FOLIO_ID" to ("FOLIO_ID" to true),
    "index_garantia_folios_seguidos_ESTADO_LOCAL" to ("ESTADO_LOCAL" to false),
    "index_garantia_folios_seguidos_ABIERTO_EN" to ("ABIERTO_EN" to false),
    "index_garantia_comandos_pendientes_CLAVE" to ("CLAVE" to true),
    "index_garantia_comandos_pendientes_ESTADO" to ("ESTADO" to false),
    "index_garantia_comandos_pendientes_FOLIO_REF" to ("FOLIO_REF" to false),
    "index_garantia_comandos_pendientes_FOLIO_ID" to ("FOLIO_ID" to false),
    "index_garantia_comandos_pendientes_ARTICULO_REF" to ("ARTICULO_REF" to false),
    "index_garantia_comandos_pendientes_EVENTO_REF" to ("EVENTO_REF" to false),
    "index_garantia_fotos_pendientes_ESTADO" to ("ESTADO" to false),
    "index_garantia_fotos_pendientes_FOLIO_REF" to ("FOLIO_REF" to false),
    "index_garantia_fotos_pendientes_FOLIO_ID" to ("FOLIO_ID" to false),
    "index_garantia_fotos_pendientes_EVENTO_REF" to ("EVENTO_REF" to false),
    "index_garantia_fotos_pendientes_EVENTO_ID" to ("EVENTO_ID" to false),
    "index_garantia_fotos_pendientes_COMANDO_ID" to ("COMANDO_ID" to false)
)

/**
 * La migración 39→40 crea las cuatro tablas de la captura de garantías v2,
 * vacías, y no toca nada más. Es el salto que da cada teléfono de la flota
 * (2.21.0, base v39) al instalar la versión que trae garantías v2.
 *
 * Se afirma:
 * 1. El resultado valida contra el `40.json` de Room (`runMigrationsAndValidate`).
 * 2. Cada tabla nueva tiene EXACTAMENTE las columnas esperadas y cada índice
 *    esperado existe sobre su columna con su unicidad.
 * 3. Cada fila preexistente de cada tabla (`Payment`, `sales`, `Visit`,
 *    `local_sale`…) queda byte-idéntica (`rowid`, `typeof`, `quote`) y el SQL
 *    de toda tabla e índice previo no cambia.
 * 4. La migración está registrada en el camino REAL de producción
 *    (`AppDatabase.buildDatabase`) y por ahí pagos, ventas y visitas sobreviven.
 */
class MigracionGarantiasV2Test : RobolectricTestBase() {

    @get:Rule
    val migrationTestHelper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java
    )

    @Test
    fun `garantias v2 nacen las cuatro tablas vacias con sus columnas e indices y validan contra Room`() {
        migrationTestHelper.createDatabase(MIGRATION_DB, VERSION_ANTERIOR).close()

        val migrada = migrationTestHelper.runMigrationsAndValidate(
            MIGRATION_DB,
            VERSION_NUEVA,
            true,
            MIGRACION_NUEVA
        )
        val conteos = TABLAS_NUEVAS.associateWith { t ->
            migrada.query("SELECT COUNT(*) FROM `$t`").use {
                it.moveToFirst()
                it.getInt(0)
            }
        }
        val columnas = TABLAS_NUEVAS.associateWith { columnas(migrada, it) }
        val indices = TABLAS_NUEVAS.flatMap { indicesDe(migrada, it).entries }
            .associate { it.key to it.value }
        migrada.close()

        assertEquals(TABLAS_NUEVAS.associateWith { 0 }, conteos)
        assertEquals(COLUMNAS_ESPERADAS.toSortedMap(), columnas.toSortedMap())
        assertEquals(INDICES_ESPERADOS.toSortedMap(), indices.toSortedMap())
    }

    @Test
    fun `garantias v2 ninguna fila ni tabla previa cambia y solo nacen las cuatro tablas`() {
        val (columnasAntes, filasAntes, sqlAntes) =
            migrationTestHelper.createDatabase(MIGRATION_DB, VERSION_ANTERIOR).use { db ->
                val tablas = tablasDeUsuario(db)
                tablas.sortedBy { conLlaveForanea(db, it) }.forEach { sembrar(db, it) }
                Triple(
                    tablas.associateWith { columnas(db, it) },
                    tablas.associateWith { volcado(db, it, columnas(db, it)) },
                    esquema(db)
                )
            }
        // Control positivo: el volcado ve filas en CADA tabla previa, incluidas las de dinero.
        assertEquals(TABLAS_ANTES, columnasAntes.size)
        assertTrue(
            columnasAntes.keys.containsAll(listOf("Payment", "sales", "Visit", "local_sale"))
        )
        assertTrue(
            "hay filas que comparar en cada tabla ${filasAntes.mapValues { it.value.size }}",
            filasAntes.values.all { it.size == FILAS }
        )

        val migrada = migrationTestHelper.runMigrationsAndValidate(
            MIGRATION_DB,
            VERSION_NUEVA,
            true,
            MIGRACION_NUEVA
        )
        val filasDespues = columnasAntes.mapValues { (t, cols) -> volcado(migrada, t, cols) }
        val columnasDespues = columnasAntes.mapValues { (t, _) -> columnas(migrada, t) }
        val sqlDespues = esquema(migrada)
        val tablasDespues = tablasDeUsuario(migrada)
        migrada.close()

        assertEquals(filasAntes, filasDespues)
        assertEquals("ninguna tabla previa gana columnas", columnasAntes, columnasDespues)
        assertEquals((columnasAntes.keys + TABLAS_NUEVAS).sorted(), tablasDespues)
        assertEquals(
            "el SQL de toda tabla e índice previo queda igual",
            sqlAntes,
            sqlDespues.filterKeys { it in sqlAntes.keys }
        )
    }

    /** Camino real de producción: `buildDatabase` debe tener registrada la migración 39→40. */
    @Test
    fun `garantias v2 la migracion 39 a 40 esta registrada y pagos ventas y visitas sobreviven`() {
        val tablasDeDinero = listOf("Payment", "sales", "Visit", "local_sale")
        val antes = migrationTestHelper.createDatabase(MIGRATION_DB, VERSION_ANTERIOR).use { db ->
            tablasDeDinero.sortedBy { conLlaveForanea(db, it) }.forEach { sembrar(db, it) }
            tablasDeDinero.associateWith { volcado(db, it, columnas(db, it)) }
        }
        assertTrue("control positivo: hay filas sembradas", antes.values.all { it.size == FILAS })
        val context = ApplicationProvider.getApplicationContext<Context>()
        val abierta = AppDatabase.buildDatabase(context, context.getDatabasePath(MIGRATION_DB).path)
            .allowMainThreadQueries()
            .build()
        try {
            val db = abierta.openHelper.readableDatabase
            assertEquals(VERSION_ACTUAL, db.version)
            tablasDeDinero.forEach { tabla ->
                assertEquals(
                    "$tabla sobrevive byte a byte",
                    antes.getValue(tabla),
                    volcado(db, tabla, antes.getValue(tabla).first().keys.filter { it != "rowid" })
                )
            }
            assertTrue(tablasDeUsuario(db).containsAll(TABLAS_NUEVAS))
        } finally {
            abierta.close()
        }
    }

    // ─── siembra ──────────────────────────────────────────────────────────────

    /** Siembra por nombre y tipo; las anulables alternan con NULL. */
    private fun sembrar(db: SupportSQLiteDatabase, tabla: String) {
        val info = db.query("PRAGMA table_info(`$tabla`)").use { c ->
            buildList {
                while (c.moveToNext()) {
                    add(
                        Triple(
                            c.getString(c.getColumnIndexOrThrow("name")),
                            c.getString(c.getColumnIndexOrThrow("type")).uppercase(),
                            c.getInt(c.getColumnIndexOrThrow("notnull")) == 1
                        )
                    )
                }
            }
        }
        repeat(FILAS) { i ->
            val valores = info.map { (nombre, tipo, notNull) ->
                when {
                    nombre == "ID" && tipo == "TEXT" -> "$tabla-$i-7f3c2a10-5b1e-4c7a-9d2f"
                    !notNull && i % 2 == 1 -> null
                    nombre == "GUARDADO_EN_MICROSIP" -> i % 2
                    tipo.startsWith("INT") -> 2991009L + i
                    tipo == "REAL" -> 150.25 + i
                    else -> "López Núñez $nombre $i"
                }
            }
            db.execSQL(
                "INSERT INTO `$tabla` (${info.joinToString { "`${it.first}`" }}) " +
                    "VALUES (${info.joinToString { "?" }})",
                valores.toTypedArray()
            )
        }
    }

    private fun conLlaveForanea(db: SupportSQLiteDatabase, tabla: String): Boolean =
        db.query("PRAGMA foreign_key_list(`$tabla`)").use { it.count > 0 }

    // ─── esquema ──────────────────────────────────────────────────────────────

    /** Índices nombrados de la tabla → (única columna, ¿único?); omite los `sqlite_autoindex_*`. */
    private fun indicesDe(
        db: SupportSQLiteDatabase,
        tabla: String
    ): Map<String, Pair<String, Boolean>> {
        val lista = db.query("PRAGMA index_list(`$tabla`)").use { c ->
            buildList {
                while (c.moveToNext()) {
                    val nombre = c.getString(c.getColumnIndexOrThrow("name"))
                    val unico = c.getInt(c.getColumnIndexOrThrow("unique")) == 1
                    if (!nombre.startsWith("sqlite_autoindex")) add(nombre to unico)
                }
            }
        }
        return lista.associate { (nombre, unico) ->
            val cols = db.query("PRAGMA index_info(`$nombre`)").use { c ->
                buildList {
                    while (c.moveToNext()) add(
                        c.getString(c.getColumnIndexOrThrow("name"))
                    )
                }
            }
            nombre to (cols.joinToString(",") to unico)
        }
    }

    // ─── volcado byte a byte ───────────────────────────────────────────────────

    private fun tablasDeUsuario(db: SupportSQLiteDatabase): List<String> = db.query(
        "SELECT name FROM sqlite_master WHERE type = 'table' AND name NOT LIKE 'sqlite_%' " +
            "AND name NOT IN ('android_metadata', 'room_master_table') ORDER BY name"
    ).use { c -> buildList { while (c.moveToNext()) add(c.getString(0)) } }

    private fun esquema(db: SupportSQLiteDatabase): Map<String, String?> = db.query(
        "SELECT name, sql FROM sqlite_master WHERE name NOT LIKE 'sqlite_%' AND name != 'room_master_table'"
    ).use { c -> buildMap { while (c.moveToNext()) put(c.getString(0), c.getString(1)) } }

    private fun columnas(db: SupportSQLiteDatabase, tabla: String): List<String> =
        db.query("PRAGMA table_info(`$tabla`)").use { c ->
            buildList { while (c.moveToNext()) add(c.getString(c.getColumnIndexOrThrow("name"))) }
        }

    /** Cada fila como columna → `typeof:quote`, más `rowid`, en orden de `rowid`. */
    private fun volcado(
        db: SupportSQLiteDatabase,
        tabla: String,
        cols: List<String>
    ): List<Map<String, String>> {
        val datos = cols.filter { it != "rowid" }
        val select = (listOf("rowid") + datos.map { "typeof(`$it`) || ':' || quote(`$it`)" })
            .joinToString()
        return db.query("SELECT $select FROM `$tabla` ORDER BY rowid").use { c ->
            buildList {
                while (c.moveToNext()) {
                    add(
                        buildMap {
                            put("rowid", c.getString(0))
                            datos.forEachIndexed { i, col -> put(col, c.getString(i + 1)) }
                        }
                    )
                }
            }
        }
    }

    private companion object {
        const val FILAS = 4
    }
}
