package com.example.msp_app

import com.example.msp_app.core.visitas.capacidades.CapacidadesDeVisitas
import java.io.File
import java.util.Base64
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Spec visitas §4.2-9 (H15, E-APP-073): Auto Backup no respalda ni transfiere la
 * base de Room, ni las preferencias que solo tienen sentido junto a ESA base.
 *
 * Restaurar `msp_db` en un teléfono reasignado le daría la base de otro cobrador;
 * restaurar `visitas_poda` sin la base deja anotado "ya se reportó hasta X" para
 * filas que este teléfono nunca reportó (`VisitsLocalDataSource.deleteUploadedVisits`
 * poda las resguardadas hasta esa marca).
 *
 * Se quitan los comentarios antes de buscar, para que una exclusión que quedó
 * dentro de un comentario —como en las reglas de ejemplo de Android Studio— no
 * cuente. A propósito sin `DocumentBuilderFactory`: con él, la suite completa de
 * `:app` (una sola JVM) dejó en rojo dos veces cuatro pruebas Robolectric de
 * navegación (`GooglePlayServicesMissingManifestValueException`); sin él, verde.
 * La causa no se aisló.
 */
class ReglasDeRespaldoTest {

    private fun sinComentarios(ruta: String) =
        File(ruta).readText().replace(Regex("""<!--[\s\S]*?-->"""), "")

    private fun reglas(nombre: String) = sinComentarios("src/main/res/xml/$nombre")

    private val atributo = Regex("""([\w:]+)\s*=\s*"([^"]*)"""")

    private fun atributos(texto: String): Map<String, String> =
        atributo.findAll(texto).associate { it.groupValues[1] to it.groupValues[2] }

    /** `<exclude .../>` dentro de [cuerpo], como pares `dominio:ruta`. */
    private fun exclusiones(cuerpo: String): Set<String> =
        Regex("""<exclude\b([^>]*)/>""").findAll(cuerpo).map { m ->
            val attrs = atributos(m.groupValues[1])
            "${attrs["domain"]}:${attrs["path"]}"
        }.toSet()

    /** Cuerpo del único `<nombre>...</nombre>` de [xml]. */
    private fun seccionUnica(xml: String, nombre: String): String {
        val secciones = Regex("""<$nombre\b[^>]*>([\s\S]*?)</$nombre>""").findAll(xml).toList()
        assertEquals("debe haber exactamente un <$nombre>", 1, secciones.size)
        return secciones.single().groupValues[1]
    }

    @Test
    fun `E-APP-073 la base de Room no entra en respaldo en la nube ni en transferencia (API 31+)`() {
        val raiz = reglas("data_extraction_rules.xml")
        for (seccion in listOf("cloud-backup", "device-transfer")) {
            assertTrue(
                "<$seccion> no excluye database:.",
                "database:." in exclusiones(seccionUnica(raiz, seccion))
            )
        }
    }

    @Test
    fun `E-APP-073 API menor a 31 tambien excluye la base`() {
        val raiz = seccionUnica(reglas("backup_rules.xml"), "full-backup-content")
        assertTrue("<full-backup-content> no excluye database:.", "database:." in exclusiones(raiz))
    }

    @Test
    fun `E-APP-073 las marcas de la poda y la conciliacion de visitas no se restauran sin su base`() {
        val marcas = setOf(
            // MemoriaDePodaDeResguardadas.kt (P1 Tarea 12)
            "sharedpref:visitas_poda.xml",
            // UltimaConciliacionDeVisitas.kt (P1 Tarea 13)
            "sharedpref:visitas_conciliacion_ultima.xml",
            // LimitadorDeEstadoDeVisitas.kt (P1 Tarea 14, E-VIS-029)
            "sharedpref:visitas_telemetria.xml"
        )
        exigeEnLasTresSecciones(marcas)
    }

    /**
     * Adenda E-APP-073 (medida con LocalTransport): sin estas exclusiones el
     * teléfono restaurado abre con la sesión del usuario anterior y ofrece
     * "continuar" un borrador de venta viejo.
     *
     * El archivo de la sesión lleva la clave de persistencia de Firebase:
     * `base64url("[DEFAULT]") + "+" + base64url(google_app_id)`, sin relleno. Se
     * calcula desde cada `google-services.json` del repo, así que un proyecto o
     * un sabor nuevo pone esta prueba en rojo hasta que las reglas lo excluyan.
     */
    @Test
    fun `E-APP-073 la sesion de Firebase Auth y el borrador de venta no se restauran`() {
        val sesiones = sesionesDeFirebaseAuth()
        assertTrue("no se encontró ningún google-services.json", sesiones.isNotEmpty())
        exigeEnLasTresSecciones(
            sesiones + setOf(
                // SaleDraftManager.kt: `preferencesDataStore(name = "sale_draft")`
                "file:datastore/sale_draft.preferences_pb",
                // SaleDraftManager.copyImageToPersistentStorage
                "file:draft_images"
            )
        )
    }

    /**
     * Adenda E-APP-073: `DeviceProtectionManager` guarda `authorized_<uid>` en
     * `device_protection.xml`; medido que se restaura en cloud y en d2d. Con la
     * marca restaurada, `AppNavigation` deja pasar sin `AUTHORIZED_DEVICES` (LEÍDO;
     * el salto no se midió). Se excluye de forma conservadora.
     */
    @Test
    fun `E-APP-073 la autorizacion local del dispositivo no se restaura`() {
        exigeEnLasTresSecciones(setOf("sharedpref:device_protection.xml"))
    }

    /**
     * Garantías v2 (encendida en prod desde 2.22.0): fotos, firmas del cliente y
     * lecturas viven en `filesDir/garantias/` (`DirectorioDeGarantias.CARPETA_RAIZ`).
     * Son datos de clientes y sólo valen junto a la base, que no se respalda.
     * `garantias_v2_trabajador.xml` (`PendingGarantiasV2Worker`) cuenta los fallos
     * de la cola de ESA base; restaurado en otro aparato no significa nada.
     */
    @Test
    fun `garantias v2 fotos firmas y estado de la cola no se respaldan ni se transfieren`() {
        exigeEnLasTresSecciones(
            setOf(
                "file:garantias",
                "sharedpref:garantias_v2_trabajador.xml"
            )
        )
    }

    private fun sesionesDeFirebaseAuth(): Set<String> {
        val b64 = Base64.getUrlEncoder().withoutPadding()
        fun clave(texto: String) = b64.encodeToString(texto.toByteArray(Charsets.UTF_8))
        val cliente = Regex(
            """"mobilesdk_app_id"\s*:\s*"([^"]+)"[\s\S]*?"package_name"\s*:\s*"([^"]+)""""
        )
        return (File("src").listFiles() ?: emptyArray())
            .map { File(it, "google-services.json") }
            .filter { it.isFile }
            .flatMap { json -> cliente.findAll(json.readText()).map { it.groupValues } }
            .filter { (_, _, paquete) -> paquete.startsWith("com.example.msp_app") }
            .map { (_, appId, _) ->
                val persistencia = clave("[DEFAULT]") + "+" + clave(appId)
                "sharedpref:com.google.firebase.auth.api.Store.$persistencia.xml"
            }
            .toSet()
    }

    private fun exigeEnLasTresSecciones(requeridas: Set<String>) {
        val api31 = reglas("data_extraction_rules.xml")
        val api24 = reglas("backup_rules.xml")
        val secciones = listOf(
            "cloud-backup" to exclusiones(seccionUnica(api31, "cloud-backup")),
            "device-transfer" to exclusiones(seccionUnica(api31, "device-transfer")),
            "full-backup-content" to exclusiones(seccionUnica(api24, "full-backup-content"))
        )
        for ((nombre, excluidas) in secciones) {
            val faltan = requeridas - excluidas
            assertTrue("<$nombre> no excluye $faltan", faltan.isEmpty())
        }
    }

    /**
     * E-APP-097 (P2 Tarea 15): la capacidad negociada es del servidor al que habla
     * ESTE aparato. Restaurada en otro con su marca de refresco, le mandaría
     * hasta 6 h campos que su servidor quizá rechaza con 422.
     */
    @Test
    fun `E-APP-097 la capacidad negociada de visitas no se restaura en otro aparato`() {
        val marca = "sharedpref:${CapacidadesDeVisitas.PREFS}.xml"
        val api31 = reglas("data_extraction_rules.xml")
        listOf(
            "cloud-backup" to exclusiones(seccionUnica(api31, "cloud-backup")),
            "device-transfer" to exclusiones(seccionUnica(api31, "device-transfer")),
            "full-backup-content" to exclusiones(seccionUnica(reglas("backup_rules.xml"), "full-backup-content"))
        ).forEach { (nombre, excluidas) ->
            assertTrue(
                "<$nombre> no excluye $marca",
                marca in excluidas
            )
        }
    }

    @Test
    fun `E-APP-073 el manifest usa estas dos reglas`() {
        val manifest = sinComentarios("src/main/AndroidManifest.xml")
        val app = Regex("""<application\b([^>]*)>""").findAll(manifest).single().groupValues[1]
        val attrs = atributos(app)
        assertEquals("@xml/data_extraction_rules", attrs["android:dataExtractionRules"])
        assertEquals("@xml/backup_rules", attrs["android:fullBackupContent"])
    }
}
