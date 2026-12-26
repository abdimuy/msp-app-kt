package com.example.msp_app.feature.garantias.application

import com.example.msp_app.feature.garantias.domain.model.ComandoDeGarantia
import com.example.msp_app.feature.garantias.domain.model.DetalleDeGarantia
import com.example.msp_app.feature.garantias.domain.model.EstadoDeComando
import com.example.msp_app.feature.garantias.domain.model.EstadoLocalDeFolio
import com.example.msp_app.feature.garantias.domain.model.FolioRemoto
import com.example.msp_app.feature.garantias.domain.model.FolioSeguido
import com.example.msp_app.feature.garantias.domain.model.SeguimientoDeGarantia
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
        val remotosPorId: Map<String, VistaRemota> =
            remotos.associate { it.id to VistaRemota.de(it) } +
                if (sinSenal) emptyMap() else adoptadosFueraDeLaLista(locales, remotos)

        val entradasLocales = locales.mapNotNull { folio ->
            val comandos = cola.delFolio(folio.id)
            val remoto = folio.folioId?.let { remotosPorId[it] }
            val grupo = remoto?.seguimiento?.grupoApp?.codigo?.takeIf(String::isNotBlank)
            if (grupo == GRUPO_TERMINADO) return@mapNotNull null
            FolioEnBandeja(
                folio = folio,
                comandosPendientes = comandos.count { it.estado == EstadoDeComando.PENDIENTE },
                fotosPendientes = fotosPorFolio[folio.id] ?: 0,
                ultimoError = ultimoErrorDe(folio, comandos),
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

    /**
     * Los folios que este teléfono sigue pero no abrió (los abrió la oficina y el
     * teléfono los adoptó para recolectar o entregar). `?mios=true` no los trae,
     * así que sin esto la fila salía con el id interno y "abierta" aunque el
     * servidor ya la hubiera cerrado. Se lee el detalle de cada uno; si uno falla,
     * esa fila queda como antes y las demás siguen.
     */
    @Suppress("TooGenericExceptionCaught") // un detalle que falla no tumba la bandeja.
    private suspend fun adoptadosFueraDeLaLista(
        locales: List<FolioSeguido>,
        remotos: List<FolioRemoto>
    ): Map<String, VistaRemota> {
        val enLista = remotos.map { it.id }.toSet()
        return locales.mapNotNull { it.folioId }
            .filter { it !in enLista }
            .mapNotNull { folioId ->
                try {
                    folioId to VistaRemota.de(remotas.detalle(folioId))
                } catch (cancelada: CancellationException) {
                    throw cancelada
                } catch (_: Exception) {
                    null
                }
            }
            .toMap()
    }

    /**
     * El aviso de la fila: el rechazo que **todavía está** en la cola.
     *
     * El error del folio sólo cuenta mientras el folio siga `rechazado`; un
     * `ULTIMO_ERROR` que quedó escrito en la fila de un folio que ya salió de
     * ese estado no puede encender el aviso para siempre. Y como "Descartar"
     * borra los rechazados, al descartarlos el aviso se apaga.
     */
    private fun ultimoErrorDe(folio: FolioSeguido, comandos: List<ComandoDeGarantia>): String? =
        comandos.firstOrNull { it.estado == EstadoDeComando.RECHAZADO }?.ultimoError
            ?: folio.ultimoError?.takeIf { folio.estadoLocal == EstadoLocalDeFolio.RECHAZADO }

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

    /** Lo que la fila toma del servidor, venga de la lista o del detalle. */
    private data class VistaRemota(
        val folio: String,
        val estado: String,
        val clienteNombre: String?,
        val seguimiento: SeguimientoDeGarantia?
    ) {
        companion object {
            fun de(r: FolioRemoto) = VistaRemota(r.folio, r.estado, r.clienteNombre, r.seguimiento)
            fun de(d: DetalleDeGarantia) =
                VistaRemota(d.folio, d.estado, d.clienteNombre, d.seguimiento)
        }
    }

    private companion object {
        const val GRUPO_TERMINADO = "terminado"
    }
}
