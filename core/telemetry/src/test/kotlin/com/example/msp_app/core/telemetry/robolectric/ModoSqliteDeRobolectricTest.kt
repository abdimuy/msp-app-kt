package com.example.msp_app.core.telemetry.robolectric

import com.example.msp_app.core.testing.ModoSqliteDeRobolectric
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

/**
 * Guardia: las pruebas de este módulo corren con SQLite **NATIVE** de
 * Robolectric, no con el modo legado (sqlite4java).
 *
 * En Windows, Robolectric 4.14.1 usa LEGACY por defecto, y ahí fallaban de
 * forma intermitente con `SQLiteCantOpenDatabaseException` en
 * `ShadowLegacySQLiteConnection`. El plugin `msp.robolectric.sqlite` fija
 * `robolectric.sqliteMode=NATIVE` en todas las tareas `Test`; si alguien lo
 * quita, o una anotación `@SQLiteMode`/`robolectric.properties` lo pisa, esto
 * se pone rojo en cualquier sistema operativo.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], manifest = Config.NONE, application = android.app.Application::class)
class ModoSqliteDeRobolectricTest {

    @Test
    fun `la propiedad robolectric sqliteMode llega a la JVM de la prueba como NATIVE`() {
        assertEquals("NATIVE", ModoSqliteDeRobolectric.propiedadDelSistema())
    }

    @Test
    fun `Robolectric resuelve el modo SQLite NATIVE`() {
        assertEquals(SQLiteMode.Mode.NATIVE, ModoSqliteDeRobolectric.modoConfigurado())
    }

    @Test
    fun `una sentencia SQL real la atiende la sombra nativa y no la legada`() {
        val pila = ModoSqliteDeRobolectric.pilaDeUnErrorSql()

        assertTrue(pila, pila.contains(ModoSqliteDeRobolectric.SOMBRA_NATIVA))
        assertFalse(pila, pila.contains(ModoSqliteDeRobolectric.SOMBRA_LEGADA))
    }
}
