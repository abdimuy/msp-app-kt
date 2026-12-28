@file:Suppress("TooManyFunctions") // la banda y sus piezas: una función por estado que pinta.

package com.example.msp_app.feature.pagos.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.msp_app.core.designsystem.theme.MspColors
import com.example.msp_app.core.designsystem.theme.MspTheme
import com.example.msp_app.feature.pagos.domain.model.VentaDelCliente
import com.example.msp_app.feature.pagos.ui.AccionesIconos
import com.example.msp_app.feature.pagos.ui.BadgeSolido
import com.example.msp_app.feature.pagos.ui.TratoDelEstado
import java.util.Locale

/** `testTag` de la banda de garantía (detalle de venta y de cliente). */
const val BANDA_DE_GARANTIA_TAG: String = "pagos_banda_garantia"

/** `testTag` de cada tramo encendido de la barrita de pasos. */
const val TRAMO_ENCENDIDO_TAG: String = "pagos_banda_garantia_tramo_encendido"

/** `testTag` de la hoja con las garantías abiertas del cliente. */
const val HOJA_DE_GARANTIAS_TAG: String = "pagos_hoja_garantias"

/** `testTag` de cada garantía dentro de esa hoja. */
const val OPCION_DE_GARANTIA_TAG: String = "pagos_hoja_garantias_opcion"

/**
 * El color de la banda. `:feature:pagos` no conoce garantías: el tono llega
 * decidido (por el servidor, o por la cola del teléfono para [POR_ENVIAR]).
 */
enum class TonoDeGarantia { EN_CURSO, TE_TOCA, LISTA, ATENCION, POR_ENVIAR }

/**
 * Una garantía abierta ya redactada, lista para pintar.
 *
 * [titulo] y [subtitulo] son los del detalle de venta ("Garantía en la
 * oficina" / "No te toca nada por ahora · paso 3 de 5"). En el detalle de
 * cliente el título se arma con el nombre corto del artículo y [estadoCorto]
 * ("Ropero en la oficina"). [referencia] es lo que abre su detalle.
 */
@Immutable
data class BandaDeGarantia(
    val titulo: String,
    val subtitulo: String,
    val tono: TonoDeGarantia,
    val paso: Int = 0,
    val pasosTotal: Int = 0,
    val referencia: String = "",
    val ventaFolio: String? = null,
    val estadoCorto: String = "",
    val articulo: String? = null
)

/**
 * **La banda de garantía**: la misma pieza sólida que la promesa del detalle
 * de venta ([EstadoEnGrande]) —círculo con ícono, título y una línea— más una
 * barrita de [BandaDeGarantia.pasosTotal] tramos. Toda la banda se toca.
 *
 * Los textos no llevan `maxLines`: a letra grande la banda crece y las
 * palabras pasan enteras al renglón siguiente.
 */
@Composable
fun BandaDeGarantiaEnPantalla(
    banda: BandaDeGarantia,
    onTocar: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MspTheme.colors
    val fondo = fondoDe(banda.tono, colors)
    val sobre = sobreDe(banda.tono, colors)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(MspTheme.shapes.card)
            .background(fondo)
            .clickable(role = Role.Button, onClick = onTocar)
            .semantics(mergeDescendants = true) {}
            .testTag(BANDA_DE_GARANTIA_TAG)
            .padding(horizontal = MspTheme.spacing.md, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        CirculoDeGarantia(sobre)
        Column(modifier = Modifier.weight(1f)) {
            Text(text = banda.titulo, style = MspTheme.type.name, color = sobre)
            Text(
                text = banda.subtitulo,
                style = MspTheme.type.saleMeta,
                color = sobre.copy(alpha = TEXTO_SECUNDARIO)
            )
            if (banda.pasosTotal > 0) {
                Spacer(Modifier.height(MspTheme.spacing.sm))
                BarritaDePasos(banda.paso, banda.pasosTotal, sobre)
            }
        }
    }
}

@Composable
private fun CirculoDeGarantia(sobre: Color, lado: androidx.compose.ui.unit.Dp = LADO_DEL_CIRCULO) {
    Box(
        modifier = Modifier
            .size(lado)
            .clip(CircleShape)
            .background(sobre.copy(alpha = HALO_DEL_ICONO)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = AccionesIconos.Garantia,
            contentDescription = null,
            tint = sobre,
            modifier = Modifier.size(lado / 2)
        )
    }
}

@Composable
private fun BarritaDePasos(paso: Int, total: Int, sobre: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(TRAMO_ENTRE)
    ) {
        repeat(total) { i ->
            val encendido = i < paso
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(TRAMO_ALTO)
                    .clip(RoundedCornerShape(TRAMO_ALTO / 2))
                    .background(if (encendido) sobre else sobre.copy(alpha = TRAMO_APAGADO))
                    .then(if (encendido) Modifier.testTag(TRAMO_ENCENDIDO_TAG) else Modifier)
            )
        }
    }
}

/**
 * La banda del detalle de cliente. Con una garantía es la de esa garantía con
 * el nombre del artículo; con dos o más es "N garantías abiertas" con el
 * resumen de cada una, y tocarla abre la hoja para elegir.
 */
internal fun bandaDelCliente(
    bandas: List<BandaDeGarantia>,
    ventas: List<VentaDelCliente>
): BandaDeGarantia? = when (bandas.size) {
    0 -> null
    1 -> bandas.single().let { it.copy(titulo = enElCliente(it, ventas)) }
    else -> BandaDeGarantia(
        titulo = "${bandas.size} garantías abiertas",
        subtitulo = bandas.joinToString(" · ") { enElCliente(it, ventas) },
        tono = tonoDelResumen(bandas)
    )
}

/** "Ropero en la oficina": el nombre corto del artículo y en qué va su garantía. */
internal fun enElCliente(banda: BandaDeGarantia, ventas: List<VentaDelCliente>): String {
    val nombre = nombreCorto(banda, ventas)
    return if (banda.estadoCorto.isBlank()) nombre else "$nombre ${banda.estadoCorto}"
}

/**
 * La primera palabra del producto de la venta ("Refrigerador Mabe 14'" →
 * "Refrigerador"); si la venta no está en el teléfono, la del artículo que
 * mandó el servidor; sin venta, "Sin venta".
 */
internal fun nombreCorto(banda: BandaDeGarantia, ventas: List<VentaDelCliente>): String {
    val folio = banda.ventaFolio?.trim()
    val delTelefono = folio?.let { f -> ventas.firstOrNull { it.folio.trim() == f }?.descripcion }
    val fuente = delTelefono?.takeIf { it.isNotBlank() } ?: banda.articulo?.takeIf { it.isNotBlank() }
    val palabra = fuente?.trim()?.split(Regex("\\s+"))?.firstOrNull()
        ?: return if (folio == null) "Sin venta" else "Garantía"
    return palabra.lowercase(ES_MX).replaceFirstChar { it.titlecase(ES_MX) }
}

/** El tono del resumen: el de la garantía más urgente. */
private fun tonoDelResumen(bandas: List<BandaDeGarantia>): TonoDeGarantia =
    URGENCIA.firstOrNull { tono -> bandas.any { it.tono == tono } } ?: TonoDeGarantia.EN_CURSO

private val URGENCIA = listOf(
    TonoDeGarantia.ATENCION,
    TonoDeGarantia.LISTA,
    TonoDeGarantia.TE_TOCA,
    TonoDeGarantia.POR_ENVIAR,
    TonoDeGarantia.EN_CURSO
)

/**
 * **¿Cuál garantía?** Con dos o más abiertas, la hoja para elegir cuál abrir.
 * La misma configuración de `ModalBottomSheet` que [HojaDeAbono] (la hoja de
 * Condonar), para que suba y se vaya igual.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HojaDeGarantiasAbiertas(
    bandas: List<BandaDeGarantia>,
    ventas: List<VentaDelCliente>,
    onAbrir: (referencia: String) -> Unit,
    onCerrar: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onCerrar,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MspTheme.colors.surface,
        contentColor = MspTheme.colors.onSurface
    ) {
        CuerpoDeGarantiasAbiertas(bandas, ventas, onAbrir)
    }
}

/** El cuerpo de [HojaDeGarantiasAbiertas], suelto para goldens y toques (ver [CuerpoDeAbono]). */
@Composable
fun CuerpoDeGarantiasAbiertas(
    bandas: List<BandaDeGarantia>,
    ventas: List<VentaDelCliente>,
    onAbrir: (referencia: String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(MspTheme.spacing.md)
            .testTag(HOJA_DE_GARANTIAS_TAG)
    ) {
        Text(
            text = "¿Cuál garantía?",
            style = MspTheme.type.cardTitle,
            color = MspTheme.colors.onSurface
        )
        Spacer(Modifier.height(MspTheme.spacing.xs))
        Text(
            text = "Toca una para abrirla",
            style = MspTheme.type.caption,
            color = MspTheme.colors.onSurfaceMuted
        )
        Spacer(Modifier.height(MspTheme.spacing.md))
        bandas.forEach { banda ->
            OpcionDeGarantia(banda, enElCliente(banda, ventas)) { onAbrir(banda.referencia) }
            Spacer(Modifier.height(MspTheme.spacing.sm))
        }
    }
}

@Composable
private fun OpcionDeGarantia(banda: BandaDeGarantia, titulo: String, onTocar: () -> Unit) {
    val colors = MspTheme.colors
    Surface(
        onClick = onTocar,
        shape = MspTheme.shapes.field,
        color = colors.surface2,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = TOQUE_DE_LA_OPCION)
            .testTag(OPCION_DE_GARANTIA_TAG)
    ) {
        Row(
            modifier = Modifier.padding(MspTheme.spacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MspTheme.spacing.sm + MspTheme.spacing.xs)
        ) {
            Box(
                modifier = Modifier
                    .size(LADO_DE_LA_OPCION)
                    .clip(CircleShape)
                    .background(fondoDe(banda.tono, colors)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = AccionesIconos.Garantia,
                    contentDescription = null,
                    tint = sobreDe(banda.tono, colors),
                    modifier = Modifier.size(LADO_DE_LA_OPCION / 2)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(text = titulo, style = MspTheme.type.listTitle, color = colors.onSurface)
                Spacer(Modifier.height(MspTheme.spacing.xs))
                Text(
                    text = banda.subtitulo,
                    style = MspTheme.type.caption,
                    color = colors.onSurfaceMuted
                )
            }
            Icon(
                imageVector = AccionesIconos.Chevron,
                contentDescription = null,
                tint = colors.onSurfaceMuted,
                modifier = Modifier.size(CHEVRON)
            )
        }
    }
}

/**
 * Azul de marca para "en curso" y "te toca"; verde para "lista"; el rojo de la
 * promesa que no cae para "atención"; ámbar para "por enviar". Los sólidos son
 * los de [BadgeSolido], con su versión oscura.
 */
private fun fondoDe(tono: TonoDeGarantia, colors: MspColors): Color = when (tono) {
    TonoDeGarantia.EN_CURSO, TonoDeGarantia.TE_TOCA -> colors.brand
    TonoDeGarantia.LISTA -> BadgeSolido.solidoDe(TratoDelEstado.PAGADO, colors)
    TonoDeGarantia.ATENCION -> BadgeSolido.solidoDe(TratoDelEstado.DIFERIDO, colors)
    TonoDeGarantia.POR_ENVIAR -> BadgeSolido.solidoDe(TratoDelEstado.REGRESAS, colors)
}

private fun sobreDe(tono: TonoDeGarantia, colors: MspColors): Color = when (tono) {
    TonoDeGarantia.EN_CURSO, TonoDeGarantia.TE_TOCA -> colors.onBrand
    TonoDeGarantia.LISTA -> BadgeSolido.sobreSolidoDe(TratoDelEstado.PAGADO, colors)
    TonoDeGarantia.ATENCION -> BadgeSolido.sobreSolidoDe(TratoDelEstado.DIFERIDO, colors)
    TonoDeGarantia.POR_ENVIAR -> BadgeSolido.sobreSolidoDe(TratoDelEstado.REGRESAS, colors)
}

private val ES_MX: Locale = Locale.forLanguageTag("es-MX")
private val LADO_DEL_CIRCULO = 44.dp
private val LADO_DE_LA_OPCION = 36.dp
private val TOQUE_DE_LA_OPCION = 50.dp
private val CHEVRON = 18.dp
private val TRAMO_ALTO = 4.dp
private val TRAMO_ENTRE = 3.dp
private const val HALO_DEL_ICONO = 0.2f
private const val TEXTO_SECUNDARIO = 0.86f
private const val TRAMO_APAGADO = 0.32f
