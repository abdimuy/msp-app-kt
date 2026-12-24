package com.example.msp_app.feature.garantias.application

import com.example.msp_app.core.testing.time.FakeClock
import com.example.msp_app.feature.garantias.domain.model.AperturaDeGarantia
import com.example.msp_app.feature.garantias.domain.model.ArticuloNuevo
import com.example.msp_app.feature.garantias.domain.model.OrigenDeFolio
import com.example.msp_app.feature.garantias.ui.AperturasFalsas
import com.example.msp_app.feature.garantias.ui.ClavesFalsas
import com.example.msp_app.feature.garantias.ui.CuerposFalsos
import com.example.msp_app.feature.garantias.ui.EncoladoFalso
import com.example.msp_app.feature.garantias.ui.GarantiasFixtures
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Los largos que el servidor rechaza se frenan antes de encolar.
 *
 * ## Qué protege
 *
 * El contrato de `msp-api` declara `maxLength:"50"` en la clave del artículo y
 * `maxLength:"500"` en las descripciones. Un comando encolado por encima de
 * esos límites muere en 422, y como la cola no edita comandos, el folio queda
 * rechazado para siempre: el cobrador tendría que abrir otro. Validar acá, con
 * el mismo número que el servidor, es lo que evita ese callejón.
 *
 * Los casos de límite (50 y 500 exactos) se encolan: el error es pasarse, no
 * llegar.
 */
class AbrirFolioDeGarantiaTest {

    @Test
    fun `una clave de mas de 30 caracteres no se encola`() = runTest {
        val mundo = Mundo()

        val resultado = mundo.abrir.ejecutar(apertura(clave = "a".repeat(31)))

        assertEquals(
            ResultadoDeCaptura.Bloqueado(FalloDeCaptura.CLAVE_DEL_ARTICULO_MUY_LARGA),
            resultado
        )
        assertEquals(0, mundo.aperturas.guardadas.size)
        assertEquals(0, mundo.encolado.veces)
    }

    @Test
    fun `una clave de 30 caracteres si se encola`() = runTest {
        val mundo = Mundo()

        val resultado = mundo.abrir.ejecutar(apertura(clave = "a".repeat(30)))

        assertTrue(resultado is ResultadoDeCaptura.Encolado)
        assertEquals(1, mundo.aperturas.guardadas.size)
        assertEquals(1, mundo.encolado.veces)
    }

    @Test
    fun `los largos del articulo cuentan caracteres y no unidades UTF-16`() = runTest {
        val emoji = "\uD83D\uDECB" // 1 caracter, 2 unidades UTF-16
        val justo = Mundo().abrir.ejecutar(
            apertura(clave = emoji.repeat(30), descripcionDelArticulo = emoji.repeat(300))
        )
        val clavePasada = Mundo().abrir.ejecutar(apertura(clave = emoji.repeat(31)))
        val descripcionPasada = Mundo().abrir.ejecutar(
            apertura(descripcionDelArticulo = emoji.repeat(301))
        )

        assertTrue(justo is ResultadoDeCaptura.Encolado)
        assertEquals(
            ResultadoDeCaptura.Bloqueado(FalloDeCaptura.CLAVE_DEL_ARTICULO_MUY_LARGA),
            clavePasada
        )
        assertEquals(
            ResultadoDeCaptura.Bloqueado(FalloDeCaptura.DESCRIPCION_DEL_ARTICULO_MUY_LARGA),
            descripcionPasada
        )
    }

    @Test
    fun `los espacios de los lados no cuentan en la descripcion del articulo`() = runTest {
        val resultado = Mundo().abrir.ejecutar(
            apertura(descripcionDelArticulo = "  " + "a".repeat(300) + "  ")
        )

        assertTrue(resultado is ResultadoDeCaptura.Encolado)
    }

    @Test
    fun `una descripcion del folio de mas de 500 caracteres no se encola`() = runTest {
        val mundo = Mundo()

        val resultado = mundo.abrir.ejecutar(apertura(descripcion = "a".repeat(501)))

        assertEquals(
            ResultadoDeCaptura.Bloqueado(FalloDeCaptura.DESCRIPCION_MUY_LARGA),
            resultado
        )
        assertEquals(0, mundo.aperturas.guardadas.size)
        assertEquals(0, mundo.encolado.veces)
    }

    @Test
    fun `una descripcion del folio de 500 caracteres si se encola`() = runTest {
        val mundo = Mundo()

        val resultado = mundo.abrir.ejecutar(apertura(descripcion = "a".repeat(500)))

        assertTrue(resultado is ResultadoDeCaptura.Encolado)
        assertEquals(1, mundo.aperturas.guardadas.size)
    }

    @Test
    fun `una descripcion del articulo de mas de 300 caracteres no se encola`() = runTest {
        val mundo = Mundo()

        val resultado = mundo.abrir.ejecutar(
            apertura(descripcionDelArticulo = "a".repeat(301))
        )

        assertEquals(
            ResultadoDeCaptura.Bloqueado(FalloDeCaptura.DESCRIPCION_DEL_ARTICULO_MUY_LARGA),
            resultado
        )
        assertEquals(0, mundo.aperturas.guardadas.size)
        assertEquals(0, mundo.encolado.veces)
    }

    @Test
    fun `una descripcion del articulo de 300 caracteres si se encola`() = runTest {
        val mundo = Mundo()

        val resultado = mundo.abrir.ejecutar(
            apertura(descripcionDelArticulo = "a".repeat(300))
        )

        assertTrue(resultado is ResultadoDeCaptura.Encolado)
        assertEquals(1, mundo.aperturas.guardadas.size)
    }

    @Test
    fun `un folio de cliente encola un agregar por articulo con la referencia del folio`() =
        runTest {
            val mundo = Mundo()

            val resultado = mundo.abrir.ejecutar(
                deCliente(
                    articulos = listOf(
                        ArticuloNuevo(clave = "SALA-TOS", descripcion = "SALA", articuloId = 5012),
                        ArticuloNuevo(clave = "", descripcion = "MESA", articuloId = 5013)
                    )
                )
            )

            assertTrue(resultado is ResultadoDeCaptura.Encolado)
            val guardada = mundo.aperturas.guardadas.single()
            assertEquals(2, guardada.articulos.size)
            assertTrue(guardada.articulos.all { it.folioRef == guardada.folio.id })
            assertEquals(2, guardada.articulos.map { it.articuloRef }.toSet().size)
            assertEquals(1, mundo.encolado.veces)
        }

    @Test
    fun `un folio de cliente sin articulos no se encola`() = runTest {
        val mundo = Mundo()

        val resultado = mundo.abrir.ejecutar(deCliente(articulos = emptyList()))

        assertEquals(ResultadoDeCaptura.Bloqueado(FalloDeCaptura.SIN_ARTICULOS), resultado)
        assertEquals(0, mundo.aperturas.guardadas.size)
    }

    @Test
    fun `un folio de cliente sin venta no se encola`() = runTest {
        val resultado = Mundo().abrir.ejecutar(deCliente().copy(ventaId = null))

        assertEquals(ResultadoDeCaptura.Bloqueado(FalloDeCaptura.SIN_DATOS_DEL_CLIENTE), resultado)
    }

    @Test
    fun `sin calle en microsip hay que escribirla`() = runTest {
        val mundo = Mundo()

        val sinCalle = mundo.abrir.ejecutar(deCliente().copy(requiereCalle = true, calle = " "))
        val conCalle = mundo.abrir.ejecutar(
            deCliente().copy(requiereCalle = true, calle = "Callejón del Sauce")
        )

        assertEquals(ResultadoDeCaptura.Bloqueado(FalloDeCaptura.SIN_CALLE), sinCalle)
        assertTrue(conCalle is ResultadoDeCaptura.Encolado)
    }

    @Test
    fun `un articulo de piso sin clave no se encola`() = runTest {
        val resultado = Mundo().abrir.ejecutar(apertura(clave = " "))

        assertEquals(
            ResultadoDeCaptura.Bloqueado(FalloDeCaptura.SIN_CLAVE_DEL_ARTICULO),
            resultado
        )
    }

    private fun deCliente(
        articulos: List<ArticuloNuevo> = listOf(
            ArticuloNuevo(clave = "SALA-TOS", descripcion = "SALA", articuloId = 5012)
        )
    ) = AperturaDeGarantia(
        ubicacion = GarantiasFixtures.UBICACION,
        origen = OrigenDeFolio.CLIENTE,
        descripcion = "Costura abierta en el respaldo",
        articulos = articulos,
        clienteId = 24037,
        ventaId = 118233
    )

    /** Un folio de piso válido; cada prueba cambia sólo el campo que mide. */
    private fun apertura(
        descripcion: String = "Bocina que no enciende",
        clave: String = "BOC-123",
        descripcionDelArticulo: String = "Bocina"
    ) = AperturaDeGarantia(
        ubicacion = GarantiasFixtures.UBICACION,
        origen = OrigenDeFolio.PISO,
        descripcion = descripcion,
        articulos = listOf(ArticuloNuevo(clave = clave, descripcion = descripcionDelArticulo))
    )

    private class Mundo {
        val aperturas = AperturasFalsas()
        val encolado = EncoladoFalso()
        val abrir = AbrirFolioDeGarantia(
            aperturas = aperturas,
            cuerpos = CuerposFalsos(),
            claves = ClavesFalsas(),
            encolado = encolado,
            reloj = FakeClock()
        )
    }

    @Test
    fun `sin ubicacion el folio no se abre ni se encola ningun articulo`() = runTest {
        val m = Mundo()

        val resultado = m.abrir.ejecutar(deCliente().copy(ubicacion = null))

        assertEquals(ResultadoDeCaptura.Bloqueado(FalloDeCaptura.SIN_UBICACION), resultado)
        assertTrue(m.aperturas.guardadas.isEmpty())
        assertEquals(0, m.encolado.veces)
    }
}
