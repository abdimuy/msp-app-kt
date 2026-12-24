package com.example.msp_app.feature.garantias.application

import com.example.msp_app.core.common.time.AppClock
import com.example.msp_app.feature.garantias.di.GarantiasReloj
import com.example.msp_app.feature.garantias.domain.model.AperturaDeGarantia
import com.example.msp_app.feature.garantias.domain.model.ArticuloNuevo
import com.example.msp_app.feature.garantias.domain.model.ComandoNuevo
import com.example.msp_app.feature.garantias.domain.model.EstadoLocalDeFolio
import com.example.msp_app.feature.garantias.domain.model.FolioSeguido
import com.example.msp_app.feature.garantias.domain.model.OperacionDeGarantia
import com.example.msp_app.feature.garantias.domain.model.OrigenDeFolio
import com.example.msp_app.feature.garantias.domain.model.RutasDeGarantia
import com.example.msp_app.feature.garantias.domain.port.AperturasDeFolioPort
import com.example.msp_app.feature.garantias.domain.port.CuerposDeComandoPort
import com.example.msp_app.feature.garantias.domain.port.EncoladoDeGarantiasPort
import com.example.msp_app.feature.garantias.domain.port.GeneradorDeClavesPort
import javax.inject.Inject

/**
 * Abre un folio de garantía: `POST /v2/garantias` y, en la misma cola, un
 * `POST /v2/garantias/{id}/articulos` por cada artículo elegido.
 *
 * ## Varios comandos, un folio
 *
 * El `id` del folio lo genera el servidor, así que cada artículo se encola con
 * la **referencia local** del folio y la cola lo resuelve cuando `abrir`
 * responde (D4). La fila de "mis folios", el `abrir` y los `agregar` se guardan
 * en **una sola transacción** ([AperturasDeFolioPort]): si el proceso muere a
 * mitad, no queda un folio visible sin comando ni un `abrir` sin artículos.
 *
 * ## Lo que no se manda
 *
 * En un folio de piso no viaja una sola llave de cliente ni de domicilio. En
 * uno de cliente viajan `cliente_id` y `venta_id`; el estado de cuenta, la
 * vigencia y el domicilio los toma el servidor de la venta, y la calle sólo
 * viaja cuando Microsip no la tiene. **Nunca** se usa el GPS del cobrador como
 * la ubicación del cliente (D5). Las validaciones de acá son las que el
 * servidor aplicaría igual (`warranty_description_required`,
 * `warranty_article_description_required`, `warranty_address_required`), pero
 * aplicadas antes de encolar para que el cobrador las corrija en pantalla.
 */
class AbrirFolioDeGarantia @Inject constructor(
    private val aperturas: AperturasDeFolioPort,
    private val cuerpos: CuerposDeComandoPort,
    private val claves: GeneradorDeClavesPort,
    private val encolado: EncoladoDeGarantiasPort,
    @GarantiasReloj private val reloj: AppClock
) {

    suspend fun ejecutar(apertura: AperturaDeGarantia): ResultadoDeCaptura {
        val fallo = primerFallo(apertura)
        if (fallo != null) return ResultadoDeCaptura.Bloqueado(fallo)

        val ahora = reloj.now()
        val folioRef = claves.nueva()
        val cuerpoDelFolio = cuerpos.apertura(apertura, ahora)
        val abrir = ComandoNuevo(
            clave = claves.nueva(),
            operacion = OperacionDeGarantia.ABRIR_FOLIO,
            metodo = METODO_POST,
            ruta = RutasDeGarantia.ABRIR,
            cuerpo = cuerpoDelFolio.texto,
            contentType = cuerpoDelFolio.tipoDeContenido,
            deviceCreatedAt = ahora,
            folioRef = folioRef
        )
        val articulos = apertura.articulos.map { articulo ->
            val cuerpoDelArticulo = cuerpos.articulo(articulo, ahora, apertura.ubicacion)
            ComandoNuevo(
                clave = claves.nueva(),
                operacion = OperacionDeGarantia.AGREGAR_ARTICULO,
                metodo = METODO_POST,
                ruta = RutasDeGarantia.AGREGAR_ARTICULO,
                cuerpo = cuerpoDelArticulo.texto,
                contentType = cuerpoDelArticulo.tipoDeContenido,
                deviceCreatedAt = ahora,
                folioRef = folioRef,
                articuloRef = claves.nueva()
            )
        }

        aperturas.guardar(
            folio = FolioSeguido(
                id = folioRef,
                origen = apertura.origen,
                clienteId = apertura.clienteId,
                ventaId = apertura.ventaId,
                ventaFolio = apertura.ventaFolio?.trim()?.takeIf { it.isNotEmpty() && !apertura.sinVenta },
                estadoLocal = EstadoLocalDeFolio.PENDIENTE_ENVIO,
                abiertoEn = ahora,
                actualizadoEn = ahora
            ),
            abrir = abrir,
            articulos = articulos
        )

        encolado.encolar()
        return ResultadoDeCaptura.Encolado(folioRef)
    }

    /**
     * Las reglas del servidor que se pueden aplicar antes de encolar.
     *
     * Los largos son los del servidor: 500 en la descripción del folio, 300 en
     * la del artículo y 30 en su clave. Sin ellos, un error de dedo
     * encola un comando que muere en 422 y deja el folio rechazado para
     * siempre, sin forma de corregirlo desde el teléfono.
     */
    private fun primerFallo(apertura: AperturaDeGarantia): FalloDeCaptura? = when {
        // Toda acción del teléfono lleva la ubicación de ese momento.
        apertura.ubicacion == null -> FalloDeCaptura.SIN_UBICACION
        apertura.origen == OrigenDeFolio.CLIENTE && !apertura.datosDeClienteCompletos ->
            FalloDeCaptura.SIN_DATOS_DEL_CLIENTE
        apertura.articulos.isEmpty() -> FalloDeCaptura.SIN_ARTICULOS
        apertura.origen == OrigenDeFolio.CLIENTE &&
            apertura.requiereCalle &&
            apertura.calle.isNullOrBlank() -> FalloDeCaptura.SIN_CALLE
        apertura.descripcion.isBlank() -> FalloDeCaptura.SIN_DESCRIPCION
        apertura.descripcion.length > MAX_DESCRIPCION -> FalloDeCaptura.DESCRIPCION_MUY_LARGA
        else -> apertura.articulos.firstNotNullOfOrNull { falloDelArticulo(it, apertura.origen) }
    }

    /**
     * La clave sólo es obligatoria en un artículo de piso: uno que sale de una
     * venta puede no tenerla en Microsip, y uno que el cobrador escribe a mano
     * porque no pudo leer la venta (sin señal) tampoco la sabe; el servidor
     * acepta la clave vacía de los primeros.
     */
    private fun falloDelArticulo(articulo: ArticuloNuevo, origen: OrigenDeFolio): FalloDeCaptura? =
        when {
            origen == OrigenDeFolio.PISO && articulo.clave.isBlank() ->
                FalloDeCaptura.SIN_CLAVE_DEL_ARTICULO
            articulo.clave.largo() > MAX_CLAVE_DEL_ARTICULO ->
                FalloDeCaptura.CLAVE_DEL_ARTICULO_MUY_LARGA
            articulo.descripcion.isBlank() -> FalloDeCaptura.SIN_DESCRIPCION_DEL_ARTICULO
            articulo.descripcion.trim().largo() > MAX_DESCRIPCION_DEL_ARTICULO ->
                FalloDeCaptura.DESCRIPCION_DEL_ARTICULO_MUY_LARGA
            else -> null
        }

    private companion object {
        const val METODO_POST = "POST"

        /** `maxLength:"500"` de `description` en `POST /v2/garantias` y sus artículos. */
        const val MAX_DESCRIPCION = 500

        /** Largo máximo de la clave de un artículo en el servidor (30 caracteres). */
        const val MAX_CLAVE_DEL_ARTICULO = 30

        /** Largo máximo de la descripción de un artículo en el servidor (300 caracteres). */
        const val MAX_DESCRIPCION_DEL_ARTICULO = 300

        /** El servidor cuenta caracteres (runas), no unidades UTF-16. */
        private fun String.largo(): Int = codePointCount(0, length)
    }
}
