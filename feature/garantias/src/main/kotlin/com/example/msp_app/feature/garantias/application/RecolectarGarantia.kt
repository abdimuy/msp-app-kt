package com.example.msp_app.feature.garantias.application

import com.example.msp_app.core.common.time.AppClock
import com.example.msp_app.feature.garantias.di.GarantiasReloj
import com.example.msp_app.feature.garantias.domain.SalidaDeComandos
import com.example.msp_app.feature.garantias.domain.model.ComandoDeGarantia
import com.example.msp_app.feature.garantias.domain.model.ComandoNuevo
import com.example.msp_app.feature.garantias.domain.model.EstadoDeComando
import com.example.msp_app.feature.garantias.domain.model.EstadoLocalDeFolio
import com.example.msp_app.feature.garantias.domain.model.FotoNueva
import com.example.msp_app.feature.garantias.domain.model.OperacionDeGarantia
import com.example.msp_app.feature.garantias.domain.model.RecoleccionDeGarantia
import com.example.msp_app.feature.garantias.domain.model.RutasDeGarantia
import com.example.msp_app.feature.garantias.domain.port.ColaDeComandosPort
import com.example.msp_app.feature.garantias.domain.port.CuerposDeComandoPort
import com.example.msp_app.feature.garantias.domain.port.EncoladoDeGarantiasPort
import com.example.msp_app.feature.garantias.domain.port.FoliosSeguidosPort
import com.example.msp_app.feature.garantias.domain.port.GeneradorDeClavesPort
import javax.inject.Inject

/**
 * Encola la recolección de un artículo con sus fotos.
 *
 * ## Un comando y sus fotos, en una sola transacción
 *
 * El avance y las fotos se guardan juntos. Las fotos nacen **esperando** al
 * evento que crea este comando: la cola les propaga su `id` cuando el servidor
 * confirma, y recién entonces pueden subir (D4). Si la recolección no lleva
 * fotos, el comando sale igual.
 *
 * ## El GPS no bloquea
 *
 * Sin coordenadas la recolección se guarda igual y la pantalla dice "Sin
 * ubicación" (D5). Es la diferencia con la entrega, donde el GPS es obligatorio
 * (`ReglasDeEntrega`).
 *
 * ## Un solo comando: el servidor hace el resto
 *
 * Recolectar en domicilio es **un** `avanzar_articulo` con
 * `etapa_destino=recolectado`. Sobre un folio de cliente `abierto` con el
 * artículo `registrado`, el servidor hace en la misma transacción lo que antes
 * eran tres pasos: pasa el folio a `en_proceso`, avanza el artículo a
 * `pendiente_recoleccion` y luego a `recolectado` (contrato de garantías,
 * "Recolectar en domicilio"). Por eso aquí no se encola `iniciar-proceso` ni
 * `pendiente_recoleccion`: el primero ya lo hace el servidor, y mandarlo
 * aparte sería un comando más que puede fallar y detener el folio.
 *
 * ## La etapa la decide el servidor
 *
 * [RecoleccionDeGarantia.etapaDestino] llega de las `acciones_disponibles` del
 * artículo que publica el servidor, nunca se deduce acá de la etapa actual (D2).
 */
class RecolectarGarantia @Inject constructor(
    private val folios: FoliosSeguidosPort,
    private val cola: ColaDeComandosPort,
    private val cuerpos: CuerposDeComandoPort,
    private val claves: GeneradorDeClavesPort,
    private val encolado: EncoladoDeGarantiasPort,
    @GarantiasReloj private val reloj: AppClock
) {

    suspend fun ejecutar(recoleccion: RecoleccionDeGarantia): ResultadoDeCaptura {
        val fallo = validar(recoleccion)
        if (fallo != null) return ResultadoDeCaptura.Bloqueado(fallo)

        val comandosDelFolio = cola.delFolio(recoleccion.folioRef)
        if (yaHayRecoleccionPendiente(recoleccion, comandosDelFolio)) {
            return ResultadoDeCaptura.Encolado(recoleccion.folioRef)
        }
        if (hayRecoleccionDetenida(recoleccion, comandosDelFolio)) {
            return ResultadoDeCaptura.Bloqueado(FalloDeCaptura.AVANCE_YA_EN_COLA)
        }

        val ahora = reloj.now()

        val eventoRef = claves.nueva()
        val cuerpo = cuerpos.avance(recoleccion.etapaDestino, ahora, recoleccion.ubicacion)
        val fotos = recoleccion.fotos.map { foto ->
            FotoNueva(
                clave = foto.clave,
                rutaArchivo = foto.rutaArchivo,
                mime = foto.mime,
                folioRef = recoleccion.folioRef,
                eventoRef = eventoRef
            )
        }

        cola.encolar(
            ComandoNuevo(
                clave = eventoRef,
                operacion = OperacionDeGarantia.AVANZAR_ARTICULO,
                metodo = METODO_POST,
                ruta = RutasDeGarantia.AVANZAR_ARTICULO,
                cuerpo = cuerpo.texto,
                contentType = cuerpo.tipoDeContenido,
                deviceCreatedAt = ahora,
                folioRef = recoleccion.folioRef,
                articuloRef = recoleccion.articuloRef,
                eventoRef = eventoRef,
                // Sin un `agregar` de este teléfono para la referencia, es el id del servidor.
                articuloId = recoleccion.articuloRef.takeIf { ref ->
                    comandosDelFolio.none { it.articuloRef == ref }
                }
            ),
            fotos = fotos
        )

        encolado.encolar()
        return ResultadoDeCaptura.Encolado(recoleccion.folioRef)
    }

    private suspend fun validar(recoleccion: RecoleccionDeGarantia): FalloDeCaptura? {
        val folio = folios.porId(recoleccion.folioRef)
            ?: return FalloDeCaptura.FOLIO_DESCONOCIDO
        return when {
            folio.estadoLocal == EstadoLocalDeFolio.RECHAZADO -> FalloDeCaptura.FOLIO_RECHAZADO
            recoleccion.etapaDestino.isBlank() -> FalloDeCaptura.SIN_ACCION
            recoleccion.fotos.isEmpty() -> FalloDeCaptura.SIN_FOTOS
            else -> null
        }
    }

    /**
     * Un avance del mismo artículo que todavía no sale. Un doble toque, o volver
     * a la pantalla antes de que la cola lo mande, no encola un segundo avance:
     * el segundo llegaría al servidor como una transición imposible (el
     * artículo ya avanzó) y detendría el folio con un rechazo. Se responde
     * [ResultadoDeCaptura.Encolado] porque lo que pidió el cobrador ya está en
     * la cola.
     */
    private fun yaHayRecoleccionPendiente(
        recoleccion: RecoleccionDeGarantia,
        comandosDelFolio: List<ComandoDeGarantia>
    ): Boolean = comandosDelFolio.any {
        it.operacion == OperacionDeGarantia.AVANZAR_ARTICULO &&
            it.estado == EstadoDeComando.PENDIENTE &&
            it.articuloRef == recoleccion.articuloRef
    }

    /**
     * Un avance del mismo artículo que quedó detenido esperando "Reintentar".
     * No se encola otro: "Reintentar" mandaría el viejo y uno de los dos
     * llegaría sobre la etapa ya cambiada. Se avisa con
     * [FalloDeCaptura.AVANCE_YA_EN_COLA], igual que la entrega detenida.
     */
    private fun hayRecoleccionDetenida(
        recoleccion: RecoleccionDeGarantia,
        comandosDelFolio: List<ComandoDeGarantia>
    ): Boolean = SalidaDeComandos.reintentables(comandosDelFolio).any {
        // Sólo un detenido que espera "Reintentar": uno detrás de un rechazo
        // ya no saldrá (su salida es "Descartar") y no bloquea otra captura.
        it.operacion == OperacionDeGarantia.AVANZAR_ARTICULO &&
            it.articuloRef == recoleccion.articuloRef
    }

    private companion object {
        const val METODO_POST = "POST"
    }
}
