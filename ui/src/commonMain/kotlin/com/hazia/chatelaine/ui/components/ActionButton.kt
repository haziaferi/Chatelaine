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
 * every kind's label turns `colour-sub`.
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
        } else {
            fill = Color.Transparent
            edge = p.edge
            ink = p.sub
        }
        ButtonKind.Secondary -> {
            fill = if (down) p.selected else p.surface
            edge = p.edge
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
            .testTag(testTag)
            .heightIn(min = sizeToken("target"))
            .clip(shape)
            // Before the border: an outer modifier draws after what it wraps, so the ring lands on top of the edge.
            .focusRing(source, shape, onAccent = kind == ButtonKind.Primary && enabled)
            .background(fill)
            .border(sizeToken("rule"), edge, shape)
            .clickable(interactionSource = source, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = spaceToken(if (ghost) "m" else "l"), vertical = spaceToken(if (ghost) "xs" else "s")),
        horizontalArrangement = Arrangement.spacedBy(spaceToken(if (ghost) "s" else "xs"), Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Icon(icon, color = ink)
        BasicText(label, style = type(if (ghost) "meta" else "action", ink), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
