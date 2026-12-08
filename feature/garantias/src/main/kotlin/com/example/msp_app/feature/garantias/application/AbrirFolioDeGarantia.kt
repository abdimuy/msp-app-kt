package com.example.msp_app.feature.garantias.application

import com.example.msp_app.core.common.time.AppClock
import com.example.msp_app.feature.garantias.di.GarantiasReloj
import com.example.msp_app.feature.garantias.domain.model.AperturaDeGarantia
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
 * Abre un folio de garantía: `POST /v2/garantias` y, en la misma cola, el primer
 * artículo (`POST /v2/garantias/{id}/articulos`).
 *
 * ## Dos comandos, un folio
 *
 * El `id` del folio lo genera el servidor, así que el artículo se encola con la
 * **referencia local** del folio y la cola lo resuelve cuando `abrir` responde
 * (D4). La fila de "mis folios", el `abrir` y el `agregar` se guardan en **una
 * sola transacción** ([AperturasDeFolioPort]): si el proceso muere a mitad, no
 * queda un folio visible sin comando ni un `abrir` sin su artículo.
 *
 * ## Lo que no se manda
 *
 * En un folio de piso no viaja una sola llave de cliente ni de domicilio; en uno
 * de cliente, el domicilio se copia del cliente que el teléfono ya tiene y
 * **nunca** se usa el GPS del cobrador como si fuera la casa (D5). Las
 * validaciones de acá son las que el servidor aplicaría igual
 * (`warranty_description_required`, `warranty_article_description_required`),
 * pero aplicadas antes de encolar para que el cobrador las corrija en pantalla.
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
        val articuloRef = claves.nueva()
        val cuerpoDelFolio = cuerpos.apertura(apertura, ahora)
        val cuerpoDelArticulo = cuerpos.articulo(apertura.primerArticulo, ahora)

        aperturas.guardar(
            folio = FolioSeguido(
                id = folioRef,
                origen = apertura.origen,
                clienteId = apertura.clienteId,
                ventaId = apertura.ventaId,
                estadoLocal = EstadoLocalDeFolio.PENDIENTE_ENVIO,
                abiertoEn = ahora,
                actualizadoEn = ahora
            ),
            abrir = ComandoNuevo(
                clave = claves.nueva(),
                operacion = OperacionDeGarantia.ABRIR_FOLIO,
                metodo = METODO_POST,
                ruta = RutasDeGarantia.ABRIR,
                cuerpo = cuerpoDelFolio.texto,
                contentType = cuerpoDelFolio.tipoDeContenido,
                deviceCreatedAt = ahora,
                folioRef = folioRef
            ),
            articulo = ComandoNuevo(
                clave = claves.nueva(),
                operacion = OperacionDeGarantia.AGREGAR_ARTICULO,
                metodo = METODO_POST,
                ruta = RutasDeGarantia.AGREGAR_ARTICULO,
                cuerpo = cuerpoDelArticulo.texto,
                contentType = cuerpoDelArticulo.tipoDeContenido,
                deviceCreatedAt = ahora,
                folioRef = folioRef,
                articuloRef = articuloRef
            )
        )

        encolado.encolar()
        return ResultadoDeCaptura.Encolado(folioRef)
    }

    /**
     * Las reglas del servidor que se pueden aplicar antes de encolar.
     *
     * Los largos son los del contrato (`maxLength:"500"` en las descripciones y
     * `maxLength:"50"` en la clave del artículo). Sin ellos, un error de dedo
     * encola un comando que muere en 422 y deja el folio rechazado para
     * siempre, sin forma de corregirlo desde el teléfono.
     */
    private fun primerFallo(apertura: AperturaDeGarantia): FalloDeCaptura? = when {
        apertura.origen == OrigenDeFolio.CLIENTE && !apertura.datosDeClienteCompletos ->
            FalloDeCaptura.SIN_DATOS_DEL_CLIENTE
        apertura.descripcion.isBlank() -> FalloDeCaptura.SIN_DESCRIPCION
        apertura.descripcion.length > MAX_DESCRIPCION -> FalloDeCaptura.DESCRIPCION_MUY_LARGA
        apertura.primerArticulo.clave.isBlank() -> FalloDeCaptura.SIN_CLAVE_DEL_ARTICULO
        apertura.primerArticulo.clave.length > MAX_CLAVE_DEL_ARTICULO ->
            FalloDeCaptura.CLAVE_DEL_ARTICULO_MUY_LARGA
        apertura.primerArticulo.descripcion.isBlank() ->
            FalloDeCaptura.SIN_DESCRIPCION_DEL_ARTICULO
        apertura.primerArticulo.descripcion.length > MAX_DESCRIPCION ->
            FalloDeCaptura.DESCRIPCION_DEL_ARTICULO_MUY_LARGA
        else -> null
    }

    private companion object {
        const val METODO_POST = "POST"

        /** `maxLength:"500"` de `description` en `POST /v2/garantias` y sus artículos. */
        const val MAX_DESCRIPCION = 500

        /** `maxLength:"50"` de `clave` en `POST /v2/garantias/{id}/articulos`. */
        const val MAX_CLAVE_DEL_ARTICULO = 50
    }
}
