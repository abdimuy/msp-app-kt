package com.example.msp_app.feature.garantias.application

import com.example.msp_app.core.testing.time.FakeClock
import com.example.msp_app.feature.garantias.domain.model.EstadoDeComando
import com.example.msp_app.feature.garantias.domain.model.EstadoLocalDeFolio
import com.example.msp_app.feature.garantias.domain.model.OperacionDeGarantia
import com.example.msp_app.feature.garantias.domain.model.OrigenDeFolio
import com.example.msp_app.feature.garantias.domain.model.RutasDeGarantia
import com.example.msp_app.feature.garantias.ui.ClavesFalsas
import com.example.msp_app.feature.garantias.ui.ColaFalsa
import com.example.msp_app.feature.garantias.ui.CuerposFalsos
import com.example.msp_app.feature.garantias.ui.EncoladoFalso
import com.example.msp_app.feature.garantias.ui.FoliosFalsos
import com.example.msp_app.feature.garantias.ui.GarantiasFixtures
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** "Vincular venta" se encola como cualquier otro comando del folio. */
class VincularVentaDeGarantiaTest {

    private val folioDeCliente = GarantiasFixtures.folio(
        origen = OrigenDeFolio.CLIENTE,
        estadoLocal = EstadoLocalDeFolio.ABIERTO,
        folioId = "folio-servidor-1"
    )

    private fun caso(
        folios: FoliosFalsos = FoliosFalsos(mutableListOf(folioDeCliente)),
        cola: ColaFalsa = ColaFalsa(),
        encolado: EncoladoFalso = EncoladoFalso()
    ) = Triple(
        VincularVentaDeGarantia(
            folios = folios,
            cola = cola,
            cuerpos = CuerposFalsos(),
            claves = ClavesFalsas(),
            encolado = encolado,
            reloj = FakeClock(GarantiasFixtures.AHORA)
        ),
        cola,
        encolado
    )

    @Test
    fun `encola vincular_venta con la clave que lleva en el cuerpo y despierta al trabajador`() =
        runTest {
            val (caso, cola, encolado) = caso()

            val resultado = caso.ejecutar(
                folioDeCliente.id,
                ventaId = 118233,
                ventaFolio = "S00118233",
                ubicacion = GarantiasFixtures.UBICACION
            )

            assertEquals(ResultadoDeCaptura.Encolado(folioDeCliente.id), resultado)
            val comando = cola.encolados.single()
            assertEquals(OperacionDeGarantia.VINCULAR_VENTA, comando.operacion)
            assertEquals("POST", comando.metodo)
            assertEquals(RutasDeGarantia.VINCULAR_VENTA, comando.ruta)
            assertEquals("v2/garantias/{folio}/vincular-venta", comando.ruta)
            assertEquals(folioDeCliente.id, comando.folioRef)
            // La clave viaja en el encabezado (ComandoNuevo.clave), no en el cuerpo.
            assertEquals("clave-1", comando.clave)
            assertTrue(comando.cuerpo!!.contains(""""vinculacion":118233"""))
            assertEquals(GarantiasFixtures.AHORA, comando.deviceCreatedAt)
            assertEquals(1, encolado.veces)
        }

    @Test
    fun `al encolar la vinculacion la venta queda ligada en el folio local`() = runTest {
        val folios = FoliosFalsos(mutableListOf(folioDeCliente))
        val (caso, _, _) = caso(folios = folios)

        caso.ejecutar(
            folioDeCliente.id,
            ventaId = 118233,
            ventaFolio = " S00118233 ",
            ubicacion = GarantiasFixtures.UBICACION
        )

        assertEquals(listOf(Triple(folioDeCliente.id, 118233, "S00118233")), folios.ligadas)
        val local = folios.porId(folioDeCliente.id)!!
        assertEquals(118233, local.ventaId)
        assertEquals("S00118233", local.ventaFolio)
        assertEquals(
            "el estado y el id del servidor no se tocan",
            folioDeCliente.folioId,
            local.folioId
        )
    }

    @Test
    fun `una vinculacion bloqueada no toca la venta del folio local`() = runTest {
        val folios = FoliosFalsos(mutableListOf(folioDeCliente))
        val (caso, _, _) = caso(folios = folios)

        caso.ejecutar(
            folioDeCliente.id,
            ventaId = 0,
            ventaFolio = "S1",
            ubicacion = GarantiasFixtures.UBICACION
        )

        assertTrue(folios.ligadas.isEmpty())
    }

    @Test
    fun `un folio que no es de este telefono no se encola`() = runTest {
        val (caso, cola, _) = caso(folios = FoliosFalsos())

        val resultado = caso.ejecutar(
            "no-existe",
            ventaId = 1,
            ventaFolio = "S1",
            ubicacion = GarantiasFixtures.UBICACION
        )

        assertEquals(ResultadoDeCaptura.Bloqueado(FalloDeCaptura.FOLIO_DESCONOCIDO), resultado)
        assertTrue(cola.encolados.isEmpty())
    }

    @Test
    fun `un folio rechazado o de piso no se vincula`() = runTest {
        val rechazado = folioDeCliente.copy(id = "r", estadoLocal = EstadoLocalDeFolio.RECHAZADO)
        val piso = GarantiasFixtures.folio(id = "p", origen = OrigenDeFolio.PISO)
        val (caso, cola, _) = caso(folios = FoliosFalsos(mutableListOf(rechazado, piso)))

        assertEquals(
            ResultadoDeCaptura.Bloqueado(FalloDeCaptura.FOLIO_RECHAZADO),
            caso.ejecutar(
                "r",
                ventaId = 1,
                ventaFolio = "S1",
                ubicacion = GarantiasFixtures.UBICACION
            )
        )
        assertEquals(
            ResultadoDeCaptura.Bloqueado(FalloDeCaptura.FOLIO_DE_PISO),
            caso.ejecutar(
                "p",
                ventaId = 1,
                ventaFolio = "S1",
                ubicacion = GarantiasFixtures.UBICACION
            )
        )
        assertTrue(cola.encolados.isEmpty())
    }

    @Test
    fun `sin venta elegida no se encola`() = runTest {
        val (caso, cola, _) = caso()

        assertEquals(
            ResultadoDeCaptura.Bloqueado(FalloDeCaptura.SIN_VENTA_ELEGIDA),
            caso.ejecutar(
                folioDeCliente.id,
                ventaId = 0,
                ventaFolio = "S1",
                ubicacion = GarantiasFixtures.UBICACION
            )
        )
        assertTrue(cola.encolados.isEmpty())
    }

    @Test
    fun `una vinculacion pendiente o detenida bloquea otra pero una enviada no`() = runTest {
        fun vinculacion(id: Long, estado: EstadoDeComando) = GarantiasFixtures.comando(
            id = id,
            folioRef = folioDeCliente.id,
            estado = estado,
            operacion = OperacionDeGarantia.VINCULAR_VENTA
        )
        suspend fun intentoCon(estado: EstadoDeComando): ResultadoDeCaptura {
            val (caso, _, _) = caso(
                cola = ColaFalsa(mutableListOf(vinculacion(1, estado)))
            )
            return caso.ejecutar(
                folioDeCliente.id,
                ventaId = 1,
                ventaFolio = "S1",
                ubicacion = GarantiasFixtures.UBICACION
            )
        }

        assertEquals(
            ResultadoDeCaptura.Bloqueado(FalloDeCaptura.VINCULACION_YA_EN_COLA),
            intentoCon(EstadoDeComando.PENDIENTE)
        )
        assertEquals(
            ResultadoDeCaptura.Bloqueado(FalloDeCaptura.VINCULACION_YA_EN_COLA),
            intentoCon(EstadoDeComando.DETENIDO)
        )
        assertEquals(
            ResultadoDeCaptura.Encolado(folioDeCliente.id),
            intentoCon(EstadoDeComando.ENVIADO)
        )
    }

    @Test
    fun `sin ubicacion la vinculacion no se encola`() = runTest {
        val (caso, cola, encolado) = caso()

        val resultado = caso.ejecutar(
            folioDeCliente.id,
            ventaId = 118233,
            ventaFolio = "S00118233",
            ubicacion = null
        )

        assertEquals(ResultadoDeCaptura.Bloqueado(FalloDeCaptura.SIN_UBICACION), resultado)
        assertTrue(cola.encolados.isEmpty())
        assertEquals(0, encolado.veces)
    }
}
