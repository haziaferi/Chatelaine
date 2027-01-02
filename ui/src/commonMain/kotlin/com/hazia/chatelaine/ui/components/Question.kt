package com.hazia.chatelaine.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusTarget
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import com.hazia.chatelaine.ui.i18n.LocalStrings
import com.hazia.chatelaine.ui.theme.LocalPalette

/** How far down the window a question sits when there is room for it there. */
private const val DOWN = 0.3f

/**
 * Every question of the app, over a scrim: [title], [body], the typed word's [field] where a delete asks for one, then
 * [keepLabel] (outlined) and [confirmLabel] (filled; not enabled until [ready]). Without a field Keep has the focus, so
 * Enter keeps; Esc keeps too. [wide] (Windows) holds it to `panel-wide`, its buttons at the right and Keep's key shown.
 * A touched button takes no focus on the phone, so there the question itself holds it: a field of the page behind it
 * would keep the cursor and the keyboard.
 *
 * It sits 30 % down, or higher where it would not fit (a phone with its keyboard up); what is still too tall scrolls
 * over the buttons, which stay in view. While it is open the keyboard's focus goes round its own controls, and a
 * screen reader finds nothing behind it.
 *
 * Tags: `[stem]-dialog`, `-title`, `-body`, `-keep`, `-confirm`.
 */
@Composable
fun QuestionDialog(
    stem: String,
    title: String,
    body: String,
    keepLabel: String,
    confirmLabel: String,
    onKeep: () -> Unit,
    onConfirm: () -> Unit,
    wide: Boolean,
    ready: Boolean = true,
    field: (@Composable () -> Unit)? = null,
) {
    val p = LocalPalette.current
    val first = remember { FocusRequester() }
    val keep = remember { FocusRequester() }
    val confirm = remember { FocusRequester() }
    val hold = remember { FocusRequester() }
    // Held and not only cleared, or Esc on a keyboard would reach nothing.
    val holds = !wide && field == null
    if (holds) LaunchedEffect(Unit) { hold.requestFocus() }
    BoxWithConstraints(
        Modifier.fillMaxSize()
            // On the whole window, not on the card: a screen reader leaves out what a named pane covers.
            .semantics { paneTitle = title }
            .onPreviewKeyEvent { e ->
                if (e.type == KeyEventType.KeyDown && e.key == Key.Escape) {
                    onKeep()
                    true
                } else {
                    false
                }
            }
            .then(if (holds) Modifier.focusRequester(hold).focusTarget() else Modifier),
    ) {
        Box(Modifier.matchParentSize().background(p.scrim).pointerInput(Unit) { detectTapGestures { } })
        val shape = shapeToken("control")
        val drop = maxHeight * DOWN
        // In here: what is outside runs before the buttons exist.
        if (field == null) LaunchedEffect(Unit) { keep.requestFocus() }
        Column(
            Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = spaceToken("gutter"))
                .downBy(drop, spaceToken("gutter"))
                .then(if (wide) Modifier.widthIn(max = sizeToken("panel-wide")) else Modifier)
                .fillMaxWidth()
                .testTag("$stem-dialog")
                .background(p.bg, shape)
                .border(sizeToken("rule-strong"), p.ink, shape)
                .padding(spaceToken("l"))
                .focusProperties {
                    onExit = {
                        when (requestedFocusDirection) {
                            FocusDirection.Next -> if (field == null) keep.requestFocus() else first.requestFocus()
                            FocusDirection.Previous -> if (ready) confirm.requestFocus() else keep.requestFocus()
                            // A screen taking the focus back as the question closes.
                            FocusDirection.Enter -> Unit
                            else -> cancelFocusChange()
                        }
                    }
                }
                .focusGroup(),
        ) {
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                BasicText(title, Modifier.testTag("$stem-title").semantics { heading() }, style = type("title", p.ink))
                BasicText(body, Modifier.testTag("$stem-body").padding(top = spaceToken("s")), style = type("body", p.ink))
                if (field != null) Box(Modifier.focusRequester(first).focusGroup()) { field() }
            }
            ButtonFlow(Modifier.padding(top = spaceToken("l"), bottom = spaceToken("s")), atEnd = wide) {
                Tip(if (wide) LocalStrings.current.keyEscape else null) {
                    ActionButton(
                        keepLabel, onKeep, testTag = "$stem-keep", kind = ButtonKind.Secondary,
                        modifier = Modifier.fillMaxWidth().focusRequester(keep),
                    )
                }
                ActionButton(
                    confirmLabel, onConfirm, testTag = "$stem-confirm", kind = ButtonKind.Primary,
                    modifier = Modifier.fillMaxWidth().focusRequester(confirm), enabled = ready, quietWhenDisabled = true,
                )
            }
        }
    }
}

/** [drop] from the top when that leaves room for the whole of it, else as much higher as it needs, [edge] from the ends. */
private fun Modifier.downBy(drop: Dp, edge: Dp) = layout { measurable, constraints ->
    val margin = edge.roundToPx()
    val placeable = measurable.measure(constraints.copy(minHeight = 0, maxHeight = (constraints.maxHeight - 2 * margin).coerceAtLeast(0)))
    val y = minOf(drop.roundToPx(), constraints.maxHeight - margin - placeable.height).coerceAtLeast(0)
    layout(placeable.width, y + placeable.height) { placeable.place(0, y) }
}
