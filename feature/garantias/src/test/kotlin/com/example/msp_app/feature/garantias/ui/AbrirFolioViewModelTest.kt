package com.example.msp_app.feature.garantias.ui

import com.example.msp_app.core.testing.time.FakeClock
import com.example.msp_app.feature.garantias.application.AbrirFolioDeGarantia
import com.example.msp_app.feature.garantias.application.FalloDeCaptura
import com.example.msp_app.feature.garantias.application.FalloDeVentas
import com.example.msp_app.feature.garantias.application.LeerVentasDelCliente
import com.example.msp_app.feature.garantias.data.http.CuerposDeCapturaAdapter
import com.example.msp_app.feature.garantias.domain.FalloDelServidor
import com.example.msp_app.feature.garantias.domain.model.ClienteDeGarantia
import com.example.msp_app.feature.garantias.domain.model.EstadoLocalDeFolio
import com.example.msp_app.feature.garantias.domain.model.FolioSeguido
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
import org.junit.Assert.assertNotNull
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
@Suppress("LargeClass") // una prueba por cada camino de abrir una garantía, con sus fakes.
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
        aperturas: AperturasFalsas = AperturasFalsas(),
        folios: FoliosFalsos = FoliosFalsos(),
        ubicacion: com.example.msp_app.feature.garantias.domain.model.Ubicacion? =
            GarantiasFixtures.UBICACION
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
            folios = folios,
            ubicacionPort = UbicacionFalsa(ubicacion),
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
                setOf(
                    "origen",
                    "description",
                    "cliente_id",
                    "venta_id",
                    "device_created_at",
                    "gps_lat",
                    "gps_lon"
                ),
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
    fun `sin ubicacion el folio se registra igual`() = runTest(testDispatcher) {
        val m = mundo(ubicacion = null)
        m.vm.abrirDesdeVenta(24037, ContratoDeVentasDelCliente.VENTA_LIQUIDADA)
        advanceUntilIdle()
        m.vm.alternarArticulo(5012)
        m.vm.cambiarDescripcion("No enciende")

        m.vm.guardar()
        advanceUntilIdle()

        assertTrue(m.vm.state.value.sinUbicacion)
        assertNull(m.vm.state.value.fallo)
        val abrir = json(m.aperturas.guardadas.single().abrir.cuerpo)
        assertFalse("sin ubicación no viaja gps", abrir.has("gps_lat"))
    }

    /** La ubicación se pide sola al abrir la captura y queda en el estado. */
    @Test
    fun `la ubicacion se pide sola al abrir la captura`() = runTest(testDispatcher) {
        val m = mundo()
        advanceUntilIdle()

        assertEquals(GarantiasFixtures.UBICACION, m.vm.state.value.ubicacion)
        assertFalse(m.vm.state.value.sinUbicacion)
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

    // ── Desde el detalle de una venta del teléfono, con o sin lista del servidor ──

    @Test
    fun `desde el detalle con la venta en la lista se usa su venta_id y sus articulos`() =
        runTest(testDispatcher) {
            val m = mundo()

            m.vm.abrirDesdeVentaLocal(24037, "S00118233")
            advanceUntilIdle()
            val estado = m.vm.state.value
            assertEquals(ContratoDeVentasDelCliente.VENTA_LIQUIDADA, estado.ventaElegidaId)
            assertFalse(estado.capturaLibre)
            assertFalse(estado.vigenciaEnOficina)

            m.vm.alternarArticulo(5012)
            m.vm.cambiarDescripcion("Costura abierta")
            m.vm.guardar()
            advanceUntilIdle()

            val guardada = m.aperturas.guardadas.single()
            val abrir = json(guardada.abrir.cuerpo)
            assertEquals(118233, abrir.get("venta_id").asInt)
            assertFalse("con venta_id no viaja venta_folio", abrir.has("venta_folio"))
            assertEquals(5012, json(guardada.articulo.cuerpo).get("articulo_id").asInt)
            assertEquals("S00118233", guardada.folio.ventaFolio)
        }

    @Test
    fun `sin senal desde el detalle el folio se abre con el folio de la venta y articulo escrito`() =
        runTest(testDispatcher) {
            val m =
                mundo(
                    ventas = VentasDelClienteFalsas(
                        RespuestaDeVentas.falla(IOException("sin señal"))
                    )
                )

            m.vm.abrirDesdeVentaLocal(24037, "S00118233")
            advanceUntilIdle()
            val estado = m.vm.state.value
            assertEquals(FalloDeVentas.SIN_SENAL, estado.falloDeVentas)
            assertTrue(estado.capturaLibre)
            assertTrue("avisa que la oficina revisa la vigencia", estado.vigenciaEnOficina)
            assertTrue(estado.ofreceLaVentaLocal)

            m.vm.cambiarClaveDelArticulo("")
            m.vm.cambiarDescripcionDelArticulo("Lavadora blanca 19 kg")
            m.vm.cambiarDescripcion("No enciende")
            m.vm.guardar()
            advanceUntilIdle()

            assertNull(m.vm.state.value.fallo)
            assertEquals("clave-1", m.vm.state.value.folioCreado)
            val guardada = m.aperturas.guardadas.single()
            val abrir = json(guardada.abrir.cuerpo)
            assertEquals("S00118233", abrir.get("venta_folio").asString)
            assertFalse(abrir.has("venta_id"))
            assertEquals(24037, abrir.get("cliente_id").asInt)
            val articulo = json(guardada.articulo.cuerpo)
            assertEquals("Lavadora blanca 19 kg", articulo.get("description").asString)
            assertFalse(articulo.has("articulo_id"))
            assertEquals(1, m.encolado.veces)
        }

    @Test
    fun `una lista lenta no retiene el folio y se abre con el folio de la venta`() =
        runTest(testDispatcher) {
            val lenta = object : com.example.msp_app.feature.garantias.domain.port.VentasDelClientePort {
                override suspend fun ventas(clienteId: Int) =
                    kotlinx.coroutines.delay(60_000).let { ContratoDeVentasDelCliente.cliente() }

                override suspend fun ventaPorFolio(clienteId: Int, folio: String) =
                    ventas(clienteId)
            }
            val aperturas = AperturasFalsas()
            val vm = AbrirFolioViewModel(
                abrirFolio = AbrirFolioDeGarantia(
                    aperturas,
                    CuerposDeCapturaAdapter(),
                    ClavesFalsas(),
                    EncoladoFalso(),
                    FakeClock(GarantiasFixtures.AHORA)
                ),
                clientes = ClientesFalsos(),
                leerVentas = LeerVentasDelCliente(lenta),
                folios = FoliosFalsos(),
                ubicacionPort = UbicacionFalsa(),
                io = testDispatcher
            )

            vm.abrirDesdeVentaLocal(24037, "S00118233")
            testScheduler.advanceTimeBy(1_000)
            assertTrue("mientras espera, el botón no deja guardar", vm.state.value.cargandoVentas)
            testScheduler.advanceTimeBy(4_000)
            testScheduler.runCurrent()

            assertFalse(vm.state.value.cargandoVentas)
            assertEquals(FalloDeVentas.SIN_SENAL, vm.state.value.falloDeVentas)
            assertTrue(vm.state.value.capturaLibre)
        }

    @Test
    fun `con senal pero la venta fuera de la lista se abre con el folio de la venta`() =
        runTest(testDispatcher) {
            val m = mundo()

            m.vm.abrirDesdeVentaLocal(24037, "S00000001")
            advanceUntilIdle()
            val estado = m.vm.state.value
            assertNull(estado.falloDeVentas)
            assertTrue(estado.ventaFueraDeLista)
            assertTrue(estado.capturaLibre)
            assertNull(estado.ventaElegidaId)

            m.vm.cambiarDescripcionDelArticulo("Sala modular")
            m.vm.cambiarDescripcion("Se hundió el asiento")
            m.vm.guardar()
            advanceUntilIdle()

            val abrir = json(m.aperturas.guardadas.single().abrir.cuerpo)
            assertEquals("S00000001", abrir.get("venta_folio").asString)
            assertFalse(abrir.has("venta_id"))
        }

    @Test
    fun `desde el detalle una venta con garantia abierta no se abre ni cae en captura libre`() =
        runTest(testDispatcher) {
            val m = mundo()

            m.vm.abrirDesdeVentaLocal(24037, "S00109874")
            advanceUntilIdle()

            val estado = m.vm.state.value
            assertNull(estado.ventaElegidaId)
            assertFalse(
                "la venta salió en la lista: no es fuera de lista",
                estado.ventaFueraDeLista
            )
            assertFalse(estado.capturaLibre)
        }

    @Test
    fun `un 403 al leer la lista desde el detalle no abre la captura libre`() =
        runTest(testDispatcher) {
            val m =
                mundo(
                    ventas = VentasDelClienteFalsas(RespuestaDeVentas.falla(FalloDelServidor(403)))
                )

            m.vm.abrirDesdeVentaLocal(24037, "S00118233")
            advanceUntilIdle()

            assertEquals(FalloDeVentas.SIN_PERMISO, m.vm.state.value.falloDeVentas)
            assertFalse(m.vm.state.value.capturaLibre)
        }

    @Test
    fun `al volver la senal recargar usa la lista y elige la venta`() = runTest(testDispatcher) {
        val m = mundo(
            ventas = VentasDelClienteFalsas(
                RespuestaDeVentas.falla(IOException("sin señal")),
                RespuestaDeVentas.ok(ContratoDeVentasDelCliente.cliente())
            )
        )
        m.vm.abrirDesdeVentaLocal(24037, "S00118233")
        advanceUntilIdle()
        assertTrue(m.vm.state.value.capturaLibre)

        m.vm.recargarVentas()
        advanceUntilIdle()

        val estado = m.vm.state.value
        assertFalse(estado.capturaLibre)
        assertEquals(ContratoDeVentasDelCliente.VENTA_LIQUIDADA, estado.ventaElegidaId)
    }

    @Test
    fun `sin venta abre el folio con el cliente solo y sin venta_id ni venta_folio`() =
        runTest(testDispatcher) {
            val m = mundo(clientes = listOf(ClienteDeGarantia(24037, "JOSÉ LUIS RAMÍREZ OCHOA")))
            m.vm.cambiarBusqueda("ramírez")
            advanceUntilIdle()
            m.vm.elegirCliente(m.vm.state.value.clientes.single())
            advanceUntilIdle()

            m.vm.elegirSinVenta()
            val estado = m.vm.state.value
            assertTrue(estado.capturaLibre)
            assertNull(estado.ventaElegidaId)

            m.vm.cambiarDescripcionDelArticulo("Colchón matrimonial")
            m.vm.cambiarDescripcion("Se hunde")
            m.vm.guardar()
            advanceUntilIdle()

            val abrir = json(m.aperturas.guardadas.single().abrir.cuerpo)
            assertEquals(24037, abrir.get("cliente_id").asInt)
            assertFalse(abrir.has("venta_id"))
            assertFalse(abrir.has("venta_folio"))
            assertNull(m.aperturas.guardadas.single().folio.ventaFolio)
        }

    @Test
    fun `sin senal desde la busqueda tambien se ofrece sin venta y se abre`() =
        runTest(testDispatcher) {
            val m = mundo(
                clientes = listOf(ClienteDeGarantia(24037, "JOSÉ LUIS RAMÍREZ OCHOA")),
                ventas = VentasDelClienteFalsas(RespuestaDeVentas.falla(IOException("sin señal")))
            )
            m.vm.cambiarBusqueda("ramírez")
            advanceUntilIdle()
            m.vm.elegirCliente(m.vm.state.value.clientes.single())
            advanceUntilIdle()
            assertFalse("sin elegir, no hay captura libre", m.vm.state.value.capturaLibre)

            m.vm.elegirSinVenta()
            m.vm.cambiarDescripcionDelArticulo("Estufa")
            m.vm.cambiarDescripcion("No prende")
            m.vm.guardar()
            advanceUntilIdle()

            assertEquals("clave-1", m.vm.state.value.folioCreado)
            assertFalse(json(m.aperturas.guardadas.single().abrir.cuerpo).has("venta_id"))
        }

    @Test
    fun `volver a cargar no cambia el sin venta que el cobrador eligio ni borra lo escrito`() =
        runTest(testDispatcher) {
            val m = mundo(clientes = listOf(ClienteDeGarantia(24037, "JOSÉ LUIS RAMÍREZ OCHOA")))
            m.vm.cambiarBusqueda("ramírez")
            advanceUntilIdle()
            m.vm.elegirCliente(m.vm.state.value.clientes.single())
            advanceUntilIdle()
            assertEquals(
                ContratoDeVentasDelCliente.VENTA_LIQUIDADA,
                m.vm.state.value.ventaElegidaId
            )
            m.vm.elegirSinVenta()
            m.vm.cambiarDescripcionDelArticulo("Colchón matrimonial")

            m.vm.recargarVentas()
            advanceUntilIdle()

            val estado = m.vm.state.value
            assertTrue(estado.sinVenta)
            assertNull("no se le elige una venta", estado.ventaElegidaId)
            assertTrue(estado.articulosSeleccionados.isEmpty())
            assertTrue(estado.capturaLibre)
            assertEquals("Colchón matrimonial", estado.descripcionDelArticulo)
        }

    @Test
    fun `el folio del detalle con espacios se compara recortado con el de la lista`() =
        runTest(testDispatcher) {
            val m = mundo()

            m.vm.abrirDesdeVentaLocal(24037, " S00118233 ")
            advanceUntilIdle()
            m.vm.abrirDesdeVentaLocal(24037, "S00118233")
            advanceUntilIdle()

            assertEquals("la segunda llamada es la misma venta: no relee", 1, m.ventas.pedidos.size)
            assertEquals(
                ContratoDeVentasDelCliente.VENTA_LIQUIDADA,
                m.vm.state.value.ventaElegidaId
            )
        }

    @Test
    fun `en captura libre sin descripcion del articulo no se encola`() = runTest(testDispatcher) {
        val m =
            mundo(
                ventas = VentasDelClienteFalsas(RespuestaDeVentas.falla(IOException("sin señal")))
            )
        m.vm.abrirDesdeVentaLocal(24037, "S00118233")
        advanceUntilIdle()
        m.vm.cambiarDescripcion("No enciende")

        m.vm.guardar()
        advanceUntilIdle()

        assertEquals(FalloDeCaptura.SIN_DESCRIPCION_DEL_ARTICULO, m.vm.state.value.fallo)
        assertTrue(m.aperturas.guardadas.isEmpty())
    }

    @Test
    fun `elegir la venta de la lista despues de sin venta quita el sin venta`() =
        runTest(testDispatcher) {
            val m = mundo()
            m.vm.abrirDesdeVenta(24037, ContratoDeVentasDelCliente.VENTA_LIQUIDADA)
            advanceUntilIdle()

            m.vm.elegirSinVenta()
            assertTrue(m.vm.state.value.sinVenta)
            m.vm.elegirVenta(ContratoDeVentasDelCliente.VENTA_LIQUIDADA)

            assertFalse(m.vm.state.value.sinVenta)
            assertFalse(m.vm.state.value.capturaLibre)
        }

    @Test
    fun `desde la venta el nombre y la fecha se ven sin senal y no hay origen ni cambiar ni sin venta`() =
        runTest(testDispatcher) {
            val m = mundo(
                ventas = VentasDelClienteFalsas(RespuestaDeVentas.falla(IOException("sin señal")))
            )

            m.vm.abrirDesdeVentaLocal(24037, "S00118233", "JOSÉ LUIS RAMÍREZ OCHOA", "2026-03-14")
            advanceUntilIdle()

            val estado = m.vm.state.value
            assertTrue(estado.entradaDeVenta)
            assertEquals("JOSÉ LUIS RAMÍREZ OCHOA", estado.nombreDelCliente)
            assertEquals("2026-03-14", estado.ventaFecha)
            // Sin lista: artículo a mano, sin elegir otra venta.
            assertTrue(estado.capturaLibre)
            assertFalse(estado.sinVenta)

            // Ninguno de los controles que la entrada de venta no muestra la mueve.
            m.vm.elegirOrigen(OrigenDeFolio.PISO)
            m.vm.elegirSinVenta()
            m.vm.cambiarCliente()
            m.vm.cambiarBusqueda("otro")
            advanceUntilIdle()
            val despues = m.vm.state.value
            assertEquals(OrigenDeFolio.CLIENTE, despues.origen)
            assertFalse(despues.sinVenta)
            assertEquals(24037, despues.clienteElegido?.clienteId)
            assertEquals("JOSÉ LUIS RAMÍREZ OCHOA", despues.nombreDelCliente)
            assertEquals("", despues.busquedaDeCliente)
        }

    @Test
    fun `desde la venta con la venta en la lista se eligen sus articulos y el nombre del telefono manda`() =
        runTest(testDispatcher) {
            val m = mundo()

            m.vm.abrirDesdeVentaLocal(24037, "S00118233", "Nombre del teléfono", null)
            advanceUntilIdle()

            val estado = m.vm.state.value
            assertTrue(estado.entradaDeVenta)
            assertFalse(estado.capturaLibre)
            assertNotNull(estado.ventaElegida)
            assertEquals(listOf(5012, 5013), estado.ventaElegida?.articulos?.map { it.articuloId })
            assertEquals("Nombre del teléfono", estado.nombreDelCliente)
        }

    @Test
    fun `desde el cliente con no esta en el telefono es sin venta con el cliente puesto y sin controles`() =
        runTest(testDispatcher) {
            val m = mundo()

            m.vm.abrirSinVentaDeCliente(24037, "JOSÉ LUIS RAMÍREZ OCHOA")
            advanceUntilIdle()

            val estado = m.vm.state.value
            assertTrue(estado.entradaDeCliente)
            assertFalse(estado.entradaDeVenta)
            assertEquals("JOSÉ LUIS RAMÍREZ OCHOA", estado.nombreDelCliente)
            // Aunque el servidor trae ventas, no se elige ninguna: es sin venta.
            assertTrue(estado.sinVenta)
            assertNull(estado.ventaElegida)
            assertTrue(estado.capturaLibre)

            // Ni el origen, ni "Cambiar", ni buscar otro cliente la mueven.
            m.vm.elegirOrigen(OrigenDeFolio.PISO)
            m.vm.cambiarCliente()
            m.vm.cambiarBusqueda("otro")
            m.vm.elegirSinVenta()
            advanceUntilIdle()
            val despues = m.vm.state.value
            assertEquals(OrigenDeFolio.CLIENTE, despues.origen)
            assertEquals(24037, despues.clienteElegido?.clienteId)
            assertTrue(despues.sinVenta)
        }

    @Test
    fun `desde el cliente sin venta el folio se encola con el cliente y sin venta`() =
        runTest(testDispatcher) {
            val m = mundo()
            m.vm.abrirSinVentaDeCliente(24037, "JOSÉ LUIS RAMÍREZ OCHOA")
            advanceUntilIdle()
            m.vm.cambiarDescripcionDelArticulo("Lavadora blanca 19 kg")
            m.vm.cambiarDescripcion("No enciende")

            m.vm.guardar()
            advanceUntilIdle()

            assertNotNull(m.vm.state.value.folioCreado)
            val abrir = json(m.aperturas.guardadas.single().abrir.cuerpo)
            assertEquals(24037, abrir.get("cliente_id").asInt)
            assertFalse(abrir.has("venta_id"))
            assertFalse(abrir.has("venta_folio"))
        }

    private fun folioLocal(
        folioId: String? = null,
        estado: EstadoLocalDeFolio = EstadoLocalDeFolio.PENDIENTE_ENVIO,
        ventaFolio: String = "S00118233"
    ) = FolioSeguido(
        id = "local-1",
        folioId = folioId,
        origen = OrigenDeFolio.CLIENTE,
        clienteId = 24037,
        estadoLocal = estado,
        abiertoEn = GarantiasFixtures.AHORA,
        actualizadoEn = GarantiasFixtures.AHORA,
        ventaFolio = ventaFolio
    )

    /** Sin señal y con un folio por enviar en Room: se dice de entrada y no se registra otro. */
    @Test
    fun `desde la venta con un folio por enviar sin senal no deja registrar otra garantia`() =
        runTest(testDispatcher) {
            val m = mundo(
                ventas = VentasDelClienteFalsas(RespuestaDeVentas.falla(IOException("sin señal"))),
                folios = FoliosFalsos(mutableListOf(folioLocal()))
            )
            m.vm.abrirDesdeVentaLocal(24037, "S00118233", "JOSÉ LUIS RAMÍREZ OCHOA", null)
            advanceUntilIdle()
            assertEquals("por enviar", m.vm.state.value.garantiaAbiertaAlGuardar?.folio)
            assertEquals("local-1", m.vm.state.value.garantiaAbiertaAlGuardar?.id)

            m.vm.cambiarDescripcionDelArticulo("Lavadora")
            m.vm.cambiarDescripcion("No enciende")
            m.vm.guardar()
            advanceUntilIdle()

            assertNull("se registró otra garantía de la misma venta", m.vm.state.value.folioCreado)
            assertTrue(m.aperturas.guardadas.isEmpty())
        }

    /** Carrera: la captura se abrió antes de que el folio existiera; al guardar se vuelve a mirar Room. */
    @Test
    fun `un folio que aparece despues de abrir la captura tambien bloquea el registro`() =
        runTest(testDispatcher) {
            val folios = FoliosFalsos()
            val m = mundo(
                ventas = VentasDelClienteFalsas(RespuestaDeVentas.falla(IOException("sin señal"))),
                folios = folios
            )
            m.vm.abrirDesdeVentaLocal(24037, "S00118233", "JOSÉ LUIS RAMÍREZ OCHOA", null)
            advanceUntilIdle()
            assertNull(m.vm.state.value.garantiaAbiertaAlGuardar)
            folios.sembrar(folioLocal(folioId = "srv-1", estado = EstadoLocalDeFolio.ABIERTO))
            m.vm.cambiarDescripcionDelArticulo("Lavadora")
            m.vm.cambiarDescripcion("No enciende")

            m.vm.guardar()
            advanceUntilIdle()

            assertEquals("abierta", m.vm.state.value.garantiaAbiertaAlGuardar?.folio)
            assertTrue(m.aperturas.guardadas.isEmpty())
        }

    /** Control positivo: un folio rechazado o de otra venta NO bloquea; el registro sí se encola. */
    @Test
    fun `un folio rechazado o de otra venta no bloquea el registro`() = runTest(testDispatcher) {
        val folios = FoliosFalsos(
            mutableListOf(
                folioLocal(estado = EstadoLocalDeFolio.RECHAZADO),
                folioLocal(ventaFolio = "S99999999").copy(id = "otro")
            )
        )
        val m = mundo(
            ventas = VentasDelClienteFalsas(RespuestaDeVentas.falla(IOException("sin señal"))),
            folios = folios
        )
        m.vm.abrirDesdeVentaLocal(24037, "S00118233", "JOSÉ LUIS RAMÍREZ OCHOA", null)
        advanceUntilIdle()
        m.vm.cambiarDescripcionDelArticulo("Lavadora")
        m.vm.cambiarDescripcion("No enciende")

        m.vm.guardar()
        advanceUntilIdle()

        assertNull(m.vm.state.value.garantiaAbiertaAlGuardar)
        assertNotNull(m.vm.state.value.folioCreado)
    }

    @Test
    fun `la bandeja sigue con origen y sin venta`() = runTest(testDispatcher) {
        val m = mundo(clientes = listOf(ClienteDeGarantia(24037, "JOSÉ LUIS RAMÍREZ OCHOA")))

        m.vm.elegirOrigen(OrigenDeFolio.PISO)
        assertEquals(OrigenDeFolio.PISO, m.vm.state.value.origen)
        m.vm.elegirOrigen(OrigenDeFolio.CLIENTE)
        m.vm.cambiarBusqueda("ramírez")
        advanceUntilIdle()
        m.vm.elegirCliente(m.vm.state.value.clientes.single())
        advanceUntilIdle()
        m.vm.elegirSinVenta()

        assertFalse(m.vm.state.value.entradaDeVenta)
        assertTrue(m.vm.state.value.sinVenta)
        m.vm.cambiarCliente()
        assertNull(m.vm.state.value.clienteElegido)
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
