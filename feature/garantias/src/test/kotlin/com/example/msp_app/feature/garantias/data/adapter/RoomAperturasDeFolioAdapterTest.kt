package com.example.msp_app.feature.garantias.data.adapter

import com.example.msp_app.core.testing.RoomTestBase
import com.example.msp_app.core.testing.time.FakeClock
import com.example.msp_app.feature.garantias.domain.model.ComandoNuevo
import com.example.msp_app.feature.garantias.domain.model.EstadoLocalDeFolio
import com.example.msp_app.feature.garantias.domain.model.FolioSeguido
import com.example.msp_app.feature.garantias.domain.model.OperacionDeGarantia
import com.example.msp_app.feature.garantias.domain.model.OrigenDeFolio
import com.example.msp_app.feature.garantias.domain.model.RutasDeGarantia
import java.time.Instant
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * El alta de un folio sobre Room de verdad: las tres filas o ninguna.
 *
 * ## Qué protege
 *
 * Antes, `abrir_folio`, la fila de "mis folios" y `agregar_articulo` se
 * escribían en tres transacciones. Una muerte del proceso entre una y otra
 * dejaba un folio visible que nunca llegaba al servidor, o un `abrir` sin su
 * artículo. La prueba de [falla la tercera escritura] revierte la transacción
 * entera: si alguien vuelve a partir el guardado, esa prueba se pone roja.
 */
class RoomAperturasDeFolioAdapterTest : RoomTestBase() {

    private val ahora = Instant.parse("2026-11-13T12:00:00Z")
    private lateinit var aperturas: RoomAperturasDeFolioAdapter

    @Before
    fun crearAdaptador() {
        aperturas = RoomAperturasDeFolioAdapter(
            db = db,
            folios = db.garantiaFolioDao(),
            comandos = db.garantiaComandoDao(),
            reloj = FakeClock(ahora)
        )
    }

    @Test
    fun `guarda el folio, el abrir y el articulo en la misma transaccion`() = runTest {
        aperturas.guardar(folio(), abrir(), listOf(articulo()))

        val guardado = checkNotNull(db.garantiaFolioDao().porId("folio-local-1"))
        assertEquals(EstadoLocalDeFolio.PENDIENTE_ENVIO.wireValue, guardado.ESTADO_LOCAL)
        assertNull(guardado.FOLIO_ID)

        val comandos = db.garantiaComandoDao().delFolio("folio-local-1")
        assertEquals(
            listOf(
                OperacionDeGarantia.ABRIR_FOLIO.wireValue,
                OperacionDeGarantia.AGREGAR_ARTICULO.wireValue
            ),
            comandos.map { it.OPERACION }
        )
        assertEquals(listOf("clave-abrir", "clave-articulo"), comandos.map { it.CLAVE })
        assertEquals("articulo-local-1", comandos[1].ARTICULO_REF)
        assertEquals("folio-local-1", comandos[1].FOLIO_REF)
    }

    @Test
    fun `guarda un agregar por articulo en el orden elegido`() = runTest {
        val segundo = articulo().copy(clave = "clave-articulo-2", articuloRef = "articulo-local-2")

        aperturas.guardar(folio(), abrir(), listOf(articulo(), segundo))

        val comandos = db.garantiaComandoDao().delFolio("folio-local-1")
        assertEquals(
            listOf("clave-abrir", "clave-articulo", "clave-articulo-2"),
            comandos.map { it.CLAVE }
        )
        assertEquals(
            listOf("articulo-local-1", "articulo-local-2"),
            comandos.drop(1).map { it.ARTICULO_REF }
        )
    }

    @Test
    fun `si la tercera escritura falla no queda ni el folio ni el abrir`() = runTest {
        // La clave del artículo ya existe: el índice único la rechaza dentro de
        // la transacción y Room revierte el folio y el `abrir` que iban antes.
        db.garantiaComandoDao().insertar(articulo().aEntidad("2026-11-13T12:00:00Z"))

        val intento = runCatching { aperturas.guardar(folio(), abrir(), listOf(articulo())) }

        assertTrue("la clave repetida tiene que fallar", intento.isFailure)

        assertNull(db.garantiaFolioDao().porId("folio-local-1"))
        assertNull(db.garantiaComandoDao().porClave("clave-abrir"))
        assertEquals(1, db.garantiaComandoDao().delFolio("folio-local-1").size)
    }

    @Test
    fun `no pisa un folio que el trabajador ya esta enviando`() = runTest {
        val enVuelo = folio().copy(
            folioId = "folio-servidor-1",
            estadoLocal = EstadoLocalDeFolio.ABIERTO
        )
        db.garantiaFolioDao().guardar(enVuelo.aEntidad())

        aperturas.guardar(folio(), abrir(), listOf(articulo()))

        val guardado = checkNotNull(db.garantiaFolioDao().porId("folio-local-1"))
        assertEquals("folio-servidor-1", guardado.FOLIO_ID)
        assertEquals(EstadoLocalDeFolio.ABIERTO.wireValue, guardado.ESTADO_LOCAL)
    }

    private fun folio(): FolioSeguido = FolioSeguido(
        id = "folio-local-1",
        origen = OrigenDeFolio.PISO,
        estadoLocal = EstadoLocalDeFolio.PENDIENTE_ENVIO,
        abiertoEn = ahora,
        actualizadoEn = ahora
    )

    private fun abrir(): ComandoNuevo = comando(
        clave = "clave-abrir",
        operacion = OperacionDeGarantia.ABRIR_FOLIO,
        ruta = RutasDeGarantia.ABRIR
    )

    private fun articulo(): ComandoNuevo = comando(
        clave = "clave-articulo",
        operacion = OperacionDeGarantia.AGREGAR_ARTICULO,
        ruta = RutasDeGarantia.AGREGAR_ARTICULO,
        articuloRef = "articulo-local-1"
    )

    private fun comando(
        clave: String,
        operacion: OperacionDeGarantia,
        ruta: String,
        articuloRef: String? = null
    ): ComandoNuevo = ComandoNuevo(
        clave = clave,
        operacion = operacion,
        metodo = "POST",
        ruta = ruta,
        cuerpo = """{"clave":"$clave"}""",
        contentType = "application/json",
        deviceCreatedAt = ahora,
        folioRef = "folio-local-1",
        articuloRef = articuloRef
    )
}
