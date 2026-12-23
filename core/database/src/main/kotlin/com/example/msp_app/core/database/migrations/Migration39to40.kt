package com.example.msp_app.core.database.migrations

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * v39 → v40: las cuatro tablas de la captura de garantías v2. Migración
 * **aditiva**: crea tablas e índices nuevos y no toca ninguna existente.
 *
 * ## Por qué es 39→40
 *
 * Nació como `MIGRATION_33_34` en la rama `feat/garantias-captura`, abierta
 * cuando `main` seguía en la 33. La flota corre la 2.21.0 con la base en la
 * 39, y en esa versión las migraciones 33→34 … 38→39 son OTRAS (diagnóstico
 * de envío, agenda de zona, capturas en curso, P3 y ubicación). Una versión
 * ya publicada no se reutiliza, así que al integrarse sobre la 2.21.0 se
 * renumera a la siguiente libre: 39→40. El SQL es idéntico al de la 33→34
 * original.
 *
 * ## Qué crea
 *
 * - `garantia_folios_seguidos`: los folios que este teléfono abrió o tocó.
 * - `garantia_comandos_pendientes`: la cola de comandos con su clave, su
 *   cuerpo serializado y su hora congelada (D3).
 * - `garantia_fotos_pendientes`: las fotos, cada una con su propia clave.
 * - `garantia_catalogos_cache`: la copia del catálogo de acciones.
 *
 * Los `CREATE` coinciden con el `40.json` que exporta Room
 * (`:core:database:kspDebugKotlin`). `MigracionGarantiasV2Test` valida el
 * resultado con `runMigrationsAndValidate`, así que un desajuste entre esta
 * migración y las entidades se pone rojo antes de llegar a un teléfono.
 *
 * Nada de `DROP`, `ALTER COLUMN`, cambios de llave ni
 * `fallbackToDestructiveMigration`: las filas que el cobrador ya tiene en el
 * teléfono no se tocan.
 */
val MIGRATION_39_40 = object : Migration(39, 40) {
    override fun migrate(db: SupportSQLiteDatabase) {
        crearFoliosSeguidos(db)
        crearComandosPendientes(db)
        crearFotosPendientes(db)
        crearCatalogosCache(db)
    }

    /** Los folios que este teléfono abrió o tocó; la bandeja de "mis folios". */
    private fun crearFoliosSeguidos(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `garantia_folios_seguidos` (" +
                "`ID` TEXT NOT NULL, " +
                "`FOLIO_ID` TEXT, " +
                "`ORIGEN` TEXT NOT NULL, " +
                "`CLIENTE_ID` INTEGER, " +
                "`VENTA_ID` INTEGER, " +
                "`ESTADO_LOCAL` TEXT NOT NULL, " +
                "`ABIERTO_EN` TEXT NOT NULL, " +
                "`ACTUALIZADO_EN` TEXT NOT NULL, " +
                "`ULTIMO_ERROR` TEXT, " +
                "PRIMARY KEY(`ID`))"
        )
        db.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_garantia_folios_seguidos_FOLIO_ID` " +
                "ON `garantia_folios_seguidos` (`FOLIO_ID`)"
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_garantia_folios_seguidos_ESTADO_LOCAL` " +
                "ON `garantia_folios_seguidos` (`ESTADO_LOCAL`)"
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_garantia_folios_seguidos_ABIERTO_EN` " +
                "ON `garantia_folios_seguidos` (`ABIERTO_EN`)"
        )
    }

    /**
     * La cola de comandos. `CLAVE` es única porque es la `Idempotency-Key` que
     * el servidor exige estable; `FOLIO_REF`/`ARTICULO_REF`/`EVENTO_REF` llevan
     * índice porque el trabajador propaga ids filtrando por ellas.
     */
    private fun crearComandosPendientes(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `garantia_comandos_pendientes` (" +
                "`ID` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`CLAVE` TEXT NOT NULL, " +
                "`OPERACION` TEXT NOT NULL, " +
                "`METODO` TEXT NOT NULL, " +
                "`RUTA` TEXT NOT NULL, " +
                "`CUERPO` TEXT, " +
                "`CONTENT_TYPE` TEXT, " +
                "`DEVICE_CREATED_AT` TEXT NOT NULL, " +
                "`ESTADO` TEXT NOT NULL, " +
                "`ULTIMO_ERROR` TEXT, " +
                "`FOLIO_REF` TEXT, " +
                "`FOLIO_ID` TEXT, " +
                "`ARTICULO_REF` TEXT, " +
                "`ARTICULO_ID` TEXT, " +
                "`EVENTO_REF` TEXT, " +
                "`EVENTO_ID` TEXT, " +
                "`INTENTOS` INTEGER NOT NULL, " +
                "`CREADO_EN` TEXT NOT NULL, " +
                "`ACTUALIZADO_EN` TEXT NOT NULL)"
        )
        db.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_garantia_comandos_pendientes_CLAVE` " +
                "ON `garantia_comandos_pendientes` (`CLAVE`)"
        )
        listOf("ESTADO", "FOLIO_REF", "FOLIO_ID", "ARTICULO_REF", "EVENTO_REF").forEach { columna ->
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_garantia_comandos_pendientes_$columna` " +
                    "ON `garantia_comandos_pendientes` (`$columna`)"
            )
        }
    }

    /** Las fotos: la clave es la de la imagen, y esperan a tener su evento. */
    private fun crearFotosPendientes(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `garantia_fotos_pendientes` (" +
                "`CLAVE` TEXT NOT NULL, " +
                "`COMANDO_ID` INTEGER, " +
                "`FOLIO_REF` TEXT, " +
                "`FOLIO_ID` TEXT, " +
                "`EVENTO_REF` TEXT, " +
                "`EVENTO_ID` TEXT, " +
                "`RUTA_ARCHIVO` TEXT NOT NULL, " +
                "`MIME` TEXT NOT NULL, " +
                "`ESTADO` TEXT NOT NULL, " +
                "`INTENTOS` INTEGER NOT NULL, " +
                "`ULTIMO_ERROR` TEXT, " +
                "`CREADO_EN` TEXT NOT NULL, " +
                "`ACTUALIZADO_EN` TEXT NOT NULL, " +
                "`SUBIDA_EN` TEXT, " +
                "PRIMARY KEY(`CLAVE`))"
        )
        listOf("ESTADO", "FOLIO_REF", "FOLIO_ID", "EVENTO_REF", "EVENTO_ID", "COMANDO_ID")
            .forEach { columna ->
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_garantia_fotos_pendientes_$columna` " +
                        "ON `garantia_fotos_pendientes` (`$columna`)"
                )
            }
    }

    /** El catálogo es un documento único: una sola fila, sin índices extra. */
    private fun crearCatalogosCache(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `garantia_catalogos_cache` (" +
                "`ID` INTEGER NOT NULL, " +
                "`CUERPO` TEXT NOT NULL, " +
                "`ACTUALIZADO_EN` TEXT NOT NULL, " +
                "PRIMARY KEY(`ID`))"
        )
    }
}
