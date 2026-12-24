package com.example.msp_app.feature.garantias.ui

import com.example.msp_app.core.testing.time.FakeClock
import com.example.msp_app.feature.garantias.application.LeerVentasDelCliente
import com.example.msp_app.feature.garantias.application.VincularVentaDeGarantia
import com.example.msp_app.feature.garantias.domain.model.EstadoLocalDeFolio
import com.example.msp_app.feature.garantias.domain.model.FolioSeguido
import com.example.msp_app.feature.garantias.domain.model.OrigenDeFolio
import java.io.IOException
import java.time.Duration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * "Abrir garantía" / "Ver garantía" en el detalle de una venta del teléfono.
 *
 * Lo que protege: sin señal la entrada existe y se decide con los folios que
 * este teléfono abrió; con señal manda la lista del servidor, salvo que el
 * folio local sea posterior a la lectura.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class GarantiaDeLaVentaViewModelTest {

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

    private fun folioLocal(
        id: String = "local-1",
        folioId: String? = null,
        ventaFolio: String? = "S00118233",
        estado: EstadoLocalDeFolio = EstadoLocalDeFolio.PENDIENTE_ENVIO,
        abiertoEn: java.time.Instant = ahora
    ) = FolioSeguido(
        id = id,
        folioId = folioId,
        origen = OrigenDeFolio.CLIENTE,
        clienteId = 24037,
        estadoLocal = estado,
        abiertoEn = abiertoEn,
        actualizadoEn = abiertoEn,
        ventaFolio = ventaFolio
    )

    private fun vm(
        folios: FoliosFalsos = FoliosFalsos(),
        ventas: VentasDelClienteFalsas = VentasDelClienteFalsas(
            RespuestaDeVentas.ok(ContratoDeVentasDelCliente.cliente())
        )
    ) = GarantiaDeLaVentaViewModel(
        folios = folios,
        leerVentas = LeerVentasDelCliente(ventas),
        reloj = FakeClock(ahora),
        io = testDispatcher
    )

    private fun sinSenal() = VentasDelClienteFalsas(
        RespuestaDeVentas.falla(IOException("sin señal"))
    )

    private suspend fun kotlinx.coroutines.test.TestScope.estadoTras(
        vm: GarantiaDeLaVentaViewModel,
        folio: String = "S00118233"
    ): EntradaDeGarantiaDeVenta {
        backgroundScope.launch { vm.state.collect { } }
        vm.cargar(24037, folio)
        advanceUntilIdle()
        return vm.state.value
    }

    @Test
    fun `antes de leer nada se ofrece abrir`() = runTest(testDispatcher) {
        val vm = vm()
        backgroundScope.launch { vm.state.collect { } }
        assertEquals(EntradaDeGarantiaDeVenta.Abrir, vm.state.value)
    }

    @Test
    fun `sin senal y sin folio local se ofrece abrir`() = runTest(testDispatcher) {
        assertEquals(EntradaDeGarantiaDeVenta.Abrir, estadoTras(vm(ventas = sinSenal())))
    }

    @Test
    fun `sin senal con un folio abierto desde este telefono se ofrece ver`() = runTest(
        testDispatcher
    ) {
        val folios = FoliosFalsos(mutableListOf(folioLocal()))

        assertEquals(
            EntradaDeGarantiaDeVenta.Ver("local-1", null, EstadoDeLaGarantia.POR_ENVIAR),
            estadoTras(vm(folios, sinSenal()))
        )
    }

    @Test
    fun `un folio rechazado no cuenta como garantia de la venta`() = runTest(testDispatcher) {
        val folios = FoliosFalsos(mutableListOf(folioLocal(estado = EstadoLocalDeFolio.RECHAZADO)))

        assertEquals(EntradaDeGarantiaDeVenta.Abrir, estadoTras(vm(folios, sinSenal())))
    }

    @Test
    fun `el folio de otra venta o de otro cliente no cuenta`() = runTest(testDispatcher) {
        val folios = FoliosFalsos(mutableListOf(folioLocal(ventaFolio = "S99999999")))

        assertEquals(EntradaDeGarantiaDeVenta.Abrir, estadoTras(vm(folios, sinSenal())))
    }

    @Test
    fun `con senal una venta con garantia abierta en otro telefono se ofrece ver con su folio`() =
        runTest(testDispatcher) {
            val estado = estadoTras(vm(), folio = "S00109874")

            assertEquals(
                EntradaDeGarantiaDeVenta.Ver(
                    ContratoDeVentasDelCliente.GARANTIA_ABIERTA.id,
                    "GA-002781"
                ),
                estado
            )
        }

    @Test
    fun `con senal y folio propio abierto se navega por la referencia local`() = runTest(
        testDispatcher
    ) {
        val folios = FoliosFalsos(
            mutableListOf(
                folioLocal(
                    id = "local-9",
                    folioId = ContratoDeVentasDelCliente.GARANTIA_ABIERTA.id,
                    ventaFolio = "S00109874",
                    estado = EstadoLocalDeFolio.ABIERTO
                )
            )
        )

        assertEquals(
            EntradaDeGarantiaDeVenta.Ver("local-9", "GA-002781"),
            estadoTras(vm(folios), folio = "S00109874")
        )
    }

    @Test
    fun `con senal el servidor dice que el folio local ya se cerro y se ofrece abrir`() =
        runTest(testDispatcher) {
            val folios = FoliosFalsos(
                mutableListOf(
                    folioLocal(
                        folioId = "srv-1",
                        estado = EstadoLocalDeFolio.ABIERTO,
                        abiertoEn = ahora.minus(Duration.ofDays(30))
                    )
                )
            )

            assertEquals(EntradaDeGarantiaDeVenta.Abrir, estadoTras(vm(folios)))
        }

    @Test
    fun `un folio local que el servidor no confirmo siempre se ofrece ver aunque la lista no lo muestre`() =
        runTest(testDispatcher) {
            // La lectura (cliente, venta sin folio abierto) es POSTERIOR al folio
            // local: antes de la regla, "Abrir" y un segundo folio.
            val folios = FoliosFalsos(
                mutableListOf(
                    folioLocal(folioId = null, abiertoEn = ahora.minus(Duration.ofMinutes(5)))
                )
            )

            assertEquals(
                EntradaDeGarantiaDeVenta.Ver("local-1", null, EstadoDeLaGarantia.POR_ENVIAR),
                estadoTras(vm(folios))
            )
        }

    @Test
    fun `un folio local sin confirmar gana incluso a un folio abierto que el servidor muestra`() =
        runTest(testDispatcher) {
            val folios = FoliosFalsos(
                mutableListOf(
                    folioLocal(
                        ventaFolio = "S00109874",
                        abiertoEn = ahora.minus(Duration.ofMinutes(5))
                    )
                )
            )

            assertEquals(
                EntradaDeGarantiaDeVenta.Ver("local-1", null, EstadoDeLaGarantia.POR_ENVIAR),
                estadoTras(vm(folios), folio = "S00109874")
            )
        }

    @Test
    fun `al ligar la venta a un folio sin venta la ficha de esa venta pasa de abrir a ver sin senal`() =
        runTest(testDispatcher) {
            val folios =
                FoliosFalsos(
                    mutableListOf(
                        folioLocal(
                            folioId = "srv-1",
                            ventaFolio = null,
                            estado = EstadoLocalDeFolio.ABIERTO
                        )
                    )
                )
            val vincular = VincularVentaDeGarantia(
                folios = folios,
                cola = ColaFalsa(),
                cuerpos = CuerposFalsos(),
                claves = ClavesFalsas(),
                encolado = EncoladoFalso(),
                reloj = FakeClock(ahora)
            )
            val vm = vm(folios, sinSenal())
            assertEquals(EntradaDeGarantiaDeVenta.Abrir, estadoTras(vm))

            vincular.ejecutar(
                "local-1",
                ventaId = 118233,
                ventaFolio = "S00118233",
                ubicacion = GarantiasFixtures.UBICACION
            )
            advanceUntilIdle()

            assertEquals(
                EntradaDeGarantiaDeVenta.Ver("local-1", null, EstadoDeLaGarantia.ABIERTA),
                vm.state.value
            )
        }

    @Test
    fun `una lectura anterior al folio local no puede decir que no hay folio`() =
        runTest(testDispatcher) {
            val folios = FoliosFalsos(
                mutableListOf(folioLocal(abiertoEn = ahora.plus(Duration.ofMinutes(1))))
            )

            assertEquals(
                EntradaDeGarantiaDeVenta.Ver("local-1", null, EstadoDeLaGarantia.POR_ENVIAR),
                estadoTras(vm(folios))
            )
        }

    @Test
    fun `al guardarse el folio la entrada pasa de abrir a ver sin releer`() = runTest(
        testDispatcher
    ) {
        val folios = FoliosFalsos()
        val vm = vm(folios, sinSenal())
        assertEquals(EntradaDeGarantiaDeVenta.Abrir, estadoTras(vm))

        folios.sembrar(folioLocal())
        advanceUntilIdle()

        assertEquals(
            EntradaDeGarantiaDeVenta.Ver("local-1", null, EstadoDeLaGarantia.POR_ENVIAR),
            vm.state.value
        )
    }

    @Test
    fun `una venta fuera de la lista del servidor se decide con lo local`() = runTest(
        testDispatcher
    ) {
        val folios = FoliosFalsos(mutableListOf(folioLocal(ventaFolio = "S00000001")))

        assertEquals(
            EntradaDeGarantiaDeVenta.Ver("local-1", null, EstadoDeLaGarantia.POR_ENVIAR),
            estadoTras(vm(folios), folio = "S00000001")
        )
    }

    @Test
    fun `la garantia abierta sin id y sin folio local no tiene a donde navegar y se ofrece abrir`() {
        val sinId = ContratoDeVentasDelCliente.cliente().ventas
            .first { it.folio == "S00109874" }
            .copy(
                garantiaAbierta = com.example.msp_app.feature.garantias.domain.model.GarantiaAbierta(
                    "",
                    "GA-1"
                )
            )

        assertEquals(
            EntradaDeGarantiaDeVenta.Abrir,
            GarantiaDeLaVentaViewModel.decidir(null, LecturaDeLaVenta(sinId, ahora))
        )
    }

    @Test
    fun `un folio local por enviar se lee por enviar y uno ya confirmado se lee abierto`() =
        runTest(testDispatcher) {
            val porEnviar = estadoTras(vm(FoliosFalsos(mutableListOf(folioLocal())), sinSenal()))
            assertEquals(
                EntradaDeGarantiaDeVenta.Ver("local-1", null, EstadoDeLaGarantia.POR_ENVIAR),
                porEnviar
            )
            assertEquals("Garantía · por enviar", porEnviar.rotuloDelMenu())
        }

    @Test
    fun `el rotulo del menu dice nueva garantia o el estado de la existente`() {
        assertEquals("Nueva garantía", EntradaDeGarantiaDeVenta.Abrir.rotuloDelMenu())
        assertEquals(
            "Garantía G-123 · abierta",
            EntradaDeGarantiaDeVenta.Ver("x", "G-123").rotuloDelMenu()
        )
        assertEquals(
            "Garantía · abierta",
            EntradaDeGarantiaDeVenta.Ver("x", null).rotuloDelMenu()
        )
        assertEquals(
            "Garantía · revisar",
            EntradaDeGarantiaDeVenta.Ver("x", null, EstadoDeLaGarantia.RECHAZADA).rotuloDelMenu()
        )
    }

    /** El escritorio cerró la garantía mientras el cobrador estaba en otra pantalla. */
    @Test
    fun `al volver a la venta se relee y deja de decir abierta lo que ya se cerro`() =
        runTest(testDispatcher) {
            val vm = vm(
                ventas = VentasDelClienteFalsas(
                    RespuestaDeVentas.ok(ContratoDeVentasDelCliente.clienteConAmbasAbiertas()),
                    RespuestaDeVentas.ok(ContratoDeVentasDelCliente.cliente())
                )
            )
            assertTrue(estadoTras(vm) is EntradaDeGarantiaDeVenta.Ver)

            vm.cargar(24037, "S00118233", releer = true)
            advanceUntilIdle()

            assertEquals(EntradaDeGarantiaDeVenta.Abrir, vm.state.value)
        }

    /** Control positivo: sin `releer` la misma venta no vuelve a pedir nada. */
    @Test
    fun `sin releer la misma venta no vuelve a leer`() = runTest(testDispatcher) {
        val ventas = VentasDelClienteFalsas(
            RespuestaDeVentas.ok(ContratoDeVentasDelCliente.clienteConAmbasAbiertas()),
            RespuestaDeVentas.ok(ContratoDeVentasDelCliente.cliente())
        )
        val vm = vm(ventas = ventas)
        estadoTras(vm)

        vm.cargar(24037, "S00118233")
        advanceUntilIdle()

        assertEquals(1, ventas.pedidos.size)
        assertTrue(vm.state.value is EntradaDeGarantiaDeVenta.Ver)
    }
}
