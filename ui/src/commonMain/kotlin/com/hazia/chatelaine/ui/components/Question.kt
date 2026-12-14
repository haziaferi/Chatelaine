package com.hazia.chatelaine.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.hazia.chatelaine.ui.theme.LocalPalette

/** A question's buttons' least width on Windows, as the Item page's delete question. */
private val DIALOG_BUTTON = 120.dp

/**
 * A question over a scrim, 30% down (the trash's Empty, a field's delete, a choice in use): [title], [body], then
 * [keepLabel] (outlined, focused, so Enter keeps) and [confirmLabel] (filled). Esc keeps. Tags: `[stem]-dialog`,
 * `-title`, `-body`, `-keep`, `-confirm`. [wide] (Windows) holds it to `panel-wide` with its buttons at the right.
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
) {
    val p = LocalPalette.current
    val keep = remember { FocusRequester() }
    LaunchedEffect(Unit) { keep.requestFocus() }
    BoxWithConstraints(
        Modifier.fillMaxSize().onPreviewKeyEvent { e ->
            if (e.type == KeyEventType.KeyDown && e.key == Key.Escape) {
                onKeep()
                true
            } else {
                false
            }
        },
    ) {
        Box(Modifier.matchParentSize().background(p.scrim).pointerInput(Unit) { detectTapGestures { } })
        val shape = shapeToken("control")
        Column(
            Modifier
                .testTag("$stem-dialog")
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(start = spaceToken("gutter"), end = spaceToken("gutter"), top = maxHeight * 0.3f)
                .then(if (wide) Modifier.width(sizeToken("panel-wide")) else Modifier.fillMaxWidth())
                .semantics { paneTitle = title }
                .background(p.bg, shape)
                .border(sizeToken("rule-strong"), p.ink, shape)
                .padding(spaceToken("l")),
        ) {
            BasicText(title, Modifier.testTag("$stem-title").semantics { heading() }, style = type("title", p.ink))
            BasicText(body, Modifier.testTag("$stem-body").padding(top = spaceToken("s")), style = type("body", p.ink))
            Row(
                Modifier.fillMaxWidth().padding(top = spaceToken("l"), bottom = spaceToken("s")),
                horizontalArrangement = if (wide) Arrangement.spacedBy(spaceToken("s"), Alignment.End) else Arrangement.spacedBy(spaceToken("s")),
            ) {
                val button = if (wide) Modifier.widthIn(min = DIALOG_BUTTON) else Modifier.weight(1f)
                ActionButton(keepLabel, onKeep, testTag = "$stem-keep", kind = ButtonKind.Secondary, modifier = button.focusRequester(keep))
                ActionButton(confirmLabel, onConfirm, testTag = "$stem-confirm", kind = ButtonKind.Primary, modifier = button)
            }
        }
    }
}
