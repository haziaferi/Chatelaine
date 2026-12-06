package com.hazia.chatelaine.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import com.hazia.chatelaine.ui.i18n.LocalStrings
import com.hazia.chatelaine.ui.theme.LocalPalette

/**
 * One result (`row-N`, item/open): the item's [name], its [tags] line with its [count] after them ("≈3" when
 * [approx], "×3" exact; read out "about 3", "3"), "not placed" when [notPlaced] and then any [notes] (Quick add's
 * same-name note), and the › that opens it. While [selecting], a check box (`row-N-select`) leads the row; a [selected] row has the
 * `colour-selected` fill. [wide] is the Windows grid row (Name, Tags, ›), whose box also shows under the pointer and
 * whose [open] row carries a `size-rule-strong` ink bar. The screen decides what [onClick] does (open, or toggle while
 * selecting on the phone) and when [onLongPress] starts selecting.
 */
@Composable
fun ItemRow(
    name: String,
    tags: List<String>,
    notPlaced: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
    selecting: Boolean = false,
    selected: Boolean = false,
    onToggle: () -> Unit = {},
    onLongPress: (() -> Unit)? = null,
    wide: Boolean = false,
    open: Boolean = false,
    notes: List<String> = emptyList(),
    locked: Boolean = false,
    opens: Boolean = true,
    count: Long? = null,
    approx: Boolean = false,
) {
    val p = LocalPalette.current
    val s = LocalStrings.current
    val source = rememberSource()
    val hovered by source.collectIsHoveredAsState()
    fun metaWith(shownCount: String?) =
        (tags + listOfNotNull(shownCount) + (if (notPlaced) listOf(s.notPlaced) else emptyList()) + notes).joinToString(" · ")
    val meta = metaWith(count?.let { countShown(it, approx) })
    // "≈3" would be read out as a symbol: the line's text for a reader says "about 3" (the row merges it after the
    // name, as with any meta line).
    val spoken = count?.let { metaWith(s.countSpoken(it, approx)) }
    val metaSemantics = if (spoken != null) Modifier.clearAndSetSemantics { text = AnnotatedString(spoken) } else Modifier
    val showBox = selecting || (wide && hovered)
    var row = modifier
        .testTag(testTag)
        .fillMaxWidth()
        .background(if (selected || (wide && hovered)) p.selected else Color.Transparent)
        .bottomRule(sizeToken("rule"), p.rule)
    if (wide && open) row = row.startBar(sizeToken("rule-strong"), p.ink)
    // The clickable reports the pointer's hover through [source] as well.
    row = row
        .focusRing(source, RectangleShape)
        .combinedClickable(
            interactionSource = source, indication = null, role = Role.Button, onLongClick = onLongPress, onClick = onClick,
        )
        // Selected or not only while selecting; otherwise a reader would say "not selected" on every row.
        .semantics { if (selecting) this.selected = selected }
    val box = @Composable {
        CheckBox(selected, onToggle, s.selectItem(name), "$testTag-select", enabled = !locked)
    }
    if (wide) {
        Row(
            row.padding(start = spaceToken("xs"), end = spaceToken("l"), top = spaceToken("s"), bottom = spaceToken("s")),
            horizontalArrangement = Arrangement.spacedBy(spaceToken("m")),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (showBox) box() else Spacer(Modifier.size(sizeToken("target")))
            BasicText(name, Modifier.weight(1f), style = type("name", p.ink))
            BasicText(meta, Modifier.weight(1f).then(metaSemantics), style = type("meta", p.sub))
            if (opens) Icon(LineIcons.chevron, color = p.sub)
        }
    } else {
        Row(
            row.padding(
                start = if (showBox) spaceToken("xs") else spaceToken("gutter"), end = spaceToken("s"),
                top = spaceToken("m"), bottom = spaceToken("m"),
            ),
            horizontalArrangement = Arrangement.spacedBy(spaceToken("xs")),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (showBox) box()
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spaceToken("xs"))) {
                BasicText(name, style = type("name", p.ink))
                if (meta.isNotEmpty()) BasicText(meta, metaSemantics, style = type("meta", p.sub))
            }
            if (opens) Icon(LineIcons.chevron, color = p.sub)
        }
    }
}

/**
 * A row's check box: a `size-target` square around the box drawn at `size-check`, `colour-edge` when empty and
 * filled `colour-ink` when ticked.
 */
@Composable
fun CheckBox(
    checked: Boolean,
    onToggle: () -> Unit,
    contentDescription: String,
    testTag: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val p = LocalPalette.current
    val source = rememberSource()
    Box(
        modifier
            .testTag(testTag)
            .size(sizeToken("target"))
            .focusRing(source, shapeToken("box"))
            .toggleable(
                value = checked, interactionSource = source, indication = null, role = Role.Checkbox, enabled = enabled,
                onValueChange = { onToggle() },
            )
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            if (checked) LineIcons.boxChecked else LineIcons.box,
            size = sizeToken("check"),
            // A box that cannot change here (a tag carried through a sub-tag) is drawn in `colour-sub`.
            color = if (!enabled) p.sub else if (checked) p.ink else p.edge,
        )
    }
}

/** A row's count as shown, in every language: "≈3" for an estimate, "×3" exact. */
internal fun countShown(count: Long, approx: Boolean) = if (approx) "≈$count" else "×$count"
