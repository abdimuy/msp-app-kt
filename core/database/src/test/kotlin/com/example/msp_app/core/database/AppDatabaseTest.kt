package com.example.msp_app.core.database

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.msp_app.core.testing.RobolectricTestBase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Prueba trivial post-hoist: [AppDatabase] compila y vive en `:core:database`,
 * y reporta la version de esquema vigente (v40 —la 39->40 crea las cuatro tablas de la captura de
 * garantías v2, ver el KDoc de `MIGRATION_39_40`; antes v39 —la 38->39 crea `ubicacion_de_captura`, E-APP-145; antes v38 —la 37->38 crea
 * `tarea_zona`, `tareas_sync_state`, `aviso_emitido` y `aviso_programado`, E-APP-121;
 * antes v37 —la 36->37 crea
 * `capturas_en_curso`, E-APP-084; la 35->36 es de visitas P2, E-APP-080—;
 * antes v35 —la 34->35 agrega
 * `Visit.CONFIRMADA_EN`/`RESGUARDADA_EN`, spec visitas §4.2-7—; antes v34
 * —la 33->34 solo crea `envio_diagnostico`, E-APP-063—; antes v33, cuatro migraciones en cadena:
 * la 29->30 —la unica del plan `pagos-y-visitas`— agrego cinco columnas
 * nullable a `Visit` (promesa y cita) y cinco tablas nuevas (comprobantes de
 * visita y de pago, recomendaciones, y las dos mitades de la ficha del
 * cliente); la 30->31 agrego el candado unico de la fila
 * —`CLAIM_ID`/`CLAIM_KIND`/`CLAIMED_AT`/`REVISION`/`CORRECCION_NO_ENVIADA`/
 * `REVISION_POSTEADA` en `local_sale`— para el plan "Corregir una venta antes
 * de que suba" (nivel 1); la 31->32 agrego el estado del servidor y la cola
 * de correcciones remotas —`SERVER_SITUACION`/`SERVER_SINCRONIZACION`/
 * `SERVER_VERSION`/`SERVER_STATE_AT`/`CORRECCION_REMOTA_PENDIENTE`/
 * `CORRECCION_REMOTA_ESTADO`/`REVISION_REMOTA_ENVIADA`— para el plan
 * "Corregir una venta DESPUES de que subio" (nivel 2); la 32->33 agrego
 * `NOMBRE_NORMALIZADO` a `cliente` para el buscador de la Nueva Venta (ver el
 * KDoc de `MIGRATION_32_33`). La 30->31 nacio como 29->30 en su rama y se
 * renumero al integrarse (ver el KDoc de `MIGRATION_30_31`); la 32->33 nacio
 * como 31->32 en la suya y se renumero por el mismo motivo (ver el KDoc de
 * `MIGRATION_32_33`).
 */
class AppDatabaseTest : RobolectricTestBase() {

    @Test
    fun `AppDatabase se instancia in-memory y reporta version 40`() {
        val db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AppDatabase::class.java
        )
            .allowMainThreadQueries()
            .build()

        try {
            assertEquals(40, db.openHelper.readableDatabase.version)
        } finally {
            db.close()
        }
    }

    /**
     * Important #3 de la ronda 2 de revisión: sin `@ColumnInfo(defaultValue
     * = "0")` en `LocalSaleEntity.REVISION`, una instalación NUEVA (que usa
     * el `CREATE TABLE` que Room genera de la entidad — el camino que este
     * test ejercita, NO la migración) declararía `REVISION INTEGER NOT
     * NULL` SIN `DEFAULT 0`, mientras que una instalación MIGRADA (vía el
     * `ALTER TABLE ... DEFAULT 0` de `MIGRATION_30_31`) sí lo tendría — dos
     * esquemas distintos que ninguna prueba de migración puede ver, porque
     * esas solo comparan contra lo que la entidad declara. Esta prueba mira
     * el `PRAGMA` real de una base nueva, no el de una migrada.
     */
    @Test
    fun `una instalacion nueva declara REVISION con DEFAULT 0, igual que una migrada`() {
        val db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AppDatabase::class.java
        )
            .allowMainThreadQueries()
            .build()

        try {
            assertColumnHasDefaultZero(db, "REVISION")
        } finally {
            db.close()
        }
    }

    /**
     * Ronda 3 de revisión: mismo argumento que `REVISION`, aplicado a la
     * columna nueva `CORRECCION_NO_ENVIADA` — una instalación nueva y una
     * migrada deben declarar el mismo `DEFAULT 0`.
     */
    @Test
    fun `una instalacion nueva declara CORRECCION_NO_ENVIADA con DEFAULT 0, igual que una migrada`() {
        val db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AppDatabase::class.java
        )
            .allowMainThreadQueries()
            .build()

        try {
            assertColumnHasDefaultZero(db, "CORRECCION_NO_ENVIADA")
        } finally {
            db.close()
        }
    }

    /**
     * Nivel 2, Task A1: mismo argumento que `REVISION`/`CORRECCION_NO_ENVIADA`,
     * aplicado a la columna nueva `CORRECCION_REMOTA_PENDIENTE` — una
     * instalación nueva y una migrada deben declarar el mismo `DEFAULT 0`.
     */
    @Test
    fun `una instalacion nueva declara CORRECCION_REMOTA_PENDIENTE con DEFAULT 0, igual que una migrada`() {
        val db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AppDatabase::class.java
        )
            .allowMainThreadQueries()
            .build()

        try {
            assertColumnHasDefaultZero(db, "CORRECCION_REMOTA_PENDIENTE")
        } finally {
            db.close()
        }
    }

    private fun assertColumnHasDefaultZero(db: AppDatabase, columnName: String) {
        db.openHelper.readableDatabase.query("PRAGMA table_info(local_sale)").use { cursor ->
            var seen = false
            while (cursor.moveToNext()) {
                if (cursor.getString(cursor.getColumnIndexOrThrow("name")) != columnName) continue
                seen = true
                assertEquals(
                    "una instalacion nueva debe declarar el mismo DEFAULT 0 que la migracion",
                    "0",
                    cursor.getString(cursor.getColumnIndexOrThrow("dflt_value"))
                )
            }
            assertTrue("la columna $columnName debe existir en una instalacion nueva", seen)
        }
    }
}
