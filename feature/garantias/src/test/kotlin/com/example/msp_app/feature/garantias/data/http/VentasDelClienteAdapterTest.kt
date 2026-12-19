package com.example.msp_app.feature.garantias.data.http

import com.example.msp_app.feature.garantias.domain.FalloDelServidor
import com.example.msp_app.feature.garantias.domain.model.GarantiaAbierta
import com.example.msp_app.feature.garantias.ui.ContratoDeVentasDelCliente
import java.time.LocalDate
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

/**
 * `GET /v2/garantias/clientes/{cliente_id}/ventas` por HTTP real (MockWebServer
 * + el mismo `GsonConverterFactory` de producción), con el JSON del contrato.
 *
 * ## Qué protege
 *
 * - Los nombres de campo del contrato: un `@SerializedName` mal escrito deja
 *   el campo en `null` sin error y la pantalla pinta vacío.
 * - Que la vigencia, el estado de cuenta y la garantía abierta se copien tal
 *   como vienen: el teléfono no decide ninguno.
 * - Que los campos que el servidor omite (código postal, clave, garantía
 *   abierta) no rompan la lectura.
 * - Que un 403/422 llegue a `application` como [FalloDelServidor] con su status.
 */
class VentasDelClienteAdapterTest {

    private lateinit var server: MockWebServer
    private lateinit var adapter: VentasDelClienteAdapter

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        val api = Retrofit.Builder()
            .baseUrl(server.url("/"))
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(V2GarantiasApi::class.java)
        adapter = VentasDelClienteAdapter(api)
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `el json del contrato llega al dominio sin decidir nada`() = runTest {
        server.enqueue(MockResponse().setBody(ContratoDeVentasDelCliente.JSON))

        val cliente = adapter.ventas(24037)

        assertEquals("/v2/garantias/clientes/24037/ventas", server.takeRequest().path)
        assertEquals(24037, cliente.clienteId)
        assertEquals("JOSÉ LUIS RAMÍREZ OCHOA", cliente.nombre)
        assertEquals("AV 15 DE MAYO OTE", cliente.domicilio.calle)
        assertEquals("SAN ISIDRO", cliente.domicilio.colonia)
        assertEquals("TEHUACAN", cliente.domicilio.ciudad)
        assertEquals("75820", cliente.domicilio.codigoPostal)
        assertFalse(cliente.requiereCalle)

        val (liquidada, conGarantia) = cliente.ventas
        assertEquals(118233, liquidada.ventaId)
        assertEquals("S00118233", liquidada.folio)
        assertEquals(LocalDate.of(2026, 3, 14), liquidada.fecha)
        assertEquals("liquidada", liquidada.estadoDeCuenta.codigo)
        assertEquals("Liquidada", liquidada.estadoDeCuenta.etiqueta)
        assertTrue(liquidada.estadoDeCuenta.liquidada)
        assertEquals(LocalDate.of(2027, 3, 14), liquidada.vigenciaHasta)
        assertTrue(liquidada.garantiaVigente)
        assertNull(liquidada.garantiaAbierta)
        assertEquals(listOf(5012, 5013), liquidada.articulos.map { it.articuloId })
        assertEquals(listOf("SALA-TOS", "MESA-TOS"), liquidada.articulos.map { it.clave })
        assertEquals("SALA MODULAR TOSCANA", liquidada.articulos[0].nombre)
        assertEquals("1", liquidada.articulos[0].unidades)

        assertEquals("Saldo pendiente", conGarantia.estadoDeCuenta.etiqueta)
        assertFalse(conGarantia.estadoDeCuenta.liquidada)
        assertFalse(conGarantia.garantiaVigente)
        assertEquals(
            GarantiaAbierta(id = "8d0c6f0e-3b0a-4a77-9a55-2a8f5c1d7e10", folio = "GA-002781"),
            conGarantia.garantiaAbierta
        )
    }

    @Test
    fun `los campos que el servidor omite no rompen la lectura`() = runTest {
        server.enqueue(
            MockResponse().setBody(
                """
                {"cliente": {"cliente_id": 7, "nombre": "MARÍA GUADALUPE TORRES",
                  "domicilio": {"colonia": "CENTRO"}},
                 "ventas": [
                   {"venta_id": 1, "folio": "S1", "fecha": "2026-02-28",
                    "estado_cuenta": {"codigo": "liquidada", "etiqueta": "Liquidada"},
                    "vigencia_hasta": "2027-02-28", "garantia_vigente": true,
                    "articulos": [{"articulo_id": 9, "nombre": "COLCHÓN MATRIMONIAL", "unidades": "1"},
                                  {"nombre": "SIN ID"}]},
                   {"folio": "SIN-VENTA-ID"}
                 ]}
                """.trimIndent()
            )
        )

        val cliente = adapter.ventas(7)

        assertTrue("sin calle en Microsip el teléfono la pide", cliente.requiereCalle)
        assertEquals("", cliente.domicilio.codigoPostal)
        val venta = cliente.ventas.single()
        assertNull(venta.articulos.single().clave)
        assertEquals(9, venta.articulos.single().articuloId)
    }

    @Test
    fun `un 403 llega como fallo del servidor con su status`() = runTest {
        server.enqueue(MockResponse().setResponseCode(403).setBody("{}"))

        try {
            adapter.ventas(24037)
            fail("debió lanzar")
        } catch (fallo: FalloDelServidor) {
            assertEquals(403, fallo.status)
            assertTrue(fallo.sinPermiso)
        }
    }

    @Test
    fun `un 422 de cliente no encontrado conserva el status`() = runTest {
        server.enqueue(
            MockResponse().setResponseCode(422).setBody(
                """{"status":422,"errors":[{"message":"warranty_client_not_found"}]}"""
            )
        )

        try {
            adapter.ventas(1)
            fail("debió lanzar")
        } catch (fallo: FalloDelServidor) {
            assertEquals(422, fallo.status)
        }
    }
}
