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
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import com.hazia.chatelaine.ui.search.PlaceLine
import com.hazia.chatelaine.ui.search.matchRanges
import com.hazia.chatelaine.ui.i18n.LocalStrings
import com.hazia.chatelaine.ui.i18n.Strings
import com.hazia.chatelaine.ui.theme.LocalPalette

/**
 * One result (`row-N`, item/open): the item's [name], its [tags] line with its [count] after them ("≈3" when
 * [approx], "×3" exact; read out "about 3", "3"), "–" when [notPlaced] (read out "not placed") and then any [notes] (Quick add's
 * same-name note), and the › that opens it. While [selecting], a check box (`row-N-select`) leads the row; a [selected] row has the
 * `colour-selected` fill. With a [place] (stage 3, search.md S5) the row shows its place line ([placeTag], `result-N-place`): under
 * the tags on the phone, in `colour-ink`, a Place column on Windows; "–" (read out "Not placed") or "Taken out" there, not in the tags line. The search
 * [words] are drawn bold where they match the name, the tags and the place (S4). [wide] is the Windows grid row (Name, Tags, ›), whose box also shows under the pointer and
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
    place: PlaceLine? = null,
    words: List<String> = emptyList(),
    placeTag: String = "$testTag-place",
    keys: Boolean = false,
) {
    val p = LocalPalette.current
    val s = LocalStrings.current
    val source = rememberSource()
    val hovered by source.collectIsHoveredAsState()
    val unplaced = notPlaced && place == null
    val meta = metaLine(tags, count?.let { countShown(it, approx) }, NO_PLACE.takeIf { unplaced }, notes)
    // "≈3" and "–" would be read out as symbols: the line's text for a reader says "about 3", "not placed" (the row
    // merges it after the name, as with any meta line). An empty line, which the Windows grid still lays out, says nothing.
    val spoken = metaLine(tags, count?.let { s.countSpoken(it, approx) }, s.notPlaced.takeIf { unplaced }, notes)
    val metaSemantics = when {
        spoken != meta -> Modifier.clearAndSetSemantics { text = AnnotatedString(spoken) }
        meta.isEmpty() -> Modifier.clearAndSetSemantics { }
        else -> Modifier
    }
    val placeText = place?.let { placeShown(it, s) }
    var placeSemantics = Modifier.testTag(placeTag)
    if (placeText == NO_PLACE) placeSemantics = placeSemantics.clearAndSetSemantics { text = AnnotatedString(s.notPlacedLabel) }
    val nameShown = marked(name, words, FontWeight.Bold)
    // The notes are not searched: what they repeat of a tag's name stays as it is.
    val metaShown = buildAnnotatedString {
        append(marked(meta.removeSuffix(notes.joinToString(" · ")), words, FontWeight.SemiBold))
        append(notes.joinToString(" · "))
    }
    val showBox = selecting || (wide && hovered)
    var row = modifier
        .testTag(testTag)
        .fillMaxWidth()
        .background(if (selected || (wide && hovered)) p.selected else Color.Transparent)
        .bottomRule(sizeToken("rule"), p.rule)
    if (wide && open) row = row.startBar(sizeToken("rule-strong"), p.ink)
    // The clickable reports the pointer's hover through [source] as well.
    row = row
        .focusRing(source, RectangleShape, also = keys)
        .combinedClickable(
            interactionSource = source, indication = null, role = Role.Button,
            // R95: the long press starts selecting, and a screen reader says so.
            onLongClickLabel = onLongPress?.let { s.selectItem(name) }, onLongClick = onLongPress, onClick = onClick,
        )
        // Selected or not only while selecting; otherwise a reader would say "not selected" on every row.
        .semantics {
            if (selecting) this.selected = selected
            // Its tick cannot be changed here, and a tap does nothing.
            if (locked) disabled()
        }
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
            BasicText(nameShown, Modifier.weight(1f), style = type("name", p.ink))
            BasicText(metaShown, Modifier.weight(1f).then(metaSemantics), style = type("meta", p.sub))
            if (placeText != null) {
                BasicText(marked(placeText, words, FontWeight.SemiBold), Modifier.weight(1f).then(placeSemantics), style = type("meta", p.sub))
            }
            // A row that opens nothing keeps the ›'s room: its columns stand under their heads.
            if (opens) Icon(LineIcons.chevron, color = p.sub) else Spacer(Modifier.size(sizeToken("icon")))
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
                BasicText(nameShown, style = type("name", p.ink))
                if (meta.isNotEmpty()) BasicText(metaShown, metaSemantics, style = type("meta", p.sub))
                if (placeText != null) {
                    BasicText(marked(placeText, words, FontWeight.SemiBold), placeSemantics, style = type("meta", p.ink))
                }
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
        CheckIcon(checked, enabled)
    }
}

/** The box alone, in the same square: [CheckRow]'s, where the row is the control. */
@Composable
internal fun CheckMark(checked: Boolean) =
    Box(Modifier.size(sizeToken("target")), contentAlignment = Alignment.Center) { CheckIcon(checked, enabled = true) }

/** Drawn at `size-check`; one that cannot change here (a tag carried through a sub-tag) in `colour-sub`. */
@Composable
private fun CheckIcon(checked: Boolean, enabled: Boolean) {
    val p = LocalPalette.current
    Icon(
        if (checked) LineIcons.boxChecked else LineIcons.box,
        size = sizeToken("check"),
        color = if (!enabled) p.sub else if (checked) p.ink else p.edge,
    )
}

/** A row's count as shown, in every language: "≈3" for an estimate, "×3" exact. */
internal fun countShown(count: Long, approx: Boolean) = if (approx) "≈$count" else "×$count"

/** The line under a row's name: its tags, its count, [noPlace] for an item with no place, its notes. */
internal fun metaLine(tags: List<String>, count: String?, noPlace: String?, notes: List<String>) =
    (tags + listOfNotNull(count, noPlace) + notes).joinToString(" · ")

/** A row's place as shown: its path, "Taken out", or [NO_PLACE]. */
internal fun placeShown(place: PlaceLine, s: Strings) = when {
    place.away -> s.takenOut
    place.parts.isEmpty() -> NO_PLACE
    else -> place.parts.joinToString(PLACE_PATH_SEPARATOR)
}

/** The place of an item that has none, on a list's row, in every language; read out in words. */
internal const val NO_PLACE = "–"

/** Between the parts of a place path on a row: "Bathroom › Cabinet under the sink". */
const val PLACE_PATH_SEPARATOR = " › "

/** [text] with the parts the search [words] match set in [weight] (search.md S4). */
internal fun marked(text: String, words: List<String>, weight: FontWeight): AnnotatedString {
    val ranges = matchRanges(text, words)
    if (ranges.isEmpty()) return AnnotatedString(text)
    return buildAnnotatedString {
        var at = 0
        for (r in ranges) {
            append(text.substring(at, r.first))
            withStyle(SpanStyle(fontWeight = weight)) { append(text.substring(r.first, r.last + 1)) }
            at = r.last + 1
        }
        append(text.substring(at))
    }
}
