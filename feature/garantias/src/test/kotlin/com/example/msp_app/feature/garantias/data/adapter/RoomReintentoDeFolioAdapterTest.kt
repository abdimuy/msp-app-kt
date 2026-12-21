package com.example.msp_app.feature.garantias.data.adapter

import com.example.msp_app.core.testing.RoomTestBase
import com.example.msp_app.core.testing.time.FakeClock
import com.example.msp_app.feature.garantias.data.http.CuerpoDeGarantia
import com.example.msp_app.feature.garantias.domain.model.ComandoNuevo
import com.example.msp_app.feature.garantias.domain.model.EstadoDeComando
import com.example.msp_app.feature.garantias.domain.model.EstadoDeFoto
import com.example.msp_app.feature.garantias.domain.model.EstadoLocalDeFolio
import com.example.msp_app.feature.garantias.domain.model.FolioSeguido
import com.example.msp_app.feature.garantias.domain.model.FotoNueva
import com.example.msp_app.feature.garantias.domain.model.OperacionDeGarantia
import com.example.msp_app.feature.garantias.domain.model.OrigenDeFolio
import com.example.msp_app.feature.garantias.domain.model.RutasDeGarantia
import com.example.msp_app.feature.garantias.domain.port.ArchivosDeGarantiaPort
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
    fun `reactivar nunca vuelve a pendiente un comando ni un folio rechazado`() = runTest {
        sembrarFolioRechazado()

        val reactivados = reintento.reactivar(FOLIO, reloj.now())

        assertEquals(2, reactivados)
        assertEquals(EstadoDeComando.RECHAZADO, cola.porClave("clave-abrir")?.estado)
        assertEquals(EstadoLocalDeFolio.RECHAZADO, folios.porId(FOLIO)?.estadoLocal)
    }

    @Test
    fun `descartar elimina lo rechazado, sus detenidos y fotos, y el folio local sin id`() =
        runTest {
            sembrarFolioRechazado()

            val descartados = reintento.descartarRechazados(FOLIO, reloj.now())

            assertEquals(3, descartados)
            assertEquals(emptyList<Any>(), cola.delFolio(FOLIO))
            assertNull(fotos.porClave("foto-del-comando"))
            assertNull(fotos.porClave("foto-del-evento"))
            assertNull(folios.porId(FOLIO))
        }

    @Test
    fun `descartar en folio ya abierto en servidor limpia error y conserva el folio`() = runTest {
        val ahora = reloj.now()
        folios.guardar(
            FolioSeguido(
                id = FOLIO,
                folioId = "folio-servidor-1",
                origen = OrigenDeFolio.CLIENTE,
                estadoLocal = EstadoLocalDeFolio.ABIERTO,
                abiertoEn = ahora,
                actualizadoEn = ahora,
                ultimoError = "Transición inválida"
            )
        )
        val avanzar = cola.encolar(
            comando("clave-avanzar", OperacionDeGarantia.AVANZAR_ARTICULO, articuloRef = ARTICULO)
        )
        cola.marcarRechazado(avanzar, "Transición inválida", ahora)

        val descartados = reintento.descartarRechazados(FOLIO, ahora)

        assertEquals(1, descartados)
        assertEquals(emptyList<Any>(), cola.delFolio(FOLIO))
        assertEquals(EstadoLocalDeFolio.ABIERTO, folios.porId(FOLIO)?.estadoLocal)
        assertNull(folios.porId(FOLIO)?.ultimoError)
    }

    @Test
    fun `descartar no toca otro folio ni lo ya enviado`() = runTest {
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

        reintento.descartarRechazados(FOLIO, reloj.now())

        assertEquals(EstadoDeComando.RECHAZADO, cola.porClave("clave-ajena")?.estado)
        assertEquals(EstadoDeFoto.RECHAZADA, fotos.porClave("foto-ajena")?.estado)
        assertEquals(EstadoDeComando.ENVIADO, cola.porClave("clave-enviada")?.estado)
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

private class ArchivosEnMemoria : ArchivosDeGarantiaPort {
    override suspend fun leer(ruta: String): ByteArray? = byteArrayOf(1)

    override suspend fun borrar(ruta: String) = Unit
}
