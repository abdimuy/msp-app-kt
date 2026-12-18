package com.example.msp_app.feature.garantias.ui

import com.example.msp_app.core.testing.time.FakeClock
import com.example.msp_app.feature.garantias.application.AbrirFolioDeGarantia
import com.example.msp_app.feature.garantias.application.FalloDeCaptura
import com.example.msp_app.feature.garantias.application.FalloDeVentas
import com.example.msp_app.feature.garantias.application.LeerVentasDelCliente
import com.example.msp_app.feature.garantias.data.http.CuerposDeCapturaAdapter
import com.example.msp_app.feature.garantias.domain.FalloDelServidor
import com.example.msp_app.feature.garantias.domain.model.ClienteDeGarantia
import com.example.msp_app.feature.garantias.domain.model.OperacionDeGarantia
import com.example.msp_app.feature.garantias.domain.model.OrigenDeFolio
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * El alta de un folio desde una venta y de piso.
 *
 * ## Qué protege
 *
 * - Las ventas, los artículos, la vigencia, el estado de cuenta y la garantía
 *   abierta salen de `GET /v2/garantias/clientes/{id}/ventas`; el ViewModel no
 *   calcula nada de eso.
 * - El cuerpo de `abrir` sólo lleva `cliente_id` y `venta_id` (y la calle
 *   cuando Microsip no la tiene): `estado_cuenta` y `vigencia_hasta` ya no
 *   viajan, porque el servidor los ignora.
 * - Una venta con garantía abierta no se puede elegir ni abrir: se ofrece su
 *   folio. Si el folio se abrió en otro teléfono después de leer la lista, la
 *   relectura al guardar lo detecta y no se encola nada (la misma regla que el
 *   409 `warranty_sale_has_open_folio`).
 * - Cada artículo elegido se encola como su propio `agregar_articulo`.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AbrirFolioViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun mundo(
        clientes: List<ClienteDeGarantia> = emptyList(),
        ventas: VentasDelClienteFalsas = VentasDelClienteFalsas(
            RespuestaDeVentas.ok(ContratoDeVentasDelCliente.cliente())
        ),
        aperturas: AperturasFalsas = AperturasFalsas()
    ): AbrirMundo {
        val encolado = EncoladoFalso()
        val vm = AbrirFolioViewModel(
            abrirFolio = AbrirFolioDeGarantia(
                aperturas = aperturas,
                cuerpos = CuerposDeCapturaAdapter(),
                claves = ClavesFalsas(),
                encolado = encolado,
                reloj = FakeClock(GarantiasFixtures.AHORA)
            ),
            clientes = ClientesFalsos(clientes = clientes),
            leerVentas = LeerVentasDelCliente(ventas),
            io = testDispatcher
        )
        return AbrirMundo(vm = vm, aperturas = aperturas, ventas = ventas, encolado = encolado)
    }

    @Test
    fun `al elegir un cliente se leen sus ventas del servidor`() = runTest(testDispatcher) {
        val m = mundo(clientes = listOf(ClienteDeGarantia(24037, "JOSÉ LUIS RAMÍREZ OCHOA")))

        m.vm.cambiarBusqueda("ramírez")
        advanceUntilIdle()
        m.vm.elegirCliente(m.vm.state.value.clientes.single())
        assertTrue(m.vm.state.value.cargandoVentas)
        advanceUntilIdle()

        val estado = m.vm.state.value
        assertEquals(listOf(24037), m.ventas.pedidos)
        assertFalse(estado.cargandoVentas)
        assertEquals(2, checkNotNull(estado.ventasDelCliente).ventas.size)
        // La primera venta sin garantía abierta queda elegida; con dos
        // artículos, ninguno se marca solo.
        assertEquals(ContratoDeVentasDelCliente.VENTA_LIQUIDADA, estado.ventaElegidaId)
        assertEquals(listOf(5012, 5013), estado.ventaElegida?.articulos?.map { it.articuloId })
        assertTrue(estado.articulosSeleccionados.isEmpty())
    }

    @Test
    fun `desde la ficha queda elegida la venta pedida`() = runTest(testDispatcher) {
        val m = mundo()

        m.vm.abrirDesdeVenta(24037, ContratoDeVentasDelCliente.VENTA_LIQUIDADA)
        advanceUntilIdle()

        val estado = m.vm.state.value
        assertEquals("JOSÉ LUIS RAMÍREZ OCHOA", estado.clienteElegido?.nombre)
        assertEquals(ContratoDeVentasDelCliente.VENTA_LIQUIDADA, estado.ventaElegidaId)
    }

    @Test
    fun `una venta con garantia abierta no se elige ni desde la ficha`() = runTest(testDispatcher) {
        val m = mundo()

        m.vm.abrirDesdeVenta(24037, ContratoDeVentasDelCliente.VENTA_CON_GARANTIA)
        advanceUntilIdle()
        assertNull(m.vm.state.value.ventaElegidaId)

        m.vm.elegirVenta(ContratoDeVentasDelCliente.VENTA_CON_GARANTIA)
        assertNull(m.vm.state.value.ventaElegidaId)

        val conGarantia = m.vm.state.value.ventasDelCliente!!.ventas
            .single { it.ventaId == ContratoDeVentasDelCliente.VENTA_CON_GARANTIA }
        assertEquals(ContratoDeVentasDelCliente.GARANTIA_ABIERTA, conGarantia.garantiaAbierta)
    }

    @Test
    fun `una venta de un solo articulo lo deja marcado`() = runTest(testDispatcher) {
        val unSolo = ContratoDeVentasDelCliente.cliente().let { c ->
            c.copy(ventas = c.ventas.map { it.copy(garantiaAbierta = null) })
        }
        val m = mundo(ventas = VentasDelClienteFalsas(RespuestaDeVentas.ok(unSolo)))

        m.vm.abrirDesdeVenta(24037, ContratoDeVentasDelCliente.VENTA_CON_GARANTIA)
        advanceUntilIdle()

        assertEquals(setOf(6101), m.vm.state.value.articulosSeleccionados)
    }

    @Test
    fun `guardar encola el folio con cliente y venta y un agregar por articulo`() =
        runTest(testDispatcher) {
            val m = mundo()
            m.vm.abrirDesdeVenta(24037, ContratoDeVentasDelCliente.VENTA_LIQUIDADA)
            advanceUntilIdle()
            m.vm.alternarArticulo(5012)
            m.vm.alternarArticulo(5013)
            m.vm.cambiarDescripcion("Costura abierta en el respaldo")

            m.vm.guardar()
            advanceUntilIdle()

            val estado = m.vm.state.value
            assertNull(estado.fallo)
            assertEquals("clave-1", estado.folioCreado)
            val guardada = m.aperturas.guardadas.single()
            assertEquals(OperacionDeGarantia.ABRIR_FOLIO, guardada.abrir.operacion)
            val abrir = json(guardada.abrir.cuerpo)
            assertEquals(
                setOf("origen", "description", "cliente_id", "venta_id", "device_created_at"),
                abrir.keySet()
            )
            assertEquals(24037, abrir.get("cliente_id").asInt)
            assertEquals(118233, abrir.get("venta_id").asInt)

            assertEquals(2, guardada.articulos.size)
            assertTrue(
                guardada.articulos.all { it.operacion == OperacionDeGarantia.AGREGAR_ARTICULO }
            )
            assertTrue(guardada.articulos.all { it.folioRef == guardada.folio.id })
            val cuerpos = guardada.articulos.map { json(it.cuerpo) }
            assertEquals(listOf(5012, 5013), cuerpos.map { it.get("articulo_id").asInt })
            assertEquals(listOf("SALA-TOS", "MESA-TOS"), cuerpos.map { it.get("clave").asString })
            assertEquals(1, m.encolado.veces)
        }

    @Test
    fun `sin articulos elegidos no se encola`() = runTest(testDispatcher) {
        val m = mundo()
        m.vm.abrirDesdeVenta(24037, ContratoDeVentasDelCliente.VENTA_LIQUIDADA)
        advanceUntilIdle()
        m.vm.cambiarDescripcion("No enciende")

        m.vm.guardar()
        advanceUntilIdle()

        assertEquals(FalloDeCaptura.SIN_ARTICULOS, m.vm.state.value.fallo)
        assertTrue(m.aperturas.guardadas.isEmpty())
    }

    @Test
    fun `si la venta se abrio en otro telefono al guardar no se encola`() =
        runTest(testDispatcher) {
            val m = mundo(
                ventas = VentasDelClienteFalsas(
                    RespuestaDeVentas.ok(ContratoDeVentasDelCliente.cliente()),
                    RespuestaDeVentas.ok(ContratoDeVentasDelCliente.clienteConAmbasAbiertas())
                )
            )
            m.vm.abrirDesdeVenta(24037, ContratoDeVentasDelCliente.VENTA_LIQUIDADA)
            advanceUntilIdle()
            m.vm.alternarArticulo(5012)
            m.vm.cambiarDescripcion("Costura abierta")

            m.vm.guardar()
            advanceUntilIdle()

            val estado = m.vm.state.value
            assertEquals("GA-002900", estado.garantiaAbiertaAlGuardar?.folio)
            assertNull(estado.ventaElegidaId)
            assertFalse(estado.guardando)
            assertNull(estado.folioCreado)
            assertTrue(m.aperturas.guardadas.isEmpty())
        }

    @Test
    fun `sin senal al confirmar se encola y la cola decide con el 409`() = runTest(testDispatcher) {
        val m = mundo(
            ventas = VentasDelClienteFalsas(
                RespuestaDeVentas.ok(ContratoDeVentasDelCliente.cliente()),
                RespuestaDeVentas.falla(IOException("sin señal"))
            )
        )
        m.vm.abrirDesdeVenta(24037, ContratoDeVentasDelCliente.VENTA_LIQUIDADA)
        advanceUntilIdle()
        m.vm.alternarArticulo(5012)
        m.vm.cambiarDescripcion("Costura abierta")

        m.vm.guardar()
        advanceUntilIdle()

        assertEquals(1, m.aperturas.guardadas.size)
        assertEquals("clave-1", m.vm.state.value.folioCreado)
    }

    @Test
    fun `un 403 al leer ventas se pinta como sin permiso y se puede recargar`() =
        runTest(testDispatcher) {
            val m = mundo(
                ventas = VentasDelClienteFalsas(
                    RespuestaDeVentas.falla(FalloDelServidor(403)),
                    RespuestaDeVentas.ok(ContratoDeVentasDelCliente.cliente())
                )
            )
            m.vm.abrirDesdeVenta(24037, ContratoDeVentasDelCliente.VENTA_LIQUIDADA)
            advanceUntilIdle()
            assertEquals(FalloDeVentas.SIN_PERMISO, m.vm.state.value.falloDeVentas)
            assertNull(m.vm.state.value.ventasDelCliente)

            m.vm.recargarVentas()
            advanceUntilIdle()

            assertNull(m.vm.state.value.falloDeVentas)
            assertEquals(
                ContratoDeVentasDelCliente.VENTA_LIQUIDADA,
                m.vm.state.value.ventaElegidaId
            )
        }

    @Test
    fun `un 422 al leer ventas es cliente no encontrado`() = runTest(testDispatcher) {
        val m =
            mundo(ventas = VentasDelClienteFalsas(RespuestaDeVentas.falla(FalloDelServidor(422))))

        m.vm.abrirDesdeVenta(1, 2)
        advanceUntilIdle()

        assertEquals(FalloDeVentas.CLIENTE_NO_ENCONTRADO, m.vm.state.value.falloDeVentas)
    }

    @Test
    fun `sin calle en microsip la calle es obligatoria y viaja`() = runTest(testDispatcher) {
        val m = mundo(
            ventas = VentasDelClienteFalsas(
                RespuestaDeVentas.ok(ContratoDeVentasDelCliente.clienteSinCalle())
            )
        )
        m.vm.abrirDesdeVenta(24037, ContratoDeVentasDelCliente.VENTA_LIQUIDADA)
        advanceUntilIdle()
        m.vm.alternarArticulo(5012)
        m.vm.cambiarDescripcion("Costura abierta")

        m.vm.guardar()
        advanceUntilIdle()
        assertEquals(FalloDeCaptura.SIN_CALLE, m.vm.state.value.fallo)

        m.vm.cambiarCalle("Callejón del Sauce")
        m.vm.guardar()
        advanceUntilIdle()

        val abrir = json(m.aperturas.guardadas.single().abrir.cuerpo)
        assertEquals("Callejón del Sauce", abrir.get("calle").asString)
    }

    @Test
    fun `una busqueda vieja no pisa a la nueva`() = runTest(testDispatcher) {
        val m = mundo(
            clientes = listOf(
                ClienteDeGarantia(1, "ANA LÓPEZ MARTÍNEZ"),
                ClienteDeGarantia(2, "ROBERTO RUIZ SÁNCHEZ")
            )
        )

        m.vm.cambiarBusqueda("Ana")
        m.vm.cambiarBusqueda("Roberto")
        advanceUntilIdle()

        assertEquals(listOf("ROBERTO RUIZ SÁNCHEZ"), m.vm.state.value.clientes.map { it.nombre })
    }

    @Test
    fun `de piso sin descripcion queda bloqueado y no encola`() = runTest(testDispatcher) {
        val m = mundo()
        m.vm.elegirOrigen(OrigenDeFolio.PISO)

        m.vm.guardar()
        advanceUntilIdle()

        val estado = m.vm.state.value
        assertEquals(FalloDeCaptura.SIN_DESCRIPCION, estado.fallo)
        assertNull(estado.folioCreado)
        assertFalse(estado.guardando)
        assertTrue(m.aperturas.guardadas.isEmpty())
        assertTrue("piso no lee ventas", m.ventas.pedidos.isEmpty())
    }

    @Test
    fun `de piso encola el folio y su articulo sin llaves de cliente`() = runTest(testDispatcher) {
        val m = mundo()
        m.vm.elegirOrigen(OrigenDeFolio.PISO)
        m.vm.cambiarDescripcion("Bocina que no enciende")
        m.vm.cambiarClaveDelArticulo("K-123")
        m.vm.cambiarDescripcionDelArticulo("Bocina")

        m.vm.guardar()
        advanceUntilIdle()

        assertEquals("clave-1", m.vm.state.value.folioCreado)
        val guardada = m.aperturas.guardadas.single()
        assertEquals("clave-1", guardada.folio.id)
        assertEquals("clave-1", guardada.articulo.folioRef)
        assertFalse(json(guardada.abrir.cuerpo).has("cliente_id"))
    }

    @Test
    fun `una base que no abre deja fallo tecnico y no navega`() = runTest(testDispatcher) {
        val m = mundo(aperturas = AperturasFalsas().apply { falla = true })
        m.vm.elegirOrigen(OrigenDeFolio.PISO)
        m.vm.cambiarDescripcion("Bocina que no enciende")
        m.vm.cambiarClaveDelArticulo("K-123")
        m.vm.cambiarDescripcionDelArticulo("Bocina")

        m.vm.guardar()
        advanceUntilIdle()

        val estado = m.vm.state.value
        assertTrue(estado.falloTecnico)
        assertNull(estado.folioCreado)
        assertFalse(estado.guardando)
    }

    private fun json(texto: String?): JsonObject =
        JsonParser.parseString(checkNotNull(texto)).asJsonObject

    private data class AbrirMundo(
        val vm: AbrirFolioViewModel,
        val aperturas: AperturasFalsas,
        val ventas: VentasDelClienteFalsas,
        val encolado: EncoladoFalso
    )
}
