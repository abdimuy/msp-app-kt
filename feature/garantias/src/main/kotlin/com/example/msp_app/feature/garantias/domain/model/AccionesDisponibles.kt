package com.example.msp_app.feature.garantias.domain.model

/**
 * Un comando que el servidor acepta **ahora** sobre un folio o un artículo
 * (`acciones_disponibles`, punto 6 del contrato de garantías).
 *
 * La lista del servidor es la única fuente de qué botón se ofrece: una acción
 * viene si y sólo si su comando la aceptaría por reglas de estado. No filtra por
 * permiso. [etapaDestino] sólo viene con `avanzar_articulo`.
 *
 * Un servidor viejo que no manda la lista equivale a lista vacía: el teléfono no
 * ofrece el botón en vez de inventar la regla.
 */
data class AccionDisponible(
    val accion: String,
    val etiqueta: String,
    val etapaDestino: String? = null
)

/** Los literales de `acciones_disponibles` que el teléfono usa. */
object AccionesDelServidor {
    /** Acción de artículo: avanzar a `etapa_destino`. */
    const val AVANZAR_ARTICULO: String = "avanzar_articulo"

    /** Acción de folio: entregar al cliente. */
    const val ENTREGAR: String = "entregar"

    /** Acción de folio: ligar a una venta un folio que se abrió sin ella. */
    const val VINCULAR_VENTA: String = "vincular_venta"

    /**
     * Las etapas destino que el cobrador hace en campo al recolectar.
     *
     * Sólo `recolectado` ("Recolectar"): es la única transición que ocurre en el
     * domicilio del cliente con el artículo en la mano (brief de la tarea 11,
     * D5.2: "`etapa_destino=recolectado`"). `pendiente_recoleccion`
     * ("Programar recolección") es agenda de la oficina y todo lo que sigue a
     * `recolectado` ("Recibir en revisión", "Marcar reparado"…) ocurre en la
     * oficina, el taller o el proveedor.
     */
    val ETAPAS_DE_RECOLECCION: Set<String> = setOf("recolectado")
}

/**
 * Las entradas `avanzar_articulo` de [acciones] cuyo destino es una etapa de
 * recolección en campo. Es lo único que el teléfono ofrece como "Recolectar".
 */
fun accionesDeRecoleccion(acciones: List<AccionDisponible>): List<AccionDisponible> =
    acciones.filter {
        it.accion == AccionesDelServidor.AVANZAR_ARTICULO &&
            it.etapaDestino in AccionesDelServidor.ETAPAS_DE_RECOLECCION
    }
