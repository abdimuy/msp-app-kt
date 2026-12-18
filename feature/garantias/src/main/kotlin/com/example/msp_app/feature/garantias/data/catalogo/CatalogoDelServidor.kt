package com.example.msp_app.feature.garantias.data.catalogo

import com.example.msp_app.core.common.time.AppClock
import com.example.msp_app.core.common.time.AppTime
import com.example.msp_app.core.database.dao.garantiav2.GarantiaCatalogoDao
import com.example.msp_app.core.database.entities.garantiav2.GarantiaCatalogoCacheEntity
import com.example.msp_app.feature.garantias.di.GarantiasReloj
import com.example.msp_app.feature.garantias.domain.model.CatalogoDeGarantias
import com.example.msp_app.feature.garantias.domain.port.CatalogoDeGarantiasPort
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull

/**
 * El catálogo de garantías: `GET /v2/garantias/catalogos` con copia local.
 *
 * ## El orden
 *
 * 1. Se pide al servidor, con un tope de [LIMITE_MS] para que una señal mala
 *    no deje la pantalla esperando.
 * 2. Si llega un catálogo legible, se guarda **tal como llegó** en
 *    `garantia_catalogos_cache` (una sola fila, tabla que ya existía: no hay
 *    cambio de esquema) y se usa.
 * 3. Si no hay red, el servidor falla o el cuerpo no se puede leer, se usa la
 *    última copia guardada. Un cuerpo ilegible **no** pisa la copia buena.
 * 4. Sin red y sin copia: [CatalogoDeGarantias.SIN_CATALOGO], sin acciones y
 *    sin motivos. Las pantallas lo dicen y no dejan capturar; el teléfono no
 *    tiene valores de respaldo (D2).
 */
class CatalogoDelServidor @Inject constructor(
    private val api: V2CatalogosDeGarantiasApi,
    private val dao: GarantiaCatalogoDao,
    @GarantiasReloj private val reloj: AppClock
) : CatalogoDeGarantiasPort {

    override suspend fun leer(): CatalogoDeGarantias {
        val remoto = descargar()
        if (remoto != null) {
            val ahora = reloj.now()
            val catalogo = TraduccionDeCatalogo.desde(remoto, ahora)
            if (catalogo != null) {
                dao.guardar(
                    GarantiaCatalogoCacheEntity(
                        CUERPO = remoto,
                        ACTUALIZADO_EN = AppTime.toWireFormat(ahora)
                    )
                )
                return catalogo
            }
        }
        val copia = dao.leer() ?: return CatalogoDeGarantias.SIN_CATALOGO
        return TraduccionDeCatalogo.desde(
            copia.CUERPO,
            AppTime.parseWireFormatOrNull(copia.ACTUALIZADO_EN)
        ) ?: CatalogoDeGarantias.SIN_CATALOGO
    }

    /**
     * `null` ante cualquier falla de red, de servidor o del interruptor de red:
     * todas significan "usa la copia". Sólo la cancelación de quien llama se
     * propaga.
     */
    @Suppress("TooGenericExceptionCaught")
    private suspend fun descargar(): String? = try {
        withTimeoutOrNull(LIMITE_MS) {
            api.catalogos(RUTA).use { it.string() }
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    internal companion object {
        const val RUTA: String = "v2/garantias/catalogos"

        /** Lo más que se espera al servidor antes de usar la copia local. */
        const val LIMITE_MS: Long = 5_000
    }
}
