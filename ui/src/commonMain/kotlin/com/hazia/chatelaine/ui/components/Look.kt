package com.hazia.chatelaine.ui.components

import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hazia.chatelaine.ui.theme.LocalPalette
import com.hazia.chatelaine.ui.theme.Tokens

/*
 * What every component reads from the look's tokens (docs/design/look.md); the names are the token names without
 * their family prefix, as tokens.css writes them.
 */

internal fun sizeToken(name: String): Dp = Tokens.size.getValue(name)
internal fun spaceToken(name: String): Dp = Tokens.space.getValue(name)
internal fun radiusToken(name: String): Dp = Tokens.radius.getValue(name)

internal fun shapeToken(name: String) = RoundedCornerShape(radiusToken(name))

/** The type style [name] (`title`, `body`, `name`, `action`, `meta`, `meta-strong`) in [color]. */
internal fun type(name: String, color: Color): TextStyle {
    val t = Tokens.type.getValue(name)
    return TextStyle(color = color, fontSize = t.size, lineHeight = t.line, fontWeight = t.weight)
}

@Composable
internal fun rememberSource() = remember { MutableInteractionSource() }

/**
 * The focus ring: while the control that reports to [source] has the focus, a `size-rule-strong` line in
 * `colour-accent` along [shape], over what the control draws. On the accent fill (the enabled primary) the line is
 * [onAccent] `colour-on-accent`, drawn `size-rule-strong` in from the edge, so an accent frame stays outside it and the
 * control keeps its outline. A control whose own edge is as strong and nearly as dark (a filter chip) has its accent
 * line [inset] the same way. [overPhoto], a line in `colour-bg` runs inside it: the accent alone can be as dark or as
 * light as the photo's edge. Not [shown], there is none; [also] draws it on a row that the screen's own keys act from.
 * Every clickable component uses it, as their clicks draw no other indication. It is always in the modifier chain, drawn
 * transparent while unfocused, and never changes layout.
 *
 * Put it after the control's `clip` and before its `background` and `border`: a modifier draws after what it wraps,
 * so a border placed before the ring would cover it.
 */
@Composable
internal fun Modifier.focusRing(
    source: InteractionSource,
    shape: Shape,
    onAccent: Boolean = false,
    inset: Boolean = onAccent,
    overPhoto: Boolean = false,
    shown: Boolean = true,
    also: Boolean = false,
): Modifier {
    val has by source.collectIsFocusedAsState()
    val focused = also || has && shown
    val p = LocalPalette.current
    val color = when {
        !focused -> Color.Transparent
        onAccent -> p.onAccent
        else -> p.accent
    }
    val width = sizeToken("rule-strong")
    val from = if (inset) width else 0.dp
    return drawWithContent {
        drawContent()
        val w = width.toPx()

        // [edge]: the line's centre, in from the bounds.
        fun line(edge: Float, color: Color) {
            val inner = Size(size.width - 2 * edge, size.height - 2 * edge)
            if (inner.width > 0f && inner.height > 0f) {
                translate(edge, edge) {
                    drawOutline(shape.createOutline(inner, layoutDirection, this), color, style = Stroke(w))
                }
            }
        }
        line(from.toPx() + w / 2, color)
        if (overPhoto && focused) line(from.toPx() + w * 3 / 2, p.bg)
    }
}

/** A rule of [width] along the bottom edge, as the rows and the Windows toolbar draw it. */
internal fun Modifier.bottomRule(width: Dp, color: Color) = drawBehind {
    val w = width.toPx()
    drawRect(color, Offset(0f, size.height - w), Size(size.width, w))
}

/** A rule of [width] along the top edge, as the phone's toolbar and sheet draw it. */
internal fun Modifier.topRule(width: Dp, color: Color) = drawBehind {
    drawRect(color, Offset.Zero, Size(size.width, width.toPx()))
}

/** A bar of [width] down the start edge: the Windows mark of the row open beside the results. */
internal fun Modifier.startBar(width: Dp, color: Color) = drawBehind {
    drawRect(color, Offset.Zero, Size(width.toPx(), size.height))
}
