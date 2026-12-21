package com.example.msp_app.feature.garantias.domain

import com.example.msp_app.feature.garantias.domain.model.ComandoDeGarantia
import com.example.msp_app.feature.garantias.domain.model.EstadoDeComando
import com.example.msp_app.feature.garantias.domain.model.OperacionDeGarantia

/**
 * Qué salida tiene cada comando de un folio que no llegó al servidor.
 *
 * ## Rechazado contra detenido
 *
 * - `rechazado`: el servidor contestó un rechazo de negocio (4xx: 422, 403, el
 *   409 de clave con otro contenido o de venta con garantía abierta) o el
 *   teléfono ya no tiene con qué armar el cuerpo. Mandar los mismos bytes con
 *   la misma clave daría el mismo rechazo para siempre, así que **no se
 *   reintenta**: se muestra con el mensaje del servidor y el cobrador lo
 *   descarta.
 * - `detenido`: el comando nunca se rechazó por sí mismo. O quedó detrás de un
 *   rechazo (depende de él), o el trabajador agotó sus intentos sin poder
 *   procesar la cola. El primero muere con el rechazo del que depende; el
 *   segundo sí se puede reintentar.
 *
 * Un fallo de red o un 5xx no llega a ninguno de los dos: el comando sigue
 * `pendiente` y el trabajador lo reintenta como siempre.
 */
object SalidaDeComandos {

    /**
     * Si [candidato] no puede viajar porque [rechazado] no entró.
     *
     * Todo lo que sigue a un `abrir` rechazado depende de él (no hay folio en el
     * servidor); de cualquier otro rechazo dependen sólo los comandos del mismo
     * artículo. Es la misma regla con la que la cola los detuvo.
     */
    fun dependeDe(candidato: ComandoDeGarantia, rechazado: ComandoDeGarantia): Boolean {
        if (candidato.id <= rechazado.id) return false
        if (rechazado.operacion == OperacionDeGarantia.ABRIR_FOLIO) return true
        val articulo = rechazado.articuloRef ?: return false
        return candidato.articuloRef == articulo
    }

    /**
     * Lo que "Descartar" borra: los rechazados y los detenidos que dependen de
     * alguno de ellos. Sin el rechazado, esos detenidos nunca tendrían
     * referencia con qué viajar.
     */
    fun descartables(comandos: List<ComandoDeGarantia>): List<ComandoDeGarantia> {
        val rechazados = comandos.filter { it.estado == EstadoDeComando.RECHAZADO }
        if (rechazados.isEmpty()) return emptyList()
        return comandos.filter { comando ->
            comando.estado == EstadoDeComando.RECHAZADO ||
                (
                    comando.estado == EstadoDeComando.DETENIDO &&
                        rechazados.any { dependeDe(comando, it) }
                    )
        }
    }

    /**
     * Lo que "Reintentar" devuelve a la cola: los detenidos que no dependen de
     * ningún rechazo. Un rechazado nunca entra aquí.
     */
    fun reintentables(comandos: List<ComandoDeGarantia>): List<ComandoDeGarantia> {
        val descartables = descartables(comandos).map { it.id }.toSet()
        return comandos.filter { it.estado == EstadoDeComando.DETENIDO && it.id !in descartables }
    }
}
