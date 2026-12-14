package com.example.msp_app.feature.garantias.ui

import com.example.msp_app.feature.garantias.domain.model.EstadoTerminalDeFolio
import com.example.msp_app.feature.garantias.domain.model.FolioRemoto
import com.example.msp_app.feature.garantias.domain.model.OrigenDeFolio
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * El historial "Ver entregados y cerrados" del cobrador.
 *
 * Lo que protege: que siempre se pidan **mis** folios (`mios=true`) con el
 * estado terminado del filtro, que el cambio de filtro vuelva a pedir y uno
 * repetido no, y que un servidor caído se pinte como fallo sin quedarse
 * "Cargando".
 */
@OptIn(ExperimentalCoroutinesApi::class)
class HistorialGarantiasViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun viewModel(remotas: RemotasFalsas) = HistorialGarantiasViewModel(
        remotas = remotas,
        io = testDispatcher
    )

    @Test
    fun `arranca en entregados y pide mis folios entregados`() = runTest(testDispatcher) {
        val remotas = RemotasFalsas(listado = listOf(folioRemoto("G-0001")))
        val vm = viewModel(remotas)

        vm.cargar()
        assertTrue(vm.state.value.cargando)
        advanceUntilIdle()

        val estado = vm.state.value
        assertFalse(estado.cargando)
        assertFalse(estado.fallo)
        assertEquals(FiltroHistorial.ENTREGADOS, estado.filtro)
        assertEquals(listOf("G-0001"), estado.folios.map { it.folio })
        assertEquals(listOf(true to EstadoTerminalDeFolio.ENTREGADO), remotas.pedidosPorEstado)
    }

    @Test
    fun `cambiar a cerrados pide los cerrados`() = runTest(testDispatcher) {
        val remotas = RemotasFalsas()
        val vm = viewModel(remotas)
        vm.cargar()
        advanceUntilIdle()

        vm.elegirFiltro(FiltroHistorial.CERRADOS)
        advanceUntilIdle()

        assertEquals(FiltroHistorial.CERRADOS, vm.state.value.filtro)
        assertEquals(
            listOf(
                true to EstadoTerminalDeFolio.ENTREGADO,
                true to EstadoTerminalDeFolio.CERRADO
            ),
            remotas.pedidosPorEstado
        )
    }

    @Test
    fun `tocar el filtro que ya esta no vuelve a pedir`() = runTest(testDispatcher) {
        val remotas = RemotasFalsas()
        val vm = viewModel(remotas)
        vm.cargar()
        advanceUntilIdle()

        vm.elegirFiltro(FiltroHistorial.ENTREGADOS)
        advanceUntilIdle()

        assertEquals(1, remotas.pedidosPorEstado.size)
    }

    @Test
    fun `sin senal se pinta el fallo y el mismo filtro reintenta`() = runTest(testDispatcher) {
        val remotas = RemotasFalsas(sinSenal = true)
        val vm = viewModel(remotas)
        vm.cargar()
        advanceUntilIdle()

        assertTrue(vm.state.value.fallo)
        assertFalse(vm.state.value.cargando)

        remotas.sinSenal = false
        remotas.listado = listOf(folioRemoto("G-0002"))
        vm.elegirFiltro(FiltroHistorial.ENTREGADOS)
        advanceUntilIdle()

        assertFalse(vm.state.value.fallo)
        assertEquals(listOf("G-0002"), vm.state.value.folios.map { it.folio })
        assertEquals(2, remotas.pedidosPorEstado.size)
    }

    @Test
    fun `un error del servidor tambien se pinta como fallo`() = runTest(testDispatcher) {
        val vm = viewModel(RemotasFalsas(statusDeFallo = 500))

        vm.cargar()
        advanceUntilIdle()

        assertTrue(vm.state.value.fallo)
        assertTrue(vm.state.value.folios.isEmpty())
    }

    private fun folioRemoto(folio: String): FolioRemoto = FolioRemoto(
        id = "id-$folio",
        folio = folio,
        origen = OrigenDeFolio.CLIENTE,
        estado = "entregado",
        abiertoPor = "Rubén Ortiz Medina",
        creadoEn = GarantiasFixtures.AHORA,
        actualizadoEn = GarantiasFixtures.AHORA
    )
}
