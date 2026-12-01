package com.hazia.chatelaine.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.TooltipArea
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import com.hazia.chatelaine.ui.theme.LocalPalette

/** The tooltip as the look's other outlined boxes draw it: `meta` type on the page, in a `colour-edge` outline. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
actual fun Tip(text: String?, content: @Composable () -> Unit) {
    if (text == null) return content()
    val p = LocalPalette.current
    val shape = shapeToken("control")
    TooltipArea(
        tooltip = {
            Box(
                Modifier.clip(shape).background(p.bg).border(sizeToken("rule"), p.edge, shape)
                    .padding(horizontal = spaceToken("s"), vertical = spaceToken("xs")),
            ) {
                BasicText(text, style = type("meta", p.ink))
            }
        },
        delayMillis = TIP_DELAY_MS,
        content = content,
    )
}

private const val TIP_DELAY_MS = 600
