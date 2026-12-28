package com.example.msp_app.feature.garantias.screenshot

import android.graphics.Bitmap
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.example.msp_app.core.designsystem.theme.FontSizeLevel
import com.example.msp_app.feature.garantias.application.ArticuloDelFolio
import com.example.msp_app.feature.garantias.application.ComandoDetenido
import com.example.msp_app.feature.garantias.application.DetalleDelFolio
import com.example.msp_app.feature.garantias.application.EstadoDeLaLectura
import com.example.msp_app.feature.garantias.application.FolioEnBandeja
import com.example.msp_app.feature.garantias.domain.RecoleccionRecienAbierta
import com.example.msp_app.feature.garantias.domain.model.AccionDeGarantia
import com.example.msp_app.feature.garantias.domain.model.AccionDisponible
import com.example.msp_app.feature.garantias.domain.model.ArticuloDeGarantia
import com.example.msp_app.feature.garantias.domain.model.CodigoEtiqueta
import com.example.msp_app.feature.garantias.domain.model.DetalleDeGarantia
import com.example.msp_app.feature.garantias.domain.model.EstadoLocalDeFolio
import com.example.msp_app.feature.garantias.domain.model.EventoDeGarantia
import com.example.msp_app.feature.garantias.domain.model.FolioSeguido
import com.example.msp_app.feature.garantias.domain.model.FotoDeCaptura
import com.example.msp_app.feature.garantias.domain.model.ImagenDeGarantia
import com.example.msp_app.feature.garantias.domain.model.OperacionDeGarantia
import com.example.msp_app.feature.garantias.domain.model.OrigenDeFolio
import com.example.msp_app.feature.garantias.domain.model.PasoApp
import com.example.msp_app.feature.garantias.domain.model.SeguimientoDeGarantia
import com.example.msp_app.feature.garantias.domain.model.SiguientePaso
import com.example.msp_app.feature.garantias.domain.model.Ubicacion
import com.example.msp_app.feature.garantias.ui.BandejaDeGarantiasContenido
import com.example.msp_app.feature.garantias.ui.BandejaUiState
import com.example.msp_app.feature.garantias.ui.DetalleDeFolioContenido
import com.example.msp_app.feature.garantias.ui.DetalleDeFolioUiState
import com.example.msp_app.feature.garantias.ui.EntregaContenido
import com.example.msp_app.feature.garantias.ui.EntregaUiState
import com.example.msp_app.feature.garantias.ui.EstadoDeImagen
import com.example.msp_app.feature.garantias.ui.RecoleccionContenido
import com.example.msp_app.feature.garantias.ui.RecoleccionUiState
import com.example.msp_app.feature.garantias.ui.TextosDeGarantias
import com.example.msp_app.feature.garantias.ui.components.FilaDeUbicacion
import java.io.ByteArrayOutputStream
import org.junit.Test

@Suppress("LargeClass") // una captura por pantalla y estado de las garantías nuevas.
class GarantiasV2ScreenshotTest : GarantiasScreenshotTest() {

    private val instante = java.time.Instant.parse("2026-11-13T10:00:00Z")

    private val folioPendiente = FolioSeguido(
        id = "folio-local-1",
        folioId = null,
        origen = OrigenDeFolio.PISO,
        estadoLocal = EstadoLocalDeFolio.PENDIENTE_ENVIO,
        abiertoEn = instante,
        actualizadoEn = instante
    )

    private val folioAbierto = FolioSeguido(
        id = "folio-local-2",
        folioId = "G-0002",
        origen = OrigenDeFolio.CLIENTE,
        estadoLocal = EstadoLocalDeFolio.ABIERTO,
        abiertoEn = instante,
        actualizadoEn = instante
    )

    private val folioRechazado = FolioSeguido(
        id = "folio-local-3",
        folioId = "G-0003",
        origen = OrigenDeFolio.PISO,
        estadoLocal = EstadoLocalDeFolio.RECHAZADO,
        abiertoEn = instante,
        actualizadoEn = instante,
        ultimoError = "Sin permiso"
    )

    private val foto = FotoDeCaptura("foto-1", "fotos/foto-1.jpg", "image/jpeg")

    private val ubicacion = Ubicacion(latitud = 19.4326, longitud = -99.1332, precisionMetros = 9)

    private val evento = EventoDeGarantia(
        id = "evento-1",
        tipo = "recoleccion",
        descripcion = "Artículo recogido",
        usuario = "agente",
        creadoEn = instante,
        deviceCreatedAt = instante,
        claveIdempotencia = "clave-evento-1",
        etapaDesde = "registrado",
        etapaHasta = "recolectado",
        imagenes = emptyList()
    )

    /**
     * Un artículo listo para entrega: el servidor sólo lista "Mover de
     * ubicación" (medido, `fe576785`), así que la ficha no ofrece "Recolectar".
     */
    private val articuloRemoto = ArticuloDeGarantia(
        id = "articulo-servidor-1",
        rol = "original",
        clave = "K-123",
        descripcion = "Bocina",
        etapa = "listo_entrega",
        ubicacion = "almacen_revision",
        creadoEn = instante,
        actualizadoEn = instante,
        accionesDisponibles = listOf(AccionDisponible("mover_articulo", "Mover de ubicación"))
    )

    private val articuloDelFolio = ArticuloDelFolio(
        remoto = articuloRemoto,
        articuloRef = "articulo-local-1"
    )

    /** Folio de cliente listo para entrega: el servidor lista `entregar` (medido). */
    private val detalleDisponible = DetalleDeGarantia(
        id = "folio-servidor-1",
        folio = "G-0001",
        origen = OrigenDeFolio.CLIENTE,
        clienteNombre = "María Guadalupe Torres",
        estado = "listo_entrega",
        descripcion = "Bocina que no enciende",
        abiertoPor = "agente",
        creadoEn = instante,
        actualizadoEn = instante,
        articulos = listOf(articuloRemoto),
        eventos = listOf(evento),
        seguimiento = SeguimientoDeGarantia(
            grupoApp = CodigoEtiqueta("por_entregar", "Por entregar"),
            pasoApp = PasoApp(4, "Listo para entregar"),
            siguientePaso = SiguientePaso(accion = "entregar", etiqueta = "Entregar")
        ),
        accionesDisponibles = listOf(AccionDisponible("entregar", "Entregar"))
    )

    /**
     * Graba o compara las seis combinaciones de tema y tamaño de letra de un
     * mismo estado. El contenido se pasa una sola vez y se reutiliza en cada
     * captura: así la matriz no se copia veinte veces y un cambio de fuente o
     * de tema se ve siempre sobre la misma pantalla.
     *
     * Los nombres salen con la misma convención que las capturas sueltas
     * (`..._light_1_0`, `..._dark_2_0`), así que las existentes no cambian.
     */
    private fun matrizDe(nombre: String, contenido: @Composable () -> Unit) {
        listOf(false, true).forEach { dark ->
            listOf(
                FontSizeLevel.NORMAL,
                FontSizeLevel.GRANDE,
                FontSizeLevel.MUY_GRANDE
            ).forEach { nivel ->
                capture(
                    name = "${nombre}_${if (dark) "dark" else "light"}_${sufijoDe(nivel)}",
                    dark = dark,
                    nivel = nivel,
                    content = contenido
                )
            }
        }
    }

    @Test
    fun `bandeja con folios en toda la matriz`() = matrizDe("garantias_bandeja_folios") {
        BandejaDeGarantiasContenido(
            state = BandejaUiState(
                cargando = false,
                folios = listOf(
                    FolioEnBandeja(
                        folio = folioPendiente,
                        comandosPendientes = 2,
                        fotosPendientes = 1,
                        ultimoError = null
                    ),
                    FolioEnBandeja(
                        folio = folioAbierto,
                        comandosPendientes = 0,
                        fotosPendientes = 0,
                        ultimoError = null,
                        clienteNombre = "María Guadalupe Torres",
                        grupoApp = "por_entregar",
                        articuloPrincipal = "Recámara Bali"
                    ),
                    FolioEnBandeja(
                        folio = folioRechazado,
                        comandosPendientes = 1,
                        fotosPendientes = 0,
                        ultimoError = "Sin permiso"
                    )
                )
            ),
            onAtras = {},
            onAbrirFolio = {},
            onFolio = {},
            onRecargar = {}
        )
    }

    @Test
    fun `bandeja vacia light normal`() = capture(
        name = "garantias_bandeja_vacia_light_1_0",
        dark = false,
        nivel = FontSizeLevel.NORMAL
    ) {
        BandejaDeGarantiasContenido(
            state = BandejaUiState(cargando = false, folios = emptyList()),
            onAtras = {},
            onAbrirFolio = {},
            onFolio = {},
            onRecargar = {}
        )
    }

    @Test
    fun `bandeja carga light normal`() = capture(
        name = "garantias_bandeja_cargando_light_1_0",
        dark = false,
        nivel = FontSizeLevel.NORMAL
    ) {
        BandejaDeGarantiasContenido(
            state = BandejaUiState(cargando = true, folios = emptyList()),
            onAtras = {},
            onAbrirFolio = {},
            onFolio = {},
            onRecargar = {}
        )
    }

    @Test
    fun `bandeja fallo light normal`() = capture(
        name = "garantias_bandeja_fallo_light_1_0",
        dark = false,
        nivel = FontSizeLevel.NORMAL
    ) {
        BandejaDeGarantiasContenido(
            state = BandejaUiState(cargando = false, folios = emptyList(), fallo = true),
            onAtras = {},
            onAbrirFolio = {},
            onFolio = {},
            onRecargar = {}
        )
    }

    @Test
    fun `detalle disponible en toda la matriz`() = matrizDe("garantias_detalle_disponible") {
        DetalleDeFolioContenido(
            state = DetalleDeFolioUiState(
                cargando = false,
                detalle = DetalleDelFolio(
                    folio = folioPendiente.copy(
                        folioId = "G-0001",
                        origen = OrigenDeFolio.CLIENTE,
                        estadoLocal = EstadoLocalDeFolio.ABIERTO
                    ),
                    estado = EstadoDeLaLectura.DISPONIBLE,
                    detalle = detalleDisponible,
                    articulos = listOf(articuloDelFolio),
                    eventos = listOf(evento),
                    comandosPendientes = 0,
                    fotosPendientes = 0
                )
            ),
            onRecolectar = {},
            onEntregar = {},
            onRecargar = {},
            onAtras = {}
        )
    }

    @Test
    fun `detalle con la linea de tiempo de varios eventos`() = capture(
        name = "garantias_detalle_linea_de_tiempo_light_1_0"
    ) {
        fun ev(
            id: String,
            tipo: String,
            etiqueta: String? = null,
            detalle: String? = null,
            desc: String = "",
            usuario: String = "ADRIAN"
        ) = evento.copy(
            id = id,
            tipo = tipo,
            descripcion = desc,
            etiqueta = etiqueta,
            detalle = detalle,
            usuario = usuario
        )
        DetalleDeFolioContenido(
            state = DetalleDeFolioUiState(
                cargando = false,
                detalle = DetalleDelFolio(
                    folio = folioPendiente.copy(
                        folioId = "G-0001",
                        origen = OrigenDeFolio.CLIENTE,
                        estadoLocal = EstadoLocalDeFolio.ABIERTO
                    ),
                    estado = EstadoDeLaLectura.DISPONIBLE,
                    detalle = detalleDisponible,
                    articulos = emptyList(),
                    eventos = listOf(
                        ev("e1", "folio_abierto"),
                        ev(
                            "e2",
                            "etapa_avanzada",
                            "Recolectado",
                            "ROPERO · de registrado a recolectado"
                        ),
                        ev(
                            "e3",
                            "folio_entregado",
                            desc = "Entregado en domicilio",
                            usuario = "KEVIN"
                        ),
                        ev("e4", "tipo_que_no_conozco")
                    ),
                    comandosPendientes = 0,
                    fotosPendientes = 0
                )
            ),
            onRecolectar = {},
            onEntregar = {},
            onRecargar = {},
            onAtras = {}
        )
    }

    @Test
    fun `detalle con un articulo por recolectar light normal`() = capture(
        name = "garantias_detalle_por_recolectar_light_1_0",
        dark = false,
        nivel = FontSizeLevel.NORMAL
    ) {
        // Cliente en proceso con el artículo `pendiente_recoleccion`: el servidor
        // lista "Recolectar" hacia `recolectado` (medido, `fe576785`).
        val porRecolectar = articuloRemoto.copy(
            etapa = "pendiente_recoleccion",
            ubicacion = "domicilio_cliente",
            accionesDisponibles = listOf(
                AccionDisponible("avanzar_articulo", "Recolectar", "recolectado"),
                AccionDisponible("mover_articulo", "Mover de ubicación")
            )
        )
        DetalleDeFolioContenido(
            state = DetalleDeFolioUiState(
                cargando = false,
                detalle = DetalleDelFolio(
                    folio = folioAbierto,
                    estado = EstadoDeLaLectura.DISPONIBLE,
                    detalle = detalleDisponible.copy(
                        estado = "en_proceso",
                        articulos = listOf(porRecolectar),
                        seguimiento = null,
                        accionesDisponibles = listOf(
                            AccionDisponible("agregar_articulo", "Agregar artículo"),
                            AccionDisponible("cancelar", "Cancelar garantía")
                        )
                    ),
                    articulos = listOf(articuloDelFolio.copy(remoto = porRecolectar)),
                    eventos = emptyList(),
                    comandosPendientes = 0,
                    fotosPendientes = 0
                )
            ),
            onRecolectar = {},
            onEntregar = {},
            onRecargar = {},
            onAtras = {}
        )
    }

    @Test
    fun `detalle sin señal light normal`() = capture(
        name = "garantias_detalle_sin_senal_light_1_0",
        dark = false,
        nivel = FontSizeLevel.NORMAL
    ) {
        DetalleDeFolioContenido(
            state = DetalleDeFolioUiState(
                cargando = false,
                detalle = DetalleDelFolio(
                    folio = folioPendiente,
                    estado = EstadoDeLaLectura.SIN_SENAL,
                    comandosPendientes = 2,
                    fotosPendientes = 1,
                    motivo = "No se pudo leer"
                )
            ),
            onRecolectar = {},
            onEntregar = {},
            onRecargar = {},
            onAtras = {}
        )
    }

    @Test
    fun `detalle recien abierto sin señal con recolectar light normal`() = capture(
        name = "garantias_detalle_recien_abierto_sin_senal_light_1_0",
        dark = false,
        nivel = FontSizeLevel.NORMAL
    ) {
        // Folio de cliente abierto sin señal en casa del cliente: el artículo
        // sale de su `agregar_articulo` en cola y "Recolectar" de
        // `RecoleccionRecienAbierta`, no de una lista del servidor.
        val capturado = articuloRemoto.copy(
            id = "",
            rol = "",
            clave = "REF-19KG",
            descripcion = "Refrigerador 19 pies",
            etapa = "registrado",
            ubicacion = ""
        )
        DetalleDeFolioContenido(
            state = DetalleDeFolioUiState(
                cargando = false,
                detalle = DetalleDelFolio(
                    folio = folioPendiente.copy(origen = OrigenDeFolio.CLIENTE),
                    estado = EstadoDeLaLectura.PENDIENTE_ENVIO,
                    comandosPendientes = 2,
                    articulos = listOf(
                        ArticuloDelFolio(
                            remoto = capturado,
                            articuloRef = "articulo-local-1",
                            soloEnElTelefono = true,
                            recoleccionRecienAbierta = RecoleccionRecienAbierta.ACCION
                        )
                    )
                )
            ),
            onRecolectar = {},
            onEntregar = {},
            onRecargar = {},
            onAtras = {}
        )
    }

    @Test
    fun `detalle con comandos detenidos light normal`() = capture(
        name = "garantias_detalle_detenidos_light_1_0",
        dark = false,
        nivel = FontSizeLevel.NORMAL
    ) {
        DetalleDeFolioContenido(
            state = DetalleDeFolioUiState(
                cargando = false,
                detalle = DetalleDelFolio(
                    folio = folioAbierto,
                    estado = EstadoDeLaLectura.DISPONIBLE,
                    detalle = detalleDisponible,
                    articulos = listOf(articuloDelFolio),
                    eventos = listOf(evento),
                    comandosPendientes = 0,
                    fotosPendientes = 0,
                    detenidos = listOf(
                        ComandoDetenido(
                            operacion = OperacionDeGarantia.AVANZAR_ARTICULO,
                            motivo = "Apertura rechazada"
                        )
                    )
                )
            ),
            onRecolectar = {},
            onEntregar = {},
            onRecargar = {},
            onAtras = {}
        )
    }

    @Test
    fun `detalle con fotos en linea de tiempo light normal`() = capture(
        name = "garantias_detalle_fotos_light_1_0",
        dark = false,
        nivel = FontSizeLevel.NORMAL
    ) {
        val pngBytes = ByteArrayOutputStream().use { salida ->
            Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888).apply {
                eraseColor(android.graphics.Color.rgb(33, 150, 243))
            }.compress(Bitmap.CompressFormat.PNG, 100, salida)
            salida.toByteArray()
        }
        val eventoConFotos = evento.copy(
            imagenes = listOf(
                ImagenDeGarantia(
                    id = "img-lista",
                    tipo = "evidencia",
                    descripcion = "",
                    subidaPor = "gabriel.roque",
                    creadaEn = instante,
                    url = "/garantias/f1/eventos/e1/imagenes/img-lista"
                ),
                ImagenDeGarantia(
                    id = "img-error",
                    tipo = "firma",
                    descripcion = "",
                    subidaPor = "gabriel.roque",
                    creadaEn = instante,
                    url = "/garantias/f1/eventos/e1/imagenes/img-error"
                )
            )
        )
        DetalleDeFolioContenido(
            state = DetalleDeFolioUiState(
                cargando = false,
                detalle = DetalleDelFolio(
                    folio = folioAbierto,
                    estado = EstadoDeLaLectura.DISPONIBLE,
                    detalle = detalleDisponible,
                    articulos = listOf(articuloDelFolio),
                    eventos = listOf(eventoConFotos),
                    comandosPendientes = 0,
                    fotosPendientes = 0
                ),
                imagenes = mapOf(
                    "img-lista" to EstadoDeImagen.Lista(pngBytes),
                    "img-error" to EstadoDeImagen.Error(TextosDeGarantias.ERROR_AL_CARGAR_IMAGEN)
                )
            ),
            onRecolectar = {},
            onEntregar = {},
            onRecargar = {},
            onAtras = {}
        )
    }

    @Test
    fun `detalle rechazado light normal`() = capture(
        name = "garantias_detalle_rechazado_light_1_0",
        dark = false,
        nivel = FontSizeLevel.NORMAL
    ) {
        DetalleDeFolioContenido(
            state = DetalleDeFolioUiState(
                cargando = false,
                detalle = DetalleDelFolio(
                    folio = folioRechazado,
                    estado = EstadoDeLaLectura.RECHAZADO,
                    comandosPendientes = 1,
                    fotosPendientes = 0,
                    motivo = "Sin permiso"
                )
            ),
            onRecolectar = {},
            onEntregar = {},
            onRecargar = {},
            onAtras = {}
        )
    }

    @Test
    fun `recoleccion sin acciones del servidor light normal`() = capture(
        name = "garantias_recoleccion_sin_acciones_light_1_0",
        dark = false,
        nivel = FontSizeLevel.NORMAL
    ) {
        RecoleccionContenido(
            state = RecoleccionUiState(
                cargando = false,
                etapa = "registrado",
                acciones = emptyList(),
                accionElegida = null,
                fotos = listOf(foto),
                ubicacion = ubicacion,
                pidiendoUbicacion = false
            ),
            onAccion = {},
            onTomarFoto = {},
            onQuitarFoto = {},
            onPedirUbicacion = {},
            onGuardar = {},
            onAtras = {}
        )
    }

    @Test
    fun `recoleccion con ubicacion`() = capture(
        name = "garantias_recoleccion_con_ubicacion_light_1_0",
        dark = false,
        nivel = FontSizeLevel.NORMAL
    ) {
        RecoleccionContenido(
            state = RecoleccionUiState(
                cargando = false,
                etapa = "registrado",
                articuloDescripcion = "ROPERO DE MADERA 3 PUERTAS",
                articuloClave = "ROP-3P-CAOBA",
                acciones = emptyList(),
                accionElegida = "recolectado",
                fotos = listOf(foto),
                ubicacion = ubicacion,
                pidiendoUbicacion = false
            ),
            onAccion = {},
            onTomarFoto = {},
            onQuitarFoto = {},
            onPedirUbicacion = {},
            onGuardar = {},
            onAtras = {}
        )
    }

    @Test
    fun `recoleccion sin ubicacion`() = capture(
        name = "garantias_recoleccion_sin_ubicacion_light_1_0",
        dark = false,
        nivel = FontSizeLevel.NORMAL
    ) {
        RecoleccionContenido(
            state = RecoleccionUiState(
                cargando = false,
                etapa = "registrado",
                articuloDescripcion = "ROPERO DE MADERA 3 PUERTAS",
                articuloClave = "ROP-3P-CAOBA",
                acciones = emptyList(),
                accionElegida = "recolectado",
                fotos = listOf(foto),
                ubicacion = null,
                pidiendoUbicacion = false
            ),
            onAccion = {},
            onTomarFoto = {},
            onQuitarFoto = {},
            onPedirUbicacion = {},
            onGuardar = {},
            onAtras = {}
        )
    }

    @Test
    fun `la fila de ubicacion en sus tres estados`() = capture(
        name = "garantias_ubicacion_estados_light_1_0"
    ) {
        androidx.compose.foundation.layout.Column(
            modifier = androidx.compose.ui.Modifier.padding(16.dp),
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(16.dp)
        ) {
            FilaDeUbicacion(ubicacion = null, pidiendo = true, onReintentar = {})
            FilaDeUbicacion(ubicacion = ubicacion, pidiendo = false, onReintentar = {})
            FilaDeUbicacion(
                ubicacion = null,
                pidiendo = false,
                onReintentar = {},
                onAbrirAjustes = {}
            )
        }
    }

    @Test
    fun `recoleccion con catalogo en toda la matriz`() = matrizDe(
        "garantias_recoleccion_con_catalogo"
    ) {
        // Una sola acción del servidor: el selector no se pinta.
        RecoleccionContenido(
            state = RecoleccionUiState(
                cargando = false,
                etapa = "pendiente_recoleccion",
                acciones = listOf(
                    AccionDeGarantia(etapaDestino = "recolectado", etiqueta = "Recolectar")
                ),
                accionElegida = "recolectado",
                fotos = emptyList(),
                ubicacion = null,
                pidiendoUbicacion = true
            ),
            onAccion = {},
            onTomarFoto = {},
            onQuitarFoto = {},
            onPedirUbicacion = {},
            onGuardar = {},
            onAtras = {}
        )
    }

    @Test
    fun `entrega sin ubicacion ni firma light normal`() = capture(
        name = "garantias_entrega_bloqueada_light_1_0",
        dark = false,
        nivel = FontSizeLevel.NORMAL
    ) {
        EntregaContenido(
            state = EntregaUiState(
                sePuedeEntregar = true,
                ubicacion = null,
                pidiendoUbicacion = false,
                tiempoAgotadoUbicacion = true,
                guardando = false
            ),
            onPedirUbicacion = {},
            onGuardar = {},
            onNoSePudoEntregar = {},
            onAtras = {}
        )
    }

    @Test
    fun `entrega con ubicacion y firma en toda la matriz`() = matrizDe(
        "garantias_entrega_listo"
    ) {
        EntregaContenido(
            state = EntregaUiState(
                sePuedeEntregar = true,
                ubicacion = ubicacion,
                pidiendoUbicacion = false,
                guardando = false
            ),
            onPedirUbicacion = {},
            onGuardar = {},
            onNoSePudoEntregar = {},
            onAtras = {}
        )
    }

    @Test
    fun `entrega de un folio de piso light normal`() = capture(
        name = "garantias_entrega_piso_light_1_0",
        dark = false,
        nivel = FontSizeLevel.NORMAL
    ) {
        // Piso: el servidor lista `entregar`, pero nunca se entrega a un cliente.
        EntregaContenido(
            state = EntregaUiState(
                sePuedeEntregar = false,
                ubicacion = ubicacion,
                pidiendoUbicacion = false,
                guardando = false
            ),
            onPedirUbicacion = {},
            onGuardar = {},
            onNoSePudoEntregar = {},
            onAtras = {}
        )
    }

    @Test
    fun `entrega fallo tecnico light normal`() = capture(
        name = "garantias_entrega_fallo_tecnico_light_1_0",
        dark = false,
        nivel = FontSizeLevel.NORMAL
    ) {
        EntregaContenido(
            state = EntregaUiState(
                sePuedeEntregar = true,
                ubicacion = ubicacion,
                pidiendoUbicacion = false,
                guardando = false,
                falloTecnico = true
            ),
            onPedirUbicacion = {},
            onGuardar = {},
            onNoSePudoEntregar = {},
            onAtras = {}
        )
    }
}
