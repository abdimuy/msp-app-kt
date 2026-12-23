package com.example.msp_app.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.msp_app.core.database.dao.ClienteDao
import com.example.msp_app.core.database.dao.avisos.AvisosDao
import com.example.msp_app.core.database.dao.captura.CapturaEnCursoDao
import com.example.msp_app.core.database.dao.clientprofile.ClientProfileDao
import com.example.msp_app.core.database.dao.cobranzasync.CobranzaSyncStateDao
import com.example.msp_app.core.database.dao.enviodiagnostico.EnvioDiagnosticoDao
import com.example.msp_app.core.database.dao.garantiav2.GarantiaCatalogoDao
import com.example.msp_app.core.database.dao.garantiav2.GarantiaComandoDao
import com.example.msp_app.core.database.dao.garantiav2.GarantiaFolioDao
import com.example.msp_app.core.database.dao.garantiav2.GarantiaFotoDao
import com.example.msp_app.core.database.dao.guarantee.GuaranteeDao
import com.example.msp_app.core.database.dao.localsale.LocalSaleComboDao
import com.example.msp_app.core.database.dao.localsale.LocalSaleDao
import com.example.msp_app.core.database.dao.localsale.LocalSaleProductDao
import com.example.msp_app.core.database.dao.payment.CapturasSueltasDao
import com.example.msp_app.core.database.dao.payment.PaymentDao
import com.example.msp_app.core.database.dao.payment.PaymentImageDao
import com.example.msp_app.core.database.dao.product.ProductDao
import com.example.msp_app.core.database.dao.productInventory.ProductInventoryDao
import com.example.msp_app.core.database.dao.productInventoryImage.ProductInventoryImageDao
import com.example.msp_app.core.database.dao.sale.SaleDao
import com.example.msp_app.core.database.dao.tareas.TareaZonaDao
import com.example.msp_app.core.database.dao.ubicacion.PlazoDeEnvioDao
import com.example.msp_app.core.database.dao.ubicacion.UbicacionDeCapturaDao
import com.example.msp_app.core.database.dao.visit.VisitDao
import com.example.msp_app.core.database.dao.visit.VisitImageDao
import com.example.msp_app.core.database.dao.visit.VisitRecommendationDao
import com.example.msp_app.core.database.dao.visit.VisitaZonaDao
import com.example.msp_app.core.database.entities.AvisoEmitidoEntity
import com.example.msp_app.core.database.entities.AvisoProgramadoEntity
import com.example.msp_app.core.database.entities.CapturaEnCursoEntity
import com.example.msp_app.core.database.entities.ClientProfileEntity
import com.example.msp_app.core.database.entities.ClientProfileSignalEntity
import com.example.msp_app.core.database.entities.ClienteEntity
import com.example.msp_app.core.database.entities.CobranzaSyncStateEntity
import com.example.msp_app.core.database.entities.EnvioDiagnosticoEntity
import com.example.msp_app.core.database.entities.GuaranteeEntity
import com.example.msp_app.core.database.entities.GuaranteeEventEntity
import com.example.msp_app.core.database.entities.GuaranteeImageEntity
import com.example.msp_app.core.database.entities.LocalSaleComboEntity
import com.example.msp_app.core.database.entities.LocalSaleEntity
import com.example.msp_app.core.database.entities.LocalSaleImageEntity
import com.example.msp_app.core.database.entities.LocalSaleProductEntity
import com.example.msp_app.core.database.entities.OverduePaymentsEntity
import com.example.msp_app.core.database.entities.PaymentEntity
import com.example.msp_app.core.database.entities.PaymentImageEntity
import com.example.msp_app.core.database.entities.PlazoDeEnvioEntity
import com.example.msp_app.core.database.entities.ProductEntity
import com.example.msp_app.core.database.entities.ProductInventoryEntity
import com.example.msp_app.core.database.entities.ProductInventoryImageEntity
import com.example.msp_app.core.database.entities.SaleEntity
import com.example.msp_app.core.database.entities.TareaZonaEntity
import com.example.msp_app.core.database.entities.TareasSyncStateEntity
import com.example.msp_app.core.database.entities.UbicacionDeCapturaEntity
import com.example.msp_app.core.database.entities.VisitEntity
import com.example.msp_app.core.database.entities.VisitImageEntity
import com.example.msp_app.core.database.entities.VisitRecommendationEntity
import com.example.msp_app.core.database.entities.VisitaZonaEntity
import com.example.msp_app.core.database.entities.VisitasSyncStateEntity
import com.example.msp_app.core.database.entities.garantiav2.GarantiaCatalogoCacheEntity
import com.example.msp_app.core.database.entities.garantiav2.GarantiaComandoPendienteEntity
import com.example.msp_app.core.database.entities.garantiav2.GarantiaFolioSeguidoEntity
import com.example.msp_app.core.database.entities.garantiav2.GarantiaFotoPendienteEntity
import com.example.msp_app.core.database.migrations.MIGRATION_20_21
import com.example.msp_app.core.database.migrations.MIGRATION_21_22
import com.example.msp_app.core.database.migrations.MIGRATION_22_23
import com.example.msp_app.core.database.migrations.MIGRATION_23_24
import com.example.msp_app.core.database.migrations.MIGRATION_24_25
import com.example.msp_app.core.database.migrations.MIGRATION_25_26
import com.example.msp_app.core.database.migrations.MIGRATION_26_27
import com.example.msp_app.core.database.migrations.MIGRATION_27_28
import com.example.msp_app.core.database.migrations.MIGRATION_28_29
import com.example.msp_app.core.database.migrations.MIGRATION_29_30
import com.example.msp_app.core.database.migrations.MIGRATION_30_31
import com.example.msp_app.core.database.migrations.MIGRATION_31_32
import com.example.msp_app.core.database.migrations.MIGRATION_32_33
import com.example.msp_app.core.database.migrations.MIGRATION_33_34
import com.example.msp_app.core.database.migrations.MIGRATION_34_35
import com.example.msp_app.core.database.migrations.MIGRATION_35_36
import com.example.msp_app.core.database.migrations.MIGRATION_36_37
import com.example.msp_app.core.database.migrations.MIGRATION_38_39
import com.example.msp_app.core.database.migrations.MIGRATION_39_40
import com.example.msp_app.core.database.migrations.MIGRATION_40_41
import com.example.msp_app.core.database.migrations.MIGRATION_P3

@Database(
    entities = [
        SaleEntity::class,
        PaymentEntity::class,
        ProductEntity::class,
        VisitEntity::class,
        GuaranteeEntity::class,
        GuaranteeImageEntity::class,
        GuaranteeEventEntity::class,
        ProductInventoryEntity::class,
        ProductInventoryImageEntity::class,
        LocalSaleEntity::class,
        LocalSaleImageEntity::class,
        LocalSaleProductEntity::class,
        LocalSaleComboEntity::class,
        ClienteEntity::class,
        CobranzaSyncStateEntity::class,
        VisitImageEntity::class,
        PaymentImageEntity::class,
        VisitRecommendationEntity::class,
        ClientProfileEntity::class,
        ClientProfileSignalEntity::class,
        EnvioDiagnosticoEntity::class,
        VisitaZonaEntity::class,
        VisitasSyncStateEntity::class,
        CapturaEnCursoEntity::class,
        TareaZonaEntity::class,
        TareasSyncStateEntity::class,
        AvisoEmitidoEntity::class,
        AvisoProgramadoEntity::class,
        UbicacionDeCapturaEntity::class,
        PlazoDeEnvioEntity::class,
        GarantiaFolioSeguidoEntity::class,
        GarantiaComandoPendienteEntity::class,
        GarantiaFotoPendienteEntity::class,
        GarantiaCatalogoCacheEntity::class
    ],
    views = [OverduePaymentsEntity::class],
    version = 41,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun saleDao(): SaleDao
    abstract fun paymentDao(): PaymentDao

    abstract fun capturasSueltasDao(): CapturasSueltasDao

    /** `pago_imagenes` — los comprobantes del abono (Task 22). */
    abstract fun paymentImageDao(): PaymentImageDao
    abstract fun productDao(): ProductDao
    abstract fun visitDao(): VisitDao

    /** `visita_imagenes` — los comprobantes de la visita (Task 23). */
    abstract fun visitImageDao(): VisitImageDao

    /** `visita_recomendaciones` — el par sugerencia/desenlace (Task 19). */
    abstract fun visitRecommendationDao(): VisitRecommendationDao
    abstract fun guaranteeDao(): GuaranteeDao
    abstract fun productInventoryDao(): ProductInventoryDao
    abstract fun productInventoryImageDao(): ProductInventoryImageDao
    abstract fun localSaleDao(): LocalSaleDao
    abstract fun localSaleProduct(): LocalSaleProductDao
    abstract fun localSaleComboDao(): LocalSaleComboDao
    abstract fun clienteDao(): ClienteDao

    /**
     * `cliente_ficha` + `cliente_ficha_senales` — la ficha del cliente
     * (Task 26 / consumida por la Task 24).
     */
    abstract fun clientProfileDao(): ClientProfileDao
    abstract fun cobranzaSyncStateDao(): CobranzaSyncStateDao

    /** `envio_diagnostico` — motivo del último fallo de envío, solo diagnóstico (E-APP-063). */
    abstract fun envioDiagnosticoDao(): EnvioDiagnosticoDao

    /** `visita_zona` + `visitas_sync_state` — la agenda bajada de la zona, nunca la tabla de salida (E-APP-080). */
    abstract fun visitaZonaDao(): VisitaZonaDao

    /** `capturas_en_curso` — el marcador de "captura nunca se pierde" (E-APP-084). */
    abstract fun capturaEnCursoDao(): CapturaEnCursoDao

    /** `tarea_zona` + `tareas_sync_state` — las tareas de oficina bajadas de la zona (E-APP-121). */
    abstract fun tareaZonaDao(): TareaZonaDao

    /** `aviso_emitido` + `aviso_programado` — idempotencia de avisos y alarmas (E-APP-121). */
    abstract fun avisosDao(): AvisosDao

    /** `ubicacion_de_captura` — la ubicacion de cada captura y el estado de su envio (E-APP-145). */
    abstract fun ubicacionDeCapturaDao(): UbicacionDeCapturaDao

    /** `plazo_de_envio` — hasta cuando el worker puede retener el envio de una captura (E-APP-145). */
    abstract fun plazoDeEnvioDao(): PlazoDeEnvioDao

    /** `garantia_folios_seguidos` — la bandeja de "mis folios" (Task 11). */
    abstract fun garantiaFolioDao(): GarantiaFolioDao

    /** `garantia_comandos_pendientes` — la cola de comandos (Task 11). */
    abstract fun garantiaComandoDao(): GarantiaComandoDao

    /** `garantia_fotos_pendientes` — las fotos en espera de subir (Task 11). */
    abstract fun garantiaFotoDao(): GarantiaFotoDao

    /** `garantia_catalogos_cache` — el catálogo de acciones sin señal (Task 11). */
    abstract fun garantiaCatalogoDao(): GarantiaCatalogoDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        private const val DATABASE_NAME = "msp_db"

        fun getInstance(context: Context): AppDatabase {
            return instance ?: synchronized(this) {
                instance ?: buildDatabase(context.applicationContext, DATABASE_NAME)
                    .build().also { instance = it }
            }
        }

        /**
         * Única fuente de verdad para la configuración del builder de producción
         * (las 13 migraciones + el fallback destructivo pre-20). `getInstance`
         * llama a esta función; los tests de migración de este mismo módulo
         * (`internal`, visible por friend-path del compilador Kotlin/AGP entre
         * `main` y su propio `test` source set) también, en vez de duplicar esta
         * lista a mano. Evita una segunda fuente de verdad: si mañana cambia
         * (nueva migración, nuevo flag), un test que la hubiera copiado a mano
         * podría seguir en verde mientras producción se comporta distinto.
         *
         * `fallbackToDestructiveMigrationFrom` enumera versiones históricas de
         * schema (1..19, previas a que existiera migración incremental) — son
         * literales de un catálogo cerrado y ya congelado, no "cifras mágicas"
         * de negocio; nombrarlas una por una (`SCHEMA_VERSION_1`...) sería puro
         * ruido sin ganar legibilidad.
         */
        @Suppress("MagicNumber")
        internal fun buildDatabase(
            context: Context,
            name: String
        ): RoomDatabase.Builder<AppDatabase> {
            return Room.databaseBuilder(context, AppDatabase::class.java, name)
                .addMigrations(
                    MIGRATION_20_21,
                    MIGRATION_21_22,
                    MIGRATION_22_23,
                    MIGRATION_23_24,
                    MIGRATION_24_25,
                    MIGRATION_25_26,
                    MIGRATION_26_27,
                    MIGRATION_27_28,
                    MIGRATION_28_29,
                    MIGRATION_29_30,
                    MIGRATION_30_31,
                    MIGRATION_31_32,
                    MIGRATION_32_33,
                    MIGRATION_33_34,
                    MIGRATION_34_35,
                    MIGRATION_35_36,
                    MIGRATION_36_37,
                    MIGRATION_P3,
                    MIGRATION_38_39,
                    MIGRATION_39_40,
                    MIGRATION_40_41
                )
                .fallbackToDestructiveMigrationFrom(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 18, 19)
        }

        @androidx.annotation.VisibleForTesting
        fun setInstanceForTesting(database: AppDatabase) {
            instance = database
        }

        @androidx.annotation.VisibleForTesting
        fun clearInstance() {
            instance?.close()
            instance = null
        }
    }
}
