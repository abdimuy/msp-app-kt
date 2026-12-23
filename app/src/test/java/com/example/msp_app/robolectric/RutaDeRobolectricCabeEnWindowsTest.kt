package com.example.msp_app.robolectric

import com.example.msp_app.BuildConfig
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * Guardia: la ruta más larga que el SQLite nativo de Robolectric abre en una
 * prueba de `:app` cabe en `MAX_PATH` de Windows con el tmpdir que fija el
 * plugin `msp.robolectric.sqlite`.
 *
 * El SQLite nativo abre el archivo con la API Win32 sin el prefijo `\\?\`, así
 * que pasar de 259 caracteres da `SQLiteCantOpenDatabaseException` en
 * `SQLiteConnectionNatives`. Robolectric arma el directorio de cada prueba como
 * `<tmpdir>\robolectric-<Clase_metodo recortado a 120><hasta 20 dígitos>\`; la
 * base más larga medida en `:app` es la de Firestore (la abre `UpdateBanner`
 * del menú), y su diario `-journal` le suma 8.
 *
 * Corre en cualquier sistema operativo: en Mac calcula con el tmpdir que se
 * usaría en Windows, así que se pone roja si alguien quita el plugin o alarga
 * ese directorio. Medido en Mac con un tmpdir largo: las mismas pruebas que
 * fallan en Windows fallan igual, con la misma pila.
 */
class RutaDeRobolectricCabeEnWindowsTest {

    @Test
    fun `la base mas larga de una prueba cabe en MAX_PATH con el tmpdir de Windows`() {
        val tmpWindows = System.getProperty(PROPIEDAD_TMP_WINDOWS)
        assertNotNull("el plugin msp.robolectric.sqlite no pasó $PROPIEDAD_TMP_WINDOWS", tmpWindows)

        val ruta = peorRuta(tmpWindows!!)
        assertTrue("${ruta.length} > $MAX_PATH_WINDOWS: $ruta", ruta.length <= MAX_PATH_WINDOWS)
    }

    @Test
    fun `control positivo, con el TEMP de un usuario de Windows la misma ruta no cabe`() {
        val ruta = peorRuta("""C:\Users\kevin\AppData\Local\Temp""")
        assertTrue("${ruta.length} <= $MAX_PATH_WINDOWS: $ruta", ruta.length > MAX_PATH_WINDOWS)
    }

    @Test
    fun `en Windows la JVM de prueba usa ese tmpdir`() {
        assumeTrue(File.separatorChar == '\\')
        assertEquals(
            File(System.getProperty(PROPIEDAD_TMP_WINDOWS)!!).absolutePath,
            File(System.getProperty("java.io.tmpdir")!!).absolutePath
        )
    }

    private fun peorRuta(tmp: String): String =
        tmp.trimEnd('\\') + "\\robolectric-" + "x".repeat(NOMBRE_MAXIMO) + "9".repeat(DIGITOS_MAXIMOS) +
            "\\" + BuildConfig.APPLICATION_ID + "-dataDir\\databases\\" + BASE_DE_FIRESTORE + "-journal"

    private companion object {
        const val PROPIEDAD_TMP_WINDOWS = "msp.test.tmpdirWindows"

        /** `MAX_PATH` (260) menos el NUL final. */
        const val MAX_PATH_WINDOWS = 259

        /** `RobolectricTestRunner.MAX_DATA_DIR_NAME_LENGTH` en 4.14.1. */
        const val NOMBRE_MAXIMO = 120

        /** `Files.createTempDirectory` agrega `Long.toUnsignedString(random)`: hasta 20 dígitos. */
        const val DIGITOS_MAXIMOS = 20

        /** Nombre medido en `databases/` de una prueba con el `FirebaseApp` de prueba (`stub-project`). */
        const val BASE_DE_FIRESTORE = "firestore.%5BDEFAULT%5D.stub-project.%28default%29"
    }
}
