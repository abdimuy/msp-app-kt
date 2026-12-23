package com.example.msp_app.feature.garantias.ui

import com.example.msp_app.feature.garantias.data.http.DetalleDeGarantiaDto
import com.example.msp_app.feature.garantias.data.http.toDomain
import com.example.msp_app.feature.garantias.domain.model.DetalleDeGarantia
import com.google.gson.Gson

/**
 * `acciones_disponibles` tal como las produce el servidor, para alimentar las
 * pruebas con datos con la forma real y no con un catálogo recortado.
 *
 * ## De dónde salen
 *
 * Medido el 2026-12-19 en el API de desarrollo, commit `fe576785`
 * (`feat/garantias-acciones-folio`, el que agrega las acciones de folio), con
 * una prueba temporal en `internal/garantias/domain` que hidrata cada folio con
 * `hidratarFolio` y serializa `AccionesDisponibles(g, a)` y
 * `AccionesDisponiblesFolio(g)`. Las cadenas de abajo son esa salida copiada
 * tal cual; la prueba temporal se borró después.
 *
 * El JSON pasa por Gson y por `DetalleDeGarantiaDto.toDomain()`, el mismo
 * camino que recorre una respuesta de `GET /v2/garantias/{id}`.
 */
internal object RespuestasDelServidorMedidas {

    /**
     * Folio de cliente `abierto`, artículo `registrado` en el domicilio, con el
     * servidor que hace "Recolectar en domicilio".
     *
     * Medido el 2026-12-21 en dev (sin Firebird), `msp-api-acciones-folio`
     * commit `90bc05e6`, con una prueba temporal en `internal/garantias/domain`
     * que imprime `AccionesDisponibles(g, a)` para cliente/piso × abierto/
     * en_proceso con el artículo `registrado` (borrada después). Control
     * positivo: piso abierto salió `[]` y piso en proceso "Recibir en
     * revisión", así que la prueba distinguía los casos.
     */
    const val ARTICULO_CLIENTE_ABIERTO_REGISTRADO =
        """[{"accion":"avanzar_articulo","etiqueta":"Recolectar","etapa_destino":"recolectado"}]"""

    /** Lo mismo con el servidor anterior a "Recolectar en domicilio" (`fe576785`). */
    const val ARTICULO_CLIENTE_ABIERTO_REGISTRADO_SERVIDOR_ANTERIOR = "[]"

    const val FOLIO_CLIENTE_ABIERTO =
        """[{"accion":"agregar_articulo","etiqueta":"Agregar artículo"},""" +
            """{"accion":"iniciar_proceso","etiqueta":"Iniciar proceso"},""" +
            """{"accion":"cancelar","etiqueta":"Cancelar garantía"}]"""

    /**
     * Folio de cliente `en_proceso`, artículo `registrado`: el servidor nuevo
     * lista "Programar recolección" **y** "Recolectar" (misma medición que
     * [ARTICULO_CLIENTE_ABIERTO_REGISTRADO]).
     */
    const val ARTICULO_CLIENTE_EN_PROCESO_REGISTRADO =
        """[{"accion":"avanzar_articulo","etiqueta":"Programar recolección",""" +
            """"etapa_destino":"pendiente_recoleccion"},""" +
            """{"accion":"avanzar_articulo","etiqueta":"Recolectar","etapa_destino":"recolectado"},""" +
            """{"accion":"mover_articulo","etiqueta":"Mover de ubicación"}]"""

    /** Lo mismo con el servidor anterior a "Recolectar en domicilio" (`fe576785`). */
    const val ARTICULO_CLIENTE_EN_PROCESO_REGISTRADO_SERVIDOR_ANTERIOR =
        """[{"accion":"avanzar_articulo","etiqueta":"Programar recolección",""" +
            """"etapa_destino":"pendiente_recoleccion"},""" +
            """{"accion":"mover_articulo","etiqueta":"Mover de ubicación"}]"""

    /** Folio de cliente `en_proceso`, artículo `pendiente_recoleccion`. */
    const val ARTICULO_CLIENTE_EN_PROCESO_PENDIENTE_RECOLECCION =
        """[{"accion":"avanzar_articulo","etiqueta":"Recolectar","etapa_destino":"recolectado"},""" +
            """{"accion":"mover_articulo","etiqueta":"Mover de ubicación"}]"""

    /** Folio de cliente `en_proceso`, artículo `recolectado`. */
    const val ARTICULO_CLIENTE_EN_PROCESO_RECOLECTADO =
        """[{"accion":"avanzar_articulo","etiqueta":"Recibir en revisión","etapa_destino":"en_revision"},""" +
            """{"accion":"mover_articulo","etiqueta":"Mover de ubicación"}]"""

    /** Folio de cliente `en_proceso`, artículo `en_taller` (ruta taller). */
    const val ARTICULO_CLIENTE_EN_PROCESO_EN_TALLER =
        """[{"accion":"avanzar_articulo","etiqueta":"Marcar reparado","etapa_destino":"reparado_taller"},""" +
            """{"accion":"cambio_fisico","etiqueta":"Autorizar cambio físico"},""" +
            """{"accion":"mover_articulo","etiqueta":"Mover de ubicación"}]"""

    const val FOLIO_CLIENTE_EN_PROCESO =
        """[{"accion":"agregar_articulo","etiqueta":"Agregar artículo"},""" +
            """{"accion":"cancelar","etiqueta":"Cancelar garantía"}]"""

    /** Folio de piso `en_proceso`, artículo `registrado`. */
    const val ARTICULO_PISO_EN_PROCESO_REGISTRADO =
        """[{"accion":"avanzar_articulo","etiqueta":"Recibir en revisión","etapa_destino":"en_revision"},""" +
            """{"accion":"mover_articulo","etiqueta":"Mover de ubicación"}]"""

    /** Folio de cliente `listo_entrega`, artículo `listo_entrega`. */
    const val ARTICULO_CLIENTE_LISTO_ENTREGA =
        """[{"accion":"mover_articulo","etiqueta":"Mover de ubicación"}]"""

    /** `listo_entrega`: el servidor lista `entregar` para cliente **y** para piso. */
    const val FOLIO_LISTO_ENTREGA = """[{"accion":"entregar","etiqueta":"Entregar"}]"""

    /** Folio de piso `listo_entrega`, artículo `reingresado_inventario`. */
    const val ARTICULO_PISO_REINGRESADO = "[]"

    private val gson = Gson()

    /**
     * Un detalle de `GET /v2/garantias/{id}` con un artículo, armado como JSON
     * y traducido por el camino real. `null` en una lista la omite del JSON:
     * así se prueba un servidor viejo que no manda el campo.
     */
    @Suppress("LongParameterList") // cada eje de la respuesta es una pieza a variar.
    fun detalle(
        origen: String,
        estado: String,
        etapa: String,
        ubicacion: String,
        accionesDelArticulo: String?,
        accionesDelFolio: String?,
        folioId: String = "folio-servidor-1",
        articuloId: String = "articulo-servidor-1"
    ): DetalleDeGarantia {
        val accionesArticulo = accionesDelArticulo?.let { ""","acciones_disponibles":$it""" }.orEmpty()
        val accionesFolio = accionesDelFolio?.let { ""","acciones_disponibles":$it""" }.orEmpty()
        val json = """
            {"garantia":{
              "id":"$folioId","folio":"GA-002801","origen":"$origen","estado":"$estado",
              "description":"No enfría","abierto_por":"gabriel.roque",
              "created_at":"2026-12-10T15:00:00Z","updated_at":"2026-12-12T15:00:00Z",
              "articulos":[{
                "id":"$articuloId","rol":"original","clave":"REF-19KG",
                "description":"Refrigerador 19 pies","etapa":"$etapa","ubicacion":"$ubicacion",
                "created_at":"2026-12-10T15:00:00Z","updated_at":"2026-12-12T15:00:00Z"$accionesArticulo
              }]$accionesFolio
            },"eventos":[]}
        """.trimIndent()
        return gson.fromJson(json, DetalleDeGarantiaDto::class.java).toDomain()
    }
}
