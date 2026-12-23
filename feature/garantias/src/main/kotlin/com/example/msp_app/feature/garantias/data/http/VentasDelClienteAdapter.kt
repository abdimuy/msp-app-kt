package com.example.msp_app.feature.garantias.data.http

import com.example.msp_app.feature.garantias.domain.FalloDelServidor
import com.example.msp_app.feature.garantias.domain.model.ClienteConVentas
import com.example.msp_app.feature.garantias.domain.model.RutasDeGarantia
import com.example.msp_app.feature.garantias.domain.port.VentasDelClientePort
import javax.inject.Inject
import retrofit2.HttpException

/**
 * Lee las ventas del cliente del servidor.
 *
 * Deja pasar la `IOException` (sin señal) y traduce el status de error a
 * [FalloDelServidor], para que `application` no dependa de Retrofit y la
 * pantalla distinga "Sin permiso" (403) de "Cliente no encontrado" (422).
 */
class VentasDelClienteAdapter @Inject constructor(
    private val api: V2GarantiasApi
) : VentasDelClientePort {

    override suspend fun ventas(clienteId: Int): ClienteConVentas = try {
        api.ventasDelCliente(RutasDeGarantia.ventasDelCliente(clienteId)).aDominio(clienteId)
    } catch (fallo: HttpException) {
        throw FalloDelServidor(fallo.code(), fallo)
    }

    override suspend fun ventaPorFolio(clienteId: Int, folio: String): ClienteConVentas = try {
        api.ventasDelCliente(RutasDeGarantia.ventasDelClientePorFolio(clienteId, folio))
            .aDominio(clienteId)
    } catch (fallo: HttpException) {
        throw FalloDelServidor(fallo.code(), fallo)
    }
}
