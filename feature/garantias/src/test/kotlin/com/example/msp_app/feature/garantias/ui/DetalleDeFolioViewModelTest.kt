package com.example.msp_app.feature.garantias.ui

import androidx.lifecycle.SavedStateHandle
import com.example.msp_app.core.testing.time.FakeClock
import com.example.msp_app.feature.garantias.application.ComandoDetenido
import com.example.msp_app.feature.garantias.application.DescartarRechazado
import com.example.msp_app.feature.garantias.application.EstadoDeLaLectura
import com.example.msp_app.feature.garantias.application.LeerDetalleDeFolio
import com.example.msp_app.feature.garantias.application.ReintentarFolio
import com.example.msp_app.feature.garantias.domain.FalloDelServidor
import com.example.msp_app.feature.garantias.domain.model.AccionDisponibleDeArticulo
import com.example.msp_app.feature.garantias.domain.model.CatalogoDeGarantias
import com.example.msp_app.feature.garantias.domain.model.ComandoDeGarantia
import com.example.msp_app.feature.garantias.domain.model.DetalleDeGarantia
import com.example.msp_app.feature.garantias.domain.model.EstadoDeComando
import com.example.msp_app.feature.garantias.domain.model.EstadoLocalDeFolio
import com.example.msp_app.feature.garantias.domain.model.FolioSeguido
import com.example.msp_app.feature.garantias.domain.model.FotoPendienteDeGarantia
import com.example.msp_app.feature.garantias.domain.model.ImagenDeGarantia
import com.example.msp_app.feature.garantias.domain.model.MotivoNoEntrega
import com.example.msp_app.feature.garantias.domain.model.OperacionDeGarantia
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * El detalle de un folio con su línea de tiempo (prueba 7 del brief).
 *
 * Lo que estas pruebas protegen es la promesa de D5: el detalle **nunca** deja
 * la pantalla en blanco. Un folio sin señal, uno que todavía no salió, uno
 * rechazado y uno que no existe se pintan igual, con sus pendientes locales.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class DetalleDeFolioViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Suppress("LongParameterList") // cada pieza del mundo es un eje a variar por prueba.
    private fun viewModel(
        folioRef: String = FOLIO,
        foliosIniciales: List<FolioSeguido> = emptyList(),
        comandos: List<ComandoDeGarantia> = emptyList(),
        fotosIniciales: List<FotoPendienteDeGarantia> = emptyList(),
        detalle: DetalleDeGarantia? = null,
        imagenesPorId: Map<String, ByteArray> = emptyMap(),
        sinSenal: Boolean = false,
        statusDeFallo: Int? = null,
        fallaImagen: Throwable? = null,
        fallaAlLeer: Boolean = false,
        catalogo: CatalogoDeGarantias = CatalogoDeGarantias.SIN_CATALOGO
    ): DetalleDeFolioViewModel {
        val folios = FoliosFalsos(foliosIniciales.toMutableList()).apply { falla = fallaAlLeer }
        val cola = ColaFalsa(comandos.toMutableList())
        val fotos = FotosFalsas(fotosIniciales.toMutableList())
        val remotas = RemotasFalsas(
            detalle = detalle,
            imagenesPorId = imagenesPorId,
            sinSenal = sinSenal,
            statusDeFallo = statusDeFallo,
            fallaImagen = fallaImagen
        )
        return DetalleDeFolioViewModel(
            leerDetalle = LeerDetalleDeFolio(
                folios = folios,
                cola = cola,
                fotos = fotos,
                remotas = remotas
            ),
            remotas = remotas,
            cola = cola,
            reintentarFolio = ReintentarFolio(
                ReintentoFalso(),
                EncoladoFalso(),
                FakeClock(GarantiasFixtures.AHORA)
            ),
            descartarRechazado = DescartarRechazado(
                ReintentoFalso(),
                FakeClock(GarantiasFixtures.AHORA)
            ),
            catalogo = CatalogoFalso(catalogo = catalogo),
            savedStateHandle = SavedStateHandle(mapOf(GarantiasV2Rutas.ARG_FOLIO to folioRef)),
            io = testDispatcher
        )
    }

    @Test
    fun `arranca cargando y luego pinta el detalle disponible`() = runTest(testDispatcher) {
        val vm = viewModel(
            foliosIniciales = listOf(
                GarantiasFixtures.folio(
                    folioId = "folio-servidor-1",
                    estadoLocal = EstadoLocalDeFolio.ABIERTO
                )
            ),
            comandos = listOf(
                GarantiasFixtures.comando(
                    id = 1,
                    articuloRef = "articulo-local-1",
                    articuloId = "articulo-servidor-1"
                )
            ),
            detalle = GarantiasFixtures.detalle(
                articulos = listOf(
                    GarantiasFixtures.articulo(
                        accionesDisponibles = listOf(
                            AccionDisponibleDeArticulo(
                                accion = AccionDisponibleDeArticulo.ACCION_AVANZAR,
                                etiqueta = "Recolectar",
                                etapaDestino = "recolectado"
                            )
                        )
                    )
                ),
                eventos = listOf(GarantiasFixtures.evento(id = "evento-1"))
            )
        )

        vm.cargar()
        assertTrue(vm.state.value.cargando)

        advanceUntilIdle()

        val estado = vm.state.value
        assertFalse(estado.cargando)
        val pintado = checkNotNull(estado.detalle)
        assertEquals(EstadoDeLaLectura.DISPONIBLE, pintado.estado)
        assertFalse(pintado.soloRemoto)
        assertEquals(1, checkNotNull(pintado.detalle).eventos.size)
        assertTrue(pintado.articulos.single().sePuedeRecolectar)
        assertEquals("Recolectar", pintado.articulos.single().etiquetaDeAccion)
    }

    @Test
    fun `articulo sin acciones de avance no habilita recolectar aunque tenga referencia local`() =
        runTest(testDispatcher) {
            val vm = viewModel(
                foliosIniciales = listOf(
                    GarantiasFixtures.folio(
                        folioId = "folio-servidor-1",
                        estadoLocal = EstadoLocalDeFolio.ABIERTO
                    )
                ),
                comandos = listOf(
                    GarantiasFixtures.comando(
                        id = 1,
                        articuloRef = "articulo-local-1",
                        articuloId = "articulo-servidor-1"
                    )
                ),
                detalle = GarantiasFixtures.detalle(
                    articulos = listOf(
                        GarantiasFixtures.articulo(
                            etapa = "en_revision",
                            accionesDisponibles = listOf(
                                AccionDisponibleDeArticulo(
                                    accion = "registrar_diagnostico",
                                    etiqueta = "Registrar diagnóstico"
                                )
                            )
                        )
                    )
                )
            )

            vm.cargar()
            advanceUntilIdle()

            val articulo = checkNotNull(vm.state.value.detalle).articulos.single()
            assertFalse(articulo.sePuedeRecolectar)
        }

    @Test
    fun `un folio que solo existe en el servidor queda marcado como soloRemoto`() =
        runTest(testDispatcher) {
            val vm = viewModel(
                folioRef = "folio-servidor-1",
                foliosIniciales = emptyList(),
                detalle = GarantiasFixtures.detalle(
                    id = "folio-servidor-1",
                    articulos = listOf(GarantiasFixtures.articulo())
                )
            )

            vm.cargar()
            advanceUntilIdle()

            val pintado = checkNotNull(vm.state.value.detalle)
            assertEquals(EstadoDeLaLectura.DISPONIBLE, pintado.estado)
            assertTrue(pintado.soloRemoto)
            assertFalse(pintado.articulos.single().sePuedeRecolectar)
        }

    @Test
    fun `sin senal con pendientes no deja la pantalla en blanco`() = runTest(testDispatcher) {
        val vm = viewModel(
            foliosIniciales = listOf(
                GarantiasFixtures.folio(
                    folioId = "folio-servidor-1",
                    estadoLocal = EstadoLocalDeFolio.ABIERTO
                )
            ),
            comandos = listOf(GarantiasFixtures.comando(id = 1), GarantiasFixtures.comando(id = 2)),
            fotosIniciales = listOf(GarantiasFixtures.fotoPendiente()),
            sinSenal = true
        )

        vm.cargar()
        advanceUntilIdle()

        val pintado = checkNotNull(vm.state.value.detalle)
        assertEquals(EstadoDeLaLectura.SIN_SENAL, pintado.estado)
        assertEquals(2, pintado.comandosPendientes)
        assertEquals(1, pintado.fotosPendientes)
        assertTrue(pintado.tienePendientes)
        assertNull(pintado.detalle)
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

        val pintado = checkNotNull(vm.state.value.detalle)
        assertEquals(EstadoDeLaLectura.RECHAZADO, pintado.estado)
        assertEquals("Sin permiso", pintado.motivo)
    }

    @Test
    fun `un 403 al leer el detalle se pinta como sin permiso`() = runTest(testDispatcher) {
        val vm = viewModel(
            foliosIniciales = listOf(
                GarantiasFixtures.folio(
                    folioId = "folio-servidor-1",
                    estadoLocal = EstadoLocalDeFolio.ABIERTO
                )
            ),
            comandos = listOf(GarantiasFixtures.comando(id = 1)),
            statusDeFallo = 403
        )

        vm.cargar()
        advanceUntilIdle()

        val pintado = checkNotNull(vm.state.value.detalle)
        assertEquals(EstadoDeLaLectura.SIN_PERMISO, pintado.estado)
        assertEquals("Sin permiso", TextosDeGarantias.textoDe(pintado.estado))
        assertEquals(1, pintado.comandosPendientes)
    }

    @Test
    fun `un folio con comandos detenidos los expone con su motivo`() = runTest(testDispatcher) {
        val vm = viewModel(
            foliosIniciales = listOf(
                GarantiasFixtures.folio(
                    folioId = "folio-servidor-1",
                    estadoLocal = EstadoLocalDeFolio.ABIERTO
                )
            ),
            comandos = listOf(
                GarantiasFixtures.comando(
                    id = 2,
                    estado = EstadoDeComando.DETENIDO,
                    ultimoError = "Apertura rechazada"
                )
            ),
            detalle = GarantiasFixtures.detalle()
        )

        vm.cargar()
        advanceUntilIdle()

        val pintado = checkNotNull(vm.state.value.detalle)
        assertEquals(
            listOf(ComandoDetenido(OperacionDeGarantia.AVANZAR_ARTICULO, "Apertura rechazada")),
            pintado.detenidos
        )
    }

    @Test
    fun `un folio sin id remoto esta pendiente de envio`() = runTest(testDispatcher) {
        val vm = viewModel(
            foliosIniciales = listOf(
                GarantiasFixtures.folio(estadoLocal = EstadoLocalDeFolio.PENDIENTE_ENVIO)
            )
        )

        vm.cargar()
        advanceUntilIdle()

        val pintado = checkNotNull(vm.state.value.detalle)
        assertEquals(EstadoDeLaLectura.PENDIENTE_ENVIO, pintado.estado)
        assertNull(pintado.detalle)
    }

    @Test
    fun `una referencia local que no existe se pinta como no encontrado`() = runTest(
        testDispatcher
    ) {
        val vm = viewModel()

        vm.cargar()
        advanceUntilIdle()

        val pintado = checkNotNull(vm.state.value.detalle)
        assertEquals(EstadoDeLaLectura.NO_ENCONTRADO, pintado.estado)
    }

    @Test
    fun `una base que no abre deja el detalle en fallo`() = runTest(testDispatcher) {
        val vm = viewModel(fallaAlLeer = true)

        vm.cargar()
        advanceUntilIdle()

        assertTrue(vm.state.value.fallo)
        assertNull(vm.state.value.detalle)
    }

    @Test
    fun `las imagenes de la linea de tiempo se descargan y quedan listas`() =
        runTest(testDispatcher) {
            val bytes = byteArrayOf(1, 2, 3, 4)
            val imagen = ImagenDeGarantia(
                id = "img-1",
                tipo = "evidencia",
                descripcion = "",
                subidaPor = "gabriel",
                creadaEn = GarantiasFixtures.AHORA,
                url = "/garantias/f1/eventos/e1/imagenes/img-1"
            )
            val vm = viewModel(
                foliosIniciales = listOf(
                    GarantiasFixtures.folio(
                        folioId = "folio-servidor-1",
                        estadoLocal = EstadoLocalDeFolio.ABIERTO
                    )
                ),
                detalle = GarantiasFixtures.detalle(
                    eventos = listOf(
                        GarantiasFixtures.evento(id = "evento-1").copy(imagenes = listOf(imagen))
                    )
                ),
                imagenesPorId = mapOf("img-1" to bytes)
            )

            vm.cargar()
            advanceUntilIdle()

            val estado = vm.state.value.imagenes["img-1"] as EstadoDeImagen.Lista
            assertTrue(estado.bytes.contentEquals(bytes))
        }

    @Test
    fun `un error al descargar una imagen deja mensaje corto sin tumbar el detalle`() =
        runTest(testDispatcher) {
            val imagen = ImagenDeGarantia(
                id = "img-1",
                tipo = "firma",
                descripcion = "",
                subidaPor = "gabriel",
                creadaEn = GarantiasFixtures.AHORA,
                url = "/garantias/f1/eventos/e1/imagenes/img-1"
            )
            val vmSinRed = viewModel(
                foliosIniciales = listOf(
                    GarantiasFixtures.folio(
                        folioId = "folio-servidor-1",
                        estadoLocal = EstadoLocalDeFolio.ABIERTO
                    )
                ),
                detalle = GarantiasFixtures.detalle(
                    eventos = listOf(
                        GarantiasFixtures.evento(id = "evento-1").copy(imagenes = listOf(imagen))
                    )
                ),
                fallaImagen = IOException("sin señal")
            )
            vmSinRed.cargar()
            advanceUntilIdle()
            assertEquals(
                EstadoDeImagen.Error(TextosDeGarantias.ERROR_AL_CARGAR_IMAGEN),
                vmSinRed.state.value.imagenes["img-1"]
            )

            val vm403 = viewModel(
                foliosIniciales = listOf(
                    GarantiasFixtures.folio(
                        folioId = "folio-servidor-1",
                        estadoLocal = EstadoLocalDeFolio.ABIERTO
                    )
                ),
                detalle = GarantiasFixtures.detalle(
                    eventos = listOf(
                        GarantiasFixtures.evento(id = "evento-1").copy(imagenes = listOf(imagen))
                    )
                ),
                fallaImagen = FalloDelServidor(403)
            )
            vm403.cargar()
            advanceUntilIdle()
            assertEquals(
                EstadoDeImagen.Error(TextosDeGarantias.SIN_PERMISO),
                vm403.state.value.imagenes["img-1"]
            )
        }

    @Test
    fun `un folio solo del servidor se puede abrir en detalle`() = runTest(testDispatcher) {
        val vm = viewModel(
            folioRef = "folio-otro-aparato",
            foliosIniciales = emptyList(),
            detalle = GarantiasFixtures.detalle(id = "folio-otro-aparato")
        )

        vm.cargar()
        advanceUntilIdle()

        val pintado = checkNotNull(vm.state.value.detalle)
        assertEquals(EstadoDeLaLectura.DISPONIBLE, pintado.estado)
        assertEquals("folio-otro-aparato", pintado.folio?.folioId)
        assertFalse("sin siguiente_paso=entregar no muestra Entregar", pintado.sePuedeEntregar)
    }

    @Test
    fun `entregar solo se habilita cuando siguiente_paso es entregar`() = runTest(testDispatcher) {
        val folioLocal = GarantiasFixtures.folio(
            id = FOLIO,
            folioId = "folio-servidor-1",
            estadoLocal = EstadoLocalDeFolio.ABIERTO
        )
        val abierto = GarantiasFixtures.detalle(id = "folio-servidor-1")
        val vmAbierto = viewModel(foliosIniciales = listOf(folioLocal), detalle = abierto)
        vmAbierto.cargar()
        advanceUntilIdle()
        assertFalse(checkNotNull(vmAbierto.state.value.detalle).sePuedeEntregar)

        val listo = abierto.copy(
            estado = "listo_entrega",
            seguimiento = com.example.msp_app.feature.garantias.domain.model.SeguimientoDeGarantia(
                siguientePaso = com.example.msp_app.feature.garantias.domain.model.SiguientePaso(
                    accion = "entregar",
                    etiqueta = "Entregar"
                )
            )
        )
        val vmListo = viewModel(foliosIniciales = listOf(folioLocal), detalle = listo)
        vmListo.cargar()
        advanceUntilIdle()
        assertTrue(checkNotNull(vmListo.state.value.detalle).sePuedeEntregar)
    }

    @Test
    fun `motivosNoEntrega se carga del catalogo`() = runTest(testDispatcher) {
        val vm = viewModel(
            catalogo = CatalogoDeGarantias(
                motivosNoEntrega = listOf(MotivoNoEntrega("no_habia_nadie", "No había nadie"))
            )
        )
        vm.cargar()
        advanceUntilIdle()
        assertEquals(mapOf("no_habia_nadie" to "No había nadie"), vm.state.value.motivosNoEntrega)
    }

    @Test
    fun `el detalle se refresca automaticamente cuando cambia la cola del folio`() =
        runTest(testDispatcher) {
            val folios = FoliosFalsos(
                mutableListOf(
                    GarantiasFixtures.folio(
                        id = FOLIO,
                        folioId = "folio-servidor-1",
                        estadoLocal = EstadoLocalDeFolio.ABIERTO
                    )
                )
            )
            val cola = ColaFalsa(
                mutableListOf(
                    GarantiasFixtures.comando(
                        id = 1,
                        folioRef = FOLIO,
                        operacion = OperacionDeGarantia.ENTREGAR,
                        estado = EstadoDeComando.PENDIENTE
                    )
                )
            )
            val remotas = RemotasFalsas(
                detalle = GarantiasFixtures.detalle(
                    id = "folio-servidor-1",
                    estado = "listo_entrega"
                )
            )
            val vm = crearViewModel(folios = folios, cola = cola, remotas = remotas)

            vm.cargar()
            advanceUntilIdle()
            assertEquals(1, checkNotNull(vm.state.value.detalle).comandosPendientes)
            assertTrue(checkNotNull(vm.state.value.detalle).entregaPendiente)
            assertFalse(checkNotNull(vm.state.value.detalle).sePuedeEntregar)

            remotas.detalle = GarantiasFixtures.detalle(
                id = "folio-servidor-1",
                estado = "entregado"
            )
            cola.actualizar(
                listOf(
                    GarantiasFixtures.comando(
                        id = 1,
                        folioRef = FOLIO,
                        operacion = OperacionDeGarantia.ENTREGAR,
                        estado = EstadoDeComando.ENVIADO
                    )
                )
            )
            advanceUntilIdle()

            val actualizado = checkNotNull(vm.state.value.detalle)
            assertEquals(0, actualizado.comandosPendientes)
            assertEquals("entregado", actualizado.detalle?.estado)
        }

    @Test
    fun `descartar un folio local rechazado marca descartado para salir`() =
        runTest(testDispatcher) {
            val foliosLista = mutableListOf(
                GarantiasFixtures.folio(
                    id = FOLIO,
                    folioId = null,
                    estadoLocal = EstadoLocalDeFolio.RECHAZADO,
                    ultimoError = "Sin permiso"
                )
            )
            val cola = ColaFalsa(
                mutableListOf(
                    GarantiasFixtures.comando(
                        id = 1,
                        folioRef = FOLIO,
                        operacion = OperacionDeGarantia.ABRIR_FOLIO,
                        estado = EstadoDeComando.RECHAZADO,
                        ultimoError = "Sin permiso"
                    )
                )
            )
            val reintento = ReintentoFalso(
                onDescartar = {
                    foliosLista.clear()
                    cola.actualizar(emptyList())
                }
            )
            val vm = crearViewModel(
                folios = FoliosFalsos(foliosLista),
                cola = cola,
                remotas = RemotasFalsas(sinSenal = true),
                reintento = reintento
            )

            vm.cargar()
            advanceUntilIdle()
            assertTrue(checkNotNull(vm.state.value.detalle).tieneRechazados)

            vm.descartar()
            advanceUntilIdle()

            assertTrue(vm.state.value.descartado)
            assertEquals(listOf("descartar:$FOLIO"), reintento.pedidos)
        }

    private fun crearViewModel(
        folios: FoliosFalsos,
        cola: ColaFalsa,
        remotas: RemotasFalsas,
        reintento: ReintentoFalso = ReintentoFalso()
    ): DetalleDeFolioViewModel = DetalleDeFolioViewModel(
        leerDetalle = LeerDetalleDeFolio(folios, cola, FotosFalsas(), remotas),
        remotas = remotas,
        cola = cola,
        reintentarFolio = ReintentarFolio(
            reintento,
            EncoladoFalso(),
            FakeClock(GarantiasFixtures.AHORA)
        ),
        descartarRechazado = DescartarRechazado(
            reintento,
            FakeClock(GarantiasFixtures.AHORA)
        ),
        catalogo = CatalogoFalso(),
        savedStateHandle = SavedStateHandle(mapOf(GarantiasV2Rutas.ARG_FOLIO to FOLIO)),
        io = testDispatcher
    )

    private companion object {
        const val FOLIO = "folio-local-1"
    }
}
