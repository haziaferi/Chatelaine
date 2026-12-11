package com.hazia.chatelaine.ui.item

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hazia.chatelaine.data.EarlierValue
import com.hazia.chatelaine.ui.components.ActionButton
import com.hazia.chatelaine.ui.components.ButtonKind
import com.hazia.chatelaine.ui.components.FailureBar
import com.hazia.chatelaine.ui.components.Icon
import com.hazia.chatelaine.ui.components.IconButton
import com.hazia.chatelaine.ui.components.LineIcon
import com.hazia.chatelaine.ui.components.LineIcons
import com.hazia.chatelaine.ui.components.SearchField
import com.hazia.chatelaine.ui.components.TagPicker
import com.hazia.chatelaine.ui.components.TagPickerMode
import com.hazia.chatelaine.ui.components.ToggleChip
import com.hazia.chatelaine.ui.components.UndoBar
import com.hazia.chatelaine.ui.components.bottomRule
import com.hazia.chatelaine.ui.components.focusRing
import com.hazia.chatelaine.ui.components.shapeToken
import com.hazia.chatelaine.ui.components.sizeToken
import com.hazia.chatelaine.ui.components.spaceToken
import com.hazia.chatelaine.ui.components.type
import com.hazia.chatelaine.ui.i18n.LocalStrings
import com.hazia.chatelaine.ui.i18n.Strings
import com.hazia.chatelaine.ui.nav.Navigator
import com.hazia.chatelaine.ui.search.notPlaced

import com.hazia.chatelaine.ui.theme.LocalPalette
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

/**
 * The Item page (docs/design/item.md). The phone's layout is a screen of its own, in `androidMain`; Windows' lives in
 * Search's item pane (W1), in `desktopMain`, where this function draws that pane's content on its own. Both draw the
 * record's test tags.
 */
@Composable
expect fun ItemScreen(model: ItemModel, nav: Navigator)

/* What both layouts share: the record's elements whose look and behaviour are the same on both ("same" in its table). */

/**
 * Where the open Item page's model is kept ([com.hazia.chatelaine.ui.AppSession]): one page at a time. [itemPage]
 * gives the open page's model for [itemId], or ends the open one and opens a page for it; [closeItemPage] ends the
 * open page (only that of [itemId], when given), its drafts saved first.
 */
interface ItemPages {
    fun itemPage(itemId: String): ItemModel
    fun closeItemPage(itemId: String? = null)

    /** Closed pages whose changes could not be saved, oldest first: Search names the newest, with "Open". */
    val unsavedItems: StateFlow<List<UnsavedItem>>

    /** Takes an unsaved page up again where items open (the phone's Item screen, Windows' pane). */
    fun openUnsaved(itemId: String)
}

/** A closed Item page whose changes are held, unsaved: its item and the name it showed. */
data class UnsavedItem(val itemId: String, val name: String)

/** How Many's field is this wide (the record: not a token on purpose, sized to a short number). */
val QUANTITY_FIELD_WIDTH = 96.dp

/** The split picker's field is this wide (as [QUANTITY_FIELD_WIDTH]). */
val SPLIT_FIELD_WIDTH = 72.dp

/** What the page's fields report to the layout: which text field has the focus (Windows' keys depend on it). */
internal class FieldFocus {
    var name by mutableStateOf(false)
    var quantity by mutableStateOf(false)
    var notes by mutableStateOf(false)
    val any: Boolean get() = name || quantity || notes
}

/**
 * What sits at the page's foot (the screen's on the phone, the pane's on Windows): the failure bar after a write that
 * failed (Quick add's decision 12 pattern: warning icon, ink edge, read out at once, a new bar for each failure), else
 * the undo bar. [undoTip] is Undo's Windows tooltip.
 */
@Composable
internal fun ItemFootBar(model: ItemModel, state: ItemPageState, modifier: Modifier, undoTip: String? = null) {
    val s = LocalStrings.current
    val undo = state.undo
    when {
        state.failure != null -> key(state.failures) {
            FailureBar(if (state.failure == ItemFailure.Change) s.itemSaveFailed else s.itemActionFailed, modifier)
        }
        undo != null -> UndoBar(undoText(s, undo), { model.save { undo() } }, modifier, undoTip = undoTip)
    }
}

/** A field's label row (`name-label` …): a heading in `meta-strong` `colour-sub`, `size-target` tall, and [trailing]. */
@Composable
internal fun FieldLabel(text: String, testTag: String, trailing: @Composable () -> Unit = {}) {
    Row(
        // The row is the heading (its Earlier values button stays a button of its own).
        Modifier.testTag(testTag).semantics(mergeDescendants = true) { heading() }.fillMaxWidth()
            .heightIn(min = sizeToken("target")),
        horizontalArrangement = Arrangement.spacedBy(spaceToken("s")),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(text, Modifier.weight(1f), style = type("meta-strong", LocalPalette.current.sub))
        trailing()
    }
}

/**
 * A text button: [icon] and [label], no outline. "Earlier values" (`name-earlier`: clock at `size-icon-small`, `meta`,
 * `size-target-min` tall) or, [strong], "Delete item" (`item-delete`: bin, `action`, underlined, `size-target` tall).
 */
@Composable
internal fun TextButton(
    label: String,
    icon: LineIcon,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
    strong: Boolean = false,
) {
    val p = LocalPalette.current
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val shape = shapeToken("control")
    Row(
        modifier
            .testTag(testTag)
            .heightIn(min = sizeToken(if (strong) "target" else "target-min"))
            .clip(shape)
            .focusRing(source, shape)
            .background(if (pressed) p.selected else Color.Transparent)
            .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = spaceToken(if (strong) "m" else "s")),
        horizontalArrangement = Arrangement.spacedBy(spaceToken(if (strong) "s" else "xs")),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, size = sizeToken(if (strong) "icon" else "icon-small"))
        val style = if (strong) type("action", p.ink).copy(textDecoration = TextDecoration.Underline) else type("meta", p.ink)
        BasicText(label, style = style, maxLines = 1)
    }
}

/** − or + (`qty-less`, `split-more` …): a `size-target` square with a `colour-edge` outline; disabled, its icon `colour-sub`. */
@Composable
internal fun StepButton(icon: LineIcon, description: String, onClick: () -> Unit, testTag: String, enabled: Boolean = true) {
    val p = LocalPalette.current
    val shape = shapeToken("control")
    Box(
        Modifier.size(sizeToken("target")).clip(shape).background(p.surface).border(sizeToken("rule"), p.edge, shape),
    ) {
        IconButton(icon, description, onClick, testTag = testTag, enabled = enabled)
    }
}

/**
 * A field like Search's, for a number (How many, the split picker): [width] wide, centred digits, a numeric keyboard
 * whose action key saves ([onDone]). Only digits are taken.
 */
@Composable
internal fun NumberField(
    value: String,
    onValue: (String) -> Unit,
    width: Dp,
    testTag: String,
    label: String,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = LocalPalette.current
    val source = remember { MutableInteractionSource() }
    BasicTextField(
        value = value,
        onValueChange = { t -> onValue(t.filter(Char::isDigit).take(MAX_DIGITS)) },
        modifier = modifier
            // A hardware Enter (Windows) saves as the keyboard's action key does.
            .onPreviewKeyEvent { e ->
                val enter = e.key == Key.Enter || e.key == Key.NumPadEnter
                if (enter && e.type == KeyEventType.KeyDown) onDone()
                enter
            }
            .testTag(testTag)
            .width(width)
            .heightIn(min = sizeToken("target"))
            .focusRing(source, shapeToken("control"))
            .bottomRule(sizeToken("rule-strong"), p.accent)
            .semantics { contentDescription = label },
        singleLine = true,
        textStyle = type("body", p.ink).copy(textAlign = TextAlign.Center),
        cursorBrush = SolidColor(p.ink),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        interactionSource = source,
        decorationBox = { inner ->
            Box(Modifier.heightIn(min = sizeToken("target")).padding(horizontal = spaceToken("xs")), contentAlignment = Alignment.Center) {
                if (value.isEmpty()) BasicText("–", style = type("body", p.sub).copy(textAlign = TextAlign.Center))
                inner()
            }
        },
    )
}

private const val MAX_DIGITS = 9

/**
 * The page's sections, the same on both layouts: Name (with the refused-name message and "Not placed"), How many,
 * Tags and Notes, each under its label with "Earlier values" when it has any. [nameModifier] goes on the Name field
 * (Windows' focus on open); [onKeyName] and [onKeyNotes] let Windows take Enter and Tab; [focus] reports the fields'
 * focus to the layout. Each field saves on its own: Enter (Name, How many), leaving the field, or leaving the page.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ItemSections(
    model: ItemModel,
    state: ItemPageState,
    focus: FieldFocus,
    nameModifier: Modifier = Modifier,
    notesModifier: Modifier = Modifier,
    quantityModifier: Modifier = Modifier,
    tagAddModifier: Modifier = Modifier,
    earlierModifier: (ItemGroup) -> Modifier = { Modifier },
) {
    val item = state.item ?: return
    val p = LocalPalette.current
    val s = LocalStrings.current
    val section = Modifier.fillMaxWidth().padding(start = spaceToken("gutter"), end = spaceToken("gutter"), top = spaceToken("l"))

    @Composable
    fun earlier(group: ItemGroup) {
        if (group in state.hasEarlier) {
            TextButton(
                s.earlierValues, LineIcons.clock, { model.openSheet(ItemSheet.Earlier(group)) },
                testTag = "${earlierPrefix(group)}-earlier", modifier = earlierModifier(group),
            )
        }
    }

    // Name: edited where it is read (decision 9); a blank one is refused (decision 2).
    Column(section) {
        FieldLabel(s.nameLabel, "name-label") { earlier(ItemGroup.NAME) }
        var had by remember { mutableStateOf(false) }
        SearchField(
            state.draftName,
            model::editName,
            nameModifier.onFocusChanged {
                focus.name = it.isFocused
                if (had && !it.isFocused) model.save { commitName() }
                had = it.isFocused
            },
            testTag = "item-name",
            placeholder = "",
            icon = null,
            label = s.nameLabel,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { model.save { commitName() } }),
        )
        if (state.nameRefused) {
            FailureBar(
                s.nameNeeded(item.name),
                Modifier.testTag("name-error").padding(top = spaceToken("s")),
                textTag = "name-error-text",
                iconTag = "name-error-icon",
                inline = true,
            )
        }
        if (notPlaced(item)) {
            Row(
                Modifier.testTag("item-state").padding(top = spaceToken("xs")),
                horizontalArrangement = Arrangement.spacedBy(spaceToken("xs")),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(LineIcons.pin, size = sizeToken("icon-small"), color = p.sub)
                BasicText(s.notPlacedLabel, style = type("meta", p.sub))
            }
        }
    }

    // How many (decision 3, R26).
    Column(section) {
        FieldLabel(s.quantityLabel, "quantity-label") { earlier(ItemGroup.QUANTITY) }
        QuantityRow(model, state, focus, quantityModifier)
    }

    // Tags (decision 5).
    Column(section) {
        FieldLabel(s.tagsLabel, "tags-label")
        state.tags.forEachIndexed { i, tag ->
            val label = state.tagLabels.getOrElse(i) { tag.name }
            Row(
                Modifier.testTag("tag-$i").semantics(mergeDescendants = true) {}.fillMaxWidth().heightIn(min = sizeToken("target"))
                    .bottomRule(sizeToken("rule"), p.rule).padding(start = spaceToken("xs")),
                horizontalArrangement = Arrangement.spacedBy(spaceToken("m")),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(LineIcons.tag)
                BasicText(label, Modifier.weight(1f), style = type("body", p.ink))
                IconButton(
                    LineIcons.x, s.removeTagNamed(label), { model.save { removeTag(tag.id) } },
                    testTag = "tag-$i-remove", tint = p.sub,
                )
            }
        }
        ActionButton(
            s.tagAdd, { model.openSheet(ItemSheet.AddTag) }, testTag = "item-tag-add", kind = ButtonKind.Secondary,
            modifier = tagAddModifier.fillMaxWidth().padding(top = spaceToken("l")), icon = LineIcons.plus, contentStart = true,
        )
    }

    // Notes: Enter makes a new line (decision 1); saved on leaving the field or the page.
    Column(section) {
        FieldLabel(s.notesLabel, "notes-label") { earlier(ItemGroup.NOTES) }
        NotesField(model, state, focus, notesModifier)
    }
}

/** The test tag's stem of [group]'s "Earlier values" button: `name-earlier`, `quantity-earlier`, `notes-earlier`. */
internal fun earlierPrefix(group: ItemGroup) = when (group) {
    ItemGroup.NAME -> "name"
    ItemGroup.NOTES -> "notes"
    ItemGroup.QUANTITY -> "quantity"
}

/**
 * − and + around the number, and About (decision 3). − stops at 0; at 0 or with no number About goes off and is not
 * offered. The number typed is saved on the keyboard's action key (Windows: Enter) or on leaving the field; while
 * typed, a synced count does not replace it.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuantityRow(model: ItemModel, state: ItemPageState, focus: FieldFocus, modifier: Modifier) {
    val item = state.item ?: return
    val s = LocalStrings.current
    var had by remember { mutableStateOf(false) }
    // The draft lives in the model: a synced count does not replace it while typed, and closing the page saves it.
    val count = item.count
    // − and + step from what the field holds now (a typed count, else the stored one).
    val shown = if (state.countEdit.dirty) state.draftCount.toLongOrNull() else count
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(spaceToken("s")),
        verticalArrangement = Arrangement.spacedBy(spaceToken("s")),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        StepButton(
            LineIcons.minus, s.oneLess, { model.save { stepCount(-1) } },
            testTag = "qty-less", enabled = (shown ?: 0) > 0,
        )
        NumberField(
            state.draftCount,
            model::editCount,
            QUANTITY_FIELD_WIDTH,
            testTag = "item-quantity",
            label = s.quantityLabel,
            onDone = { model.save { commitCount() } },
            modifier = modifier.onFocusChanged {
                focus.quantity = it.isFocused
                if (had && !it.isFocused) model.save { commitCount() }
                had = it.isFocused
            },
        )
        StepButton(
            LineIcons.plus, s.oneMore,
            { model.save { stepCount(1) } },
            testTag = "qty-more",
        )
        if (count != null && count > 0) {
            ToggleChip(
                s.about, item.approx,
                { on -> model.save { setAbout(on) } },
                Modifier.padding(start = spaceToken("m")),
                testTag = "qty-about",
                icon = if (item.approx) LineIcons.check else null,
                minHeight = sizeToken("target"),
            )
        }
    }
}

/** Notes (`item-notes`): several lines, three lines high, an underline in `colour-accent`; Enter makes a new line. */
@Composable
private fun NotesField(model: ItemModel, state: ItemPageState, focus: FieldFocus, modifier: Modifier) {
    val p = LocalPalette.current
    val s = LocalStrings.current
    val source = remember { MutableInteractionSource() }
    var had by remember { mutableStateOf(false) }
    val body = type("body", p.ink)
    BasicTextField(
        value = state.draftNotes,
        onValueChange = model::editNotes,
        modifier = modifier
            .testTag("item-notes")
            .fillMaxWidth()
            .heightIn(min = with(androidx.compose.ui.platform.LocalDensity.current) { (body.lineHeight * 3).toDp() } + spaceToken("s") * 2)
            .focusRing(source, shapeToken("control"))
            .bottomRule(sizeToken("rule-strong"), p.accent)
            .semantics { contentDescription = s.notesLabel }
            .onFocusChanged {
                focus.notes = it.isFocused
                if (had && !it.isFocused) model.save { commitNotes() }
                had = it.isFocused
            },
        textStyle = body,
        cursorBrush = SolidColor(p.ink),
        interactionSource = source,
        decorationBox = { inner -> Box(Modifier.padding(horizontal = spaceToken("xs"), vertical = spaceToken("s"))) { inner() } },
    )
}

/**
 * The undo bar's text for [undo]: a tag taken off (`tagRemovedOne`) or a split (`splitDone`).
 */
internal fun undoText(s: Strings, undo: ItemUndo): String = when (undo) {
    is ItemUndo.TagRemoved -> s.tagRemovedOne(undo.label)
    is ItemUndo.Split -> s.splitDone(undo.name, undo.parts)
}

/** The sheet's or panel's title for [sheet]. */
internal fun sheetTitle(s: Strings, sheet: ItemSheet, name: String): String = when (sheet) {
    ItemSheet.Split -> s.splitTitle(name)
    ItemSheet.AddTag -> s.tagAdd
    is ItemSheet.Earlier -> when (sheet.group) {
        ItemGroup.NAME -> s.earlierNames
        ItemGroup.NOTES -> s.earlierNotes
        ItemGroup.QUANTITY -> s.earlierCounts
    }
}

/**
 * What a split does and its confirm (decision 6): a counted item makes its count ("Makes 3 items of 1"); one with no
 * count or an "about" count gets the picker, from 2, starting at the about number. [onDone] after Make N items.
 */
@Composable
internal fun SplitBody(model: ItemModel, state: ItemPageState, onDone: () -> Unit, confirmModifier: Modifier = Modifier) {
    val item = state.item ?: return
    val p = LocalPalette.current
    val s = LocalStrings.current
    val counted = state.splitsIntoCount
    val start = if (counted) (item.count ?: 2L).toInt() else maxOf(2, (item.count ?: 2L).toInt())
    var parts by remember(item.id) { mutableIntStateOf(start) }
    var text by remember(item.id) { mutableStateOf(start.toString()) }
    fun set(n: Int) {
        parts = n.coerceAtLeast(2)
        text = parts.toString()
    }
    BasicText(
        s.splitWhy(item.name),
        Modifier.testTag("split-why").padding(top = spaceToken("xs")),
        style = type("meta", p.sub),
    )
    if (counted) {
        BasicText(
            s.splitMakesCounted(parts),
            Modifier.testTag("split-makes").padding(vertical = spaceToken("s")),
            style = type("body", p.ink),
        )
    } else {
        Row(
            Modifier.padding(vertical = spaceToken("s")),
            horizontalArrangement = Arrangement.spacedBy(spaceToken("m")),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StepButton(LineIcons.minus, s.splitFewer, { set(parts - 1) }, testTag = "split-less", enabled = parts > 2)
            NumberField(
                text,
                {
                    text = it
                    it.toIntOrNull()?.let { n -> if (n >= 2) parts = n }
                },
                SPLIT_FIELD_WIDTH,
                testTag = "split-count",
                label = s.splitCountLabel,
                onDone = { set(parts) },
            )
            StepButton(LineIcons.plus, s.splitMore, { set(parts + 1) }, testTag = "split-more", enabled = parts < MAX_PARTS)
            BasicText(s.splitMakes(parts), Modifier.testTag("split-makes"), style = type("body", p.ink))
        }
    }
    val n = parts
    ActionButton(
        s.splitConfirm(n),
        {
            onDone()
            model.save { split(n) }
        },
        testTag = "split-confirm",
        kind = ButtonKind.Primary,
        modifier = confirmModifier.fillMaxWidth().padding(top = spaceToken("l"), bottom = spaceToken("s")),
    )
}

/** As many parts as a split makes at most from the picker: a set of things, not a stock count. */
private const val MAX_PARTS = 999

/**
 * The values of [group] another device's later edit replaced (decision 4): "Now: …", why they are kept, and each with
 * its date and Restore. After a restore the list is read again; a restore the data layer refuses closes the sheet
 * ([onClose]), as does an empty list.
 */
@Composable
internal fun EarlierBody(model: ItemModel, state: ItemPageState, group: ItemGroup, onClose: () -> Unit) {
    val item = state.item ?: return
    val p = LocalPalette.current
    val s = LocalStrings.current
    var values by remember(group) { mutableStateOf<List<EarlierValue>?>(null) }
    var reads by remember(group) { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(group, reads, state.item) {
        values = try {
            model.earlier(group)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            values
        }
    }
    val now = when (group) {
        ItemGroup.NAME -> item.name
        ItemGroup.NOTES -> item.notes
        ItemGroup.QUANTITY -> countText(s, item.count, item.approx)
    }
    BasicText(s.earlierNow(now), Modifier.testTag("earlier-now").padding(top = spaceToken("xs")), style = type("body", p.ink))
    BasicText(s.earlierWhy, Modifier.testTag("earlier-why").padding(top = spaceToken("xs")), style = type("meta", p.sub))
    values?.forEachIndexed { i, lost ->
        Row(
            Modifier.testTag("earlier-$i").semantics(mergeDescendants = true) {}.fillMaxWidth()
                .bottomRule(sizeToken("rule"), p.rule).padding(vertical = spaceToken("s")),
            horizontalArrangement = Arrangement.spacedBy(spaceToken("s")),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spaceToken("xs"))) {
                BasicText(lostText(s, group, lost), style = type("name", p.ink))
                BasicText(s.valueFrom(shortDate(s, lost.stamp.hlc)), style = type("meta", p.sub))
            }
            ActionButton(
                s.restore,
                {
                    scope.launch {
                        if (model.restore(lost)) reads++ else onClose()
                    }
                },
                testTag = "earlier-$i-restore",
                kind = ButtonKind.Secondary,
            )
        }
    }
    // Nothing left to restore (the last one restored elsewhere): the sheet has nothing to show.
    LaunchedEffect(values) { if (values?.isEmpty() == true) onClose() }
}

/** How a count reads in the earlier values: "3", "About 3", or "–" when not counted. */
internal fun countText(s: Strings, count: Long?, approx: Boolean): String = when {
    count == null -> "–"
    approx -> "${s.about} $count"
    else -> count.toString()
}

private fun lostText(s: Strings, group: ItemGroup, lost: EarlierValue): String = when (group) {
    ItemGroup.NAME -> lost.values["name"] as? String ?: ""
    ItemGroup.NOTES -> lost.values["notes"] as? String ?: ""
    ItemGroup.QUANTITY -> countText(s, lost.values["count"] as? Long, lost.values["approx"] == true)
}

/** [millis] as the app's language writes a day and time short, in this device's time zone ("1 Dec, 18:40"). */
internal fun shortDate(s: Strings, millis: Long): String {
    val t = Instant.fromEpochMilliseconds(millis).toLocalDateTime(TimeZone.currentSystemDefault())
    return s.shortDate(t.day, t.month.ordinal + 1, t.hour, t.minute)
}

/**
 * Search's tag picker for this one item (decision 5): the type-ahead, a pick, or a new tag; [onDone] after either. A
 * name a tag has already offers no new tag, so a name the item carries offers nothing.
 */
@Composable
internal fun TagAddBody(model: ItemModel, onDone: () -> Unit, fieldTestTag: String, focusModifier: Modifier) {
    val picker by model.tagPicker.collectAsState()
    val pickerState = picker?.state?.collectAsState()?.value
    val matches = pickerState?.pickMatches.orEmpty()
    // Kept through a rotation, as the picker's filter is: the field and the list it filters stay in step.
    var text by rememberSaveable { mutableStateOf("") }
    TagPicker(
        mode = TagPickerMode.Add,
        selectedCount = 1,
        // Tags the item has already are not offered again.
        tags = matches.filter { it.items == 0 },
        tagNames = pickerState?.tagNames,
        labels = pickerState?.pickLabels.orEmpty(),
        onPick = { tag ->
            onDone()
            model.save { addTag(tag.id) }
        },
        text = text,
        onText = {
            text = it
            picker?.setPickText(it)
        },
        onNewTag = { name ->
            onDone()
            model.save { addNewTag(name) }
        },
        fieldTestTag = fieldTestTag,
        focusModifier = focusModifier,
    )
}

/**
 * The delete question's content (decisions 7 and W4): its title, what a delete takes, and Keep it (outlined, focused,
 * so Enter keeps) and Delete (filled). [keepFocus] is Keep it's focus; [buttons] lays out the two buttons.
 */
@Composable
internal fun DeleteQuestion(
    name: String,
    model: ItemModel,
    keepFocus: FocusRequester,
    buttonModifier: Modifier,
    buttons: @Composable (keep: @Composable () -> Unit, delete: @Composable () -> Unit) -> Unit,
) {
    val p = LocalPalette.current
    val s = LocalStrings.current
    BasicText(s.deleteTitle(name), Modifier.testTag("delete-title").semantics { heading() }, style = type("title", p.ink))
    BasicText(s.deleteBody, Modifier.testTag("delete-body").padding(top = spaceToken("s")), style = type("body", p.ink))
    LaunchedEffect(Unit) { keepFocus.requestFocus() }
    buttons(
        {
            ActionButton(
                s.keepIt, model::cancelDelete, testTag = "delete-keep", kind = ButtonKind.Secondary,
                modifier = buttonModifier.focusRequester(keepFocus),
            )
        },
        {
            ActionButton(s.delete, { model.save { confirmDelete() } }, testTag = "delete-confirm", kind = ButtonKind.Primary, modifier = buttonModifier)
        },
    )
}
