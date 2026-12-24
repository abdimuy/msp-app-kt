package com.example.msp_app.feature.garantias.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.msp_app.core.designsystem.component.MspCard
import com.example.msp_app.core.designsystem.theme.MspTheme

/**
 * Las piezas con las que la captura de garantías habla el mismo idioma que la
 * lista de clientes, la ficha y el detalle de venta de `:feature:pagos`.
 *
 * Son copias con los **mismos tokens** (no un import): `:feature:garantias` no
 * depende de `:feature:pagos`. Cada una nombra de cuál pieza de pagos sale.
 */

/** Sombra suave de la tarjeta (decisión del dueño de 2026-10-02, igual que `Tarjeta`). */
private val SOMBRA_DE_LA_TARJETA = 2.dp

private val TOQUE_DE_LA_OPCION = 56.dp

private val GROSOR_DEL_BORDE = 1.dp

private val GROSOR_DE_LA_ELEGIDA = 2.dp

private val SANGRIA_DEL_CONTROL = 3.dp

/**
 * La tarjeta base: `MspCard` con `shapes.card` y la sombra de 2 dp, como
 * `Tarjeta` de `PiezasComunes`. No agrega relleno interior: cada tarjeta de la
 * captura trae el suyo (filas de opciones, campos).
 */
@Composable
fun TarjetaDeGarantia(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    conRelleno: Boolean = true,
    content: @Composable () -> Unit
) {
    MspCard(
        modifier = modifier.fillMaxWidth(),
        shape = MspTheme.shapes.card,
        shadowElevation = SOMBRA_DE_LA_TARJETA,
        onClick = onClick
    ) {
        if (conRelleno) {
            Box(Modifier.padding(MspTheme.spacing.md)) {
                content()
            }
        } else {
            content()
        }
    }
}

/**
 * Una opción elegible: el renglón con hairline de la hoja "Agregar" y de la
 * lista de cuentas. Elegida lleva borde `brand` de 2 dp y fondo `brandTint`;
 * con [multiple] se acompaña de una palomita (varios a la vez), nunca sólo del
 * color. [pie] es la aclaración de una línea.
 */
@Composable
fun OpcionDeGarantia(
    titulo: String,
    elegida: Boolean,
    onElegir: () -> Unit,
    modifier: Modifier = Modifier,
    pie: String? = null,
    apoyo: String? = null,
    habilitada: Boolean = true,
    multiple: Boolean = false
) {
    val colores = MspTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = TOQUE_DE_LA_OPCION)
            .clip(MspTheme.shapes.card)
            .background(if (elegida) colores.brandTint else colores.surface)
            .border(
                width = if (elegida) GROSOR_DE_LA_ELEGIDA else GROSOR_DEL_BORDE,
                color = if (elegida) colores.brand else colores.outline,
                shape = MspTheme.shapes.card
            )
            .selectable(
                selected = elegida,
                enabled = habilitada,
                role = if (multiple) Role.Checkbox else Role.RadioButton,
                onClick = onElegir
            )
            .padding(horizontal = MspTheme.spacing.md, vertical = MspTheme.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MspTheme.spacing.sm)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = titulo,
                style = MspTheme.type.cardTitle,
                color = when {
                    !habilitada -> colores.onSurfaceMuted
                    elegida -> colores.brand
                    else -> colores.onSurface
                }
            )
            if (pie != null) {
                Text(
                    text = pie,
                    style = MspTheme.type.caption,
                    color = colores.onSurfaceMuted
                )
            }
        }
        if (apoyo != null) {
            Text(text = apoyo, style = MspTheme.type.caption, color = colores.onSurfaceMuted)
        }
        if (elegida) {
            Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = null,
                tint = colores.brand,
                modifier = Modifier.size(MspTheme.spacing.lg)
            )
        }
    }
}

/** Una opción de [ControlDeDosOpciones]. */
class SegmentoDeGarantia(val titulo: String, val pie: String = "")

/**
 * El control segmentado de dos opciones, con la receta de `ControlSegmentado`
 * de la lista (`Por visitar · No paga · Pagados`): marco `surface` con
 * hairline y forma `control`, segmento activo en `brand` con texto `onBrand`.
 * Cada segmento lleva su aclaración de una línea debajo del título.
 */
@Composable
fun ControlDeDosOpciones(
    primera: SegmentoDeGarantia,
    segunda: SegmentoDeGarantia,
    primeraElegida: Boolean,
    onElegir: (primera: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(MspTheme.shapes.control)
            .background(MspTheme.colors.surface)
            .border(
                BorderStroke(GROSOR_DEL_BORDE, MspTheme.colors.outline),
                MspTheme.shapes.control
            )
            .padding(SANGRIA_DEL_CONTROL),
        horizontalArrangement = Arrangement.spacedBy(SANGRIA_DEL_CONTROL)
    ) {
        SegmentoDelControl(primera, primeraElegida, { onElegir(true) }, Modifier.weight(1f))
        SegmentoDelControl(segunda, !primeraElegida, { onElegir(false) }, Modifier.weight(1f))
    }
}

@Composable
private fun SegmentoDelControl(
    segmento: SegmentoDeGarantia,
    activo: Boolean,
    onElegir: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colores = MspTheme.colors
    Column(
        modifier = modifier
            .heightIn(min = TOQUE_DE_LA_OPCION)
            .clip(MspTheme.shapes.chip9)
            .background(if (activo) colores.brand else colores.surface)
            .selectable(selected = activo, role = Role.RadioButton, onClick = onElegir)
            .padding(horizontal = MspTheme.spacing.sm, vertical = MspTheme.spacing.sm),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = segmento.titulo,
            style = MspTheme.type.segmentLabel,
            color = if (activo) colores.onBrand else colores.onSurface,
            textAlign = TextAlign.Center
        )
        if (segmento.pie.isNotBlank()) {
            Text(
                text = segmento.pie,
                style = MspTheme.type.caption,
                color = if (activo) colores.onBrand else colores.onSurfaceMuted,
                textAlign = TextAlign.Center
            )
        }
    }
}

/**
 * La barra de acción de abajo: la banda anclada de `DockDeAcciones`. Va de
 * `background` levantado un 35 % hacia `surface` (el mismo [tinte] que el dock
 * de la ficha), con hairline arriba, y **se pinta antes del inset**: llega al
 * borde de la pantalla y su contenido se levanta por encima de la barra de
 * navegación del sistema (gestos o tres botones).
 */
@Composable
fun BarraDeAccion(modifier: Modifier = Modifier, contenido: @Composable ColumnScope.() -> Unit) {
    val tinte = lerp(MspTheme.colors.background, MspTheme.colors.surface, ELEVACION_DE_LA_BARRA)
    Column(modifier = modifier.fillMaxWidth().background(tinte)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(MspTheme.colors.outline)
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(
                    start = MspTheme.spacing.md,
                    end = MspTheme.spacing.md,
                    top = MspTheme.spacing.sm,
                    bottom = MspTheme.spacing.md
                ),
            verticalArrangement = Arrangement.spacedBy(MspTheme.spacing.sm),
            content = contenido
        )
    }
}

private const val ELEVACION_DE_LA_BARRA = 0.35f
