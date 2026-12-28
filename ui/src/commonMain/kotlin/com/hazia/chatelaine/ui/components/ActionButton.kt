package com.hazia.chatelaine.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.hazia.chatelaine.ui.theme.LocalPalette

/**
 * The three kinds of labelled button (docs/design/look.md). [Primary]: the one main action, accent fill (`tag-add`).
 * [Secondary]: an edge outline (`tag-remove`, `quick-add`). [Ghost]: a rule outline in `meta` type (`select-all`,
 * `clear-search`).
 */
enum class ButtonKind { Primary, Secondary, Ghost }

/**
 * A labelled button, at least `size-target` tall, with an optional [icon] before the label. Pressed: the primary
 * takes `colour-accent-pressed`, the others `colour-selected`. Disabled: the primary loses its fill for an edge outline;
 * every kind's label turns `colour-sub`. A secondary that stays [on] (Windows' "New item" while the pane holds Quick
 * add) has the `colour-selected` fill and an ink edge, and reads as pressed (aria-pressed); null: not a toggle.
 * [contentStart] puts the icon and label at the start (the Item page's full-width buttons), not in the middle.
 * [quietWhenDisabled]: a disabled primary takes a flat `colour-selected` fill and no edge instead of the outline.
 * [spoken]: what a screen reader says instead of a [label] that many buttons share (Restore). [keysName]: the name the
 * keyboard finds it by again ([Keyboard]), for a button whose [testTag] changes with what it does.
 * A label too long for its line goes on to a second one before it is cut; beside an [icon] both start at the icon.
 */
@Composable
fun ActionButton(
    label: String,
    onClick: () -> Unit,
    testTag: String,
    kind: ButtonKind,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: LineIcon? = null,
    on: Boolean? = null,
    contentStart: Boolean = false,
    quietWhenDisabled: Boolean = false,
    spoken: String? = null,
    keysName: String = testTag,
) {
    val p = LocalPalette.current
    val source = rememberSource()
    val pressed by source.collectIsPressedAsState()
    val down = pressed && enabled
    val fill: Color
    val edge: Color
    val ink: Color
    when (kind) {
        ButtonKind.Primary -> if (enabled) {
            fill = if (down) p.accentPressed else p.accent
            edge = fill
            ink = p.onAccent
        } else if (quietWhenDisabled) {
            // The typed-word question's confirm (place.md decision 9): a flat fill, so it never reads as a second Keep it.
            fill = p.selected
            edge = Color.Transparent
            ink = p.sub
        } else {
            fill = Color.Transparent
            edge = p.edge
            ink = p.sub
        }
        ButtonKind.Secondary -> {
            fill = if (down || on == true) p.selected else p.surface
            edge = if (on == true) p.ink else p.edge
            ink = if (enabled) p.ink else p.sub
        }
        ButtonKind.Ghost -> {
            fill = if (down) p.selected else Color.Transparent
            edge = p.rule
            ink = if (enabled) p.ink else p.sub
        }
    }
    val ghost = kind == ButtonKind.Ghost
    val shape = shapeToken("control")
    Row(
        modifier
            .then(LocalKeyboard.current.remembers(keysName))
            .testTag(testTag)
            .heightIn(min = sizeToken("target"))
            .clip(shape)
            // Before the border: an outer modifier draws after what it wraps, so the ring lands on top of the edge.
            .focusRing(source, shape, onAccent = kind == ButtonKind.Primary && enabled)
            .background(fill)
            .border(sizeToken("rule"), edge, shape)
            .clickable(interactionSource = source, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { if (on != null) toggleableState = ToggleableState(on) }
            .padding(horizontal = spaceToken(if (ghost) "m" else "l"), vertical = spaceToken(if (ghost) "xs" else "s")),
        horizontalArrangement = Arrangement.spacedBy(
            spaceToken(if (ghost) "s" else "xs"),
            if (contentStart) Alignment.Start else Alignment.CenterHorizontally,
        ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Icon(icon, color = ink)
        val words = type(if (ghost) "meta" else "action", ink)
        BasicText(
            // On the words, not on the button, which would be read out with both.
            label, if (spoken == null) Modifier else Modifier.semantics { contentDescription = spoken },
            style = if (contentStart || icon != null) words else words.copy(textAlign = TextAlign.Center),
            maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
    }
}
