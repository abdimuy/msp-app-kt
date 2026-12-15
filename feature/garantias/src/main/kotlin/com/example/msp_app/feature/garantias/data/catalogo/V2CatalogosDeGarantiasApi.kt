package com.example.msp_app.feature.garantias.data.catalogo

import okhttp3.ResponseBody
import retrofit2.http.GET
import retrofit2.http.Url

/**
 * `GET /v2/garantias/catalogos`, aparte de `V2GarantiasApi`.
 *
 * Devuelve el cuerpo **crudo** porque la caché lo guarda tal como llegó
 * (`garantia_catalogos_cache.CUERPO`): el teléfono no reinterpreta el catálogo
 * al guardarlo, sólo al leerlo.
 *
 * Es su propia interfaz para no obligar a cada doble de `V2GarantiasApi` a
 * implementar una lectura que no usa.
 */
interface V2CatalogosDeGarantiasApi {

    @GET
    suspend fun catalogos(@Url ruta: String): ResponseBody
}
