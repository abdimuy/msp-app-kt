package com.example.msp_app.feature.garantias.ui

import com.example.msp_app.feature.garantias.application.LeerMisFolios
import com.example.msp_app.feature.garantias.domain.model.ComandoDeGarantia
import com.example.msp_app.feature.garantias.domain.model.EstadoLocalDeFolio
import com.example.msp_app.feature.garantias.domain.model.FolioRemoto
import com.example.msp_app.feature.garantias.domain.model.FolioSeguido
import com.example.msp_app.feature.garantias.domain.model.FotoPendienteDeGarantia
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
 * La bandeja de "mis folios" (prueba 7 del brief).
 *
 * Lo que estas pruebas protegen: que la lectura local no deje la pantalla en
 * blanco ni mienta con una lista vacía, que un folio sin enviar diga cuánto le
 * falta y que un rechazo se vea con su motivo. Nunca se toca la red: la bandeja
 * es la memoria del teléfono.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class BandejaDeGarantiasViewModelTest {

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
        foliosIniciales: List<FolioSeguido> = emptyList(),
        comandos: List<ComandoDeGarantia> = emptyList(),
        fotosIniciales: List<FotoPendienteDeGarantia> = emptyList(),
        remotos: List<FolioRemoto> = emptyList(),
        sinSenal: Boolean = false,
        fallaAlLeer: Boolean = false
    ): BandejaDeGarantiasViewModel {
        val folios = FoliosFalsos(foliosIniciales.toMutableList()).apply { falla = fallaAlLeer }
        val cola = ColaFalsa(comandos.toMutableList())
        val fotos = FotosFalsas(fotosIniciales.toMutableList())
        val remotas = RemotasFalsas(listado = remotos, sinSenal = sinSenal)
        return BandejaDeGarantiasViewModel(
            leerMisFolios = LeerMisFolios(
                folios = folios,
                cola = cola,
                fotos = fotos,
                remotas = remotas
            ),
            io = testDispatcher
        )
    }

    @Test
    fun `arranca cargando y luego queda con los folios`() = runTest(testDispatcher) {
        val vm = viewModel(foliosIniciales = listOf(GarantiasFixtures.folio()))

        vm.cargar()
        assertTrue("la primera lectura pinta Cargando", vm.state.value.cargando)

        advanceUntilIdle()

        val estado = vm.state.value
        assertFalse(estado.cargando)
        assertFalse(estado.fallo)
        assertEquals(1, estado.folios.size)
    }

    @Test
    fun `una base que no abre deja la bandeja en fallo`() = runTest(testDispatcher) {
        val vm = viewModel(fallaAlLeer = true)

        vm.cargar()
        advanceUntilIdle()

        assertTrue(vm.state.value.fallo)
        assertTrue(vm.state.value.folios.isEmpty())
    }

    @Test
    fun `un folio sin enviar cuenta sus comandos y fotos pendientes`() = runTest(testDispatcher) {
        val vm = viewModel(
            foliosIniciales = listOf(GarantiasFixtures.folio()),
            comandos = listOf(GarantiasFixtures.comando(id = 1), GarantiasFixtures.comando(id = 2)),
            fotosIniciales = listOf(GarantiasFixtures.fotoPendiente())
        )

        vm.cargar()
        advanceUntilIdle()

        val folio = vm.state.value.folios.single()
        assertEquals(2, folio.comandosPendientes)
        assertEquals(1, folio.fotosPendientes)
        assertTrue(folio.tienePendientes)
        assertTrue(folio.pendienteDeEnvio)
    }

    @Test
    fun `un folio rechazado se pinta con su motivo`() = runTest(testDispatcher) {
        val vm = viewModel(
            foliosIniciales = listOf(
                GarantiasFixtures.folio(
                    estadoLocal = EstadoLocalDeFolio.RECHAZADO,
                    ultimoError = "Sin permiso"
                )
            )
        )

        vm.cargar()
        advanceUntilIdle()

        val folio = vm.state.value.folios.single()
        assertTrue(folio.rechazado)
        assertEquals("Sin permiso", folio.ultimoError)
    }

    @Test
    fun `folio solo local pendiente de envio se conserva aunque el servidor liste otros`() =
        runTest(testDispatcher) {
            val local = GarantiasFixtures.folio(
                id = "local-1",
                folioId = null,
                estadoLocal = EstadoLocalDeFolio.PENDIENTE_ENVIO
            )
            val vm = viewModel(
                foliosIniciales = listOf(local),
                comandos = listOf(GarantiasFixtures.comando(id = 1, folioRef = "local-1")),
                remotos = emptyList()
            )

            vm.cargar()
            advanceUntilIdle()

            val folios = vm.state.value.folios
            assertEquals(1, folios.size)
            assertEquals("local-1", folios.single().folio.id)
            assertEquals(1, folios.single().comandosPendientes)
        }

    @Test
    fun `folio solo en el servidor aparece en mis folios`() = runTest(testDispatcher) {
        val remoto = FolioRemoto(
            id = "folio-otro-aparato",
            folio = "GA-002810",
            origen = OrigenDeFolio.PISO,
            estado = "abierto",
            abiertoPor = "gabriel.roque",
            creadoEn = GarantiasFixtures.AHORA,
            actualizadoEn = GarantiasFixtures.AHORA
        )
        val vm = viewModel(remotos = listOf(remoto))

        vm.cargar()
        advanceUntilIdle()

        val folios = vm.state.value.folios
        assertEquals(1, folios.size)
        assertEquals("folio-otro-aparato", folios.single().folio.id)
        assertEquals("folio-otro-aparato", folios.single().folio.folioId)
        assertEquals("GA-002810", folios.single().folioLegible)
        assertEquals(0, folios.single().comandosPendientes)
    }

    @Test
    fun `folio en local y servidor no se duplica y conserva contadores locales`() =
        runTest(testDispatcher) {
            val local = GarantiasFixtures.folio(
                id = "local-1",
                folioId = "folio-servidor-1",
                estadoLocal = EstadoLocalDeFolio.ABIERTO
            )
            val remoto = FolioRemoto(
                id = "folio-servidor-1",
                folio = "GA-002799",
                origen = OrigenDeFolio.PISO,
                estado = "abierto",
                abiertoPor = "gabriel.roque",
                creadoEn = GarantiasFixtures.AHORA,
                actualizadoEn = GarantiasFixtures.AHORA
            )
            val vm = viewModel(
                foliosIniciales = listOf(local),
                comandos = listOf(GarantiasFixtures.comando(id = 1, folioRef = "local-1")),
                remotos = listOf(remoto)
            )

            vm.cargar()
            advanceUntilIdle()

            val folios = vm.state.value.folios
            assertEquals(1, folios.size)
            assertEquals("local-1", folios.single().folio.id)
            assertEquals("GA-002799", folios.single().folioLegible)
            assertEquals(1, folios.single().comandosPendientes)
        }

    @Test
    fun `sin senal al listar conserva folios locales y marca sinSenal`() = runTest(testDispatcher) {
        val local = GarantiasFixtures.folio(
            id = "local-1",
            estadoLocal = EstadoLocalDeFolio.PENDIENTE_ENVIO
        )
        val folios = FoliosFalsos(mutableListOf(local))
        val cola = ColaFalsa()
        val fotos = FotosFalsas()
        val remotas = RemotasFalsas(sinSenal = true)
        val vm = BandejaDeGarantiasViewModel(
            leerMisFolios = LeerMisFolios(
                folios = folios,
                cola = cola,
                fotos = fotos,
                remotas = remotas
            ),
            io = testDispatcher
        )

        vm.cargar()
        advanceUntilIdle()

        assertTrue(vm.state.value.sinSenal)
        assertFalse(vm.state.value.fallo)
        assertEquals(1, vm.state.value.folios.size)
    }

    @Test
    fun `folios terminados se excluyen y grupo_app y cliente_nombre se propagan`() =
        runTest(testDispatcher) {
            val entregar = FolioRemoto(
                id = "f-entregar",
                folio = "GA-1",
                origen = OrigenDeFolio.CLIENTE,
                clienteNombre = "María Torres",
                estado = "listo_entrega",
                abiertoPor = "cobrador",
                creadoEn = GarantiasFixtures.AHORA,
                actualizadoEn = GarantiasFixtures.AHORA,
                seguimiento = com.example.msp_app.feature.garantias.domain.model.SeguimientoDeGarantia(
                    grupoApp = com.example.msp_app.feature.garantias.domain.model.CodigoEtiqueta(
                        "por_entregar",
                        "Por entregar"
                    ),
                    articuloPrincipal = "Recámara Bali"
                )
            )
            val terminado = FolioRemoto(
                id = "f-cerrado",
                folio = "GA-2",
                origen = OrigenDeFolio.CLIENTE,
                estado = "cerrado",
                abiertoPor = "cobrador",
                creadoEn = GarantiasFixtures.AHORA,
                actualizadoEn = GarantiasFixtures.AHORA,
                seguimiento = com.example.msp_app.feature.garantias.domain.model.SeguimientoDeGarantia(
                    grupoApp = com.example.msp_app.feature.garantias.domain.model.CodigoEtiqueta(
                        "terminado",
                        "Entregados y cerrados"
                    )
                )
            )
            val vm = viewModel(remotos = listOf(entregar, terminado))

            vm.cargar()
            advanceUntilIdle()

            val resultado = vm.state.value.folios.single()
            assertEquals("f-entregar", resultado.folio.id)
            assertEquals("María Torres", resultado.clienteNombre)
            assertEquals("por_entregar", resultado.grupoApp)
            assertEquals("Recámara Bali", resultado.articuloPrincipal)
        }

    @Test
    fun `folio local cuyo remoto esta terminado se excluye de la bandeja`() =
        runTest(testDispatcher) {
            val local = GarantiasFixtures.folio(
                id = "local-terminado",
                folioId = "f-cerrado",
                estadoLocal = EstadoLocalDeFolio.ABIERTO
            )
            val remotoTerminado = FolioRemoto(
                id = "f-cerrado",
                folio = "GA-3",
                origen = OrigenDeFolio.CLIENTE,
                estado = "cerrado",
                abiertoPor = "cobrador",
                creadoEn = GarantiasFixtures.AHORA,
                actualizadoEn = GarantiasFixtures.AHORA,
                seguimiento = com.example.msp_app.feature.garantias.domain.model.SeguimientoDeGarantia(
                    grupoApp = com.example.msp_app.feature.garantias.domain.model.CodigoEtiqueta(
                        "terminado",
                        "Entregados y cerrados"
                    )
                )
            )
            val vm = viewModel(
                foliosIniciales = listOf(local),
                remotos = listOf(remotoTerminado)
            )

            vm.cargar()
            advanceUntilIdle()

            assertTrue(vm.state.value.folios.isEmpty())
        }

    @Test
    fun `seguimiento detenido del servidor no marca el folio con problema`() =
        runTest(testDispatcher) {
            val local = GarantiasFixtures.folio(
                id = "local-1",
                folioId = "f-detenido-oficina",
                estadoLocal = EstadoLocalDeFolio.ABIERTO
            )
            val remoto = FolioRemoto(
                id = "f-detenido-oficina",
                folio = "GA-4",
                origen = OrigenDeFolio.CLIENTE,
                estado = "en_proceso",
                abiertoPor = "cobrador",
                creadoEn = GarantiasFixtures.AHORA,
                actualizadoEn = GarantiasFixtures.AHORA,
                seguimiento = com.example.msp_app.feature.garantias.domain.model.SeguimientoDeGarantia(
                    detenido = true,
                    grupoApp = com.example.msp_app.feature.garantias.domain.model.CodigoEtiqueta(
                        "en_oficina",
                        "En la oficina"
                    )
                )
            )
            val soloRemoto = FolioRemoto(
                id = "f-solo-remoto",
                folio = "GA-5",
                origen = OrigenDeFolio.PISO,
                estado = "en_proceso",
                abiertoPor = "cobrador",
                creadoEn = GarantiasFixtures.AHORA,
                actualizadoEn = GarantiasFixtures.AHORA,
                seguimiento = com.example.msp_app.feature.garantias.domain.model.SeguimientoDeGarantia(
                    detenido = true
                )
            )
            val vm = viewModel(
                foliosIniciales = listOf(local),
                remotos = listOf(remoto, soloRemoto)
            )

            vm.cargar()
            advanceUntilIdle()

            assertEquals(2, vm.state.value.folios.size)
            assertTrue(vm.state.value.folios.none { it.tieneProblema })
        }
}
