package com.hazia.chatelaine.ui.tags

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import com.hazia.chatelaine.ui.components.ActionButton
import com.hazia.chatelaine.ui.components.TypedWordField
import com.hazia.chatelaine.ui.components.wordTyped
import com.hazia.chatelaine.ui.components.ButtonKind
import com.hazia.chatelaine.ui.components.FailureBar
import com.hazia.chatelaine.ui.components.UndoBar
import com.hazia.chatelaine.ui.components.Icon
import com.hazia.chatelaine.ui.components.IconButton
import com.hazia.chatelaine.ui.components.LineIcons
import com.hazia.chatelaine.ui.components.PickRow
import com.hazia.chatelaine.ui.components.SearchField
import com.hazia.chatelaine.ui.components.Tip
import com.hazia.chatelaine.ui.components.bottomRule
import com.hazia.chatelaine.ui.components.focusRing
import com.hazia.chatelaine.ui.components.rememberSource
import com.hazia.chatelaine.ui.components.sizeToken
import com.hazia.chatelaine.ui.components.spaceToken
import com.hazia.chatelaine.ui.components.startBar
import com.hazia.chatelaine.ui.components.topRule
import com.hazia.chatelaine.ui.components.type
import com.hazia.chatelaine.ui.i18n.LocalStrings
import com.hazia.chatelaine.ui.i18n.Strings
import com.hazia.chatelaine.ui.item.FieldLabel
import com.hazia.chatelaine.ui.nav.Navigator
import com.hazia.chatelaine.ui.search.SearchModel
import com.hazia.chatelaine.ui.theme.LocalPalette

/**
 * The Tags screen (docs/design/tags.md). The phone's layout (a list page, and a tag's page in its place) lives in
 * `androidMain`; Windows' (the list with the open tag in a pane beside it, W1) in `desktopMain`. Both draw the record's
 * test tags. "Show its items" filters [search] by the open tag and goes back to Search. The model reads only while the
 * screen is on screen ([TagsModel.shown]); off it, it keeps its last state.
 */
@Composable
fun TagsScreen(model: TagsModel, nav: Navigator, search: SearchModel) {
    DisposableEffect(model) {
        model.shown()
        onDispose { model.hidden() }
    }
    TagsLayout(model, nav, search)
}

/** The layout of [TagsScreen] on this platform: the phone's in `androidMain`, Windows' in `desktopMain`. */
@Composable
internal expect fun TagsLayout(model: TagsModel, nav: Navigator, search: SearchModel)

/* What both layouts share: the record's elements drawn the same on both ("same" in its table). */

/** "Show its items" (Interactions): Search with only the open tag as a filter, then Search shows. */
internal fun showItemsInSearch(model: TagsModel, search: SearchModel, nav: Navigator) {
    model.showItems(search)
    nav.back()
}

/** A heading over a list (`kind-group-N`, `subtags-heading`, `kinds-heading`): `meta-strong` in `colour-sub`. */
@Composable
internal fun GroupHeading(text: String, testTag: String, strongRule: Boolean = false) {
    val p = LocalPalette.current
    var m = Modifier.testTag(testTag).fillMaxWidth()
    // "Edit kinds" sits apart under a strong ink rule (decision 3).
    if (strongRule) m = m.padding(top = spaceToken("l")).topRule(sizeToken("rule-strong"), p.ink)
    BasicText(
        text,
        m.semantics { heading() }
            .padding(start = spaceToken("gutter"), end = spaceToken("gutter"), top = spaceToken("l"), bottom = spaceToken("xs")),
        style = type("meta-strong", p.sub),
    )
}

/**
 * A tag's row (`tag-row-N`, tag/open): the tag icon, its name and "4 items · 2 sub-tags", and the ›; at least
 * `size-target` tall over a `colour-rule` rule. [open] (Windows) marks the row of the tag shown in the pane with a
 * `size-rule-strong` ink edge.
 */
@Composable
internal fun TagListRow(row: TagRow, onClick: () -> Unit, testTag: String, modifier: Modifier = Modifier, open: Boolean = false) {
    val p = LocalPalette.current
    val s = LocalStrings.current
    val source = rememberSource()
    val pressed by source.collectIsPressedAsState()
    var m = modifier
        .testTag(testTag)
        .fillMaxWidth()
        .heightIn(min = sizeToken("target"))
        .background(if (pressed) p.selected else Color.Transparent)
        .bottomRule(sizeToken("rule"), p.rule)
    if (open) m = m.startBar(sizeToken("rule-strong"), p.ink)
    Row(
        m.focusRing(source, RectangleShape)
            .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick)
            .semantics { if (open) selected = true }
            .padding(start = spaceToken("gutter"), end = spaceToken("s"), top = spaceToken("s"), bottom = spaceToken("s")),
        horizontalArrangement = Arrangement.spacedBy(spaceToken("m")),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(LineIcons.tag)
        Column(Modifier.weight(1f)) {
            BasicText(row.tag.name, style = type("name", p.ink))
            BasicText(s.tagMeta(row.items, row.subTags), style = type("meta", p.sub))
        }
        Icon(LineIcons.chevron, color = p.sub)
    }
}

/**
 * The list: the top-level tags under their kinds' headings, [newTag] (the phone's "New tag" after the tags; Windows has
 * it in the top bar), then Edit kinds (decision 3): each kind with Rename and Remove, then "Add a kind". [openRootId]
 * marks a row (Windows); [anchor] lets Windows place a panel under the control that opened it.
 */
@Composable
internal fun TagList(
    state: TagsState,
    model: TagsModel,
    openRootId: String? = null,
    anchor: (String) -> Modifier = { Modifier },
    rowModifier: (Int) -> Modifier = { Modifier },
    newTag: @Composable () -> Unit = {},
) {
    val s = LocalStrings.current
    var n = 0
    state.groups.forEachIndexed { g, group ->
        GroupHeading(group.title, "kind-group-$g")
        group.tags.forEach { row ->
            val i = n++
            TagListRow(row, { model.open(row.tag.id) }, "tag-row-$i", rowModifier(i), open = row.tag.id == openRootId)
        }
    }
    newTag()
    GroupHeading(s.editKinds, "kinds-heading", strongRule = true)
    state.kinds.forEachIndexed { i, kind -> KindListRow(kind, i, model, anchor) }
    Row(Modifier.fillMaxWidth().padding(start = spaceToken("gutter"), end = spaceToken("gutter"), top = spaceToken("l"))) {
        ActionButton(
            s.addKind, { model.openSheet(TagsSheet.NewKind) }, testTag = "kind-new", kind = ButtonKind.Ghost,
            modifier = anchor("kind-new"), icon = LineIcons.plus,
        )
    }
}

/** A kind under Edit kinds (`kind-N`): its name, Rename (pencil, `kind-N-edit`) and Remove (✕, `kind-N-delete`). */
@Composable
private fun KindListRow(kind: KindRow, i: Int, model: TagsModel, anchor: (String) -> Modifier) {
    val p = LocalPalette.current
    val s = LocalStrings.current
    Row(
        // One node for a screen reader (the kind's name); its two buttons stay their own.
        Modifier.testTag("kind-$i").semantics(mergeDescendants = true) {}.fillMaxWidth().heightIn(min = sizeToken("target"))
            .bottomRule(sizeToken("rule"), p.rule).padding(start = spaceToken("gutter"), end = spaceToken("s")),
        horizontalArrangement = Arrangement.spacedBy(spaceToken("s")),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(kind.shownName, Modifier.weight(1f), style = type("body", p.ink))
        Tip(s.renameKindNamed(kind.shownName)) {
            IconButton(
                LineIcons.pencil, s.renameKindNamed(kind.shownName), { model.openSheet(TagsSheet.RenameKind(kind.id)) },
                testTag = "kind-$i-edit", modifier = anchor("kind-$i-edit"),
            )
        }
        Tip(s.removeKindNamed(kind.shownName)) {
            IconButton(
                LineIcons.x, s.removeKindNamed(kind.shownName), { model.launch { requestRemoveKind(kind.id) } },
                testTag = "kind-$i-delete",
            )
        }
    }
}

/** A line under the page's title (`tag-path`, `tag-count`, `subtags-none`): `meta` in `colour-sub`, at the gutter. */
@Composable
private fun Crumb(text: String, testTag: String, modifier: Modifier = Modifier) {
    BasicText(
        text,
        modifier.testTag(testTag).fillMaxWidth().padding(horizontal = spaceToken("gutter")),
        style = type("meta", LocalPalette.current.sub),
    )
}

/**
 * A tag's page, the same on both layouts: where it sits, "Show its items" (the page's one primary, not drawn when no
 * item carries it or its sub-tags), the count line, its sub-tags (`subtag-row-N`, or "None yet."), then New sub-tag
 * and [buttons] (the phone's Rename, Move under… and Kind) in one column.
 */
@Composable
internal fun TagPage(
    open: OpenTag,
    model: TagsModel,
    onShowItems: () -> Unit,
    actsTop: androidx.compose.ui.unit.Dp,
    anchor: (String) -> Modifier = { Modifier },
    onAddItems: () -> Unit = {},
    buttons: @Composable ColumnScope.() -> Unit = {},
) {
    val s = LocalStrings.current
    Crumb(open.pathLine, "tag-path", Modifier.padding(top = spaceToken("xs")))
    // "Add items…" under "Show its items", or alone when no item carries it (owner, 2026-12-06).
    Column(
        Modifier.fillMaxWidth().padding(start = spaceToken("gutter"), end = spaceToken("gutter"), top = actsTop, bottom = spaceToken("s")),
        verticalArrangement = Arrangement.spacedBy(spaceToken("s")),
    ) {
        if (open.showItems > 0) {
            ActionButton(
                s.showItems(open.showItems), onShowItems, testTag = "tag-items", kind = ButtonKind.Primary,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        ActionButton(
            s.addItems, onAddItems, testTag = "tag-add-items", kind = ButtonKind.Secondary,
            modifier = Modifier.fillMaxWidth(), icon = LineIcons.plus,
        )
    }
    Crumb(open.countLine, "tag-count", Modifier.padding(top = spaceToken("xs")))
    GroupHeading(s.subTags, "subtags-heading")
    if (open.subTags.isEmpty()) Crumb(s.noneYet, "subtags-none")
    open.subTags.forEachIndexed { i, row -> TagListRow(row, { model.open(row.tag.id) }, "subtag-row-$i") }
    Column(
        Modifier.fillMaxWidth().padding(start = spaceToken("gutter"), end = spaceToken("gutter"), top = actsTop),
        verticalArrangement = Arrangement.spacedBy(spaceToken("s")),
    ) {
        ActionButton(
            s.newSubTag, { model.openSheet(TagsSheet.NewTag(open.tag.id)) }, testTag = "tag-new-sub", kind = ButtonKind.Secondary,
            modifier = anchor("tag-new-sub").fillMaxWidth(), icon = LineIcons.plus, contentStart = true,
        )
        buttons()
    }
}

/** The sheet's or panel's title for [sheet]. */
internal fun sheetTitle(s: Strings, sheet: TagsSheet, state: TagsState): String {
    val name = state.open?.tag?.name.orEmpty()
    return when (sheet) {
        is TagsSheet.NewTag -> if (sheet.parentId == null) s.newTag else s.newSubTag
        TagsSheet.Rename -> s.renameTagTitle(name)
        TagsSheet.Move -> s.moveTitle(name)
        TagsSheet.Kind -> s.kindTitle(name)
        TagsSheet.NewKind -> s.newKindTitle
        is TagsSheet.RenameKind -> s.renameKindTitle(state.kinds.firstOrNull { it.id == sheet.kindId }?.shownName.orEmpty())
    }
}

/** The title's test tag: Rename and New kind have their own (`rename-title`, decision 9). */
internal fun sheetTitleTag(sheet: TagsSheet, default: String): String = when (sheet) {
    TagsSheet.Rename, TagsSheet.NewKind, is TagsSheet.RenameKind -> "rename-title"
    else -> default
}

/** What the sheet or panel holds for [sheet]; [focus] goes on what takes the focus as it opens. */
@Composable
internal fun SheetBody(model: TagsModel, state: TagsState, sheet: TagsSheet, focus: FocusRequester) {
    when (sheet) {
        TagsSheet.Move -> MoveBody(model, state, focus)
        TagsSheet.Kind -> KindBody(model, state, focus)
        else -> NameBody(model, state, sheet, focus)
    }
}

/**
 * New tag (decision 7) and the rename and New kind sheets (decision 9): the field, the taken-name message, and Add or
 * Save, disabled while the name is blank, unchanged or taken. The keyboard's action key (Windows: Enter) acts as Add.
 */
@Composable
private fun NameBody(model: TagsModel, state: TagsState, sheet: TagsSheet, focus: FocusRequester) {
    val p = LocalPalette.current
    val s = LocalStrings.current
    val isNew = sheet is TagsSheet.NewTag
    val stem = if (isNew) "new-tag" else "rename"
    LaunchedEffect(sheet) { focus.requestFocus() }
    val trySubmit = { if (model.state.value.draftReady) model.launch { submit() } }
    if (isNew) FieldLabel(s.name, "new-tag-label")
    SearchField(
        state.draft,
        model::editDraft,
        Modifier.focusRequester(focus),
        testTag = "$stem-field",
        placeholder = "",
        icon = null,
        label = s.name,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { trySubmit() }),
    )
    state.draftError?.let {
        FailureBar(
            it, Modifier.testTag("$stem-error").padding(top = spaceToken("s")),
            textTag = "$stem-error-text", iconTag = "$stem-error-icon", inline = true,
        )
    }
    if (sheet is TagsSheet.NewTag) {
        val parent = sheet.parentId?.let { id -> state.open?.tag?.takeIf { it.id == id } }
        BasicText(
            if (parent == null) s.newTagWhere else s.newSubTagWhere(parent.name),
            Modifier.testTag("new-tag-where").padding(top = spaceToken("s")),
            style = type("meta", p.sub),
        )
    }
    val (label, tag) = when (sheet) {
        is TagsSheet.NewTag -> s.add to "new-tag-add"
        TagsSheet.NewKind -> s.add to "kind-add"
        else -> s.save to "rename-save"
    }
    ActionButton(
        label, { trySubmit() }, testTag = tag, kind = ButtonKind.Primary, enabled = state.draftReady,
        modifier = Modifier.fillMaxWidth().padding(top = spaceToken("l"), bottom = spaceToken("s")),
    )
}

/**
 * The move picker (decision 2, R35): what moves, the field, "Top level" first, then the tag paths; where the tag is now
 * ("now") and a tag with a child of its name ("has a “sewing”") are shown, not offered. Its own sub-tags are left out.
 */
@Composable
private fun MoveBody(model: TagsModel, state: TagsState, focus: FocusRequester) {
    val p = LocalPalette.current
    val s = LocalStrings.current
    val name = state.open?.tag?.name.orEmpty()
    LaunchedEffect(Unit) { focus.requestFocus() }
    BasicText(s.moveWhy(name), Modifier.testTag("move-why").padding(top = spaceToken("xs"), bottom = spaceToken("s")), style = type("meta", p.sub))
    SearchField(
        state.moveText, model::setMoveText, Modifier.focusRequester(focus), testTag = "move-field", placeholder = s.findTag,
        icon = LineIcons.find, label = s.findTag,
    )
    state.moveTop?.let { top ->
        PickRow(
            LineIcons.toTop, top.path, { model.launch { moveTo(null) } }, testTag = "move-top",
            modifier = Modifier.padding(top = spaceToken("s")), count = top.reason, enabled = top.offered,
        )
    }
    state.moveTargets.forEachIndexed { i, target ->
        PickRow(
            LineIcons.tag, target.path, { model.launch { moveTo(target.id) } }, testTag = "move-$i",
            count = target.reason, enabled = target.offered,
        )
    }
}

/** The kind picker (R37): the kinds, then "No kind", with a check on the open tag's. */
@Composable
private fun KindBody(model: TagsModel, state: TagsState, focus: FocusRequester) {
    val s = LocalStrings.current
    val current = state.open?.kind?.id
    LaunchedEffect(Unit) { focus.requestFocus() }
    val rows = state.kinds.map { Pair<String?, String>(it.id, it.shownName) } + Pair<String?, String>(null, s.kindNone)
    rows.forEachIndexed { i, (id, label) ->
        KindPickRow(
            label, id == current, { model.launch { setKind(id) } }, "kind-pick-$i",
            if (i == 0) Modifier.focusRequester(focus) else Modifier,
        )
    }
}

/** A row of the kind picker (`kind-pick-N`): the kind's name, and a check when it is the tag's. */
@Composable
private fun KindPickRow(label: String, checked: Boolean, onClick: () -> Unit, testTag: String, modifier: Modifier) {
    val p = LocalPalette.current
    val source = rememberSource()
    val pressed by source.collectIsPressedAsState()
    Row(
        modifier
            .testTag(testTag)
            .fillMaxWidth()
            .heightIn(min = sizeToken("target"))
            .background(if (pressed) p.selected else Color.Transparent)
            .bottomRule(sizeToken("rule"), p.rule)
            .focusRing(source, RectangleShape)
            .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick)
            .semantics { selected = checked }
            .padding(horizontal = spaceToken("xs")),
        horizontalArrangement = Arrangement.spacedBy(spaceToken("m")),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(label, Modifier.weight(1f), style = type("body", p.ink))
        if (checked) Icon(LineIcons.check)
    }
}

/**
 * A question's content (decisions 5 and 6): its title, its body, a delete's typed word (its field focused; R152), and
 * Keep it (outlined; a kind's removal focuses it, so Enter keeps) and the confirm (filled; a delete's, "Delete tag",
 * only once the word is typed). [stem] is `delete` or `kind-remove`; [buttons] lays out the two buttons.
 */
@Composable
internal fun QuestionBody(
    question: TagsQuestion,
    model: TagsModel,
    keepFocus: FocusRequester,
    buttonModifier: Modifier,
    buttons: @Composable (keep: @Composable () -> Unit, confirm: @Composable () -> Unit) -> Unit,
) {
    val p = LocalPalette.current
    val s = LocalStrings.current
    val delete = question is TagsQuestion.DeleteTag
    val stem = questionStem(question)
    BasicText(question.title, Modifier.testTag("$stem-title").semantics { heading() }, style = type("title", p.ink))
    BasicText(question.body, Modifier.testTag("$stem-body").padding(top = spaceToken("s")), style = type("body", p.ink))
    // A delete asks for the word first, and its field has the focus; a kind's removal focuses Keep it.
    val shown = model.state.collectAsState().value
    val ready = !delete || wordTyped(shown.typed, shown.word)
    if (delete) {
        key(question) {
            TypedWordField(shown.typed, model::setTyped, onConfirm = { model.launch { confirmDelete() } }, word = shown.word, stem = stem)
        }
    } else {
        LaunchedEffect(question) { keepFocus.requestFocus() }
    }
    buttons(
        {
            ActionButton(
                if (delete) s.keepTag else s.keepIt, model::cancelQuestion, testTag = "$stem-keep", kind = ButtonKind.Secondary,
                modifier = buttonModifier.focusRequester(keepFocus),
            )
        },
        {
            ActionButton(
                if (delete) s.deleteTagConfirm else s.remove,
                { model.launch { if (delete) confirmDelete() else confirmRemoveKind() } },
                testTag = "$stem-confirm", kind = ButtonKind.Primary, modifier = buttonModifier,
                enabled = ready, quietWhenDisabled = true,
            )
        },
    )
}

/** The test tags' stem of [question]: `delete` or `kind-remove`. */
internal fun questionStem(question: TagsQuestion) = if (question is TagsQuestion.DeleteTag) "delete" else "kind-remove"

/**
 * The screen's foot: the undo bar after a change Undo can take back (a rename, a move, a kind), for 10 s or until the
 * next change; a write that failed shows the Item page's line in its place (States), a new bar for each failure.
 */
@Composable
internal fun TagsFootBar(state: TagsState, model: TagsModel, modifier: Modifier, undoTip: String? = null) {
    val text = state.undoText
    when {
        state.failed -> key(state.failures) {
            FailureBar(LocalStrings.current.itemActionFailed, modifier, textTag = "tags-failed-text", iconTag = "tags-failed-icon")
        }
        text != null -> UndoBar(text, { model.launch { undo() } }, modifier, undoTip = undoTip)
    }
}
