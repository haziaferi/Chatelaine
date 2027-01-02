package com.hazia.chatelaine.ui.fields

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.hazia.chatelaine.data.FieldType
import com.hazia.chatelaine.data.TagCount
import com.hazia.chatelaine.ui.ReadWhileShown
import com.hazia.chatelaine.ui.components.ActionButton
import com.hazia.chatelaine.ui.components.ButtonKind
import com.hazia.chatelaine.ui.components.CheckRow
import com.hazia.chatelaine.ui.components.FailureBar
import com.hazia.chatelaine.ui.components.Icon
import com.hazia.chatelaine.ui.components.IconButton
import com.hazia.chatelaine.ui.components.LineIcons
import com.hazia.chatelaine.ui.components.PickRow
import com.hazia.chatelaine.ui.components.QuestionDialog
import com.hazia.chatelaine.ui.components.SearchField
import com.hazia.chatelaine.ui.components.TagChip
import com.hazia.chatelaine.ui.components.TagPicker
import com.hazia.chatelaine.ui.components.TagPickerMode
import com.hazia.chatelaine.ui.components.ToggleChip
import com.hazia.chatelaine.ui.components.WithEnd
import com.hazia.chatelaine.ui.components.bottomRule
import com.hazia.chatelaine.ui.components.focusRing
import com.hazia.chatelaine.ui.components.openRow
import com.hazia.chatelaine.ui.components.rememberSource
import com.hazia.chatelaine.ui.components.sizeToken
import com.hazia.chatelaine.ui.components.spaceToken
import com.hazia.chatelaine.ui.components.type
import com.hazia.chatelaine.ui.i18n.LocalStrings
import com.hazia.chatelaine.ui.i18n.Strings
import com.hazia.chatelaine.ui.item.FieldLabel
import com.hazia.chatelaine.ui.nav.Navigator
import com.hazia.chatelaine.ui.nav.Route
import com.hazia.chatelaine.ui.tags.GroupHeading
import com.hazia.chatelaine.ui.theme.LocalPalette

/**
 * The Fields screen (docs/design/fields.md): the phone's list, with a field's page and the new field's sheet, in
 * `androidMain`; Windows' list with the open or new field in a pane beside it (decision 9) in `desktopMain`.
 * [openOwner] opens an item (or a place, its second argument true) a field was added to.
 */
@Composable
fun FieldsScreen(model: FieldsModel, nav: Navigator, openOwner: (String, Boolean) -> Unit) {
    ReadWhileShown(model.reads)
    FieldsLayout(model, nav, openOwner)
    // Left (its route off the stack, not a rotation): nothing stays open, so the next visit starts at the list and a
    // new field begun from an item's page can't send a later one back there.
    DisposableEffect(model) { onDispose { if (Route.Fields !in nav.stack.value) model.left() } }
}

@Composable
internal expect fun FieldsLayout(model: FieldsModel, nav: Navigator, openOwner: (String, Boolean) -> Unit)

/** The type's name as the screen writes it ("Choice list"). */
internal fun typeName(s: Strings, type: FieldType) = s.fieldTypes[type.ordinal]

/** A row's second line (decision 2): "Choice list · on the tag clothes and 2 items", or "Date · Hidden". */
internal fun fieldRowMeta(s: Strings, row: FieldRow): String =
    if (row.def.hidden) s.fieldHidden(typeName(s, row.def.type))
    else s.fieldWhere(typeName(s, row.def.type), row.tags, row.items, row.places)

/**
 * A field's row (`field-row-N`, fields/open): its name and what it is and where it goes, and the ›, at least
 * `size-target` tall over a `colour-rule` rule. [open] (Windows) marks the row of the field in the pane.
 */
@Composable
internal fun FieldListRow(row: FieldRow, index: Int, onClick: () -> Unit, open: Boolean = false) {
    val p = LocalPalette.current
    val s = LocalStrings.current
    val source = rememberSource()
    val pressed by source.collectIsPressedAsState()
    val m = Modifier
        .testTag("field-row-$index")
        .fillMaxWidth()
        .heightIn(min = sizeToken("target"))
        .background(if (pressed) p.selected else Color.Transparent)
        .bottomRule(sizeToken("rule"), p.rule)
        .openRow(open)
    Row(
        m.focusRing(source, RectangleShape)
            .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick)
            .semantics { if (open) selected = true }
            .padding(start = spaceToken("gutter"), end = spaceToken("s"), top = spaceToken("s"), bottom = spaceToken("s")),
        horizontalArrangement = Arrangement.spacedBy(spaceToken("m")),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            BasicText(fieldName(row.def, LocalStrings.current), style = type("name", p.ink))
            BasicText(fieldRowMeta(s, row), Modifier.testTag("field-row-$index-meta"), style = type("meta", p.sub))
        }
        Icon(LineIcons.chevron, color = p.sub)
    }
}

/** The list (decision 2): "Your fields", then "Inventory"; a section with nothing in it is left out. Rows count on. */
@Composable
internal fun FieldsList(state: FieldsState, onOpen: (String) -> Unit, openId: String? = null) {
    val s = LocalStrings.current
    var n = 0
    if (state.yours.isNotEmpty()) {
        GroupHeading(s.fieldsYours, "fields-yours-heading")
        byFieldName(state.yours, s) { it.def }.forEach { val i = n++; FieldListRow(it, i, { onOpen(it.def.id) }, it.def.id == openId) }
    }
    if (state.inventory.isNotEmpty()) {
        GroupHeading(s.fieldsInventory, "fields-inventory-heading")
        byFieldName(state.inventory, s) { it.def }.forEach { val i = n++; FieldListRow(it, i, { onOpen(it.def.id) }, it.def.id == openId) }
    }
}

/** A section's caption on the form and the page ("Type", "Where it goes"): `meta-strong` in `colour-sub`. */
@Composable
private fun Caption(text: String, testTag: String) {
    val p = LocalPalette.current
    BasicText(
        text,
        Modifier.testTag(testTag).padding(top = spaceToken("l"), bottom = spaceToken("xs")).semantics { heading() },
        style = type("meta-strong", p.sub),
    )
}

/** A line in `meta` `colour-sub` ("Not on any tag yet."). */
@Composable
private fun Note(text: String, testTag: String, modifier: Modifier = Modifier) {
    BasicText(text, modifier.testTag(testTag).padding(vertical = spaceToken("xs")), style = type("meta", LocalPalette.current.sub))
}

/** The line under a name another field has already, as Tags' refused name: its icon, read out at once. */
@Composable
private fun NameTaken(name: String) = FailureBar(
    LocalStrings.current.fieldNameTaken(name), Modifier.testTag("field-name-taken").padding(top = spaceToken("s")),
    textTag = "field-name-taken-text", iconTag = "field-name-taken-icon", inline = true,
)

/** One of two picks (`field-date-0`, `-1`): a pick row, the picked one with its check. */
@Composable
private fun OptionRow(label: String, picked: Boolean, onPick: () -> Unit, testTag: String) {
    val p = LocalPalette.current
    val source = rememberSource()
    Row(
        Modifier.testTag(testTag).fillMaxWidth().heightIn(min = sizeToken("target"))
            .bottomRule(sizeToken("rule"), p.rule)
            .focusRing(source, RectangleShape)
            .selectable(picked, source, indication = null, role = Role.RadioButton, onClick = onPick)
            .padding(horizontal = spaceToken("xs")),
        horizontalArrangement = Arrangement.spacedBy(spaceToken("s")),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(label, Modifier.testTag("$testTag-label").weight(1f), style = type("body", p.ink))
        if (picked) Icon(LineIcons.check)
    }
}

/** A number's unit (R44): "none" and the units as chips, wrapping; the picked one pressed. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UnitChips(unit: String?, onPick: (String?) -> Unit) {
    val s = LocalStrings.current
    Caption(s.unitLabel, "field-unit-label")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(spaceToken("xs")), verticalArrangement = Arrangement.spacedBy(spaceToken("xs"))) {
        (listOf<String?>(null) + FIELD_UNITS).forEachIndexed { i, u ->
            ToggleChip(
                u?.let { s.unitName(it, one = false) } ?: s.unitNone, unit == u, { onPick(u) }, testTag = "field-unit-$i", icon = null,
                minHeight = sizeToken("target"),
            )
        }
    }
}

/** A date's form (decision 3): Full date, Month and year. */
@Composable
private fun DateForm(monthYear: Boolean, onPick: (Boolean) -> Unit) {
    val s = LocalStrings.current
    Caption(s.shownAs, "field-date-label")
    OptionRow(s.fullDate, !monthYear, { onPick(false) }, "field-date-0")
    OptionRow(s.monthYear, monthYear, { onPick(true) }, "field-date-1")
}

/** "Where it goes" (decisions 3, 5): the tags as chips with ✕, or "Not on any tag yet.", and "+ Add tag". */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WhereItGoes(tags: List<String>, onRemove: (Int) -> Unit, onAdd: () -> Unit) {
    val s = LocalStrings.current
    Caption(s.whereItGoes, "field-tags")
    if (tags.isEmpty()) {
        Note(s.notOnTagYet, "field-tags-none")
    } else {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(spaceToken("xs")), verticalArrangement = Arrangement.spacedBy(spaceToken("xs"))) {
            tags.forEachIndexed { i, name ->
                TagChip(name, { onRemove(i) }, testTag = "field-tag-$i", removeLabel = s.takeOffTag(name))
            }
        }
    }
    ActionButton(
        s.tagAdd, onAdd, testTag = "field-tag-add", kind = ButtonKind.Secondary, icon = LineIcons.plus,
        modifier = Modifier.padding(top = spaceToken("s")),
    )
}

/**
 * The new field's sheet (phone) or pane (Windows), decision 3: "On Bleach" when opened from a page; Name; Type, seven
 * rows folding into "Type · Choice list" with Change once one is picked; the type's settings; Where it goes; and Add
 * field, which does nothing while the name is empty or no type is picked. A name another field has is said under it.
 * [onAdded] hears the new field's id, if the form is still open then. With [failureHere] a failure is said over Add
 * field: on the phone, whose sheet covers the screen's foot ([FieldsFoot]).
 */
@Composable
internal fun NewFieldBody(
    model: FieldsModel, state: FieldsState, draft: FieldDraft, focus: FocusRequester, failureHere: Boolean, onAdded: (String) -> Unit,
) {
    val p = LocalPalette.current
    val s = LocalStrings.current
    LaunchedEffect(Unit) { focus.requestFocus() }
    // The type rows and Change take each other's place: the focus goes from the one to the other.
    val change = remember { FocusRequester() }
    val firstType = remember { FocusRequester() }
    var hadType by remember { mutableStateOf(draft.type != null) }
    LaunchedEffect(draft.type != null) {
        if (hadType != (draft.type != null)) (if (draft.type != null) change else firstType).requestFocus()
        hadType = draft.type != null
    }
    val ready = draft.name.isNotBlank() && draft.type != null
    val add: () -> Unit = {
        // The form as it is now: closed before the save has begun, its field is added all the same.
        val asked = model.state.value.draft
        if (ready) model.launch { addField(asked)?.let(onAdded) }
    }
    draft.on?.let { BasicText(s.onItem(it.name), Modifier.testTag("field-on-item").padding(bottom = spaceToken("s")), style = type("meta", p.sub)) }
    FieldLabel(s.fieldNameLabel, "field-name-label")
    SearchField(
        draft.name, model::setDraftName, Modifier.focusRequester(focus), testTag = "field-name", placeholder = "", icon = null,
        label = s.fieldNameLabel,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
    )
    draft.nameTaken?.let {
        if (!state.tagPicking) SideEffect { model.nameTakenShown() }
        NameTaken(it)
    }
    val picked = draft.type
    if (picked == null) {
        Caption(s.fieldTypeLabel, "field-type-label")
        FieldType.entries.forEachIndexed { i, t ->
            PickRow(
                LineIcons.kind, typeName(s, t), { model.pickType(t) }, testTag = "field-type-$i",
                if (i == 0) Modifier.focusRequester(firstType) else Modifier,
            )
        }
    } else {
        WithEnd(
            { ActionButton(s.change, { model.pickType(null) }, testTag = "field-type-change", kind = ButtonKind.Secondary, modifier = Modifier.focusRequester(change)) },
            Modifier.fillMaxWidth().heightIn(min = sizeToken("target")).padding(top = spaceToken("s")),
            space = 0.dp,
        ) {
            BasicText(s.fieldTypeFolded(typeName(s, picked)), Modifier.testTag("field-type"), style = type("body", p.ink))
        }
        when (picked) {
            FieldType.CHOICE -> {
                Caption(s.choicesLabel, "field-choices-label")
                draft.choices.forEachIndexed { i, c ->
                    Row(Modifier.testTag("field-choice-$i-row").fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        SearchField(
                            c, { model.setDraftChoice(i, it) }, Modifier.weight(1f), testTag = "field-choice-$i", placeholder = "",
                            icon = null, label = s.choiceName(i + 1),
                        )
                        IconButton(
                            LineIcons.x, s.removeTagNamed(c.ifBlank { s.choiceName(i + 1) }), { model.removeDraftChoice(i) },
                            testTag = "field-choice-$i-remove", tint = p.sub,
                        )
                    }
                }
                ActionButton(
                    s.addChoice, model::addDraftChoice, testTag = "field-choice-add", kind = ButtonKind.Secondary, icon = LineIcons.plus,
                    modifier = Modifier.padding(top = spaceToken("xs")),
                )
                CheckRow(s.severalPicks, draft.multi, { model.setDraftMulti(!draft.multi) }, "field-multi")
            }
            FieldType.NUMBER -> UnitChips(draft.unit, model::setDraftUnit)
            FieldType.DATE -> DateForm(draft.monthYear, model::setDraftMonthYear)
            FieldType.LINK -> CheckRow(s.severalPicks, draft.multi, { model.setDraftMulti(!draft.multi) }, "field-multi")
            else -> {}
        }
    }
    if (draft.on == null) {
        WhereItGoes(draft.tags.map { it.name }, { model.takeOffDraftTag(draft.tags[it].id) }, model::openTagPicker)
    }
    // Its own failure, not one of the screen's from before it was opened.
    if (failureHere && state.failed && draft.failure > 0) {
        // Not seen behind the tag picker's sheet.
        if (!state.tagPicking) SideEffect { model.formFailureShown(draft) }
        key(draft.failure) {
            FailureBar(
                s.itemActionFailed, Modifier.padding(top = spaceToken("s")),
                textTag = "field-new-failed-text", iconTag = "field-new-failed-icon", inline = true,
            )
        }
    }
    ActionButton(
        s.addField, add, testTag = "field-add-confirm", kind = ButtonKind.Primary, enabled = ready,
        modifier = Modifier.fillMaxWidth().padding(top = spaceToken("l"), bottom = spaceToken("s")),
    )
}

/**
 * A field's page (decisions 5 and 6): Name; the type, which can't be changed; Where it goes, its tags and the single
 * items and places it was added to (each opens); the type's settings; for a preset "Shown" and why it is kept, else
 * Delete field… at the end when [deleteHere] (the phone; Windows has it in the pane's header). [onTextFocus] hears a
 * text field of the page take or lose the focus, not a new one that begins without it. [choiceFocus] gives it to the box
 * of a new choice.
 */
@Composable
internal fun FieldPageBody(
    model: FieldsModel,
    page: FieldPage,
    openOwner: (String, Boolean) -> Unit,
    deleteHere: Boolean,
    choiceFocus: FocusRequester = remember { FocusRequester() },
    onTextFocus: (Boolean) -> Unit = {},
) {
    val p = LocalPalette.current
    val s = LocalStrings.current
    val def = page.def
    FieldLabel(s.fieldNameLabel, "field-name-label")
    var focused by remember { mutableStateOf(false) }
    SearchField(
        page.name, model::setName,
        Modifier.onFocusChanged {
            // Leaving the field saves what it holds, as Enter does.
            if (focused && !it.isFocused) model.launch { commitName() }
            if (focused != it.isFocused) onTextFocus(it.isFocused)
            focused = it.isFocused
        },
        testTag = "field-name", placeholder = "", icon = null, label = s.fieldNameLabel,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { model.launch { commitName() } }),
    )
    page.nameTaken?.let { NameTaken(it) }
    BasicText(
        s.fieldTypeFixed(typeName(s, def.type)), Modifier.testTag("field-type").padding(top = spaceToken("s")),
        style = type("meta", p.sub),
    )

    if (page.preset) {
        // Decision 6: on a date preset "Shown" sits right under the date's "Shown as".
        if (def.type == FieldType.DATE) DateForm(def.monthYear) { model.launch { setMonthYear(it) } }
        Caption(s.shownHeading, "field-shown-label")
        CheckRow(s.hideField, def.hidden, { model.launch { setHidden(!def.hidden) } }, "field-hide")
        Note(s.hideFieldWhy, "field-hide-why")
    }

    if (!page.preset) WhereItGoes(page.tags.map { it.name }, { model.launch { takeOffTag(page.tags[it].id) } }, model::openTagPicker)
    else Caption(s.whereItGoes, "field-tags")
    val singles = page.singles
    if (page.preset) Note(s.presetOnSingleItems(singles.count { !it.isPlace }, singles.count { it.isPlace }), "field-single")
    else if (singles.isNotEmpty()) Note(s.addedFromItemPage, "field-single", Modifier.padding(top = spaceToken("s")))
    singles.forEachIndexed { i, o -> OwnerRow(o, i) { openOwner(o.id, o.isPlace) } }

    when (def.type) {
        FieldType.CHOICE -> {
            Caption(s.choicesLabel, "field-choices-label")
            page.choices.forEachIndexed { i, c ->
                // By its choice: one that goes or comes by sync above it does not take the cursor.
                key(c.id) { ChoiceEditRow(model, c, page.choiceDrafts[c.id], i, removable = !page.fixedChoices, onTextFocus) }
            }
            if (!page.fixedChoices) NewChoice(model, page.newChoice, choiceFocus, onTextFocus)
            CheckRow(s.severalPicks, def.multi, { model.launch { setMulti(!def.multi) } }, "field-multi")
        }
        // A preset's unit is part of what it means ("months after opening", R45): shown, not changed.
        FieldType.NUMBER -> if (page.preset) {
            Caption(s.unitLabel, "field-unit-label")
            Note(def.unit?.let { s.unitName(it, one = false) } ?: s.unitNone, "field-unit-fixed")
        } else {
            UnitChips(def.unit) { model.launch { setUnit(it) } }
        }
        FieldType.DATE -> if (!page.preset) DateForm(def.monthYear) { model.launch { setMonthYear(it) } }
        FieldType.LINK -> CheckRow(s.severalPicks, def.multi, { model.launch { setMulti(!def.multi) } }, "field-multi")
        else -> {}
    }

    if (page.preset) {
        Note(s.presetKept, "field-keep-why", Modifier.padding(top = spaceToken("l")))
    } else if (deleteHere) {
        ActionButton(
            s.deleteFieldAction, model::askDelete, testTag = "field-delete", kind = ButtonKind.Secondary, icon = LineIcons.bin,
            modifier = Modifier.fillMaxWidth().padding(top = spaceToken("l"), bottom = spaceToken("s")),
        )
    }
}

/** An item or place the field was added to (`field-item-N`): its name and its place, opening it. */
@Composable
private fun OwnerRow(owner: SingleOwner, i: Int, onClick: () -> Unit) {
    val p = LocalPalette.current
    val source = rememberSource()
    Row(
        Modifier.testTag("field-item-$i").fillMaxWidth().heightIn(min = sizeToken("target")).bottomRule(sizeToken("rule"), p.rule)
            .focusRing(source, RectangleShape)
            .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick).padding(vertical = spaceToken("xs")),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            BasicText(owner.name, style = type("name", p.ink))
            owner.place?.let { BasicText(it, style = type("meta", p.sub)) }
        }
        Icon(LineIcons.chevron, color = p.sub)
    }
}

/** The least a choice's name has beside its count, at the usual text size; with less, the count goes under it. */
private val CHOICE_MIN = 120.dp

/** A choice on the page (decision 7): its name (Enter or leaving saves a rename), "on 3 items", and ✕ unless fixed. */
@Composable
private fun ChoiceEditRow(
    model: FieldsModel,
    choice: ChoiceRow,
    typed: String?,
    i: Int,
    removable: Boolean,
    onTextFocus: (Boolean) -> Unit,
) {
    val p = LocalPalette.current
    val s = LocalStrings.current
    var focused by remember { mutableStateOf(false) }
    val rename = { model.launch { commitChoice(choice.id) } }
    Row(Modifier.testTag("field-choice-$i-row").fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        WithEnd(
            {
                BasicText(
                    s.choiceCount(choice.count), Modifier.testTag("field-choice-$i-count").padding(horizontal = spaceToken("s")),
                    style = type("meta", p.sub),
                )
            },
            Modifier.weight(1f), space = 0.dp, least = CHOICE_MIN * LocalDensity.current.fontScale,
        ) {
            SearchField(
                typed ?: choice.name, { model.setChoice(choice.id, it) },
                Modifier.onFocusChanged {
                    if (focused && !it.isFocused) rename()
                    if (focused != it.isFocused) onTextFocus(it.isFocused)
                    focused = it.isFocused
                },
                testTag = "field-choice-$i", placeholder = "", icon = null, label = s.choiceName(i + 1),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { rename() }),
            )
        }
        if (removable) {
            IconButton(
                LineIcons.x, s.removeTagNamed(choice.name), { model.launch { askRemoveChoice(choice) } },
                testTag = "field-choice-$i-remove", tint = p.sub,
            )
        }
    }
}

/** "Add choice" on the page: a field for the new choice's name, added on Enter. */
@Composable
private fun NewChoice(model: FieldsModel, text: String, focus: FocusRequester, onTextFocus: (Boolean) -> Unit) {
    val s = LocalStrings.current
    var focused by remember { mutableStateOf(false) }
    val add = {
        val name = model.state.value.page?.newChoice.orEmpty()
        model.setNewChoice("")
        model.launch { addChoice(name) }
    }
    WithEnd(
        { ActionButton(s.addChoice, { add() }, testTag = "field-choice-add", kind = ButtonKind.Secondary, enabled = text.isNotBlank()) },
        Modifier.fillMaxWidth().padding(top = spaceToken("xs")), space = 0.dp, least = CHOICE_MIN * LocalDensity.current.fontScale,
    ) {
        SearchField(
            text, model::setNewChoice,
            Modifier.focusRequester(focus).onFocusChanged {
                if (focused != it.isFocused) onTextFocus(it.isFocused)
                focused = it.isFocused
            },
            testTag = "field-choice-new", placeholder = s.addChoice, icon = LineIcons.plus,
            label = s.addChoice, keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { add() }),
        )
    }
}

/** "+ Add tag"'s picker: the tags that match the typing, by path, and a new top-level tag under a free name. */
@Composable
internal fun FieldTagPicker(model: FieldsModel, state: FieldsState, fieldTestTag: String, focusModifier: Modifier) {
    TagPicker(
        mode = TagPickerMode.Add,
        selectedCount = 1,
        tags = state.tagMatches.map { TagCount(it, 0) },
        onPick = { tag -> model.launch { pickTag(tag) } },
        text = state.tagText,
        onText = model::setTagText,
        onNewTag = { name -> model.launch { newTag(name) } },
        fieldTestTag = fieldTestTag,
        focusModifier = focusModifier,
        allTags = state.allTags,
        on = (state.draft?.tags ?: state.page?.tags).orEmpty().mapTo(HashSet()) { it.id },
        labels = state.tagLabels,
    )
}

/** The two questions (decisions 7, 8), over the screen. */
@Composable
internal fun FieldQuestions(model: FieldsModel, state: FieldsState, wide: Boolean) {
    val s = LocalStrings.current
    state.removing?.let { choice ->
        QuestionDialog(
            "choice-remove", s.removeChoiceTitle(choice.name), s.removeChoiceBody(choice.count), s.keepTag, s.remove,
            model::keepChoice, { model.launch { confirmRemoveChoice() } }, wide,
        )
    }
    val page = state.page
    if (state.deleting && page != null) {
        val body = if (page.valueCount == 0 && page.trashedValues) s.deleteFieldBodyTrash else s.deleteFieldBody(page.valueCount)
        QuestionDialog(
            "delete", s.deleteFieldTitle(fieldName(page.def, s)), body, s.keepIt, s.deleteField,
            model::keep, { model.launch { delete() } }, wide,
        )
    }
}

/**
 * The screen's foot: a write that failed; else a name not taken from a page left since ([FieldsState.refused]). While a
 * question or a sheet [covered] it, what it says does not count as seen.
 */
@Composable
internal fun FieldsFoot(model: FieldsModel, state: FieldsState, modifier: Modifier, covered: Boolean = false) {
    val s = LocalStrings.current
    val refused = state.refused
    if (!covered && !state.deleting && state.removing == null) SideEffect { model.drawn(state) }
    when {
        state.failed -> key(state.failures) {
            FailureBar(s.itemActionFailed, modifier, textTag = "fields-failed-text", iconTag = "fields-failed-icon")
        }
        refused != null -> FailureBar(
            s.fieldNameKept(fieldName(refused.name), fieldName(refused.taken)), modifier,
            textTag = "fields-refused-text", iconTag = "fields-refused-icon",
        )
    }
}
