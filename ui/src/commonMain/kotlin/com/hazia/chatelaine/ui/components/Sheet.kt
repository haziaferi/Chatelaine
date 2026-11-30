package com.hazia.chatelaine.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import com.hazia.chatelaine.ui.i18n.LocalStrings
import com.hazia.chatelaine.ui.theme.LocalPalette

/**
 * The phone's bottom sheet: over a `colour-scrim` layer that keeps what it covers dimmed and inert (a tap on it
 * closes the sheet), a page-coloured sheet under a `size-rule-strong` ink rule, its [title] (`sheet-title`) and a
 * close ✕ (`sheet-close`), then [content].
 */
@Composable
fun Sheet(
    title: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val p = LocalPalette.current
    Box(modifier.fillMaxSize()) {
        Box(
            Modifier.matchParentSize().background(p.scrim).pointerInput(onClose) { detectTapGestures { onClose() } },
        )
        val corner = radiusToken("control")
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = corner, topEnd = corner))
                .background(p.bg)
                .topRule(sizeToken("rule-strong"), p.ink)
                // Taps on the sheet stay on the sheet.
                .pointerInput(Unit) { detectTapGestures { } },
        ) {
            Row(
                Modifier.fillMaxWidth().padding(start = spaceToken("gutter"), end = spaceToken("s"), top = spaceToken("l")),
                horizontalArrangement = Arrangement.spacedBy(spaceToken("s")),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BasicText(title, Modifier.testTag("sheet-title").weight(1f), style = type("title", p.ink))
                IconButton(LineIcons.x, LocalStrings.current.close, onClose, testTag = "sheet-close")
            }
            Column(
                Modifier.fillMaxWidth().padding(
                    start = spaceToken("gutter"), end = spaceToken("gutter"), top = spaceToken("xs"), bottom = spaceToken("s"),
                ),
                content = content,
            )
        }
    }
}
