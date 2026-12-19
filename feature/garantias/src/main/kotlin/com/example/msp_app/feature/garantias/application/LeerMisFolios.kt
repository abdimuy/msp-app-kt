package com.example.msp_app.feature.garantias.application

import com.example.msp_app.feature.garantias.domain.model.EstadoDeComando
import com.example.msp_app.feature.garantias.domain.model.EstadoLocalDeFolio
import com.example.msp_app.feature.garantias.domain.model.FolioRemoto
import com.example.msp_app.feature.garantias.domain.model.FolioSeguido
import com.example.msp_app.feature.garantias.domain.port.ColaDeComandosPort
import com.example.msp_app.feature.garantias.domain.port.FoliosSeguidosPort
import com.example.msp_app.feature.garantias.domain.port.FotosDeGarantiaPort
import com.example.msp_app.feature.garantias.domain.port.GarantiasRemotasPort
import javax.inject.Inject
import kotlinx.coroutines.CancellationException

/** Resultado de leer la bandeja, incluyendo si falló la red (`sinSenal`). */
data class ResultadoBandeja(
    val folios: List<FolioEnBandeja>,
    val sinSenal: Boolean = false
)

/**
 * Arma la bandeja de "mis folios" combinando la memoria local con `GET /v2/garantias?mios=true`.
 *
 * Excluye los folios cuyo `grupo_app` es `"terminado"` (entregados, cerrados y
 * cancelados) para que no caigan en "Por recolectar".
 */
class LeerMisFolios @Inject constructor(
    private val folios: FoliosSeguidosPort,
    private val cola: ColaDeComandosPort,
    private val fotos: FotosDeGarantiaPort,
    private val remotas: GarantiasRemotasPort
) {

    suspend fun ejecutar(): List<FolioEnBandeja> = ejecutarConEstado().folios

    @Suppress("TooGenericExceptionCaught") // sin red o con fallo remoto, la bandeja local sigue.
    suspend fun ejecutarConEstado(): ResultadoBandeja {
        val locales = folios.todos()
        val fotosPorFolio = fotos.pendientes()
            .groupingBy { it.folioRef }
            .eachCount()
        var sinSenal = false
        val remotos = try {
            remotas.listar()
        } catch (cancelada: CancellationException) {
            throw cancelada
        } catch (_: Exception) {
            sinSenal = true
            emptyList()
        }
        val remotosPorId = remotos.associateBy { it.id }

        val entradasLocales = locales.mapNotNull { folio ->
            val comandos = cola.delFolio(folio.id)
            val remoto = folio.folioId?.let { remotosPorId[it] }
            val grupo = remoto?.seguimiento?.grupoApp?.codigo?.takeIf(String::isNotBlank)
            if (grupo == GRUPO_TERMINADO) return@mapNotNull null
            FolioEnBandeja(
                folio = folio,
                comandosPendientes = comandos.count { it.estado == EstadoDeComando.PENDIENTE },
                fotosPendientes = fotosPorFolio[folio.id] ?: 0,
                ultimoError = folio.ultimoError
                    ?: comandos.firstOrNull { it.estado == EstadoDeComando.RECHAZADO }?.ultimoError,
                folioLegible = remoto?.folio?.takeIf(String::isNotBlank),
                estadoRemoto = remoto?.estado?.takeIf(String::isNotBlank),
                comandosDetenidos = comandos.count { it.estado == EstadoDeComando.DETENIDO },
                clienteNombre = remoto?.clienteNombre?.takeIf(String::isNotBlank),
                grupoApp = grupo,
                articuloPrincipal = remoto?.seguimiento?.articuloPrincipal?.takeIf(
                    String::isNotBlank
                ),
                detenidoRemoto = remoto?.seguimiento?.detenido ?: false
            )
        }

        val idsLocales = locales.mapNotNull { it.folioId }.toSet()
        val soloServidor = remotos
            .filter { it.id !in idsLocales }
            .filter { it.seguimiento?.grupoApp?.codigo != GRUPO_TERMINADO }
            .map { it.aFolioEnBandeja() }

        val lista = (entradasLocales + soloServidor)
            .sortedByDescending { it.folio.abiertoEn }
        return ResultadoBandeja(folios = lista, sinSenal = sinSenal)
    }

    private fun FolioRemoto.aFolioEnBandeja(): FolioEnBandeja = FolioEnBandeja(
        folio = FolioSeguido(
            id = id,
            folioId = id,
            origen = origen,
            clienteId = clienteId,
            ventaId = ventaId,
            estadoLocal = EstadoLocalDeFolio.ABIERTO,
            abiertoEn = creadoEn,
            actualizadoEn = actualizadoEn
        ),
        comandosPendientes = 0,
        fotosPendientes = 0,
        ultimoError = null,
        folioLegible = folio.takeIf { it.isNotBlank() },
        estadoRemoto = estado.takeIf { it.isNotBlank() },
        clienteNombre = clienteNombre?.takeIf { it.isNotBlank() },
        grupoApp = seguimiento?.grupoApp?.codigo?.takeIf { it.isNotBlank() },
        articuloPrincipal = seguimiento?.articuloPrincipal?.takeIf { it.isNotBlank() },
        detenidoRemoto = seguimiento?.detenido ?: false
    )

    private companion object {
        const val GRUPO_TERMINADO = "terminado"
    }
}
