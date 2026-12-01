package com.hazia.chatelaine.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.TooltipArea
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import com.hazia.chatelaine.ui.theme.LocalPalette

/**
 * The tooltip as the look's other outlined boxes draw it: `meta` type on the page, in a `colour-edge` outline. It
 * shows while the pointer rests on [content], and while [content] holds the keyboard focus, under it.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
actual fun Tip(text: String?, content: @Composable () -> Unit) {
    if (text == null) return content()
    var focused by remember { mutableStateOf(false) }
    Box(Modifier.onFocusChanged { focused = it.hasFocus }) {
        TooltipArea(tooltip = { TipBox(text) }, delayMillis = TIP_DELAY_MS, content = content)
        if (focused) {
            val gap = with(LocalDensity.current) { spaceToken("xs").roundToPx() }
            Popup(popupPositionProvider = remember(gap) { Below(gap) }) { TipBox(text) }
        }
    }
}

@Composable
private fun TipBox(text: String) {
    val p = LocalPalette.current
    val shape = shapeToken("control")
    Box(
        Modifier.clip(shape).background(p.bg).border(sizeToken("rule"), p.edge, shape)
            .padding(horizontal = spaceToken("s"), vertical = spaceToken("xs")),
    ) {
        BasicText(text, style = type("meta", p.ink))
    }
}

/** Under the anchor, [gap] below it, kept inside the window. */
private class Below(private val gap: Int) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val x = anchorBounds.left.coerceAtMost(windowSize.width - popupContentSize.width).coerceAtLeast(0)
        val below = anchorBounds.bottom + gap
        val y = if (below + popupContentSize.height <= windowSize.height) below else anchorBounds.top - gap - popupContentSize.height
        return IntOffset(x, y.coerceAtLeast(0))
    }
}

private const val TIP_DELAY_MS = 600
