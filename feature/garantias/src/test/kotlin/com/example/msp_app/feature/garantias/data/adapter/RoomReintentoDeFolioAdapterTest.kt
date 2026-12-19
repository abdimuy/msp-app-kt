package com.example.msp_app.feature.garantias.data.adapter

import com.example.msp_app.core.testing.RoomTestBase
import com.example.msp_app.core.testing.time.FakeClock
import com.example.msp_app.feature.garantias.data.http.CuerpoDeGarantia
import com.example.msp_app.feature.garantias.data.queue.CuerposDeLaCola
import com.example.msp_app.feature.garantias.data.queue.ProcesadorDeLaCola
import com.example.msp_app.feature.garantias.data.queue.ResolutorDeReferencias
import com.example.msp_app.feature.garantias.data.queue.SubidorDeFotos
import com.example.msp_app.feature.garantias.domain.ResultadoDeLaLlamada
import com.example.msp_app.feature.garantias.domain.model.ComandoNuevo
import com.example.msp_app.feature.garantias.domain.model.CuerpoHttp
import com.example.msp_app.feature.garantias.domain.model.DetalleDeGarantia
import com.example.msp_app.feature.garantias.domain.model.EstadoDeComando
import com.example.msp_app.feature.garantias.domain.model.EstadoDeFoto
import com.example.msp_app.feature.garantias.domain.model.EstadoLocalDeFolio
import com.example.msp_app.feature.garantias.domain.model.EstadoTerminalDeFolio
import com.example.msp_app.feature.garantias.domain.model.FirmaDeConformidad
import com.example.msp_app.feature.garantias.domain.model.FolioRemoto
import com.example.msp_app.feature.garantias.domain.model.FolioSeguido
import com.example.msp_app.feature.garantias.domain.model.FotoNueva
import com.example.msp_app.feature.garantias.domain.model.OperacionDeGarantia
import com.example.msp_app.feature.garantias.domain.model.OrigenDeFolio
import com.example.msp_app.feature.garantias.domain.model.RutasDeGarantia
import com.example.msp_app.feature.garantias.domain.port.ArchivosDeGarantiaPort
import com.example.msp_app.feature.garantias.domain.port.FirmaDeConformidadPort
import com.example.msp_app.feature.garantias.domain.port.GarantiasRemotasPort
import java.io.IOException
import java.time.Instant
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

/**
 * "Reintentar" sobre Room de verdad (en memoria).
 *
 * ## Qué protege
 *
 * Antes el botón sólo despertaba al trabajador: un `abrir` rechazado y todo lo
 * que quedó detenido detrás nunca volvían a `pendiente`, así que el folio no
 * llegaba nunca al servidor. Estas pruebas fijan que el reintento devuelve a
 * la cola los comandos **y sus dependientes** (comandos detenidos y fotos),
 * sin tocar otros folios, y que el procesador real los manda en su orden: el
 * `abrir` primero, y si vuelve a rechazarse, lo de atrás se detiene otra vez.
 */
class RoomReintentoDeFolioAdapterTest : RoomTestBase() {

    private val reloj = FakeClock(Instant.parse("2026-12-14T10:00:00Z"))

    private lateinit var cola: RoomColaDeComandosAdapter
    private lateinit var fotos: RoomFotosDeGarantiaAdapter
    private lateinit var estadoDeFotos: RoomEstadoDeLasFotosAdapter
    private lateinit var folios: RoomFoliosSeguidosAdapter
    private lateinit var reintento: RoomReintentoDeFolioAdapter
    private val archivos = ArchivosEnMemoria()

    @Before
    fun crearAdaptadores() {
        cola = RoomColaDeComandosAdapter(
            db = db,
            comandoDao = db.garantiaComandoDao(),
            fotoDao = db.garantiaFotoDao(),
            reloj = reloj
        )
        fotos = RoomFotosDeGarantiaAdapter(db.garantiaFotoDao(), reloj)
        estadoDeFotos = RoomEstadoDeLasFotosAdapter(db.garantiaFotoDao(), archivos)
        folios = RoomFoliosSeguidosAdapter(db.garantiaFolioDao())
        reintento = RoomReintentoDeFolioAdapter(
            db = db,
            comandos = db.garantiaComandoDao(),
            fotos = db.garantiaFotoDao(),
            folios = db.garantiaFolioDao()
        )
    }

    @Test
    fun `reactiva el abrir rechazado y todo lo que quedo detenido detras`() = runTest {
        val sembrado = sembrarFolioRechazado()

        val reactivados = reintento.reactivar(FOLIO, reloj.now())

        assertEquals(3, reactivados)
        val delFolio = cola.delFolio(FOLIO)
        assertEquals(
            listOf(sembrado.abrir, sembrado.articulo, sembrado.avanzar),
            delFolio.map { it.id }
        )
        delFolio.forEach {
            assertEquals(EstadoDeComando.PENDIENTE, it.estado)
            assertNull(it.ultimoError)
        }
        assertEquals(EstadoLocalDeFolio.PENDIENTE_ENVIO, folios.porId(FOLIO)?.estadoLocal)
        assertNull(folios.porId(FOLIO)?.ultimoError)
    }

    @Test
    fun `reactiva las fotos del comando y las del evento aunque no lleven folio`() = runTest {
        sembrarFolioRechazado()

        reintento.reactivar(FOLIO, reloj.now())

        assertEquals(EstadoDeFoto.PENDIENTE, fotos.porClave("foto-del-comando")?.estado)
        assertEquals(EstadoDeFoto.PENDIENTE, fotos.porClave("foto-del-evento")?.estado)
        assertNull(fotos.porClave("foto-del-evento")?.ultimoError)
    }

    @Test
    fun `no toca otro folio ni lo ya enviado`() = runTest {
        sembrarFolioRechazado()
        val ajeno = cola.encolar(
            comando("clave-ajena", OperacionDeGarantia.ABRIR_FOLIO, folioRef = OTRO)
        )
        cola.marcarRechazado(ajeno, "Sin permiso", reloj.now())
        fotos.guardar(
            FotoNueva("foto-ajena", "fotos/foto-ajena.jpg", "image/jpeg", folioRef = OTRO),
            comandoId = ajeno
        )
        estadoDeFotos.marcarRechazada("foto-ajena", "detenida", reloj.now())
        val enviado = cola.encolar(comando("clave-enviada", OperacionDeGarantia.ENTREGAR))
        cola.marcarEnviado(enviado, reloj.now())

        reintento.reactivar(FOLIO, reloj.now())

        assertEquals(EstadoDeComando.RECHAZADO, cola.porClave("clave-ajena")?.estado)
        assertEquals(EstadoDeFoto.RECHAZADA, fotos.porClave("foto-ajena")?.estado)
        assertEquals(EstadoDeComando.ENVIADO, cola.porClave("clave-enviada")?.estado)
    }

    @Test
    fun `el procesador manda primero el abrir y el articulo despues`() = runTest {
        sembrarFolioRechazado()
        reintento.reactivar(FOLIO, reloj.now())
        // El abrir entra; el artículo se topa con "sin red" y la pasada se corta.
        val remotas = RemotasGuionadas(
            ResultadoDeLaLlamada.Respuesta(status = 201, cuerpo = """{"id":"folio-servidor-1"}"""),
            null
        )

        procesador(remotas).procesar()

        assertEquals(
            listOf(RutasDeGarantia.ABRIR, "v2/garantias/folio-servidor-1/articulos"),
            remotas.rutas
        )
        assertEquals(EstadoLocalDeFolio.ABIERTO, folios.porId(FOLIO)?.estadoLocal)
    }

    @Test
    fun `si el abrir vuelve a rechazarse lo de atras se detiene otra vez`() = runTest {
        sembrarFolioRechazado()
        reintento.reactivar(FOLIO, reloj.now())
        val remotas = RemotasGuionadas(
            ResultadoDeLaLlamada.Respuesta(status = 422, detalle = "Origen inválido")
        )

        procesador(remotas).procesar()

        assertEquals(listOf(RutasDeGarantia.ABRIR), remotas.rutas)
        val estados = cola.delFolio(FOLIO).map { it.estado }
        assertEquals(
            listOf(EstadoDeComando.RECHAZADO, EstadoDeComando.DETENIDO, EstadoDeComando.DETENIDO),
            estados
        )
        assertEquals(EstadoDeFoto.RECHAZADA, fotos.porClave("foto-del-comando")?.estado)
        assertEquals(EstadoLocalDeFolio.RECHAZADO, folios.porId(FOLIO)?.estadoLocal)
    }

    /** Los ids de los tres comandos del folio, en el orden en que se guardaron. */
    private data class Sembrado(val abrir: Long, val articulo: Long, val avanzar: Long)

    /**
     * Un folio cuyo `abrir` rechazó el servidor: el artículo y la recolección
     * quedaron detenidos detrás, y sus fotos rechazadas (como las deja
     * `ProcesadorDeLaCola.detenerDependientes`).
     */
    private suspend fun sembrarFolioRechazado(): Sembrado {
        val ahora = reloj.now()
        folios.guardar(
            FolioSeguido(
                id = FOLIO,
                folioId = null,
                origen = OrigenDeFolio.CLIENTE,
                estadoLocal = EstadoLocalDeFolio.PENDIENTE_ENVIO,
                abiertoEn = ahora,
                actualizadoEn = ahora
            )
        )
        val abrir = cola.encolar(comando("clave-abrir", OperacionDeGarantia.ABRIR_FOLIO))
        val articulo = cola.encolar(
            comando("clave-articulo", OperacionDeGarantia.AGREGAR_ARTICULO, articuloRef = ARTICULO)
        )
        val avanzar = cola.encolar(
            comando(
                "clave-avanzar",
                OperacionDeGarantia.AVANZAR_ARTICULO,
                articuloRef = ARTICULO,
                eventoRef = EVENTO
            ),
            listOf(FotoNueva("foto-del-comando", "fotos/a.jpg", "image/jpeg", folioRef = FOLIO))
        )
        // Una foto que sólo conoce su evento: ni folio ni comando.
        fotos.guardar(
            FotoNueva("foto-del-evento", "fotos/b.jpg", "image/jpeg", eventoRef = EVENTO),
            null
        )

        cola.marcarRechazado(abrir, "Origen inválido", ahora)
        folios.marcarEstado(FOLIO, EstadoLocalDeFolio.RECHAZADO, "Origen inválido", ahora)
        cola.marcarDetenido(articulo, "Apertura rechazada", ahora)
        cola.marcarDetenido(avanzar, "Apertura rechazada", ahora)
        estadoDeFotos.marcarRechazada("foto-del-comando", "Detenida", ahora)
        estadoDeFotos.marcarRechazada("foto-del-evento", "Detenida", ahora)
        return Sembrado(abrir, articulo, avanzar)
    }

    private fun procesador(remotas: GarantiasRemotasPort): ProcesadorDeLaCola {
        val resolucion = RoomResolucionDeReferenciasAdapter(db.garantiaComandoDao())
        return ProcesadorDeLaCola(
            cola = cola,
            folios = folios,
            remotas = remotas,
            resolutor = ResolutorDeReferencias(remotas, resolucion, estadoDeFotos),
            subidor = SubidorDeFotos(remotas, fotos, estadoDeFotos, archivos, reloj),
            cuerpos = CuerposDeLaCola(archivos),
            fotos = fotos,
            estadoDeFotos = estadoDeFotos,
            firmas = SinFirmas(),
            reloj = reloj
        )
    }

    private fun comando(
        clave: String,
        operacion: OperacionDeGarantia,
        folioRef: String = FOLIO,
        articuloRef: String? = null,
        eventoRef: String? = null
    ): ComandoNuevo = ComandoNuevo(
        clave = clave,
        operacion = operacion,
        metodo = "POST",
        ruta = when (operacion) {
            OperacionDeGarantia.ABRIR_FOLIO -> RutasDeGarantia.ABRIR
            OperacionDeGarantia.AGREGAR_ARTICULO -> RutasDeGarantia.AGREGAR_ARTICULO
            OperacionDeGarantia.AVANZAR_ARTICULO -> RutasDeGarantia.AVANZAR_ARTICULO
            else -> RutasDeGarantia.ENTREGAR
        },
        cuerpo = """{"clave":"$clave"}""",
        contentType = CuerpoDeGarantia.TIPO_JSON,
        deviceCreatedAt = Instant.parse("2026-12-14T09:00:00Z"),
        folioRef = folioRef,
        articuloRef = articuloRef,
        eventoRef = eventoRef
    )

    private companion object {
        const val FOLIO = "folio-local-1"
        const val OTRO = "folio-local-2"
        const val ARTICULO = "articulo-local-1"
        const val EVENTO = "evento-local-1"
    }
}

/**
 * El servidor de la prueba: contesta en orden lo que se le preparó. Un `null`
 * es "sin red" y termina la pasada, igual que en el teléfono.
 */
private class RemotasGuionadas(vararg respuestas: ResultadoDeLaLlamada?) : GarantiasRemotasPort {

    private val pendientes = respuestas.toMutableList()
    val rutas = mutableListOf<String>()

    override suspend fun enviar(
        clave: String,
        metodo: String,
        ruta: String,
        cuerpo: CuerpoHttp
    ): ResultadoDeLaLlamada {
        rutas += ruta
        return pendientes.removeFirstOrNull() ?: throw IOException("sin red")
    }

    override suspend fun listar(): List<FolioRemoto> = emptyList()

    override suspend fun listarPorEstado(
        mios: Boolean,
        estado: EstadoTerminalDeFolio
    ): List<FolioRemoto> = emptyList()

    override suspend fun detalle(folioId: String): DetalleDeGarantia = throw IOException("sin red")

    override suspend fun imagen(folioId: String, eventoId: String, imagenId: String): ByteArray =
        throw IOException("sin red")

    override suspend fun subirImagen(
        clave: String,
        ruta: String,
        cuerpo: CuerpoHttp
    ): ResultadoDeLaLlamada = throw IOException("sin red")
}

private class ArchivosEnMemoria : ArchivosDeGarantiaPort {
    override suspend fun leer(ruta: String): ByteArray? = byteArrayOf(1)

    override suspend fun borrar(ruta: String) = Unit
}

private class SinFirmas : FirmaDeConformidadPort {
    override suspend fun guardarPng(bytes: ByteArray): FirmaDeConformidad? = null

    override suspend fun borrar(ruta: String) = Unit
}
