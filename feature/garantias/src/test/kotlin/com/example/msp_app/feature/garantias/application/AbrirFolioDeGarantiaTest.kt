package com.example.msp_app.feature.garantias.application

import com.example.msp_app.core.testing.time.FakeClock
import com.example.msp_app.feature.garantias.domain.model.AperturaDeGarantia
import com.example.msp_app.feature.garantias.domain.model.ArticuloNuevo
import com.example.msp_app.feature.garantias.domain.model.OrigenDeFolio
import com.example.msp_app.feature.garantias.ui.AperturasFalsas
import com.example.msp_app.feature.garantias.ui.ClavesFalsas
import com.example.msp_app.feature.garantias.ui.CuerposFalsos
import com.example.msp_app.feature.garantias.ui.EncoladoFalso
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
    fun `una clave de mas de 50 caracteres no se encola`() = runTest {
        val mundo = Mundo()

        val resultado = mundo.abrir.ejecutar(apertura(clave = "a".repeat(51)))

        assertEquals(
            ResultadoDeCaptura.Bloqueado(FalloDeCaptura.CLAVE_DEL_ARTICULO_MUY_LARGA),
            resultado
        )
        assertEquals(0, mundo.aperturas.guardadas.size)
        assertEquals(0, mundo.encolado.veces)
    }

    @Test
    fun `una clave de 50 caracteres si se encola`() = runTest {
        val mundo = Mundo()

        val resultado = mundo.abrir.ejecutar(apertura(clave = "a".repeat(50)))

        assertTrue(resultado is ResultadoDeCaptura.Encolado)
        assertEquals(1, mundo.aperturas.guardadas.size)
        assertEquals(1, mundo.encolado.veces)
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
    fun `una descripcion del articulo de mas de 500 caracteres no se encola`() = runTest {
        val mundo = Mundo()

        val resultado = mundo.abrir.ejecutar(
            apertura(descripcionDelArticulo = "a".repeat(501))
        )

        assertEquals(
            ResultadoDeCaptura.Bloqueado(FalloDeCaptura.DESCRIPCION_DEL_ARTICULO_MUY_LARGA),
            resultado
        )
        assertEquals(0, mundo.aperturas.guardadas.size)
        assertEquals(0, mundo.encolado.veces)
    }

    @Test
    fun `una descripcion del articulo de 500 caracteres si se encola`() = runTest {
        val mundo = Mundo()

        val resultado = mundo.abrir.ejecutar(
            apertura(descripcionDelArticulo = "a".repeat(500))
        )

        assertTrue(resultado is ResultadoDeCaptura.Encolado)
        assertEquals(1, mundo.aperturas.guardadas.size)
    }

    /** Un folio de piso válido; cada prueba cambia sólo el campo que mide. */
    private fun apertura(
        descripcion: String = "Bocina que no enciende",
        clave: String = "BOC-123",
        descripcionDelArticulo: String = "Bocina"
    ) = AperturaDeGarantia(
        origen = OrigenDeFolio.PISO,
        descripcion = descripcion,
        primerArticulo = ArticuloNuevo(clave = clave, descripcion = descripcionDelArticulo)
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
}
