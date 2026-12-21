package com.example.msp_app.feature.garantias.ui

import androidx.lifecycle.SavedStateHandle
import com.example.msp_app.core.testing.time.FakeClock
import com.example.msp_app.feature.garantias.application.FalloDeCaptura
import com.example.msp_app.feature.garantias.application.LeerDetalleDeFolio
import com.example.msp_app.feature.garantias.application.RecolectarGarantia
import com.example.msp_app.feature.garantias.domain.model.AccionDeGarantia
import com.example.msp_app.feature.garantias.domain.model.AccionDisponibleDeArticulo
import com.example.msp_app.feature.garantias.domain.model.CatalogoDeGarantias
import com.example.msp_app.feature.garantias.domain.model.ComandoDeGarantia
import com.example.msp_app.feature.garantias.domain.model.DetalleDeGarantia
import com.example.msp_app.feature.garantias.domain.model.EstadoLocalDeFolio
import com.example.msp_app.feature.garantias.domain.model.EtapaYOrigen
import com.example.msp_app.feature.garantias.domain.model.FolioSeguido
import com.example.msp_app.feature.garantias.domain.model.FotoDeCaptura
import com.example.msp_app.feature.garantias.domain.model.OperacionDeGarantia
import com.example.msp_app.feature.garantias.domain.model.OrigenDeFolio
import com.example.msp_app.feature.garantias.domain.model.Ubicacion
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
 * La recolección de un artículo (prueba 7 del brief).
 *
 * Lo que estas pruebas protegen: que las acciones salgan **sólo** del catálogo
 * del servidor (sin catálogo no hay acciones ni se guarda), y que la
 * recolección se guarde **igual** sin GPS, con sus fotos y su clave generada
 * una sola vez.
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
        comandos: List<ComandoDeGarantia> = emptyList(),
        detalle: DetalleDeGarantia? = null,
        catalogo: CatalogoDeGarantias = CATALOGO_REAL_DEL_SERVIDOR,
        ubicacion: Ubicacion? = Ubicacion(latitud = 19.4326, longitud = -99.1332),
        foto: FotoDeCaptura? = FotoDeCaptura("foto-1", "fotos/foto-1.jpg", "image/jpeg")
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
                remotas = RemotasFalsas(detalle = detalle)
            ),
            catalogo = CatalogoFalso(catalogo = catalogo),
            recolectar = RecolectarGarantia(
                folios = folios,
                cola = cola,
                cuerpos = CuerposFalsos(),
                claves = ClavesFalsas(),
                encolado = EncoladoFalso(),
                reloj = FakeClock(GarantiasFixtures.AHORA)
            ),
            camara = camara,
            ubicacionPort = UbicacionFalsa(ubicacion = ubicacion),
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
    fun `sin catalogo no ofrece acciones ni deja guardar`() = runTest(testDispatcher) {
        val mundo = viewModel(catalogo = CatalogoDeGarantias.SIN_CATALOGO)

        mundo.vm.cargar()
        advanceUntilIdle()
        mundo.vm.tomarFoto()
        mundo.vm.fotoTomada()
        advanceUntilIdle()

        val estado = mundo.vm.state.value
        assertFalse(estado.cargando)
        assertTrue(estado.catalogoVacio)
        assertTrue(estado.acciones.isEmpty())
        assertNull(estado.accionElegida)
        assertFalse(estado.sePuedeGuardar)

        mundo.vm.guardar()
        advanceUntilIdle()

        assertEquals(FalloDeCaptura.SIN_ACCION, mundo.vm.state.value.fallo)
        assertTrue(mundo.cola.encolados.isEmpty())
    }

    @Test
    fun `un folio de piso en registrado ofrece lo que el catalogo dice`() =
        runTest(testDispatcher) {
            val mundo = viewModel()

            mundo.vm.cargar()
            advanceUntilIdle()

            val estado = mundo.vm.state.value
            assertEquals("en_revision", estado.acciones.single().etapaDestino)
            assertEquals("en_revision", estado.accionElegida)
            assertFalse(estado.catalogoVacio)
        }

    @Test
    fun `un folio de cliente en registrado ofrece programar la recoleccion`() =
        runTest(testDispatcher) {
            val mundo = viewModel(
                foliosIniciales = listOf(folioAbierto(origen = OrigenDeFolio.CLIENTE))
            )

            mundo.vm.cargar()
            advanceUntilIdle()

            val estado = mundo.vm.state.value
            assertEquals("pendiente_recoleccion", estado.acciones.single().etapaDestino)
            assertEquals("pendiente_recoleccion", estado.accionElegida)
        }

    @Test
    fun `con catalogo solo se ofrece lo que publica el servidor`() = runTest(testDispatcher) {
        val catalogo = CatalogoDeGarantias(
            porEtapaYOrigen = mapOf(
                EtapaYOrigen("registrado", OrigenDeFolio.PISO) to listOf(
                    AccionDeGarantia(etapaDestino = "enviar_proveedor", etiqueta = "Enviar a proveedor")
                )
            )
        )
        val mundo = viewModel(catalogo = catalogo)

        mundo.vm.cargar()
        advanceUntilIdle()

        val estado = mundo.vm.state.value
        assertEquals("enviar_proveedor", estado.acciones.single().etapaDestino)
        assertEquals("enviar_proveedor", estado.accionElegida)
        assertFalse(estado.catalogoVacio)
    }

    @Test
    fun `con detalle remoto usa solo acciones_disponibles con su etiqueta`() =
        runTest(testDispatcher) {
            val mundo = viewModel(
                foliosIniciales = listOf(folioAbierto(origen = OrigenDeFolio.CLIENTE)),
                comandos = listOf(
                    GarantiasFixtures.comando(
                        id = 1,
                        articuloRef = ARTICULO,
                        articuloId = "articulo-servidor-1"
                    )
                ),
                detalle = GarantiasFixtures.detalle(
                    origen = OrigenDeFolio.CLIENTE,
                    estado = "en_proceso",
                    articulos = listOf(
                        GarantiasFixtures.articulo(
                            etapa = "pendiente_recoleccion",
                            accionesDisponibles = listOf(
                                AccionDisponibleDeArticulo(
                                    accion = AccionDisponibleDeArticulo.ACCION_AVANZAR,
                                    etiqueta = "Recolectar",
                                    etapaDestino = "recolectado"
                                ),
                                AccionDisponibleDeArticulo(
                                    accion = "mover_articulo",
                                    etiqueta = "Mover de ubicación"
                                )
                            )
                        )
                    )
                )
            )

            mundo.vm.cargar()
            advanceUntilIdle()

            val estado = mundo.vm.state.value
            assertEquals(
                listOf(AccionDeGarantia(etapaDestino = "recolectado", etiqueta = "Recolectar")),
                estado.acciones
            )
            assertEquals("recolectado", estado.accionElegida)
            assertFalse(estado.catalogoVacio)
        }

    @Test
    fun `en etapa de oficina sin avanzar_articulo en acciones_disponibles no ofrece acciones`() =
        runTest(testDispatcher) {
            val mundo = viewModel(
                comandos = listOf(
                    GarantiasFixtures.comando(
                        id = 1,
                        articuloRef = ARTICULO,
                        articuloId = "articulo-servidor-1"
                    )
                ),
                detalle = GarantiasFixtures.detalle(
                    estado = "en_proceso",
                    articulos = listOf(
                        GarantiasFixtures.articulo(
                            etapa = "en_taller",
                            accionesDisponibles = listOf(
                                AccionDisponibleDeArticulo(
                                    accion = "cambio_fisico",
                                    etiqueta = "Autorizar cambio físico"
                                )
                            )
                        )
                    )
                )
            )

            mundo.vm.cargar()
            advanceUntilIdle()

            val estado = mundo.vm.state.value
            assertEquals("en_taller", estado.etapa)
            assertTrue(estado.acciones.isEmpty())
            assertNull(estado.accionElegida)
            assertFalse(estado.sePuedeGuardar)
        }

    @Test
    fun `una etapa ya recolectada no ofrece ninguna accion`() = runTest(testDispatcher) {
        val mundo = viewModel(
            comandos = listOf(
                GarantiasFixtures.comando(
                    id = 1,
                    articuloRef = ARTICULO,
                    articuloId = "articulo-servidor-1"
                )
            ),
            detalle = GarantiasFixtures.detalle(
                articulos = listOf(GarantiasFixtures.articulo(etapa = "recolectado"))
            )
        )

        mundo.vm.cargar()
        advanceUntilIdle()

        val estado = mundo.vm.state.value
        assertEquals("recolectado", estado.etapa)
        assertTrue(estado.acciones.isEmpty())
        assertNull(estado.accionElegida)
        assertFalse(estado.sePuedeGuardar)
    }

    @Test
    fun `guardar sin accion elegida no encola`() = runTest(testDispatcher) {
        val mundo = viewModel(
            comandos = listOf(
                GarantiasFixtures.comando(
                    id = 1,
                    articuloRef = ARTICULO,
                    articuloId = "articulo-servidor-1"
                )
            ),
            detalle = GarantiasFixtures.detalle(
                articulos = listOf(GarantiasFixtures.articulo(etapa = "recolectado"))
            )
        )

        mundo.vm.cargar()
        advanceUntilIdle()
        mundo.vm.guardar()
        advanceUntilIdle()

        assertEquals(FalloDeCaptura.SIN_ACCION, mundo.vm.state.value.fallo)
        assertTrue(mundo.cola.encolados.isEmpty())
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
        assertEquals(
            listOf(
                OperacionDeGarantia.INICIAR_PROCESO,
                OperacionDeGarantia.AVANZAR_ARTICULO
            ),
            mundo.cola.encolados.map { it.operacion }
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

    @Test
    fun `sin ubicacion la recoleccion se guarda igual`() = runTest(testDispatcher) {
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
            listOf(
                OperacionDeGarantia.INICIAR_PROCESO,
                OperacionDeGarantia.AVANZAR_ARTICULO
            ),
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
    fun `doble toque tras guardar no encola una segunda recoleccion`() = runTest(testDispatcher) {
        val mundo = viewModel()

        mundo.vm.cargar()
        advanceUntilIdle()
        mundo.vm.tomarFoto()
        mundo.vm.fotoTomada()
        advanceUntilIdle()

        mundo.vm.guardar()
        advanceUntilIdle()
        assertTrue(mundo.vm.state.value.guardado)
        assertFalse(mundo.vm.state.value.sePuedeGuardar)

        mundo.vm.guardar()
        advanceUntilIdle()

        assertEquals(
            listOf(
                OperacionDeGarantia.INICIAR_PROCESO,
                OperacionDeGarantia.AVANZAR_ARTICULO
            ),
            mundo.cola.encolados.map { it.operacion }
        )
    }

    private fun folioAbierto(origen: OrigenDeFolio = OrigenDeFolio.PISO): FolioSeguido =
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
         * El catálogo completo tal como lo publica `SiguientesPorAvanzar` en
         * `msp-api/internal/garantias/domain/transiciones.go` (incluyendo etapas
         * de oficina como `en_taller -> reparado_taller` y piso
         * `en_revision -> reingresado_inventario`). Si `RecoleccionViewModel`
         * ignorara `acciones_disponibles` y leyera del catálogo, las pruebas de
         * etapas de oficina se pondrían rojas.
         */
        val CATALOGO_REAL_DEL_SERVIDOR = CatalogoDeGarantias(
            porEtapaYOrigen = mapOf(
                EtapaYOrigen("registrado", OrigenDeFolio.PISO) to listOf(
                    AccionDeGarantia(etapaDestino = "en_revision", etiqueta = "En revisión")
                ),
                EtapaYOrigen("registrado", OrigenDeFolio.CLIENTE) to listOf(
                    AccionDeGarantia(
                        etapaDestino = "pendiente_recoleccion",
                        etiqueta = "Pendiente de recolección"
                    )
                ),
                EtapaYOrigen("pendiente_recoleccion", OrigenDeFolio.CLIENTE) to listOf(
                    AccionDeGarantia(etapaDestino = "recolectado", etiqueta = "Recolectado")
                ),
                EtapaYOrigen("recolectado", OrigenDeFolio.CLIENTE) to listOf(
                    AccionDeGarantia(etapaDestino = "en_revision", etiqueta = "En revisión")
                ),
                EtapaYOrigen("en_revision", OrigenDeFolio.PISO) to listOf(
                    AccionDeGarantia(
                        etapaDestino = "reingresado_inventario",
                        etiqueta = "Reingresado a inventario"
                    )
                ),
                EtapaYOrigen("orden_generada", OrigenDeFolio.PISO) to listOf(
                    AccionDeGarantia(
                        etapaDestino = "enviado_proveedor",
                        etiqueta = "Enviado a proveedor"
                    )
                ),
                EtapaYOrigen("orden_generada", OrigenDeFolio.CLIENTE) to listOf(
                    AccionDeGarantia(
                        etapaDestino = "enviado_proveedor",
                        etiqueta = "Enviado a proveedor"
                    )
                ),
                EtapaYOrigen("enviado_proveedor", OrigenDeFolio.PISO) to listOf(
                    AccionDeGarantia(
                        etapaDestino = "dictamen_recibido",
                        etiqueta = "Dictamen recibido"
                    )
                ),
                EtapaYOrigen("enviado_proveedor", OrigenDeFolio.CLIENTE) to listOf(
                    AccionDeGarantia(
                        etapaDestino = "dictamen_recibido",
                        etiqueta = "Dictamen recibido"
                    )
                ),
                EtapaYOrigen("en_taller", OrigenDeFolio.PISO) to listOf(
                    AccionDeGarantia(
                        etapaDestino = "reparado_taller",
                        etiqueta = "Reparado en taller"
                    )
                ),
                EtapaYOrigen("en_taller", OrigenDeFolio.CLIENTE) to listOf(
                    AccionDeGarantia(
                        etapaDestino = "reparado_taller",
                        etiqueta = "Reparado en taller"
                    )
                ),
                EtapaYOrigen("reparado_taller", OrigenDeFolio.PISO) to listOf(
                    AccionDeGarantia(etapaDestino = "listo_entrega", etiqueta = "Listo para entrega")
                ),
                EtapaYOrigen("reparado_taller", OrigenDeFolio.CLIENTE) to listOf(
                    AccionDeGarantia(etapaDestino = "listo_entrega", etiqueta = "Listo para entrega")
                ),
                EtapaYOrigen("reparado_proveedor", OrigenDeFolio.PISO) to listOf(
                    AccionDeGarantia(etapaDestino = "listo_entrega", etiqueta = "Listo para entrega")
                ),
                EtapaYOrigen("reparado_proveedor", OrigenDeFolio.CLIENTE) to listOf(
                    AccionDeGarantia(etapaDestino = "listo_entrega", etiqueta = "Listo para entrega")
                ),
                EtapaYOrigen("listo_entrega", OrigenDeFolio.PISO) to listOf(
                    AccionDeGarantia(
                        etapaDestino = "reingresado_inventario",
                        etiqueta = "Reingresado a inventario"
                    )
                )
            )
        )
    }
}
