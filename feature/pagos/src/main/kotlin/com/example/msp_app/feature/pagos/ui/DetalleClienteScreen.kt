@file:Suppress(
    "TooManyFunctions"
) // una funcion por hoja de la pantalla; fusionarlas rehace el muro que el rediseño partio.

package com.example.msp_app.feature.pagos.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.msp_app.core.common.time.AppTime
import com.example.msp_app.core.common.time.TiempoRelativo
import com.example.msp_app.core.designsystem.component.MspBackdrop
import com.example.msp_app.core.designsystem.component.MspPrivacyEyeToggle
import com.example.msp_app.core.designsystem.component.MspThemeRevealHost
import com.example.msp_app.core.designsystem.component.MspThemeToggle
import com.example.msp_app.core.designsystem.component.altoQueLaBarraTapa
import com.example.msp_app.core.designsystem.component.mspBackdropSource
import com.example.msp_app.core.designsystem.component.rememberMspBackdrop
import com.example.msp_app.core.designsystem.theme.MspTheme
import com.example.msp_app.core.designsystem.theme.rememberMspReducedMotion
import com.example.msp_app.feature.pagos.domain.CuentaDelAbono
import com.example.msp_app.feature.pagos.domain.model.DetalleCliente
import com.example.msp_app.feature.pagos.domain.model.SenalDeFicha
import com.example.msp_app.feature.pagos.domain.model.UbicacionDelCobro
import com.example.msp_app.feature.pagos.ui.components.AIRE_DEL_DOCK_TAG
import com.example.msp_app.feature.pagos.ui.components.AccionDeCondonar
import com.example.msp_app.feature.pagos.ui.components.AccionDeGarantia
import com.example.msp_app.feature.pagos.ui.components.AccionDeNotas
import com.example.msp_app.feature.pagos.ui.components.AccionesDelCliente
import com.example.msp_app.feature.pagos.ui.components.AfordanteDeLaFicha
import com.example.msp_app.feature.pagos.ui.components.BandaDeGarantia
import com.example.msp_app.feature.pagos.ui.components.BandaDeGarantiaEnPantalla
import com.example.msp_app.feature.pagos.ui.components.BloqueDeIdentidad
import com.example.msp_app.feature.pagos.ui.components.CifrasDelCliente
import com.example.msp_app.feature.pagos.ui.components.ControlesFlotantes
import com.example.msp_app.feature.pagos.ui.components.DatosDeLaPuerta
import com.example.msp_app.feature.pagos.ui.components.DockDeAcciones
import com.example.msp_app.feature.pagos.ui.components.EncabezadoCompacto
import com.example.msp_app.feature.pagos.ui.components.FondoDeLaPuerta
import com.example.msp_app.feature.pagos.ui.components.HojaContinua
import com.example.msp_app.feature.pagos.ui.components.HojaDeAbono
import com.example.msp_app.feature.pagos.ui.components.HojaDeGarantiasAbiertas
import com.example.msp_app.feature.pagos.ui.components.HojaDeLaFicha
import com.example.msp_app.feature.pagos.ui.components.MenuDelDock
import com.example.msp_app.feature.pagos.ui.components.RADIO_DEL_TELON
import com.example.msp_app.feature.pagos.ui.components.RADIO_DEL_VELO
import com.example.msp_app.feature.pagos.ui.components.RECORRIDO_DEL_FONDO
import com.example.msp_app.feature.pagos.ui.components.RecargaAlVolver
import com.example.msp_app.feature.pagos.ui.components.RitmoDelCliente
import com.example.msp_app.feature.pagos.ui.components.SaldoDelCliente
import com.example.msp_app.feature.pagos.ui.components.SeccionDeHoja
import com.example.msp_app.feature.pagos.ui.components.SeccionDeLaFicha
import com.example.msp_app.feature.pagos.ui.components.Separador
import com.example.msp_app.feature.pagos.ui.components.SueloDelControlFlotante
import com.example.msp_app.feature.pagos.ui.components.TOQUE_DEL_FONDO_TAG
import com.example.msp_app.feature.pagos.ui.components.TarjetaDeNotaDestacada
import com.example.msp_app.feature.pagos.ui.components.TituloDeHoja
import com.example.msp_app.feature.pagos.ui.components.VER_LA_UBICACION
import com.example.msp_app.feature.pagos.ui.components.VeloDeLaBarraDeEstado
import com.example.msp_app.feature.pagos.ui.components.VentaEnLaHoja
import com.example.msp_app.feature.pagos.ui.components.VerTodos
import com.example.msp_app.feature.pagos.ui.components.altoDelFondo
import com.example.msp_app.feature.pagos.ui.components.bandaDelCliente

/** `testTag` del título de la pantalla — el nombre del cliente. */
const val TITULO_DE_CLIENTE_TAG: String = "pagos_titulo_cliente"

/**
 * El destino: conecta el ViewModel con el contenido puro.
 *
 * ## A qué cuenta va el abono (arreglo de esta pasada)
 *
 * Antes esto resolvía la cuenta con `cuentaQueEncabeza`, o sea
 * `ventas.firstOrNull()`: **el dinero entraba a la primera cuenta de la lista sin
 * decirlo en ninguna parte**. Con dos cuentas, el abono podía caer en la
 * equivocada y nadie se enteraba hasta que cuadraban. No era una decisión de
 * diseño, era un defecto.
 *
 * Ahora el dock no elige: pide la cuenta. Con una sola venta va directo —el flujo
 * es idéntico al de siempre—, y con dos o más abre la hoja que pregunta a cuál
 * entra, con la de atrasos preseleccionada. Ver `HojaDeAbono`.
 *
 * **Provee el tema.** `:app` nunca provee `MspTheme` —monta `MspappTheme`, el
 * Material legado— y su `NavHost` no envuelve a ningún destino: sin este bloque
 * la primera lectura de `MspTheme.colors` revienta con
 * `IllegalStateException("MspTheme ausente")` al abrir la pantalla. El
 * razonamiento completo está en el KDoc de [ListaDeClientesScreen].
 *
 * ## Y lo provee por [MspThemeRevealHost], no por `MspTheme` pelado
 *
 * **Éste era el defecto.** El dueño tocó el sol/luna acá y el tema cambió en
 * seco, sin la reveal circular que sí anima en la lista: el mismo control se
 * sentía distinto en dos pantallas de la misma app, que es justo la incoherencia
 * que el KDoc de [MspThemeRevealHost] documenta y que ninguna captura muestra.
 * La lista instalaba el host (`ListaDeClientesScreen.kt:106`) y esta pantalla no,
 * aunque pinta el MISMO [MspThemeToggle] dos renglones abajo.
 *
 * El mecanismo es UNO y vive en `:core:designsystem`; lo que cambia por pantalla
 * es qué tema envuelve. La compuerta que impide la próxima omisión es
 * `CadaPantallaConTemaAnimaElCambioTest` de `:app`, que barre las fuentes de
 * todos los módulos y no tiene lista de nombres.
 *
 * ## El suelo del cuadro de ubicación entra por [suelo]
 *
 * Se cablea acá y no dentro del contenido, y esa línea es la que mantiene
 * deterministas los goldens: quien fotografía es [DetalleClienteContent], que se
 * queda con el respaldo dibujado. Un mapa de verdad trae red y bitmaps, y
 * ninguna de las dos cosas entra a `captureRoboImage`.
 *
 * El punto que recibe es el MISMO `ultimoCobroAqui` que decide si hay pin: un
 * mapa centrado en cualquier otra cosa diría "es aquí" sobre una puerta que
 * nadie midió.
 *
 * **Sin renglón de contactos que reusar [onVerUbicacion].** La sección
 * "últimos contactos" se quitó de esta pantalla (decisión del dueño): la única
 * puerta a "ver los N contactos" es hoy el detalle de VENTA, no el de cliente.
 * [onVerUbicacion] se queda para el cuadro de la puerta, que sigue siendo lo
 * único de esta pantalla que abre el mapa.
 */
@Composable
fun DetalleClienteScreen(
    viewModel: DetalleClienteViewModel,
    onAtras: () -> Unit,
    onAbrirVenta: (Int) -> Unit,
    onRegistrarAbono: (Int) -> Unit,
    onRegistrarVisita: (Int, Int?) -> Unit,
    onVerUbicacion: (UbicacionDelCobro, direccion: String) -> Unit,
    modifier: Modifier = Modifier,
    onCondonar: (Int) -> Unit = {},
    garantiaV2: GarantiaV2DelCliente? = null,
    suelo: (@Composable (UbicacionDelCobro?, onTocar: () -> Unit) -> Unit)? = null
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val resumenDeGarantias = garantiaV2?.resumen?.invoke(viewModel.clienteId)
    // Vuelve a leer al reanudarse — no al recibir un pago o una visita nuevos:
    // esta pantalla no los sabe, solo sabe que estuvo pausada. Ver su KDoc.
    RecargaAlVolver(viewModel::recargar)
    MspThemeRevealHost(
        onToggleTheme = viewModel::alternarTema,
        // Las DOS señales de movimiento reducido (principio 13): la de
        // accesibilidad del sistema operativo **o** la preferencia propia de la
        // app. Un solo criterio para las ocho pantallas — ver su KDoc.
        reducedMotion = rememberMspReducedMotion(),
        tema = { animateColors, contenido ->
            MspTheme(animateColors = animateColors, content = contenido)
        }
    ) {
        DetalleClienteContent(
            state = state,
            onAtras = onAtras,
            onAbrirVenta = onAbrirVenta,
            // El ViewModel contesta la cuenta cuando hay una sola; con dos o más
            // abre la hoja y contesta `null`, así que no se navega todavía.
            onRegistrarAbono = { viewModel.registrarAbono()?.let(onRegistrarAbono) },
            // Condonar desde el cliente pasa por la MISMA hoja: con una cuenta
            // va directo, con dos o más pregunta. Lo decide el ViewModel, no
            // esta lambda, por lo mismo que el abono.
            onCondonar = { viewModel.condonar()?.let(onCondonar) },
            abono = AccionesDelAbono(
                onElegir = viewModel::elegirCuenta,
                // A dónde lleva el "continuar" lo dice el destino de la
                // elección, que la hoja ya está pintando. Se lee ANTES de
                // confirmar porque confirmar la cierra.
                onContinuar = {
                    val destino = viewModel.state.value.eleccionDeCuenta?.destino
                    val detalle = viewModel.state.value.detalle
                    viewModel.confirmarCuenta()?.let { ventaId ->
                        when (destino) {
                            DestinoDeLaCuenta.CONDONACION -> onCondonar(ventaId)
                            DestinoDeLaCuenta.GARANTIA -> if (detalle != null) {
                                abrirGarantia(
                                    garantiaV2,
                                    detalle,
                                    ventaId,
                                    resumenDeGarantias?.porVenta.orEmpty()
                                )
                            }
                            else -> onRegistrarAbono(ventaId)
                        }
                    }
                },
                onCerrar = viewModel::cerrarEleccionDeCuenta
            ),
            onRegistrarVisita = { onRegistrarVisita(viewModel.clienteId, null) },
            garantiasDeLasVentas = state.detalle?.ventas.orEmpty().mapNotNull { venta ->
                resumenDeGarantias?.porVenta?.get(venta.folio.trim())
                    ?.let { venta.ventaId to it.rotulo }
            }.toMap(),
            garantia = resumenDeGarantias?.let { resumen ->
                accionDeGarantiaDelCliente(resumen, onAbrir = viewModel::elegirGarantia)
            },
            garantiasAbiertas = GarantiasEnElCliente(
                bandas = resumenDeGarantias?.bandas.orEmpty(),
                onAbrir = { referencia -> garantiaV2?.onVerGarantia?.invoke(referencia) }
            ),
            // Las tres acciones que salen de la app las resuelve el ViewModel
            // por `AccionesExternasPort`, no la navegación: `:app` no tiene por
            // qué saber cómo se marca un teléfono, y el fallo de abrirlas tiene
            // que quedar reportado (norma de errores).
            contacto = AccionesDeContacto(
                onLlamar = viewModel::marcar,
                onWhatsApp = viewModel::escribirPorWhatsApp,
                onComoLlegar = viewModel::comoLlegar
            ),
            onAlternarTema = viewModel::alternarTema,
            onAlternarPrivacidad = viewModel::alternarPrivacidad,
            fichaDelCliente = AccionesDeLaFicha(
                onEditar = viewModel::editarFicha,
                onCerrar = viewModel::cerrarFicha,
                onSenal = viewModel::alternarSenal,
                onNota = viewModel::escribirNota,
                onGuardar = viewModel::guardarFicha
            ),
            modifier = modifier,
            onVerUbicacion = {
                val detalle = state.detalle
                detalle?.ultimoCobroAqui?.let { punto ->
                    onVerUbicacion(punto, detalle.direccion)
                }
            },
            suelo = suelo?.let { puesto ->
                { tocar -> puesto(state.detalle?.ultimoCobroAqui, tocar) }
            }
        )
    }
}

/**
 * Lo que el detalle de cliente pide a `:app` para ofrecer **Garantía** en su
 * menú, sin conocer el módulo de garantías: [resumen] cuenta las abiertas del
 * cliente, [onDeVenta] abre la captura de la venta elegida en la hoja y
 * [onSinVenta] la abre para el cliente sin venta ("No está en el teléfono").
 * `null` (la captura v2 apagada) deja el menú como estaba.
 */
@Immutable
data class GarantiaV2DelCliente(
    val resumen: @Composable (clienteId: Int) -> ResumenDeGarantias,
    val onDeVenta: (VentaParaGarantia) -> Unit,
    val onSinVenta: (clienteId: Int, clienteNombre: String) -> Unit,
    val onVerGarantia: (referencia: String) -> Unit = {}
)

/** Cuántas garantías tiene abiertas el cliente, y cuántas de ellas aún no salieron. */
@Immutable
data class ResumenDeGarantias(
    val abiertas: Int = 0,
    val porEnviar: Int = 0,
    /** Por folio de la venta: lo que dice la hoja y a qué garantía abre. */
    val porVenta: Map<String, GarantiaExistente> = emptyMap(),
    /** Una por garantía abierta (ventas, por vincular y por enviar), para la banda. */
    val bandas: List<BandaDeGarantia> = emptyList()
)

/**
 * Las garantías abiertas del cliente para su banda: [bandas] ya redactadas y
 * [onAbrir], que abre la elegida por su referencia.
 */
@Immutable
data class GarantiasEnElCliente(
    val bandas: List<BandaDeGarantia> = emptyList(),
    val onAbrir: (referencia: String) -> Unit = {}
)

/** Una venta que ya tiene garantía: [rotulo] para la hoja y [referencia] para abrirla. */
@Immutable
data class GarantiaExistente(val rotulo: String, val referencia: String)

/**
 * El renglón "Garantía" del menú del cliente. Sin garantías abiertas dice
 * "Nueva garantía"; con ellas, "Garantía" y a la derecha "1 abierta" (y cuántas
 * aún no salieron), que es también lo que enciende el punto de "Más".
 */
internal fun accionDeGarantiaDelCliente(
    resumen: ResumenDeGarantias,
    onAbrir: () -> Unit
): AccionDeGarantia = if (resumen.abiertas <= 0) {
    AccionDeGarantia(texto = "Nueva garantía", onAbrir = onAbrir, conEstado = false)
} else {
    val abiertas = if (resumen.abiertas == 1) "1 abierta" else "${resumen.abiertas} abiertas"
    AccionDeGarantia(
        texto = "Garantía",
        onAbrir = onAbrir,
        conEstado = true,
        apoyo = if (resumen.porEnviar > 0) "$abiertas · ${resumen.porEnviar} por enviar" else abiertas
    )
}

/** La hoja eligió [ventaId] (o "no está en el teléfono"): abre la captura que toca. */
internal fun abrirGarantia(
    garantiaV2: GarantiaV2DelCliente?,
    detalle: DetalleCliente,
    ventaId: Int,
    existentes: Map<String, GarantiaExistente> = emptyMap()
) {
    if (garantiaV2 == null) return
    if (ventaId == SIN_VENTA_EN_EL_TELEFONO) {
        garantiaV2.onSinVenta(detalle.clienteId, detalle.nombre)
        return
    }
    val venta = detalle.ventas.firstOrNull { it.ventaId == ventaId } ?: return
    // Una venta con garantía abre ESA garantía: nunca se ofrece una segunda.
    existentes[venta.folio.trim()]?.let { existente ->
        garantiaV2.onVerGarantia(existente.referencia)
        return
    }
    garantiaV2.onDeVenta(
        VentaParaGarantia(
            clienteId = detalle.clienteId,
            folio = venta.folio,
            clienteNombre = detalle.nombre,
            fecha = venta.fechaVenta?.toString()
        )
    )
}

/**
 * Las tres acciones que salen de la app: llamar, WhatsApp y cómo llegar.
 *
 * Van juntas por la misma razón que [AccionesDeLaFicha]: el contenido ya recibe
 * suficientes lambdas y detekt corta en siete (`LongParameterList`).
 */
@Immutable
data class AccionesDeContacto(
    val onLlamar: () -> Unit = {},
    val onWhatsApp: () -> Unit = {},
    val onComoLlegar: () -> Unit = {}
)

/**
 * El detalle de cliente, **hoja continua** (variante B del lienzo).
 *
 * ## Qué cambió y por qué
 *
 * La versión anterior era una pila de siete tarjetas sueltas, con el racimo de
 * estados pegado al nombre y un "⋯" que abría la pantalla legada. El dueño la
 * rechazó con tres frases: *"se ve medio rara"*, *"quiero tenerla más completa"*,
 * *"que se vea como una app cara"*. Las tres tienen traducción concreta:
 *
 *  - **"Medio rara"** era el ritmo vertical. Siete tarjetas con el mismo aire
 *    entre todo se leen como cosas sueltas. Ahora son cinco hojas, y dentro de
 *    cada una el aire antes de un separador es mayor que el aire entre dos
 *    renglones del mismo bloque — que es lo que hace que un bloque se lea como
 *    un bloque.
 *  - **"Más completa"** eran datos que la base YA tenía y nadie pintaba:
 *    `IMPORTE_PAGO_PROMEDIO` ("suele dar"), `FECHA_ULT_PAGO`,
 *    `NUM_PAGOS_ATRASADOS`, el día de la ruta y los productos con su importe.
 *  - **"App cara"** son las acciones como iconos. El cuadro de mapa que también
 *    respondía a esa frase se fue con `:core:mapas`, y "cómo llegar" quedó como
 *    la cuarta de esas acciones.
 *
 * ## Sin botón de volver, y el nombre como título
 *
 * Igual que la lista: el nombre del cliente ocupa el renglón completo y a su
 * derecha van el ojo de privacidad y el cambio de tema. La flecha de atrás se
 * fue porque el gesto del sistema ya vuelve y la franja que ocupaba vale más
 * como nombre.
 *
 * ## Sin "⋯" y sin "hoy liquida todo con"
 *
 * El "⋯" abría la pantalla legada y era el único camino a ella desde aquí. Lo que
 * sí llevaba —"ver los N contactos"— tiene ahora su propio destino, así que
 * quitarlo no borró ninguna función.
 *
 * "Hoy liquida todo con" salió porque **liquidar es por venta**, contra un
 * `DOCTO_CC_ACR_ID`: una suma a nivel cliente no corresponde a ninguna operación
 * que la app pueda ejecutar. Vive dentro del detalle de cada venta.
 *
 * Composable PURO sobre [DetalleClienteUiState]: no lee puertos, no deriva
 * estados y no emite telemetría.
 */
@Composable
fun DetalleClienteContent(
    state: DetalleClienteUiState,
    onAtras: () -> Unit,
    onAbrirVenta: (Int) -> Unit,
    onRegistrarAbono: () -> Unit,
    onRegistrarVisita: () -> Unit,
    onAlternarTema: () -> Unit,
    onAlternarPrivacidad: () -> Unit,
    modifier: Modifier = Modifier,
    contacto: AccionesDeContacto = AccionesDeContacto(),
    abono: AccionesDelAbono = AccionesDelAbono(),
    fichaDelCliente: AccionesDeLaFicha = AccionesDeLaFicha(),
    onCondonar: () -> Unit = {},
    onVerUbicacion: (() -> Unit)? = null,
    garantia: AccionDeGarantia? = null,
    garantiasDeLasVentas: Map<Int, String> = emptyMap(),
    suelo: (@Composable (onTocar: () -> Unit) -> Unit)? = null,
    garantiasAbiertas: GarantiasEnElCliente = GarantiasEnElCliente()
) {
    // La hoja "¿Cuál garantía?" (con dos o más abiertas).
    var eligiendoGarantia by rememberSaveable { mutableStateOf(false) }
    val backdrop = rememberMspBackdrop()
    // **Dos backdrops, no uno.** El del contenido lo escribe el dock, abajo; el
    // del fondo lo escriben el telón y el velo de la barra de estado, que van
    // encima del MAPA. Compartir uno haría que el dock y el telón se pisaran el
    // alto y la tira borrosa se grabara del tamaño equivocado.
    // **Radios chicos sobre el mapa**, y no el de la barra de abajo. Atrás del
    // dock lo que pasa es contenido de la app y da igual volverlo una mancha;
    // atrás del telón y del velo pasan **teselas**, y el dueño pidió que se
    // sigan reconociendo las calles: *"sólo un poco de blur"*.
    val backdropDelFondo = rememberMspBackdrop(
        radioAbajo = RADIO_DEL_TELON,
        radioArriba = RADIO_DEL_VELO
    )
    // El desplazamiento vive acá y no dentro del cuerpo porque lo leen DOS
    // capas que no son hermanas: el fondo, que se va con él, y el encabezado
    // compacto, que entra cuando el fondo terminó de irse.
    val riel = rememberScrollState()
    val inset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val recorrido = with(LocalDensity.current) { RECORRIDO_DEL_FONDO.toPx() }
    val avance = { (riel.value / recorrido).coerceIn(0f, 1f) }
    val sinMovimiento = rememberMspReducedMotion()
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MspTheme.colors.background)
            // Ruling BR — DESPUÉS del `background`, para que el color siga pintándose a
            // sangre bajo la barra de estado y el inset solo baje el CONTENIDO. Sin esto la
            // app corre `enableEdgeToEdge()` y la ventana `StatusBar` del sistema queda
            // ENCIMA del encabezado y se come sus taps. La compuerta es
            // `CadaPantallaDeCobranzaRespetaLaBarraDeEstadoTest`.
            //
            // El FONDO sí pasa por debajo de la barra, y eso no lo contradice: lo hace con
            // un desplazamiento negativo propio, no quitando el inset de acá. Ver
            // `FondoDeLaPuerta`.
            .statusBarsPadding()
    ) {
        val detalle = state.detalle
        if (detalle != null) {
            FondoDeLaPuerta(
                ubicacion = detalle.ultimoCobroAqui,
                calle = detalle.calle,
                nombre = detalle.nombre,
                direccion = detalle.direccion,
                backdrop = backdropDelFondo,
                avance = avance,
                desplazamientoPx = { riel.value.toFloat() },
                sinMovimiento = sinMovimiento,
                insetDeArriba = inset,
                onVerUbicacion = onVerUbicacion,
                suelo = suelo
            )
        }
        Box(modifier = Modifier.fillMaxSize()) {
            when {
                state.cargando -> Cargando()
                detalle == null -> MensajeDeError(state.error, onAtras)
                else -> CuerpoDelCliente(
                    riel = riel,
                    backdrop = backdrop,
                    // **Lo que la barra TAPA, no lo que mide.** Con el alto
                    // completo la última fila se clavaba en el borde de arriba
                    // de la banda y por detrás de los botones no pasaba nada
                    // nunca — la disolución se quedaba sin nada que disolver.
                    // Decisión del dueño el 2026-09-25 con el costo delante: la
                    // última fila queda parcialmente velada. Ver
                    // `altoQueLaBarraTapa`.
                    aireAbajo = backdrop.altoQueLaBarraTapa(),
                    detalle = detalle,
                    ocultos = state.montosOcultos,
                    onAbrirVenta = onAbrirVenta,
                    contacto = contacto,
                    onEditarFicha = fichaDelCliente.onEditar,
                    onVerUbicacion = onVerUbicacion,
                    banda = bandaDelCliente(garantiasAbiertas.bandas, detalle.ventas),
                    onTocarBanda = {
                        val bandas = garantiasAbiertas.bandas
                        if (bandas.size == 1) {
                            garantiasAbiertas.onAbrir(bandas.single().referencia)
                        } else {
                            eligiendoGarantia = true
                        }
                    }
                )
            }
        }
        if (detalle != null) {
            // Las tres orillas se comportan igual: el mapa sangra por arriba y
            // el degradado del dock por abajo. Lo que va encima de cada una es
            // lo que las hace legibles sin cortar con un canto.
            VeloDeLaBarraDeEstado(
                modifier = Modifier.align(Alignment.TopCenter),
                backdrop = backdropDelFondo
            )
            EncabezadoCompacto(
                nombre = detalle.nombre,
                direccion = detalle.direccion,
                avance = avance,
                backdrop = backdrop
            )
            // **Los controles van DESPUÉS del encabezado compacto, y el orden
            // se vio en el aparato.** Dibujados antes, el compacto les pasaba
            // su degradado por encima al entrar: el ojo y el sol/luna quedaban
            // lavados y la dirección del encabezado se escribía debajo de
            // ellos. Van arriba de todo porque son lo único tocable de esta
            // esquina.
            ControlesFlotantes(modifier = Modifier.align(Alignment.TopEnd)) {
                // La advertencia, y sólo la advertencia. Desde que el nombre se
                // fue al telón ésta es la única fila que se ve sin desplazar,
                // así que es acá donde *"hay perro"* tiene que aparecer.
                if (detalle.ficha == null || detalle.ficha.advertencias.isNotEmpty()) {
                    SueloDelControlFlotante {
                        AfordanteDeLaFicha(
                            ficha = detalle.ficha,
                            onEditar = fichaDelCliente.onEditar
                        )
                    }
                }
                SueloDelControlFlotante {
                    MspPrivacyEyeToggle(
                        masked = state.montosOcultos,
                        onToggle = onAlternarPrivacidad
                    )
                }
                SueloDelControlFlotante {
                    MspThemeToggle(darkTheme = state.temaOscuro, onToggle = onAlternarTema)
                }
            }
            DockDeAcciones(
                textoPrimario = "Registrar abono",
                onPrimario = onRegistrarAbono,
                onVisita = onRegistrarVisita,
                backdrop = backdrop,
                // **Notas y Condonar se fueron al "⋯".** A la vista quedan las
                // dos acciones diarias. Decisión del dueño sobre un mock
                // interactivo: condonar es ~3 % de los movimientos y Notas es
                // medio redundante —la tarjeta de la nota ya trae su `Editar`
                // arriba del dinero—. Ver `MenuDelDock`.
                //
                // Con la ficha ILEGIBLE el renglón sigue abriendo: `HojaDeLaFicha`
                // no monta nada si el estado no trae edición, así que el camino
                // ya está cerrado donde tiene que estarlo, y apagarlo aquí
                // también dejaría un control muerto sin decir por qué.
                menu = MenuDelDock(
                    // Condonar desde el CLIENTE tiene que preguntar a cuál
                    // cuenta, y reusa la hoja que el abono ya usa para eso. El
                    // conteo viaja al renglón para que el cobrador sepa, antes
                    // de tocar, que no va a condonar "todo".
                    condonar = AccionDeCondonar(
                        onAbrir = onCondonar,
                        cuentas = CuentaDelAbono.cobrables(detalle.ventas).size
                    ),
                    notas = AccionDeNotas(
                        onAbrir = fichaDelCliente.onEditar,
                        conContenido = detalle.ficha?.vacia == false,
                        advierte = detalle.ficha?.advertencias?.isNotEmpty() == true
                    ),
                    garantia = garantia
                )
            )
        }
    }
    HojaDeLaFicha(
        edicion = state.edicionDeLaFicha,
        onCerrar = fichaDelCliente.onCerrar,
        onSenal = fichaDelCliente.onSenal,
        onNota = fichaDelCliente.onNota,
        onGuardar = fichaDelCliente.onGuardar
    )
    if (eligiendoGarantia && garantiasAbiertas.bandas.size > 1 && state.detalle != null) {
        HojaDeGarantiasAbiertas(
            bandas = garantiasAbiertas.bandas,
            ventas = state.detalle.ventas,
            onAbrir = { referencia ->
                eligiendoGarantia = false
                garantiasAbiertas.onAbrir(referencia)
            },
            onCerrar = { eligiendoGarantia = false }
        )
    }
    val eleccion = state.eleccionDeCuenta
    if (eleccion != null && state.detalle != null) {
        HojaDeAbono(
            // La garantía también se abre sobre una venta ya liquidada: lista todas.
            cuentas = if (eleccion.destino == DestinoDeLaCuenta.GARANTIA) {
                state.detalle.ventas
            } else {
                CuentaDelAbono.cobrables(state.detalle.ventas)
            },
            elegida = eleccion.elegida,
            onElegir = abono.onElegir,
            onContinuar = abono.onContinuar,
            onCerrar = abono.onCerrar,
            ocultos = state.montosOcultos,
            destino = eleccion.destino,
            garantias = garantiasDeLasVentas
        )
    }
}

/**
 * Las tres acciones de la hoja "¿a cuál cuenta?".
 *
 * Juntas por la misma razón que [AccionesDeContacto] y [AccionesDeLaFicha]: el
 * contenido ya recibe muchas lambdas y detekt corta en siete.
 */
@Immutable
data class AccionesDelAbono(
    val onElegir: (Int) -> Unit = {},
    val onContinuar: () -> Unit = {},
    val onCerrar: () -> Unit = {}
)

/**
 * Las cinco acciones de la ficha, juntas.
 *
 * Van en un objeto y no en cinco parámetros sueltos porque
 * [DetalleClienteContent] ya recibe muchas lambdas y detekt corta ahí
 * (`LongParameterList`); además así la pantalla del golden pasa un default
 * inerte en vez de repetir cinco `{}`. Mismo criterio que
 * `AccionesDeLaVisita` en `:feature:visitas`.
 */
@Immutable
data class AccionesDeLaFicha(
    val onEditar: () -> Unit = {},
    val onCerrar: () -> Unit = {},
    val onSenal: (SenalDeFicha) -> Unit = {},
    val onNota: (String) -> Unit = {},
    val onGuardar: () -> Unit = {}
)

@Composable
private fun CuerpoDelCliente(
    riel: ScrollState,
    backdrop: MspBackdrop,
    aireAbajo: Dp,
    detalle: DetalleCliente,
    ocultos: Boolean,
    onAbrirVenta: (Int) -> Unit,
    contacto: AccionesDeContacto,
    onEditarFicha: () -> Unit,
    onVerUbicacion: (() -> Unit)?,
    banda: BandaDeGarantia? = null,
    onTocarBanda: () -> Unit = {}
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            // El desenfoque de la barra de abajo se dibuja ACÁ, no en la barra:
            // al desplazar lo que se invalida es este nodo, y una tira grabada
            // por la barra enseñaría el cuadro anterior. Ver `mspBackdropSource`.
            .mspBackdropSource(backdrop)
            .verticalScroll(riel)
            .padding(horizontal = MspTheme.spacing.md)
    ) {
        // **El aire del fondo.** Es lo único que el mapa cuesta en la pila: de
        // fondo no ocupa alto propio, y lo que decide dónde arranca el contenido
        // es este hueco. El encabezado va DENTRO del desplazamiento —y no fijo—
        // porque el nombre tiene que poder irse para que entre el encabezado
        // compacto; si se quedara clavado arriba, el compacto diría el nombre
        // dos veces.
        // **Y es el hueco el que recibe el toque del mapa**, no la capa del
        // fondo: el contenido desplazable se dibuja encima de ella y su
        // `scrollable` se queda con el evento, así que un `clickable` allá abajo
        // sería un control muerto. Ver el KDoc de `FondoDeLaPuerta`.
        val abrirElMapa = onVerUbicacion.takeIf { detalle.ultimoCobroAqui != null }
        Spacer(
            Modifier
                .fillMaxWidth()
                .height(altoDelFondo())
                .then(
                    if (abrirElMapa != null) {
                        Modifier
                            .clickable(onClick = abrirElMapa)
                            .semantics { contentDescription = VER_LA_UBICACION }
                    } else {
                        Modifier
                    }
                )
                .testTag(TOQUE_DEL_FONDO_TAG)
        )
        HojaDeIdentidad(detalle, contacto)
        Spacer(Modifier.height(MspTheme.spacing.sm + MspTheme.spacing.xs))
        // La garantía abierta (una, o "N garantías abiertas"), antes de la nota
        // y del dinero. Sin garantía no hay banda ni aire.
        banda?.let {
            BandaDeGarantiaEnPantalla(it, onTocar = onTocarBanda)
            Spacer(Modifier.height(MspTheme.spacing.sm + MspTheme.spacing.xs))
        }
        // **La nota, arriba.** Decisión del dueño: *"están hasta abajo y en
        // diminuto, casi no se ven"*. Sube ANTES del bloque del dinero, que es
        // el costo que esto tiene y que hasta ahora era el argumento para
        // dejarla abajo — ver el comentario de `SeccionDeLaFicha` más abajo y
        // el KDoc de `TarjetaDeNotaDestacada`.
        //
        // **Sin nota no hay tarjeta**, y por eso lo que se paga se paga sólo
        // donde hay algo que leer: una puerta en blanco no empuja ni un dp. El
        // estado "sin notas" se queda en su sección del fondo, con su
        // invitación a anotar.
        NotaDeLaPuerta(detalle, onEditarFicha)
        HojaDeDinero(detalle, ocultos)
        Spacer(Modifier.height(MspTheme.spacing.sm + MspTheme.spacing.xs))
        HojaDeVentas(detalle, ocultos, onAbrirVenta)
        // **Sin hoja de "productos".** Decisión del dueño: esos mismos nombres
        // ya encabezan cada renglón de "sus ventas" justo arriba —la cuenta se
        // nombra por su producto, no por su folio (ver `VentaEnLaHoja`)—, así
        // que la hoja repetía la lista completa un dedo más abajo y empujaba
        // hacia el fondo la bitácora y la ficha.
        //
        // El dato NO se dejó de leer: `DetalleCliente.productos` sigue viajando,
        // y la consulta que lo llena (`ProductosPort.productosPorVenta`) sigue
        // siendo obligatoria — de ella sale también el nombre de la cuenta de
        // cada contacto de la bitácora. Aquí sólo se dejó de pintar.
        //
        // La sección "productos" del detalle de VENTA sí se queda: ahí no es
        // redundante, es la única lista de lo que se compró en esa cuenta.
        //
        // **Sin la sección "últimos contactos".** Decisión del dueño: la única
        // puerta a "ver los N contactos" es hoy el detalle de VENTA, que ya
        // enseña la línea de tiempo de su propia cuenta con el mismo criterio
        // ([BitacoraDelCliente.VISIBLES_EN_LA_VENTA]). Repetirla acá mezclaba
        // TODAS las cuentas del cliente en una pantalla que ya pelea cada dp
        // contra el saldo.
        // Lo que queda de la ficha vive AL FONDO, donde la puso la Task 16: las
        // señales marcadas, la nota de la venta y los estados "sin notas" /
        // "no se pudieron leer". **La nota libre ya no está acá** — subió a
        // `TarjetaDeNotaDestacada`, y dejarla también abajo pondría el mismo
        // párrafo dos veces en una pantalla que pelea cada dp.
        //
        // Lo demás sigue sin costar un dp arriba del dinero, y por eso se
        // queda: `LaFichaSeVeYSeTocaTest` mide que el tope de "sus ventas" no
        // se mueva con las señales. Lo que sí sube, y gratis, es el afordante
        // del encabezado: ahí es donde una advertencia grita.
        SeccionDeLaFicha(
            ficha = detalle.ficha,
            notaDeLaVenta = detalle.notaDeLaVenta,
            onEditar = onEditarFicha
        )
        Spacer(Modifier.height(MspTheme.spacing.lg))
        // El aire que la barra tapa, con el alto que ella misma midió: 89 dp a
        // letra normal y 133 a las grandes, porque el dock se apila. Copiarlo
        // como constante es cómo el último renglón termina debajo del tramo
        // sólido la primera vez que alguien le agrega un botón.
        Spacer(Modifier.height(aireAbajo).testTag(AIRE_DEL_DOCK_TAG))
    }
}

/**
 * La nota libre de la puerta, **arriba del dinero** — o nada, si no hay nota.
 *
 * El rótulo es *"lo que anotaste"* porque acá la escribió el cobrador: es la
 * única nota de la app que se teclea en el teléfono, y decirlo en segunda
 * persona la separa de la que manda la oficina en el detalle de venta.
 *
 * La antigüedad se la pide a [TiempoRelativo], que es donde ya vivía cuando la
 * nota se pintaba al fondo: el "hoy" entra por [DetalleCliente.hoy] —el reloj
 * inyectado— y no se lee acá, o el texto cambiaría en cada recomposición.
 */
@Composable
private fun NotaDeLaPuerta(detalle: DetalleCliente, onEditar: () -> Unit) {
    val ficha = detalle.ficha ?: return
    val nota = ficha.nota ?: return
    TarjetaDeNotaDestacada(
        rotulo = "lo que anotaste",
        nota = nota,
        antiguedad = ficha.actualizada?.let {
            TiempoRelativo.de(AppTime.toBusinessDate(it), detalle.hoy)
        },
        onEditar = onEditar
    )
    Spacer(Modifier.height(MspTheme.spacing.sm + MspTheme.spacing.xs))
}

// ---------------------------------------------------------------------------
// EL RENGLÓN DEL NOMBRE SE FUE AL TELÓN
//
// Era una fila dentro del desplazamiento con el nombre a la izquierda y, a la
// derecha, la pastilla de la ficha, el ojo de privacidad y el sol/luna. Tenía
// alto FIJO a propósito: la pastilla aparece y desaparece con el estado de la
// ficha, y sin ese piso la ficha habría movido el dinero.
//
// Desde el 2026-09-25 el nombre vive en `TelonDelNombre`, sobre la parte baja
// del mapa, junto con la dirección completa. Los tres controles pasaron a
// `ControlesFlotantes`, fijos arriba a la derecha — el dueño los quiere ahí y
// ahora se alcanzan sin desplazar SIEMPRE, no sólo al principio.
//
// Lo que no cambió es por qué la pastilla sólo se pinta con algo que gritar:
// *"hay perro"* tiene que llegarle al cobrador antes de que abra el portón, y
// esa fila flotante es hoy lo único que se ve sin desplazar.
// ---------------------------------------------------------------------------

@Composable
private fun HojaDeIdentidad(detalle: DetalleCliente, contacto: AccionesDeContacto) {
    val visuales = detalle.ventas.take(CUADROS_EN_EL_RACIMO).map { estadoVisualDe(it.estado) }
    HojaContinua {
        SeccionDeHoja(primera = true) {
            // **Con la dirección escrita, siempre.** Regla del dueño, dicha
            // mirando el aparato: *"eso no se puede quitar nunca, siempre se
            // tiene que ver la dirección escrita"*. `f8621920` la había retirado
            // creyendo que el cuadro de abajo la decía entera; no la dice —a
            // escala grande el cuadro son 40 dp y un renglón con elipsis—. Ver
            // el KDoc de `BloqueDeIdentidad` para la medición.
            //
            // Va `detalle.direccion` (calle + ciudad) y no `detalle.calle`: lo
            // que no puede faltar es la dirección COMPLETA.
            BloqueDeIdentidad(
                estados = visuales.map { it.icono },
                colores = visuales.map { it.fondo to it.contenido },
                zona = detalle.zona
            )
            // Los dos datos que el rediseño perdió sin que nadie lo notara, DENTRO
            // de esta sección y no en una propia: todo lo que se agrega a la hoja
            // de identidad empuja la hoja del dinero, y una sección aparte costaba
            // 88 dp de más — medidos con `LaFichaSeVeYSeTocaTest` en rojo. Ver el
            // KDoc de `DatosDeLaPuerta`.
            Spacer(Modifier.height(MspTheme.spacing.xs))
            DatosDeLaPuerta(
                aval = detalle.aval,
                telefonoAval = detalle.telefonoAval,
                ultimaVisita = detalle.ultimaVisita?.let(AppTime::toBusinessDate)
            )
        }
        // **El cuadro de ubicación ya no vive acá: es el FONDO de la pantalla.**
        // Era una banda de 100 dp metida en esta hoja, con su `Separador`
        // encima, y por estar en la pila **empujaba el dinero**. De fondo no
        // cuesta un dp: lo que cuesta es dónde arranca el contenido, y eso lo
        // fija `altoDelFondo()` con los dp medidos delante. Ver
        // `FondoDeLaPuerta`.
        //
        // "Cómo llegar" es una acción más de la fila, permanente, y NO vuelve a
        // vivir dentro del cuadro. Cuando vivía ahí, cuál de los dos caminos se
        // pintaba lo decidía un dato —había cobro con GPS o no había—, así que el
        // cobrador veía una pantalla distinta para una acción que siempre se puede
        // hacer. Lo cerró `5417e65e` y se queda cerrado.
        //
        // Lo que abre es la app de mapas del teléfono, con la coordenada del
        // último cobro cuando se midió una y la dirección escrita cuando no. En
        // una colonia sin numeración esa es la diferencia entre llegar a la puerta
        // y llegar a la calle. Ver `IntentAccionesExternasAdapter`.
        SeccionDeHoja {
            // Sin "Ficha": las Notas se fueron al dock, donde se ven sin
            // desplazar y pueden llevar su distintivo. Ver `AccionesDelCliente`.
            AccionesDelCliente(
                onLlamar = contacto.onLlamar,
                onWhatsApp = contacto.onWhatsApp,
                onComoLlegar = contacto.onComoLlegar
            )
        }
    }
}

@Composable
private fun HojaDeDinero(detalle: DetalleCliente, ocultos: Boolean) {
    HojaContinua {
        SeccionDeHoja(primera = true) {
            SaldoDelCliente(
                saldo = detalle.saldoTotal,
                atrasos = detalle.resumen.atrasos,
                ocultos = ocultos
            )
        }
        SeccionDeHoja { CifrasDelCliente(detalle.resumen, ocultos = ocultos) }
        SeccionDeHoja {
            RitmoDelCliente(
                resumen = detalle.resumen,
                diaDeRuta = detalle.diaDeRuta,
                frecuencia = detalle.frecuencia
            )
        }
    }
}

@Composable
private fun HojaDeVentas(detalle: DetalleCliente, ocultos: Boolean, onAbrirVenta: (Int) -> Unit) {
    HojaContinua {
        TituloDeHoja("sus ventas")
        detalle.ventas.forEachIndexed { indice, venta ->
            if (indice > 0) Separador()
            VentaEnLaHoja(
                venta = venta,
                onAbrir = { onAbrirVenta(venta.ventaId) },
                ocultos = ocultos
            )
        }
    }
}

@Composable
internal fun Cargando() {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = MspTheme.colors.brand)
    }
}

@Composable
internal fun MensajeDeError(error: ErrorDeDetalle?, onAtras: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(MspTheme.spacing.lg),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = when (error) {
                ErrorDeDetalle.NO_ESTA_EN_EL_TELEFONO -> "No está en el teléfono"
                else -> "No se pudo abrir"
            },
            style = MspTheme.type.cardTitle,
            color = MspTheme.colors.onSurface
        )
        Spacer(Modifier.height(MspTheme.spacing.sm))
        VerTodos("Volver", onAtras)
    }
}

/**
 * Cuántos cuadros de estado caben en el racimo de identidad.
 *
 * Cuatro, como antes: a 22 dp más su aire, un quinto empieza a comerse el
 * renglón de zona y dirección, que es texto y pesa más que un cuadro de más.
 */
private const val CUADROS_EN_EL_RACIMO = 4
