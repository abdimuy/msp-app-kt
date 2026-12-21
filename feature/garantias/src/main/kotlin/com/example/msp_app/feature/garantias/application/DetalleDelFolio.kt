package com.example.msp_app.feature.garantias.application

import com.example.msp_app.feature.garantias.domain.model.ArticuloDeGarantia
import com.example.msp_app.feature.garantias.domain.model.DetalleDeGarantia
import com.example.msp_app.feature.garantias.domain.model.EstadoLocalDeFolio
import com.example.msp_app.feature.garantias.domain.model.EventoDeGarantia
import com.example.msp_app.feature.garantias.domain.model.FolioSeguido
import com.example.msp_app.feature.garantias.domain.model.OperacionDeGarantia

/**
 * Un folio en la bandeja de "mis folios".
 *
 * El API no filtra por usuario, así que la bandeja son los folios que este
 * teléfono abrió (`garantia_folios_seguidos`) y no una consulta al servidor
 * (D5). Los contadores le dicen al cobrador cuánto falta por salir; el folio
 * completo se lee al abrirlo.
 */
data class FolioEnBandeja(
    val folio: FolioSeguido,
    val comandosPendientes: Int,
    val fotosPendientes: Int,
    val ultimoError: String?,
    val folioLegible: String? = null,
    val estadoRemoto: String? = null,
    val comandosDetenidos: Int = 0,
    val clienteNombre: String? = null,
    val grupoApp: String? = null,
    val articuloPrincipal: String? = null
) {
    val tienePendientes: Boolean
        get() = comandosPendientes > 0 || fotosPendientes > 0

    val tieneProblema: Boolean
        get() = comandosDetenidos > 0 || ultimoError != null || rechazado

    val rechazado: Boolean
        get() = folio.estadoLocal == EstadoLocalDeFolio.RECHAZADO

    val pendienteDeEnvio: Boolean
        get() = folio.estadoLocal == EstadoLocalDeFolio.PENDIENTE_ENVIO
}

/** Un artículo del folio con su referencia **local**, si este teléfono la conoce. */
data class ArticuloDelFolio(
    val remoto: ArticuloDeGarantia,
    val articuloRef: String?
) {
    /** Sólo se ofrece avanzar si hay referencia local y el API declaró `avanzar_articulo`. */
    val sePuedeRecolectar: Boolean
        get() = articuloRef != null && remoto.accionesDeAvance.isNotEmpty()

    /** La etiqueta publicada por el servidor cuando hay una sola acción de avance disponible. */
    val etiquetaDeAccion: String?
        get() = remoto.accionesDeAvance.singleOrNull()?.etiqueta
}

/**
 * Un comando que quedó detrás de un rechazo y ya no puede viajar.
 *
 * [motivo] es el texto corto que se guardó al detenerlo ("Apertura rechazada",
 * "Artículo rechazado"), no el `detail` largo del servidor.
 */
data class ComandoDetenido(
    val operacion: OperacionDeGarantia,
    val motivo: String
)

/** De dónde salió lo que la pantalla puede pintar. */
enum class EstadoDeLaLectura {
    /** El servidor respondió: hay folio completo con su línea de tiempo. */
    DISPONIBLE,

    /** No hay señal y el folio ya se envió: se muestran los pendientes locales. */
    SIN_SENAL,

    /** El servidor no permite leer este folio con la sesión actual (401/403). */
    SIN_PERMISO,

    /** `abrir_folio` todavía no respondió: todavía no existe del lado del servidor. */
    PENDIENTE_ENVIO,

    /** `abrir_folio` recibió un rechazo definitivo. */
    RECHAZADO,

    /** La referencia local no existe en este teléfono. */
    NO_ENCONTRADO
}

/**
 * El folio tal como lo puede pintar la pantalla de detalle.
 *
 * [detalle] viene del servidor y puede ser `null` cuando todavía no hay qué
 * leer (pendiente de envío, sin señal, rechazado). Los contadores de pendientes
 * siempre están: son la memoria del teléfono y no dependen de la red.
 */
data class DetalleDelFolio(
    val folio: FolioSeguido?,
    val estado: EstadoDeLaLectura,
    val comandosPendientes: Int = 0,
    val fotosPendientes: Int = 0,
    val motivo: String? = null,
    val detalle: DetalleDeGarantia? = null,
    val articulos: List<ArticuloDelFolio> = emptyList(),
    val eventos: List<EventoDeGarantia> = emptyList(),
    val detenidos: List<ComandoDetenido> = emptyList(),
    val rechazados: List<ComandoDetenido> = emptyList(),
    val soloRemoto: Boolean = false,
    val entregaPendiente: Boolean = false
) {
    val tienePendientes: Boolean
        get() = comandosPendientes > 0 || fotosPendientes > 0

    val tieneRechazados: Boolean
        get() = estado == EstadoDeLaLectura.RECHAZADO || rechazados.isNotEmpty()

    val tieneFolioLocal: Boolean
        get() = folio != null && !soloRemoto

    val sePuedeEntregar: Boolean
        get() = tieneFolioLocal &&
            !entregaPendiente &&
            estado != EstadoDeLaLectura.RECHAZADO &&
            detalle?.estaCerrado != true &&
            detalle?.seguimiento?.siguientePaso?.accion == ACCION_ENTREGAR

    companion object {
        private const val ACCION_ENTREGAR = "entregar"

        fun noEncontrado(): DetalleDelFolio =
            DetalleDelFolio(folio = null, estado = EstadoDeLaLectura.NO_ENCONTRADO)
    }
}
