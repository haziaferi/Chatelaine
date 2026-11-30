package com.hazia.chatelaine.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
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
 * The focus ring: while the control that reports to [source] has the focus, a `size-rule-strong` border in
 * `colour-accent` along [shape], over what the control draws. On the accent fill itself the ring is drawn in [color]
 * `colour-on-accent`, so it still shows. Every clickable component uses it, as their clicks draw no other indication.
 */
@Composable
internal fun Modifier.focusRing(
    source: InteractionSource,
    shape: Shape,
    color: Color = LocalPalette.current.accent,
): Modifier {
    val focused by source.collectIsFocusedAsState()
    return if (focused) border(sizeToken("rule-strong"), color, shape) else this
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
