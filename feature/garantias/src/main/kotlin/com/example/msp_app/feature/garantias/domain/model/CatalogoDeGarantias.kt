package com.example.msp_app.feature.garantias.domain.model

import java.time.Instant

/**
 * Una acción que el servidor declara válida para una etapa y un origen.
 *
 * [etapaDestino] es el literal que viaja en `etapa_destino` al avanzar el
 * artículo. [etiqueta] es la etiqueta de esa etapa en `etapas_detalle`
 * ("Recolectado", "En revisión"). El teléfono **no** deduce la acción a partir
 * de la etapa actual: la lee de la tabla que publica el servidor (D2).
 */
data class AccionDeGarantia(
    val etapaDestino: String,
    val etiqueta: String
)

/** La llave con la que el catálogo agrupa las acciones. */
data class EtapaYOrigen(
    val etapa: String,
    val origen: OrigenDeFolio
)

/** Un motivo del catálogo `motivos_no_entrega` para registrar entrega fallida. */
data class MotivoNoEntrega(
    val codigo: String,
    val etiqueta: String
)

/**
 * El catálogo que publica el servidor (`GET /v2/garantias/catalogos`), copiado
 * al teléfono para poder decidir sin señal.
 *
 * El teléfono **no** tiene valores propios: ni transiciones ni motivos (D2).
 * Sin catálogo descargado nunca, [SIN_CATALOGO] es la respuesta honesta y las
 * pantallas no dejan capturar.
 *
 * [porEtapaYOrigen] viene indexada por la pareja, porque la misma etapa admite
 * salidas distintas según el origen (`SiguientesPorAvanzar(etapa, origen)` en
 * el servidor). Un folio de piso y uno de cliente no comparten tabla.
 */
data class CatalogoDeGarantias(
    val porEtapaYOrigen: Map<EtapaYOrigen, List<AccionDeGarantia>> = emptyMap(),
    val motivosNoEntrega: List<MotivoNoEntrega> = emptyList(),
    val actualizadoEn: Instant? = null
) {
    /** `true` cuando no hay ninguna acción que ofrecer. */
    val estaVacio: Boolean
        get() = porEtapaYOrigen.isEmpty()

    /**
     * Las acciones válidas para [etapa] en un folio de [origen].
     *
     * Lista vacía es un estado legítimo: significa "el servidor no declara
     * ninguna salida desde aquí", y la pantalla no pinta botones.
     */
    fun accionesPara(etapa: String, origen: OrigenDeFolio): List<AccionDeGarantia> =
        porEtapaYOrigen[EtapaYOrigen(etapa, origen)].orEmpty()

    companion object {
        /** Nunca se descargó el catálogo: sin acciones y sin motivos. */
        val SIN_CATALOGO: CatalogoDeGarantias = CatalogoDeGarantias()
    }
}
