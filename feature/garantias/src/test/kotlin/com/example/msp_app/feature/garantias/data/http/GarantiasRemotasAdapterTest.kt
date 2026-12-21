package com.example.msp_app.feature.garantias.data.http

import com.example.msp_app.core.network.AuthTokenProvider
import com.example.msp_app.core.network.BearerAuthInterceptor
import com.example.msp_app.feature.garantias.domain.FalloDelServidor
import com.example.msp_app.feature.garantias.domain.ResultadoDeLaLlamada
import com.example.msp_app.feature.garantias.domain.model.AccionDisponible
import com.example.msp_app.feature.garantias.domain.model.CuerpoHttp
import com.example.msp_app.feature.garantias.domain.model.EstadoTerminalDeFolio
import com.example.msp_app.feature.garantias.domain.model.OrigenDeFolio
import com.example.msp_app.feature.garantias.domain.model.RutasDeGarantia
import java.io.IOException
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.RequestBody
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

/**
 * El transporte del API v2 sobre Retrofit.
 *
 * ## Qué protege
 *
 * El adaptador **no** rearma el cuerpo ni la clave: manda los bytes congelados
 * tal cual (D3). La prueba lee el [RequestBody] con un `okio.Buffer` y compara
 * bytes y `Content-Type` con lo que recibió, que es lo que el servidor compara
 * para decidir idempotencia. Un fallo de red se traduce a `FalloDeRed`, nunca a
 * una excepción que tumbe al trabajador, y un método que no es `POST` se rechaza
 * sin llamar al API.
 */
class GarantiasRemotasAdapterTest {

    private val cuerpo = CuerpoHttp.deTexto("""{"origen":"piso"}""", "application/json")

    @Test
    fun `un metodo que no es post se rechaza sin llamar al api`() = runTest {
        val api = ApiFalsa()
        val adaptador = GarantiasRemotasAdapter(api)

        val resultado = adaptador.enviar("clave-1", "PUT", RutasDeGarantia.ABRIR, cuerpo)

        assertEquals(0, api.llamadas)
        val respuesta = resultado as ResultadoDeLaLlamada.Respuesta
        assertEquals(405, respuesta.status)
    }

    @Test
    fun `una respuesta exitosa conserva el status y el cuerpo`() = runTest {
        val api = ApiFalsa(
            respuesta = Response.success(
                """{"id":"folio-1"}""".toResponseBody("application/json".toMediaType())
            )
        )
        val adaptador = GarantiasRemotasAdapter(api)

        val resultado = adaptador.enviar("clave-1", "POST", RutasDeGarantia.ABRIR, cuerpo)

        val respuesta = resultado as ResultadoDeLaLlamada.Respuesta
        assertEquals(200, respuesta.status)
        assertEquals("""{"id":"folio-1"}""", respuesta.cuerpo)
        assertEquals("clave-1", api.ultimaClave)
        assertEquals(RutasDeGarantia.ABRIR, api.ultimaRuta)
    }

    @Test
    fun `un fallo de red se traduce a fallo de red`() = runTest {
        val api = ApiFalsa(fallar = true)
        val adaptador = GarantiasRemotasAdapter(api)

        val resultado = adaptador.enviar("clave-1", "POST", RutasDeGarantia.ABRIR, cuerpo)

        assertTrue(resultado is ResultadoDeLaLlamada.FalloDeRed)
    }

    @Test
    fun `los bytes y el content type viajan identicos a lo encolado`() = runTest {
        val api = ApiFalsa()
        val adaptador = GarantiasRemotasAdapter(api)

        adaptador.enviar("clave-1", "POST", RutasDeGarantia.ABRIR, cuerpo)

        val enviado = api.ultimoCuerpo!!
        assertEquals("application/json", enviado.contentType().toString())
        assertEquals(cuerpo.texto, enviado.aBytes().toString(Charsets.UTF_8))
    }

    @Test
    fun `el multipart conserva su boundary fijo`() = runTest {
        val api = ApiFalsa()
        val adaptador = GarantiasRemotasAdapter(api)
        val multipart = CuerpoHttp.de(
            bytes = byteArrayOf(1, 2, 3),
            tipoDeContenido = CuerpoDeGarantia.TIPO_MULTIPART
        )

        adaptador.enviar("clave-1", "POST", RutasDeGarantia.ENTREGAR, multipart)

        assertEquals(
            "multipart/form-data; boundary=${CuerpoDeGarantia.BOUNDARY}",
            api.ultimoCuerpo!!.contentType().toString()
        )
        assertTrue(api.ultimoCuerpo!!.aBytes().contentEquals(byteArrayOf(1, 2, 3)))
    }

    @Test
    fun `subir una imagen usa la misma via que un comando`() = runTest {
        val api = ApiFalsa()
        val adaptador = GarantiasRemotasAdapter(api)

        val resultado = adaptador.subirImagen("foto-1", RutasDeGarantia.IMAGENES, cuerpo)

        assertTrue(resultado is ResultadoDeLaLlamada.Respuesta)
        assertEquals("foto-1", api.ultimaClave)
        assertEquals(RutasDeGarantia.IMAGENES, api.ultimaRuta)
    }

    @Test
    fun `el detalle resuelve la ruta del folio y lo traduce al dominio`() = runTest {
        val api = ApiFalsa(
            detalleDto = DetalleDeGarantiaDto(
                garantia = GarantiaDto(id = "folio-1", folio = "G-1", origen = "cliente")
            )
        )
        val adaptador = GarantiasRemotasAdapter(api)

        val detalle = adaptador.detalle("folio-1")

        assertEquals("v2/garantias/folio-1", api.ultimaRuta)
        assertEquals("G-1", detalle.folio)
        assertEquals(OrigenDeFolio.CLIENTE, detalle.origen)
    }

    @Test
    fun `un error del servidor conserva codigo y detalle`() = runTest {
        val api = ApiFalsa(
            respuesta = Response.error(
                409,
                """
                {"status":409,"detail":"la clave ya se usó",
                 "errors":[{"message":"code=warranty_idempotency_key_mismatch"}]}
                """.trimIndent().toResponseBody("application/json".toMediaType())
            )
        )
        val adaptador = GarantiasRemotasAdapter(api)

        val resultado = adaptador.enviar("clave-1", "POST", RutasDeGarantia.ABRIR, cuerpo)

        val respuesta = resultado as ResultadoDeLaLlamada.Respuesta
        assertEquals(409, respuesta.status)
        assertEquals("warranty_idempotency_key_mismatch", respuesta.codigo)
        assertEquals("la clave ya se usó", respuesta.detalle)
    }

    @Test
    fun `un 403 del detalle se traduce a fallo del servidor`() = runTest {
        val api = ApiFalsa(statusDeErrorDelDetalle = 403)
        val adaptador = GarantiasRemotasAdapter(api)

        val fallo = try {
            adaptador.detalle("folio-1")
            null
        } catch (esperado: FalloDelServidor) {
            esperado
        }

        assertEquals(403, fallo?.status)
        assertTrue(checkNotNull(fallo).sinPermiso)
        assertEquals("v2/garantias/folio-1", api.ultimaRuta)
    }

    @Test
    fun `listar resuelve la ruta de bandeja y traduce los folios`() = runTest {
        val api = ApiFalsa(
            listaDto = ListaDeGarantiasDto(
                items = listOf(
                    GarantiaDto(
                        id = "folio-remoto-1",
                        folio = "GA-002800",
                        origen = "piso",
                        estado = "abierto",
                        abiertoPor = "gabriel.roque"
                    )
                )
            )
        )
        val adaptador = GarantiasRemotasAdapter(api)

        val folios = adaptador.listar()

        assertEquals("${RutasDeGarantia.LISTAR}?mios=true&limit=100", api.ultimaRuta)
        assertEquals(1, folios.size)
        assertEquals("folio-remoto-1", folios.single().id)
        assertEquals("GA-002800", folios.single().folio)
        assertEquals(OrigenDeFolio.PISO, folios.single().origen)
    }

    @Test
    fun `descargar imagen resuelve la ruta y devuelve los bytes`() = runTest {
        val bytes = byteArrayOf(10, 20, 30, 40)
        val api = ApiFalsa(
            imagenRespuesta = bytes.toResponseBody("image/jpeg".toMediaType())
        )
        val adaptador = GarantiasRemotasAdapter(api)

        val descargados = adaptador.imagen("f1", "e1", "i1")

        assertEquals("v2/garantias/f1/eventos/e1/imagenes/i1", api.ultimaRuta)
        assertTrue(descargados.contentEquals(bytes))
    }

    @Test
    fun `un 403 al descargar imagen se traduce a fallo del servidor`() = runTest {
        val api = ApiFalsa(statusDeErrorDelDetalle = 403)
        val adaptador = GarantiasRemotasAdapter(api)

        val fallo = try {
            adaptador.imagen("f1", "e1", "i1")
            null
        } catch (esperado: FalloDelServidor) {
            esperado
        }

        assertEquals(403, fallo?.status)
        assertTrue(checkNotNull(fallo).sinPermiso)
    }

    @Test
    fun `listarPorEstado arma query mios y estado y traduce items`() = runTest {
        val api = ApiFalsa(
            listaDto = ListaDeGarantiasDto(
                items = listOf(GarantiaDto(id = "f-1", folio = "GA-1", estado = "entregado"))
            )
        )
        val adaptador = GarantiasRemotasAdapter(api)

        val res = adaptador.listarPorEstado(mios = true, estado = EstadoTerminalDeFolio.ENTREGADO)

        assertEquals("v2/garantias?mios=true&estado=entregado&limit=100", api.ultimaRuta)
        assertEquals(listOf("f-1"), res.map { it.id })
    }

    @Test
    fun `listarPorEstado manda cerrado con el literal del contrato`() = runTest {
        val api = ApiFalsa(listaDto = ListaDeGarantiasDto(items = emptyList()))
        val adaptador = GarantiasRemotasAdapter(api)

        adaptador.listarPorEstado(mios = true, estado = EstadoTerminalDeFolio.CERRADO)

        assertEquals("v2/garantias?mios=true&estado=cerrado&limit=100", api.ultimaRuta)
    }

    @Test
    fun `listar sigue next_cursor hasta que has_more es falso`() = runTest {
        val api = ApiFalsa(
            paginas = listOf(
                ListaDeGarantiasDto(
                    items = listOf(GarantiaDto(id = "f-1"), GarantiaDto(id = "f-2")),
                    nextCursor = "eyJ0IjoiMjAyNi0xMi0xMCJ9+/=",
                    hasMore = true
                ),
                ListaDeGarantiasDto(
                    items = listOf(GarantiaDto(id = "f-3")),
                    nextCursor = "cursor-2",
                    hasMore = true
                ),
                ListaDeGarantiasDto(
                    items = listOf(GarantiaDto(id = "f-4")),
                    nextCursor = "",
                    hasMore = false
                )
            )
        )
        val adaptador = GarantiasRemotasAdapter(api)

        val folios = adaptador.listar()

        assertEquals(listOf("f-1", "f-2", "f-3", "f-4"), folios.map { it.id })
        assertEquals(
            listOf(
                "v2/garantias?mios=true&limit=100",
                "v2/garantias?mios=true&limit=100&cursor=eyJ0IjoiMjAyNi0xMi0xMCJ9%2B%2F%3D",
                "v2/garantias?mios=true&limit=100&cursor=cursor-2"
            ),
            api.rutas
        )
    }

    @Test
    fun `listarPorEstado tambien recorre todas las paginas`() = runTest {
        val api = ApiFalsa(
            paginas = listOf(
                ListaDeGarantiasDto(
                    items = listOf(GarantiaDto(id = "f-1")),
                    nextCursor = "c-1",
                    hasMore = true
                ),
                ListaDeGarantiasDto(items = listOf(GarantiaDto(id = "f-2")), hasMore = false)
            )
        )
        val adaptador = GarantiasRemotasAdapter(api)

        val folios = adaptador.listarPorEstado(mios = true, estado = EstadoTerminalDeFolio.CERRADO)

        assertEquals(listOf("f-1", "f-2"), folios.map { it.id })
        assertEquals(2, api.rutas.size)
    }

    @Test
    fun `un servidor que siempre dice has_more se corta en el tope de paginas`() = runTest {
        var n = 0
        val api = ApiFalsa(
            paginaInfinita = {
                n++
                ListaDeGarantiasDto(
                    items = listOf(GarantiaDto(id = "f-$n")),
                    nextCursor = "c-$n",
                    hasMore = true
                )
            }
        )
        val adaptador = GarantiasRemotasAdapter(api)

        val folios = adaptador.listar()

        assertEquals(50, api.rutas.size)
        assertEquals(50, folios.size)
    }

    @Test
    fun `un cursor que no avanza no repite la misma pagina para siempre`() = runTest {
        val api = ApiFalsa(
            paginaInfinita = {
                ListaDeGarantiasDto(
                    items = listOf(GarantiaDto(id = "f-1")),
                    nextCursor = "el-mismo",
                    hasMore = true
                )
            }
        )
        val adaptador = GarantiasRemotasAdapter(api)

        val folios = adaptador.listar()

        assertEquals(2, api.rutas.size)
        assertEquals(listOf("f-1"), folios.map { it.id })
    }

    @Test
    fun `las acciones disponibles del servidor llegan al dominio por gson`() = runTest {
        val server = MockWebServer()
        // Forma medida contra el API (`fe576785`): artículo `pendiente_recoleccion`
        // de un folio de cliente en proceso; el segundo folio es de un servidor
        // viejo sin `acciones_disponibles`.
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """
                {"items":[
                  {"id":"f-1","folio":"GA-1","origen":"cliente","estado":"en_proceso",
                   "acciones_disponibles":[{"accion":"agregar_articulo","etiqueta":"Agregar artículo"},
                     {"accion":"cancelar","etiqueta":"Cancelar garantía"}],
                   "articulos":[{"id":"a-1","etapa":"pendiente_recoleccion",
                     "acciones_disponibles":[
                       {"accion":"avanzar_articulo","etiqueta":"Recolectar","etapa_destino":"recolectado"},
                       {"accion":"mover_articulo","etiqueta":"Mover de ubicación"}]}]},
                  {"id":"f-2","folio":"GA-2","origen":"piso","estado":"abierto"}
                ],"next_cursor":"","has_more":false}
                """.trimIndent()
            )
        )
        server.start()
        try {
            val api = Retrofit.Builder()
                .baseUrl(server.url("/"))
                .addConverterFactory(GsonConverterFactory.create())
                .build()
                .create(V2GarantiasApi::class.java)

            val folios = GarantiasRemotasAdapter(api).listar()

            assertEquals(
                listOf(
                    AccionDisponible("agregar_articulo", "Agregar artículo"),
                    AccionDisponible("cancelar", "Cancelar garantía")
                ),
                folios[0].accionesDisponibles
            )
            assertTrue("sin lista = vacía", folios[1].accionesDisponibles.isEmpty())
            assertEquals("/v2/garantias?mios=true&limit=100", server.takeRequest().path)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun `el token de sesion viaja en la descarga de imagenes`() = runTest {
        val bytes = byteArrayOf(7, 8, 9)
        val server = MockWebServer()
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(Buffer().write(bytes))
        )
        server.start()
        try {
            val tokenProvider = object : AuthTokenProvider {
                override suspend fun token(forceRefresh: Boolean): String = "token-de-prueba"
            }
            val client = OkHttpClient.Builder()
                .addInterceptor(BearerAuthInterceptor(tokenProvider))
                .build()
            val api = Retrofit.Builder()
                .baseUrl(server.url("/"))
                .client(client)
                .build()
                .create(V2GarantiasApi::class.java)
            val adaptador = GarantiasRemotasAdapter(api)

            val descargados = adaptador.imagen("f1", "e1", "i1")

            val request = server.takeRequest()
            assertEquals("Bearer token-de-prueba", request.getHeader("Authorization"))
            assertEquals("/v2/garantias/f1/eventos/e1/imagenes/i1", request.path)
            assertTrue(descargados.contentEquals(bytes))
        } finally {
            server.shutdown()
        }
    }

    @Suppress("LongParameterList") // una respuesta preparada por endpoint del API.
    private class ApiFalsa(
        private val respuesta: Response<ResponseBody> = Response.success(
            "".toResponseBody("application/json".toMediaType())
        ),
        private val fallar: Boolean = false,
        private val detalleDto: DetalleDeGarantiaDto = DetalleDeGarantiaDto(),
        private val listaDto: ListaDeGarantiasDto = ListaDeGarantiasDto(),
        private val imagenRespuesta: ResponseBody = "".toResponseBody("image/png".toMediaType()),
        private val statusDeErrorDelDetalle: Int? = null,
        private val paginas: List<ListaDeGarantiasDto>? = null,
        private val paginaInfinita: (() -> ListaDeGarantiasDto)? = null
    ) : V2GarantiasApi {

        /** Cada ruta de `listar`, en orden: una por página pedida. */
        val rutas = mutableListOf<String>()

        var llamadas: Int = 0
        var ultimaClave: String? = null
        var ultimaRuta: String? = null
        var ultimoCuerpo: RequestBody? = null

        override suspend fun enviar(
            clave: String,
            ruta: String,
            cuerpo: RequestBody
        ): Response<ResponseBody> {
            llamadas++
            ultimaClave = clave
            ultimaRuta = ruta
            ultimoCuerpo = cuerpo
            if (fallar) throw IOException("sin señal")
            return respuesta
        }

        override suspend fun listar(ruta: String): ListaDeGarantiasDto {
            ultimaRuta = ruta
            rutas += ruta
            if (fallar) throw IOException("sin señal")
            paginaInfinita?.let { return it() }
            paginas?.let { return it[rutas.size - 1] }
            statusDeErrorDelDetalle?.let { status ->
                throw HttpException(
                    Response.error<ListaDeGarantiasDto>(
                        status,
                        "".toResponseBody("application/json".toMediaType())
                    )
                )
            }
            return listaDto
        }

        override suspend fun detalle(ruta: String): DetalleDeGarantiaDto {
            ultimaRuta = ruta
            if (fallar) throw IOException("sin señal")
            statusDeErrorDelDetalle?.let { status ->
                throw HttpException(
                    Response.error<DetalleDeGarantiaDto>(
                        status,
                        "".toResponseBody("application/json".toMediaType())
                    )
                )
            }
            return detalleDto
        }

        override suspend fun ventasDelCliente(ruta: String): VentasDelClienteDto =
            error("la ficha del folio no lee ventas del cliente")

        override suspend fun descargarImagen(ruta: String): ResponseBody {
            ultimaRuta = ruta
            if (fallar) throw IOException("sin señal")
            statusDeErrorDelDetalle?.let { status ->
                throw HttpException(
                    Response.error<ResponseBody>(
                        status,
                        "".toResponseBody("application/json".toMediaType())
                    )
                )
            }
            return imagenRespuesta
        }
    }

    private fun RequestBody.aBytes(): ByteArray {
        val buffer = Buffer()
        writeTo(buffer)
        return buffer.readByteArray()
    }
}
