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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * "Reintentar" y "Descartar" sobre Room de verdad (en memoria).
 *
 * ## Qué protege
 *
 * Antes "Reintentar" devolvía a `pendiente` también lo `rechazado`, y un 422
 * se reenviaba con la misma clave y los mismos bytes para siempre. La regla
 * ahora es: un rechazo del servidor **no** se reintenta; se descarta, y con él
 * lo que quedó detenido detrás. Lo detenido sin rechazo (intentos agotados) sí
 * vuelve a la cola, con sus fotos, y el procesador real lo manda en su orden.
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
    fun `reintentar no devuelve a la cola un abrir rechazado ni lo detenido detras`() = runTest {
        sembrarFolioRechazado()

        val reactivados = reintento.reactivar(FOLIO, reloj.now())

        assertEquals(0, reactivados)
        assertEquals(
            listOf(EstadoDeComando.RECHAZADO, EstadoDeComando.DETENIDO, EstadoDeComando.DETENIDO),
            cola.delFolio(FOLIO).map { it.estado }
        )
        assertEquals(EstadoDeFoto.RECHAZADA, fotos.porClave("foto-del-comando")?.estado)
        assertEquals(EstadoLocalDeFolio.RECHAZADO, folios.porId(FOLIO)?.estadoLocal)
    }

    @Test
    fun `tras reintentar un rechazo el procesador no lo vuelve a mandar`() = runTest {
        sembrarFolioRechazado()
        reintento.reactivar(FOLIO, reloj.now())
        val remotas = RemotasGuionadas(ResultadoDeLaLlamada.Respuesta(status = 201))

        val resultado = procesador(remotas).procesar()

        assertEquals(emptyList<String>(), remotas.rutas)
        assertEquals(false, resultado.quedaTrabajo)
    }

    @Test
    fun `reintentar devuelve lo detenido por intentos agotados con sus fotos`() = runTest {
        val avanzar = sembrarFolioAgotado()

        val reactivados = reintento.reactivar(FOLIO, reloj.now())

        assertEquals(1, reactivados)
        val comando = cola.porClave("clave-avanzar")
        assertEquals(avanzar, comando?.id)
        assertEquals(EstadoDeComando.PENDIENTE, comando?.estado)
        assertNull(comando?.ultimoError)
        assertEquals(EstadoDeFoto.PENDIENTE, fotos.porClave("foto-del-comando")?.estado)
        assertEquals(EstadoDeFoto.PENDIENTE, fotos.porClave("foto-del-evento")?.estado)
        assertNull(fotos.porClave("foto-del-evento")?.ultimoError)
    }

    @Test
    fun `no toca otro folio ni lo ya enviado`() = runTest {
        sembrarFolioAgotado()
        val ajeno = cola.encolar(
            comando("clave-ajena", OperacionDeGarantia.ENTREGAR, folioRef = OTRO)
        )
        cola.marcarDetenido(ajeno, "Intentos agotados", reloj.now())

        reintento.reactivar(FOLIO, reloj.now())

        assertEquals(EstadoDeComando.DETENIDO, cola.porClave("clave-ajena")?.estado)
        assertEquals(EstadoDeComando.ENVIADO, cola.porClave("clave-articulo")?.estado)
    }

    @Test
    fun `descartar un abrir rechazado borra lo de atras sus fotos y el folio`() = runTest {
        sembrarFolioRechazado()

        val descarte = reintento.descartar(FOLIO)

        assertEquals(3, descarte.comandos)
        assertEquals(listOf("fotos/a.jpg", "fotos/b.jpg"), descarte.rutasDeFotos.sorted())
        assertTrue(descarte.folioEliminado)
        assertTrue(cola.delFolio(FOLIO).isEmpty())
        assertNull(fotos.porClave("foto-del-comando"))
        assertNull(fotos.porClave("foto-del-evento"))
        assertNull(folios.porId(FOLIO))
    }

    @Test
    fun `descartar un articulo rechazado deja la entrega y el folio`() = runTest {
        guardarFolio(EstadoLocalDeFolio.ABIERTO, folioId = "folio-servidor-1")
        val articulo = cola.encolar(
            comando("clave-articulo", OperacionDeGarantia.AGREGAR_ARTICULO, articuloRef = ARTICULO)
        )
        val avanzar = cola.encolar(
            comando("clave-avanzar", OperacionDeGarantia.AVANZAR_ARTICULO, articuloRef = ARTICULO)
        )
        cola.encolar(comando("clave-entrega", OperacionDeGarantia.ENTREGAR))
        cola.marcarRechazado(articulo, "la clave del artículo ya existe", reloj.now())
        cola.marcarDetenido(avanzar, "Artículo rechazado", reloj.now())

        val descarte = reintento.descartar(FOLIO)

        assertEquals(2, descarte.comandos)
        assertEquals(false, descarte.folioEliminado)
        assertEquals(listOf("clave-entrega"), cola.delFolio(FOLIO).map { it.clave })
        assertEquals(EstadoDeComando.PENDIENTE, cola.porClave("clave-entrega")?.estado)
        assertEquals(EstadoLocalDeFolio.ABIERTO, folios.porId(FOLIO)?.estadoLocal)
    }

    @Test
    fun `descartar no borra lo detenido que se puede reintentar`() = runTest {
        sembrarFolioAgotado()

        val descarte = reintento.descartar(FOLIO)

        assertEquals(0, descarte.comandos)
        assertEquals(EstadoDeComando.DETENIDO, cola.porClave("clave-avanzar")?.estado)
    }

    private suspend fun guardarFolio(estado: EstadoLocalDeFolio, folioId: String? = null) {
        val ahora = reloj.now()
        folios.guardar(
            FolioSeguido(
                id = FOLIO,
                folioId = folioId,
                origen = OrigenDeFolio.CLIENTE,
                estadoLocal = estado,
                abiertoEn = ahora,
                actualizadoEn = ahora
            )
        )
    }

    /**
     * Un folio abierto cuyo artículo ya entró y cuya recolección quedó
     * detenida porque el trabajador agotó sus intentos (como la deja
     * `ProcesadorDeLaCola.detenerPorIntentosAgotados`), con sus fotos.
     */
    private suspend fun sembrarFolioAgotado(): Long {
        val ahora = reloj.now()
        guardarFolio(EstadoLocalDeFolio.ABIERTO, folioId = "folio-servidor-1")
        val articulo = cola.encolar(
            comando("clave-articulo", OperacionDeGarantia.AGREGAR_ARTICULO, articuloRef = ARTICULO)
        )
        cola.marcarEnviado(articulo, ahora)
        val avanzar = cola.encolar(
            comando(
                "clave-avanzar",
                OperacionDeGarantia.AVANZAR_ARTICULO,
                articuloRef = ARTICULO,
                eventoRef = EVENTO
            ),
            listOf(FotoNueva("foto-del-comando", "fotos/a.jpg", "image/jpeg", folioRef = FOLIO))
        )
        fotos.guardar(
            FotoNueva("foto-del-evento", "fotos/b.jpg", "image/jpeg", eventoRef = EVENTO),
            null
        )
        cola.marcarDetenido(avanzar, "Intentos agotados", ahora)
        estadoDeFotos.marcarRechazada("foto-del-comando", "Foto detenida", ahora)
        estadoDeFotos.marcarRechazada("foto-del-evento", "Foto detenida", ahora)
        return avanzar
    }

    /**
     * Un folio cuyo `abrir` rechazó el servidor: el artículo y la recolección
     * quedaron detenidos detrás, y sus fotos rechazadas (como las deja
     * `ProcesadorDeLaCola.detenerDependientes`).
     */
    private suspend fun sembrarFolioRechazado() {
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
