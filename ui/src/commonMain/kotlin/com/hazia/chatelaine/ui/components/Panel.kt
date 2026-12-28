package com.hazia.chatelaine.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import com.hazia.chatelaine.ui.i18n.LocalStrings
import com.hazia.chatelaine.ui.theme.LocalPalette
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics

/**
 * Windows' panel under a button, the phone sheet's counterpart: [width] wide (`size-panel`), a `colour-edge` outline,
 * its [title] in `name` type (`pop-title`) with a close ✕ (`pop-close`, its key as the tooltip [closeTip]), then
 * [content], which scrolls by itself, and a [foot] that stays in view under it. The screen places it and closes it on
 * Esc or a click outside. [titleTag] as the phone sheet's. While it is open Tab goes round its own controls, as in a
 * question (R154); when the one with the focus goes, ✕ has it.
 */
@Composable
fun Panel(
    title: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    width: Dp = sizeToken("panel"),
    closeTip: String? = null,
    titleTag: String = "pop-title",
    foot: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val p = LocalPalette.current
    val shape = shapeToken("control")
    val round = rememberTabRound()
    Column(
        modifier
            .then(round.holds)
            .width(width)
            .clip(shape)
            .background(p.bg)
            .border(sizeToken("rule"), p.edge, shape)
            .padding(start = spaceToken("l"), end = spaceToken("l"), top = spaceToken("m"), bottom = spaceToken("l")),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(top = spaceToken("xs"), bottom = spaceToken("s")),
            horizontalArrangement = Arrangement.spacedBy(spaceToken("s")),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicText(title, Modifier.testTag(titleTag).weight(1f).semantics { heading() }, style = type("name", p.ink))
            Tip(closeTip) { IconButton(LineIcons.x, LocalStrings.current.close, onClose, testTag = "pop-close", modifier = round.first) }
        }
        content()
        if (foot != null) {
            Box(Modifier.fillMaxWidth().topRule(sizeToken("rule"), p.rule).padding(top = spaceToken("s"))) { foot() }
        }
        round.End()
    }
}

/**
 * Keeps Tab inside what is open beside or over a Windows screen (a [Panel], a picker in the pane's place), as in a
 * question (R154): [holds] goes on all of it, [first] on its ✕, and [End] is its last child. When the control with the
 * focus goes, ✕ has it. A click, or the screen taking the focus back, still leaves.
 */
@Composable
internal fun rememberTabRound(): TabRound {
    val focus = LocalFocusManager.current
    val round = remember(focus) { TabRound(focus) }
    LaunchedEffect(round.lost) { if (round.lost > 0 && !round.has) round.toFirst() }
    return round
}

internal class TabRound(private val focus: FocusManager) {
    private val close = FocusRequester()
    private val end = FocusRequester()
    var has by mutableStateOf(false)
        private set
    var lost by mutableIntStateOf(0)
        private set

    // Where Tab is on its way: past the first control backwards, in from the end, or out to the screen.
    private var over = false
    private var atEnd = false
    private var gone = false

    val first: Modifier = Modifier.focusRequester(close)

    fun toFirst() = close.requestFocus()

    val holds: Modifier = Modifier
        .onFocusChanged {
            // Taken by the screen (a pick, a close), it is not lost.
            if (has && !it.hasFocus && !gone) lost++
            if (it.hasFocus) gone = false
            has = it.hasFocus
        }
        .onPreviewKeyEvent { e ->
            // Back from the first control: in from the end, where nothing else can be reached.
            if (e.type != KeyEventType.KeyDown || e.key != Key.Tab || !e.isShiftPressed || e.isCtrlPressed || e.isAltPressed) {
                return@onPreviewKeyEvent false
            }
            over = false
            focus.moveFocus(FocusDirection.Previous)
            if (over) {
                atEnd = true
                end.requestFocus()
                focus.moveFocus(FocusDirection.Previous)
                atEnd = false
            }
            true
        }
        .focusProperties {
            onExit = {
                when (requestedFocusDirection) {
                    FocusDirection.Next -> close.requestFocus()
                    FocusDirection.Enter -> gone = true
                    else -> {
                        over = requestedFocusDirection == FocusDirection.Previous
                        cancelFocusChange()
                    }
                }
            }
        }
        .focusGroup()

    @Composable
    fun End() = Box(Modifier.focusRequester(end).focusProperties { canFocus = atEnd }.focusable())
}
