package com.example.msp_app.feature.garantias.application

import com.example.msp_app.core.common.time.AppClock
import com.example.msp_app.feature.garantias.di.GarantiasReloj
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
import java.time.Instant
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
 * ## La primera recolección inicia el proceso
 *
 * El servidor no permite `avanzar` mientras el folio siga `abierto`. La primera
 * vez que este teléfono recolecta un folio encola `iniciar-proceso` **antes**
 * del avance, con su propia clave de idempotencia. Como la cola procesa por
 * `ID` ascendente y detiene el folio si un comando falla, el avance espera a
 * que el inicio entre (D4). Si el folio ya se inició —o ya tiene una
 * recolección— no se vuelve a encolar.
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

        val ahora = reloj.now()
        encolarInicioDeProcesoSiHaceFalta(recoleccion, comandosDelFolio, ahora)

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
                eventoRef = eventoRef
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
     * Encola `iniciar-proceso` sólo en la primera recolección de un folio.
     *
     * La señal es el último detalle conocido (si ya está `en_proceso` no hace
     * falta) y la propia cola: si ya hay un `INICIAR_PROCESO` (en cualquier
     * estado) o un `AVANZAR_ARTICULO`, este folio ya pasó por acá. Si la
     * captura ocurre sin señal, se confía en la cola (D4).
     */
    private suspend fun encolarInicioDeProcesoSiHaceFalta(
        recoleccion: RecoleccionDeGarantia,
        comandosDelFolio: List<ComandoDeGarantia>,
        ahora: Instant
    ) {
        val yaEnProceso = recoleccion.estadoDelFolio == ESTADO_EN_PROCESO
        val yaIniciado = comandosDelFolio.any {
            it.operacion == OperacionDeGarantia.INICIAR_PROCESO
        }
        val yaHayRecoleccion = comandosDelFolio.any {
            it.operacion == OperacionDeGarantia.AVANZAR_ARTICULO
        }
        if (yaEnProceso || yaIniciado || yaHayRecoleccion) return

        val cuerpo = cuerpos.inicioDeProceso(ahora, recoleccion.ubicacion)
        cola.encolar(
            ComandoNuevo(
                clave = claves.nueva(),
                operacion = OperacionDeGarantia.INICIAR_PROCESO,
                metodo = METODO_POST,
                ruta = RutasDeGarantia.INICIAR_PROCESO,
                cuerpo = cuerpo.texto,
                contentType = cuerpo.tipoDeContenido,
                deviceCreatedAt = ahora,
                folioRef = recoleccion.folioRef
            )
        )
    }

    private companion object {
        const val METODO_POST = "POST"
        const val ESTADO_EN_PROCESO = "en_proceso"
    }
}
