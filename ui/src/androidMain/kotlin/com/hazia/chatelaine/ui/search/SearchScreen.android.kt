package com.hazia.chatelaine.ui.search

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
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
import com.hazia.chatelaine.ui.components.PickRow
import com.hazia.chatelaine.ui.components.PickerHeading
import com.hazia.chatelaine.ui.components.SearchField
import com.hazia.chatelaine.ui.components.SelectionToolbar
import com.hazia.chatelaine.ui.components.Sheet
import com.hazia.chatelaine.ui.components.TagChip
import com.hazia.chatelaine.ui.components.TagPicker
import com.hazia.chatelaine.ui.components.TagPickerMode
import com.hazia.chatelaine.ui.components.ToggleChip
import com.hazia.chatelaine.ui.components.ToolbarAction
import com.hazia.chatelaine.ui.components.UndoBar
import com.hazia.chatelaine.ui.components.sizeToken
import com.hazia.chatelaine.ui.components.spaceToken
import com.hazia.chatelaine.ui.components.topRule
import com.hazia.chatelaine.ui.i18n.LocalStrings
import com.hazia.chatelaine.ui.item.ItemPages
import com.hazia.chatelaine.ui.nav.Navigator
import com.hazia.chatelaine.ui.nav.Route
import com.hazia.chatelaine.ui.quickadd.QuickAddVisits
import com.hazia.chatelaine.ui.theme.LocalPalette

/**
 * The phone layout (record decisions 1 to 6): the results under the title; at the bottom, in thumb reach, the filters,
 * the field and New item, the matching tags just above the field while typing, and the selection toolbar under them
 * while selecting. A long press starts selecting (R95: no boxes until then); while selecting a tap toggles, otherwise
 * it opens the Item page. Back closes a sheet, then clears the selection, then leaves. "Add tag" and "Remove tag"
 * open a sheet, the Add sheet with its field focused; a removal leaves the Undo bar for 10 s or until the next action
 * (the model keeps both, so leaving Search or a rotation does not restart the time), and a tag write that failed leaves
 * the failure bar in its place. New item starts a new [quickAdd] visit on Quick add's own screen.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
actual fun SearchScreen(model: SearchModel, nav: Navigator, quickAdd: QuickAddVisits, items: ItemPages) {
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

    SystemBack(enabled = panel != TagPanel.None || selecting) {
        if (panel != TagPanel.None) picker = TagPanel.None else selection.clear()
    }

    val removal = sel.lastRemoval
    val typing = state.text.isNotBlank() && state.tagMatches.any { t -> state.filters.none { it.id == t.id } }

    Box(Modifier.fillMaxSize().background(p.bg)) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            SearchTopBar(nav)
            if (state.recoveryDue) {
                Notice(
                    { nav.open(Route.Settings) },
                    Modifier.padding(horizontal = spaceToken("gutter"), vertical = spaceToken("xs")),
                )
            }

            val results = state.results
            when {
                state.loading -> Spacer(Modifier.weight(1f))
                results.isEmpty() -> Box(Modifier.weight(1f).fillMaxWidth()) { SearchEmpty(state, model) }
                else -> Column(Modifier.weight(1f)) {
                    ResultCount(results.size)
                    LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
                        itemsIndexed(results, key = { _, item -> item.id }) { i, item ->
                            val id = item.id
                            ItemRow(
                                name = item.name,
                                tags = state.rowTags[id].orEmpty(),
                                notPlaced = notPlaced(item),
                                onClick = { if (selecting) selection.toggle(id) else nav.open(Route.Item(id)) },
                                testTag = "row-$i",
                                selecting = selecting,
                                selected = id in sel.selected,
                                onToggle = { selection.toggle(id) },
                                onLongPress = { if (id !in sel.selected) selection.toggle(id) },
                            )
                        }
                    }
                }
            }

            val notice by model.notice.collectAsState()
            val shown = notice
            if (sel.writeFailed) {
                WriteFailedBar(sel, Modifier.padding(horizontal = spaceToken("gutter"), vertical = spaceToken("s")))
            } else if (removal != null) {
                UndoBar(
                    s.removedTag(removal.tagName, removal.itemIds.size),
                    { selection.write { undoRemoval() } },
                    Modifier.padding(horizontal = spaceToken("gutter"), vertical = spaceToken("s")),
                )
            } else if (shown != null) {
                // After the Item page's delete (item.md decisions 7 and 10): the line alone, nothing to take back.
                UndoBar(noticeText(s, shown), null, Modifier.padding(horizontal = spaceToken("gutter"), vertical = spaceToken("s")))
            } else {
                UnsavedBar(items, Modifier.padding(horizontal = spaceToken("gutter"), vertical = spaceToken("s")))
            }

            if (typing) {
                Column(Modifier.fillMaxWidth().padding(horizontal = spaceToken("gutter"))) {
                    PickerHeading(s.tagsHeading)
                    state.tagMatches.filter { t -> state.filters.none { it.id == t.id } }.forEachIndexed { i, tag ->
                        PickRow(
                            LineIcons.tag, tag.name, { model.pickTag(tag.id) }, testTag = "suggest-tag-$i",
                            count = s.itemCount(state.tagMatchCounts[tag.id] ?: 0),
                        )
                    }
                }
            }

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
                        state.filters.forEach { tag -> TagChip(tag.name, { model.removeTagFilter(tag.id) }) }
                        if (!state.noItems()) ToggleChip(s.filterNotPlaced(state.unplacedCount), state.unplacedOnly, model::setUnplacedOnly)
                    }
                }
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = spaceToken("gutter"), vertical = spaceToken("s")),
                    horizontalArrangement = Arrangement.spacedBy(spaceToken("s")),
                ) {
                    SearchField(state.text, model::setText, Modifier.weight(1f))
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
                actions = listOf(
                    ToolbarAction("tag-remove", s.tagRemove, destructive = false) { picker = TagPanel.Remove },
                    ToolbarAction("tag-add", s.tagAdd, destructive = false) {
                        pickText = ""
                        selection.setPickText("")
                        picker = TagPanel.Add
                    },
                ),
                onSelectAll = { selection.selectAll(state.results.map { it.id }) },
                onClear = selection::clear,
                resultCount = state.results.size,
            )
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
                    tagNames = sel.tagNames,
                )
            }
            TagPanel.Remove -> Sheet(s.removeTagTitle(count), { picker = TagPanel.None }) {
                TagPicker(
                    mode = TagPickerMode.Remove,
                    selectedCount = count,
                    tags = sel.tagCounts,
                    onPick = { tag ->
                        picker = TagPanel.None
                        selection.write { removeTag(tag.id) }
                    },
                )
            }
        }
    }
}
