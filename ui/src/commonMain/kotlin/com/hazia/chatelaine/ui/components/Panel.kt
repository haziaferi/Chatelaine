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
    val focus = LocalFocusManager.current
    val close = remember { FocusRequester() }
    val end = remember { FocusRequester() }
    val round = remember { Round() }
    var has by remember { mutableStateOf(false) }
    var lost by remember { mutableIntStateOf(0) }
    LaunchedEffect(lost) { if (lost > 0 && !has) close.requestFocus() }
    Column(
        modifier
            .onFocusChanged {
                // Taken by the screen (a pick, a close), it is not lost.
                if (has && !it.hasFocus && !round.left) lost++
                if (it.hasFocus) round.left = false
                has = it.hasFocus
            }
            .onPreviewKeyEvent { e ->
                // Back from the first control: in from the end, where nothing else can be reached.
                if (e.type != KeyEventType.KeyDown || e.key != Key.Tab || !e.isShiftPressed || e.isCtrlPressed || e.isAltPressed) {
                    return@onPreviewKeyEvent false
                }
                round.over = false
                focus.moveFocus(FocusDirection.Previous)
                if (round.over) {
                    round.atEnd = true
                    end.requestFocus()
                    focus.moveFocus(FocusDirection.Previous)
                    round.atEnd = false
                }
                true
            }
            .focusProperties {
                onExit = {
                    when (requestedFocusDirection) {
                        FocusDirection.Next -> close.requestFocus()
                        FocusDirection.Enter -> round.left = true
                        else -> {
                            round.over = requestedFocusDirection == FocusDirection.Previous
                            cancelFocusChange()
                        }
                    }
                }
            }
            .focusGroup()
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
            Tip(closeTip) { IconButton(LineIcons.x, LocalStrings.current.close, onClose, testTag = "pop-close", modifier = Modifier.focusRequester(close)) }
        }
        content()
        if (foot != null) {
            Box(Modifier.fillMaxWidth().topRule(sizeToken("rule"), p.rule).padding(top = spaceToken("s"))) { foot() }
        }
        Box(Modifier.focusRequester(end).focusProperties { canFocus = round.atEnd }.focusable())
    }
}

/** Where Tab is on its way round a [Panel]: past the first control backwards ([over]), in from the [atEnd], out ([left]). */
private class Round {
    var over = false
    var atEnd = false
    var left = false
}
