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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalViewConfiguration
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.text.input.ImeAction
import com.hazia.chatelaine.data.Tag
import com.hazia.chatelaine.data.TagCount
import com.hazia.chatelaine.data.sameItemName
import com.hazia.chatelaine.ui.i18n.LocalStrings
import com.hazia.chatelaine.ui.selection.tagNamed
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
 * [allTags] (the list follows the typing late, and the Item page leaves out the tags [on] the item), names compared as
 * Search compares them, case and outer spaces ignored; a sub-tag of that name is listed with
 * its path, beside the offer. While [allTags] is null (not read yet), no new tag is offered. Enter (Done on the phone)
 * puts on the tag of the name typed, or makes it when no tag has it ([tagEntered]). A row shows its tag's
 * path from [labels] by tag id ("sewing › buttons", as Search's rows write a sub-tag), else its name.
 * [fieldTestTag] is `sheet-field` on the phone, `pop-field` on Windows; [focusModifier] goes on what takes the focus
 * when the picker opens: the field in [Add] mode, the first tag in [Remove] mode. One that [staysOpen] is given an empty
 * [text] by its caller for each tag taken; any other keeps the name, for Enter to try again if it was not saved. The second press of a double one on a
 * row picks nothing and is only told ([onSpent]).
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
    staysOpen: Boolean = false,
    onSpent: () -> Unit = {},
    fieldTestTag: String = "sheet-field",
    focusModifier: Modifier = Modifier,
    allTags: List<Tag>? = emptyList(),
    on: Set<String> = emptySet(),
    labels: Map<String, String> = emptyMap(),
) {
    val s = LocalStrings.current
    Column(modifier.fillMaxWidth()) {
        when (mode) {
            TagPickerMode.Add -> {
                // What the field holds now: Enter can come before what was typed last is drawn.
                var typed by remember(text) { mutableStateOf(text) }
                val once = rememberSinglePress(onSpent)
                SearchField(
                    text,
                    {
                        typed = it
                        onText(it)
                    },
                    focusModifier, testTag = fieldTestTag, placeholder = "", icon = LineIcons.tag, label = s.tagName,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = {
                        val entered = tagEntered(allTags, on, typed)
                        // Taken: Enter pressed again is not for this name.
                        if (entered != null && staysOpen) typed = ""
                        when (entered) {
                            is TagEntered.Known -> onPick(entered.tag)
                            is TagEntered.New -> onNewTag(entered.name)
                            // Nothing to put on: the phone's keyboard goes, and the list shows.
                            null -> defaultKeyboardAction(ImeAction.Done)
                        }
                    }),
                )
                if (tags.isNotEmpty()) PickerHeading(s.tagsHeading)
                tags.forEachIndexed { i, c ->
                    // Each tag's own row: a tag that leaves the list does not hand its row, a screen reader's focus on it, to the next.
                    key(c.tag.id) {
                        PickRow(
                            LineIcons.tag, labels[c.tag.id] ?: c.tag.name, { once { onPick(c.tag) } }, testTag = "pick-$i",
                            count = if (c.items > 0) s.onCount(c.items, selectedCount) else null,
                        )
                    }
                }
                val name = text.trim()
                val known = allTags == null || tagNamed(allTags, name) != null ||
                    tags.any { it.tag.parentId == null && sameItemName(it.tag.name, name) }
                if (name.isNotEmpty() && !known) {
                    PickRow(LineIcons.plus, s.addAsNewTag(name), { once { onNewTag(name) } }, testTag = "pick-new")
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

/**
 * Runs what a row does, but not for the second press of a double one: the list has changed by then, and another row is
 * where the first one was. That one is [spent].
 */
@Composable
private fun rememberSinglePress(spent: () -> Unit): (() -> Unit) -> Unit {
    val scope = rememberCoroutineScope()
    val pause = LocalViewConfiguration.current.doubleTapTimeoutMillis
    var resting by remember { mutableStateOf(false) }
    return { act ->
        if (resting) {
            spent()
        } else {
            resting = true
            scope.launch {
                delay(pause)
                resting = false
            }
            act()
        }
    }
}

/** What Enter in Add tag does with the name typed. */
internal sealed interface TagEntered {
    /** The tag of that name goes on. */
    data class Known(val tag: Tag) : TagEntered

    /** No tag has the name: it is made. */
    data class New(val name: String) : TagEntered
}

/**
 * What Enter does with [text] (search.md decision 10): the tag among [all] of exactly that name, as names are compared
 * everywhere, a top-level one before a sub-tag; or a new tag when none has it. Null for nothing to do: no name, the tags
 * not read yet, the tag [on] already, or several sub-tags of that name, which the list tells apart by their paths.
 */
internal fun tagEntered(all: List<Tag>?, on: Set<String>, text: String): TagEntered? {
    val name = text.trim()
    if (all == null || name.isEmpty()) return null
    val named = all.filter { sameItemName(it.name, name) }
    if (named.isEmpty()) return TagEntered.New(name)
    return (tagNamed(named, name) ?: named.singleOrNull())?.takeIf { it.id !in on }?.let { TagEntered.Known(it) }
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
