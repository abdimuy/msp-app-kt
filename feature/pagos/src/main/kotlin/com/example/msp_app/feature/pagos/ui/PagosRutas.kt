package com.example.msp_app.feature.pagos.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.example.msp_app.feature.pagos.domain.model.UbicacionDelCobro
import com.example.msp_app.feature.pagos.ui.components.HojaDelContacto

/**
 * Las rutas de `:feature:pagos`.
 *
 * ## Por qué destinos y no diálogos
 *
 * El detalle —y, en las Tasks 18-19, la captura— son **destinos de navegación
 * con su propio ViewModel y `SavedStateHandle`**, no `FullScreenDialog`. La
 * cámara (Tasks 22-23) manda al usuario fuera de la app y el proceso puede
 * morir mientras tanto: un destino con `SavedStateHandle` vuelve con su
 * argumento intacto, un diálogo alojado en la composición del llamador no
 * vuelve en absoluto. Por eso el argumento se lee del `SavedStateHandle` y no
 * de un parámetro del Composable.
 *
 * Los nombres de argumento son constantes compartidas entre la ruta y el
 * ViewModel a propósito: una cadena repetida en dos lados es un `null` en
 * producción esperando a que alguien renombre uno de los dos.
 */
object PagosRutas {

    /** Argumento `CLIENTE_ID` del detalle de cliente. */
    const val ARG_CLIENTE_ID: String = "clienteId"

    /** Argumento `DOCTO_CC_ACR_ID` del detalle de venta. */
    const val ARG_VENTA_ID: String = "ventaId"

    /** Argumento `Payment.ID` del ticket de pago. */
    const val ARG_PAGO_ID: String = "pagoId"

    /**
     * La lista de cobranza por cliente (Task 17) — el reemplazo de las dos
     * listas de hoy. Sin argumentos: es la ruta del cobrador completa.
     */
    const val LISTA_CLIENTES: String = "pagos/clientes"

    /** Detalle de cliente. Desde la lista y el mapa se entra por aquí (Task 21). */
    const val DETALLE_CLIENTE: String = "pagos/cliente/{$ARG_CLIENTE_ID}"

    /**
     * La bitácora completa de UNA VENTA.
     *
     * Lleva el `ventaId` y no una lista ya armada: la bitácora es de la CUENTA,
     * y pasarla por la ruta la congelaría en lo que se leyó al abrir el
     * detalle — un abono registrado en medio no aparecería.
     *
     * **Por venta, no por cliente.** Hasta la Task de "quitar últimos contactos
     * del detalle de cliente" esta ruta llevaba el `clienteId`: el detalle de
     * cliente era la única puerta. Con esa sección quitada, la única puerta a
     * "ver los N contactos" es hoy el detalle de VENTA, así que la bitácora
     * cambió de llave con ella.
     */
    const val BITACORA: String = "pagos/venta/{$ARG_VENTA_ID}/bitacora"

    /** Detalle de venta. Desde un pago o un recibo se entra directo aquí (Task 21). */
    const val DETALLE_VENTA: String = "pagos/venta/{$ARG_VENTA_ID}"

    /**
     * Registrar abono (Task 18). **La pantalla del dinero**, y por eso un
     * destino propio y no un diálogo: su `SavedStateHandle` sostiene la clave de
     * idempotencia y el guard anti-duplicado, que tienen que sobrevivir a la
     * rotación y a la muerte del proceso mientras la cámara (Task 22) está
     * encima. Un diálogo alojado en la composición del llamador no vuelve.
     */
    const val REGISTRAR_ABONO: String = "pagos/abono/{$ARG_VENTA_ID}"

    /** La ruta concreta del cliente [clienteId]. */
    fun detalleCliente(clienteId: Int): String = "pagos/cliente/$clienteId"

    /** La bitácora de la venta [ventaId]. */
    fun bitacora(ventaId: Int): String = "pagos/venta/$ventaId/bitacora"

    /** La ruta concreta de la venta [ventaId]. */
    fun detalleVenta(ventaId: Int): String = "pagos/venta/$ventaId"

    /**
     * Ticket de pago (Task 20). Lleva **solo** el `pagoId`: la pantalla resuelve
     * la venta desde el abono, así que vuelve entera después de una rotación o
     * de que el proceso muera con el picker de Bluetooth encima, sin depender de
     * quién navegó hasta ella.
     */
    const val TICKET_PAGO: String = "pagos/ticket/{$ARG_PAGO_ID}"

    /** La ruta concreta para abonar a la venta [ventaId]. */
    fun registrarAbono(ventaId: Int): String = "pagos/abono/$ventaId"

    /** La ruta concreta del ticket del abono [pagoId]. */
    fun ticketDePago(pagoId: String): String = "pagos/ticket/$pagoId"
}

/**
 * Registra los dos destinos de detalle en el grafo de navegación de la app.
 *
 * Se expone como extensión de [NavGraphBuilder] para que `:app` cablee el grafo
 * sin conocer los ViewModels ni los Composables internos del feature — el mismo
 * reparto que ya usa el resto de la app.
 *
 * ## Por qué los callbacks llevan el id que llevan (Task 21)
 *
 * Los dos destinos comparten esta función, así que un callback que significara
 * una cosa desde el cliente y otra desde la venta sería imposible de cablear en
 * `:app`: ahí no se sabe por cuál de los dos entró la llamada. Por eso:
 *
 * - [onRegistrarAbono] recibe **siempre un `ventaId`**. El abono es de una
 *   cuenta, nunca de una persona: `pagos/abono/{ventaId}` no tiene forma de
 *   cobrarle "al cliente". Desde el detalle de cliente lo resuelve
 *   [DetalleClienteScreen] con la cuenta que encabeza "sus ventas".
 * - [onRegistrarVisita] recibe **`clienteId` y `ventaId`**, el segundo nulo
 *   cuando se entró por el cliente: se visita una puerta, y la cuenta abierta
 *   es contexto opcional (`VisitasRutas.SIN_VENTA`).
 * - [onVerAbonos] recibe el `ventaId` de la cuenta cuyo "Ver los N abonos" se
 *   tocó. Hasta hoy es el MISMO destino que el extinto "⋯" abría —la pantalla
 *   legada, donde vive la condonación—, y sigue siéndolo: quitar el "⋯" sólo
 *   cerró esa puerta, no ésta.
 * - [onVerGarantia] recibe el `DOCTO_CC_ID` de la venta —no el id de la
 *   garantía—, porque el flujo de garantías de `:app` está indexado por venta
 *   (`GuaranteesViewModel.getGuaranteeSaleById`), no por `EXTERNAL_ID`.
 * - [onCondonar] recibe el `ventaId` de la cuenta —igual que [onVerAbonos]—.
 *   La condonación en sí sigue viviendo en `:app`
 *   (`NewForgivenessDialog`, sin reescribir): este callback sólo navega. Es
 *   una puerta NUEVA y siempre visible, que no depende de que la cuenta tenga
 *   liquidación vigente ni de que ya existan abonos que ver.
 *
 * [ubicacion] es el mapa de un renglón de la línea de tiempo de la venta —el
 * mismo destino y el mismo objeto que ya usa [destinoDeBitacora] (Ver
 * [UbicacionEnLaBitacora]). La venta no dibuja un cuadro de puerta propio,
 * así que no hace falta el `suelo` de [UbicacionEnElDetalle].
 *
 * [onVerContactos] recibe el `ventaId` de la cuenta cuyo "Ver los N contactos"
 * se tocó — el destino nuevo de [destinoDeBitacora], ahora por venta. Es el
 * reemplazo de lo que el detalle de CLIENTE ofrecía antes de perder su sección
 * "últimos contactos": la única puerta a la bitácora es hoy esta.
 *
 * [envoltura] es la bisagra del menú lateral, igual que en
 * [destinoDeListaDeClientes]: `:app` pasa el menú con apertura desde la barra
 * superior (spec §2.2.1); el default no envuelve nada, para montar la ruta en
 * una prueba de este módulo sin saber que existe un menú.
 */
// Un callback por destino al que esta pantalla puede llevar: no es fan-out
// accidental, es la lista de puertas del detalle de venta. Agruparlos en un
// objeto sólo para bajar el conteo escondería esa lista detrás de un nombre
// y obligaría a `:app` a construir un tipo del feature para registrar el
// grafo. Mismo criterio con el que el `.yml` ya exime a `@Dao` y `@Module`.
@Suppress("LongParameterList")
fun NavGraphBuilder.destinosDePagos(
    onAtras: () -> Unit,
    onRegistrarAbono: (Int) -> Unit,
    onRegistrarVisita: (Int, Int?) -> Unit,
    onVerAbonos: (Int) -> Unit,
    onVerGarantia: (Int) -> Unit,
    onCondonar: (Int) -> Unit,
    onVerContactos: (Int) -> Unit = {},
    ubicacion: UbicacionEnLaBitacora = UbicacionEnLaBitacora(),
    garantiaV2: GarantiaV2DeLaVenta? = null,
    envoltura: @Composable (
        contenido: @Composable () -> Unit
    ) -> Unit = { contenido -> contenido() }
) {
    composable(
        route = PagosRutas.DETALLE_VENTA,
        arguments = listOf(navArgument(PagosRutas.ARG_VENTA_ID) { type = NavType.IntType })
    ) { entrada ->
        // Este destino conoce la VENTA, no al cliente. Viaja el `ventaId` y
        // quien lo resuelve es el módulo de ubicación, que es el que lee Room.
        val ventaId = entrada.arguments?.getInt(PagosRutas.ARG_VENTA_ID) ?: 0
        envoltura {
            DetalleVentaScreen(
                viewModel = hiltViewModel(),
                onAtras = onAtras,
                onRegistrarAbono = onRegistrarAbono,
                onRegistrarVisita = onRegistrarVisita,
                onVerAbonos = onVerAbonos,
                onVerGarantia = onVerGarantia,
                onVerContactos = onVerContactos,
                onVerUbicacion = { _, direccion, pagoId ->
                    ubicacion.onVerLugares(null, ventaId, direccion, pagoId)
                },
                onCondonar = onCondonar,
                onVerTicket = ubicacion.onVerTicket,
                garantiaV2 = garantiaV2
            )
        }
    }
}

/**
 * **El mapa del detalle de cliente: quién lo dibuja y a dónde lleva el toque.**
 *
 * Las dos cosas viven del lado de `:app` porque `play-services-maps` está
 * declarada ahí (`app/build.gradle.kts:348-350`) y este módulo no la declara ni
 * debe declararla — mismo reparto del principio 17 que ya usan `TemaDeLaAppPort`
 * y `LiquidacionPort`.
 *
 * [suelo] es el mapa chico del cuadro de la puerta. **Opcional, y `null`
 * significa "nadie la cerró"**: ahí el cuadro se queda con su dibujo, que es la
 * degradación correcta y no una pantalla rota. Así un `@Preview`, un test o un
 * host futuro montan esta ruta sin tener que saber que existe un mapa.
 *
 * [onVer] es el destino que abre ese mapa completo, con zoom, y solo se dispara
 * cuando hay un punto medido. Recibe el punto **y la dirección escrita**: el
 * mapa enseña dónde, y la hoja al pie tiene que decir de qué puerta se trata —
 * una coordenada suelta no se lo dice a nadie. No compite con "cómo llegar":
 * aquélla sale de la app a navegar por un `geo:`, ésta enseña la puerta dentro
 * de la app.
 */
@Immutable
data class UbicacionEnElDetalle(
    val onVer: (UbicacionDelCobro, String) -> Unit = { _, _ -> },
    /**
     * **El mapa de TODOS los lugares del cliente**, con su id.
     *
     * Es aditivo a [onVer] a propósito: [onVer] sólo lleva un punto, y la
     * pantalla de ubicación dejó de enseñar un punto para enseñar **los lugares
     * del cliente** —agrupados, con el más grande marcado como la puerta cuando
     * se la gana—. Para eso hace falta a quién mirar, y el `clienteId` sólo
     * existe aquí, en el argumento de navegación de este destino.
     *
     * No reemplaza a [onVer] para no tocar la firma que las pantallas ya usan:
     * el destino envuelve la llamada y le agrega el id.
     *
     * **Sin `pagoId`.** El detalle de cliente perdió su sección "últimos
     * contactos" (decisión del dueño): lo único que abre este mapa hoy es el
     * cuadro de la puerta, que nunca sale de un renglón y por lo tanto nunca
     * tiene una medición que destacar.
     */
    val onVerLugares: (clienteId: Int, direccion: String) -> Unit = { _, _ -> },
    val suelo: (@Composable (UbicacionDelCobro?, onTocar: () -> Unit) -> Unit)? = null
)

/**
 * **Las dos acciones de dinero del detalle de cliente, que van sobre una CUENTA.**
 *
 * Abonar y condonar reciben las dos un `ventaId` —el `DOCTO_CC_ACR_ID`— y
 * ninguna de las dos es de una persona: el dinero entra a una cuenta y se
 * perdona en una cuenta. Cuál, lo decide la pantalla: directo cuando hay una
 * sola y preguntando en la hoja *"¿a cuál cuenta?"* cuando hay varias.
 *
 * Van en un objeto y no en dos parámetros sueltos por lo mismo que
 * [UbicacionEnElDetalle]: con ellos sueltos [destinoDeDetalleCliente] pasa de
 * los siete parámetros que detekt corta (`LongParameterList`). Es además el
 * mismo criterio con el que la pantalla agrupa sus lambdas en
 * `AccionesDeContacto` y `AccionesDeLaFicha`.
 *
 * **Condonar desde el cliente no es una ruta nueva**: es la misma que el detalle
 * de venta ya usaba, con el mismo `NewForgivenessDialog` sin reescribir. Lo
 * único que cambió es de dónde sale el `ventaId`.
 */
@Immutable
data class DineroDeLaCuenta(
    val onRegistrarAbono: (Int) -> Unit = {},
    val onCondonar: (Int) -> Unit = {}
)

/**
 * Registra el **detalle de cliente** en el grafo.
 *
 * Va aparte de [destinosDePagos] por la misma razón que la lista y el abono: la
 * pantalla dejó de compartir callbacks con el detalle de venta. **Ya no recibe
 * `onVerContactos`**: el detalle de cliente perdió su sección "últimos
 * contactos" (decisión del dueño) y con ella su única puerta a la bitácora — la
 * de hoy es [destinoDeBitacora], por venta, desde el detalle de VENTA.
 *
 * **No recibe las acciones que salen de la app** (llamar, WhatsApp, cómo llegar):
 * las resuelve el ViewModel por `AccionesExternasPort`. `:app` no tiene por qué
 * saber cómo se marca un teléfono, y así el fallo de abrirlas queda reportado por
 * telemetría en vez de perderse en un `onClick`.
 *
 * [onRegistrarAbono] recibe **siempre un `ventaId`**: el abono es de una cuenta,
 * nunca de una persona. Cuál cuenta lo decide la pantalla — directo cuando hay
 * una sola, y preguntando en una hoja cuando hay varias.
 *
 * ## [ubicacion] — lo único que este destino le pide a `:app`
 *
 * Ver [UbicacionEnElDetalle]. Va en un objeto y no en dos parámetros sueltos
 * porque con ellos esta función llega a los siete que detekt corta
 * (`LongParameterList`), que es el mismo motivo por el que el contenido de la
 * pantalla agrupa sus lambdas en `AccionesDeContacto` y `AccionesDeLaFicha`.
 *
 * [envoltura] es la bisagra del menú lateral, igual que en
 * [destinoDeListaDeClientes]: `:app` pasa el menú con apertura desde la barra
 * superior (spec §2.2.1); el default no envuelve nada, para montar la ruta en
 * una prueba de este módulo sin saber que existe un menú.
 */
@Suppress("LongParameterList") // salidas de la pantalla y lo que `:app` le inyecta.
fun NavGraphBuilder.destinoDeDetalleCliente(
    onAtras: () -> Unit,
    onAbrirVenta: (Int) -> Unit,
    onRegistrarVisita: (Int, Int?) -> Unit,
    dinero: DineroDeLaCuenta = DineroDeLaCuenta(),
    ubicacion: UbicacionEnElDetalle = UbicacionEnElDetalle(),
    garantiaV2: GarantiaV2DelCliente? = null,
    envoltura: @Composable (
        contenido: @Composable () -> Unit
    ) -> Unit = { contenido -> contenido() }
) {
    composable(
        route = PagosRutas.DETALLE_CLIENTE,
        arguments = listOf(navArgument(PagosRutas.ARG_CLIENTE_ID) { type = NavType.IntType })
    ) { entrada ->
        // El `clienteId` sólo existe aquí, en el argumento de navegación. La
        // pantalla no lo lleva en su callback, así que el destino lo agrega al
        // pasar — ver `UbicacionEnElDetalle.onVerLugares`.
        val clienteId = entrada.arguments?.getInt(PagosRutas.ARG_CLIENTE_ID) ?: 0
        envoltura {
            DetalleClienteScreen(
                viewModel = hiltViewModel(),
                onAtras = onAtras,
                onAbrirVenta = onAbrirVenta,
                onRegistrarAbono = dinero.onRegistrarAbono,
                onRegistrarVisita = onRegistrarVisita,
                onVerUbicacion = { _, direccion ->
                    ubicacion.onVerLugares(clienteId, direccion)
                },
                onCondonar = dinero.onCondonar,
                garantiaV2 = garantiaV2,
                suelo = ubicacion.suelo
            )
        }
    }
}

/**
 * **El mapa de UN contacto de la bitácora: a dónde lleva tocar un renglón.**
 *
 * Vive del lado de `:app` por lo mismo que [UbicacionEnElDetalle]: el mapa
 * completo necesita `play-services-maps`, que se declara allá y no en este módulo
 * (principio 17).
 *
 * [onVer] recibe el punto de **ese** abono o de **esa** visita —no el del último
 * cobro del cliente, que es otra puerta y otro día— y la dirección escrita del
 * cliente, porque la hoja al pie del mapa tiene que decir de qué puerta se trata.
 *
 * ## Por qué un objeto y no una lambda suelta
 *
 * No es por el umbral de detekt: este destino tiene dos parámetros, no siete. Es
 * para que los dos destinos que abren el mapa se lean igual en el grafo de `:app`
 * —`ubicacion = …` en los dos— y para que el día que la bitácora quiera su propio
 * mapa chico, como el del detalle, entre como miembro de este objeto en vez de
 * como un parámetro más de la función.
 *
 * Es un objeto **propio** y no [UbicacionEnElDetalle] reusado: aquél trae `suelo`,
 * la ranura del mapa chico del cuadro de la puerta, y esta pantalla no dibuja
 * ningún cuadro. Un miembro que siempre se ignora es una promesa falsa.
 */
@Immutable
data class UbicacionEnLaBitacora(
    val onVer: (UbicacionDelCobro, String) -> Unit = { _, _ -> },
    /**
     * **El mapa de todos los lugares**, con el id que este destino conoce.
     *
     * La bitácora conoce el `clienteId`; el detalle de venta conoce el
     * `ventaId`. Los dos usan este objeto, así que viajan los dos y el que no
     * aplica va en `null` — resolverlo es trabajo del módulo de ubicación, que
     * es quien sabe leer Room.
     *
     * Ver el gemelo en [UbicacionEnElDetalle.onVerLugares] para por qué es
     * aditivo y no un cambio de [onVer].
     */
    val onVerLugares: (clienteId: Int?, ventaId: Int?, direccion: String, pagoId: String) -> Unit =
        { _, _, _, _ -> },
    /**
     * A dónde lleva la opción "Ticket" de [HojaDelContacto].
     *
     * Su default no navega a ninguna parte, igual que [onVer]: es lo que deja
     * montar estas rutas en un `@Preview` o en un test sin saber que existe un
     * ticket.
     */
    val onVerTicket: (String) -> Unit = {}
)

/**
 * Registra la **bitácora** de una venta en el grafo.
 *
 * Es el destino que libera al "⋯" de su doble vida: ese botón abría la pantalla
 * legada y era también el único camino a "ver los N contactos". Ahora la bitácora
 * tiene su propia casa y el "⋯" se pudo quitar sin perder nada.
 *
 * **Por venta, y no por cliente.** Cuando el detalle de cliente perdió su
 * sección "últimos contactos" (decisión del dueño), la única puerta a esta
 * pantalla pasó a ser "ver los N contactos" del detalle de VENTA — por eso lee
 * [PagosRutas.ARG_VENTA_ID] y no [PagosRutas.ARG_CLIENTE_ID].
 *
 * [ubicacion] es lo único que este destino le pide a `:app` — ver
 * [UbicacionEnLaBitacora]. Su default no navega a ninguna parte, que es lo que
 * deja montar esta ruta en un `@Preview` o en un test sin saber que existe un
 * mapa.
 */
fun NavGraphBuilder.destinoDeBitacora(
    onAtras: () -> Unit,
    ubicacion: UbicacionEnLaBitacora = UbicacionEnLaBitacora()
) {
    composable(
        route = PagosRutas.BITACORA,
        arguments = listOf(navArgument(PagosRutas.ARG_VENTA_ID) { type = NavType.IntType })
    ) { entrada ->
        val ventaId = entrada.arguments?.getInt(PagosRutas.ARG_VENTA_ID) ?: 0
        BitacoraScreen(
            viewModel = hiltViewModel(),
            onAtras = onAtras,
            // Sin `clienteId`: esta ruta sólo lleva el `ventaId` — la pantalla
            // lo resuelve por su cuenta desde la venta. Ver el gemelo en
            // `destinosDePagos.onVerUbicacion`.
            onVerUbicacion = { _, direccion, pagoId ->
                ubicacion.onVerLugares(null, ventaId, direccion, pagoId)
            },
            onVerTicket = ubicacion.onVerTicket
        )
    }
}

/**
 * Registra la lista de clientes (Task 17) en el grafo de navegación.
 *
 * Va **aparte** de [destinosDePagos] y no dentro: sumarle un séptimo callback a
 * aquella función la pondría exactamente en el umbral de `LongParameterList`
 * (7) que detekt aplica a este módulo, y una lista de siete lambdas sueltas ya
 * es difícil de leer en la llamada. Son dos registros cohesivos en vez de uno
 * largo; la Task 21, que cablea los puntos de entrada, llama a los dos.
 *
 * ## [envoltura] — el ÚNICO punto de cableado del menú lateral
 *
 * La hamburguesa de esta pantalla abre el menú lateral (decisión del dueño,
 * 2026-10-05), que vive en `:app`, fuera del alcance de este módulo —
 * `:feature:pagos` no puede depender de `:app`. [envoltura] es la bisagra:
 * recibe el contenido de esta pantalla ya armado —una función que solo
 * necesita un `onAbrirMenu` resuelto— y decide cómo (y si) lo envuelve.
 * `:app` pasa el menú lateral real (ver `envoltura` en
 * `DestinosDeCobranzaGraph.kt`); el default no envuelve nada (`onAbrirMenu`
 * es un no-op), que es lo que deja montar esta ruta en un test de este
 * módulo sin saber que existe un menú.
 *
 * El menú lateral nuevo (`docs/superpowers/specs/2026-10-05-menu-lateral-design.md`)
 * ya llegó y ya está cableado — `DestinosDeCobranzaGraph.kt` pasa `MenuDeLaApp`
 * como [envoltura] real. Si el menú cambia otra vez, lo que cambia sigue
 * siendo sólo esa [envoltura]: este destino no se vuelve a tocar.
 */
fun NavGraphBuilder.destinoDeListaDeClientes(
    onAbrirCliente: (Int) -> Unit,
    onAbrirVenta: (Int) -> Unit,
    envoltura: @Composable (contenido: @Composable (onAbrirMenu: () -> Unit) -> Unit) -> Unit =
        { contenido -> contenido {} },
    /** E-APP-119: la venta local sin terminar del aviso; `null` abre el borrador. */
    onAbrirVentaLocal: (String?) -> Unit = {}
) {
    composable(route = PagosRutas.LISTA_CLIENTES) {
        envoltura { onAbrirMenu ->
            ListaDeClientesScreen(
                viewModel = hiltViewModel(),
                onAbrirCliente = onAbrirCliente,
                onAbrirVenta = onAbrirVenta,
                onAbrirMenu = onAbrirMenu,
                onAbrirVentaLocal = onAbrirVentaLocal
            )
        }
    }
}

/**
 * Registra el destino de **registrar abono** (Task 18) en el grafo.
 *
 * Va aparte de [destinosDePagos] por la misma razón que la lista: cada registro
 * se queda con los callbacks que le tocan, en vez de una función de nueve
 * lambdas sueltas. La Task 21, que cablea los puntos de entrada, llama a los
 * tres.
 *
 * [onRegistrado] recibe el id del abono — la Task 20 lo lleva al ticket.
 */
fun NavGraphBuilder.destinoDeRegistrarAbono(onAtras: () -> Unit, onRegistrado: (String) -> Unit) {
    composable(
        route = PagosRutas.REGISTRAR_ABONO,
        arguments = listOf(navArgument(PagosRutas.ARG_VENTA_ID) { type = NavType.IntType })
    ) {
        RegistrarAbonoScreen(
            viewModel = hiltViewModel(),
            onAtras = onAtras,
            onRegistrado = onRegistrado
        )
    }
}

/**
 * Registra el destino del **ticket de pago** (Task 20) en el grafo.
 *
 * Aparte de los demás por el mismo criterio: cada registro se queda con los
 * callbacks que le tocan. La Task 21, que cablea los puntos de entrada, es la
 * que lleva el `onRegistrado` del abono hasta [PagosRutas.ticketDePago].
 */
fun NavGraphBuilder.destinoDeTicketDePago(onAtras: () -> Unit) {
    composable(
        route = PagosRutas.TICKET_PAGO,
        arguments = listOf(navArgument(PagosRutas.ARG_PAGO_ID) { type = NavType.StringType })
    ) {
        TicketDePagoScreen(viewModel = hiltViewModel(), onAtras = onAtras)
    }
}
