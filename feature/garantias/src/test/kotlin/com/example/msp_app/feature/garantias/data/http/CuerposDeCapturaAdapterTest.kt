package com.example.msp_app.feature.garantias.data.http

import com.example.msp_app.feature.garantias.domain.model.AperturaDeGarantia
import com.example.msp_app.feature.garantias.domain.model.ArticuloNuevo
import com.example.msp_app.feature.garantias.domain.model.FirmaDeConformidad
import com.example.msp_app.feature.garantias.domain.model.OrigenDeFolio
import com.example.msp_app.feature.garantias.domain.model.Ubicacion
import com.example.msp_app.feature.garantias.ui.GarantiasFixtures
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Los cuatro cuerpos de la captura, con los nombres de campo del API.
 *
 * ## Qué protege
 *
 * Un folio de piso no puede llevar una sola llave de cliente ni de domicilio
 * (`warranty_customer_not_allowed` es 422). Uno de cliente sólo lleva
 * `cliente_id` y `venta_id`: el estado de cuenta, la vigencia y el domicilio los
 * toma el servidor de la venta (`docs/garantias-contrato-diseno.md`, punto 4) y
 * la calle viaja únicamente cuando Microsip no la tiene.
 */
class CuerposDeCapturaAdapterTest {

    private val adapter = CuerposDeCapturaAdapter()
    private val ahora = Instant.parse("2026-11-13T10:00:00Z")

    @Test
    fun `una apertura de piso no lleva una sola llave de cliente ni de domicilio`() {
        val cuerpo = adapter.apertura(
            apertura = AperturaDeGarantia(
                ubicacion = GarantiasFixtures.UBICACION,
                origen = OrigenDeFolio.PISO,
                descripcion = "equipo en mostrador",
                articulos = listOf(ArticuloNuevo(clave = "CLAVE-01", descripcion = "bocina"))
            ),
            deviceCreatedAt = ahora
        )

        assertEquals(CuerpoDeGarantia.TIPO_JSON, cuerpo.tipoDeContenido)
        val json = json(cuerpo.texto)
        assertEquals("2026-11-13T10:00:00Z", json.get("device_created_at").asString)
        assertEquals("piso", json.get("origen").asString)
        assertEquals("equipo en mostrador", json.get("description").asString)

        for (llave in LLAVES_DE_CLIENTE) {
            assertFalse("piso no debe mandar $llave", json.has(llave))
        }
    }

    private fun aperturaDeCliente(
        ventaId: Int? = null,
        ventaFolio: String? = null,
        sinVenta: Boolean = false
    ) = AperturaDeGarantia(
        ubicacion = GarantiasFixtures.UBICACION,
        origen = OrigenDeFolio.CLIENTE,
        descripcion = "no enciende",
        articulos = listOf(ArticuloNuevo(clave = "", descripcion = "lavadora")),
        clienteId = 24037,
        ventaId = ventaId,
        ventaFolio = ventaFolio,
        sinVenta = sinVenta
    )

    @Test
    fun `con folio de venta y sin venta_id viaja venta_folio y no venta_id`() {
        val json =
            json(adapter.apertura(aperturaDeCliente(ventaFolio = " S00118233 "), ahora).texto)

        assertEquals("S00118233", json.get("venta_folio").asString)
        assertFalse(json.has("venta_id"))
        assertEquals(24037, json.get("cliente_id").asInt)
    }

    @Test
    fun `con venta_id el folio de venta no viaja porque el servidor responde 422 con los dos`() {
        val json = json(
            adapter.apertura(
                aperturaDeCliente(ventaId = 118233, ventaFolio = "S00118233"),
                ahora
            ).texto
        )

        assertEquals(118233, json.get("venta_id").asInt)
        assertFalse(json.has("venta_folio"))
    }

    @Test
    fun `sin venta no viaja ni venta_id ni venta_folio`() {
        val json = json(
            adapter.apertura(
                aperturaDeCliente(ventaFolio = "S00118233", sinVenta = true),
                ahora
            ).texto
        )

        assertFalse(json.has("venta_id"))
        assertFalse(json.has("venta_folio"))
        assertEquals(24037, json.get("cliente_id").asInt)
    }

    @Test
    fun `la vinculacion lleva la venta la hora y el gps solo si lo hay`() {
        val conGps = json(
            adapter.vinculacion(118233, ahora, Ubicacion.de(19.4, -99.1)).texto
        )
        val sinGps = json(adapter.vinculacion(118233, ahora, null).texto)

        assertEquals(118233, conGps.get("venta_id").asInt)
        assertFalse("la clave va en el encabezado", conGps.has("clave_idempotencia"))
        assertEquals("2026-11-13T10:00:00Z", conGps.get("device_created_at").asString)
        assertEquals(19.4, conGps.get("gps_lat").asDouble, 0.0)
        assertFalse(sinGps.has("gps_lat"))
        assertFalse(sinGps.has("gps_lon"))
        assertEquals(
            setOf("venta_id", "device_created_at"),
            sinGps.keySet()
        )
    }

    @Test
    fun `leerArticulo devuelve lo que articulo serializo`() {
        val capturado =
            ArticuloNuevo(
                clave = "REF-19KG",
                descripcion = "Refrigerador 19 pies",
                articuloId = 812
            )

        val texto = adapter.articulo(capturado, ahora).texto

        assertEquals(capturado, adapter.leerArticulo(texto))
        assertEquals(
            ArticuloNuevo(clave = "", descripcion = "bocina"),
            adapter.leerArticulo("""{"description":"bocina"}""")
        )
    }

    @Test
    fun `leerArticulo no inventa un articulo de un cuerpo que no lo es`() {
        assertNull(adapter.leerArticulo("""{"etapa_destino":"recolectado"}"""))
        assertNull(adapter.leerArticulo("--msp-garantias-v2-7d3f1a"))
        assertNull(adapter.leerArticulo("[]"))
    }

    @Test
    fun `una apertura de cliente solo lleva cliente y venta`() {
        val cuerpo = adapter.apertura(
            apertura = AperturaDeGarantia(
                ubicacion = GarantiasFixtures.UBICACION,
                origen = OrigenDeFolio.CLIENTE,
                descripcion = "Costura abierta en el respaldo",
                articulos = listOf(articuloDeVenta),
                clienteId = 24037,
                ventaId = 118233,
                requiereCalle = false,
                calle = "AV 15 DE MAYO OTE"
            ),
            deviceCreatedAt = ahora
        )

        val json = json(cuerpo.texto)
        assertEquals("cliente", json.get("origen").asString)
        assertEquals(24037, json.get("cliente_id").asInt)
        assertEquals(118233, json.get("venta_id").asInt)
        assertEquals("Costura abierta en el respaldo", json.get("description").asString)
        // El servidor toma de la venta el estado de cuenta, la vigencia y el
        // domicilio; mandarlos es ruido que ignora. Con calle en Microsip, la
        // calle capturada tampoco viaja.
        for (llave in LLAVES_QUE_DECIDE_EL_SERVIDOR) {
            assertFalse("cliente no debe mandar $llave", json.has(llave))
        }
        assertEquals(
            setOf(
                "origen",
                "description",
                "cliente_id",
                "venta_id",
                "device_created_at",
                "gps_lat",
                "gps_lon"
            ),
            json.keySet()
        )
        assertEquals(19.4326, json.get("gps_lat").asDouble, 0.0)
        assertEquals(-99.1332, json.get("gps_lon").asDouble, 0.0)
    }

    @Test
    fun `sin calle en microsip la calle capturada viaja recortada`() {
        val cuerpo = adapter.apertura(
            apertura = AperturaDeGarantia(
                ubicacion = GarantiasFixtures.UBICACION,
                origen = OrigenDeFolio.CLIENTE,
                descripcion = "No enciende",
                articulos = listOf(articuloDeVenta),
                clienteId = 24037,
                ventaId = 118233,
                requiereCalle = true,
                calle = "  Callejón del Sauce  "
            ),
            deviceCreatedAt = ahora
        )

        val json = json(cuerpo.texto)
        assertEquals("Callejón del Sauce", json.get("calle").asString)
        assertFalse(json.has("estado_cuenta"))
        assertFalse(json.has("vigencia_hasta"))
    }

    @Test
    fun `un articulo sin id de microsip no manda articulo_id`() {
        val cuerpo = adapter.articulo(
            articulo = ArticuloNuevo(clave = "CLAVE-01", descripcion = "bocina"),
            deviceCreatedAt = ahora
        )

        val json = json(cuerpo.texto)
        assertEquals("CLAVE-01", json.get("clave").asString)
        assertEquals("bocina", json.get("description").asString)
        assertFalse(json.has("articulo_id"))
    }

    @Test
    fun `un articulo con id de microsip lo manda`() {
        val cuerpo = adapter.articulo(
            articulo = ArticuloNuevo(clave = "CLAVE-01", descripcion = "bocina", articuloId = 555),
            deviceCreatedAt = ahora
        )

        assertEquals(555, json(cuerpo.texto).get("articulo_id").asInt)
    }

    @Test
    fun `un avance sin gps no manda coordenadas`() {
        val cuerpo = adapter.avance(etapaDestino = "recolectado", deviceCreatedAt = ahora)

        val json = json(cuerpo.texto)
        assertEquals("recolectado", json.get("etapa_destino").asString)
        assertFalse(json.has("gps_lat"))
        assertFalse(json.has("gps_lon"))
    }

    @Test
    fun `un avance con gps manda las dos coordenadas`() {
        val cuerpo = adapter.avance(
            etapaDestino = "recolectado",
            deviceCreatedAt = ahora,
            ubicacion = Ubicacion(latitud = 19.4326, longitud = -99.1332)
        )

        val json = json(cuerpo.texto)
        assertEquals(19.4326, json.get("gps_lat").asDouble, 1e-9)
        assertEquals(-99.1332, json.get("gps_lon").asDouble, 1e-9)
    }

    @Test
    fun `la entrega guarda los campos de texto y la ruta de la firma`() {
        val cuerpo = adapter.entrega(
            deviceCreatedAt = ahora,
            ubicacion = Ubicacion(latitud = 19.4326, longitud = -99.1332),
            firma = FirmaDeConformidad(rutaArchivo = "firmas/f1.png", tamanoBytes = 2048)
        )

        assertEquals(CuerpoDeGarantia.TIPO_MULTIPART, cuerpo.tipoDeContenido)
        val datos = DatosDeEntrega.deJson(cuerpo.texto)!!
        assertEquals("2026-11-13T10:00:00Z", datos.deviceCreatedAt)
        assertEquals(19.4326, datos.latitud!!, 1e-9)
        assertEquals(-99.1332, datos.longitud!!, 1e-9)
        assertEquals("firmas/f1.png", datos.rutaDeLaFirma)
    }

    @Test
    fun `noEntregado serializa motivo y omite nota y gps cuando faltan`() {
        val conTodo = json(
            adapter.noEntregado(
                motivo = "no_habia_nadie",
                nota = "  regresar lunes  ",
                deviceCreatedAt = ahora,
                ubicacion = Ubicacion(latitud = 19.4326, longitud = -99.1332)
            ).texto
        )
        assertEquals("no_habia_nadie", conTodo.get("motivo").asString)
        assertEquals("regresar lunes", conTodo.get("nota").asString)
        assertEquals(19.4326, conTodo.get("gps_lat").asDouble, 1e-9)

        val minimo = json(
            adapter.noEntregado(
                motivo = "otro",
                nota = "   ",
                deviceCreatedAt = ahora,
                ubicacion = null
            ).texto
        )
        assertEquals("otro", minimo.get("motivo").asString)
        assertFalse(minimo.has("nota"))
        assertFalse(minimo.has("gps_lat"))
        assertFalse(minimo.has("gps_lon"))
    }

    private fun json(texto: String): JsonObject = JsonParser.parseString(texto).asJsonObject

    private val articuloDeVenta = ArticuloNuevo(
        clave = "SALA-TOS",
        descripcion = "SALA MODULAR TOSCANA",
        articuloId = 5012
    )

    private companion object {
        val LLAVES_QUE_DECIDE_EL_SERVIDOR = listOf(
            "estado_cuenta",
            "vigencia_hasta",
            "calle",
            "numero_exterior",
            "colonia",
            "localidad",
            "ciudad",
            "codigo_postal"
        )

        val LLAVES_DE_CLIENTE = listOf(
            "cliente_id",
            "venta_id",
            "estado_cuenta",
            "calle",
            "numero_exterior",
            "colonia",
            "localidad",
            "ciudad",
            "codigo_postal"
        )
    }
}
