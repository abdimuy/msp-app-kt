package com.example.msp_app.navigation

import android.content.Context
import android.provider.Settings
import android.view.View
import android.view.ViewGroup
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.unit.dp
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.navigation.NavDestination
import androidx.navigation.NavType
import androidx.navigation.compose.ComposeNavigator
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.createGraph
import androidx.navigation.testing.TestNavHostController
import androidx.test.core.app.ApplicationProvider
import com.example.msp_app.core.designsystem.component.DESCRIPCION_A_OSCURO
import com.example.msp_app.core.navegacion.ui.FILA_DEL_MENU_TAG
import com.example.msp_app.core.navegacion.ui.ID_CONFIGURACION
import com.example.msp_app.feature.pagos.ui.PagosRutas
import com.example.msp_app.feature.pagos.ui.SegmentoDeCobranza
import com.example.msp_app.feature.pagos.ui.components.CHIP_DE_SEGMENTO_TAG
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * **Ningún control de cobranza debajo de la barra de estado — las siete pantallas,
 * descubiertas, nunca escritas a mano (Ruling BR).**
 *
 * ## El defecto que esta red existe para no repetir
 *
 * La app corre `enableEdgeToEdge()` (`MainActivity`), así que el contenido de
 * una pantalla arranca en `y = 0` y la ventana `StatusBar` de SystemUI queda
 * **encima** del encabezado: **se come todo tap por arriba de su borde
 * inferior**, y el evento no entra al proceso — cero líneas en logcat, la app
 * viva, el botón muerto. Medido en el emulador (1280x2856, densidad 480, barra
 * de **156 px**) antes de este arreglo:
 *
 * | Pantalla | Control | Píxeles útiles |
 * |---|---|---|
 * | Lista de clientes | toggle de tema | 24 de 144 |
 * | Detalle de cliente | "atrás" y "anotar ficha" | 36 de 168 |
 * | Detalle de venta | "atrás" | 36 de 168 |
 * | Registrar abono | "atrás" | 24 de 168 |
 * | Registrar visita | "atrás" y "agregar foto" | 36 de 168 |
 *
 * Barridos de taps, con 1.2-2 s entre uno y otro y leyendo el efecto después de
 * cada uno: sobre el toggle, `y ≤ 155` **perdidos** y `y ≥ 157` **llegados**;
 * sobre el "atrás" del detalle de cliente, `y=108/140/155` perdidos y
 * `y=157/175` llegados. La frontera cae **al píxel** en el borde de la ventana
 * del sistema, medido aparte con `dumpsys window`. El cobrador toca atrás en el
 * centro del botón y no pasa nada cuatro de cada cinco veces.
 *
 * `:feature:collectionReport` ya había aprendido esto —el KDoc de
 * `CollectionReportContent` lo llama "fix defecto visual" y aplica el mismo
 * `statusBarsPadding()` después del `background`—; `:feature:pagos` y
 * `:feature:visitas` se escribieron después y no lo copiaron.
 *
 * ## Por qué ninguna de las 3743 lo veía
 *
 * `performClick()` no inyecta en el sistema de ventanas: despacha directo sobre
 * el nodo de semántica. Y en una composición de test **no hay ventana
 * `StatusBar` y `WindowInsets.statusBars` vale cero**, así que un encabezado
 * dibujado en `y = 0` es perfectamente tocable en el mundo del test. La cadena
 * que los tests del toggle afirman —tap → puerto → `ThemeController` →
 * `theme_prefs`— es **verdadera**; medían la pregunta equivocada. Faltaba una
 * prueba de **geometría del control contra las barras del sistema**, y no
 * existía ninguna de esa clase en el repo.
 *
 * ⚠️ **Los goldens no pueden demostrar este arreglo, y no hay que confundirlo.**
 * En Robolectric el inset vale cero, así que `statusBarsPadding()` no aporta un
 * solo píxel a un `.png`. Lo que demuestra el arreglo es **este** archivo más la
 * verificación en el aparato; lo que los goldens siguen demostrando es el resto
 * del acabado.
 *
 * ## Las dos mitades, y por qué hacen falta las dos
 *
 * [ningunControlDeCobranzaArrancaDebajoDeLaBarraDeEstado] es la mitad
 * **medida**: monta el `NavHost` de producción, despacha un inset de barra de
 * estado y mide la caja de cada nodo tocable que encuentre. No nombra ni las
 * rutas (salen de [destinosDeCobranza], la misma función que llama
 * `AppNavigation`) ni los controles (salen de `hasClickAction()` sobre el árbol
 * de semántica).
 *
 * Su techo está **medido, no supuesto**: de los siete destinos, sólo tres
 * renderizan controles en este entorno —la lista y los dos tickets—; los otros
 * cuatro (`pagos/cliente/1`, `pagos/venta/1`, `pagos/abono/1`,
 * `visitas/registrar/1`) se quedan en su estado de carga, porque en `:app` el
 * grafo es el real y la base de Robolectric no tiene el cliente 1 ni la venta 1.
 * En ese estado no hay encabezado que medir.
 *
 * [todaPantallaQueSePintaCompletaConsumeElInset] es la mitad que llega adonde la
 * otra no llega, con el mismo reparto que [CadaPantallaMspProveeSuTemaTest]
 * hereda de `CadaDestinoDeCobranzaSeMontaTest`: escanea las fuentes de
 * producción de **todos** los módulos del build (vía [EscanerDeFuentes], que los
 * lee de `settings.gradle.kts`) y exige que **toda cadena de modificadores que
 * pinte una pantalla completa** —`modifier` entrante, `.fillMaxSize()` y
 * `.background(MspTheme.colors.…)`— consuma el inset en esa misma cadena. Una
 * pantalla número ocho entra el día que se escribe: acá no hay lista de
 * pantallas, ni de módulos, ni de controles.
 */
@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class, sdk = [33], qualifiers = "w360dp-h2400dp-xhdpi")
class CadaPantallaDeCobranzaRespetaLaBarraDeEstadoTest {

    @get:Rule(order = 0)
    val hiltRule = HiltAndroidRule(this)

    /**
     * `createEmptyComposeRule` y no `createAndroidComposeRule<…>`: la segunda lanza la Activity
     * por `Intent` y Robolectric **no puede resolver** una Activity que no está en el
     * manifiesto — medido: `Unable to resolve activity for Intent … DestinosDeCobranzaTestActivity`.
     * Así que la Activity se construye a mano, igual que en [CadaDestinoDeCobranzaSeMontaTest] y
     * `WarehouseHiltGraphTest`, y esta regla sólo aporta la sincronización y las consultas de
     * semántica sobre una composición que el test montó él mismo. Tiene que ser **esa** Activity
     * y no una `ComponentActivity` pelada: el `hiltViewModel()` de cada lambda `composable{}`
     * resuelve con `EntryPoints.get(activity)` y exige `@AndroidEntryPoint`.
     */
    @get:Rule(order = 1)
    val composeTestRule = createEmptyComposeRule()

    private val escaner = EscanerDeFuentes()

    /** Lo que la sonda dentro de la composición vio de `WindowInsets.statusBars`, en px. */
    private var insetVistoPorCompose: Int = -1

    private lateinit var nav: TestNavHostController

    @Before
    fun setUp() {
        hiltRule.inject()
        // Movimiento reducido, igual que `ElToggleDeLaListaCambiaElTemaDeLaAppTest`: la rama
        // animada de `MspThemeRevealHost` graba un `GraphicsLayer` que Robolectric no sostiene.
        Settings.Global.putFloat(
            ApplicationProvider.getApplicationContext<Context>().contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            0f
        )
        // El pie del menú (`PieDelMenu`) —ahora en el camino de `pagos/clientes`— pinta
        // `UpdateBanner`, que toca `FirebaseFirestore.getInstance()` en el
        // `init` de `UpdateChecker`. Mismo fixture que `CorreccionSubeCorregidaTest`.
        val context: Context = ApplicationProvider.getApplicationContext()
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

    /**
     * **La mitad medida.** Recorre cada destino que el grafo registre y junta todo control
     * tocable cuya caja ARRANQUE encima del inset. Se juntan todos en vez de cortar en el
     * primero para que el rojo nombre todas las pantallas de una corrida — lo que convirtió
     * "las siete crashean" de deducción en medición, la vez pasada.
     */
    @Test
    fun `ningun control de cobranza arranca debajo de la barra de estado`() {
        val rutas = montarElGrafo()
        assertTrue(
            "no se descubrió ningún destino desde destinosDeCobranza: no probaría nada",
            rutas.isNotEmpty()
        )
        val insetPx = with(composeTestRule.density) { ALTO_DE_LA_BARRA.roundToPx() }
        assertEquals(
            "el inset despachado no llegó a Compose: la medición no probaría nada",
            insetPx,
            insetVistoPorCompose
        )

        val tapados = mutableListOf<String>()
        val medidos = mutableListOf<String>()
        rutas.forEach { ruta ->
            controlesDe(ruta).forEach { control ->
                val caja = control.boundsInRoot
                medidos += nombreDe(control)
                if (caja.top < insetPx) {
                    val utiles = (caja.bottom - maxOf(caja.top, insetPx.toFloat())).toInt()
                    tapados += "$ruta → ${nombreDe(control)} " +
                        "[${caja.top.toInt()}..${caja.bottom.toInt()}] " +
                        "útiles ${utiles}px de ${caja.height.toInt()}px"
                }
            }
        }

        // Control positivo: el barrido tiene que haber mirado un encabezado REAL. El toggle de
        // tema es el control cuyo defecto se reportó, y su etiqueta viene de la constante del
        // design system, no de un literal. Si esto falla, ningún destino renderizó su
        // encabezado y el `assertEquals` de abajo pasaría por vacío.
        assertTrue(
            "no se midió el toggle de tema en ningún destino (medidos: $medidos): " +
                "el barrido no está viendo encabezados y no probaría nada",
            medidos.any { it.contains(DESCRIPCION_A_OSCURO) }
        )

        assertEquals(
            "estos controles arrancan debajo de la barra de estado de ${insetPx}px: el sistema " +
                "se come sus taps y el cobrador los toca sin que pase nada",
            emptyList<String>(),
            tapados
        )
    }

    /**
     * **La mitad que llega adonde el `NavHost` no llega**: las cuatro pantallas que en este
     * entorno se quedan en su estado de carga, y cualquier pantalla futura de cualquier módulo.
     *
     * Lo que se exige es que **la cadena que pinta la pantalla completa** consuma el inset, y en
     * **esa misma cadena**: el orden importa y es la mitad del arreglo — `statusBarsPadding()`
     * va DESPUÉS del `background` para que el color se pinte a sangre (también debajo de la
     * barra, que es lo que `enableEdgeToEdge()` pide) y el inset solo baje el contenido. Al
     * revés, la franja de la barra quedaría con el fondo del tema legado de `MainActivity` y se
     * vería clara en modo oscuro.
     */
    @Test
    fun `toda pantalla que se pinta completa consume el inset`() {
        val pantallas = cadenasQuePintanUnaPantalla()

        // Control positivo, derivado y no escrito: el escaneo tiene que ver al menos tantas
        // pantallas como destinos registra el grafo. Si la regex se rompiera y encontrara dos,
        // el `assertEquals` de abajo pasaría sin haber mirado nada.
        val destinos = destinosRegistrados()
        assertTrue(
            "el escaneo encontró ${pantallas.size} pantallas y el grafo registra $destinos " +
                "destinos: el método no está viendo las pantallas y no probaría nada",
            pantallas.size >= destinos
        )

        val sinInset = pantallas.filterNot { it.consumeElInset }.map { it.donde }.sorted()
        assertEquals(
            "estas cadenas pintan una pantalla completa y no consumen el inset de la barra de " +
                "estado: con enableEdgeToEdge() su encabezado queda debajo de la ventana del " +
                "sistema y el sistema se come sus taps",
            emptyList<String>(),
            sinInset
        )
    }

    /**
     * **El filtro segmentado conserva sus 50dp tocables aunque pinte menos franja.**
     *
     * La pastilla anterior fijaba `heightIn(min = touchTarget)` y **pintaba sus 56dp
     * tocables enteros**: el dueño la rechazó por alta. El segmentado recupera 8dp de
     * tinta, y el riesgo del cambio es exactamente que esos 6dp salgan del área del
     * dedo en vez de salir del relleno. El mínimo es el del repo (**≥50dp**), no el
     * piso de 48 de Material: `ListaSeVeYSeTocaTest` ya lo cobra sobre el componente
     * suelto, y acá se cobra sobre el `NavHost` real.
     *
     * Va acá y no en un golden por la misma razón que el resto de este archivo: un
     * `.png` de Robolectric no mide áreas tocables, y esta rama **ya perdió un botón**
     * por pintar sin medir el toque (`toggle-vidrio-report.md`). Lo que se afirma es la
     * caja de semántica del nodo que lleva el `onClick`, que es la que recibe el dedo.
     */
    @Test
    fun `cada segmento del filtro conserva sus 50dp tocables`() {
        val rutas = montarElGrafo()
        val minimo = with(composeTestRule.density) { ALTO_TOCABLE_MINIMO.roundToPx() }

        val segmentos = mutableMapOf<String, Int>()
        rutas.forEach { ruta ->
            controlesDe(ruta).forEach { control ->
                val tag = control.config.getOrNull(SemanticsProperties.TestTag)
                if (tag != null && tag.startsWith(CHIP_DE_SEGMENTO_TAG)) {
                    segmentos[tag] = control.boundsInRoot.height.toInt()
                }
            }
        }

        // Control positivo: sin esto, un barrido que no viera ningún segmento dejaría
        // pasar el `assertEquals` de abajo por lista vacía. Los esperados salen del
        // enum, no de una lista escrita — los cuatro chips se pintan siempre, porque
        // particionan el catálogo y esconder uno dejaría cuentas sin dónde verse.
        val esperados = SegmentoDeCobranza.entries
            .map { CHIP_DE_SEGMENTO_TAG + it.name.lowercase() }
            .sorted()
        assertEquals(
            "el barrido no encontró los segmentos del filtro en ningún destino: " +
                "no probaría nada",
            esperados,
            segmentos.keys.sorted()
        )

        val chicos = segmentos
            .filterValues { it < minimo }
            .map { (tag, alto) -> "$tag mide ${alto}px y el mínimo son ${minimo}px" }
            .sorted()
        assertEquals(
            "estos segmentos no conservan los 50dp tocables: el cobrador toca el centro " +
                "del segmento y el tap no entra",
            emptyList<String>(),
            chicos
        )
    }

    /**
     * **Todo control tocable de cobranza mide 50dp de alto, en toda pantalla.**
     *
     * El de arriba cobra los segmentos del filtro; éste cobra **todo lo demás**, y
     * sin lista de controles: barre cada destino que el grafo registre y mide cada
     * nodo con `onClick`. Una pieza nueva entra a la compuerta el día que se
     * escribe, que es la propiedad que hace útil a este archivo.
     *
     * El mínimo es el del repo (**≥50dp**) y es más estricto que los 48 de
     * Material. Si un control lo incumple, **sube la implementación**: bajar el
     * número aquí sería convertir la compuerta en un adorno.
     *
     * Va acá y no en un golden porque **un `.png` de Robolectric no mide áreas
     * tocables**; esta rama ya perdió un botón por pintar sin medir el toque.
     *
     * ## La deuda que este barrido destapó, y por qué NO se arregla aquí
     *
     * Al escribirlo, la medición encontró **dos controles que ya estaban** y no
     * cumplen: el ojo de privacidad y el toggle de tema del encabezado de la
     * lista, los dos de **40dp** (80px a xhdpi) contra los 50 que pide el repo.
     * Son de `:core:designsystem` y los estrena la lista, que ya está en el
     * teléfono del dueño.
     *
     * Se **reportan** en vez de arreglarse de paso, y la razón es de alcance: el
     * arreglo correcto es subir el componente compartido, eso mueve los goldens
     * de `:core:designsystem` —que este trabajo tiene prohibido tocar— y el
     * parche en el llamador crecería el encabezado de la lista 10dp, moviendo
     * goldens de una pantalla que este trabajo no vino a rediseñar.
     *
     * [DEUDA_DE_TOQUE] los nombra **uno por uno**. No es un umbral bajado: el
     * mínimo sigue siendo 50dp para todo lo demás, y un control nuevo que no
     * llegue pone este test en rojo el día que se escriba. Cuando el toggle suba,
     * se borran las dos líneas y la compuerta queda cerrada del todo.
     */
    @Test
    fun `todo control tocable de cobranza conserva sus 50dp`() {
        val rutas = montarElGrafo()
        val minimo = with(composeTestRule.density) { ALTO_TOCABLE_MINIMO.roundToPx() }

        val chicos = mutableListOf<String>()
        var medidos = 0
        var conocidos = 0
        rutas.forEach { ruta ->
            controlesDe(ruta).forEach { control ->
                medidos += 1
                val alto = control.boundsInRoot.height.toInt()
                val nombre = nombreDe(control)
                if (alto < minimo) {
                    val clave = "$ruta → $nombre"
                    if (clave in DEUDA_DE_TOQUE) conocidos += 1 else chicos += "$clave mide ${alto}px"
                }
            }
        }

        // Control positivo de la deuda: si los dos conocidos YA se arreglaron,
        // este test avisa para que se borre la lista en vez de dejarla creciendo
        // sola. Una excepción que nadie vuelve a mirar se vuelve un umbral.
        assertTrue(
            "ningún control de DEUDA_DE_TOQUE incumple ya: borra esa lista",
            conocidos > 0
        )

        // Control positivo: sin controles medidos, el `assertEquals` de abajo
        // pasaría por lista vacía sin haber mirado una sola pantalla.
        assertTrue(
            "el barrido no midió un solo control tocable: no probaría nada",
            medidos > 0
        )
        assertEquals(
            "estos controles no llegan a los ${minimo}px tocables del repo: el cobrador " +
                "toca y el tap no entra. Sube la implementación, no bajes este mínimo",
            emptyList<String>(),
            chicos
        )
    }

    /**
     * **Las opciones del menú lateral miden al menos 50 dp** — el mínimo del repo. Eran
     * 56 dp (`touchTarget`, spec §2.1.6) hasta que el dueño pidió filas más bajas
     * (2026-10-07, "≥48 dp de alto táctil"): 50 cumple las dos cosas. Se mide sobre el
     * `NavHost` real de la lista, donde el menú se compone aunque esté cerrado. Sin
     * sesión en esta red, la única opción presente es Configuración: es el control
     * positivo.
     */
    @Test
    fun `cada opcion del menu lateral mide 50dp`() {
        val rutas = montarElGrafo()
        assertTrue(PagosRutas.LISTA_CLIENTES in rutas)
        val minimo = with(composeTestRule.density) { ALTO_DE_LA_OPCION_DEL_MENU.roundToPx() }

        val opciones = controlesDe(PagosRutas.LISTA_CLIENTES).filter { nodo ->
            nodo.config.getOrNull(SemanticsProperties.TestTag)?.startsWith(FILA_DEL_MENU_TAG) == true
        }

        assertTrue(
            "no se encontró la opción Configuración del menú: el barrido no vería ninguna",
            opciones.any {
                it.config.getOrNull(SemanticsProperties.TestTag) == FILA_DEL_MENU_TAG + ID_CONFIGURACION
            }
        )
        val bajas = opciones
            .filter { it.boundsInRoot.height.toInt() < minimo }
            .map {
                "${it.config.getOrNull(
                    SemanticsProperties.TestTag
                )} mide ${it.boundsInRoot.height.toInt()}px"
            }
        assertEquals(emptyList<String>(), bajas)
    }

    // -----------------------------------------------------------------------

    /**
     * Monta el `NavHost` de producción **una sola vez** y devuelve las rutas que registró, con
     * sus argumentos ya rellenados desde el `NavType` que la propia ruta declara. Una
     * composición para las siete —y no una por destino como en
     * [CadaDestinoDeCobranzaSeMontaTest]— porque acá no se esperan excepciones que dejen el
     * árbol inservible: lo que se mide es geometría de un árbol que ya se sabe que compone.
     *
     * El inset se despacha sobre el `AndroidComposeView` (y no sobre el `DecorView`) porque es
     * ahí donde Compose instala su listener de insets: es lo que hace el sistema en el teléfono
     * y lo único que una composición de test nunca recibe sola.
     */
    private fun montarElGrafo(): List<String> {
        val activity = Robolectric.buildActivity(DestinosDeCobranzaTestActivity::class.java)
            .setup()
            .get()
        nav = TestNavHostController(activity)
        nav.navigatorProvider.addNavigator(ComposeNavigator())
        nav.setLifecycleOwner(activity)
        nav.setViewModelStore(activity.viewModelStore)
        val grafo = nav.createGraph(startDestination = RAIZ) {
            composable(RAIZ) {}
            destinosDeCobranza(nav, activity)
        }
        nav.graph = grafo
        activity.setContent {
            Box {
                NavHost(navController = nav, graph = grafo)
                // Sonda del control positivo: lo que ESTA composición ve del inset. No pinta.
                val visto = WindowInsets.statusBars.getTop(LocalDensity.current)
                SideEffect { insetVistoPorCompose = visto }
            }
        }
        composeTestRule.waitForIdle()
        val alto = with(composeTestRule.density) { ALTO_DE_LA_BARRA.roundToPx() }
        val insets = WindowInsetsCompat.Builder()
            .setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0, alto, 0, 0))
            .build()
        composeTestRule.runOnUiThread {
            vistasDeCompose(activity.window.decorView).forEach { vista ->
                ViewCompat.dispatchApplyWindowInsets(vista, insets)
            }
        }
        composeTestRule.waitForIdle()
        return grafo.filter { it.route != RAIZ }.map(::conArgumentos).toList()
    }

    /** Navega a [ruta] dentro de la composición viva y devuelve sus nodos tocables. */
    private fun controlesDe(ruta: String): List<SemanticsNode> {
        composeTestRule.runOnUiThread { nav.navigate(ruta) }
        composeTestRule.waitForIdle()
        return composeTestRule.onAllNodes(hasClickAction()).fetchSemanticsNodes()
    }

    private fun conArgumentos(destino: NavDestination): String {
        var ruta = requireNotNull(destino.route) { "un destino sin ruta no es navegable" }
        destino.arguments.forEach { (nombre, argumento) ->
            val valor = if (argumento.type == NavType.IntType) VALOR_INT else VALOR_STRING
            ruta = ruta.replace("{$nombre}", valor)
        }
        return ruta
    }

    private fun destinosRegistrados(): Int {
        val sonda = TestNavHostController(ApplicationProvider.getApplicationContext())
        sonda.navigatorProvider.addNavigator(ComposeNavigator())
        sonda.graph = sonda.createGraph(startDestination = RAIZ) {
            composable(RAIZ) {}
            destinosDeCobranza(sonda, ApplicationProvider.getApplicationContext())
        }
        return sonda.graph.count() - 1 // -1 por la raíz de prueba
    }

    private fun vistasDeCompose(raiz: View): List<View> {
        val encontradas = mutableListOf<View>()
        if (raiz.javaClass.simpleName == "AndroidComposeView") encontradas += raiz
        if (raiz is ViewGroup) {
            for (i in 0 until raiz.childCount) encontradas += vistasDeCompose(raiz.getChildAt(i))
        }
        return encontradas
    }

    /** Una cadena de modificadores que pinta una pantalla completa, y si consume el inset. */
    private data class Pantalla(val donde: String, val consumeElInset: Boolean)

    private fun cadenasQuePintanUnaPantalla(): List<Pantalla> = escaner.archivos
        .flatMap { archivo ->
            // `CADENA` corta en `\n`: un checkout de Windows con `core.autocrlf` trae `\r\n`.
            val codigo = archivo.readText().replace("\r\n", "\n")
            CADENA.findAll(codigo)
                .map { it to it.groupValues[1] }
                .filter { (_, cadena) -> LLENA_LA_PANTALLA.containsMatchIn(cadena) }
                .filter { (_, cadena) -> PINTA_EL_FONDO.containsMatchIn(cadena) }
                .map { (coincidencia, cadena) ->
                    val linea = codigo.take(coincidencia.range.first).count { it == '\n' } + 1
                    Pantalla(
                        donde = "${archivo.name}:$linea",
                        consumeElInset = CONSUME_EL_INSET.containsMatchIn(cadena)
                    )
                }
                .toList()
        }

    private companion object {

        /** Raíz vacía: se arranca aquí y se navega, igual que la red de destinos. */
        const val RAIZ = "raiz_de_la_sonda"

        const val VALOR_INT = "1"
        const val VALOR_STRING = "x"

        /**
         * Alto con el que se despacha el inset. El emulador donde se midió el defecto tiene
         * 156 px a densidad 480 (52 dp); acá se usa el valor clásico de 24 dp porque lo que se
         * exige es que la pantalla consuma **el** inset, no que acierte un número.
         */
        val ALTO_DE_LA_BARRA = 24.dp

        /**
         * El mínimo que el plan exige por control (**≥50dp**, más estricto que los 48
         * de Material). El segmentado pinta 50dp justos porque el contenedor no agrega
         * padding vertical; si alguien se lo quita para "apretarlo", este test se pone
         * rojo antes que el dedo del cobrador.
         */
        val ALTO_TOCABLE_MINIMO = 50.dp

        /**
         * El alto mínimo de una opción del menú lateral: el mismo de todo control de
         * cobranza (era 56 dp hasta la compactación del 2026-10-07, decisión del dueño).
         */
        val ALTO_DE_LA_OPCION_DEL_MENU = 50.dp

        /**
         * Los controles que YA incumplían los 50dp antes de este barrido, por
         * nombre de semántica. Ver el KDoc de
         * `todo control tocable de cobranza conserva sus 50dp`.
         *
         * Los dos son el mismo par del encabezado de la lista —ojo de privacidad
         * y toggle de tema—, los dos de 40dp, los dos de `:core:designsystem`.
         * **No se agrega nada a esta lista**: lo que entra nuevo, se arregla.
         *
         * La llave lleva **la ruta pegada al nombre**, y no el nombre solo. El ojo
         * de privacidad no expone etiqueta, así que perdonarlo por nombre —"control
         * sin etiqueta"— perdonaba de paso a CUALQUIER control sin etiqueta de
         * CUALQUIER destino: un comodín disfrazado de excepción, justo lo que el
         * KDoc de arriba promete que no es. Con la ruta adentro la excepción vale
         * para estos dos controles del encabezado de la lista y para nadie más.
         */
        val DEUDA_DE_TOQUE = setOf(
            "${PagosRutas.LISTA_CLIENTES} → \"$DESCRIPCION_A_OSCURO\"",
            "${PagosRutas.LISTA_CLIENTES} → control sin etiqueta"
        )

        /**
         * La cadena encadenada sobre el `modifier` **entrante** — el que el llamador pasa, que
         * es lo que distingue la raíz de una pantalla de un componente hoja que pinta su propio
         * fondo. Acepta líneas de comentario en medio, porque el arreglo lleva una.
         */
        val CADENA = Regex(
            """modifier = modifier((?:\r?\n[ \t]*(?://[^\n]*|\.[A-Za-z][A-Za-z0-9]*\([^\n]*\)))+)"""
        )

        val LLENA_LA_PANTALLA = Regex("""\.fillMaxSize\(\)""")
        val PINTA_EL_FONDO = Regex("""\.background\(MspTheme\.colors\.[A-Za-z0-9]+\)""")
        val CONSUME_EL_INSET = Regex("""\.(statusBars|systemBars|safeDrawing)Padding\(\)""")

        /** Cómo nombrar un control descubierto, para que el rojo diga cuál es. */
        fun nombreDe(nodo: SemanticsNode): String {
            val descripcion = nodo.config.getOrNull(SemanticsProperties.ContentDescription)
                ?.firstOrNull()
            val texto = nodo.config.getOrNull(SemanticsProperties.Text)?.firstOrNull()?.text
            val etiqueta = descripcion ?: texto
            return if (etiqueta.isNullOrBlank()) "control sin etiqueta" else "\"$etiqueta\""
        }
    }
}
