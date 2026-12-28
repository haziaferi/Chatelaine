package com.hazia.chatelaine.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import com.hazia.chatelaine.data.Tag
import com.hazia.chatelaine.data.TagCount
import com.hazia.chatelaine.data.sameItemName
import com.hazia.chatelaine.ui.i18n.LocalStrings
import com.hazia.chatelaine.ui.theme.LocalPalette

enum class TagPickerMode {
    /** A field, the matching tags (`pick-N`) and "Add «text» as a new tag" (`pick-new`). */
    Add,

    /** The selected items' tags (`remove-N`). */
    Remove,
}

/**
 * The body of the "Add tag" and "Remove tag" sheet (phone) or panel (Windows). [tags] are the matching tags in [Add]
 * mode and the selected items' `tagCounts` in [Remove] mode, each with how many of the [selectedCount] selected items
 * carry it ("on 1 of 2"; nothing when none does). The new tag is a top-level one, and a name is refused only among
 * siblings, so "Add as a new tag" shows while [text] is not blank and no top-level tag has that name, listed or among
 * [tagNames] (the top-level names: the list follows the typing late, and the Item page leaves out the item's own
 * tags), names compared as Search compares them, case and outer spaces ignored; a sub-tag of that name is listed with
 * its path, beside the offer. While [tagNames] is null (not read yet), no new tag is offered. A row shows its tag's
 * path from [labels] by tag id ("sewing › buttons", as Search's rows write a sub-tag), else its name.
 * [fieldTestTag] is `sheet-field` on the phone, `pop-field` on Windows; [focusModifier] goes on what takes the focus
 * when the picker opens: the field in [Add] mode, the first tag in [Remove] mode.
 */
@Composable
fun TagPicker(
    mode: TagPickerMode,
    selectedCount: Int,
    tags: List<TagCount>,
    onPick: (Tag) -> Unit,
    modifier: Modifier = Modifier,
    text: String = "",
    onText: (String) -> Unit = {},
    onNewTag: (String) -> Unit = {},
    fieldTestTag: String = "sheet-field",
    focusModifier: Modifier = Modifier,
    tagNames: List<String>? = emptyList(),
    labels: Map<String, String> = emptyMap(),
) {
    val s = LocalStrings.current
    Column(modifier.fillMaxWidth()) {
        when (mode) {
            TagPickerMode.Add -> {
                SearchField(text, onText, focusModifier, testTag = fieldTestTag, placeholder = "", icon = LineIcons.tag, label = s.tagName)
                if (tags.isNotEmpty()) PickerHeading(s.tagsHeading)
                tags.forEachIndexed { i, c ->
                    PickRow(
                        LineIcons.tag, labels[c.tag.id] ?: c.tag.name, { onPick(c.tag) }, testTag = "pick-$i",
                        count = if (c.items > 0) s.onCount(c.items, selectedCount) else null,
                    )
                }
                val name = text.trim()
                val known = tagNames == null || tagNames.any { sameItemName(it, name) } ||
                    tags.any { it.tag.parentId == null && sameItemName(it.tag.name, name) }
                if (name.isNotEmpty() && !known) {
                    PickRow(LineIcons.plus, s.addAsNewTag(name), { onNewTag(name) }, testTag = "pick-new")
                }
            }
            TagPickerMode.Remove -> {
                PickerHeading(s.tagsOnSelected)
                tags.forEachIndexed { i, c ->
                    PickRow(
                        LineIcons.tag, labels[c.tag.id] ?: c.tag.name, { onPick(c.tag) }, testTag = "remove-$i",
                        modifier = if (i == 0) focusModifier else Modifier,
                        count = s.onCount(c.items, selectedCount),
                    )
                }
            }
        }
    }
}

/** A list heading in a picker or the type-ahead ("Tags", "Items"): `meta-strong` in `colour-sub`. */
@Composable
fun PickerHeading(text: String, modifier: Modifier = Modifier) {
    BasicText(
        text,
        modifier.padding(top = spaceToken("l"), bottom = spaceToken("xs")).semantics { heading() },
        style = type("meta-strong", LocalPalette.current.sub),
    )
}

/**
 * A tappable row in a picker or the type-ahead (`pick-N`, `remove-N`, `suggest-tag-N`): [icon], [label] in `body`, and
 * an optional [count] in `meta`, `size-target` tall over a `colour-rule` rule; pressed: `colour-selected`. Not
 * [enabled] (Tags' move picker: "now", "has a “sewing”"), it is shown, not offered: its icon and label in `colour-sub`.
 * [picked], in a list where a row is picked before the button acts: lit in `colour-selected` with a check at its end
 * (`-check`), and read as selected or not; null elsewhere. A link's picker has rows without an icon, a second line
 * ([sub], `-sub`, which a screen reader reads as [subSpoken]) and the [words] searched for in bold. In a tree a screen
 * reader says [spoken], the path the indent shows ([treePaths]). [count] goes under the label where it would leave the
 * label too little room.
 */
@Composable
fun PickRow(
    icon: LineIcon?,
    label: String,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
    count: String? = null,
    enabled: Boolean = true,
    picked: Boolean? = null,
    sub: String? = null,
    subSpoken: String? = sub,
    words: List<String> = emptyList(),
    spoken: String = label,
) {
    val p = LocalPalette.current
    val source = rememberSource()
    val pressed by source.collectIsPressedAsState()
    Row(
        modifier
            .testTag(testTag)
            .fillMaxWidth()
            .heightIn(min = sizeToken("target"))
            .background(if (picked == true || (pressed && enabled)) p.selected else Color.Transparent)
            .bottomRule(sizeToken("rule"), p.rule)
            .focusRing(source, RectangleShape)
            .clickable(interactionSource = source, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { if (picked != null && enabled) selected = picked }
            .padding(horizontal = spaceToken("xs")),
        horizontalArrangement = Arrangement.spacedBy(spaceToken("m")),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Icon(icon, color = if (enabled) p.ink else p.sub)
        WithEnd(pickEnds(count, picked == true, testTag), Modifier.weight(1f), under = if (count == null) Alignment.End else Alignment.Start) {
            Column {
                BasicText(
                    marked(label, words, FontWeight.Bold),
                    if (spoken == label) Modifier else Modifier.clearAndSetSemantics { text = AnnotatedString(spoken) },
                    style = type("body", if (enabled) p.ink else p.sub),
                )
                if (!sub.isNullOrEmpty()) BasicText(sub, Modifier.testTag("$testTag-sub").clearAndSetSemantics { text = AnnotatedString(subSpoken.orEmpty()) }, style = type("meta", p.sub))
            }
        }
    }
}

/** What a picker's row ends with: its [count] or reason, and the check (`-check`) of the one picked; null for neither. */
internal fun pickEnds(count: String?, picked: Boolean, testTag: String): (@Composable () -> Unit)? = if (count == null && !picked) null else {
    {
        Row(horizontalArrangement = Arrangement.spacedBy(spaceToken("m")), verticalAlignment = Alignment.CenterVertically) {
            if (count != null) BasicText(count, Modifier.weight(1f, fill = false), style = type("meta", LocalPalette.current.sub))
            if (picked) Icon(LineIcons.check, Modifier.testTag("$testTag-check"))
        }
    }
}
