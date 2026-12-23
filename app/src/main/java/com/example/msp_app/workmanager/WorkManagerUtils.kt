package com.example.msp_app.workmanager

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.example.msp_app.core.common.time.AppClock
import com.example.msp_app.core.visitas.envio.UltimaConciliacionDeVisitas
import com.example.msp_app.workers.ClienteSyncWorker
import com.example.msp_app.workers.CobranzaReconcileWorker
import com.example.msp_app.workers.DiaDeCobroWorker
import com.example.msp_app.workers.PendingGarantiasV2Worker
import com.example.msp_app.workers.PendingGuaranteeEventsWorker
import com.example.msp_app.workers.PendingGuaranteesWorker
import com.example.msp_app.workers.PendingLocalSalesWorker
import com.example.msp_app.workers.PendingPaymentsWorker
import com.example.msp_app.workers.PendingVisitsWorker
import com.example.msp_app.workers.RefrescarSaldoDeVentaWorker
import com.example.msp_app.workers.ReparacionDeCondonacionesWorker
import com.example.msp_app.workers.ResolucionDeCapturasSueltasWorker
import com.example.msp_app.workers.UbicacionTardiaDeVisitaWorker
import com.example.msp_app.workers.VisitsDailyReconcileWorker
import com.example.msp_app.workers.VisitsReconcileWorker
import java.util.concurrent.TimeUnit

/**
 * `ExistingWorkPolicy.KEEP` is not a default here — it is the only policy
 * these five pending-work functions know how to produce. `REPLACE` cancels
 * whatever is already running under the same unique name; `KEEP` only ever
 * skips a fresh enqueue while that existing work is still
 * ENQUEUED/RUNNING/BLOCKED, and once it reaches a terminal state
 * (SUCCEEDED/FAILED/CANCELLED) `KEEP` enqueues the new request exactly like
 * `REPLACE` would — so `REPLACE` never rescues anything `KEEP` doesn't
 * already recover for free, and its only real effect is cancelling a live
 * upload and risking a duplicate send. These five cover the money path
 * (payments, visits, guarantees, guarantee events, local sales), so a
 * `replace` parameter that a caller could set to `true` was a standing
 * invitation to reopen that risk — removed instead of merely discouraged.
 * See `SyncAllPendingWorkUseCase` KDoc for the full audit (Task 6).
 */
fun enqueuePendingPaymentsWorker(context: Context, paymentId: String) {
    val constraints = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .build()

    val input = workDataOf("payment_id" to paymentId)

    val request = OneTimeWorkRequestBuilder<PendingPaymentsWorker>()
        .setConstraints(constraints)
        .setInputData(input)
        .build()

    val uniqueName = "sync_pending_payments_$paymentId"

    WorkManager.getInstance(context)
        .enqueueUniqueWork(uniqueName, ExistingWorkPolicy.KEEP, request)
}

/**
 * Nombre único del refresco de saldo de UNA venta: uno por cargo.
 */
fun refrescoDeSaldoUniqueWorkName(cargo: Int): String = "refrescar_saldo_$cargo"

/**
 * Encola el refresco del saldo de la venta del [cargo] contra el servidor
 * ([RefrescarSaldoDeVentaWorker]), con red obligatoria y backoff exponencial.
 *
 * ## `APPEND_OR_REPLACE`, y no el `KEEP` del resto de este archivo
 *
 * `KEEP` descarta el encolado nuevo mientras haya uno vivo, y "vivo" incluye
 * `RUNNING`. Un refresco que ya está corriendo y ya pasó su transacción NO sirve
 * para una segunda condonación rechazada de la misma venta: leyó la suma de lo
 * no reconocido antes de la nueva marca. Con `KEEP` el segundo refresco se
 * perdía y el saldo se quedaba abajo sin corrección (ZZ1, tercera compuerta
 * posterior del 2026-09-27). `APPEND_OR_REPLACE` encadena el nuevo DETRÁS del
 * vivo, así que siempre corre un refresco posterior a la última marca; y si el
 * anterior terminó en falla o cancelado, lo reemplaza en vez de heredar su
 * falla.
 *
 * El argumento de `KEEP` en el camino del dinero —no cancelar una subida en
 * vuelo— no aplica aquí: este trabajo no sube nada, y encadenar no cancela.
 */
fun enqueueRefrescoDeSaldo(context: Context, zona: Int, cargo: Int) {
    val request = OneTimeWorkRequestBuilder<RefrescarSaldoDeVentaWorker>()
        .setConstraints(
            Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
        )
        .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, REFRESCO_BACKOFF_SEGUNDOS, TimeUnit.SECONDS)
        .setInputData(
            workDataOf(
                RefrescarSaldoDeVentaWorker.KEY_ZONA to zona,
                RefrescarSaldoDeVentaWorker.KEY_CARGO to cargo
            )
        )
        .build()
    val nombre = refrescoDeSaldoUniqueWorkName(cargo)
    WorkManager.getInstance(context)
        .enqueueUniqueWork(nombre, ExistingWorkPolicy.APPEND_OR_REPLACE, request)
}

private const val REFRESCO_BACKOFF_SEGUNDOS = 30L

/**
 * Encola la reparación única de condonaciones ([ReparacionDeCondonacionesWorker])
 * **si todavía no se completó** en este teléfono. Se llama en cada arranque
 * (`CobranzaSyncObserver`, ya con sesión): mientras la bandera no esté marcada,
 * la reparación sigue pendiente; en cuanto se marca, esto no encola nada más.
 *
 * `KEEP`: una reparación ya en cola o corriendo sirve igual, y ninguna corrida
 * pisa a otra.
 */
fun enqueueReparacionDeCondonacionesSiFalta(context: Context) {
    val prefs = ReparacionDeCondonacionesWorker.preferenciasDeLaReparacion(context)
    if (prefs.getBoolean(ReparacionDeCondonacionesWorker.BANDERA, false)) return
    val request = OneTimeWorkRequestBuilder<ReparacionDeCondonacionesWorker>()
        .setConstraints(
            Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
        )
        .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, REFRESCO_BACKOFF_SEGUNDOS, TimeUnit.SECONDS)
        .build()
    WorkManager.getInstance(context).enqueueUniqueWork(
        ReparacionDeCondonacionesWorker.NOMBRE_UNICO,
        ExistingWorkPolicy.KEEP,
        request
    )
}

/**
 * Encola la resolución de capturas sueltas ([ResolucionDeCapturasSueltasWorker],
 * E-APP-048). Se llama en cada arranque (`CobranzaSyncObserver`, ya con sesión).
 * `KEEP`: una corrida en cola o en curso sirve igual, y ninguna pisa a otra.
 */
fun enqueueResolucionDeCapturasSueltas(context: Context) {
    val request = OneTimeWorkRequestBuilder<ResolucionDeCapturasSueltasWorker>()
        .setConstraints(
            Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
        )
        .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, REFRESCO_BACKOFF_SEGUNDOS, TimeUnit.SECONDS)
        .build()
    WorkManager.getInstance(context).enqueueUniqueWork(
        ResolucionDeCapturasSueltasWorker.NOMBRE_UNICO,
        ExistingWorkPolicy.KEEP,
        request
    )
}

fun enqueuePendingVisitsWorker(context: Context, visitId: String) {
    val constraints = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .build()

    val input = workDataOf("visit_id" to visitId)
    val request = OneTimeWorkRequestBuilder<PendingVisitsWorker>()
        .setConstraints(constraints)
        .setInputData(input)
        .build()

    val uniqueName = "sync_pending_visit_$visitId"

    WorkManager.getInstance(context)
        .enqueueUniqueWork(uniqueName, ExistingWorkPolicy.KEEP, request)
}

/**
 * E-APP-129: encola la subida de la ubicación tardía de una visita
 * ([UbicacionTardiaDeVisitaWorker]). Nombre único por visita y `KEEP`: el
 * trabajo lee la fila de Room en cada intento, así que uno ya encolado ve la
 * ubicación más reciente. Con red, con espera creciente.
 */
fun enqueueUbicacionTardiaDeVisita(context: Context, visitId: String) {
    val constraints = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .build()
    val request = OneTimeWorkRequestBuilder<UbicacionTardiaDeVisitaWorker>()
        .setConstraints(constraints)
        .setInputData(workDataOf(UbicacionTardiaDeVisitaWorker.CLAVE_VISIT_ID to visitId))
        .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, UBICACION_BACKOFF_SEGUNDOS, TimeUnit.SECONDS)
        .build()
    WorkManager.getInstance(context)
        .enqueueUniqueWork("ubicacion_tardia_visita_$visitId", ExistingWorkPolicy.KEEP, request)
}

private const val UBICACION_BACKOFF_SEGUNDOS = 30L

fun enqueuePendingGuaranteesWorker(context: Context, guaranteeExternalId: String) {
    val constraints = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .build()

    val input = workDataOf("guarantee_external_id" to guaranteeExternalId)
    val request = OneTimeWorkRequestBuilder<PendingGuaranteesWorker>()
        .setConstraints(constraints)
        .setInputData(input)
        .build()

    val uniqueName = "sync_pending_guarantee_$guaranteeExternalId"

    WorkManager.getInstance(context)
        .enqueueUniqueWork(uniqueName, ExistingWorkPolicy.KEEP, request)
}

fun enqueuePendingGuaranteeEventsWorker(context: Context) {
    val constraints = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .build()

    val input = workDataOf("event_id" to "batch_events")
    val request = OneTimeWorkRequestBuilder<PendingGuaranteeEventsWorker>()
        .setConstraints(constraints)
        .setInputData(input)
        .build()

    val uniqueName = "sync_pending_guarantee_events"

    WorkManager.getInstance(context)
        .enqueueUniqueWork(uniqueName, ExistingWorkPolicy.KEEP, request)
}

/** Nombre del trabajo único de la cola de captura de garantías v2. */
const val PENDING_GARANTIAS_V2_WORK = "sync_pending_garantias_v2"

/**
 * Pide una pasada de la cola de garantías v2 ([PendingGarantiasV2Worker]).
 *
 * `KEEP`, como todo el camino del dinero: si ya hay una pasada en cola o en
 * curso, esta llamada no la cancela ni encola una segunda. Con `REPLACE`, dos
 * capturas seguidas cancelarían la subida en vuelo y podrían duplicar el
 * comando (D3, mutante A10).
 *
 * El trabajo pide red: sin señal, WorkManager lo deja esperando y la cola no
 * gasta intentos. La app puede seguir capturando; el comando ya está en Room.
 */
fun enqueuePendingGarantiasV2Worker(context: Context) {
    val constraints = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .build()

    val request = OneTimeWorkRequestBuilder<PendingGarantiasV2Worker>()
        .setConstraints(constraints)
        .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, REFRESCO_BACKOFF_SEGUNDOS, TimeUnit.SECONDS)
        .build()

    WorkManager.getInstance(context)
        .enqueueUniqueWork(PENDING_GARANTIAS_V2_WORK, ExistingWorkPolicy.KEEP, request)
}

/**
 * Nombre del trabajo único de WorkManager para la subida de una venta local — FUENTE ÚNICA
 * (Minor #4 de la ronda 1 de arreglo de Task 3: antes este literal estaba duplicado en
 * `WorkManagerReencolarSubidaAdapter.cancelarTrabajoEncolado`; renombrar en un lado sin el otro
 * dejaba de cancelar SIN que nada fallara — ni un test, ni un error de compilación).
 */
fun localSaleUniqueWorkName(localSaleId: String): String = "sync_pending_local_sale_$localSaleId"

fun enqueuePendingLocalSalesWorker(context: Context, localSaleId: String, userEmail: String) {
    val constraints = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .build()

    val input = workDataOf(
        "local_sale_id" to localSaleId,
        "user_email" to userEmail
    )

    val request = OneTimeWorkRequestBuilder<PendingLocalSalesWorker>()
        .setConstraints(constraints)
        .setInputData(input)
        .build()

    WorkManager.getInstance(context)
        .enqueueUniqueWork(localSaleUniqueWorkName(localSaleId), ExistingWorkPolicy.KEEP, request)
}

/** Nombre del trabajo único que reconcilia **ya**, al abrir la app. */
const val COBRANZA_RECONCILE_NOW_WORK = "cobranza_reconcile_now"

/** Nombre del trabajo único que mantiene la cadencia de respaldo. */
const val COBRANZA_RECONCILE_PERIODIC_WORK = "cobranza_reconcile_periodic"

/**
 * Cadencia de respaldo del reconciliador.
 *
 * Son 15 y no 5 minutos porque **15 es el piso de WorkManager**
 * (`PeriodicWorkRequest.MIN_PERIODIC_INTERVAL_MILLIS`): pedir menos no acorta
 * nada, lo sube en silencio. La cobertura real de los 5 minutos originales la
 * da [enqueueCobranzaReconcileNowWorker], que corre en cada apertura.
 */
const val COBRANZA_RECONCILE_PERIOD_MINUTES = 15L

/**
 * Reconcilia **de inmediato**, sin retraso inicial.
 *
 * El bucle anterior vivía en el ciclo de vida de la UI con el `delay` **antes**
 * de la primera vuelta y moría en `ON_STOP`: exigía cinco minutos seguidos en
 * primer plano cuando el uso real son ráfagas de segundos, así que nunca corrió
 * en la flota. Reconciliar primero y esperar después es el orden, no un detalle.
 *
 * `KEEP` para que abrir y cerrar la app varias veces seguidas no apile
 * corridas: si ya hay una sin terminar, se conserva.
 *
 * **Arreglo B:** hasta acá esta función llevaba un `replace: Boolean = false`
 * que ningún llamador usaba y que era el único camino vivo a
 * `ExistingWorkPolicy.REPLACE` en todo el encolado de dinero. Es exactamente el
 * parámetro que la Task 6 ya había borrado de las cinco funciones de trabajo
 * pendiente, por la misma razón: `REPLACE` cancela lo que esté corriendo bajo
 * el mismo nombre único y no rescata nada que `KEEP` no recupere solo (cuando
 * el trabajo previo llega a un estado terminal, `KEEP` encola igual). Un
 * parámetro muerto que solo puede hacer daño se borra, no se documenta.
 */
fun enqueueCobranzaReconcileNowWorker(context: Context) {
    val constraints = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .build()

    val request = OneTimeWorkRequestBuilder<CobranzaReconcileWorker>()
        .setConstraints(constraints)
        .build()

    WorkManager.getInstance(context)
        .enqueueUniqueWork(COBRANZA_RECONCILE_NOW_WORK, ExistingWorkPolicy.KEEP, request)
}

/**
 * Cadencia de respaldo del reconciliador, ya fuera del ciclo de vida: sigue
 * corriendo aunque el cobrador cierre la app a los pocos segundos.
 */
fun enqueueCobranzaReconcilePeriodicWorker(context: Context) {
    val constraints = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .build()

    val request = PeriodicWorkRequestBuilder<CobranzaReconcileWorker>(
        COBRANZA_RECONCILE_PERIOD_MINUTES,
        TimeUnit.MINUTES
    )
        .setConstraints(constraints)
        .build()

    WorkManager.getInstance(context)
        .enqueueUniquePeriodicWork(
            COBRANZA_RECONCILE_PERIODIC_WORK,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
}

/** Nombre del trabajo único que reconcilia visitas **ya**, al abrir la app. */
const val VISITS_RECONCILE_NOW_WORK = "visits_reconcile_now"

/** Nombre del trabajo único que mantiene la cadencia de respaldo de visitas. */
const val VISITS_RECONCILE_PERIODIC_WORK = "visits_reconcile_periodic"

/**
 * Cadencia de respaldo del reconciliador de visitas — mismo valor que
 * [COBRANZA_RECONCILE_PERIOD_MINUTES] y por la misma razón: 15 es el piso de
 * WorkManager (`PeriodicWorkRequest.MIN_PERIODIC_INTERVAL_MILLIS`), no una
 * eleccion de negocio. Sin razon documentada para desviarse, Task 11 usa el
 * mismo numero que cobranza en vez de inventar uno nuevo.
 */
const val VISITS_RECONCILE_PERIOD_MINUTES = 15L

/**
 * Reconcilia visitas **de inmediato**, sin retraso inicial — disparador de
 * "abrir la app". `KEEP`: si ya hay una corrida sin terminar (p. ej. el
 * disparador de conectividad la encolo hace un instante), esta llamada no la
 * cancela ni encola una segunda; y aunque WorkManager encolara ambas, el
 * mutex de proceso en `TriggerVisitsReconciliationUseCase` deja pasar una
 * sola. Ver `VisitsReconcileWorker`.
 */
fun enqueueVisitsReconcileNowWorker(context: Context) {
    val constraints = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .build()

    val request = OneTimeWorkRequestBuilder<VisitsReconcileWorker>()
        .setConstraints(constraints)
        .build()

    WorkManager.getInstance(context)
        .enqueueUniqueWork(VISITS_RECONCILE_NOW_WORK, ExistingWorkPolicy.KEEP, request)
}

/**
 * Cadencia de respaldo del reconciliador de visitas, fuera del ciclo de vida
 * de la UI: sigue corriendo aunque el cobrador cierre la app a los pocos
 * segundos de abrirla.
 */
fun enqueueVisitsReconcilePeriodicWorker(context: Context) {
    val constraints = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .build()

    val request = PeriodicWorkRequestBuilder<VisitsReconcileWorker>(
        VISITS_RECONCILE_PERIOD_MINUTES,
        TimeUnit.MINUTES
    )
        .setConstraints(constraints)
        .build()

    WorkManager.getInstance(context)
        .enqueueUniquePeriodicWork(
            VISITS_RECONCILE_PERIODIC_WORK,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
}

/** Trabajo periódico de la reconciliación inversa de visitas (plan visitas P1, Tarea 13). */
const val VISITS_DAILY_RECONCILE_WORK = "visits_daily_reconcile"

/** Corrida única al abrir la app si la última completa tiene más de 24 h. */
const val VISITS_DAILY_RECONCILE_NOW_WORK = "visits_daily_reconcile_now"

/** Cadencia del spec §4.6: una vez al día. */
const val VISITS_DAILY_RECONCILE_PERIOD_HOURS = 24L

/**
 * Reconciliación inversa cada 24 h, con red. `KEEP`: re-registrar en cada
 * sesión no reinicia el periodo. Ver `VisitsDailyReconcileWorker`.
 */
fun enqueueVisitsDailyReconcilePeriodicWorker(context: Context) {
    val constraints = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .build()

    val request = PeriodicWorkRequestBuilder<VisitsDailyReconcileWorker>(
        VISITS_DAILY_RECONCILE_PERIOD_HOURS,
        TimeUnit.HOURS
    )
        .setConstraints(constraints)
        .build()

    WorkManager.getInstance(context)
        .enqueueUniquePeriodicWork(
            VISITS_DAILY_RECONCILE_WORK,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
}

/**
 * Al abrir la app (spec §4.6): si la última reconciliación inversa completa
 * tiene más de 24 h —o nunca corrió—, encola una corrida única con red y
 * `KEEP`. El periódico solo no basta: WorkManager puede diferirlo días en un
 * teléfono con ahorro de batería.
 */
fun enqueueVisitsDailyReconcileIfDue(context: Context, clock: AppClock = AppClock.System) {
    if (!UltimaConciliacionDeVisitas.vencida(
            UltimaConciliacionDeVisitas.leer(context),
            clock.now()
        )
    ) {
        return
    }

    val constraints = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .build()

    val request = OneTimeWorkRequestBuilder<VisitsDailyReconcileWorker>()
        .setConstraints(constraints)
        .build()

    WorkManager.getInstance(context)
        .enqueueUniqueWork(VISITS_DAILY_RECONCILE_NOW_WORK, ExistingWorkPolicy.KEEP, request)
}

fun enqueueClienteSyncWorker(context: Context) {
    val constraints = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .build()

    val request = PeriodicWorkRequestBuilder<ClienteSyncWorker>(3, TimeUnit.HOURS)
        .setConstraints(constraints)
        .build()

    WorkManager.getInstance(context)
        .enqueueUniquePeriodicWork(
            "sync_clientes",
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
}

/**
 * El día de cobro (spec `2026-11-11-dia-de-cobro` §10): una corrida única al abrir
 * la app con la zona del cobrador, más un periódico de 24 h como respaldo. El
 * worker decide si toca bajar (una vez al día); aquí solo se programa. **No
 * comparte nada con el sync de pagos y saldos.**
 */
fun enqueueDiaDeCobro(context: Context, zona: Int) {
    val constraints = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .build()
    val manager = WorkManager.getInstance(context)

    manager.enqueueUniqueWork(
        "dia_de_cobro_ahora",
        // REPLACE y no KEEP: si cambió la zona mientras el trabajo anterior esperaba
        // red, KEEP descartaría la zona nueva. (El worker, además, toma la zona
        // ACTUAL del cobrador por encima de la que viaja aquí.)
        ExistingWorkPolicy.REPLACE,
        OneTimeWorkRequestBuilder<DiaDeCobroWorker>()
            .setConstraints(constraints)
            .setInputData(workDataOf(DiaDeCobroWorker.KEY_ZONA to zona))
            .build()
    )
    manager.enqueueUniquePeriodicWork(
        "dia_de_cobro_diario",
        ExistingPeriodicWorkPolicy.KEEP,
        PeriodicWorkRequestBuilder<DiaDeCobroWorker>(1, TimeUnit.DAYS)
            .setConstraints(constraints)
            .build()
    )
}
