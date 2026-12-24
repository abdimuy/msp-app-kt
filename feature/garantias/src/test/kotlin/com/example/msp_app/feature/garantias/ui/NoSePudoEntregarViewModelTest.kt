package com.example.msp_app.feature.garantias.ui

import androidx.lifecycle.SavedStateHandle
import com.example.msp_app.core.testing.time.FakeClock
import com.example.msp_app.feature.garantias.application.FalloDeCaptura
import com.example.msp_app.feature.garantias.application.RegistrarNoEntregado
import com.example.msp_app.feature.garantias.domain.model.CatalogoDeGarantias
import com.example.msp_app.feature.garantias.domain.model.EstadoLocalDeFolio
import com.example.msp_app.feature.garantias.domain.model.FolioSeguido
import com.example.msp_app.feature.garantias.domain.model.MotivoNoEntrega
import com.example.msp_app.feature.garantias.domain.model.OperacionDeGarantia
import com.example.msp_app.feature.garantias.domain.model.OrigenDeFolio
import com.example.msp_app.feature.garantias.domain.port.CatalogoDeGarantiasPort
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
 * "No se pudo entregar": los motivos salen **sólo** del catálogo del servidor.
 * Sin catálogo la pantalla lo dice y no registra nada (D2).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class NoSePudoEntregarViewModelTest {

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
        catalogo: CatalogoDeGarantiasPort = CatalogoFalso(CON_MOTIVOS),
        folios: List<FolioSeguido> = listOf(folioListo()),
        fallaLaCola: Boolean = false,
        ubicacion: com.example.msp_app.feature.garantias.domain.model.Ubicacion? =
            GarantiasFixtures.UBICACION
    ): NoEntregaMundo {
        val cola = ColaFalsa().apply { fallaAlEncolar = fallaLaCola }
        val encolado = EncoladoFalso()
        val vm = NoSePudoEntregarViewModel(
            registrar = RegistrarNoEntregado(
                folios = FoliosFalsos(folios.toMutableList()),
                cola = cola,
                cuerpos = CuerposFalsos(),
                claves = ClavesFalsas(),
                encolado = encolado,
                reloj = FakeClock(GarantiasFixtures.AHORA)
            ),
            catalogo = catalogo,
            ubicacionPort = UbicacionFalsa(ubicacion),
            savedStateHandle = SavedStateHandle(mapOf(GarantiasV2Rutas.ARG_FOLIO to FOLIO)),
            io = testDispatcher
        )
        return NoEntregaMundo(vm = vm, cola = cola, encolado = encolado)
    }

    @Test
    fun `los motivos salen del catalogo y ninguno viene preseleccionado`() =
        runTest(testDispatcher) {
            val mundo = viewModel()
            advanceUntilIdle()

            val estado = mundo.vm.state.value
            assertFalse(estado.cargando)
            assertEquals(CON_MOTIVOS.motivosNoEntrega, estado.motivos)
            assertNull("el cobrador elige el motivo", estado.motivoElegido)
            assertFalse(estado.sinCatalogo)
            assertFalse("sin motivo elegido no se registra", estado.sePuedeRegistrar)
        }

    @Test
    fun `sin ubicacion el no entregado se registra igual`() = runTest(testDispatcher) {
        val mundo = viewModel(ubicacion = null)
        advanceUntilIdle()
        mundo.vm.elegirMotivo("no_habia_nadie")

        assertTrue(mundo.vm.state.value.sePuedeRegistrar)
        mundo.vm.registrar()
        advanceUntilIdle()

        assertTrue(mundo.vm.state.value.registrado)
        assertEquals(1, mundo.cola.encolados.size)
    }

    /** Se pide sola al abrir la pantalla, sin tocar nada. */
    @Test
    fun `la ubicacion se pide sola al abrir el no entregado`() = runTest(testDispatcher) {
        val mundo = viewModel()
        advanceUntilIdle()

        assertEquals(GarantiasFixtures.UBICACION, mundo.vm.state.value.ubicacion)
    }

    @Test
    fun `sin elegir motivo no se registra aunque haya catalogo`() = runTest(testDispatcher) {
        val mundo = viewModel()
        advanceUntilIdle()

        mundo.vm.registrar()
        advanceUntilIdle()

        assertEquals(FalloDeCaptura.SIN_MOTIVO, mundo.vm.state.value.fallo)
        assertFalse(mundo.vm.state.value.registrado)
        assertTrue(mundo.cola.encolados.isEmpty())
        assertEquals(0, mundo.encolado.veces)

        mundo.vm.elegirMotivo("no_habia_nadie")
        assertTrue(mundo.vm.state.value.sePuedeRegistrar)
    }

    @Test
    fun `sin catalogo no hay motivos ni se registra`() = runTest(testDispatcher) {
        val mundo = viewModel(catalogo = CatalogoFalso(CatalogoDeGarantias.SIN_CATALOGO))
        advanceUntilIdle()

        val estado = mundo.vm.state.value
        assertTrue(estado.motivos.isEmpty())
        assertNull(estado.motivoElegido)
        assertTrue(estado.sinCatalogo)
        assertFalse(estado.sePuedeRegistrar)

        mundo.vm.registrar()
        advanceUntilIdle()

        assertEquals(FalloDeCaptura.SIN_MOTIVO, mundo.vm.state.value.fallo)
        assertTrue(mundo.cola.encolados.isEmpty())
        assertEquals(0, mundo.encolado.veces)
    }

    @Test
    fun `un catalogo que revienta se trata como sin catalogo`() = runTest(testDispatcher) {
        val roto = object : CatalogoDeGarantiasPort {
            override suspend fun leer(): CatalogoDeGarantias = error("la base no abre")
        }
        val mundo = viewModel(catalogo = roto)
        advanceUntilIdle()

        assertTrue(mundo.vm.state.value.sinCatalogo)
        assertFalse(mundo.vm.state.value.sePuedeRegistrar)
    }

    @Test
    fun `mientras carga no se declara sin catalogo`() = runTest(testDispatcher) {
        val mundo = viewModel()

        assertTrue(mundo.vm.state.value.cargando)
        assertFalse(mundo.vm.state.value.sinCatalogo)
        assertFalse(mundo.vm.state.value.sePuedeRegistrar)
    }

    @Test
    fun `registrar encola el motivo elegido con la nota y avisa a la ruta`() =
        runTest(testDispatcher) {
            val mundo = viewModel()
            advanceUntilIdle()

            mundo.vm.elegirMotivo("direccion_no_encontrada")
            mundo.vm.cambiarNota("no hay número en la casa")
            mundo.vm.registrar()
            advanceUntilIdle()

            val estado = mundo.vm.state.value
            assertTrue(estado.registrado)
            assertFalse(estado.guardando)
            val comando = mundo.cola.encolados.single()
            assertEquals(OperacionDeGarantia.NO_ENTREGADO, comando.operacion)
            assertEquals(FOLIO, comando.folioRef)
            assertEquals(
                """{"motivo":"direccion_no_encontrada","nota":"no hay número en la casa"}""",
                comando.cuerpo
            )
            assertEquals(1, mundo.encolado.veces)

            mundo.vm.registradoNavegado()
            assertFalse(mundo.vm.state.value.registrado)
        }

    @Test
    fun `un folio rechazado se bloquea con su motivo y no encola`() = runTest(testDispatcher) {
        val mundo = viewModel(
            folios = listOf(folioListo().copy(estadoLocal = EstadoLocalDeFolio.RECHAZADO))
        )
        advanceUntilIdle()

        mundo.vm.elegirMotivo("no_habia_nadie")
        mundo.vm.registrar()
        advanceUntilIdle()

        val estado = mundo.vm.state.value
        assertEquals(FalloDeCaptura.FOLIO_RECHAZADO, estado.fallo)
        assertFalse(estado.registrado)
        assertFalse(estado.guardando)
        assertTrue(mundo.cola.encolados.isEmpty())
    }

    @Test
    fun `una base que no escribe se anota como fallo tecnico`() = runTest(testDispatcher) {
        val mundo = viewModel(fallaLaCola = true)
        advanceUntilIdle()

        mundo.vm.elegirMotivo("no_habia_nadie")
        mundo.vm.registrar()
        advanceUntilIdle()

        val estado = mundo.vm.state.value
        assertTrue(estado.falloTecnico)
        assertFalse(estado.guardando)
        assertFalse(estado.registrado)
    }

    @Test
    fun `un doble toque mientras guarda encola una sola vez`() = runTest(testDispatcher) {
        val mundo = viewModel()
        advanceUntilIdle()

        mundo.vm.elegirMotivo("no_habia_nadie")
        mundo.vm.registrar()
        mundo.vm.registrar()
        advanceUntilIdle()

        assertEquals(1, mundo.cola.encolados.size)
    }

    @Test
    fun `un toque despues de registrar no encola un segundo registro`() = runTest(testDispatcher) {
        val mundo = viewModel()
        advanceUntilIdle()

        mundo.vm.elegirMotivo("no_habia_nadie")
        mundo.vm.registrar()
        advanceUntilIdle()
        assertFalse(mundo.vm.state.value.sePuedeRegistrar)
        mundo.vm.registrar()
        mundo.vm.registradoNavegado()
        mundo.vm.registrar()
        advanceUntilIdle()

        assertEquals(1, mundo.cola.encolados.size)
        assertEquals(1, mundo.encolado.veces)
    }

    @Test
    fun `cambiar motivo o nota limpia el fallo anterior`() = runTest(testDispatcher) {
        val mundo = viewModel(
            folios = listOf(folioListo().copy(estadoLocal = EstadoLocalDeFolio.RECHAZADO))
        )
        advanceUntilIdle()
        mundo.vm.elegirMotivo("no_habia_nadie")
        mundo.vm.registrar()
        advanceUntilIdle()
        assertEquals(FalloDeCaptura.FOLIO_RECHAZADO, mundo.vm.state.value.fallo)

        mundo.vm.elegirMotivo("otro")
        assertNull(mundo.vm.state.value.fallo)
        assertEquals("otro", mundo.vm.state.value.motivoElegido)
    }

    private fun folioListo(): FolioSeguido = GarantiasFixtures.folio(
        id = FOLIO,
        folioId = "folio-servidor-1",
        origen = OrigenDeFolio.CLIENTE,
        estadoLocal = EstadoLocalDeFolio.ABIERTO
    )

    private data class NoEntregaMundo(
        val vm: NoSePudoEntregarViewModel,
        val cola: ColaFalsa,
        val encolado: EncoladoFalso
    )

    private companion object {
        const val FOLIO = "folio-local-1"

        val CON_MOTIVOS = CatalogoDeGarantias(
            motivosNoEntrega = listOf(
                MotivoNoEntrega("no_habia_nadie", "No había nadie"),
                MotivoNoEntrega("direccion_no_encontrada", "No encontré la dirección"),
                MotivoNoEntrega("otro", "Otro motivo")
            )
        )
    }
}
