package com.hazia.chatelaine.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.hazia.chatelaine.ui.i18n.LocalStrings
import com.hazia.chatelaine.ui.theme.LocalPalette
import androidx.compose.ui.semantics.heading

/** The height, at the usual text size, under which a sheet's bar takes its title's place. */
private val BAR_ROOM = 240.dp

/**
 * The phone's bottom sheet: over a `colour-scrim` layer that keeps what it covers dimmed and inert (a tap on it
 * closes the sheet), a page-coloured sheet under a `size-rule-strong` ink rule, its [title] (`sheet-title`) and a
 * close ✕ (`sheet-close`), then [bar] (what just happened in it, in view however far the rest scrolls; in the title's
 * place where there is little height) and [content]. The scrim covers the whole window, system bars included; the sheet sits
 * above the keyboard and the navigation bar, below the status bar, and leaves at least `size-target` of the
 * screen above it; a [content] taller than the room left scrolls under the title, over a [foot] that stays in view.
 * One [tall] always takes all that room, so what is typed in it does not move it as its list changes. [titleTag] names the title for a sheet whose record gives it a tag of its own (Tags' `rename-title`).
 */
@Composable
fun Sheet(
    title: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    titleTag: String = "sheet-title",
    foot: (@Composable () -> Unit)? = null,
    tall: Boolean = false,
    bar: (@Composable (Modifier) -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val p = LocalPalette.current
    // The pane is the whole window, not the sheet: a screen reader leaves out what a named pane covers.
    Box(modifier.fillMaxSize().semantics { paneTitle = title }) {
        Box(
            Modifier.matchParentSize().background(p.scrim).pointerInput(onClose) { detectTapGestures { onClose() } },
        )
        val corner = radiusToken("control")
        BoxWithConstraints(
            Modifier
                .align(Alignment.BottomCenter)
                // Edge to edge: clear of the keyboard, the navigation bar and the status bar.
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(top = sizeToken("target")),
        ) {
            // On a phone held sideways, what is typed in needs the room more than the title does.
            val instead = bar?.takeIf { maxHeight < BAR_ROOM * LocalDensity.current.fontScale }
            Column(
                Modifier
                    .fillMaxWidth()
                    .then(if (tall) Modifier.fillMaxHeight() else Modifier)
                    .clip(RoundedCornerShape(topStart = corner, topEnd = corner))
                    .background(p.bg)
                    .topRule(sizeToken("rule-strong"), p.ink)
                    // Taps on the sheet stay on the sheet.
                    .pointerInput(Unit) { detectTapGestures { } },
            ) {
                val close = @Composable { IconButton(LineIcons.x, LocalStrings.current.close, onClose, testTag = "sheet-close") }
                val head = Modifier.fillMaxWidth().padding(start = spaceToken("gutter"), end = spaceToken("s"), top = spaceToken("l"))
                if (instead != null) {
                    Row(head, Arrangement.spacedBy(spaceToken("s")), Alignment.CenterVertically) {
                        instead(Modifier.weight(1f))
                        close()
                    }
                } else {
                    TitleRow(close, atStart = false, head, space = spaceToken("s")) {
                        BasicText(title, Modifier.testTag(titleTag).semantics { heading() }, style = type("title", p.ink))
                    }
                    bar?.invoke(Modifier.padding(horizontal = spaceToken("gutter"), vertical = spaceToken("xs")))
                }
                Column(
                    Modifier
                        .weight(1f, fill = tall)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(start = spaceToken("gutter"), end = spaceToken("gutter"), top = spaceToken("xs"), bottom = spaceToken("s")),
                    content = content,
                )
                if (foot != null) PickerFoot(foot)
            }
        }
    }
}

/** The foot of a picker, under what scrolls: a `colour-rule` rule over the picker's one button. */
@Composable
internal fun PickerFoot(content: @Composable () -> Unit) {
    Box(
        Modifier.fillMaxWidth().topRule(sizeToken("rule"), LocalPalette.current.rule)
            .padding(start = spaceToken("gutter"), end = spaceToken("gutter"), top = spaceToken("s"), bottom = spaceToken("l")),
    ) { content() }
}
