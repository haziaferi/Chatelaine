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
 * action.
 */
@Composable
fun UndoBar(text: String, onUndo: () -> Unit, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    val shape = shapeToken("control")
    val source = rememberSource()
    Row(
        modifier
            .fillMaxWidth()
            // Read out when it appears, after what is being read (role="status").
            .semantics { liveRegion = LiveRegionMode.Polite }
            .clip(shape)
            .background(p.selected)
            .border(sizeToken("rule"), p.edge, shape)
            .padding(start = spaceToken("l"), end = spaceToken("xs"), top = spaceToken("xs"), bottom = spaceToken("xs")),
        horizontalArrangement = Arrangement.spacedBy(spaceToken("s")),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(text, Modifier.testTag("undo-text").weight(1f), style = type("meta", p.ink))
        Box(
            Modifier
                .testTag("undo")
                .heightIn(min = sizeToken("target"))
                .clip(shape)
                .focusRing(source, shape)
                .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onUndo)
                .padding(horizontal = spaceToken("l")),
            contentAlignment = Alignment.Center,
        ) {
            BasicText(
                LocalStrings.current.undo,
                style = type("action", p.ink).copy(textDecoration = TextDecoration.Underline),
                maxLines = 1,
            )
        }
    }
}
