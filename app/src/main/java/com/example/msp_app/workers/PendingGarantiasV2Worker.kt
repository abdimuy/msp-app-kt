package com.example.msp_app.workers

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.msp_app.feature.garantias.domain.port.ProcesadorDeGarantias
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CancellationException

/**
 * Una pasada de la cola de captura de garantías v2.
 *
 * No usa `@HiltWorker`: el procesador se resuelve con un [EntryPoint] en cada
 * corrida, igual que los demás trabajadores de sincronización del repo. Así una
 * instancia vieja del trabajador no se queda con un grafo congelado, y el
 * `HiltWorkerFactory` no necesita conocer este tipo.
 *
 * Mientras la cola diga que queda trabajo que un reintento puede resolver, se
 * devuelve [Result.retry]; cuando no queda nada, [Result.success]. El comando o
 * la foto rechazados no cuentan como trabajo pendiente: ya tienen su estado
 * visible en la pantalla y reintentarlos sería repetir un error definitivo.
 *
 * La decisión vive en [pasadaDeGarantias], fuera de la clase, para que una
 * prueba la ejerza sin WorkManager ni Hilt.
 */
class PendingGarantiasV2Worker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    /**
     * Las corridas **que fallaron** seguidas, guardadas fuera de WorkManager.
     * `runAttemptCount` no sirve: también sube con cada `retry` por trabajo que
     * sigue en la cola (un 5xx, una referencia o una foto esperando), y tras
     * diez de ésas una sola excepción detenía todo lo pendiente.
     */
    private val fallos by lazy { preferenciasDeFallos(applicationContext) }

    override suspend fun doWork(): Result {
        val previos = fallos.getInt(LLAVE_FALLOS_GARANTIAS_V2, 0)
        val desenlace = pasadaDeGarantias(procesador(), fallosPrevios = previos)
        fallos.edit().putInt(
            LLAVE_FALLOS_GARANTIAS_V2,
            siguientesFallos(desenlace, previos)
        ).apply()
        return resultadoDe(desenlace)
    }

    private fun resultadoDe(desenlace: DesenlaceDeLaPasada): Result = when (desenlace) {
        DesenlaceDeLaPasada.Terminada -> Result.success()
        DesenlaceDeLaPasada.QuedaTrabajo -> Result.retry()
        is DesenlaceDeLaPasada.Fallo -> {
            Log.w(TAG, "Fallo al procesar la cola de garantías; reintentando", desenlace.causa)
            Result.retry()
        }
        is DesenlaceDeLaPasada.Agotada -> {
            Log.e(
                TAG,
                "Tope de intentos; ${desenlace.detenidos} comandos quedan detenidos",
                desenlace.causa
            )
            Result.failure()
        }
    }

    private fun procesador(): ProcesadorDeGarantias = EntryPointAccessors.fromApplication(
        applicationContext,
        GarantiasV2EntryPoint::class.java
    ).procesador()

    private companion object {
        const val TAG = "GarantiasV2"
    }
}

/** Tope de corridas fallidas **seguidas** antes de detener lo pendiente. */
internal const val MAX_INTENTOS_GARANTIAS_V2 = 10

/** Lo que dejó una corrida del trabajador. */
internal sealed interface DesenlaceDeLaPasada {
    data object Terminada : DesenlaceDeLaPasada
    data object QuedaTrabajo : DesenlaceDeLaPasada
    data class Fallo(val causa: Exception) : DesenlaceDeLaPasada

    /** [detenidos] es `-1` si ni siquiera se pudo marcar la cola. */
    data class Agotada(val causa: Exception, val detenidos: Int) : DesenlaceDeLaPasada
}

/**
 * Una corrida: procesa la cola y, si ya reventó [MAX_INTENTOS_GARANTIAS_V2]
 * veces **seguidas** ([fallosPrevios]), **detiene** lo que seguía pendiente.
 * Una corrida que termina o que sólo deja trabajo para después no es un fallo:
 * reinicia la cuenta ([siguientesFallos]).
 *
 * Antes, al llegar al tope, el trabajador devolvía `failure` y los comandos se
 * quedaban `pendiente` sin que nada volviera a encolarlo hasta la siguiente
 * captura: varados y sin aviso. Ahora pasan a `detenido` ("Intentos agotados")
 * y el detalle los muestra con "Reintentar".
 */
@Suppress("TooGenericExceptionCaught") // Room o red: cualquiera se reintenta
internal suspend fun pasadaDeGarantias(
    procesador: ProcesadorDeGarantias,
    fallosPrevios: Int,
    maxIntentos: Int = MAX_INTENTOS_GARANTIAS_V2
): DesenlaceDeLaPasada = try {
    val resultado = procesador.procesar()
    if (resultado.quedaTrabajo) DesenlaceDeLaPasada.QuedaTrabajo else DesenlaceDeLaPasada.Terminada
} catch (cancelada: CancellationException) {
    throw cancelada
} catch (fallo: Exception) {
    if (fallosPrevios >= maxIntentos) {
        val detenidos = try {
            procesador.detenerPorIntentosAgotados()
        } catch (cancelada: CancellationException) {
            throw cancelada
        } catch (_: Exception) {
            -1
        }
        DesenlaceDeLaPasada.Agotada(fallo, detenidos)
    } else {
        DesenlaceDeLaPasada.Fallo(fallo)
    }
}

private const val PREFS_GARANTIAS_V2 = "garantias_v2_trabajador"
internal const val LLAVE_FALLOS_GARANTIAS_V2 = "fallos_seguidos"

internal fun preferenciasDeFallos(context: Context): SharedPreferences =
    context.getSharedPreferences(PREFS_GARANTIAS_V2, Context.MODE_PRIVATE)

/**
 * "Reintentar" desde el detalle: la cuenta de fallos seguidos vuelve a cero
 * para que la siguiente corrida tenga sus [MAX_INTENTOS_GARANTIAS_V2] completos.
 */
fun reiniciarFallosDeGarantiasV2(context: Context) {
    preferenciasDeFallos(context).edit().putInt(LLAVE_FALLOS_GARANTIAS_V2, 0).apply()
}

/**
 * La cuenta de fallos seguidos después de [desenlace]: sólo un fallo la sube;
 * terminar, dejar trabajo para después o detener por tope la reinician.
 */
internal fun siguientesFallos(desenlace: DesenlaceDeLaPasada, previos: Int): Int =
    if (desenlace is DesenlaceDeLaPasada.Fallo) previos + 1 else 0

/**
 * La puerta al grafo de Hilt desde el trabajador.
 *
 * Está en el archivo del trabajador a propósito: es su única razón de existir y
 * así no se puede borrar una mitad sin que la otra deje de compilar.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface GarantiasV2EntryPoint {
    fun procesador(): ProcesadorDeGarantias
}
