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

        assertEquals(GarantiasDelCliente(abiertas = 1, porEnviar = 0), vm.state.value)
    }

    @Test
    fun `con senal suma las que este telefono guardo y no han salido`() = runTest(testDispatcher) {
        val vm = vm(listOf(local("local-1")), conSenal())

        vm.cargar(24037)
        advanceUntilIdle()

        assertEquals(GarantiasDelCliente(abiertas = 2, porEnviar = 1), vm.state.value)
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

            assertEquals(GarantiasDelCliente(abiertas = 2, porEnviar = 1), vm.state.value)
        }

    @Test
    fun `un cliente sin garantias cuenta cero`() = runTest(testDispatcher) {
        val vm = vm(emptyList(), sinSenal())

        vm.cargar(24037)
        advanceUntilIdle()

        assertEquals(GarantiasDelCliente(), vm.state.value)
    }
}
