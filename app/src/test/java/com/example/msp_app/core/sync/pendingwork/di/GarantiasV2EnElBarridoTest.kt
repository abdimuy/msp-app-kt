package com.example.msp_app.core.sync.pendingwork.di

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import com.example.msp_app.core.common.sync.pendingwork.domain.models.SyncContext
import com.example.msp_app.core.common.sync.pendingwork.domain.models.SyncResult
import com.example.msp_app.core.database.entities.garantiav2.GarantiaComandoPendienteEntity
import com.example.msp_app.core.sync.pendingwork.data.gates.InMemorySessionSyncGate
import com.example.msp_app.core.sync.pendingwork.data.synchronizers.GarantiasV2PendingSynchronizer
import com.example.msp_app.core.testing.RoomTestBase
import com.example.msp_app.workmanager.PENDING_GARANTIAS_V2_WORK
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * El barrido de sesión de la fábrica real con la cola de garantías v2.
 *
 * Lo que protege:
 * - Con `GARANTIAS_V2` encendido y un comando `pendiente`, abrir la app pide
 *   una pasada de `PendingGarantiasV2Worker` (antes nada lo hacía: un trabajador
 *   que terminó en `failure` dejaba la cola varada hasta la siguiente captura).
 * - Con el interruptor apagado —prod hoy— el barrido ni siquiera se registra:
 *   no corre ninguna consulta ni se encola nada nuevo.
 * - Lo `detenido` no cuenta como trabajo: sale sólo con "Reintentar".
 *
 * `runBlocking` y no `runTest` por la misma razón que `CorreccionCarreraTest`:
 * el caso de uso se protege con un `withTimeoutOrNull` y los sincronizadores
 * saltan a `Dispatchers.IO`.
 */
class GarantiasV2EnElBarridoTest : RoomTestBase() {

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    @Before
    fun prepararWorkManagerYFirebase() {
        val config = Configuration.Builder()
            .setExecutor(SynchronousExecutor())
            .setTaskExecutor(SynchronousExecutor())
            .build()
        WorkManagerTestInitHelper.initializeTestWorkManager(context, config)
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(
                context,
                FirebaseOptions.Builder()
                    .setApplicationId("1:000000000000:android:stub")
                    .setApiKey("stub-api-key")
                    .setProjectId("stub-project")
                    .build()
            )
        }
    }

    private fun barrido(garantiasV2: Boolean): Map<String, SyncResult> = runBlocking {
        PendingWorkSyncFactory.createUseCase(
            context = context,
            gate = InMemorySessionSyncGate(),
            garantiasV2 = garantiasV2
        ).execute(SyncContext(userId = "u1", userEmail = "rosa.jimenez@example.com"))
    }

    private fun sembrar(estado: String) = runBlocking {
        db.garantiaComandoDao().insertar(
            GarantiaComandoPendienteEntity(
                CLAVE = "clave-entrega-$estado",
                OPERACION = "entregar",
                METODO = "POST",
                RUTA = "v2/garantias/{folio}/entregar",
                CUERPO = "{}",
                CONTENT_TYPE = "application/json",
                DEVICE_CREATED_AT = "2026-12-14T09:00:00Z",
                ESTADO = estado,
                FOLIO_REF = "folio-local-1",
                CREADO_EN = "2026-12-14T09:00:00Z",
                ACTUALIZADO_EN = "2026-12-14T09:00:00Z"
            )
        )
    }

    private fun pasadasEncoladas(): List<WorkInfo> = WorkManager.getInstance(context)
        .getWorkInfosForUniqueWork(PENDING_GARANTIAS_V2_WORK)
        .get()
        .filterNot { it.state == WorkInfo.State.CANCELLED }

    @Test
    fun `con garantias v2 y un comando pendiente abrir la app encola una pasada`() {
        sembrar("pendiente")

        val resultados = barrido(garantiasV2 = true)

        assertEquals(
            SyncResult.Enqueued(itemCount = 1, workRequestCount = 1),
            resultados[GarantiasV2PendingSynchronizer.NAME]
        )
        assertEquals(1, pasadasEncoladas().size)
    }

    @Test
    fun `con garantias v2 apagado el barrido no existe ni encola nada`() {
        sembrar("pendiente")

        val resultados = barrido(garantiasV2 = false)

        assertFalse(resultados.containsKey(GarantiasV2PendingSynchronizer.NAME))
        assertTrue(pasadasEncoladas().isEmpty())
    }

    @Test
    fun `lo detenido no cuenta como trabajo del barrido`() {
        sembrar("detenido")

        val resultados = barrido(garantiasV2 = true)

        assertEquals(SyncResult.NothingPending, resultados[GarantiasV2PendingSynchronizer.NAME])
        assertTrue(pasadasEncoladas().isEmpty())
    }
}
