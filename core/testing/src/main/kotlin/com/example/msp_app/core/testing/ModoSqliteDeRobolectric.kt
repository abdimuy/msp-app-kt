package com.example.msp_app.core.testing

import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import org.robolectric.annotation.SQLiteMode
import org.robolectric.config.ConfigurationRegistry

/**
 * Lecturas para la guardia del modo SQLite de Robolectric
 * (`ModoSqliteDeRobolectricTest` en `:app` y `:core:telemetry`).
 *
 * El modo lo fija el plugin `msp.robolectric.sqlite` de `build-logic` con la
 * propiedad del sistema `robolectric.sqliteMode=NATIVE`. Se miden tres cosas
 * distintas, porque cada una puede fallar sola:
 *
 * 1. [propiedadDelSistema] — que la propiedad llegó a la JVM de la prueba. En
 *    Mac el default ya es NATIVE, así que sin esta lectura la guardia pasaría
 *    en Mac aunque el plugin no existiera, y no protegería a Windows.
 * 2. [modoConfigurado] — el modo que Robolectric resolvió para esta prueba
 *    (lo que consulta `SQLiteShadowPicker` para elegir la sombra).
 * 3. [pilaDeUnErrorSql] — evidencia de ejecución: la pila de un error real de
 *    SQLite, donde aparece la sombra que de verdad atendió la llamada
 *    (`ShadowNativeSQLiteConnection` o `ShadowLegacySQLiteConnection`).
 */
object ModoSqliteDeRobolectric {
    const val PROPIEDAD = "robolectric.sqliteMode"
    const val SOMBRA_NATIVA = "org.robolectric.shadows.ShadowNativeSQLiteConnection"
    const val SOMBRA_LEGADA = "org.robolectric.shadows.ShadowLegacySQLiteConnection"

    fun propiedadDelSistema(): String? = System.getProperty(PROPIEDAD)

    fun modoConfigurado(): SQLiteMode.Mode = ConfigurationRegistry.get(SQLiteMode.Mode::class.java)

    /** Abre una base en memoria, ejecuta SQL inválido y devuelve la pila del error. */
    fun pilaDeUnErrorSql(): String {
        val db = SQLiteDatabase.create(null)
        try {
            db.execSQL("ESTO NO ES SQL")
        } catch (e: SQLiteException) {
            return e.stackTraceToString()
        } finally {
            db.close()
        }
        error("SQLite aceptó una sentencia inválida: la guardia no puede medir nada")
    }
}
