package com.example.msp_app.feature.garantias.application

import com.example.msp_app.feature.garantias.domain.FalloDelServidor
import com.example.msp_app.feature.garantias.domain.model.ClienteConVentas
import com.example.msp_app.feature.garantias.domain.model.LecturaGuardada
import com.example.msp_app.feature.garantias.domain.port.VentasDelClientePort
import java.io.IOException
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException

/** Por qué no se pudieron leer las ventas del cliente. */
enum class FalloDeVentas {
    /** No hubo respuesta: sin señal o timeout. */
    SIN_SENAL,

    /** 401/403: al rol le falta `garantias:crear` o `clientes:leer`. */
    SIN_PERMISO,

    /** 422 `warranty_client_not_found`. */
    CLIENTE_NO_ENCONTRADO,

    /** Cualquier otro status o una respuesta ilegible. */
    OTRO
}

/** El resultado de leer las ventas del cliente. */
sealed interface VentasLeidas {
    data class Listas(val cliente: ClienteConVentas) : VentasLeidas
    data class Fallo(val fallo: FalloDeVentas) : VentasLeidas
}

/**
 * Lee las ventas del cliente con lo que el servidor decidió de cada una:
 * artículos, vigencia, estado de cuenta y garantía abierta.
 *
 * No calcula nada; sólo traduce el fallo a algo que la pantalla sepa decir.
 * Abrir un folio de cliente sin esta lectura no es posible: sin ella no hay
 * artículos que elegir.
 */
class LeerVentasDelCliente @Inject constructor(
    private val ventas: VentasDelClientePort
) {

    // Cualquier fallo de lectura (un JSON ilegible incluido) se pinta en
    // pantalla; no puede tumbarla. La cancelación sí se propaga.
    suspend fun ejecutar(clienteId: Int): VentasLeidas = leer { ventas.ventas(clienteId) }

    /** Sólo la venta con ese [folio] (0 o 1), de cualquier antigüedad. */
    suspend fun ejecutarPorFolio(clienteId: Int, folio: String): VentasLeidas =
        leer { ventas.ventaPorFolio(clienteId, folio) }

    /** Lo último que bajó de [ejecutar], sin red; `null` si nunca bajó o no se puede leer. */
    @Suppress("TooGenericExceptionCaught")
    suspend fun ultimaGuardada(clienteId: Int): LecturaGuardada? = try {
        ventas.ultimaLectura(clienteId)
    } catch (cancelada: CancellationException) {
        throw cancelada
    } catch (_: RuntimeException) {
        null
    }

    @Suppress("TooGenericExceptionCaught")
    private suspend fun leer(lectura: suspend () -> ClienteConVentas): VentasLeidas = try {
        VentasLeidas.Listas(lectura())
    } catch (cancelada: CancellationException) {
        throw cancelada
    } catch (_: IOException) {
        VentasLeidas.Fallo(FalloDeVentas.SIN_SENAL)
    } catch (fallo: FalloDelServidor) {
        VentasLeidas.Fallo(
            when {
                fallo.sinPermiso -> FalloDeVentas.SIN_PERMISO
                fallo.status == NO_PROCESABLE -> FalloDeVentas.CLIENTE_NO_ENCONTRADO
                else -> FalloDeVentas.OTRO
            }
        )
    } catch (_: RuntimeException) {
        VentasLeidas.Fallo(FalloDeVentas.OTRO)
    }

    private companion object {
        const val NO_PROCESABLE = 422
    }
}
