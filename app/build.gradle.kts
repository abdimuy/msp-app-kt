import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.google.services)
    alias(libs.plugins.ksp)
    alias(libs.plugins.ktlint)
    // Hilt aplicado directo (NO vía convention plugin `msp.hilt`): `:app` ya
    // aplica `alias(libs.plugins.ksp)` arriba para Room, y `msp.hilt` también
    // hace `pluginManager.apply("com.google.devtools.ksp")` — se evita el
    // doble-apply usando solo el alias de Hilt + sus deps a mano. `msp.hilt`
    // queda reservado para módulos nuevos `:core:*`/`:feature:*`.
    alias(libs.plugins.hilt.android)
    alias(libs.plugins.pitest.android)
}

fun loadProperties(file: File): Properties {
    val properties = Properties()
    if (file.exists()) {
        file.inputStream().use { input ->
            properties.load(input)
        }
    }
    return properties
}

val localProps = loadProperties(rootProject.file("local.properties"))

// ── LOCAL backend hosts (debug builds only) ────────────────────────────────
// Per-developer, overridable in local.properties (gitignored). Defaults target
// the Android emulator, where 10.0.2.2 is an alias for the host machine. On a
// physical device set LOCAL_API_HOST to your Mac's LAN IP. The Go API and the
// Node legacy must listen on different ports locally (both default to 3001 in
// their own repos, so the legacy here defaults to 3000).
val localApiHost = localProps.getProperty("LOCAL_API_HOST", "10.0.2.2")!!
val localV2Port = localProps.getProperty("LOCAL_V2_PORT", "3001")!!
val localLegacyPort = localProps.getProperty("LOCAL_LEGACY_PORT", "3000")!!
val localV2Url = "http://$localApiHost:$localV2Port/"
val localLegacyUrl = "http://$localApiHost:$localLegacyPort/"

fun gitShortSha(): String = try {
    ProcessBuilder("git", "rev-parse", "--short", "HEAD")
        .directory(rootDir)
        .start().inputStream.bufferedReader().readText().trim()
        .ifEmpty { "nogit" }
} catch (e: Exception) {
    "nogit"
}

val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = loadProperties(keystorePropertiesFile)

val mapsApiKey = localProps.getProperty("MAPS_API_KEY", "")!!
if (mapsApiKey.isEmpty()) {
    logger.warn("MAPS_API_KEY not found in local.properties")
    logger.warn("Please add your Google Maps API Key to local.properties:")
    logger.warn("MAPS_API_KEY=your_api_key_here")
    throw GradleException("MAPS_API_KEY is required in local.properties")
}

android {
    namespace = "com.example.msp_app"
    compileSdk = 35

    signingConfigs {
        create("release") {
            if (keystorePropertiesFile.exists()) {
                storeFile = file(keystoreProperties["storeFile"] as String)
                storePassword = keystoreProperties["storePassword"] as String
                keyAlias = keystoreProperties["keyAlias"] as String
                keyPassword = keystoreProperties["keyPassword"] as String
            }
        }
    }

    defaultConfig {
        applicationId = "com.example.msp_app"
        minSdk = 24
        targetSdk = 35
        versionCode = 70
        versionName = "2.22.1"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        manifestPlaceholders["MAPS_API_KEY"] = mapsApiKey
        buildConfigField("String", "MAPS_API_KEY", "\"$mapsApiKey\"")
    }

    buildTypes {
        getByName("debug") {
            isMinifyEnabled = false
            isShrinkResources = false
        }
        getByName("release") {
            signingConfig = if (keystorePropertiesFile.exists()) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            manifestPlaceholders["MAPS_API_KEY"] = mapsApiKey
            buildConfigField("String", "MAPS_API_KEY", "\"$mapsApiKey\"")
        }
    }

    // ── 3 entornos = 3 flavors (dimensión `environment`) ──────────────────────
    // El flavor ES el entorno; se elige en código (Build Variant) y cada uno es
    // de primera clase, independiente de debug/release:
    //
    //   devlocal  → Firebase dev  + APIs LOCALES (tu máquina, local.properties)
    //   devserver → Firebase dev  + APIs del server de pruebas (apidev/apidb)
    //   prod      → Firebase prod + APIs de producción
    //
    // `devlocal` se declara primero y va primero alfabéticamente (devlocal <
    // devserver < prod), así el variant por defecto que abre el ▶ de Android
    // Studio —sin tocar nada— es `devlocalDebug`. `devlocal` y `devserver`
    // comparten el proyecto Firebase dev y usan sufijo `.test` (su
    // google-services registra ese package). Nota: el flavor NO puede llamarse
    // "test" — AGP lo rechaza (choca con el source set de tests `src/test/`).
    flavorDimensions += "environment"
    productFlavors {
        create("devlocal") {
            dimension = "environment"
            applicationIdSuffix = ".test"
            versionNameSuffix = "-local+${gitShortSha()}"
            resValue("string", "app_name", "msp-app LOCAL")
            // Hosts/puertos por desarrollador desde local.properties (def 10.0.2.2).
            buildConfigField("String", "V2_BASE_URL", "\"$localV2Url\"")
            buildConfigField("String", "LEGACY_BASE_URL", "\"$localLegacyUrl\"")
            buildConfigField("String", "IMAGES_BASE_URL", "\"https://mspimagenes.loclx.io/\"")
            // Pagos por el API v2 (msp-api Go). En test los pagos entran por
            // /v2/cobranza/pagos; un fallido queda capturado server-side.
            buildConfigField("boolean", "PAGOS_USE_V2", "true")
            // Visitas por el API v2 (msp-api Go), mismo host que pagos.
            buildConfigField("boolean", "VISITAS_USE_V2", "true")
            // Captura de garantías v2 (:feature:garantias). Sólo en este sabor:
            // el brief de la tarea 11 la quiere alcanzable únicamente en
            // devlocal mientras el sistema legado sigue siendo el del menú.
            buildConfigField("boolean", "GARANTIAS_V2", "true")
        }
        // RETIRADO como entorno de pruebas remoto: su único túnel de API v2
        // (apidev.loclx.io) pasó a ser el de producción. Si este flavor
        // siguiera apuntando ahí con PAGOS_USE_V2=true, cualquier APK de
        // prueba en campo escribiría pagos en la base de producción.
        // Para probar contra un servidor usa `devlocal`, que toma host y
        // puerto de local.properties. No reactivar sin un túnel propio.
        create("devserver") {
            dimension = "environment"
            applicationIdSuffix = ".test"
            versionNameSuffix = "-dev+${gitShortSha()}"
            resValue("string", "app_name", "msp-app DEV")
            buildConfigField("String", "V2_BASE_URL", "\"https://devserver-retirado.invalid/\"")
            buildConfigField("String", "LEGACY_BASE_URL", "\"https://apidb.loclx.io/\"")
            buildConfigField("String", "IMAGES_BASE_URL", "\"https://mspimagenes.loclx.io/\"")
            buildConfigField("boolean", "PAGOS_USE_V2", "false")
            buildConfigField("boolean", "VISITAS_USE_V2", "false")
            buildConfigField("boolean", "GARANTIAS_V2", "false")
        }
        create("prod") {
            dimension = "environment"
            resValue("string", "app_name", "msp-app")
            buildConfigField("String", "LEGACY_BASE_URL", "\"https://msp2025.loclx.io/\"")
            // apidev.loclx.io dejó de ser el túnel de pruebas y ES el del API
            // Go de PRODUCCIÓN (no se consiguió un túnel adicional). Ya apunta
            // a la instancia que corre contra MUEBLERA_SNP.FDB en el puerto
            // 3011, con Firebase msp-db-1c2ce. El entorno de pruebas remoto
            // quedó retirado a cambio; ver el comentario del flavor devserver.
            buildConfigField("String", "V2_BASE_URL", "\"https://apidev.loclx.io/\"")
            buildConfigField("String", "IMAGES_BASE_URL", "\"https://mspimagenes.loclx.io/\"")
            // La condición que mantenía estos dos en false era "hasta que
            // exista un host Go de producción" (ver PendingPaymentsWorker).
            // Ya existe: es apidev.loclx.io, arriba. Captura de pagos y de
            // visitas pasan al Go, sin envío dual: el worker elige uno u otro.
            buildConfigField("boolean", "PAGOS_USE_V2", "true")
            buildConfigField("boolean", "VISITAS_USE_V2", "true")
            // Garantías v2 encendida en producción desde 2.22.0 (28-dic-2026):
            // el API Go con garantías ya corre en apidev.loclx.io. Las
            // garantías del sistema legado pendientes en el teléfono se siguen
            // enviando: sus sincronizadores no dependen de esta bandera.
            buildConfigField("boolean", "GARANTIAS_V2", "true")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
        isCoreLibraryDesugaringEnabled = true
    }
    kotlinOptions {
        jvmTarget = "11"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            // La JVM forkeada de los unit tests usa el heap default (~512m),
            // insuficiente para la suite de Robolectric (cada test carga un
            // classloader de ~100M) → OOM/SIGSEGV. Le damos heap y metaspace.
            all {
                it.maxHeapSize = "2g"
                it.jvmArgs("-XX:MaxMetaspaceSize=1g")
            }
        }
    }
}

// `prod` solo se compila como RELEASE (APK de producción). Deshabilitamos
// `prodDebug` para que el ▶ de Android Studio —que siempre prefiere un variant
// debug— no pueda quedarse en prod: el único default posible es `devlocalDebug`
// (dev Firebase + API local). `devlocalRelease` tampoco tiene sentido.
androidComponents {
    beforeVariants { variant ->
        if (variant.name == "prodDebug" || variant.name == "devlocalRelease") {
            variant.enable = false
        }
        // Los unit tests corren sobre Robolectric y buena parte son de Compose
        // (`createComposeRule`), que necesita `androidx.compose.ui:ui-test-manifest`
        // para resolver `androidx.activity.ComponentActivity`. Ese artefacto es
        // debug-only POR DISEÑO — declara una Activity que no debe viajar en el
        // APK de producción — así que en un variant release el manifiesto no
        // existe y los tests truenan con "Unable to resolve activity ...
        // ComponentActivity" (robolectric/robolectric#4736).
        //
        // El source set de tests es UNO SOLO (`src/test`): el build type no
        // cambia qué se prueba, solo si la tarea puede levantar el host. Así
        // que la tarea de test del release se apaga y el gate es la debug
        // (`testDevlocalDebugUnitTest`), que sí corre la suite completa. Nada
        // de meter `ui-test-manifest` en `releaseImplementation`: eso mete
        // andamiaje de prueba en el APK que instalan los cobradores.
        variant.enableUnitTest = variant.buildType != "release"
    }
}

dependencies {

    implementation(project(":core:common"))
    // Compuerta de versión mínima (pantalla de bloqueo sin salida + descarga
    // del APK por wifi). `:app` provee el único binding que ese módulo deja
    // abierto —`AppBuildInfo`, que sale de SU `BuildConfig`— en
    // `di/AppGateBuildInfoModule.kt`, mismo criterio con el que provee
    // `AppThemePort`/`UserCyclePort` a los módulos feature.
    implementation(project(":core:appgate"))
    implementation(project(":core:database"))
    // Política única de entrega garantizada (tabla de decisión + puerto de
    // verificación). Ver docs/module-standards/ENTREGA_GARANTIZADA.md.
    implementation(project(":core:upload"))
    // FontSizeLevel/LocalFontSizeLevel/LocalReduceMotion (fundación de Configuración) —
    // MainActivity los consume directo para el override Opción C de la raíz de composición
    // (no llegan transitivos: `:core:settings`/`:feature:collectionReport` los declaran
    // `implementation`, no `api`).
    implementation(project(":core:designsystem"))
    // Menú lateral nuevo (plan 2026-10-06-menu-lateral): puertos, hoja y contenedor.
    // Los adaptadores viven aquí porque leen Room, DataStore y `ReunirCartera`.
    implementation(project(":core:navegacion"))
    // ConnectivityMonitor + su módulo Hilt (Task 5, Plan 4) — mismo package
    // `com.example.msp_app.core.network`, ningún import de consumidor cambia.
    implementation(project(":core:network"))
    // Uso de datos (E-APP-171..175): contador, reporte diario y pantalla.
    implementation(project(":core:datos"))
    implementation(project(":feature:usoDeDatos"))
    // Telemetry (puerto) + DurableTelemetry/StubTelemetrySink cableados por
    // Hilt vía TelemetryModule (Task 4, Plan 4) — Task 8 (cierre) cablea
    // LocalTelemetry en la raíz Compose de :app (MainActivity) para que
    // ScreenScope/Modifier.trackClick tengan un Telemetry real en toda la app.
    implementation(project(":core:telemetry"))
    // SettingsRepository (fundación de Configuración: tamaño de letra, privacidad,
    // reduce-motion — spec 2026-08-10-configuracion-tamano-letra-design.md). Consumido
    // por `MainActivity` (override Opción C de `LocalDensity` + `LocalReduceMotion`
    // en la raíz de composición).
    implementation(project(":core:settings"))
    // Dictado por voz (`:core:speech`). `:app` lo declara aunque quien lo usa sea
    // `:feature:visitas`, y por dos razones concretas: los `@Module` de Hilt de
    // un módulo transitivo no entran al grafo de la app por sí solos, y
    // `NetworkKillSwitchGuardTest` exige que TODO `@Module` del árbol de fuentes
    // llegue al classpath de prueba de `:app` — un módulo que la guarda no ve es
    // un módulo sin guarda.
    implementation(project(":core:speech"))
    // Piloto del reporte de cobranza unificado (Plan 5). `:app` provee el adapter
    // real de `UserCyclePort` (Firestore userData) en su composition root y monta
    // `CollectionReportScreen`/`...Tier2` en la ruta `daily_reports`.
    implementation(project(":feature:collectionReport"))
    // Compartir tarjetas de producto por WhatsApp (E-APP-180..): todo el código nuevo vive en el módulo;
    // `:app` solo cablea el catálogo y el detalle.
    implementation(project(":feature:compartirProductos"))
    // Pantalla de Configuración (tamaño de letra, tema, privacidad, reduce-motion —
    // spec 2026-08-10-configuracion-tamano-letra-design.md). `:app` provee el adapter
    // real de `AppThemePort` (ThemeController) y monta `ConfiguracionScreen` en la
    // ruta `configuracion` + el ítem del drawer.
    implementation(project(":feature:configuracion"))
    // Detalle de cliente y de venta (Plan 5, Task 16). `:app` provee los adapters
    // reales de `LiquidacionPort` (el cálculo de liquidación que ya vive aquí) y de
    // `PeriodoDeCobroPort` (`FECHA_CARGA_INICIAL` de Firestore) en su composition root.
    implementation(project(":feature:pagos"))
    // El mapa de todos los lugares del cliente. Declara `play-services-maps`
    // por su cuenta: existe PARA el mapa, así que la dependencia le toca.
    implementation(project(":feature:ubicacion"))
    // Corregir una venta local antes de que suba (plan 2026-09-20). `:app` provee el
    // adapter real de `ReencolarSubidaPort` (WorkManager, necesita `PendingLocalSalesWorker`
    // — no visible desde el feature module) y, en Task 5, monta `CorreccionVentaViewModel`
    // en `EditSaleScreen`.
    implementation(project(":feature:ventaCorreccion"))
    // Registrar visita (Plan 5, Task 19). `:app` provee los adapters reales de
    // `RegistroDeVisitaPort` (la escritura que ya corre en producción,
    // `VisitsLocalDataSource.saveVisitAndEnqueue`) y de `UbicacionPort`
    // (Play Services) en su composition root.
    implementation(project(":feature:visitas"))
    // Captura de garantías v2 (brief garantías tarea 11, D1). Módulo nuevo,
    // sistema distinto del legado `features/guarantees/**`, que no se toca. Su
    // destino sólo se registra en el sabor devlocal (`BuildConfig.GARANTIAS_V2`).
    implementation(project(":feature:garantias"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.icons.lucide)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.robolectric)
    testImplementation(libs.okhttp.mockwebserver)
    testImplementation(libs.androidx.room.testing)
    testImplementation(libs.bundles.android.test.support)
    testImplementation(libs.androidx.arch.core.testing)
    testImplementation(libs.androidx.work.testing)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.bundles.compose.test)
    testImplementation(project(":core:testing"))
    testImplementation(libs.androidx.navigation.testing)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.ui.test.junit4)
    // ── instrumented e2e suite (payment-upload pipeline, B5/B6/B7) ─────────
    androidTestImplementation(libs.bundles.instrumented.e2e)
    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)

    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth.ktx)
    implementation(libs.firebase.firestore.ktx)
    implementation(libs.firebase.messaging)
    implementation(libs.firebase.storage.ktx)
    implementation(libs.androidx.navigation.compose)

    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.gson)
    implementation(libs.okhttp)
    implementation(libs.okhttp.sse)
    implementation(libs.kotlinx.coroutines.android)

    implementation(libs.bundles.room)
    ksp(libs.androidx.room.compiler)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.hilt.work)
    ksp(libs.androidx.hilt.compiler)
    implementation(libs.androidx.hilt.navigation.compose)
    testImplementation(libs.hilt.android.testing)
    kspTest(libs.hilt.compiler)

    // DataStore for draft saving
    implementation(libs.androidx.datastore.preferences)

    coreLibraryDesugaring(libs.desugar.jdk.libs)

    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material.icons.core)

    implementation(libs.maps.compose)
    implementation(libs.play.services.maps)
    implementation(libs.play.services.location)

    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.accompanist.systemuicontroller)
    implementation(libs.escpos.thermalprinter.android)
    implementation(libs.accompanist.permissions)
    implementation(libs.coil.compose)
    implementation(libs.commons.math3)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.gson)
    implementation(libs.androidx.biometric)
}

// PIT sobre el worker de visitas (plan visitas P1, Tarea 17; E-APP-076).
// Se corre a mano: ./gradlew --no-parallel :app:pitestDevlocalDebug
pitest {
    targetClasses.set(listOf("com.example.msp_app.workers.PendingVisitsWorker*"))
    targetTests.set(
        listOf(
            "com.example.msp_app.workers.PendingVisitsWorker*",
            "com.example.msp_app.workers.ConsultaDeVisitaEnServidorTest",
            "com.example.msp_app.visitas.envio.simulacion.SimulacionEnvioVisitasTest"
        )
    )
    threads.set(1)
    timeoutConstInMillis.set(60000)
    // La simulación completa (500 semillas) tarda minutos por mutante.
    jvmArgs.set(listOf("-Dsim.semillas=60"))
    outputFormats.set(listOf("HTML", "XML"))
    timestampedReports.set(false)
}

// E-APP-111: las pruebas de `navigation.*` corren en su propia tarea, una JVM
// por clase, y la tarea de siempre (`testDevlocalDebugUnitTest`) las excluye y
// la arrastra con `finalizedBy` — así el pre-commit y `prePushCheck`, que
// invocan la de siempre, corren las dos sin tocar ningún hook.
//
// Por qué (medido 2026-10-19 con una sonda en cada clase Robolectric, ver
// docs/evidencia/app-android.md E-APP-111): Robolectric comparte el sandbox —y
// con él los estáticos de Compose y de Play Services— entre todas las clases
// del proceso, y entre prueba y prueba vacía la cola del Looper principal.
//   1. Si una prueba termina con un despacho pendiente de
//      `AndroidUiDispatcher.Main` (un `mutableStateOf` escrito después de que
//      otra prueba Compose arrancó `GlobalSnapshotManager`), el vaciado se lo
//      come: el despachador queda con `scheduledTrampolineDispatch = true`
//      para siempre, nadie vuelve a llamar `Snapshot.sendApplyNotifications()`
//      y toda prueba Compose posterior de ese sandbox muere en AppNotIdle.
//   2. `zzah` de play-services-basement lee UNA vez por sandbox el meta-data
//      `com.google.android.gms.version`; si la primera lectura la hace una
//      prueba con `manifest = Config.NONE` (Firebase en `integration.*`), queda
//      0 y el mapa de `ubicacion/…` revienta con
//      GooglePlayServicesMissingManifestValueException.
// Ninguna de las dos es del código de la app: depende de qué clases corrieron
// antes en el mismo proceso. Una JVM por clase de navegación le da a cada una
// un sandbox limpio.
val pruebasDeNavegacion = "com/example/msp_app/navigation/**"
// Se aplica por sabor (devlocal y devserver; E-APP-111): cada sabor tiene su
// tarea `test<Sabor>DebugUnitTest` y su `test<Sabor>DebugNavegacionUnitTest`.
listOf("Devlocal", "Devserver").forEach { sabor ->
    val tareaBase = "test${sabor}DebugUnitTest"
    val aislada = tasks.register<Test>("test${sabor}DebugNavegacionUnitTest") {
        description = "Pruebas de navigation.* de :app ($sabor), una JVM por clase (E-APP-111)."
        group = "verification"
        val base = tasks.named<Test>(tareaBase).get()
        testClassesDirs = base.testClassesDirs
        classpath = base.classpath
        javaLauncher.set(base.javaLauncher)
        maxHeapSize = base.maxHeapSize
        jvmArgs(base.jvmArgs.orEmpty())
        systemProperties(base.systemProperties)
        workingDir = base.workingDir
        include(pruebasDeNavegacion)
        forkEvery = 1
    }
    tasks.withType<Test>().matching { it.name == tareaBase }.configureEach {
        exclude(pruebasDeNavegacion)
        finalizedBy(aislada)
    }
}
