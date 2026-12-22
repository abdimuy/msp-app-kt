package com.example.msp_app.feature.garantias.domain

import com.example.msp_app.feature.garantias.domain.model.AccionDisponible
import com.example.msp_app.feature.garantias.domain.model.AccionesDelServidor
import com.example.msp_app.feature.garantias.domain.model.ComandoDeGarantia
import com.example.msp_app.feature.garantias.domain.model.EstadoDeComando
import com.example.msp_app.feature.garantias.domain.model.EstadoLocalDeFolio
import com.example.msp_app.feature.garantias.domain.model.FolioSeguido
import com.example.msp_app.feature.garantias.domain.model.OperacionDeGarantia
import com.example.msp_app.feature.garantias.domain.model.OrigenDeFolio

/**
 * "Recolectar" sobre un artículo que el servidor **todavía no conoce**: el
 * cobrador abrió el folio en casa del cliente sin señal y se lleva el artículo
 * en ese momento.
 *
 * ## Por qué aquí sí se decide sin la lista del servidor
 *
 * En cualquier otro caso "Recolectar" sale sólo de las `acciones_disponibles`
 * del artículo. Aquí no hay lista: el `agregar_articulo` sigue en la cola. Pero
 * el estado en el que llegará el avance **es conocido**: la cola manda por `ID`
 * y el avance se encola detrás del `abrir` y del `agregar`, así que el
 * servidor lo recibe con el folio de cliente `abierto` y el artículo recién
 * `registrado`. Para ese estado exacto el contrato garantiza
 * `{avanzar_articulo, "Recolectar", etapa_destino: recolectado}` ("Recolectar
 * en domicilio"). No se adivina una regla: se repite la del contrato para el
 * único estado posible.
 *
 * Por eso las condiciones son estrictas y todas a la vez:
 * - el folio es de **cliente** (uno de piso no se recolecta en domicilio) y no
 *   fue rechazado;
 * - si ya se leyó el folio del servidor, sigue `abierto` o `en_proceso`;
 * - el `agregar_articulo` del artículo sigue **pendiente**: nadie más pudo
 *   tocar un artículo que el servidor no ha visto;
 * - no hay ya un avance de ese artículo en la cola, en ningún estado;
 * - nada del folio está detenido ni rechazado: el avance quedaría atrás de un
 *   envío que no sale.
 *
 * Cualquier otro caso espera la lista del servidor. Si el servidor rechazara
 * el avance de todos modos, el rechazo se ve en el detalle con "Descartar"; no
 * se reintenta.
 */
object RecoleccionRecienAbierta {

    /** La acción que el contrato publica para el artículo `registrado` de un folio de cliente. */
    val ACCION: AccionDisponible = AccionDisponible(
        accion = AccionesDelServidor.AVANZAR_ARTICULO,
        etiqueta = "Recolectar",
        etapaDestino = "recolectado"
    )

    private val ESTADOS_DEL_FOLIO_QUE_ADMITEN = setOf("abierto", "en_proceso")
    private val SIN_SALIDA = setOf(EstadoDeComando.DETENIDO, EstadoDeComando.RECHAZADO)

    /**
     * Los `agregar_articulo` del folio que el servidor todavía no recibió: son
     * los artículos que sólo existen en este teléfono.
     */
    fun articulosSinEnviar(comandos: List<ComandoDeGarantia>): List<ComandoDeGarantia> =
        comandos.filter {
            it.operacion == OperacionDeGarantia.AGREGAR_ARTICULO &&
                it.estado == EstadoDeComando.PENDIENTE &&
                it.articuloRef != null
        }

    /**
     * Hay un avance de [articuloRef] que todavía puede salir: pendiente, o
     * detenido esperando "Reintentar" ([SalidaDeComandos.reintentables]). Uno
     * detenido detrás de un rechazo no cuenta: su única salida es "Descartar".
     * Mientras exista uno que sí puede salir, no se ofrece otro.
     */
    fun hayAvanceEnCola(comandos: List<ComandoDeGarantia>, articuloRef: String): Boolean {
        val reintentables = SalidaDeComandos.reintentables(comandos).map { it.id }.toSet()
        return comandos.any {
            it.operacion == OperacionDeGarantia.AVANZAR_ARTICULO &&
                it.articuloRef == articuloRef &&
                (it.estado == EstadoDeComando.PENDIENTE || it.id in reintentables)
        }
    }

    /**
     * La acción de recolección para el artículo [articuloRef], o `null` si no
     * se cumplen todas las condiciones de arriba. [estadoRemotoDelFolio] es el
     * `estado` del último detalle leído, o `null` si no se pudo leer.
     */
    fun accionPara(
        folio: FolioSeguido,
        comandos: List<ComandoDeGarantia>,
        articuloRef: String,
        estadoRemotoDelFolio: String?
    ): AccionDisponible? {
        val admite = folio.origen == OrigenDeFolio.CLIENTE &&
            folio.estadoLocal != EstadoLocalDeFolio.RECHAZADO &&
            (estadoRemotoDelFolio == null || estadoRemotoDelFolio in ESTADOS_DEL_FOLIO_QUE_ADMITEN) &&
            articulosSinEnviar(comandos).any { it.articuloRef == articuloRef } &&
            comandos.none {
                it.operacion == OperacionDeGarantia.AVANZAR_ARTICULO && it.articuloRef == articuloRef
            } &&
            comandos.none { it.estado in SIN_SALIDA }
        return if (admite) ACCION else null
    }
}
