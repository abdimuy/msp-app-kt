package com.example.msp_app.feature.garantias.data.queue

import com.example.msp_app.core.common.time.AppClock
import com.example.msp_app.feature.garantias.data.http.RespuestasDeGarantia
import com.example.msp_app.feature.garantias.di.GarantiasReloj
import com.example.msp_app.feature.garantias.domain.ClasificadorDeEnvio
import com.example.msp_app.feature.garantias.domain.DecisionDeEnvio
import com.example.msp_app.feature.garantias.domain.FalloDelServidor
import com.example.msp_app.feature.garantias.domain.ResultadoDeLaLlamada
import com.example.msp_app.feature.garantias.domain.SalidaDeComandos
import com.example.msp_app.feature.garantias.domain.model.ComandoDeGarantia
import com.example.msp_app.feature.garantias.domain.model.CuerpoHttp
import com.example.msp_app.feature.garantias.domain.model.EstadoDeComando
import com.example.msp_app.feature.garantias.domain.model.EstadoLocalDeFolio
import com.example.msp_app.feature.garantias.domain.model.OperacionDeGarantia
import com.example.msp_app.feature.garantias.domain.port.ColaDeComandosPort
import com.example.msp_app.feature.garantias.domain.port.EstadoDeLasFotosPort
import com.example.msp_app.feature.garantias.domain.port.FirmaDeConformidadPort
import com.example.msp_app.feature.garantias.domain.port.FoliosSeguidosPort
import com.example.msp_app.feature.garantias.domain.port.FotosDeGarantiaPort
import com.example.msp_app.feature.garantias.domain.port.GarantiasRemotasPort
import com.example.msp_app.feature.garantias.domain.port.ProcesadorDeGarantias
import com.example.msp_app.feature.garantias.domain.port.ResultadoDeLaCola
import java.io.IOException
import java.time.Instant
import javax.inject.Inject

/**
 * Manda lo encolado, en orden y sin rearmar nada.
 *
 * ## El orden es por folio, no global
 *
 * Un comando no sale mientras otro anterior del **mismo** folio siga pendiente:
 * `abrir` tiene que responder antes de que salga el artículo, y la recolección
 * antes de que salgan sus fotos. Un rechazo sólo congela el folio cuando es su
 * `abrir` —el único cuyo fallo deja sin referencia a todo lo que sigue—; un
 * rechazo de cualquier otro comando no frena a los posteriores, porque un
 * comando nuevo del mismo folio (una recolección reintentada, por ejemplo) sí
 * puede viajar y el servidor arbitra. Si a alguno le falta una referencia,
 * `rutaDe` ya lo detiene solo (D4, mutante A5). Folios distintos no se estorban.
 *
 * ## Lo que queda detrás de un rechazo se marca detenido
 *
 * Un rechazo definitivo (`abrir`, artículo, inicio o entrega) no deja a los
 * comandos posteriores del mismo folio en `pendiente` para siempre: se marcan
 * `detenido` con el motivo, salen de `pendientes()` y sus fotos se rechazan.
 * Así el trabajador termina con éxito y la pantalla puede mostrar qué quedó
 * sin enviar. Un comando **nuevo** encolado después del rechazo no se detiene:
 * sólo se detiene lo que ya estaba pendiente en ese momento.
 *
 * ## La clave y los bytes no se tocan
 *
 * El comando se leyó de Room y se manda tal como se guardó. Este procesador no
 * genera claves ni reconstruye el cuerpo: eso es lo que hace que un reintento
 * sea el mismo comando para el servidor y no un 409 (D3, mutantes A1 y A2).
 */
// LongParameterList: las diez piezas son la cola completa; ninguna es opcional.
// TooManyFunctions: cada paso del recorrido y cada confirmación viven acá.
@Suppress("LongParameterList", "TooManyFunctions")
internal class ProcesadorDeLaCola @Inject constructor(
    private val cola: ColaDeComandosPort,
    private val folios: FoliosSeguidosPort,
    private val remotas: GarantiasRemotasPort,
    private val resolutor: ResolutorDeReferencias,
    private val subidor: SubidorDeFotos,
    private val cuerpos: CuerposDeLaCola,
    private val fotos: FotosDeGarantiaPort,
    private val estadoDeFotos: EstadoDeLasFotosPort,
    private val firmas: FirmaDeConformidadPort,
    @GarantiasReloj private val reloj: AppClock
) : ProcesadorDeGarantias {

    override suspend fun procesar(): ResultadoDeLaCola {
        val acumulado = Acumulado()
        if (recorrer(acumulado)) subidor.subirPendientes(acumulado)
        return acumulado.resultado(
            comandosPendientes = cola.pendientes().size,
            fotosPendientes = subidor.pendientesCount()
        )
    }

    /**
     * El trabajador agotó sus intentos sin poder terminar una pasada.
     *
     * Lo que seguía `pendiente` pasa a `detenido` con
     * [MotivosDeLaCola.INTENTOS_AGOTADOS]: deja de contar como trabajo y el
     * detalle lo muestra con "Reintentar", en vez de quedarse varado sin que
     * nadie lo vea. Sus fotos se rechazan por la misma razón que las de un
     * comando detenido detrás de un rechazo: sin su evento nunca podrían subir
     * y mantendrían vivo al trabajador. "Reintentar" las devuelve con él.
     */
    override suspend fun detenerPorIntentosAgotados(): Int {
        val ahora = reloj.now()
        val pendientes = cola.pendientes()
        pendientes.forEach { cola.marcarDetenido(it.id, MotivosDeLaCola.INTENTOS_AGOTADOS, ahora) }
        rechazarFotosDe(pendientes, ahora)
        return pendientes.size
    }

    /** Recorre los folios y devuelve `false` cuando no hay señal para seguir. */
    private suspend fun recorrer(acumulado: Acumulado): Boolean {
        val porFolio = cola.pendientes().groupBy { it.folioRef }
        for ((folioRef, comandos) in porFolio) {
            val paso = if (folioRef == null) {
                procesarSueltos(comandos, acumulado)
            } else {
                procesarFolio(folioRef, acumulado)
            }
            if (paso == Paso.DetenerTodo) return false
        }
        return true
    }

    private suspend fun procesarSueltos(
        comandos: List<ComandoDeGarantia>,
        acumulado: Acumulado
    ): Paso {
        val referencias = Referencias()
        for (comando in comandos) {
            val paso = procesarComando(comando, referencias, acumulado)
            if (paso != Paso.Seguir) return paso
        }
        return Paso.Seguir
    }

    /**
     * Los comandos de un folio, en el orden en que se guardaron.
     *
     * Un `enviado` deja pasar al siguiente. Un `detenido` que espera
     * "Reintentar" (no depende de ningún rechazo) **frena** el folio: lo que
     * sigue no puede salir antes que él, así que se detiene también, con
     * [MotivosDeLaCola.DETRAS_DE_UN_DETENIDO], y "Reintentar" los devuelve a
     * todos en orden. Un `detenido` que depende de un rechazo deja pasar al
     * siguiente: su salida es "Descartar", no esperar. Un `pendiente` se
     * intenta (si no quedó recién detenido por un rechazo anterior en esta misma
     * pasada) y, si no sale por falta de red o espera de referencias, detiene
     * el folio. Un `rechazado` sólo detiene el folio cuando es su `abrir`;
     * cualquier otro rechazo sólo detiene lo del mismo artículo, así que otros
     * artículos o la entrega siguen viajando.
     */
    private suspend fun procesarFolio(folioRef: String, acumulado: Acumulado): Paso {
        val comandos = cola.delFolio(folioRef)
        val referencias = Referencias.de(comandos)
        // Una garantía que este teléfono no abrió no tiene `abrir` en la cola:
        // su id viene del folio seguido.
        folios.porId(folioRef)?.folioId?.let(referencias::registrarFolio)
        val esperanReintentar = SalidaDeComandos.reintentables(comandos).map { it.id }.toSet()
        for (comando in comandos) {
            if (acumulado.estaDetenido(comando.id)) continue
            when (comando.estado) {
                EstadoDeComando.ENVIADO -> Unit
                EstadoDeComando.DETENIDO ->
                    if (comando.id in esperanReintentar) {
                        detenerDetrasDe(comando, comandos, acumulado)
                        return Paso.DetenerFolio
                    }
                EstadoDeComando.RECHAZADO ->
                    if (comando.operacion == OperacionDeGarantia.ABRIR_FOLIO) {
                        return Paso.DetenerFolio
                    }
                EstadoDeComando.PENDIENTE -> {
                    val paso = procesarComando(comando, referencias, acumulado)
                    if (paso != Paso.Seguir) return paso
                }
            }
        }
        return Paso.Seguir
    }

    private suspend fun procesarComando(
        comando: ComandoDeGarantia,
        referencias: Referencias,
        acumulado: Acumulado
    ): Paso {
        val ruta = cuerpos.rutaDe(comando, referencias)
            ?: return anotarIntento(comando, MotivosDeLaCola.SIN_REFERENCIAS, acumulado)
        return when (val cuerpo = cuerpos.cuerpoDe(comando)) {
            is CuerpoDelComando.Listo ->
                enviar(comando, ruta, cuerpo.cuerpo, referencias, acumulado)
            CuerpoDelComando.SinCuerpo ->
                rechazar(comando, MotivosDeLaCola.SIN_CUERPO, acumulado)
            CuerpoDelComando.FirmaIlegible ->
                rechazar(comando, MotivosDeLaCola.FIRMA_ILEGIBLE, acumulado)
        }
    }

    private suspend fun enviar(
        comando: ComandoDeGarantia,
        ruta: String,
        cuerpo: com.example.msp_app.feature.garantias.domain.model.CuerpoHttp,
        referencias: Referencias,
        acumulado: Acumulado
    ): Paso {
        val resultado = try {
            remotas.enviar(comando.clave, comando.metodo, ruta, cuerpo)
        } catch (_: IOException) {
            return anotarIntento(comando, MotivosDeLaCola.SIN_RED, acumulado, sinRed = true)
        }
        return when (val decision = ClasificadorDeEnvio.clasificar(resultado)) {
            DecisionDeEnvio.Enviado ->
                if (comando.operacion == OperacionDeGarantia.ABRIR_FOLIO) {
                    confirmarApertura(comando, resultado, referencias, acumulado)
                } else {
                    confirmarDependiente(comando, referencias, acumulado)
                }
            DecisionDeEnvio.Reintentar ->
                anotarIntento(
                    comando,
                    motivoDe(resultado),
                    acumulado,
                    resultado is ResultadoDeLaLlamada.FalloDeRed
                )
            DecisionDeEnvio.RenovarToken ->
                anotarIntento(comando, MotivosDeLaCola.TOKEN_VENCIDO, acumulado)
            is DecisionDeEnvio.Rechazado ->
                if (esInicioYaEnProceso(comando, resultado)) {
                    confirmarInicioSiYaEnProceso(comando, decision.motivo, referencias, acumulado)
                } else {
                    rechazar(comando, decision.motivo, acumulado)
                }
        }
    }

    /** Un comando que necesita el folio ya abierto y, si aplica, su evento. */
    @Suppress("ReturnCount") // una salida por fallo concreto; cada `return` es un estado distinto.
    private suspend fun confirmarDependiente(
        comando: ComandoDeGarantia,
        referencias: Referencias,
        acumulado: Acumulado
    ): Paso {
        val folioId = referencias.folioIdDe(comando)
            ?: return anotarIntento(comando, MotivosDeLaCola.SIN_REFERENCIAS, acumulado)
        val resuelto = try {
            resolutor.resolver(comando, folioId, referencias, reloj.now())
        } catch (_: IOException) {
            return anotarIntento(comando, MotivosDeLaCola.SIN_RED, acumulado, sinRed = true)
        } catch (fallo: FalloDelServidor) {
            return clasificarFalloDelDetalle(comando, fallo, acumulado)
        }
        if (!resuelto) return anotarIntento(comando, MotivosDeLaCola.SIN_RESOLVER, acumulado)

        cola.marcarEnviado(comando.id, reloj.now())
        acumulado.comandoEnviado()
        borrarFirmaSiLaEntregaEntro(comando)
        return Paso.Seguir
    }

    /**
     * Un status de error del `GET` del detalle no es "sin señal".
     *
     * El 401 se reintenta (el cliente renueva el token) y el 5xx también; el 403
     * es un rechazo con motivo "Sin permiso", igual que un comando. Así una
     * lectura sin permiso no se queda reintentando para siempre.
     */
    private suspend fun clasificarFalloDelDetalle(
        comando: ComandoDeGarantia,
        fallo: FalloDelServidor,
        acumulado: Acumulado
    ): Paso {
        val resultado = ResultadoDeLaLlamada.Respuesta(status = fallo.status)
        return when (val decision = ClasificadorDeEnvio.clasificar(resultado)) {
            is DecisionDeEnvio.Rechazado -> rechazar(comando, decision.motivo, acumulado)
            DecisionDeEnvio.RenovarToken ->
                anotarIntento(comando, MotivosDeLaCola.TOKEN_VENCIDO, acumulado)
            else -> anotarIntento(comando, MotivosDeLaCola.SIN_RESPUESTA, acumulado)
        }
    }

    /** La firma sólo se borra cuando el servidor ya confirmó la entrega. */
    private suspend fun borrarFirmaSiLaEntregaEntro(comando: ComandoDeGarantia) {
        if (comando.operacion != OperacionDeGarantia.ENTREGAR) return
        cuerpos.rutaDeLaFirmaDe(comando)?.let { firmas.borrar(it) }
    }

    /**
     * `abrir` devuelve el `id` del folio en su propio cuerpo; se guarda **antes**
     * de marcar el comando enviado, para que un corte entre las dos escrituras
     * no pierda el folio (D4).
     */
    private suspend fun confirmarApertura(
        comando: ComandoDeGarantia,
        resultado: ResultadoDeLaLlamada,
        referencias: Referencias,
        acumulado: Acumulado
    ): Paso {
        val cuerpo = (resultado as? ResultadoDeLaLlamada.Respuesta)?.cuerpo
        val folioId = RespuestasDeGarantia.idDeFolio(cuerpo)
            ?: return anotarIntento(comando, MotivosDeLaCola.SIN_ID_DE_FOLIO, acumulado)

        val ahora = reloj.now()
        comando.folioRef?.let { ref ->
            resolutor.resolverFolio(ref, folioId, referencias, ahora)
            folios.marcarAbierto(ref, folioId, ahora)
        }
        cola.marcarEnviado(comando.id, ahora)
        acumulado.comandoEnviado()
        return Paso.Seguir
    }

    private fun esInicioYaEnProceso(
        comando: ComandoDeGarantia,
        resultado: ResultadoDeLaLlamada
    ): Boolean = comando.operacion == OperacionDeGarantia.INICIAR_PROCESO &&
        resultado is ResultadoDeLaLlamada.Respuesta &&
        resultado.codigo == CODIGO_TRANSICION_PROHIBIDA

    @Suppress("ReturnCount")
    private suspend fun confirmarInicioSiYaEnProceso(
        comando: ComandoDeGarantia,
        motivoOriginal: String,
        referencias: Referencias,
        acumulado: Acumulado
    ): Paso {
        val folioId = referencias.folioIdDe(comando)
            ?: return anotarIntento(comando, MotivosDeLaCola.SIN_REFERENCIAS, acumulado)
        val detalle = try {
            remotas.detalle(folioId)
        } catch (_: IOException) {
            return anotarIntento(comando, MotivosDeLaCola.SIN_RED, acumulado, sinRed = true)
        } catch (fallo: FalloDelServidor) {
            return clasificarFalloDelDetalle(comando, fallo, acumulado)
        }
        return if (detalle.estado == ESTADO_EN_PROCESO) {
            cola.marcarEnviado(comando.id, reloj.now())
            acumulado.comandoEnviado()
            Paso.Seguir
        } else {
            rechazar(comando, motivoOriginal, acumulado)
        }
    }

    private suspend fun rechazar(
        comando: ComandoDeGarantia,
        motivo: String,
        acumulado: Acumulado
    ): Paso {
        val ahora = reloj.now()
        cola.marcarRechazado(comando.id, motivo, ahora)
        if (comando.operacion == OperacionDeGarantia.ABRIR_FOLIO) {
            comando.folioRef?.let { ref ->
                folios.marcarEstado(ref, EstadoLocalDeFolio.RECHAZADO, motivo, ahora)
            }
        }
        if (comando.operacion == OperacionDeGarantia.VINCULAR_VENTA) {
            // La venta se ligó en el teléfono al encolar; si el servidor no la acepta,
            // la ficha de esa venta no debe seguir diciendo "Ver".
            comando.folioRef?.let { folios.quitarVenta(it, ahora) }
        }
        acumulado.comandoRechazado()
        if (comando.folioRef != null) {
            detenerDependientes(comando.folioRef, comando, ahora, acumulado)
        } else {
            rechazarFotosDe(listOf(comando), ahora)
        }
        // Sólo un `abrir` rechazado detiene el resto del folio; los demás
        // rechazos ya detuvieron lo que dependía de ellos y dejan seguir al
        // resto (otro artículo o la entrega).
        return if (comando.operacion == OperacionDeGarantia.ABRIR_FOLIO) {
            Paso.DetenerFolio
        } else {
            Paso.Seguir
        }
    }

    /**
     * Marca detenidos los comandos que ya estaban pendientes y dependen del
     * rechazo: todo lo que sigue a un `abrir` rechazado, o los del mismo
     * artículo.
     *
     * Sólo toca los de `ID` mayor: un rechazo viejo no congela un comando nuevo
     * del mismo folio. Las fotos que esperaban el evento de un comando detenido
     * (o del propio rechazo) se rechazan también; si no, seguirían contando como
     * trabajo y el trabajador reintentaría para siempre.
     */
    private suspend fun detenerDependientes(
        folioRef: String,
        rechazado: ComandoDeGarantia,
        ahora: Instant,
        acumulado: Acumulado
    ) {
        val posteriores = cola.delFolio(folioRef).filter {
            it.estado == EstadoDeComando.PENDIENTE && SalidaDeComandos.dependeDe(it, rechazado)
        }
        if (posteriores.isNotEmpty()) {
            val motivo = motivoDeLaDetencion(rechazado.operacion)
            posteriores.forEach {
                cola.marcarDetenido(it.id, motivo, ahora)
                acumulado.marcarDetenido(it.id)
            }
        }
        rechazarFotosDe(posteriores + rechazado, ahora)
    }

    /**
     * Detiene los `pendiente` del folio que siguen a [detenido]: no pueden
     * salir antes que él. Sus fotos se rechazan por la misma razón que las de
     * cualquier comando detenido; "Reintentar" las devuelve con él.
     */
    private suspend fun detenerDetrasDe(
        detenido: ComandoDeGarantia,
        comandos: List<ComandoDeGarantia>,
        acumulado: Acumulado
    ) {
        val posteriores = comandos.filter {
            it.id > detenido.id && it.estado == EstadoDeComando.PENDIENTE
        }
        if (posteriores.isEmpty()) return
        val ahora = reloj.now()
        posteriores.forEach {
            cola.marcarDetenido(it.id, MotivosDeLaCola.DETRAS_DE_UN_DETENIDO, ahora)
            acumulado.marcarDetenido(it.id)
        }
        rechazarFotosDe(posteriores, ahora)
    }

    private suspend fun rechazarFotosDe(comandos: List<ComandoDeGarantia>, ahora: Instant) {
        val eventos = comandos.mapNotNull { it.eventoRef }.toSet()
        val ids = comandos.map { it.id }.toSet()
        if (eventos.isEmpty() && ids.isEmpty()) return
        fotos.pendientes()
            .filter { it.eventoRef in eventos || it.comandoId in ids }
            .forEach {
                estadoDeFotos.marcarRechazada(it.clave, MotivosDeLaCola.FOTO_DETENIDA, ahora)
            }
    }

    private fun motivoDeLaDetencion(operacion: OperacionDeGarantia): String = when (operacion) {
        OperacionDeGarantia.ABRIR_FOLIO -> MotivosDeLaCola.APERTURA_RECHAZADA
        OperacionDeGarantia.AGREGAR_ARTICULO,
        OperacionDeGarantia.AVANZAR_ARTICULO -> MotivosDeLaCola.ARTICULO_RECHAZADO
        OperacionDeGarantia.INICIAR_PROCESO -> MotivosDeLaCola.INICIO_RECHAZADO
        OperacionDeGarantia.ENTREGAR,
        OperacionDeGarantia.NO_ENTREGADO -> MotivosDeLaCola.ENTREGA_RECHAZADA
        OperacionDeGarantia.VINCULAR_VENTA -> MotivosDeLaCola.VINCULACION_RECHAZADA
    }

    private suspend fun anotarIntento(
        comando: ComandoDeGarantia,
        motivo: String,
        acumulado: Acumulado,
        sinRed: Boolean = false
    ): Paso {
        cola.anotarIntento(comando.id, motivo, reloj.now())
        if (sinRed) acumulado.marcarSinRed()
        return if (sinRed) Paso.DetenerTodo else Paso.DetenerFolio
    }

    private companion object {
        const val CODIGO_TRANSICION_PROHIBIDA = "warranty_state_transition_forbidden"
        const val ESTADO_EN_PROCESO = "en_proceso"
    }
}

/** Qué hacer con el resto del folio después de un comando. */
internal enum class Paso {
    Seguir,
    DetenerFolio,
    DetenerTodo
}
