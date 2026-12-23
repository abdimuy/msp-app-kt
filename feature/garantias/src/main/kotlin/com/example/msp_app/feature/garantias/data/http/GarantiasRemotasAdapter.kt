package com.example.msp_app.feature.garantias.data.http

import com.example.msp_app.feature.garantias.domain.FalloDelServidor
import com.example.msp_app.feature.garantias.domain.ResultadoDeLaLlamada
import com.example.msp_app.feature.garantias.domain.model.CuerpoHttp
import com.example.msp_app.feature.garantias.domain.model.DetalleDeGarantia
import com.example.msp_app.feature.garantias.domain.model.EstadoTerminalDeFolio
import com.example.msp_app.feature.garantias.domain.model.FolioRemoto
import com.example.msp_app.feature.garantias.domain.model.RutasDeGarantia
import com.example.msp_app.feature.garantias.domain.port.GarantiasRemotasPort
import java.io.IOException
import java.net.URLEncoder
import javax.inject.Inject
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.ResponseBody
import retrofit2.HttpException
import retrofit2.Response

/**
 * El API de garantías v2 sobre Retrofit.
 *
 * ## Qué NO hace
 *
 * No arma cuerpos ni claves. Recibe el comando ya serializado por la cola y lo
 * transporta: los bytes y la clave se congelaron al encolar, y este adaptador
 * los manda idénticos en cada reintento (D3, mutantes A1 y A2).
 *
 * ## Qué sí decide
 *
 * Traduce la respuesta HTTP a [ResultadoDeLaLlamada] **sin clasificarla**: lee
 * el status y el código de negocio con [CodigosDeErrorHuma] y deja que
 * `ClasificadorDeEnvio` decida si se reintenta o se rechaza (D6). Un fallo de
 * red se traduce a `FalloDeRed`, nunca a una excepción que tumbe al trabajador.
 *
 * Vive en el módulo y no en `:app` porque la interfaz y los DTO son parte del
 * contrato de la captura; `:app` sólo le da el `Retrofit` ya construido con la
 * baseURL v2 y el token de la sesión.
 */
class GarantiasRemotasAdapter @Inject constructor(
    private val api: V2GarantiasApi
) : GarantiasRemotasPort {

    override suspend fun enviar(
        clave: String,
        metodo: String,
        ruta: String,
        cuerpo: CuerpoHttp
    ): ResultadoDeLaLlamada {
        if (!metodo.equals(METODO_POST, ignoreCase = true)) {
            return ResultadoDeLaLlamada.Respuesta(
                status = METODO_NO_SOPORTADO,
                detalle = "Método no soportado"
            )
        }
        return llamar(clave, ruta, cuerpo)
    }

    override suspend fun subirImagen(
        clave: String,
        ruta: String,
        cuerpo: CuerpoHttp
    ): ResultadoDeLaLlamada = llamar(clave, ruta, cuerpo)

    override suspend fun listar(): List<FolioRemoto> =
        listarTodasLasPaginas("${RutasDeGarantia.LISTAR}?mios=true")

    override suspend fun listarPorEstado(
        mios: Boolean,
        estado: EstadoTerminalDeFolio
    ): List<FolioRemoto> {
        val literal = EstadosDeFolioDelServidor.de(estado)
        return listarTodasLasPaginas("${RutasDeGarantia.LISTAR}?mios=$mios&estado=$literal")
    }

    /**
     * Recorre `GET /v2/garantias` siguiendo `next_cursor` hasta que el servidor
     * diga `has_more=false`.
     *
     * Leer sólo la primera página (20 por omisión) dejaba fuera de la bandeja
     * todo folio más allá del vigésimo. Se piden páginas de [TAMANO_DE_PAGINA]
     * (el tope del servidor) y se corta en [MAX_PAGINAS] por si un servidor
     * defectuoso devolviera `has_more=true` para siempre; también se corta si el
     * cursor no avanza o viene vacío. Un id repetido entre páginas se descarta.
     */
    private suspend fun listarTodasLasPaginas(rutaBase: String): List<FolioRemoto> = try {
        val vistos = LinkedHashMap<String, FolioRemoto>()
        var cursor: String? = null
        var paginas = 0
        do {
            val ruta = buildString {
                append(rutaBase)
                append("&limit=").append(TAMANO_DE_PAGINA)
                cursor?.let { valor ->
                    val codificado = URLEncoder.encode(valor, Charsets.UTF_8.name())
                    append("&cursor=").append(codificado)
                }
            }
            val pagina = api.listar(ruta)
            pagina.items.orEmpty()
                .filter { !it.id.isNullOrBlank() }
                .forEach { vistos.putIfAbsent(it.id.orEmpty(), it.toFolioRemoto()) }
            paginas++
            val siguiente = pagina.nextCursor?.takeIf { it.isNotBlank() }
            val sigue = pagina.hasMore == true && siguiente != null && siguiente != cursor
            cursor = siguiente
        } while (sigue && paginas < MAX_PAGINAS)
        vistos.values.toList()
    } catch (fallo: HttpException) {
        throw FalloDelServidor(fallo.code(), fallo)
    }

    override suspend fun detalle(folioId: String): DetalleDeGarantia = try {
        api.detalle(RutasDeGarantia.resolver(RutasDeGarantia.DETALLE, folioId)).toDomain()
    } catch (fallo: HttpException) {
        // La lectura del detalle no usa `Response`: Retrofit lanza. Se traduce
        // a un fallo de dominio para que application no dependa de Retrofit.
        throw FalloDelServidor(fallo.code(), fallo)
    }

    override suspend fun imagen(folioId: String, eventoId: String, imagenId: String): ByteArray =
        try {
            val ruta = RutasDeGarantia.resolver(
                plantilla = RutasDeGarantia.IMAGEN,
                folioId = folioId,
                eventoId = eventoId,
                imagenId = imagenId
            )
            api.descargarImagen(ruta).use { it.bytes() }
        } catch (fallo: HttpException) {
            throw FalloDelServidor(fallo.code(), fallo)
        }

    /**
     * Una llamada de escritura, con su lectura de status y cuerpo.
     *
     * El `catch` es de `IOException` y sólo de eso: un fallo de parseo o de
     * contrato no es "sin señal" y no debe reintentarse como si lo fuera.
     */
    private suspend fun llamar(
        clave: String,
        ruta: String,
        cuerpo: CuerpoHttp
    ): ResultadoDeLaLlamada = try {
        val respuesta = api.enviar(clave, ruta, cuerpo.aCuerpoDeOkHttp())
        CodigosDeErrorHuma.respuesta(respuesta.code(), respuesta.cuerpoDeLaRespuesta())
    } catch (_: IOException) {
        ResultadoDeLaLlamada.FalloDeRed(SIN_RED)
    }

    /**
     * El cuerpo de la respuesta, sea 2xx o de error.
     *
     * Retrofit guarda el cuerpo de un status no-2xx en `errorBody()`, no en
     * `body()`. Leer sólo `body()` deja el código de negocio del 409
     * (`warranty_idempotency_key_mismatch`) en `null` y el clasificador
     * reintentaría ese conflicto para siempre (D6, mutantes A3 y A4).
     */
    private fun Response<ResponseBody>.cuerpoDeLaRespuesta(): String? =
        (errorBody() ?: body())?.string()

    /** Los mismos bytes con el tipo de contenido que viajó al encolar. */
    private fun CuerpoHttp.aCuerpoDeOkHttp() =
        bytes.toRequestBody(tipoDeContenido.toMediaTypeOrNull())

    private companion object {
        const val METODO_POST = "POST"
        const val METODO_NO_SOPORTADO = 405
        const val SIN_RED = "Sin conexión"

        /** El tope de `limit` del servidor (`maxBandejaLimit` en `garfb/bandeja_repo.go`). */
        const val TAMANO_DE_PAGINA = 100

        /** Cota de seguridad: 50 páginas de 100 son 5,000 folios. */
        const val MAX_PAGINAS = 50
    }
}
