package com.example.msp_app.feature.garantias.data.catalogo

import com.example.msp_app.core.database.dao.garantiav2.GarantiaCatalogoDao
import com.example.msp_app.core.database.entities.garantiav2.GarantiaCatalogoCacheEntity
import com.example.msp_app.core.testing.time.FakeClock
import com.example.msp_app.feature.garantias.domain.model.AccionDeGarantia
import com.example.msp_app.feature.garantias.domain.model.CatalogoDeGarantias
import com.example.msp_app.feature.garantias.domain.model.MotivoNoEntrega
import com.example.msp_app.feature.garantias.domain.model.OrigenDeFolio
import java.io.IOException
import java.time.Instant
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * El catálogo sale de `GET /v2/garantias/catalogos` y, sin señal, de la última
 * copia guardada. Sin servidor y sin copia **no** hay valores de respaldo:
 * acciones y motivos vacíos, y las pantallas no dejan capturar (D2).
 */
class CatalogoDelServidorTest {

    private val ahora = Instant.parse("2026-12-14T17:00:00Z")

    @Test
    fun `con servidor usa su catalogo y guarda la copia tal como llego`() = runTest {
        val dao = CopiaFalsa()
        val catalogo = catalogo(ApiFalsa { CUERPO_DEL_SERVIDOR }, dao).leer()

        assertEquals(
            listOf(AccionDeGarantia(etapaDestino = "en_revision", etiqueta = "En revisión")),
            catalogo.accionesPara("registrado", OrigenDeFolio.PISO)
        )
        assertEquals(
            listOf(
                AccionDeGarantia(
                    etapaDestino = "pendiente_recoleccion",
                    etiqueta = "Pendiente de recolección"
                )
            ),
            catalogo.accionesPara("registrado", OrigenDeFolio.CLIENTE)
        )
        assertEquals(
            listOf(
                MotivoNoEntrega("no_habia_nadie", "No había nadie"),
                MotivoNoEntrega("otro", "Otro motivo")
            ),
            catalogo.motivosNoEntrega
        )
        assertEquals(ahora, catalogo.actualizadoEn)
        assertEquals(CUERPO_DEL_SERVIDOR, dao.fila?.CUERPO)
    }

    @Test
    fun `sin senal usa la ultima copia`() = runTest {
        val dao = CopiaFalsa(
            GarantiaCatalogoCacheEntity(
                CUERPO = CUERPO_DEL_SERVIDOR,
                ACTUALIZADO_EN = "2026-12-10T09:00:00Z"
            )
        )
        val catalogo = catalogo(ApiFalsa { throw IOException("sin red") }, dao).leer()

        assertEquals(
            "pendiente_recoleccion",
            catalogo.accionesPara("registrado", OrigenDeFolio.CLIENTE).single().etapaDestino
        )
        assertEquals(2, catalogo.motivosNoEntrega.size)
        assertEquals(Instant.parse("2026-12-10T09:00:00Z"), catalogo.actualizadoEn)
    }

    @Test
    fun `un servidor que no contesta a tiempo cae a la copia`() = runTest {
        val dao = CopiaFalsa(
            GarantiaCatalogoCacheEntity(
                CUERPO = CUERPO_DEL_SERVIDOR,
                ACTUALIZADO_EN = "2026-12-10T09:00:00Z"
            )
        )
        val catalogo = catalogo(ApiFalsa { awaitCancellation() }, dao).leer()

        assertEquals(2, catalogo.motivosNoEntrega.size)
    }

    @Test
    fun `sin senal y sin copia no inventa valores`() = runTest {
        val catalogo = catalogo(ApiFalsa { throw IOException("sin red") }, CopiaFalsa()).leer()

        assertEquals(CatalogoDeGarantias.SIN_CATALOGO, catalogo)
        assertTrue(catalogo.estaVacio)
        assertTrue(catalogo.motivosNoEntrega.isEmpty())
    }

    @Test
    fun `un cuerpo ilegible no pisa la copia buena`() = runTest {
        val buena = GarantiaCatalogoCacheEntity(
            CUERPO = CUERPO_DEL_SERVIDOR,
            ACTUALIZADO_EN = "2026-12-10T09:00:00Z"
        )
        val dao = CopiaFalsa(buena)
        val catalogo = catalogo(ApiFalsa { "<html>proxy</html>" }, dao).leer()

        assertEquals(buena, dao.fila)
        assertEquals(2, catalogo.motivosNoEntrega.size)
    }

    @Test
    fun `una etapa destino sin etiqueta no se ofrece con el codigo crudo`() = runTest {
        val cuerpo = """
            {"transiciones":[{"origen":"cliente","etapa":"registrado","siguientes":["pendiente_recoleccion"]}],
             "etapas_detalle":[],"motivos_no_entrega":[]}
        """.trimIndent()
        val catalogo = catalogo(ApiFalsa { cuerpo }, CopiaFalsa()).leer()

        assertTrue(catalogo.accionesPara("registrado", OrigenDeFolio.CLIENTE).isEmpty())
    }

    @Test
    fun `la ruta es la del contrato`() = runTest {
        val api = ApiFalsa { CUERPO_DEL_SERVIDOR }
        catalogo(api, CopiaFalsa()).leer()

        assertEquals("v2/garantias/catalogos", api.rutaPedida)
    }

    private fun catalogo(api: V2CatalogosDeGarantiasApi, dao: GarantiaCatalogoDao) =
        CatalogoDelServidor(api = api, dao = dao, reloj = FakeClock(ahora))

    private class ApiFalsa(private val respuesta: suspend () -> String) : V2CatalogosDeGarantiasApi {
        var rutaPedida: String? = null

        override suspend fun catalogos(ruta: String): ResponseBody {
            rutaPedida = ruta
            return respuesta().toResponseBody("application/json".toMediaType())
        }
    }

    private class CopiaFalsa(var fila: GarantiaCatalogoCacheEntity? = null) : GarantiaCatalogoDao {
        override suspend fun guardar(catalogo: GarantiaCatalogoCacheEntity) {
            fila = catalogo
        }

        override suspend fun leer(): GarantiaCatalogoCacheEntity? = fila
    }

    private companion object {
        /**
         * Un recorte con la forma real de `ObtenerCatalogosResponse`
         * (`internal/garantias/infra/garhttp/dto_catalogos.go`), incluidas
         * listas que el teléfono no lee y que deben ignorarse.
         */
        val CUERPO_DEL_SERVIDOR = """
            {
              "etapas": ["registrado", "pendiente_recoleccion", "en_revision"],
              "transiciones": [
                {"origen": "piso", "etapa": "registrado", "siguientes": ["en_revision"]},
                {"origen": "cliente", "etapa": "registrado", "siguientes": ["pendiente_recoleccion"]},
                {"origen": "cliente", "etapa": "entregado", "siguientes": []}
              ],
              "rutas": [{"codigo": "reparar", "etiqueta": "Reparar"}],
              "etapas_detalle": [
                {"codigo": "registrado", "etiqueta": "Registrado"},
                {"codigo": "pendiente_recoleccion", "etiqueta": "Pendiente de recolección"},
                {"codigo": "en_revision", "etiqueta": "En revisión"}
              ],
              "motivos_no_entrega": [
                {"codigo": "no_habia_nadie", "etiqueta": "No había nadie"},
                {"codigo": "otro", "etiqueta": "Otro motivo"}
              ]
            }
        """.trimIndent()
    }
}
