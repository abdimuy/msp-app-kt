package com.example.msp_app.feature.garantias.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.example.msp_app.core.testing.time.FakeClock
import com.example.msp_app.feature.garantias.application.FalloDeCaptura
import com.example.msp_app.feature.garantias.application.LeerDetalleDeFolio
import com.example.msp_app.feature.garantias.application.RecolectarGarantia
import com.example.msp_app.feature.garantias.domain.model.AccionDeGarantia
import com.example.msp_app.feature.garantias.domain.model.ComandoDeGarantia
import com.example.msp_app.feature.garantias.domain.model.DetalleDeGarantia
import com.example.msp_app.feature.garantias.domain.model.EstadoDeComando
import com.example.msp_app.feature.garantias.domain.model.EstadoLocalDeFolio
import com.example.msp_app.feature.garantias.domain.model.FolioSeguido
import com.example.msp_app.feature.garantias.domain.model.FotoDeCaptura
import com.example.msp_app.feature.garantias.domain.model.OperacionDeGarantia
import com.example.msp_app.feature.garantias.domain.model.OrigenDeFolio
import com.example.msp_app.feature.garantias.domain.model.Ubicacion
import com.example.msp_app.feature.garantias.domain.port.UbicacionDeGarantiaPort
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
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
 * La recolección de un artículo (prueba 7 del brief).
 *
 * Lo que estas pruebas protegen: que "Recolectar" y su etapa destino salgan
 * **sólo** de las `acciones_disponibles` del artículo que manda el servidor
 * (`avanzar_articulo` hacia `recolectado`), con la etiqueta del servidor; que
 * un artículo en una etapa de oficina nunca encole su avance desde el teléfono;
 * que un doble toque no encole dos avances; y que la recolección se guarde
 * **igual** sin GPS, con sus fotos.
 *
 * Los detalles vienen de [RespuestasDelServidorMedidas]: la forma real de la
 * respuesta, no un catálogo recortado. El catálogo recortado de antes escondía
 * el defecto medido: un artículo `en_taller` encolaba `reparado_taller` con el
 * botón "Marcar recolectado".
 */
@OptIn(ExperimentalCoroutinesApi::class)
class RecoleccionViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Suppress("LongParameterList") // el mundo de la prueba: cada pieza es un eje a variar.
    private fun viewModel(
        foliosIniciales: List<FolioSeguido> = listOf(folioAbierto()),
        comandos: List<ComandoDeGarantia> = listOf(articuloEnviado()),
        detalle: DetalleDeGarantia? = pendienteDeRecoleccion(),
        ubicacion: Ubicacion? = Ubicacion(latitud = 19.4326, longitud = -99.1332),
        foto: FotoDeCaptura? = FotoDeCaptura("foto-1", "fotos/foto-1.jpg", "image/jpeg"),
        puertoDeUbicacion: UbicacionDeGarantiaPort? = null
    ): RecoleccionMundo {
        val folios = FoliosFalsos(foliosIniciales.toMutableList())
        val fotos = FotosFalsas()
        val cola = ColaFalsa(comandos.toMutableList(), fotos)
        val archivos = ArchivosFalsos()
        val camara = CamaraFalsa(foto = foto)
        val vm = RecoleccionViewModel(
            leerDetalle = LeerDetalleDeFolio(
                folios = folios,
                cola = cola,
                fotos = fotos,
                remotas = RemotasFalsas(detalle = detalle),
                cuerpos = CuerposFalsos()
            ),
            recolectar = RecolectarGarantia(
                folios = folios,
                cola = cola,
                cuerpos = CuerposFalsos(),
                claves = ClavesFalsas(),
                encolado = EncoladoFalso(),
                reloj = FakeClock(GarantiasFixtures.AHORA)
            ),
            camara = camara,
            ubicacionPort = puertoDeUbicacion ?: UbicacionFalsa(ubicacion = ubicacion),
            archivos = archivos,
            savedStateHandle = SavedStateHandle(
                mapOf(
                    GarantiasV2Rutas.ARG_FOLIO to FOLIO,
                    GarantiasV2Rutas.ARG_ARTICULO to ARTICULO
                )
            ),
            io = testDispatcher
        )
        return RecoleccionMundo(vm = vm, cola = cola, fotos = fotos, archivos = archivos)
    }

    @Test
    fun `un articulo en taller no ofrece recolectar ni encola reparado_taller`() =
        runTest(testDispatcher) {
            val mundo = viewModel(
                detalle = RespuestasDelServidorMedidas.detalle(
                    origen = "cliente",
                    estado = "en_proceso",
                    etapa = "en_taller",
                    ubicacion = "taller",
                    accionesDelArticulo = RespuestasDelServidorMedidas.ARTICULO_CLIENTE_EN_PROCESO_EN_TALLER,
                    accionesDelFolio = RespuestasDelServidorMedidas.FOLIO_CLIENTE_EN_PROCESO
                )
            )

            mundo.vm.cargar()
            advanceUntilIdle()
            mundo.vm.tomarFoto()
            mundo.vm.fotoTomada()
            advanceUntilIdle()

            val estado = mundo.vm.state.value
            assertEquals("en_taller", estado.etapa)
            assertTrue("Marcar reparado es de la oficina", estado.acciones.isEmpty())
            assertNull(estado.accionElegida)
            assertFalse(estado.sePuedeGuardar)

            mundo.vm.guardar()
            advanceUntilIdle()

            assertEquals(FalloDeCaptura.SIN_ACCION, mundo.vm.state.value.fallo)
            assertTrue(mundo.cola.encolados.isEmpty())
        }

    @Test
    fun `pendiente de recoleccion ofrece recolectar con la etiqueta del servidor`() =
        runTest(testDispatcher) {
            val mundo = viewModel()

            mundo.vm.cargar()
            advanceUntilIdle()

            val estado = mundo.vm.state.value
            assertEquals(
                listOf(AccionDeGarantia(etapaDestino = "recolectado", etiqueta = "Recolectar")),
                estado.acciones
            )
            assertEquals("recolectado", estado.accionElegida)
        }

    @Test
    fun `un articulo registrado de cliente en proceso ofrece solo recolectar, no programar`() =
        runTest(testDispatcher) {
            // El servidor lista las dos; "Programar recolección" es agenda de
            // la oficina y no sale en el teléfono.
            val mundo = viewModel(
                detalle = RespuestasDelServidorMedidas.detalle(
                    origen = "cliente",
                    estado = "en_proceso",
                    etapa = "registrado",
                    ubicacion = "domicilio_cliente",
                    accionesDelArticulo = RespuestasDelServidorMedidas.ARTICULO_CLIENTE_EN_PROCESO_REGISTRADO,
                    accionesDelFolio = RespuestasDelServidorMedidas.FOLIO_CLIENTE_EN_PROCESO
                )
            )

            mundo.vm.cargar()
            advanceUntilIdle()

            assertEquals(
                listOf(AccionDeGarantia(etapaDestino = "recolectado", etiqueta = "Recolectar")),
                mundo.vm.state.value.acciones
            )
            assertEquals("recolectado", mundo.vm.state.value.accionElegida)
        }

    @Test
    fun `con el servidor anterior un articulo registrado en proceso no ofrece programar`() =
        runTest(testDispatcher) {
            val mundo = viewModel(
                detalle = RespuestasDelServidorMedidas.detalle(
                    origen = "cliente",
                    estado = "en_proceso",
                    etapa = "registrado",
                    ubicacion = "domicilio_cliente",
                    accionesDelArticulo =
                    RespuestasDelServidorMedidas.ARTICULO_CLIENTE_EN_PROCESO_REGISTRADO_SERVIDOR_ANTERIOR,
                    accionesDelFolio = RespuestasDelServidorMedidas.FOLIO_CLIENTE_EN_PROCESO
                )
            )

            mundo.vm.cargar()
            advanceUntilIdle()

            assertTrue(mundo.vm.state.value.acciones.isEmpty())
            assertNull(mundo.vm.state.value.accionElegida)
        }

    @Test
    fun `un articulo de piso no ofrece recibir en revision`() = runTest(testDispatcher) {
        val mundo = viewModel(
            detalle = RespuestasDelServidorMedidas.detalle(
                origen = "piso",
                estado = "en_proceso",
                etapa = "registrado",
                ubicacion = "almacen_revision",
                accionesDelArticulo = RespuestasDelServidorMedidas.ARTICULO_PISO_EN_PROCESO_REGISTRADO,
                accionesDelFolio = RespuestasDelServidorMedidas.FOLIO_CLIENTE_EN_PROCESO
            )
        )

        mundo.vm.cargar()
        advanceUntilIdle()

        assertTrue(mundo.vm.state.value.acciones.isEmpty())
    }

    @Test
    fun `con el servidor anterior un folio abierto no ofrece acciones`() = runTest(testDispatcher) {
        val mundo = viewModel(
            detalle = RespuestasDelServidorMedidas.detalle(
                origen = "cliente",
                estado = "abierto",
                etapa = "registrado",
                ubicacion = "domicilio_cliente",
                accionesDelArticulo =
                RespuestasDelServidorMedidas.ARTICULO_CLIENTE_ABIERTO_REGISTRADO_SERVIDOR_ANTERIOR,
                accionesDelFolio = RespuestasDelServidorMedidas.FOLIO_CLIENTE_ABIERTO
            )
        )

        mundo.vm.cargar()
        advanceUntilIdle()

        assertTrue(mundo.vm.state.value.acciones.isEmpty())
    }

    @Test
    fun `un servidor viejo sin acciones_disponibles no ofrece nada y no truena`() =
        runTest(testDispatcher) {
            val mundo = viewModel(
                detalle = RespuestasDelServidorMedidas.detalle(
                    origen = "cliente",
                    estado = "en_proceso",
                    etapa = "pendiente_recoleccion",
                    ubicacion = "domicilio_cliente",
                    accionesDelArticulo = null,
                    accionesDelFolio = null
                )
            )

            mundo.vm.cargar()
            advanceUntilIdle()

            val estado = mundo.vm.state.value
            assertFalse(estado.cargando)
            assertEquals("pendiente_recoleccion", estado.etapa)
            assertTrue(estado.acciones.isEmpty())
            assertFalse(estado.sePuedeGuardar)
        }

    @Test
    fun `sin detalle del servidor no se ofrece accion ni se guarda`() = runTest(testDispatcher) {
        val mundo = viewModel(detalle = null)

        mundo.vm.cargar()
        advanceUntilIdle()
        mundo.vm.tomarFoto()
        mundo.vm.fotoTomada()
        advanceUntilIdle()

        assertTrue(mundo.vm.state.value.acciones.isEmpty())
        mundo.vm.guardar()
        advanceUntilIdle()

        assertEquals(FalloDeCaptura.SIN_ACCION, mundo.vm.state.value.fallo)
        assertTrue(mundo.cola.encolados.isEmpty())
    }

    @Test
    fun `dos toques a guardar encolan una sola recoleccion`() = runTest(testDispatcher) {
        val mundo = viewModel()

        mundo.vm.cargar()
        advanceUntilIdle()
        mundo.vm.tomarFoto()
        mundo.vm.fotoTomada()
        advanceUntilIdle()

        mundo.vm.guardar()
        advanceUntilIdle()
        assertTrue(mundo.vm.state.value.guardado)
        mundo.vm.guardar()
        advanceUntilIdle()
        // La ruta suelta la señal al navegar; un toque tardío tampoco encola.
        mundo.vm.guardadoNavegado()
        mundo.vm.guardar()
        advanceUntilIdle()

        assertEquals(
            listOf(OperacionDeGarantia.AVANZAR_ARTICULO),
            mundo.cola.encolados.map { it.operacion }
        )
    }

    @Test
    fun `guardar encola la recoleccion con sus fotos`() = runTest(testDispatcher) {
        val mundo = viewModel()

        mundo.vm.cargar()
        advanceUntilIdle()

        mundo.vm.tomarFoto()
        assertNotNull("la ruta publica el destino de la camara", mundo.vm.state.value.destinoDeFoto)
        mundo.vm.fotoTomada()
        advanceUntilIdle()
        assertEquals(1, mundo.vm.state.value.fotos.size)

        mundo.vm.guardar()
        advanceUntilIdle()

        assertTrue(mundo.vm.state.value.guardado)
        // El folio ya está en proceso (lo dice el servidor): sólo se encola el avance.
        assertEquals(
            listOf(OperacionDeGarantia.AVANZAR_ARTICULO),
            mundo.cola.encolados.map { it.operacion }
        )
        assertTrue(
            "la etapa destino es la del servidor",
            checkNotNull(mundo.cola.encolados.single().cuerpo).contains("recolectado")
        )
        assertEquals(1, mundo.fotos.guardadas.size)
        assertEquals("foto-1", mundo.fotos.guardadas.single().clave)
    }

    @Test
    fun `sin fotos la recoleccion se bloquea y no encola`() = runTest(testDispatcher) {
        val mundo = viewModel()

        mundo.vm.cargar()
        advanceUntilIdle()
        assertFalse("sePuedeGuardar exige al menos una foto", mundo.vm.state.value.sePuedeGuardar)

        mundo.vm.guardar()
        advanceUntilIdle()

        assertEquals(FalloDeCaptura.SIN_FOTOS, mundo.vm.state.value.fallo)
        assertTrue(mundo.cola.encolados.isEmpty())
    }

    /** Como Entregar: el GPS se pide solo al abrir, sin que nadie toque la píldora. */
    @Test
    fun `la ubicacion se pide sola al abrir la pantalla`() = runTest(testDispatcher) {
        val mundo = viewModel()

        advanceUntilIdle()

        assertEquals(
            Ubicacion(latitud = 19.4326, longitud = -99.1332),
            mundo.vm.state.value.ubicacion
        )
    }

    /** Control positivo: si el GPS no llega, no hay ubicación y la pantalla lo sabe. */
    @Test
    fun `si el gps no llega no hay ubicacion y no se esta pidiendo`() = runTest(testDispatcher) {
        val mundo = viewModel(ubicacion = null)

        advanceUntilIdle()

        assertNull(mundo.vm.state.value.ubicacion)
        assertFalse(mundo.vm.state.value.pidiendoUbicacion)
    }

    @Test
    fun `sin ubicacion la recoleccion se guarda igual y el aviso no bloquea`() = runTest(
        testDispatcher
    ) {
        val mundo = viewModel(ubicacion = null)

        mundo.vm.cargar()
        advanceUntilIdle()
        mundo.vm.tomarFoto()
        mundo.vm.fotoTomada()
        advanceUntilIdle()

        mundo.vm.guardar()
        advanceUntilIdle()

        assertNull(mundo.vm.state.value.ubicacion)
        assertTrue(mundo.vm.state.value.guardado)
        assertEquals(
            listOf(OperacionDeGarantia.AVANZAR_ARTICULO),
            mundo.cola.encolados.map { it.operacion }
        )
    }

    @Test
    fun `si el cobrador sale mientras espera el gps el comando ya quedo en la cola`() = runTest(
        testDispatcher
    ) {
        val lento = object : UbicacionDeGarantiaPort {
            override suspend fun ubicacionActual(): Ubicacion? {
                delay(60_000)
                return null
            }
        }
        val mundo = viewModel(puertoDeUbicacion = lento)
        mundo.vm.cargar()
        advanceUntilIdle()
        mundo.vm.tomarFoto()
        mundo.vm.fotoTomada()
        advanceUntilIdle()

        mundo.vm.guardar()
        advanceTimeBy(1_000)
        mundo.vm.viewModelScope.cancel()
        advanceUntilIdle()

        assertEquals(
            listOf(OperacionDeGarantia.AVANZAR_ARTICULO),
            mundo.cola.encolados.map { it.operacion }
        )
    }

    @Test
    fun `una foto cancelada no se suma y borra el crudo`() = runTest(testDispatcher) {
        val mundo = viewModel()

        mundo.vm.cargar()
        advanceUntilIdle()
        mundo.vm.tomarFoto()
        mundo.vm.fotoCancelada()
        advanceUntilIdle()

        assertTrue(mundo.vm.state.value.fotos.isEmpty())
        assertEquals(listOf("fotos/foto-1.jpg"), mundo.archivos.borrados)
    }

    @Test
    fun `una foto que la camara no pudo guardar se reporta`() = runTest(testDispatcher) {
        val mundo = viewModel(foto = null)

        mundo.vm.cargar()
        advanceUntilIdle()
        mundo.vm.tomarFoto()
        mundo.vm.fotoTomada()
        advanceUntilIdle()

        assertTrue(mundo.vm.state.value.fotos.isEmpty())
        assertEquals(FalloDeCaptura.FOTO_NO_GUARDADA, mundo.vm.state.value.fallo)
    }

    @Test
    fun `folio de cliente abierto con articulo registrado recolecta con un solo avance`() =
        runTest(testDispatcher) {
            val mundo = viewModel(
                detalle = RespuestasDelServidorMedidas.detalle(
                    origen = "cliente",
                    estado = "abierto",
                    etapa = "registrado",
                    ubicacion = "domicilio_cliente",
                    accionesDelArticulo =
                    RespuestasDelServidorMedidas.ARTICULO_CLIENTE_ABIERTO_REGISTRADO,
                    accionesDelFolio = RespuestasDelServidorMedidas.FOLIO_CLIENTE_ABIERTO
                )
            )

            mundo.vm.cargar()
            advanceUntilIdle()
            assertEquals(
                listOf(AccionDeGarantia(etapaDestino = "recolectado", etiqueta = "Recolectar")),
                mundo.vm.state.value.acciones
            )
            mundo.vm.tomarFoto()
            mundo.vm.fotoTomada()
            advanceUntilIdle()
            mundo.vm.guardar()
            advanceUntilIdle()

            val avance = mundo.cola.encolados.single()
            assertEquals(OperacionDeGarantia.AVANZAR_ARTICULO, avance.operacion)
            assertEquals(ARTICULO, avance.articuloRef)
            assertEquals("""{"etapa":"recolectado"}""", avance.cuerpo)
        }

    @Test
    fun `recien abierto sin senal ofrece recolectar y encola un solo avance`() =
        runTest(testDispatcher) {
            val mundo = viewModel(
                foliosIniciales = listOf(
                    GarantiasFixtures.folio(id = FOLIO, origen = OrigenDeFolio.CLIENTE)
                ),
                comandos = listOf(
                    GarantiasFixtures.comando(
                        id = 1,
                        folioRef = FOLIO,
                        operacion = OperacionDeGarantia.ABRIR_FOLIO
                    ),
                    GarantiasFixtures.comando(
                        id = 2,
                        folioRef = FOLIO,
                        articuloRef = ARTICULO,
                        operacion = OperacionDeGarantia.AGREGAR_ARTICULO
                    ).copy(cuerpo = "articulo|REF-19KG|Refrigerador 19 pies")
                ),
                detalle = null
            )

            mundo.vm.cargar()
            advanceUntilIdle()
            val estado = mundo.vm.state.value
            assertEquals("Refrigerador 19 pies", estado.articuloDescripcion)
            assertEquals("registrado", estado.etapa)
            assertEquals("recolectado", estado.accionElegida)
            mundo.vm.tomarFoto()
            mundo.vm.fotoTomada()
            advanceUntilIdle()
            mundo.vm.guardar()
            advanceUntilIdle()

            assertEquals(
                listOf(OperacionDeGarantia.AVANZAR_ARTICULO),
                mundo.cola.encolados.map { it.operacion }
            )
            assertEquals(ARTICULO, mundo.cola.encolados.single().articuloRef)
        }

    @Test
    fun `recien abierto de piso sin senal no ofrece recolectar`() = runTest(testDispatcher) {
        val mundo = viewModel(
            foliosIniciales = listOf(
                GarantiasFixtures.folio(id = FOLIO, origen = OrigenDeFolio.PISO)
            ),
            comandos = listOf(
                GarantiasFixtures.comando(
                    id = 2,
                    folioRef = FOLIO,
                    articuloRef = ARTICULO,
                    operacion = OperacionDeGarantia.AGREGAR_ARTICULO
                ).copy(cuerpo = "articulo|REF-19KG|Refrigerador 19 pies")
            ),
            detalle = null
        )

        mundo.vm.cargar()
        advanceUntilIdle()

        assertTrue(mundo.vm.state.value.acciones.isEmpty())
    }

    private fun folioAbierto(origen: OrigenDeFolio = OrigenDeFolio.CLIENTE): FolioSeguido =
        GarantiasFixtures.folio(
            id = FOLIO,
            folioId = "folio-servidor-1",
            origen = origen,
            estadoLocal = EstadoLocalDeFolio.ABIERTO
        )

    /** El ViewModel y las piezas que la prueba necesita para afirmar sobre él. */
    private data class RecoleccionMundo(
        val vm: RecoleccionViewModel,
        val cola: ColaFalsa,
        val fotos: FotosFalsas,
        val archivos: ArchivosFalsos
    )

    private companion object {
        const val FOLIO = "folio-local-1"
        const val ARTICULO = "articulo-local-1"

        /**
         * El `agregar_articulo` que ya salió: enlaza la referencia local del
         * artículo con su id del servidor, como en la cola real.
         */
        fun articuloEnviado(): ComandoDeGarantia = GarantiasFixtures.comando(
            id = 1,
            folioRef = FOLIO,
            estado = EstadoDeComando.ENVIADO,
            articuloRef = ARTICULO,
            articuloId = "articulo-servidor-1",
            operacion = OperacionDeGarantia.AGREGAR_ARTICULO
        )

        /** Cliente `en_proceso` con el artículo `pendiente_recoleccion`: se recolecta. */
        fun pendienteDeRecoleccion(): DetalleDeGarantia = RespuestasDelServidorMedidas.detalle(
            origen = "cliente",
            estado = "en_proceso",
            etapa = "pendiente_recoleccion",
            ubicacion = "domicilio_cliente",
            accionesDelArticulo =
            RespuestasDelServidorMedidas.ARTICULO_CLIENTE_EN_PROCESO_PENDIENTE_RECOLECCION,
            accionesDelFolio = RespuestasDelServidorMedidas.FOLIO_CLIENTE_EN_PROCESO
        )
    }
}
