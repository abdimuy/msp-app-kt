package com.example.msp_app.feature.garantias.data.http

import com.example.msp_app.feature.garantias.domain.ReglasDeEntrega
import com.example.msp_app.feature.garantias.domain.model.CuerpoHttp
import com.example.msp_app.feature.garantias.domain.model.Ubicacion
import java.time.Instant
import okhttp3.Headers
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartReader
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * El cuerpo que viaja se arma siempre igual y el servidor lo puede leer.
 *
 * ## Qué protege
 *
 * Un multipart con boundary aleatorio o un `Content-Type` deducido del archivo
 * harían que el **mismo** comando pareciera otro en el reintento, y el servidor
 * respondería 409 `warranty_idempotency_key_mismatch`. El boundary es fijo y el
 * tipo de la firma también (mutante A9).
 *
 * La prueba no busca textos sueltos: interpreta el cuerpo con
 * `MultipartReader` de OkHttp (equivalente en Kotlin al `mime/multipart` de Go
 * que usa el API). Así una parte sin su línea `--boundary` deja de existir para
 * el lector y la prueba se pone roja.
 */
class CuerpoDeGarantiaTest {

    private val ubicacion = Ubicacion(latitud = 19.4326, longitud = -99.1332)

    @Test
    fun `el multipart de la entrega tiene sus tres campos y la firma`() {
        val datos = CuerpoDeGarantia.datosDeEntrega(
            deviceCreatedAt = "2026-11-13T10:00:00Z",
            ubicacion = ubicacion,
            rutaDeLaFirma = "/data/firmas/firma.png"
        )
        val firma = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A)

        val partes = partes(CuerpoDeGarantia.entrega(datos, firma))

        assertEquals(
            listOf("device_created_at", "gps_lat", "gps_lon", "firma"),
            partes.map { it.nombre }
        )
        assertEquals("2026-11-13T10:00:00Z", partes[0].texto())
        assertEquals("19.4326", partes[1].texto())
        assertEquals("-99.1332", partes[2].texto())

        val firmaParte = partes[3]
        assertEquals("firma.png", firmaParte.archivo)
        assertEquals(ReglasDeEntrega.MIME_DE_LA_FIRMA, firmaParte.tipo)
        assertArrayEquals(firma, firmaParte.bytes)
    }

    @Test
    fun `el multipart de la entrega es byte por byte el mismo en dos armados`() {
        val datos = CuerpoDeGarantia.datosDeEntrega(
            deviceCreatedAt = "2026-11-13T10:00:00Z",
            ubicacion = ubicacion,
            rutaDeLaFirma = "/data/firmas/firma.png"
        )
        val firma = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A)

        val primero = CuerpoDeGarantia.entrega(datos, firma)
        val segundo = CuerpoDeGarantia.entrega(datos, firma)

        assertTrue(primero.bytes.contentEquals(segundo.bytes))
        assertEquals(primero, segundo)
        assertEquals(CuerpoDeGarantia.TIPO_MULTIPART, primero.tipoDeContenido)
    }

    @Test
    fun `el boundary del multipart es fijo y no se sortea`() {
        val datos = CuerpoDeGarantia.datosDeEntrega(
            deviceCreatedAt = "2026-11-13T10:00:00Z",
            ubicacion = ubicacion,
            rutaDeLaFirma = "/data/firmas/firma.png"
        )
        val cuerpo = CuerpoDeGarantia.entrega(datos, byteArrayOf(1, 2, 3))

        assertEquals(
            "multipart/form-data; boundary=${CuerpoDeGarantia.BOUNDARY}",
            cuerpo.tipoDeContenido
        )
        assertEquals(4, partes(cuerpo).size)
    }

    @Test
    fun `la parte de la firma declara image png sin mirar el archivo`() {
        val datos = CuerpoDeGarantia.datosDeEntrega(
            deviceCreatedAt = "2026-11-13T10:00:00Z",
            ubicacion = ubicacion,
            rutaDeLaFirma = "/data/firmas/firma.jpeg"
        )
        val cuerpo = CuerpoDeGarantia.entrega(datos, byteArrayOf(1, 2, 3))

        val firma = partes(cuerpo).single { it.nombre == "firma" }

        assertEquals(ReglasDeEntrega.MIME_DE_LA_FIRMA, firma.tipo)
        assertEquals("image/png", ReglasDeEntrega.MIME_DE_LA_FIRMA)
        assertEquals("firma.png", firma.archivo)
    }

    @Test
    fun `los datos de la entrega sobreviven al json guardado`() {
        val datos = CuerpoDeGarantia.datosDeEntrega(
            deviceCreatedAt = "2026-11-13T10:00:00Z",
            ubicacion = ubicacion,
            rutaDeLaFirma = "/data/firmas/firma.png"
        )

        val recuperados = DatosDeEntrega.deJson(datos.aJson())

        assertEquals(datos, recuperados)
    }

    @Test
    fun `un json de entrega sin firma ni ubicacion se lee con campos nulos y sin fecha falla`() {
        val sinFirma = DatosDeEntrega.deJson("""{"device_created_at":"2026-11-13T10:00:00Z"}""")
        assertEquals("2026-11-13T10:00:00Z", sinFirma?.deviceCreatedAt)
        assertNull(sinFirma?.latitud)
        assertNull(sinFirma?.longitud)
        assertNull(sinFirma?.rutaDeLaFirma)

        assertNull(DatosDeEntrega.deJson("""{}"""))
    }

    @Test
    fun `un json de entrega que no es objeto no se puede leer`() {
        assertNull(DatosDeEntrega.deJson("[]"))
        assertNull(DatosDeEntrega.deJson("no es json"))
    }

    @Test
    fun `la foto tiene una parte archivo con su mime y sus bytes`() {
        val bytes = byteArrayOf(1, 2, 3)

        val partes = partes(CuerpoDeGarantia.imagen(bytes, "image/jpeg"))

        assertEquals(1, partes.size)
        val foto = partes.single()
        assertEquals("archivo", foto.nombre)
        assertEquals("evidencia", foto.archivo)
        assertEquals("image/jpeg", foto.tipo)
        assertArrayEquals(bytes, foto.bytes)
    }

    @Test
    fun `entrega sin firma arma multipart con o sin ubicacion`() {
        val adaptador = CuerposDeCapturaAdapter()
        val instante = Instant.parse("2026-11-13T10:00:00Z")

        val cuerpoConGps = adaptador.entregaSinFirma(instante, ubicacion)
        assertEquals(CuerpoDeGarantia.TIPO_MULTIPART, cuerpoConGps.tipoDeContenido)
        val datosConGps = DatosDeEntrega.deJson(cuerpoConGps.texto)!!
        val partesConGps = partes(CuerpoDeGarantia.entrega(datosConGps))
        assertEquals(
            listOf("device_created_at", "gps_lat", "gps_lon"),
            partesConGps.map { it.nombre }
        )

        val cuerpoSinGps = adaptador.entregaSinFirma(instante, null)
        assertEquals(CuerpoDeGarantia.TIPO_MULTIPART, cuerpoSinGps.tipoDeContenido)
        val datosSinGps = DatosDeEntrega.deJson(cuerpoSinGps.texto)!!
        val partesSinGps = partes(CuerpoDeGarantia.entrega(datosSinGps))
        assertEquals(listOf("device_created_at"), partesSinGps.map { it.nombre })
    }

    /** Las partes del cuerpo, leídas por el mismo parser que usa el API. */
    private fun partes(cuerpo: CuerpoHttp): List<Parte> {
        val response = cuerpo.bytes.toResponseBody(
            cuerpo.tipoDeContenido.toMediaTypeOrNull()
        )
        return MultipartReader(response).use { lector ->
            buildList {
                while (true) {
                    val parte = lector.nextPart() ?: break
                    add(
                        Parte(
                            nombre = parte.headers.nombreDeParte(),
                            archivo = parte.headers.archivoDeParte(),
                            tipo = parte.headers["Content-Type"],
                            bytes = parte.body.readByteArray()
                        )
                    )
                }
            }
        }
    }

    private fun Headers.nombreDeParte(): String? =
        this["Content-Disposition"]?.substringAfter("name=\"", "")?.substringBefore('"')

    private fun Headers.archivoDeParte(): String? =
        this["Content-Disposition"]?.substringAfter("filename=\"", "")?.substringBefore('"')

    private data class Parte(
        val nombre: String?,
        val archivo: String?,
        val tipo: String?,
        val bytes: ByteArray
    ) {
        fun texto(): String = bytes.toString(Charsets.UTF_8)
    }
}
