package com.example.msp_app.feature.garantias.ui

import androidx.lifecycle.SavedStateHandle
import com.example.msp_app.core.testing.time.FakeClock
import com.example.msp_app.feature.garantias.application.EntregarGarantia
import com.example.msp_app.feature.garantias.application.FalloDeCaptura
import com.example.msp_app.feature.garantias.application.LeerDetalleDeFolio
import com.example.msp_app.feature.garantias.domain.model.EstadoDeComando
import com.example.msp_app.feature.garantias.domain.model.EstadoLocalDeFolio
import com.example.msp_app.feature.garantias.domain.model.OperacionDeGarantia
import com.example.msp_app.feature.garantias.domain.model.OrigenDeFolio
import com.example.msp_app.feature.garantias.domain.model.Ubicacion
import com.example.msp_app.feature.garantias.domain.port.UbicacionDeGarantiaPort
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
 * La entrega sin firma (D7): espera hasta 30 s la ubicación; si no llega,
 * deja guardar igual y la oficina lo ve como "Sin ubicación".
 */
@OptIn(ExperimentalCoroutinesApi::class)
class EntregaViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun viewModel(
        ubicacion: Ubicacion? =
            Ubicacion(latitud = 19.4326, longitud = -99.1332, precisionMetros = 9),
        ubicacionPort: UbicacionDeGarantiaPort = UbicacionFalsa(ubicacion = ubicacion),
        cola: ColaFalsa = ColaFalsa(),
        origen: OrigenDeFolio = OrigenDeFolio.CLIENTE
    ): EntregaMundo {
        val folios = FoliosFalsos(
            mutableListOf(
                GarantiasFixtures.folio(
                    id = FOLIO,
                    origen = origen,
                    estadoLocal = EstadoLocalDeFolio.ABIERTO
                )
            )
        )
        val fotos = FotosFalsas()
        val remotas = RemotasFalsas()
        val encolado = EncoladoFalso()
        val vm = EntregaViewModel(
            entregar = EntregarGarantia(
                folios = folios,
                cola = cola,
                cuerpos = CuerposFalsos(),
                claves = ClavesFalsas(),
                encolado = encolado,
                reloj = FakeClock(GarantiasFixtures.AHORA)
            ),
            leerDetalle = LeerDetalleDeFolio(
                folios = folios,
                cola = cola,
                fotos = fotos,
                remotas = remotas
            ),
            ubicacionPort = ubicacionPort,
            savedStateHandle = SavedStateHandle(mapOf(GarantiasV2Rutas.ARG_FOLIO to FOLIO)),
            io = testDispatcher
        )
        return EntregaMundo(vm = vm, cola = cola, encolado = encolado)
    }

    @Test
    fun `pide el GPS al abrir la entrega`() = runTest(testDispatcher) {
        val mundo = viewModel()

        assertTrue("abre pidiendo ubicación", mundo.vm.state.value.pidiendoUbicacion)

        advanceUntilIdle()

        assertFalse(mundo.vm.state.value.pidiendoUbicacion)
        assertNotNull("el proveedor contestó", mundo.vm.state.value.ubicacion)
    }

    @Test
    fun `sin GPS tras esperar deja guardar sin ubicacion`() = runTest(testDispatcher) {
        val mundo = viewModel(ubicacion = null)
        advanceUntilIdle()

        assertFalse(mundo.vm.state.value.pidiendoUbicacion)
        assertTrue(mundo.vm.state.value.tiempoAgotadoUbicacion)

        mundo.vm.guardar()
        advanceUntilIdle()

        val estado = mundo.vm.state.value
        assertNull(estado.fallo)
        assertTrue("se encola aunque no haya ubicación", estado.guardado)
        assertEquals(1, mundo.cola.encolados.size)
        assertEquals(1, mundo.encolado.veces)
    }

    @Test
    fun `si el GPS tarda mas de 30 s vence el tiempo y deja guardar`() = runTest(testDispatcher) {
        val proveedorLento = object : UbicacionDeGarantiaPort {
            override suspend fun ubicacionActual(): Ubicacion? {
                delay(60_000L)
                return Ubicacion(19.0, -99.0)
            }
        }
        val mundo = viewModel(ubicacionPort = proveedorLento)

        advanceTimeBy(29_000L)
        assertTrue("antes de 30 s sigue esperando", mundo.vm.state.value.pidiendoUbicacion)

        advanceTimeBy(1_500L)
        assertFalse("tras 30 s suelta la espera", mundo.vm.state.value.pidiendoUbicacion)
        assertNull(mundo.vm.state.value.ubicacion)
        assertTrue(mundo.vm.state.value.tiempoAgotadoUbicacion)

        mundo.vm.guardar()
        advanceUntilIdle()

        assertTrue(mundo.vm.state.value.guardado)
        assertEquals(1, mundo.cola.encolados.size)
    }

    @Test
    fun `con GPS encola la entrega sin firma`() = runTest(testDispatcher) {
        val mundo = viewModel()
        advanceUntilIdle()

        mundo.vm.guardar()
        advanceUntilIdle()

        val estado = mundo.vm.state.value
        assertNull(estado.fallo)
        assertFalse(estado.falloTecnico)
        assertTrue("la pantalla navega al detalle", estado.guardado)
        assertEquals(1, mundo.cola.encolados.size)
        assertEquals(1, mundo.encolado.veces)
    }

    @Test
    fun `si el encolado falla hay fallo tecnico`() = runTest(testDispatcher) {
        val mundo = viewModel(cola = ColaFalsa().apply { fallaAlEncolar = true })
        advanceUntilIdle()

        mundo.vm.guardar()
        advanceUntilIdle()

        val estado = mundo.vm.state.value
        assertTrue("una base que no abre no cuelga la entrega", estado.falloTecnico)
        assertFalse(estado.guardado)
    }

    @Test
    fun `doble toque tras guardar no encola una segunda entrega`() = runTest(testDispatcher) {
        val mundo = viewModel()
        advanceUntilIdle()

        mundo.vm.guardar()
        advanceUntilIdle()
        assertTrue(mundo.vm.state.value.guardado)

        mundo.vm.guardar()
        advanceUntilIdle()

        assertEquals(1, mundo.cola.encolados.size)
        assertEquals(1, mundo.encolado.veces)
    }

    @Test
    fun `no permite encolar una segunda entrega si ya hay una pendiente`() =
        runTest(testDispatcher) {
            val colaConEntrega = ColaFalsa(
                mutableListOf(
                    GarantiasFixtures.comando(
                        id = 1,
                        folioRef = FOLIO,
                        operacion = OperacionDeGarantia.ENTREGAR,
                        estado = EstadoDeComando.PENDIENTE
                    )
                )
            )
            val mundo = viewModel(cola = colaConEntrega)
            advanceUntilIdle()

            mundo.vm.guardar()
            advanceUntilIdle()

            assertEquals(FalloDeCaptura.ENTREGA_YA_PENDIENTE, mundo.vm.state.value.fallo)
            assertFalse(mundo.vm.state.value.guardado)
            assertTrue(mundo.cola.encolados.isEmpty())
            assertEquals(0, mundo.encolado.veces)
        }

    @Test
    fun `folio de piso oculta No se pudo entregar`() = runTest(testDispatcher) {
        val mundo = viewModel(origen = OrigenDeFolio.PISO)
        advanceUntilIdle()

        assertFalse(mundo.vm.state.value.puedeRegistrarNoEntregado)
    }

    @Test
    fun `folio de cliente muestra No se pudo entregar`() = runTest(testDispatcher) {
        val mundo = viewModel(origen = OrigenDeFolio.CLIENTE)
        advanceUntilIdle()

        assertTrue(mundo.vm.state.value.puedeRegistrarNoEntregado)
    }

    private data class EntregaMundo(
        val vm: EntregaViewModel,
        val cola: ColaFalsa,
        val encolado: EncoladoFalso
    )

    private companion object {
        const val FOLIO = "folio-local-1"
    }
}
