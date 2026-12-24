package com.example.msp_app.feature.garantias.data.adapter

import com.example.msp_app.core.testing.RoomTestBase
import com.example.msp_app.core.testing.time.FakeClock
import com.example.msp_app.feature.garantias.data.http.CuerpoDeGarantia
import com.example.msp_app.feature.garantias.domain.model.ComandoNuevo
import com.example.msp_app.feature.garantias.domain.model.EstadoDeComando
import com.example.msp_app.feature.garantias.domain.model.OperacionDeGarantia
import com.example.msp_app.feature.garantias.domain.model.RutasDeGarantia
import java.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/**
 * La consulta observada con la que el detalle se entera de que un comando de
 * su folio terminó: devuelve el estado de cada comando **del folio** y sigue a
 * las escrituras del trabajador.
 */
class RoomCambiosDeLaColaAdapterTest : RoomTestBase() {

    private val reloj = FakeClock(Instant.parse("2026-12-14T10:00:00Z"))
    private lateinit var cola: RoomColaDeComandosAdapter
    private lateinit var cambios: RoomCambiosDeLaColaAdapter

    @Before
    fun crear() {
        cola = RoomColaDeComandosAdapter(
            db = db,
            comandoDao = db.garantiaComandoDao(),
            fotoDao = db.garantiaFotoDao(),
            reloj = reloj
        )
        cambios = RoomCambiosDeLaColaAdapter(db.garantiaComandoDao(), db.garantiaFotoDao())
    }

    @Test
    fun `emite el estado de los comandos del folio y sigue al trabajador`() = runTest {
        val entrega = cola.encolar(comando("clave-entrega", FOLIO))
        val ajeno = cola.encolar(comando("clave-ajena", OTRO))

        assertEquals(mapOf(entrega to EstadoDeComando.PENDIENTE), cambios.delFolio(FOLIO).first())

        cola.marcarRechazado(entrega, "el folio todavía no está listo", reloj.now())

        assertEquals(mapOf(entrega to EstadoDeComando.RECHAZADO), cambios.delFolio(FOLIO).first())
        assertEquals(mapOf(ajeno to EstadoDeComando.PENDIENTE), cambios.delFolio(OTRO).first())
    }

    private fun comando(clave: String, folioRef: String) = ComandoNuevo(
        clave = clave,
        operacion = OperacionDeGarantia.ENTREGAR,
        metodo = "POST",
        ruta = RutasDeGarantia.ENTREGAR,
        cuerpo = """{"clave":"$clave"}""",
        contentType = CuerpoDeGarantia.TIPO_JSON,
        deviceCreatedAt = Instant.parse("2026-12-14T09:00:00Z"),
        folioRef = folioRef
    )

    private companion object {
        const val FOLIO = "folio-local-1"
        const val OTRO = "folio-local-2"
    }
}
