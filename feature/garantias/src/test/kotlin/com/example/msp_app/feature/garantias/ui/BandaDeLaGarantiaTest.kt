package com.example.msp_app.feature.garantias.ui

import com.example.msp_app.core.testing.time.FakeClock
import com.example.msp_app.feature.garantias.application.LeerVentasDelCliente
import com.example.msp_app.feature.garantias.domain.model.BandaDelServidor
import com.example.msp_app.feature.garantias.domain.model.ClienteConVentas
import com.example.msp_app.feature.garantias.domain.model.EstadoLocalDeFolio
import com.example.msp_app.feature.garantias.domain.model.FolioSeguido
import com.example.msp_app.feature.garantias.domain.model.GarantiaAbierta
import com.example.msp_app.feature.garantias.domain.model.LecturaGuardada
import com.example.msp_app.feature.garantias.domain.model.OrigenDeFolio
import com.example.msp_app.feature.garantias.domain.model.TonoDeGarantia
import java.io.IOException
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
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

/**
 * La banda de garantía del detalle de venta y de cliente: lo que el servidor
 * manda se pinta sin recalcular, lo que está en la cola manda sobre el
 * servidor, y sin señal se pinta lo último que bajó.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class BandaDeLaGarantiaTest {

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

    private fun banda(
        etiqueta: String = "En la oficina",
        paso: Int = 3,
        tono: TonoDeGarantia = TonoDeGarantia.EN_CURSO,
        teToca: String = "",
        estado: String = "en_oficina"
    ) = BandaDelServidor(
        estado = estado,
        paso = paso,
        pasosTotal = 5,
        etiqueta = etiqueta,
        desde = ahora,
        diasEnFase = 4,
        detenido = tono == TonoDeGarantia.ATENCION,
        tono = tono,
        teToca = teToca
    )

    /** El cliente del contrato con la banda puesta en su venta con garantía. */
    private fun conBanda(
        b: BandaDelServidor = banda(),
        porVincular: List<GarantiaAbierta> = emptyList()
    ): ClienteConVentas = ContratoDeVentasDelCliente.cliente().let { c ->
        c.copy(
            ventas = c.ventas.map { v ->
                v.garantiaAbierta?.let { v.copy(garantiaAbierta = it.copy(banda = b)) } ?: v
            },
            porVincular = porVincular
        )
    }

    private fun local(id: String, ventaFolio: String?, folioId: String? = null) = FolioSeguido(
        id = id,
        folioId = folioId,
        origen = OrigenDeFolio.CLIENTE,
        clienteId = 24037,
        estadoLocal = if (folioId == null) EstadoLocalDeFolio.PENDIENTE_ENVIO else EstadoLocalDeFolio.ABIERTO,
        abiertoEn = ahora,
        actualizadoEn = ahora,
        ventaFolio = ventaFolio
    )

    private suspend fun kotlinx.coroutines.test.TestScope.bandaDeLaVenta(
        ventas: VentasDelClienteFalsas,
        folios: List<FolioSeguido> = emptyList(),
        folio: String = "S00109874"
    ): BandaParaPintar? {
        val vm = GarantiaDeLaVentaViewModel(
            folios = FoliosFalsos(folios.toMutableList()),
            leerVentas = LeerVentasDelCliente(ventas),
            reloj = FakeClock(ahora),
            io = testDispatcher
        )
        backgroundScope.launch { vm.state.collect { } }
        vm.cargar(24037, folio)
        advanceUntilIdle()
        return vm.state.value.banda(folio)
    }

    // --- Detalle de venta ------------------------------------------------------

    @Test
    fun `la venta pinta la banda del servidor sin recalcular nada`() = runTest(testDispatcher) {
        val pintada = bandaDeLaVenta(VentasDelClienteFalsas(RespuestaDeVentas.ok(conBanda())))

        assertEquals("Garantía en la oficina", pintada?.titulo)
        assertEquals("No te toca nada por ahora · paso 3 de 5", pintada?.subtitulo)
        assertEquals(TonoDeLaBanda.EN_CURSO, pintada?.tono)
        assertEquals(3 to 5, pintada?.paso to pintada?.pasosTotal)
        assertEquals(ContratoDeVentasDelCliente.GARANTIA_ABIERTA.id, pintada?.referencia)
    }

    @Test
    fun `lo que le toca al cobrador sale del servidor`() = runTest(testDispatcher) {
        val pintada = bandaDeLaVenta(
            VentasDelClienteFalsas(
                RespuestaDeVentas.ok(
                    conBanda(
                        banda(
                            etiqueta = "Listo para entregar",
                            paso = 4,
                            tono = TonoDeGarantia.LISTA,
                            teToca = "Te toca entregarla en tu visita",
                            estado = "por_entregar"
                        )
                    )
                )
            )
        )

        assertEquals("Listo para entregar", pintada?.titulo)
        assertEquals("Te toca entregarla en tu visita · paso 4 de 5", pintada?.subtitulo)
        assertEquals(TonoDeLaBanda.LISTA, pintada?.tono)
    }

    @Test
    fun `una garantia en la cola manda sobre la del servidor`() = runTest(testDispatcher) {
        val pintada = bandaDeLaVenta(
            VentasDelClienteFalsas(RespuestaDeVentas.ok(conBanda())),
            folios = listOf(local("local-1", "S00109874"))
        )

        assertEquals("Garantía por enviar", pintada?.titulo)
        assertEquals("Se manda sola al tener señal", pintada?.subtitulo)
        assertEquals(TonoDeLaBanda.POR_ENVIAR, pintada?.tono)
        assertEquals("local-1", pintada?.referencia)
    }

    @Test
    fun `sin senal pinta lo ultimo que bajo`() = runTest(testDispatcher) {
        val ventas = VentasDelClienteFalsas(RespuestaDeVentas.falla(IOException("sin señal")))
        ventas.guardada = LecturaGuardada(conBanda(banda(tono = TonoDeGarantia.ATENCION)), ahora)

        val pintada = bandaDeLaVenta(ventas)

        assertEquals("Garantía en la oficina", pintada?.titulo)
        assertEquals(TonoDeLaBanda.ATENCION, pintada?.tono)
    }

    /** Control positivo del de arriba: sin nada guardado, sin señal no hay banda. */
    @Test
    fun `sin senal y sin nada guardado no hay banda`() = runTest(testDispatcher) {
        val pintada = bandaDeLaVenta(
            VentasDelClienteFalsas(RespuestaDeVentas.falla(IOException("sin señal")))
        )

        assertNull(pintada)
    }

    @Test
    fun `una venta sin garantia abierta no tiene banda`() = runTest(testDispatcher) {
        val pintada = bandaDeLaVenta(
            VentasDelClienteFalsas(RespuestaDeVentas.ok(conBanda())),
            folio = "S00118233"
        )

        assertNull(pintada)
    }

    // --- Detalle de cliente ----------------------------------------------------

    @Test
    fun `el cliente junta ventas, por vincular y por enviar en una banda cada una`() =
        runTest(testDispatcher) {
            val porVincular = GarantiaAbierta(
                id = "3f1e",
                folio = "GA-002790",
                banda = banda(
                    etiqueta = "Abierto",
                    paso = 1,
                    tono = TonoDeGarantia.TE_TOCA,
                    teToca = "Te toca recolectarlo",
                    estado = "por_recolectar"
                )
            )
            val vm = GarantiasDelClienteViewModel(
                folios = FoliosFalsos(mutableListOf(local("local-9", "S00118233"))),
                leerVentas = LeerVentasDelCliente(
                    VentasDelClienteFalsas(
                        RespuestaDeVentas.ok(conBanda(porVincular = listOf(porVincular)))
                    )
                ),
                io = testDispatcher
            )

            vm.cargar(24037)
            advanceUntilIdle()

            val bandas = vm.state.value.bandas
            assertEquals(
                listOf("en la oficina", "por recolectar", "por enviar"),
                bandas.map { it.estadoCorto }
            )
            assertEquals(listOf("S00109874", null, "S00118233"), bandas.map { it.ventaFolio })
            assertEquals("LAVADORA 19 KG", bandas.first().articulo)
            assertEquals("Garantía abierta", bandas[1].titulo)
            assertEquals("Te toca recolectarlo · paso 1 de 5", bandas[1].subtitulo)
            // Las por vincular también cuentan en el renglón del menú.
            assertEquals(3, vm.state.value.abiertas)
        }

    @Test
    fun `los titulos concuerdan con garantia`() {
        assertEquals("Garantía abierta", BandasDeGarantia.tituloDe("Abierto"))
        assertEquals("Garantía recolectada", BandasDeGarantia.tituloDe("Recolectado"))
        assertEquals("Garantía en la oficina", BandasDeGarantia.tituloDe("En la oficina"))
        assertEquals("Listo para entregar", BandasDeGarantia.tituloDe("Listo para entregar"))
        assertEquals("Garantía entregada", BandasDeGarantia.tituloDe("Entregado"))
        assertEquals("Garantía · Con el proveedor", BandasDeGarantia.tituloDe("Con el proveedor"))
    }
}
