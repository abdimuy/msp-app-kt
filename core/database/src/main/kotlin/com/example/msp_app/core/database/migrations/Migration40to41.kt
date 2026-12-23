package com.example.msp_app.core.database.migrations

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * v40 → v41: `VENTA_FOLIO` en `garantia_folios_seguidos`. Migración
 * **aditiva**: una columna nueva, anulable y sin valor por omisión.
 *
 * ## Para qué sirve
 *
 * Un folio de garantía se puede abrir desde el detalle de venta sin señal. El
 * teléfono no conoce entonces el `venta_id` del servidor (`DOCTO_PV_ID`; Room
 * guarda el del cargo), así que manda el folio de la venta y el servidor lo
 * resuelve. Esta columna guarda ese folio para reconocer, sin red, qué venta
 * ya tiene una garantía abierta desde este teléfono.
 *
 * Las filas que ya existen quedan con `NULL`: son folios abiertos con
 * `venta_id` o de piso, y ninguno la necesita. No se toca ninguna otra tabla
 * ni se borra nada. Coincide con el `41.json` que exporta Room;
 * `MigracionVentaFolioGarantiasTest` valida el resultado con
 * `runMigrationsAndValidate`.
 */
val MIGRATION_40_41 = object : Migration(40, 41) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `garantia_folios_seguidos` ADD COLUMN `VENTA_FOLIO` TEXT")
    }
}
