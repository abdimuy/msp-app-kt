package com.example.msp_app.feature.garantias.ui

import com.example.msp_app.feature.garantias.application.LeerVentasDelCliente
import com.example.msp_app.feature.garantias.domain.model.EstadoLocalDeFolio
import com.example.msp_app.feature.garantias.domain.model.FolioSeguido
import com.example.msp_app.feature.garantias.domain.model.OrigenDeFolio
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
import org.junit.Before
import org.junit.Test

/**
 * El dato "1 abierta" del renglón Garantía en el menú del cliente.
 *
 * Con señal manda el servidor (las ventas que traen una garantía abierta) y se
 * suman las que este teléfono guardó y no han salido; sin señal se cuentan las
 * del teléfono, sin las rechazadas.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class GarantiasDelClienteViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val ahora = GarantiasFixtures.AHORA

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun local(
        id: String,
        folioId: String? = null,
        estado: EstadoLocalDeFolio = EstadoLocalDeFolio.PENDIENTE_ENVIO,
        clienteId: Int = 24037
    ) = FolioSeguido(
        id = id,
        folioId = folioId,
        origen = OrigenDeFolio.CLIENTE,
        clienteId = clienteId,
        estadoLocal = estado,
        abiertoEn = ahora,
        actualizadoEn = ahora
    )

    private fun vm(folios: List<FolioSeguido>, ventas: VentasDelClienteFalsas) =
        GarantiasDelClienteViewModel(
            folios = FoliosFalsos(folios.toMutableList()),
            leerVentas = LeerVentasDelCliente(ventas),
            io = testDispatcher
        )

    private fun conSenal() = VentasDelClienteFalsas(
        RespuestaDeVentas.ok(ContratoDeVentasDelCliente.cliente())
    )

    private fun sinSenal() = VentasDelClienteFalsas(
        RespuestaDeVentas.falla(IOException("sin señal"))
    )

    @Test
    fun `con senal cuenta las ventas con garantia abierta del servidor`() = runTest(
        testDispatcher
    ) {
        val vm = vm(emptyList(), conSenal())

        vm.cargar(24037)
        advanceUntilIdle()

        assertEquals(1 to 0, vm.state.value.abiertas to vm.state.value.porEnviar)
    }

    @Test
    fun `con senal suma las que este telefono guardo y no han salido`() = runTest(testDispatcher) {
        val vm = vm(listOf(local("local-1")), conSenal())

        vm.cargar(24037)
        advanceUntilIdle()

        assertEquals(2 to 1, vm.state.value.abiertas to vm.state.value.porEnviar)
    }

    @Test
    fun `sin senal cuenta las del telefono y no las rechazadas ni las de otro cliente`() =
        runTest(testDispatcher) {
            val vm = vm(
                listOf(
                    local("pendiente"),
                    local("abierta", folioId = "srv-1", estado = EstadoLocalDeFolio.ABIERTO),
                    local("rechazada", estado = EstadoLocalDeFolio.RECHAZADO),
                    local("de-otro", clienteId = 99)
                ),
                sinSenal()
            )

            vm.cargar(24037)
            advanceUntilIdle()

            assertEquals(2 to 1, vm.state.value.abiertas to vm.state.value.porEnviar)
        }

    @Test
    fun `sin senal una venta con una garantia cerrada y otra nueva cuenta una sola`() =
        runTest(testDispatcher) {
            val vieja = local("vieja", folioId = "srv-1", estado = EstadoLocalDeFolio.ABIERTO)
                .copy(ventaFolio = "S00118233", abiertoEn = ahora.minusSeconds(86_400))
            val nueva = local("nueva", folioId = "srv-2", estado = EstadoLocalDeFolio.ABIERTO)
                .copy(ventaFolio = "S00118233 ")
            val vm = vm(listOf(vieja, nueva), sinSenal())

            vm.cargar(24037)
            advanceUntilIdle()

            assertEquals(1, vm.state.value.abiertas)
            assertEquals(listOf("nueva"), vm.state.value.bandas.map { it.referencia })
        }

    @Test
    fun `si el servidor falla con otro error usa la lectura guardada`() = runTest(testDispatcher) {
        val ventas = VentasDelClienteFalsas(
            RespuestaDeVentas.falla(
                com.example.msp_app.feature.garantias.domain.FalloDelServidor(502)
            )
        )
        ventas.guardada = com.example.msp_app.feature.garantias.domain.model.LecturaGuardada(
            cliente = ContratoDeVentasDelCliente.cliente(),
            leidaEn = ahora
        )
        val vm = vm(emptyList(), ventas)

        vm.cargar(24037)
        advanceUntilIdle()

        assertEquals(1, vm.state.value.abiertas)
        assertEquals(1, vm.state.value.bandas.size)
    }

    @Test
    fun `una garantia que se siguio desde la oficina y ya se cerro no queda abierta`() =
        runTest(testDispatcher) {
            // Adoptada: sin folio de venta, sólo su id. El servidor ya no la ve abierta.
            val adoptada = local(
                "srv-cerrada",
                folioId = "srv-cerrada",
                estado = EstadoLocalDeFolio.ABIERTO
            )
                .copy(ventaId = 118233)
            val vm = vm(listOf(adoptada), conSenal())

            vm.cargar(24037)
            advanceUntilIdle()

            assertEquals(1, vm.state.value.bandas.size)
            assertEquals(false, vm.state.value.bandas.any { it.referencia == "srv-cerrada" })
        }

    @Test
    fun `un cliente sin garantias cuenta cero`() = runTest(testDispatcher) {
        val vm = vm(emptyList(), sinSenal())

        vm.cargar(24037)
        advanceUntilIdle()

        assertEquals(GarantiasDelCliente(), vm.state.value)
    }

    @Test
    fun `con senal la venta con garantia abierta dice su numero y a cual abre`() =
        runTest(testDispatcher) {
            val vm = vm(emptyList(), conSenal())

            vm.cargar(24037)
            advanceUntilIdle()

            val abierta = ContratoDeVentasDelCliente.GARANTIA_ABIERTA
            val deLaVenta = vm.state.value.porVenta.values.single()
            assertEquals("Garantía ${abierta.folio} · abierta", deLaVenta.rotulo)
            assertEquals(abierta.id, deLaVenta.referencia)
        }

    @Test
    fun `un folio guardado y no enviado se marca por enviar y manda sobre la lista`() =
        runTest(testDispatcher) {
            val folio = local("local-1").copy(ventaFolio = "S00109874")
            val vm = vm(listOf(folio), conSenal())

            vm.cargar(24037)
            advanceUntilIdle()

            val marca = checkNotNull(vm.state.value.porVenta["S00109874"])
            assertEquals("Garantía · por enviar", marca.rotulo)
            assertEquals("local-1", marca.referencia)
        }
}
