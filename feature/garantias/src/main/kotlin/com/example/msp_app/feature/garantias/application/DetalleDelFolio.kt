package com.example.msp_app.feature.garantias.application

import com.example.msp_app.feature.garantias.domain.ReglasDeEntrega
import com.example.msp_app.feature.garantias.domain.model.AccionDisponible
import com.example.msp_app.feature.garantias.domain.model.AccionesDelServidor
import com.example.msp_app.feature.garantias.domain.model.ArticuloDeGarantia
import com.example.msp_app.feature.garantias.domain.model.DetalleDeGarantia
import com.example.msp_app.feature.garantias.domain.model.EstadoLocalDeFolio
import com.example.msp_app.feature.garantias.domain.model.EventoDeGarantia
import com.example.msp_app.feature.garantias.domain.model.FolioSeguido
import com.example.msp_app.feature.garantias.domain.model.OperacionDeGarantia
import com.example.msp_app.feature.garantias.domain.model.OrigenDeFolio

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
    val articuloPrincipal: String? = null,
    val detenidoRemoto: Boolean = false
) {
    val tienePendientes: Boolean
        get() = comandosPendientes > 0 || fotosPendientes > 0

    /**
     * Un envío **de este teléfono** que no llegó: un comando detenido, un
     * rechazo del servidor o el `abrir` rechazado. Sólo el teléfono sabe esto;
     * es lo que alimenta el aviso de "envíos detenidos".
     *
     * [detenidoRemoto] (`seguimiento.detenido` del servidor) **no** entra: dice
     * que el folio lleva días en su etapa, no que un envío haya fallado.
     * Mezclarlos ponía en el aviso folios que no tenían nada que reintentar ni
     * que descartar.
     */
    val tieneProblema: Boolean
        get() = comandosDetenidos > 0 || ultimoError != null || rechazado

    val rechazado: Boolean
        get() = folio.estadoLocal == EstadoLocalDeFolio.RECHAZADO

    val pendienteDeEnvio: Boolean
        get() = folio.estadoLocal == EstadoLocalDeFolio.PENDIENTE_ENVIO
}

/**
 * Un artículo del folio con su referencia **local**, si este teléfono la conoce.
 *
 * [soloEnElTelefono] marca un artículo cuyo `agregar_articulo` sigue en la cola:
 * [remoto] se armó con lo que el cobrador capturó, no con lo que dijo el
 * servidor. [recoleccionRecienAbierta] es la única acción que se le ofrece, y
 * sólo cuando [com.example.msp_app.feature.garantias.domain.RecoleccionRecienAbierta]
 * la admite.
 *
 * [avanceEnCola] dice que este teléfono ya tiene un avance del artículo
 * pendiente o detenido. La lista del servidor no lo sabe: mientras ese avance no
 * llegue, el servidor sigue ofreciendo "Recolectar" para la etapa vieja.
 */
data class ArticuloDelFolio(
    val remoto: ArticuloDeGarantia,
    val articuloRef: String?,
    val soloEnElTelefono: Boolean = false,
    val recoleccionRecienAbierta: AccionDisponible? = null,
    val avanceEnCola: Boolean = false
) {
    /**
     * Las acciones de recolección en campo para este artículo: las que el
     * servidor lista en `acciones_disponibles` o, para un artículo que el
     * servidor todavía no conoce, la de [recoleccionRecienAbierta]. Ninguna si
     * ya hay un avance suyo en la cola ([avanceEnCola]): un segundo avance
     * llegaría sobre la etapa ya cambiada y el servidor lo rechazaría.
     */
    val accionesDeRecoleccion: List<AccionDisponible>
        get() = if (avanceEnCola) {
            emptyList()
        } else {
            remoto.accionesDeRecoleccion.ifEmpty { listOfNotNull(recoleccionRecienAbierta) }
        }

    /** La primera acción de [accionesDeRecoleccion], o `null` si no hay ninguna. */
    val recoleccion: AccionDisponible?
        get() = accionesDeRecoleccion.firstOrNull()

    /**
     * "Recolectar" se ofrece sólo si hay acción de recolección **y** el
     * teléfono tiene la referencia local con la que se encoló (el comando
     * `avanzar` se enlaza a esa referencia, D4). La etapa nunca se deduce acá.
     */
    val sePuedeRecolectar: Boolean
        get() = articuloRef != null && recoleccion != null
}

/**
 * Un comando que no llegó al servidor, con el motivo que se le muestra al
 * cobrador.
 *
 * En [DetalleDelFolio.detenidos], [motivo] es el texto corto que se guardó al
 * detenerlo ("Intentos agotados"). En [DetalleDelFolio.rechazados] es el
 * `detail` del servidor para el comando rechazado, y el motivo de detención
 * ("Apertura rechazada") para los que se quedaron detrás de él.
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
 *
 * [detenidos] son los que "Reintentar" devuelve a la cola; [rechazados] son los
 * que el servidor rechazó (primero) y los que dependen de ellos, que sólo se
 * pueden descartar. Las dos listas salen de `SalidaDeComandos` y no se cruzan.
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
    val soloRemoto: Boolean = false,
    val rechazados: List<ComandoDetenido> = emptyList(),
    val entregaEnCola: Boolean = false,
    val vinculacionEnCola: Boolean = false
) {
    val tienePendientes: Boolean
        get() = comandosPendientes > 0 || fotosPendientes > 0

    val tieneFolioLocal: Boolean
        get() = folio != null && !soloRemoto

    /**
     * "Entregar" (y "No se pudo entregar") sólo si el servidor lista `entregar`
     * en las acciones del folio **y** el folio es de cliente: uno de piso nunca
     * se entrega a un cliente. `siguiente_paso` es sólo la sugerencia, no la
     * lista de lo permitido (contrato, punto 6).
     */
    val sePuedeEntregar: Boolean
        get() = tieneFolioLocal &&
            estado != EstadoDeLaLectura.RECHAZADO &&
            ReglasDeEntrega.seOfreceEntregar(detalle)

    /**
     * El botón "Entregar" del detalle: [sePuedeEntregar] y además ninguna
     * entrega del folio en la cola ([entregaEnCola], pendiente o detenida). El
     * servidor sigue listando `entregar` hasta que esa entrega llegue; ofrecerla
     * otra vez haría firmar al cliente para nada. `EntregarGarantia` lo vuelve a
     * revisar como última puerta.
     */
    val seOfreceEntregar: Boolean
        get() = sePuedeEntregar && !entregaEnCola

    /**
     * El folio no tiene venta todavía. Con el detalle del servidor, es lo que
     * éste dice (`venta_por_vincular`); mientras no hay detalle (sin señal o
     * sin enviar), un folio de cliente abierto sin `venta_id` ni folio de venta.
     */
    val ventaPorVincular: Boolean
        get() = detalle?.ventaPorVincular
            ?: (
                folio != null &&
                    folio.origen == OrigenDeFolio.CLIENTE &&
                    folio.ventaId == null &&
                    folio.ventaFolio == null &&
                    folio.estadoLocal != EstadoLocalDeFolio.RECHAZADO
                )

    /**
     * "Vincular venta" sólo si el servidor lo lista en `acciones_disponibles`
     * (el teléfono no decide si el folio admite vinculación), el folio es de
     * este teléfono y se leyó del servidor: elegir la venta necesita su lista.
     */
    val sePuedeVincular: Boolean
        get() = tieneFolioLocal &&
            estado == EstadoDeLaLectura.DISPONIBLE &&
            detalle?.admite(AccionesDelServidor.VINCULAR_VENTA) == true

    /** [sePuedeVincular] y ninguna vinculación del folio en la cola. */
    val seOfreceVincular: Boolean
        get() = sePuedeVincular && !vinculacionEnCola

    companion object {
        fun noEncontrado(): DetalleDelFolio =
            DetalleDelFolio(folio = null, estado = EstadoDeLaLectura.NO_ENCONTRADO)
    }
}
