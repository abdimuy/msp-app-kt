@file:Suppress("TooManyFunctions") // traductores por DTO del contrato v2.

package com.example.msp_app.feature.garantias.data.http

import com.example.msp_app.core.common.time.AppTime
import com.example.msp_app.feature.garantias.domain.model.AccionDisponible
import com.example.msp_app.feature.garantias.domain.model.ArticuloDeGarantia
import com.example.msp_app.feature.garantias.domain.model.CodigoEtiqueta
import com.example.msp_app.feature.garantias.domain.model.DetalleDeGarantia
import com.example.msp_app.feature.garantias.domain.model.DomicilioDeGarantia
import com.example.msp_app.feature.garantias.domain.model.EventoDeGarantia
import com.example.msp_app.feature.garantias.domain.model.FolioRemoto
import com.example.msp_app.feature.garantias.domain.model.HitoDeSeguimiento
import com.example.msp_app.feature.garantias.domain.model.ImagenDeGarantia
import com.example.msp_app.feature.garantias.domain.model.OrigenDeFolio
import com.example.msp_app.feature.garantias.domain.model.PasoApp
import com.example.msp_app.feature.garantias.domain.model.PasoDeRutaArticulo
import com.example.msp_app.feature.garantias.domain.model.RutaDeArticulo
import com.example.msp_app.feature.garantias.domain.model.SeguimientoDeGarantia
import com.example.msp_app.feature.garantias.domain.model.SiguientePaso
import com.example.msp_app.feature.garantias.domain.model.Ubicacion
import com.google.gson.annotations.SerializedName
import java.time.Instant

/**
 * La forma de `GET /v2/garantias/{id}` y su traducción al dominio.
 *
 * Los DTO son tolerantes a propósito: todos los campos son anulables y la
 * traducción pone el valor neutro cuando falta uno. Una respuesta incompleta no
 * debe tumbar la pantalla de detalle; la cola, en cambio, trata un detalle sin
 * el evento esperado como "todavía no", no como un id inventado (D4).
 *
 * Los nombres de las propiedades son camelCase y el nombre de cable va en
 * [SerializedName]: así el linter del repo no pelea con los `snake_case` del
 * contrato y la traducción se lee como una tabla.
 */
data class ListaDeGarantiasDto(
    @SerializedName("items") val items: List<GarantiaDto>? = null,
    @SerializedName("next_cursor") val nextCursor: String? = null,
    @SerializedName("has_more") val hasMore: Boolean? = null
)

data class DetalleDeGarantiaDto(
    @SerializedName("garantia") val garantia: GarantiaDto? = null,
    @SerializedName("eventos") val eventos: List<EventoDto>? = null
)

data class GarantiaDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("folio") val folio: String? = null,
    @SerializedName("origen") val origen: String? = null,
    @SerializedName("cliente_id") val clienteId: Int? = null,
    @SerializedName("cliente_nombre") val clienteNombre: String? = null,
    @SerializedName("venta_id") val ventaId: Int? = null,
    @SerializedName("estado_cuenta") val estadoCuenta: String? = null,
    @SerializedName("estado") val estado: String? = null,
    @SerializedName("description") val descripcion: String? = null,
    @SerializedName("vigencia_hasta") val vigenciaHasta: String? = null,
    @SerializedName("calle") val calle: String? = null,
    @SerializedName("numero_exterior") val numeroExterior: String? = null,
    @SerializedName("colonia") val colonia: String? = null,
    @SerializedName("localidad") val localidad: String? = null,
    @SerializedName("ciudad") val ciudad: String? = null,
    @SerializedName("codigo_postal") val codigoPostal: String? = null,
    @SerializedName("gps_lat") val gpsLat: Double? = null,
    @SerializedName("gps_lon") val gpsLon: Double? = null,
    @SerializedName("abierto_por") val abiertoPor: String? = null,
    @SerializedName("cerrado_en") val cerradoEn: String? = null,
    @SerializedName("created_at") val creadoEn: String? = null,
    @SerializedName("updated_at") val actualizadoEn: String? = null,
    @SerializedName("articulos") val articulos: List<ArticuloDto>? = null,
    @SerializedName("seguimiento") val seguimiento: SeguimientoDto? = null,
    @SerializedName("acciones_disponibles")
    val accionesDisponibles: List<AccionDisponibleDto>? = null,
    @SerializedName("venta_por_vincular") val ventaPorVincular: Boolean? = null,
    @SerializedName("venta_folio_capturado") val ventaFolioCapturado: String? = null
)

data class ArticuloDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("garantia_id") val garantiaId: String? = null,
    @SerializedName("rol") val rol: String? = null,
    @SerializedName("reemplaza_a") val reemplazaA: String? = null,
    @SerializedName("articulo_id") val articuloId: Int? = null,
    @SerializedName("clave") val clave: String? = null,
    @SerializedName("description") val descripcion: String? = null,
    @SerializedName("ruta") val ruta: String? = null,
    @SerializedName("etapa") val etapa: String? = null,
    @SerializedName("ubicacion") val ubicacion: String? = null,
    @SerializedName("dictamen") val dictamen: String? = null,
    @SerializedName("desenlace") val desenlace: String? = null,
    @SerializedName("cerrado_en") val cerradoEn: String? = null,
    @SerializedName("created_at") val creadoEn: String? = null,
    @SerializedName("updated_at") val actualizadoEn: String? = null,
    @SerializedName("ruta_articulo") val rutaArticulo: RutaArticuloDto? = null,
    @SerializedName("siguiente_paso") val siguientePaso: SiguientePasoDto? = null,
    @SerializedName("acciones_disponibles")
    val accionesDisponibles: List<AccionDisponibleDto>? = null
)

data class EventoDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("garantia_id") val garantiaId: String? = null,
    @SerializedName("articulo_ref") val articuloRef: String? = null,
    @SerializedName("tipo") val tipo: String? = null,
    @SerializedName("description") val descripcion: String? = null,
    @SerializedName("etiqueta") val etiqueta: String? = null,
    @SerializedName("detalle") val detalle: String? = null,
    @SerializedName("etapa_desde") val etapaDesde: String? = null,
    @SerializedName("etapa_hasta") val etapaHasta: String? = null,
    @SerializedName("usuario") val usuario: String? = null,
    @SerializedName("rol_decisor") val rolDecisor: String? = null,
    @SerializedName("gps_lat") val gpsLat: Double? = null,
    @SerializedName("gps_lon") val gpsLon: Double? = null,
    @SerializedName("created_at") val creadoEn: String? = null,
    @SerializedName("device_created_at") val deviceCreatedAt: String? = null,
    @SerializedName("clave_idempotencia") val claveIdempotencia: String? = null,
    @SerializedName("distancia_entrega_m") val distanciaEntregaM: Double? = null,
    @SerializedName("auditoria_gps") val auditoriaGps: String? = null,
    @SerializedName("motivo") val motivo: String? = null,
    @SerializedName("imagenes") val imagenes: List<ImagenDto>? = null
)

data class ImagenDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("tipo") val tipo: String? = null,
    @SerializedName("descripcion") val descripcion: String? = null,
    @SerializedName("subida_por") val subidaPor: String? = null,
    @SerializedName("created_at") val creadaEn: String? = null,
    @SerializedName("url") val url: String? = null
)

data class CodigoEtiquetaDto(
    @SerializedName("codigo") val codigo: String? = null,
    @SerializedName("etiqueta") val etiqueta: String? = null
)

data class PasoAppDto(
    @SerializedName("numero") val numero: Int? = null,
    @SerializedName("etiqueta") val etiqueta: String? = null
)

data class SiguientePasoDto(
    @SerializedName("accion") val accion: String? = null,
    @SerializedName("etiqueta") val etiqueta: String? = null,
    @SerializedName("articulo_id") val articuloId: String? = null,
    @SerializedName("etapa_destino") val etapaDestino: String? = null
)

/**
 * Una entrada de `acciones_disponibles` (folio o artículo). `etapa_destino`
 * sólo viene con `avanzar_articulo`.
 */
data class AccionDisponibleDto(
    @SerializedName("accion") val accion: String? = null,
    @SerializedName("etiqueta") val etiqueta: String? = null,
    @SerializedName("etapa_destino") val etapaDestino: String? = null
)

data class HitoDto(
    @SerializedName("codigo") val codigo: String? = null,
    @SerializedName("etiqueta") val etiqueta: String? = null,
    @SerializedName("fecha") val fecha: String? = null,
    @SerializedName("estado") val estado: String? = null
)

data class SeguimientoDto(
    @SerializedName("fase") val fase: Int? = null,
    @SerializedName("fase_etiqueta") val faseEtiqueta: String? = null,
    @SerializedName("en_fase_desde") val enFaseDesde: String? = null,
    @SerializedName("dias_en_fase") val diasEnFase: Int? = null,
    @SerializedName("detenido") val detenido: Boolean? = null,
    @SerializedName("umbral_dias") val umbralDias: Int? = null,
    @SerializedName("ultimo_movimiento") val ultimoMovimiento: String? = null,
    @SerializedName("dias_sin_movimiento") val diasSinMovimiento: Int? = null,
    @SerializedName("siguiente_paso") val siguientePaso: SiguientePasoDto? = null,
    @SerializedName("grupo_app") val grupoApp: CodigoEtiquetaDto? = null,
    @SerializedName("paso_app") val pasoApp: PasoAppDto? = null,
    @SerializedName("articulo_principal") val articuloPrincipal: String? = null,
    @SerializedName("hitos") val hitos: List<HitoDto>? = null
)

data class PasoRutaArticuloDto(
    @SerializedName("codigo") val codigo: String? = null,
    @SerializedName("etiqueta") val etiqueta: String? = null,
    @SerializedName("fecha") val fecha: String? = null,
    @SerializedName("estado") val estado: String? = null
)

data class RutaArticuloDto(
    @SerializedName("tipo") val tipo: String? = null,
    @SerializedName("tipo_etiqueta") val tipoEtiqueta: String? = null,
    @SerializedName("pasos") val pasos: List<PasoRutaArticuloDto>? = null
)

/** Traduce un elemento de `GET /v2/garantias` al modelo remoto de bandeja. */
fun GarantiaDto.toFolioRemoto(): FolioRemoto = FolioRemoto(
    id = id.orEmpty(),
    folio = folio.orEmpty(),
    origen = origenDe(origen),
    clienteId = clienteId,
    clienteNombre = clienteNombre,
    ventaId = ventaId,
    estado = estado.orEmpty(),
    abiertoPor = abiertoPor.orEmpty(),
    creadoEn = creadoEn.aInstant(),
    actualizadoEn = actualizadoEn.aInstant(),
    seguimiento = seguimiento?.toDomain(),
    accionesDisponibles = accionesDisponibles.aDominio(),
    ventaPorVincular = ventaPorVincular == true
)

/** Traduce la respuesta del detalle al modelo de dominio de sólo lectura. */
fun DetalleDeGarantiaDto.toDomain(): DetalleDeGarantia {
    val folio = requireNotNull(garantia) { "la respuesta del detalle no trae el folio" }
    return DetalleDeGarantia(
        id = folio.id.orEmpty(),
        folio = folio.folio.orEmpty(),
        origen = origenDe(folio.origen),
        clienteId = folio.clienteId,
        clienteNombre = folio.clienteNombre,
        ventaId = folio.ventaId,
        estadoCuenta = folio.estadoCuenta,
        estado = folio.estado.orEmpty(),
        descripcion = folio.descripcion.orEmpty(),
        vigenciaHasta = AppTime.parseWireDateOrNull(folio.vigenciaHasta),
        domicilio = folio.aDomicilio(),
        ubicacionDelDomicilio = Ubicacion.de(folio.gpsLat, folio.gpsLon),
        abiertoPor = folio.abiertoPor.orEmpty(),
        cerradoEn = AppTime.parseWireFormatOrNull(folio.cerradoEn),
        creadoEn = folio.creadoEn.aInstant(),
        actualizadoEn = folio.actualizadoEn.aInstant(),
        articulos = folio.articulos.orEmpty().map { it.toDomain() },
        eventos = eventos.orEmpty().map { it.toDomain() },
        seguimiento = folio.seguimiento?.toDomain(),
        accionesDisponibles = folio.accionesDisponibles.aDominio(),
        ventaPorVincular = folio.ventaPorVincular == true,
        ventaFolioCapturado = folio.ventaFolioCapturado?.takeIf { it.isNotBlank() }
    )
}

private fun GarantiaDto.aDomicilio(): DomicilioDeGarantia? = DomicilioDeGarantia(
    calle = calle.orEmpty(),
    numeroExterior = numeroExterior.orEmpty(),
    colonia = colonia.orEmpty(),
    localidad = localidad.orEmpty(),
    ciudad = ciudad.orEmpty(),
    codigoPostal = codigoPostal.orEmpty()
).takeUnless { it.estaVacio }

private fun ArticuloDto.toDomain(): ArticuloDeGarantia = ArticuloDeGarantia(
    id = id.orEmpty(),
    rol = rol.orEmpty(),
    reemplazaA = reemplazaA,
    articuloId = articuloId,
    clave = clave.orEmpty(),
    descripcion = descripcion.orEmpty(),
    ruta = ruta,
    etapa = etapa.orEmpty(),
    ubicacion = ubicacion.orEmpty(),
    dictamen = dictamen,
    desenlace = desenlace,
    cerradoEn = AppTime.parseWireFormatOrNull(cerradoEn),
    creadoEn = creadoEn.aInstant(),
    actualizadoEn = actualizadoEn.aInstant(),
    rutaArticulo = rutaArticulo?.toDomain(),
    siguientePaso = siguientePaso?.toDomain(),
    accionesDisponibles = accionesDisponibles.aDominio()
)

private fun EventoDto.toDomain(): EventoDeGarantia = EventoDeGarantia(
    id = id.orEmpty(),
    articuloRef = articuloRef,
    tipo = tipo.orEmpty(),
    descripcion = descripcion.orEmpty(),
    etiqueta = etiqueta?.takeIf { it.isNotBlank() },
    detalle = detalle?.takeIf { it.isNotBlank() },
    etapaDesde = etapaDesde,
    etapaHasta = etapaHasta,
    usuario = usuario.orEmpty(),
    rolDecisor = rolDecisor,
    ubicacion = Ubicacion.de(gpsLat, gpsLon),
    creadoEn = creadoEn.aInstant(),
    deviceCreatedAt = deviceCreatedAt.aInstant(),
    claveIdempotencia = claveIdempotencia.orEmpty(),
    distanciaEntregaM = distanciaEntregaM,
    auditoriaGps = auditoriaGps,
    motivo = motivo,
    imagenes = imagenes.orEmpty().map { it.toDomain() }
)

private fun SeguimientoDto.toDomain(): SeguimientoDeGarantia = SeguimientoDeGarantia(
    fase = fase,
    faseEtiqueta = faseEtiqueta.orEmpty(),
    enFaseDesde = AppTime.parseWireFormatOrNull(enFaseDesde),
    diasEnFase = diasEnFase ?: 0,
    detenido = detenido ?: false,
    umbralDias = umbralDias ?: 0,
    ultimoMovimiento = AppTime.parseWireFormatOrNull(ultimoMovimiento),
    diasSinMovimiento = diasSinMovimiento ?: 0,
    siguientePaso = siguientePaso?.toDomain(),
    grupoApp = grupoApp?.let { CodigoEtiqueta(it.codigo.orEmpty(), it.etiqueta.orEmpty()) },
    pasoApp = pasoApp?.let { PasoApp(it.numero ?: 0, it.etiqueta.orEmpty()) },
    articuloPrincipal = articuloPrincipal,
    hitos = hitos.orEmpty().map {
        HitoDeSeguimiento(
            codigo = it.codigo.orEmpty(),
            etiqueta = it.etiqueta.orEmpty(),
            fecha = AppTime.parseWireFormatOrNull(it.fecha),
            estado = it.estado.orEmpty()
        )
    }
)

private fun SiguientePasoDto.toDomain(): SiguientePaso = SiguientePaso(
    accion = accion.orEmpty(),
    etiqueta = etiqueta.orEmpty(),
    articuloId = articuloId,
    etapaDestino = etapaDestino
)

/**
 * Lista ausente (servidor viejo) = lista vacía. Una entrada sin `accion` no
 * dice qué comando es y se descarta: no se ofrece un botón sin nombre.
 */
private fun List<AccionDisponibleDto>?.aDominio(): List<AccionDisponible> = orEmpty()
    .filter { !it.accion.isNullOrBlank() }
    .map {
        AccionDisponible(
            accion = it.accion.orEmpty(),
            etiqueta = it.etiqueta.orEmpty(),
            etapaDestino = it.etapaDestino?.takeIf(String::isNotBlank)
        )
    }

private fun RutaArticuloDto.toDomain(): RutaDeArticulo = RutaDeArticulo(
    tipo = tipo.orEmpty(),
    tipoEtiqueta = tipoEtiqueta.orEmpty(),
    pasos = pasos.orEmpty().map {
        PasoDeRutaArticulo(
            codigo = it.codigo.orEmpty(),
            etiqueta = it.etiqueta.orEmpty(),
            fecha = AppTime.parseWireFormatOrNull(it.fecha),
            estado = it.estado.orEmpty()
        )
    }
)

private fun ImagenDto.toDomain(): ImagenDeGarantia = ImagenDeGarantia(
    id = id.orEmpty(),
    tipo = tipo.orEmpty(),
    descripcion = descripcion.orEmpty(),
    subidaPor = subidaPor.orEmpty(),
    creadaEn = creadaEn.aInstant(),
    url = url.orEmpty()
)

/**
 * El servidor sólo publica `piso` y `cliente`. Cualquier otro literal cae en
 * [OrigenDeFolio.PISO] para que la pantalla no reviente; la cola nunca usa este
 * campo para decidir una transición, así que el valor neutro no escribe nada.
 */
private fun origenDe(valor: String?): OrigenDeFolio =
    OrigenDeFolio.entries.firstOrNull { it.wireValue == valor } ?: OrigenDeFolio.PISO

/** Una fecha del servidor ausente o ilegible no debe tumbar el detalle. */
private fun String?.aInstant(): Instant = AppTime.parseWireFormatOrNull(this) ?: Instant.EPOCH
