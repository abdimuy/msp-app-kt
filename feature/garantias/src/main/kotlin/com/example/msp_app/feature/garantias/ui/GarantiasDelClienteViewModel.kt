package com.example.msp_app.feature.garantias.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.msp_app.core.common.time.AppClock
import com.example.msp_app.feature.garantias.application.FalloDeVentas
import com.example.msp_app.feature.garantias.application.LeerVentasDelCliente
import com.example.msp_app.feature.garantias.application.VentasLeidas
import com.example.msp_app.feature.garantias.di.GarantiasIoDispatcher
import com.example.msp_app.feature.garantias.di.GarantiasReloj
import com.example.msp_app.feature.garantias.domain.UnaGarantiaPorVenta
import com.example.msp_app.feature.garantias.domain.model.ClienteConVentas
import com.example.msp_app.feature.garantias.domain.model.EstadoLocalDeFolio
import com.example.msp_app.feature.garantias.domain.model.FolioSeguido
import com.example.msp_app.feature.garantias.domain.model.VentaDeGarantia
import com.example.msp_app.feature.garantias.domain.port.FoliosSeguidosPort
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** Las garantías abiertas de un cliente: cuántas, y cuántas de ellas aún no salieron. */
data class GarantiasDelCliente(
    val abiertas: Int = 0,
    val porEnviar: Int = 0,
    /** Por folio de la venta: qué garantía ya tiene y a cuál se abre al tocarla. */
    val porVenta: Map<String, GarantiaDeUnaVenta> = emptyMap(),
    /**
     * Una banda por garantía abierta (de sus ventas, por vincular y las que
     * este teléfono no ha mandado), para el detalle del cliente.
     */
    val bandas: List<BandaParaPintar> = emptyList()
)

/** La garantía que una venta ya tiene: [rotulo] para la hoja y [referencia] para abrirla. */
data class GarantiaDeUnaVenta(val rotulo: String, val referencia: String)

/**
 * Cuántas garantías abiertas tiene un cliente, para el menú de su detalle.
 *
 * Con señal manda el servidor (las ventas del cliente que traen una garantía
 * abierta) y se suman las que este teléfono guardó y todavía no salieron. Sin
 * señal se cuentan las que este teléfono sigue, sin las rechazadas.
 */
@HiltViewModel
class GarantiasDelClienteViewModel @Inject constructor(
    private val folios: FoliosSeguidosPort,
    private val leerVentas: LeerVentasDelCliente,
    @GarantiasIoDispatcher private val io: CoroutineDispatcher,
    @GarantiasReloj private val reloj: AppClock = AppClock.System
) : ViewModel() {

    private val mutable = MutableStateFlow(GarantiasDelCliente())
    val state: StateFlow<GarantiasDelCliente> = mutable.asStateFlow()

    fun cargar(clienteId: Int) {
        viewModelScope.launch {
            val locales = unaPorVenta(
                withContext(io) { folios.todos() }
                    .filter { it.clienteId == clienteId && it.estadoLocal != EstadoLocalDeFolio.RECHAZADO }
            )
            val porEnviar = locales.count { it.folioId == null }
            mutable.value = GarantiasDelCliente(
                abiertas = locales.size,
                porEnviar = porEnviar,
                porVenta = delTelefono(locales),
                bandas = bandasDelTelefono(locales)
            )
            val leidas = withTimeoutOrNull(ESPERA_MS) {
                withContext(io) { leerVentas.ejecutar(clienteId) }
            }
            val listas = leidas as? VentasLeidas.Listas
            val sinPermiso = (leidas as? VentasLeidas.Fallo)?.fallo == FalloDeVentas.SIN_PERMISO
            // Sin respuesta útil, lo último que bajó: así la banda no se pierde en la calle.
            val guardada = if (listas == null && !sinPermiso) {
                withContext(io) { leerVentas.ultimaGuardada(clienteId) }
            } else {
                null
            }
            val cliente = listas?.cliente ?: guardada?.cliente ?: return@launch
            // Una lectura guardada vale por cuando se bajó, no por ahora.
            val leidaEn = guardada?.leidaEn ?: reloj.now()
            val delServidor = cliente.ventas.filter { it.garantiaAbierta != null }
            val deServidor = delServidor.associate { venta ->
                val abierta = checkNotNull(venta.garantiaAbierta)
                val local = locales.firstOrNull { it.folioId == abierta.id }
                venta.folio.trim() to GarantiaDeUnaVenta(
                    rotulo = if (abierta.folio.isBlank()) {
                        "Garantía abierta"
                    } else {
                        "Garantía ${abierta.folio} · abierta"
                    },
                    referencia = local?.id ?: abierta.id
                )
            }
            mutable.value = GarantiasDelCliente(
                bandas = bandasConServidor(cliente, locales),
                abiertas = delServidor.size + cliente.porVincular.size + porEnviar,
                porEnviar = porEnviar,
                // Lo que este teléfono guardó y no ha salido manda sobre la lista.
                porVenta = deServidor + delTelefono(
                    locales.filter { local ->
                        // Lo local sigue mandando mientras bloquee: por enviar, fuera de la
                        // lista, o más nuevo que la lectura (una vinculación en cola).
                        val venta = cliente.ventas.firstOrNull {
                            it.folio.trim() == local.ventaFolio?.trim()
                        }
                        UnaGarantiaPorVenta.bloquea(local, venta, leidaEn)
                    }
                )
            )
        }
    }

    /** Sin lectura del servidor: lo que este teléfono sigue, sin las rechazadas. */
    private fun bandasDelTelefono(locales: List<FolioSeguido>): List<BandaParaPintar> =
        locales.map { local ->
            if (local.folioId == null) {
                BandasDeGarantia.porEnviar(local.id, local.ventaFolio?.trim())
            } else {
                BandasDeGarantia.delServidor(null, local.id, local.ventaFolio?.trim())
            }
        }

    /**
     * Con la lectura del servidor. Lo que este teléfono guardó y no ha salido
     * manda sobre lo del servidor para esa venta; un folio ya enviado que la
     * lista no nombra (venta fuera de las 20 recientes) se queda como abierto.
     */
    private fun bandasConServidor(
        cliente: ClienteConVentas,
        locales: List<FolioSeguido>
    ): List<BandaParaPintar> {
        val porEnviar = locales.filter { it.folioId == null }
        val ventasPorEnviar = porEnviar.mapNotNull {
            it.ventaFolio?.trim()?.takeIf(String::isNotEmpty)
        }.toSet()
        val idsDelServidor = cliente.ventas.mapNotNull { it.garantiaAbierta?.id } +
            cliente.porVincular.map { it.id }
        val deVentas = cliente.ventas
            .filter { it.garantiaAbierta != null && it.folio.trim() !in ventasPorEnviar }
            .map { venta ->
                val abierta = checkNotNull(venta.garantiaAbierta)
                BandasDeGarantia.delServidor(
                    banda = abierta.banda,
                    referencia = locales.firstOrNull { it.folioId == abierta.id }?.id ?: abierta.id,
                    ventaFolio = venta.folio.trim(),
                    articulo = venta.articulos.firstOrNull()?.nombre
                )
            }
        val sinVenta = cliente.porVincular.map { abierta ->
            BandasDeGarantia.delServidor(
                banda = abierta.banda,
                referencia = locales.firstOrNull { it.folioId == abierta.id }?.id ?: abierta.id,
                ventaFolio = null
            )
        }
        val noEnviadas = porEnviar.map { local ->
            val folio = local.ventaFolio?.trim()?.takeIf(String::isNotEmpty)
            BandasDeGarantia.porEnviar(
                referencia = local.id,
                ventaFolio = folio,
                articulo = cliente.ventas.firstOrNull { it.folio.trim() == folio }
                    ?.articulos?.firstOrNull()?.nombre
            )
        }
        val fueraDeLaLista = locales
            .filter { local ->
                local.folioId != null && local.folioId !in idsDelServidor &&
                    cliente.ventas.none { esDeLaVenta(local, it) }
            }
            .map { BandasDeGarantia.delServidor(null, it.id, it.ventaFolio?.trim()) }
        return deVentas + sinVenta + noEnviadas + fueraDeLaLista
    }

    /**
     * Una venta tiene a lo más una garantía abierta: si este teléfono sigue
     * varias de la misma venta (una ya cerrada y la nueva), sólo cuenta la más
     * reciente. Las que no tienen venta se quedan todas.
     */
    private fun unaPorVenta(locales: List<FolioSeguido>): List<FolioSeguido> {
        val (sinVenta, conVenta) = locales.partition { it.ventaFolio.isNullOrBlank() }
        return sinVenta + conVenta.groupBy { checkNotNull(it.ventaFolio).trim() }
            .values.map { delaVenta -> delaVenta.maxBy { it.abiertoEn } }
    }

    /**
     * El folio local es de esa venta: por su folio, o por su id cuando el
     * teléfono la siguió desde la oficina y no capturó el folio de la venta.
     */
    private fun esDeLaVenta(local: FolioSeguido, venta: VentaDeGarantia): Boolean =
        venta.folio.trim() == local.ventaFolio?.trim() ||
            (local.ventaId != null && local.ventaId == venta.ventaId)

    private fun delTelefono(locales: List<FolioSeguido>): Map<String, GarantiaDeUnaVenta> =
        locales.sortedBy { it.actualizadoEn }.mapNotNull { local ->
            local.ventaFolio?.trim()?.takeIf { it.isNotEmpty() }?.let { folio ->
                folio to GarantiaDeUnaVenta(
                    rotulo = if (local.folioId == null) {
                        "Garantía · por enviar"
                    } else {
                        "Garantía abierta"
                    },
                    referencia = local.id
                )
            }
        }.toMap()

    private companion object {
        const val ESPERA_MS = 5_000L
    }
}
