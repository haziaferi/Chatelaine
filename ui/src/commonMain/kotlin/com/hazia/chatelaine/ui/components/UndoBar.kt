package com.hazia.chatelaine.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDecoration
import com.hazia.chatelaine.ui.i18n.LocalStrings
import com.hazia.chatelaine.ui.theme.LocalPalette

/**
 * The bar after a removal (record decision 6): [text] (`undo-text`) in `meta` and an underlined Undo (`undo`) in
 * `action` type, on `colour-selected` inside a `colour-edge` outline. The screen shows it for 10 s or until the next
 * action. [undoTip] is Undo's Windows tooltip (Quick add's "Ctrl+Z"). With no [onUndo], the bar is a line in the same
 * place with nothing to take back (an item deleted on another device). [actionLabel] names another button in Undo's
 * place (the trash's "Open"), with its own [textTag] and [actionTag].
 */
@Composable
fun UndoBar(
    text: String,
    onUndo: (() -> Unit)?,
    modifier: Modifier = Modifier,
    undoTip: String? = null,
    actionLabel: String? = null,
    textTag: String = "undo-text",
    actionTag: String = "undo",
) {
    val p = LocalPalette.current
    val shape = shapeToken("control")
    WithEnd(
        onUndo?.let { undo -> { Tip(undoTip) { BarAction(actionLabel ?: LocalStrings.current.undo, undo, actionTag) } } },
        modifier
            .fillMaxWidth()
            // Read out when it appears, after what is being read (role="status").
            .semantics { liveRegion = LiveRegionMode.Polite }
            .clip(shape)
            .background(p.selected)
            .border(sizeToken("rule"), p.edge, shape)
            .padding(start = spaceToken("l"), end = spaceToken("xs"), top = spaceToken("xs"), bottom = spaceToken("xs"))
            // Without Undo, as tall as with it.
            .heightIn(min = sizeToken("target")),
        space = spaceToken("s"),
    ) {
        BasicText(text, Modifier.testTag(textTag), style = type("meta", p.ink))
    }
}

/** A bar's button: [label] underlined in `action` type, `size-target` tall, with the focus ring. */
@Composable
private fun BarAction(label: String, onClick: () -> Unit, testTag: String) {
    val p = LocalPalette.current
    val shape = shapeToken("control")
    val source = rememberSource()
    Box(
        Modifier
            .testTag(testTag)
            .heightIn(min = sizeToken("target"))
            .clip(shape)
            .focusRing(source, shape)
            .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = spaceToken("l")),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(label, style = type("action", p.ink).copy(textDecoration = TextDecoration.Underline), maxLines = 1)
    }
}

/** The tags of a failure said in the sheet whose change it was. */
internal const val SHEET_FAILED_TEXT = "sheet-failed-text"
internal const val SHEET_FAILED_ICON = "sheet-failed-icon"

/**
 * The bar after a failed save, where the undo bar sits (Quick add's decision 12): the warning icon and [text]
 * (`save-failed-text`) in `meta`, on `colour-selected` inside an edge; edge and icon in `colour-error` (look.md,
 * "Status colours"), the text in ink, so it does not look like the undo bar. Read out at once (role="alert"). Most have no button (the screen's own action tries again); [onAction] adds one,
 * drawn as the undo bar's ([actionLabel], [actionTag]: Search's "Open" on an Item page not saved), the bar then as
 * tall as the undo bar. [inline] is the Item page's refused name under its field (`name-error`): no fill, padding
 * `space-s` `space-m`, as drawn there.
 */
@Composable
fun FailureBar(
    text: String,
    modifier: Modifier = Modifier,
    textTag: String = "save-failed-text",
    iconTag: String = "save-failed-icon",
    inline: Boolean = false,
    actionLabel: String = "",
    onAction: (() -> Unit)? = null,
    actionTag: String = "",
) {
    val p = LocalPalette.current
    val shape = shapeToken("control")
    // A button needs its label: none is drawn without one.
    val action = onAction?.takeIf { actionLabel.isNotEmpty() }
    val padding = when {
        inline -> Modifier.padding(horizontal = spaceToken("m"), vertical = spaceToken("s"))
        // As the undo bar with its button: as tall as it.
        action != null -> Modifier
            .padding(start = spaceToken("l"), end = spaceToken("xs"), top = spaceToken("xs"), bottom = spaceToken("xs"))
            .heightIn(min = sizeToken("target"))
        else -> Modifier.padding(horizontal = spaceToken("l"), vertical = spaceToken("m"))
    }
    WithEnd(
        action?.let { { BarAction(actionLabel, it, actionTag) } },
        modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Assertive }
            .clip(shape)
            .background(if (inline) Color.Transparent else p.selected)
            .border(sizeToken("rule"), p.error, shape)
            .then(padding),
        space = spaceToken("s"),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(spaceToken("s")), verticalAlignment = Alignment.CenterVertically) {
            Icon(LineIcons.warning, Modifier.testTag(iconTag), color = p.error)
            BasicText(text, Modifier.testTag(textTag).weight(1f), style = type("meta", p.ink))
        }
    }
}
