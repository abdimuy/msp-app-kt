package com.example.msp_app.feature.garantias.ui

import androidx.lifecycle.SavedStateHandle
import com.example.msp_app.core.testing.time.FakeClock
import com.example.msp_app.feature.garantias.application.ArticuloDelFolio
import com.example.msp_app.feature.garantias.application.ComandoDetenido
import com.example.msp_app.feature.garantias.application.DescartarRechazados
import com.example.msp_app.feature.garantias.application.DetalleDelFolio
import com.example.msp_app.feature.garantias.application.EstadoDeLaLectura
import com.example.msp_app.feature.garantias.application.LeerDetalleDeFolio
import com.example.msp_app.feature.garantias.application.ReintentarFolio
import com.example.msp_app.feature.garantias.domain.FalloDelServidor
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
import com.example.msp_app.feature.garantias.domain.model.OrigenDeFolio
import com.example.msp_app.feature.garantias.domain.model.SeguimientoDeGarantia
import com.example.msp_app.feature.garantias.domain.model.SiguientePaso
import com.example.msp_app.feature.garantias.domain.port.DescarteDeFolio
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
@Suppress("LargeClass") // una prueba por cada estado que el detalle pinta, con su mundo.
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
        catalogo: CatalogoDeGarantias = CatalogoDeGarantias.SIN_CATALOGO,
        mundo: Mundo = Mundo()
    ): DetalleDeFolioViewModel {
        val folios = FoliosFalsos(foliosIniciales.toMutableList()).apply { falla = fallaAlLeer }
        mundo.comandos += comandos
        val cola = ColaFalsa(mundo.comandos)
        val fotos = FotosFalsas(fotosIniciales.toMutableList())
        val remotas = mundo.remotas.apply {
            this.detalle = detalle
            this.imagenesPorId = imagenesPorId
            this.sinSenal = sinSenal
            this.statusDeFallo = statusDeFallo
            this.fallaImagen = fallaImagen
        }
        return DetalleDeFolioViewModel(
            leerDetalle = LeerDetalleDeFolio(
                folios = folios,
                cola = cola,
                fotos = fotos,
                remotas = remotas,
                cuerpos = CuerposFalsos()
            ),
            remotas = remotas,
            reintentarFolio = ReintentarFolio(
                mundo.reintento,
                EncoladoFalso(),
                FakeClock(GarantiasFixtures.AHORA)
            ),
            descartarRechazados = DescartarRechazados(mundo.reintento, ArchivosFalsos()),
            catalogo = CatalogoFalso(catalogo = catalogo),
            cambios = mundo.cambios,
            savedStateHandle = SavedStateHandle(mapOf(GarantiasV2Rutas.ARG_FOLIO to folioRef)),
            io = testDispatcher
        )
    }

    /**
     * Lo que la prueba mueve después de construir el ViewModel: la cola (que
     * el trabajador escribe), lo que Room emite y lo que el servidor contesta.
     */
    internal class Mundo(
        val comandos: MutableList<ComandoDeGarantia> = mutableListOf(),
        val cambios: CambiosFalsos = CambiosFalsos(),
        val remotas: RemotasFalsas = RemotasFalsas(),
        val reintento: ReintentoFalso = ReintentoFalso()
    ) {
        /** El trabajador cambia el estado del comando [id] y Room lo emite. */
        fun elTrabajadorDeja(id: Long, estado: EstadoDeComando, error: String? = null) {
            val indice = comandos.indexOfFirst { it.id == id }
            comandos[indice] = comandos[indice].copy(estado = estado, ultimoError = error)
            cambios.estados.value = comandos.associate { it.id to it.estado }
        }
    }

    private fun folioAbierto() = GarantiasFixtures.folio(
        folioId = "folio-servidor-1",
        estadoLocal = EstadoLocalDeFolio.ABIERTO
    )

    @Test
    fun `cuando el trabajador manda un comando del folio el detalle se relee solo`() =
        runTest(testDispatcher) {
            val mundo = Mundo(cambios = CambiosFalsos(mapOf(1L to EstadoDeComando.PENDIENTE)))
            val vm = viewModel(
                foliosIniciales = listOf(folioAbierto()),
                comandos = listOf(GarantiasFixtures.comando(id = 1)),
                detalle = GarantiasFixtures.detalle(eventos = emptyList()),
                mundo = mundo
            )
            vm.cargar()
            advanceUntilIdle()
            assertEquals(1, checkNotNull(vm.state.value.detalle).comandosPendientes)

            // El servidor ya tiene el evento y el trabajador marcó el comando enviado.
            mundo.remotas.detalle = GarantiasFixtures.detalle(
                eventos = listOf(GarantiasFixtures.evento(id = "evento-1"))
            )
            mundo.elTrabajadorDeja(1, EstadoDeComando.ENVIADO)
            advanceUntilIdle()

            val pintado = checkNotNull(vm.state.value.detalle)
            assertEquals(0, pintado.comandosPendientes)
            assertEquals(1, pintado.eventos.size)
            assertFalse("el refresco no tapa la pantalla con Cargando", vm.state.value.cargando)
        }

    @Test
    fun `cuando el servidor rechaza un comando aparece con su mensaje para descartarlo`() =
        runTest(testDispatcher) {
            val mundo = Mundo(cambios = CambiosFalsos(mapOf(1L to EstadoDeComando.PENDIENTE)))
            val vm = viewModel(
                foliosIniciales = listOf(folioAbierto()),
                comandos = listOf(
                    GarantiasFixtures.comando(id = 1, operacion = OperacionDeGarantia.ENTREGAR)
                ),
                detalle = GarantiasFixtures.detalle(),
                mundo = mundo
            )
            vm.cargar()
            advanceUntilIdle()

            mundo.elTrabajadorDeja(
                1,
                EstadoDeComando.RECHAZADO,
                "el folio todavía no está listo para entregar"
            )
            advanceUntilIdle()

            val pintado = checkNotNull(vm.state.value.detalle)
            assertEquals(
                listOf(
                    ComandoDetenido(
                        OperacionDeGarantia.ENTREGAR,
                        "el folio todavía no está listo para entregar"
                    )
                ),
                pintado.rechazados
            )
            assertTrue("un rechazo no se ofrece para reintentar", pintado.detenidos.isEmpty())
        }

    @Test
    fun `un comando nuevo en la cola no relee el detalle`() = runTest(testDispatcher) {
        val mundo = Mundo(cambios = CambiosFalsos(mapOf(1L to EstadoDeComando.PENDIENTE)))
        val vm = viewModel(
            foliosIniciales = listOf(folioAbierto()),
            comandos = listOf(GarantiasFixtures.comando(id = 1)),
            detalle = GarantiasFixtures.detalle(),
            mundo = mundo
        )
        vm.cargar()
        advanceUntilIdle()

        mundo.comandos += GarantiasFixtures.comando(id = 2)
        mundo.cambios.estados.value = mapOf(
            1L to EstadoDeComando.PENDIENTE,
            2L to EstadoDeComando.PENDIENTE
        )
        advanceUntilIdle()

        // Nada terminó: el contador sigue siendo el de la última lectura.
        assertEquals(1, checkNotNull(vm.state.value.detalle).comandosPendientes)
    }

    @Test
    fun `descartar pide el descarte del folio y lo vuelve a leer`() = runTest(testDispatcher) {
        val bitacora = mutableListOf<String>()
        val mundo = Mundo(reintento = ReintentoFalso(bitacora))
        val vm =
            viewModel(
                foliosIniciales = listOf(folioAbierto()),
                detalle = GarantiasFixtures.detalle(),
                mundo = mundo
            )

        vm.descartar()
        advanceUntilIdle()

        assertEquals(listOf("descartar:folio-local-1"), bitacora)
        assertFalse(vm.state.value.folioDescartado)
        assertEquals(EstadoDeLaLectura.DISPONIBLE, checkNotNull(vm.state.value.detalle).estado)
    }

    @Test
    fun `descartar el abrir rechazado cierra el detalle`() = runTest(testDispatcher) {
        val mundo = Mundo(
            reintento = ReintentoFalso(
                descarte = DescarteDeFolio(3, emptyList(), folioEliminado = true)
            )
        )
        val vm = viewModel(
            foliosIniciales = listOf(
                GarantiasFixtures.folio(estadoLocal = EstadoLocalDeFolio.RECHAZADO)
            ),
            mundo = mundo
        )

        vm.descartar()
        advanceUntilIdle()

        assertTrue(vm.state.value.folioDescartado)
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
                // El alta ya enviada del artículo: da su referencia local sin
                // dejar un avance en la cola (que escondería "Recolectar").
                GarantiasFixtures.comando(
                    id = 1,
                    estado = EstadoDeComando.ENVIADO,
                    articuloRef = "articulo-local-1",
                    articuloId = "articulo-servidor-1",
                    operacion = OperacionDeGarantia.AGREGAR_ARTICULO
                )
            ),
            detalle = RespuestasDelServidorMedidas.detalle(
                origen = "cliente",
                estado = "en_proceso",
                etapa = "pendiente_recoleccion",
                ubicacion = "domicilio_cliente",
                accionesDelArticulo =
                RespuestasDelServidorMedidas.ARTICULO_CLIENTE_EN_PROCESO_PENDIENTE_RECOLECCION,
                accionesDelFolio = RespuestasDelServidorMedidas.FOLIO_CLIENTE_EN_PROCESO
            ).copy(eventos = listOf(GarantiasFixtures.evento(id = "evento-1")))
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
        assertEquals("Recolectar", pintado.articulos.single().recoleccion?.etiqueta)
    }

    @Test
    fun `un articulo local en una etapa de oficina no ofrece recolectar`() =
        runTest(testDispatcher) {
            val articuloLocal = GarantiasFixtures.comando(
                id = 1,
                estado = EstadoDeComando.ENVIADO,
                articuloRef = "articulo-local-1",
                articuloId = "articulo-servidor-1",
                operacion = OperacionDeGarantia.AGREGAR_ARTICULO
            )
            val enTaller = RespuestasDelServidorMedidas.detalle(
                origen = "cliente",
                estado = "en_proceso",
                etapa = "en_taller",
                ubicacion = "taller",
                accionesDelArticulo = RespuestasDelServidorMedidas.ARTICULO_CLIENTE_EN_PROCESO_EN_TALLER,
                accionesDelFolio = RespuestasDelServidorMedidas.FOLIO_CLIENTE_EN_PROCESO
            )
            val registradoDeCliente = RespuestasDelServidorMedidas.detalle(
                origen = "cliente",
                estado = "en_proceso",
                etapa = "registrado",
                ubicacion = "domicilio_cliente",
                accionesDelArticulo =
                RespuestasDelServidorMedidas.ARTICULO_CLIENTE_EN_PROCESO_REGISTRADO_SERVIDOR_ANTERIOR,
                accionesDelFolio = RespuestasDelServidorMedidas.FOLIO_CLIENTE_EN_PROCESO
            )
            val sinLista = RespuestasDelServidorMedidas.detalle(
                origen = "cliente",
                estado = "en_proceso",
                etapa = "pendiente_recoleccion",
                ubicacion = "domicilio_cliente",
                accionesDelArticulo = null,
                accionesDelFolio = null
            )
            listOf(enTaller, registradoDeCliente, sinLista).forEach { detalle ->
                val vm = viewModel(
                    foliosIniciales = listOf(
                        GarantiasFixtures.folio(
                            folioId = "folio-servidor-1",
                            estadoLocal = EstadoLocalDeFolio.ABIERTO
                        )
                    ),
                    comandos = listOf(articuloLocal),
                    detalle = detalle
                )
                vm.cargar()
                advanceUntilIdle()

                val articulo = checkNotNull(vm.state.value.detalle).articulos.single()
                assertEquals("articulo-local-1", articulo.articuloRef)
                assertFalse("etapa ${articulo.remoto.etapa}", articulo.sePuedeRecolectar)
            }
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
    fun `entregar solo se ofrece con entregar en las acciones de un folio de cliente`() =
        runTest(testDispatcher) {
            val folioLocal = GarantiasFixtures.folio(
                id = FOLIO,
                folioId = "folio-servidor-1",
                estadoLocal = EstadoLocalDeFolio.ABIERTO
            )
            fun sePuedeEntregar(detalle: DetalleDeGarantia): Boolean {
                val vm = viewModel(foliosIniciales = listOf(folioLocal), detalle = detalle)
                vm.cargar()
                testDispatcher.scheduler.advanceUntilIdle()
                return checkNotNull(vm.state.value.detalle).sePuedeEntregar
            }
            val listoDeCliente = RespuestasDelServidorMedidas.detalle(
                origen = "cliente",
                estado = "listo_entrega",
                etapa = "listo_entrega",
                ubicacion = "almacen_revision",
                accionesDelArticulo = RespuestasDelServidorMedidas.ARTICULO_CLIENTE_LISTO_ENTREGA,
                accionesDelFolio = RespuestasDelServidorMedidas.FOLIO_LISTO_ENTREGA
            )
            assertTrue(sePuedeEntregar(listoDeCliente))

            val listoDePiso = RespuestasDelServidorMedidas.detalle(
                origen = "piso",
                estado = "listo_entrega",
                etapa = "reingresado_inventario",
                ubicacion = "almacen_revision",
                accionesDelArticulo = RespuestasDelServidorMedidas.ARTICULO_PISO_REINGRESADO,
                accionesDelFolio = RespuestasDelServidorMedidas.FOLIO_LISTO_ENTREGA
            )
            assertFalse("piso nunca se entrega a un cliente", sePuedeEntregar(listoDePiso))

            // `siguiente_paso` es sólo la sugerencia: sin la acción en la lista no se ofrece.
            val soloSugerencia = listoDeCliente.copy(
                accionesDisponibles = emptyList(),
                seguimiento = SeguimientoDeGarantia(
                    siguientePaso = SiguientePaso(accion = "entregar", etiqueta = "Entregar")
                )
            )
            assertFalse(sePuedeEntregar(soloSugerencia))

            val enProceso = RespuestasDelServidorMedidas.detalle(
                origen = "cliente",
                estado = "en_proceso",
                etapa = "en_taller",
                ubicacion = "taller",
                accionesDelArticulo = RespuestasDelServidorMedidas.ARTICULO_CLIENTE_EN_PROCESO_EN_TALLER,
                accionesDelFolio = RespuestasDelServidorMedidas.FOLIO_CLIENTE_EN_PROCESO
            )
            assertFalse(sePuedeEntregar(enProceso))
        }

    @Test
    fun `con una entrega del folio en la cola el detalle ya no ofrece Entregar`() =
        runTest(testDispatcher) {
            val folioLocal = GarantiasFixtures.folio(
                id = FOLIO,
                folioId = "folio-servidor-1",
                origen = OrigenDeFolio.CLIENTE,
                estadoLocal = EstadoLocalDeFolio.ABIERTO
            )
            val listoDeCliente = RespuestasDelServidorMedidas.detalle(
                origen = "cliente",
                estado = "listo_entrega",
                etapa = "listo_entrega",
                ubicacion = "almacen_revision",
                accionesDelArticulo = RespuestasDelServidorMedidas.ARTICULO_CLIENTE_LISTO_ENTREGA,
                accionesDelFolio = RespuestasDelServidorMedidas.FOLIO_LISTO_ENTREGA
            )
            fun pintado(estado: EstadoDeComando?): DetalleDelFolio {
                val entrega = estado?.let {
                    GarantiasFixtures.comando(
                        id = 9,
                        folioRef = FOLIO,
                        estado = it,
                        operacion = OperacionDeGarantia.ENTREGAR
                    )
                }
                val vm = viewModel(
                    foliosIniciales = listOf(folioLocal),
                    comandos = listOfNotNull(entrega),
                    detalle = listoDeCliente
                )
                vm.cargar()
                testDispatcher.scheduler.advanceUntilIdle()
                return checkNotNull(vm.state.value.detalle)
            }

            assertTrue(pintado(estado = null).seOfreceEntregar)
            listOf(EstadoDeComando.PENDIENTE, EstadoDeComando.DETENIDO).forEach { estado ->
                val detalle = pintado(estado)
                assertTrue("el servidor sigue listando entregar", detalle.sePuedeEntregar)
                assertFalse("$estado: la entrega ya está en la cola", detalle.seOfreceEntregar)
            }
            // Una entrega ya enviada no cuenta: el servidor decide con su lista.
            assertTrue(pintado(EstadoDeComando.ENVIADO).seOfreceEntregar)
        }

    @Test
    fun `con senal no se ofrece recolectar si el avance del articulo sigue en la cola`() =
        runTest(testDispatcher) {
            // El servidor todavía dice `registrado` y lista "Recolectar": el
            // avance que este teléfono ya encoló no ha llegado.
            val folioLocal = GarantiasFixtures.folio(
                id = FOLIO,
                folioId = "folio-servidor-1",
                origen = OrigenDeFolio.CLIENTE,
                estadoLocal = EstadoLocalDeFolio.ABIERTO
            )
            val agregado = GarantiasFixtures.comando(
                id = 1,
                folioRef = FOLIO,
                estado = EstadoDeComando.ENVIADO,
                articuloRef = "articulo-local-1",
                articuloId = "articulo-servidor-1",
                operacion = OperacionDeGarantia.AGREGAR_ARTICULO
            )
            val registrado = RespuestasDelServidorMedidas.detalle(
                origen = "cliente",
                estado = "abierto",
                etapa = "registrado",
                ubicacion = "domicilio_cliente",
                accionesDelArticulo = RespuestasDelServidorMedidas.ARTICULO_CLIENTE_ABIERTO_REGISTRADO,
                accionesDelFolio = RespuestasDelServidorMedidas.FOLIO_CLIENTE_ABIERTO
            )
            fun articulo(avance: EstadoDeComando?): ArticuloDelFolio {
                val enCola = avance?.let {
                    GarantiasFixtures.comando(
                        id = 2,
                        folioRef = FOLIO,
                        estado = it,
                        articuloRef = "articulo-local-1"
                    )
                }
                val vm = viewModel(
                    foliosIniciales = listOf(folioLocal),
                    comandos = listOfNotNull(agregado, enCola),
                    detalle = registrado
                )
                vm.cargar()
                testDispatcher.scheduler.advanceUntilIdle()
                return checkNotNull(vm.state.value.detalle).articulos.single()
            }

            assertTrue("sin avance en cola sí se ofrece", articulo(avance = null).sePuedeRecolectar)
            listOf(EstadoDeComando.PENDIENTE, EstadoDeComando.DETENIDO).forEach { estado ->
                val enCola = articulo(estado)
                assertFalse("$estado: el avance ya está en la cola", enCola.sePuedeRecolectar)
                assertNull(enCola.recoleccion)
            }
            // Un avance ya enviado no cuenta: decide la lista del servidor.
            assertTrue(articulo(EstadoDeComando.ENVIADO).sePuedeRecolectar)
        }

    @Test
    fun `una lectura vieja que contesta tarde no pinta encima de la nueva`() =
        runTest(testDispatcher) {
            val folioLocal = GarantiasFixtures.folio(
                id = FOLIO,
                folioId = "folio-servidor-1",
                estadoLocal = EstadoLocalDeFolio.ABIERTO
            )
            val mundo = Mundo()
            val vm = viewModel(
                foliosIniciales = listOf(folioLocal),
                detalle = GarantiasFixtures.detalle().copy(estado = "abierto"),
                mundo = mundo
            )
            mundo.remotas.demoraDelDetalle = 1_000
            vm.cargar()
            testDispatcher.scheduler.runCurrent()

            mundo.remotas.detalle = GarantiasFixtures.detalle().copy(estado = "en_proceso")
            mundo.remotas.demoraDelDetalle = 0
            vm.cargar()
            advanceUntilIdle()

            assertEquals("en_proceso", vm.state.value.detalle?.detalle?.estado)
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

    private companion object {
        const val FOLIO = "folio-local-1"
    }
}
