package com.hazia.chatelaine.ui.search

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import com.hazia.chatelaine.ui.SystemBack
import com.hazia.chatelaine.ui.components.ActionButton
import com.hazia.chatelaine.ui.components.ButtonKind
import com.hazia.chatelaine.ui.components.ItemRow
import com.hazia.chatelaine.ui.components.LineIcons
import com.hazia.chatelaine.ui.components.Notice
import com.hazia.chatelaine.ui.components.SearchField
import com.hazia.chatelaine.ui.components.SelectionToolbar
import com.hazia.chatelaine.ui.components.Sheet
import com.hazia.chatelaine.ui.components.TagChip
import com.hazia.chatelaine.ui.components.TagPicker
import com.hazia.chatelaine.ui.components.TagPickerMode
import com.hazia.chatelaine.ui.components.ToggleChip
import com.hazia.chatelaine.ui.components.ToolbarAction
import com.hazia.chatelaine.ui.components.crowded
import com.hazia.chatelaine.ui.components.rememberResultsList
import com.hazia.chatelaine.ui.components.fieldMin
import com.hazia.chatelaine.ui.components.sizeToken
import com.hazia.chatelaine.ui.components.spaceToken
import com.hazia.chatelaine.ui.components.topRule
import com.hazia.chatelaine.ui.i18n.LocalStrings
import com.hazia.chatelaine.ui.item.ItemPages
import com.hazia.chatelaine.ui.nav.Navigator
import com.hazia.chatelaine.ui.nav.Route
import com.hazia.chatelaine.ui.quickadd.QuickAddVisits
import com.hazia.chatelaine.ui.theme.LocalPalette
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.unit.dp

/** The search field is at least this wide beside New item: the approved pages' 176, not a token on purpose (search.md). */
internal val FIELD_MIN = 176.dp

/**
 * The phone layout (record decisions 1 to 6): the results under the title; at the bottom, in thumb reach, the filters,
 * the field and New item, the matching tags just above the field while typing, and the selection toolbar under them
 * while selecting. A long press starts selecting (R95: no boxes until then); while selecting a tap toggles, otherwise
 * it opens the Item page. Back closes a sheet, then clears the selection, then clears a narrowed search (text, tag
 * filters, Not placed), then leaves. Each row shows its place under the tags (search.md S5). "Move…" opens the place
 * picker as a sheet and leaves the Undo bar, then the photo question (S2, S3). "Add tag" and "Remove tag" open a sheet, the Add sheet with its field focused; either leaves the Undo bar for 10 s or until the next action
 * (the model keeps it and the selection, so leaving Search or a rotation does not restart the time), and a tag write that failed leaves
 * the failure bar in its place. New item starts a new [quickAdd] visit on Quick add's own screen.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
actual fun SearchScreen(
    model: SearchModel,
    nav: Navigator,
    quickAdd: QuickAddVisits,
    items: ItemPages,
    openPlace: (String) -> Unit,
) {
    val state by model.state.collectAsState()
    val sel by model.selection.state.collectAsState()
    val p = LocalPalette.current
    val s = LocalStrings.current
    val selection = model.selection
    val fieldFocus = remember { FocusRequester() }

    var picker by rememberSaveable { mutableStateOf(TagPanel.None) }
    var pickText by rememberSaveable { mutableStateOf("") }
    val selecting = sel.selected.isNotEmpty()
    val count = sel.selected.size
    // A picker acts on the selection: with none left (cleared elsewhere, items deleted), it closes for good.
    val panel = if (selecting) picker else TagPanel.None
    LaunchedEffect(selecting) { if (!selecting) picker = TagPanel.None }
    // The Add sheet's field takes the focus, so the keyboard comes up with it.
    LaunchedEffect(panel) { if (panel == TagPanel.Add) fieldFocus.requestFocus() }
    PickerOpen(selection, panel == TagPanel.Add || panel == TagPanel.Remove)

    // A narrowed search (Tags' "Show its items" leaves one) comes back whole before back leaves the app.
    SystemBack(enabled = panel != TagPanel.None || selecting || state.narrowed()) {
        when {
            panel != TagPanel.None -> picker = TagPanel.None
            selecting -> selection.clearWithUndo()
            else -> model.clearSearch()
        }
    }

    val typing = state.text.isNotBlank() && state.tagMatches.any { t -> state.filters.none { it.id == t.id } }

    Box(Modifier.fillMaxSize().background(p.bg)) {
        BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            val tall = maxHeight
            val crowded = crowded(tall)
            val list = rememberResultsList(crowded, state)
            val head = @Composable {
                SearchTopBar(nav)
                if (state.backupsWaiting) {
                    Notice(
                        { nav.open(Route.Settings) },
                        Modifier.padding(horizontal = spaceToken("gutter"), vertical = spaceToken("xs")),
                    )
                }
            }
            val notice by model.notice.collectAsState()
            // After the Item page's delete (item.md decisions 7 and 10) the notice is the line alone.
            val footBar = @Composable {
                SearchFootBar(
                    model, items, notice, Modifier.padding(horizontal = spaceToken("gutter"), vertical = spaceToken("s")),
                    saidInSheet = panel == TagPanel.Move && sel.moveFailed,
                )
            }
            // A tag put on or taken off keeps the selection, whose toolbar leaves too little over the dock: the bar has its room first.
            val undoFirst = selecting && (sel.lastRemoval != null || sel.lastAddition != null || sel.writeFailed)
            Column(Modifier.fillMaxSize()) {
                // Over the dock, and measured after it: the field being typed in always has its room.
                Column(Modifier.weight(1f)) {
                    if (!crowded) head()

                    val results = state.results
                    when {
                        state.loading -> Spacer(Modifier.weight(1f))
                        results.isEmpty() && !crowded -> Box(Modifier.weight(1f).fillMaxWidth()) { SearchEmpty(state, model) }
                        else -> Column(Modifier.weight(1f)) {
                            if (!crowded) ResultCount(results.size)
                            LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = list) {
                                if (crowded) {
                                    item("head") {
                                        Column {
                                            head()
                                            if (results.isNotEmpty()) ResultCount(results.size)
                                        }
                                    }
                                    if (results.isEmpty()) item("empty") { SearchEmpty(state, model) }
                                }
                                itemsIndexed(results, key = { _, item -> item.id }) { i, item ->
                                    val id = item.id
                                    ItemRow(
                                        name = item.name,
                                        tags = state.rowTags[id].orEmpty(),
                                        notPlaced = notPlaced(item),
                                        count = item.count,
                                        approx = item.approx,
                                        onClick = { if (selecting) selection.toggle(id) else nav.open(Route.Item(id)) },
                                        testTag = "row-$i",
                                        selecting = selecting,
                                        selected = id in sel.selected,
                                        onToggle = { selection.toggle(id) },
                                        onLongPress = { if (id !in sel.selected) selection.toggle(id) },
                                        place = state.rowPlaces[id],
                                        words = state.resultWords,
                                        placeTag = "result-$i-place",
                                    )
                                }
                            }
                        }
                    }

                    if (!undoFirst) footBar()

                    if (typing) {
                        SuggestedTags(state, state.tagMatches.filter { t -> state.filters.none { it.id == t.id } }, model::pickTag, crowded = crowded)
                    }
                }
                if (undoFirst) footBar()

                // The dock: filters, the field and New item.
                Column(Modifier.fillMaxWidth().topRule(sizeToken("rule"), p.rule).padding(bottom = spaceToken("s"))) {
                    if (!typing) {
                        FlowRow(
                            Modifier.fillMaxWidth().padding(
                                start = spaceToken("gutter"), end = spaceToken("gutter"), top = spaceToken("s"), bottom = spaceToken("xs"),
                            ),
                            horizontalArrangement = Arrangement.spacedBy(spaceToken("s")),
                            verticalArrangement = Arrangement.spacedBy(spaceToken("s")),
                        ) {
                            state.filters.forEach { tag -> TagChip(state.tagLabels[tag.id] ?: tag.name, { model.removeTagFilter(tag.id) }) }
                            if (!state.noItems()) ToggleChip(s.filterNotPlaced(state.unplacedCount), state.unplacedOnly, model::setUnplacedOnly)
                        }
                    }
                    // New item goes under a field it would leave narrower than its hint, or than FIELD_MIN.
                    FlowRow(
                        Modifier.fillMaxWidth().padding(horizontal = spaceToken("gutter"), vertical = spaceToken("s")),
                        horizontalArrangement = Arrangement.spacedBy(spaceToken("s")),
                        verticalArrangement = Arrangement.spacedBy(spaceToken("s")),
                    ) {
                        SearchField(state.text, model::setText, Modifier.weight(1f).widthIn(min = fieldMin(s.searchPlaceholder, FIELD_MIN, icon = true)))
                        ActionButton(
                            s.newItem,
                            {
                                // A new visit starts with an empty list.
                                quickAdd.endQuickAdd()
                                nav.open(Route.QuickAdd)
                            },
                            testTag = "quick-add",
                            kind = ButtonKind.Secondary,
                            icon = LineIcons.plus,
                        )
                    }
                }

                SelectionToolbar(
                    count = count,
                    // search.md S1: Move…, Add tag, Remove tag, three equal outlined buttons.
                    actions = listOf(
                        ToolbarAction("search-move", s.moveMany, destructive = false) {
                            selection.openMove()
                            picker = TagPanel.Move
                        },
                        ToolbarAction("tag-add", s.tagAdd, destructive = false) {
                            pickText = ""
                            selection.setPickText("")
                            picker = TagPanel.Add
                        },
                        ToolbarAction("tag-remove", s.tagRemove, destructive = false) { picker = TagPanel.Remove },
                    ),
                    outlined = true,
                    onSelectAll = { selection.selectAll(state.results.map { it.id }) },
                    onClear = selection::clear,
                    resultCount = state.results.size,
                    modifier = if (crowded) Modifier.heightIn(max = tall / 2).verticalScroll(rememberScrollState()) else Modifier,
                )
            }
        }

        when (panel) {
            TagPanel.None -> Unit
            TagPanel.Add -> Sheet(s.addTagTitle(count), { picker = TagPanel.None }) {
                TagPicker(
                    mode = TagPickerMode.Add,
                    selectedCount = count,
                    tags = sel.pickMatches,
                    onPick = { tag ->
                        picker = TagPanel.None
                        selection.write { addTag(tag.id) }
                    },
                    text = pickText,
                    onText = {
                        pickText = it
                        selection.setPickText(it)
                    },
                    onNewTag = { name ->
                        picker = TagPanel.None
                        selection.write { addNewTag(name) }
                    },
                    fieldTestTag = "sheet-field",
                    focusModifier = Modifier.focusRequester(fieldFocus),
                    allTags = sel.allTags,
                    labels = sel.pickLabels,
                )
            }
            TagPanel.Move -> Sheet(
                s.moveManyTitle(count), { picker = TagPanel.None },
                foot = { BulkMoveFoot(selection, sel, onDone = { picker = TagPanel.None }) },
                bar = if (sel.writeFailed && sel.moveFailed) ({ WriteFailedBar(sel, it) }) else null,
            ) { BulkMoveBody(selection, sel) }
            TagPanel.Remove -> Sheet(s.removeTagTitle(count), { picker = TagPanel.None }) {
                TagPicker(
                    mode = TagPickerMode.Remove,
                    selectedCount = count,
                    tags = sel.tagCounts,
                    labels = sel.pickLabels,
                    onPick = { tag ->
                        picker = TagPanel.None
                        selection.write { removeTag(tag.id) }
                    },
                )
            }
        }
    }
}
