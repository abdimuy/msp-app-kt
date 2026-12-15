package com.example.msp_app.feature.garantias.ui

import com.example.msp_app.feature.garantias.application.LeerVentasDelCliente
import com.example.msp_app.feature.garantias.domain.FalloDelServidor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

/**
 * La sección de garantías de la ficha del cliente.
 *
 * ## Qué protege
 *
 * - Lo que se pinta en cada venta sale de `GET /v2/garantias/clientes/{id}/ventas`:
 *   con garantía abierta, su folio; sin ella, "Garantía" con el `venta_id` del
 *   servidor (no el `DOCTO_CC_ID` de Room).
 * - Se empata por folio de venta; una venta que el servidor no publicó, un
 *   folio en blanco o una lectura fallida no pintan nada.
 * - Una ficha con varias ventas lee el endpoint **una** vez por cliente.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class GarantiasDeVentasViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `cada venta se pinta con lo que publico el servidor`() = runTest(dispatcher) {
        val ventas =
            VentasDelClienteFalsas(RespuestaDeVentas.ok(ContratoDeVentasDelCliente.cliente()))
        val vm = GarantiasDeVentasViewModel(LeerVentasDelCliente(ventas), dispatcher)

        vm.cargar(24037)
        vm.cargar(24037)
        advanceUntilIdle()

        val cliente = vm.cliente.value
        assertEquals(listOf(24037), ventas.pedidos)
        assertEquals(
            GarantiaDeVenta.Abrible(clienteId = 24037, ventaId = 118233),
            GarantiasDeVentasViewModel.garantiaDe(cliente, " S00118233 ")
        )
        assertEquals(
            GarantiaDeVenta.ConFolio(ContratoDeVentasDelCliente.GARANTIA_ABIERTA),
            GarantiasDeVentasViewModel.garantiaDe(cliente, "S00109874")
        )
        assertEquals(
            GarantiaDeVenta.SinDato,
            GarantiasDeVentasViewModel.garantiaDe(cliente, "S00000001")
        )
        assertEquals(GarantiaDeVenta.SinDato, GarantiasDeVentasViewModel.garantiaDe(cliente, " "))
    }

    @Test
    fun `sin respuesta no se pinta nada`() = runTest(dispatcher) {
        val vm = GarantiasDeVentasViewModel(
            LeerVentasDelCliente(
                VentasDelClienteFalsas(RespuestaDeVentas.falla(FalloDelServidor(403)))
            ),
            dispatcher
        )

        vm.cargar(24037)
        advanceUntilIdle()

        assertNull(vm.cliente.value)
        assertEquals(
            GarantiaDeVenta.SinDato,
            GarantiasDeVentasViewModel.garantiaDe(vm.cliente.value, "S00118233")
        )
    }

    @Test
    fun `otro cliente vuelve a leer`() = runTest(dispatcher) {
        val ventas =
            VentasDelClienteFalsas(RespuestaDeVentas.ok(ContratoDeVentasDelCliente.cliente()))
        val vm = GarantiasDeVentasViewModel(LeerVentasDelCliente(ventas), dispatcher)

        vm.cargar(24037)
        advanceUntilIdle()
        vm.cargar(9)
        advanceUntilIdle()

        assertEquals(listOf(24037, 9), ventas.pedidos)
    }
}
