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

/**
 * Arma la bandeja de "mis folios" combinando la memoria local con `GET /v2/garantias`.
 *
 * - **Sólo local**: los folios sin enviar o rechazados se conservan siempre.
 * - **En los dos**: no se duplican; prevalece la fila local con sus contadores.
 * - **Sólo servidor**: los folios abiertos en otro aparato se muestran al instante.
 *
 * Si la red falla (sótano sin señal), la lectura remota devuelve vacío y la
 * bandeja abre igual con lo que este teléfono ya sabe (D5).
 */
class LeerMisFolios @Inject constructor(
    private val folios: FoliosSeguidosPort,
    private val cola: ColaDeComandosPort,
    private val fotos: FotosDeGarantiaPort,
    private val remotas: GarantiasRemotasPort
) {

    @Suppress("TooGenericExceptionCaught") // sin red o con fallo remoto, la bandeja local sigue.
    suspend fun ejecutar(): List<FolioEnBandeja> {
        val locales = folios.todos()
        val fotosPorFolio = fotos.pendientes()
            .groupingBy { it.folioRef }
            .eachCount()
        val remotos = try {
            remotas.listar()
        } catch (cancelada: CancellationException) {
            throw cancelada
        } catch (_: Exception) {
            emptyList()
        }
        val remotosPorId = remotos.associateBy { it.id }

        val entradasLocales = locales.map { folio ->
            val comandos = cola.delFolio(folio.id)
            val remoto = folio.folioId?.let { remotosPorId[it] }
            FolioEnBandeja(
                folio = folio,
                comandosPendientes = comandos.count { it.estado == EstadoDeComando.PENDIENTE },
                fotosPendientes = fotosPorFolio[folio.id] ?: 0,
                ultimoError = folio.ultimoError
                    ?: comandos.firstOrNull { it.estado == EstadoDeComando.RECHAZADO }?.ultimoError,
                folioLegible = remoto?.folio?.takeIf(String::isNotBlank),
                estadoRemoto = remoto?.estado?.takeIf(String::isNotBlank),
                comandosDetenidos = comandos.count { it.estado == EstadoDeComando.DETENIDO }
            )
        }

        val idsLocales = locales.mapNotNull { it.folioId }.toSet()
        val soloServidor = remotos
            .filter { it.id !in idsLocales }
            .map { it.aFolioEnBandeja() }

        return (entradasLocales + soloServidor)
            .sortedByDescending { it.folio.abiertoEn }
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
        estadoRemoto = estado.takeIf { it.isNotBlank() }
    )
}
