package buildlogic

import java.io.File
import org.gradle.api.GradleException
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.tasks.testing.Test

/**
 * `msp.robolectric.sqlite` — fuerza el modo SQLite **NATIVE** de Robolectric en
 * **todas** las tareas `Test` del build, en cualquier sistema operativo.
 *
 * ## Por qué hace falta, si en la Mac ya era NATIVE
 *
 * Robolectric 4.14.1 elige el modo por defecto según el sistema operativo
 * (`org.robolectric.plugins.SQLiteModeConfigurer.defaultValue()`):
 * `OsUtil.isWindows()` → `LEGACY` (sqlite4java); cualquier otro → `NATIVE`.
 * O sea que la suite **ya corría en NATIVE en Mac y Linux** y sólo Windows usaba
 * el modo legado, que es donde aparecían los
 * `SQLiteCantOpenDatabaseException` intermitentes en
 * `ShadowLegacySQLiteConnection`. Esto alinea Windows con lo que la Mac ya
 * ejecuta; en Mac no cambia el modo, sólo lo vuelve explícito.
 *
 * ## Por qué la propiedad del sistema y no `robolectric.properties`
 *
 * `SingleValueConfigurer.defaultConfig()` lee `robolectric.sqliteMode` de las
 * propiedades del sistema antes de caer al default por SO. Un
 * `robolectric.properties` se resuelve **por paquete** desde el classpath de
 * pruebas de cada módulo, y `@SQLiteMode` va clase por clase: los dos exigen
 * tocar cada módulo y se olvidan en el próximo. La propiedad del sistema se
 * fija en un solo lugar y le llega a toda JVM de prueba que Gradle forkee.
 *
 * ## Por qué se aplica a la raíz y no dentro de `msp.test`
 *
 * `:app` y `:feature:configuracion` corren Robolectric **sin** aplicar
 * `msp.test`. Colgarlo de `msp.test` los habría dejado fuera, que es
 * exactamente el modo de fallar que este plugin existe para cerrar. Desde la
 * raíz se configuran las tareas `Test` de todos los proyectos, incluidos los
 * que se agreguen después.
 *
 * Una anotación `@SQLiteMode` (o un `robolectric.properties`) en un paquete
 * SÍ le gana a esta propiedad. Hoy no hay ninguno en el repo; la guardia
 * `ModoSqliteDeRobolectricTest` de `:app` y `:core:telemetry` se pone roja si
 * el modo efectivo deja de ser NATIVE.
 *
 * ## Por qué en Windows también mueve `java.io.tmpdir`
 *
 * El SQLite nativo de Robolectric abre el archivo con la API Win32 sin el
 * prefijo `\\?\`, así que en Windows no puede pasar de `MAX_PATH` (259
 * caracteres); Java sí puede, por eso el directorio se crea y el `open`
 * truena con `SQLiteCantOpenDatabaseException` en `SQLiteConnectionNatives`.
 * Robolectric arma el directorio de datos de cada prueba como
 * `<java.io.tmpdir>\robolectric-<Clase_metodo, hasta 120><hasta 20 dígitos>\
 * <paquete>-dataDir\...`; con el `%TEMP%` de un usuario
 * (`C:\Users\<u>\AppData\Local\Temp`) las pruebas de nombre largo se pasan y
 * fallan siempre las mismas (`DurableTelemetryQueueTest`), y la base de
 * Firestore —que se abre en su propio hilo— revienta en la prueba que esté
 * corriendo (`AsyncQueue`) y deja a las siguientes en `AppNotIdleException`.
 * Con un tmpdir en la raíz de la unidad la ruta más larga medida (la base de
 * Firestore de `:app` más `-journal`) cabe justa; la guardia
 * `RutaDeRobolectricCabeEnWindowsTest` de `:app` se pone roja si deja de caber.
 * Se puede cambiar con `-Pmsp.test.tmpdirWindows=...`.
 */
class RobolectricSqliteNativoConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        if (target != target.rootProject) {
            throw GradleException(
                "msp.robolectric.sqlite se aplica sólo a la raíz: configura las tareas " +
                    "Test de todos los proyectos. Aplicado en ${target.path}."
            )
        }
        val enWindows = System.getProperty("os.name").orEmpty().startsWith("Windows")
        val tmpWindows = target.providers.gradleProperty(PROPIEDAD_TMP_WINDOWS)
            .orElse(
                target.providers.environmentVariable("SystemDrive").orElse("C:")
                    .map { unidad -> "$unidad\\r" }
            )
            .get()
        target.allprojects.forEach { proyecto ->
            proyecto.tasks.withType(Test::class.java).configureEach {
                systemProperty(PROPIEDAD_SQLITE_MODE, MODO_NATIVO)
                // Llega en todo sistema operativo para que la guardia mida el presupuesto en Mac.
                systemProperty(PROPIEDAD_TMP_WINDOWS, tmpWindows)
                if (enWindows) {
                    val directorio = File(tmpWindows)
                    doFirst { directorio.mkdirs() }
                    systemProperty("java.io.tmpdir", directorio.path)
                }
            }
        }
    }

    companion object {
        /** Nombre que arma `SingleValueConfigurer`: `"robolectric." + "sqliteMode"`. */
        const val PROPIEDAD_SQLITE_MODE = "robolectric.sqliteMode"

        /** Valor de `org.robolectric.annotation.SQLiteMode.Mode.NATIVE`. */
        const val MODO_NATIVO = "NATIVE"

        /** Propiedad de Gradle y del sistema con el tmpdir corto que usan las pruebas en Windows. */
        const val PROPIEDAD_TMP_WINDOWS = "msp.test.tmpdirWindows"
    }
}
