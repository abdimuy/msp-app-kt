package com.example.msp_app.feature.garantias.data.http

import com.example.msp_app.feature.garantias.domain.FalloDelServidor
import com.example.msp_app.feature.garantias.domain.model.ClienteConVentas
import com.example.msp_app.feature.garantias.domain.model.LecturaGuardada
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
 *
 * Cada lectura buena de la lista se guarda en [recuerdo] para que la banda de
 * garantía tenga qué pintar sin señal ([ultimaLectura]).
 */
class VentasDelClienteAdapter @Inject constructor(
    private val api: V2GarantiasApi,
    private val recuerdo: RecuerdoDeVentasDelCliente = RecuerdoDeVentasDelCliente.Nada
) : VentasDelClientePort {

    override suspend fun ventas(clienteId: Int): ClienteConVentas = try {
        val respuesta = api.ventasDelCliente(RutasDeGarantia.ventasDelCliente(clienteId))
        recuerdo.guardar(clienteId, respuesta)
        respuesta.aDominio(clienteId)
    } catch (fallo: HttpException) {
        throw FalloDelServidor(fallo.code(), fallo)
    }

    override suspend fun ventaPorFolio(clienteId: Int, folio: String): ClienteConVentas = try {
        api.ventasDelCliente(RutasDeGarantia.ventasDelClientePorFolio(clienteId, folio))
            .aDominio(clienteId)
    } catch (fallo: HttpException) {
        throw FalloDelServidor(fallo.code(), fallo)
    }

    override suspend fun ultimaLectura(clienteId: Int): LecturaGuardada? =
        recuerdo.leer(clienteId)?.let { (respuesta, leidaEn) ->
            LecturaGuardada(respuesta.aDominio(clienteId), leidaEn)
        }
}
