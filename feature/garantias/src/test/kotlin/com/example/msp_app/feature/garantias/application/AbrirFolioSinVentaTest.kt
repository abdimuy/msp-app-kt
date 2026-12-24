package com.example.msp_app.feature.garantias.application

import com.example.msp_app.core.testing.time.FakeClock
import com.example.msp_app.feature.garantias.data.http.CuerposDeCapturaAdapter
import com.example.msp_app.feature.garantias.domain.model.AperturaDeGarantia
import com.example.msp_app.feature.garantias.domain.model.ArticuloNuevo
import com.example.msp_app.feature.garantias.domain.model.OrigenDeFolio
import com.example.msp_app.feature.garantias.ui.AperturasFalsas
import com.example.msp_app.feature.garantias.ui.ClavesFalsas
import com.example.msp_app.feature.garantias.ui.EncoladoFalso
import com.example.msp_app.feature.garantias.ui.GarantiasFixtures
import com.google.gson.JsonParser
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Un folio de cliente se abre con la venta por `venta_id`, por `venta_folio` o
 * sin venta; el artículo escrito a mano no necesita clave.
 */
class AbrirFolioSinVentaTest {

    private val aperturas = AperturasFalsas()
    private val caso = AbrirFolioDeGarantia(
        aperturas = aperturas,
        cuerpos = CuerposDeCapturaAdapter(),
        claves = ClavesFalsas(),
        encolado = EncoladoFalso(),
        reloj = FakeClock(GarantiasFixtures.AHORA)
    )

    private fun apertura(
        clienteId: Int? = 24037,
        ventaId: Int? = null,
        ventaFolio: String? = null,
        sinVenta: Boolean = false,
        clave: String = ""
    ) = AperturaDeGarantia(
        ubicacion = GarantiasFixtures.UBICACION,
        origen = OrigenDeFolio.CLIENTE,
        descripcion = "no enciende",
        articulos = listOf(ArticuloNuevo(clave = clave, descripcion = "lavadora blanca")),
        clienteId = clienteId,
        ventaId = ventaId,
        ventaFolio = ventaFolio,
        sinVenta = sinVenta
    )

    @Test
    fun `con el folio de la venta y sin clave del articulo se encola y guarda el folio local`() =
        runTest {
            val resultado = caso.ejecutar(apertura(ventaFolio = "S00118233"))

            assertTrue(resultado is ResultadoDeCaptura.Encolado)
            val guardada = aperturas.guardadas.single()
            assertEquals("S00118233", guardada.folio.ventaFolio)
            assertNull(guardada.folio.ventaId)
            val cuerpo = JsonParser.parseString(guardada.abrir.cuerpo).asJsonObject
            assertEquals("S00118233", cuerpo.get("venta_folio").asString)
            assertEquals(1, guardada.articulos.size)
        }

    @Test
    fun `sin venta se encola con el cliente solo y sin folio de venta local`() = runTest {
        val resultado = caso.ejecutar(apertura(ventaFolio = "S00118233", sinVenta = true))

        assertTrue(resultado is ResultadoDeCaptura.Encolado)
        val guardada = aperturas.guardadas.single()
        assertNull(guardada.folio.ventaFolio)
        val cuerpo = JsonParser.parseString(guardada.abrir.cuerpo).asJsonObject
        assertTrue(!cuerpo.has("venta_id") && !cuerpo.has("venta_folio"))
    }

    @Test
    fun `un folio de venta de 20 caracteres viaja y uno de 21 se abre sin venta`() = runTest {
        val justo = "S".repeat(20)
        val largo = "S".repeat(21)

        val conJusto = caso.ejecutar(apertura(ventaFolio = justo))
        val conLargo = caso.ejecutar(apertura(ventaFolio = largo))

        assertTrue(conJusto is ResultadoDeCaptura.Encolado)
        assertTrue(
            "sin venta_folio ni venta_id no es un error: se vincula despues",
            conLargo is ResultadoDeCaptura.Encolado
        )
        val (primera, segunda) = aperturas.guardadas.map {
            JsonParser.parseString(it.abrir.cuerpo).asJsonObject
        }
        assertEquals(justo, primera.get("venta_folio").asString)
        assertTrue(!segunda.has("venta_folio") && !segunda.has("venta_id"))
        assertEquals(
            "el telefono sigue reconociendo la venta",
            largo,
            aperturas.guardadas[1].folio.ventaFolio
        )
    }

    @Test
    fun `sin cliente no se encola aunque diga sin venta`() = runTest {
        val resultado = caso.ejecutar(apertura(clienteId = null, sinVenta = true))

        assertEquals(ResultadoDeCaptura.Bloqueado(FalloDeCaptura.SIN_DATOS_DEL_CLIENTE), resultado)
        assertTrue(aperturas.guardadas.isEmpty())
    }

    @Test
    fun `con cliente pero sin ninguna forma de dar la venta no se encola`() = runTest {
        val resultado = caso.ejecutar(apertura())

        assertEquals(ResultadoDeCaptura.Bloqueado(FalloDeCaptura.SIN_DATOS_DEL_CLIENTE), resultado)
    }

    @Test
    fun `el articulo escrito a mano sigue exigiendo descripcion`() = runTest {
        val resultado = caso.ejecutar(
            apertura(ventaFolio = "S1").copy(
                articulos = listOf(ArticuloNuevo(clave = "", descripcion = " "))
            )
        )

        assertEquals(
            ResultadoDeCaptura.Bloqueado(FalloDeCaptura.SIN_DESCRIPCION_DEL_ARTICULO),
            resultado
        )
    }

    @Test
    fun `un folio de piso sigue exigiendo la clave del articulo`() = runTest {
        val resultado = caso.ejecutar(
            AperturaDeGarantia(
                ubicacion = GarantiasFixtures.UBICACION,
                origen = OrigenDeFolio.PISO,
                descripcion = "en mostrador",
                articulos = listOf(ArticuloNuevo(clave = "", descripcion = "bocina"))
            )
        )

        assertEquals(ResultadoDeCaptura.Bloqueado(FalloDeCaptura.SIN_CLAVE_DEL_ARTICULO), resultado)
    }
}
