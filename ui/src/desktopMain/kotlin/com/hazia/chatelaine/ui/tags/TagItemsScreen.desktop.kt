package com.hazia.chatelaine.ui.tags

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import com.hazia.chatelaine.ui.components.IconButton
import com.hazia.chatelaine.ui.components.ItemRow
import com.hazia.chatelaine.ui.components.LineIcons
import com.hazia.chatelaine.ui.components.SearchField
import com.hazia.chatelaine.ui.components.Tip
import com.hazia.chatelaine.ui.components.shapeToken
import com.hazia.chatelaine.ui.components.sizeToken
import com.hazia.chatelaine.ui.components.spaceToken
import com.hazia.chatelaine.ui.components.type
import com.hazia.chatelaine.ui.i18n.LocalStrings
import com.hazia.chatelaine.ui.item.DIALOG_BUTTON_MIN
import com.hazia.chatelaine.ui.nav.Navigator
import com.hazia.chatelaine.ui.search.GridHead
import com.hazia.chatelaine.ui.search.ResultCount
import com.hazia.chatelaine.ui.search.SearchEmpty
import com.hazia.chatelaine.ui.search.notPlaced
import com.hazia.chatelaine.ui.theme.LocalPalette

/**
 * The Windows layout, as Search's: the title and ✕ at the top, the field and the filters under it (the matching tags
 * under the field while typing), the grid of results with their boxes, and the save bar at the foot, its button at the
 * left under the list's column, `size-content` wide. Esc: a narrowed list first, then the question if picks are not
 * saved (Esc there keeps picking), else back to the tag. Ctrl+F finds; Ctrl+S saves.
 */
@Composable
actual fun TagItemsScreen(model: TagItemsModel, nav: Navigator) {
    val state by model.state.collectAsState()
    val search by model.search.state.collectAsState()
    val p = LocalPalette.current
    val s = LocalStrings.current
    var asking by remember { mutableStateOf(false) }
    val fieldFocus = remember { FocusRequester() }
    LeaveWhenDone(state, model.tagId, nav)
    // The field has the focus at the start and again as the question closes: its focused button leaves with it, and
    // without a focus inside the screen Esc, Ctrl+F and Ctrl+S would reach nothing.
    LaunchedEffect(asking) { if (!asking) fieldFocus.requestFocus() }

    fun onKey(e: KeyEvent): Boolean {
        if (e.type != KeyEventType.KeyDown) return false
        return when {
            e.key == Key.Escape -> {
                if (asking) asking = false else model.back(nav) { asking = true }
                true
            }
            asking -> false
            e.isCtrlPressed && e.key == Key.F -> {
                fieldFocus.requestFocus()
                true
            }
            e.isCtrlPressed && e.key == Key.S -> {
                model.save()
                true
            }
            else -> false
        }
    }

    Box(
        Modifier.testTag("tag-items-screen").fillMaxSize().background(p.bg)
            .onPreviewKeyEvent(::onKey).focusable(),
    ) {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = sizeToken("target"))
                    .padding(start = spaceToken("gutter"), end = spaceToken("s"), top = spaceToken("s"), bottom = spaceToken("s")),
                horizontalArrangement = Arrangement.spacedBy(spaceToken("xs")),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BasicText(
                    s.addItemsTitle(state.tag?.name.orEmpty()),
                    Modifier.testTag("tag-items-title").weight(1f).semantics { heading() },
                    style = type("title", p.ink),
                )
                Tip(s.keyEscape) { IconButton(LineIcons.x, s.close, { model.close(nav) { asking = true } }, testTag = "tag-items-close") }
            }

            Column(Modifier.weight(1f).widthIn(max = sizeToken("content"))) {
                Box(Modifier.fillMaxWidth().padding(horizontal = spaceToken("gutter"), vertical = spaceToken("s"))) {
                    Tip(s.keyFind, onFocus = false) {
                        SearchField(search.text, model.search::setText, Modifier.focusRequester(fieldFocus))
                    }
                }
                TagItemsSuggestions(model, search)
                if (search.text.isBlank()) TagItemsFilters(model, search)

                val results = search.results
                when {
                    search.loading -> Spacer(Modifier.weight(1f))
                    results.isEmpty() -> Box(Modifier.weight(1f).fillMaxWidth()) { SearchEmpty(search, model.search) }
                    else -> Column(Modifier.weight(1f)) {
                        ResultCount(results.size)
                        GridHead()
                        LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
                            itemsIndexed(results, key = { _, item -> item.id }) { i, item ->
                                val id = item.id
                                val through = state.through[id]
                                ItemRow(
                                    name = item.name,
                                    tags = search.rowTags[id].orEmpty(),
                                    notPlaced = notPlaced(item),
                                    count = item.count,
                                    approx = item.approx,
                                    onClick = { model.toggle(id) },
                                    testTag = "row-$i",
                                    selecting = true,
                                    selected = state.ticked(id),
                                    onToggle = { model.toggle(id) },
                                    wide = true,
                                    notes = listOfNotNull(through?.let(s::throughSubTag)),
                                    locked = through != null,
                                    opens = false,
                                )
                            }
                        }
                    }
                }
                TagItemsSaveBar(model, state, state.hidden(results.map { it.id }), wide = true)
            }
        }

        if (asking) LeaveDialog(state, { asking = false }, nav::back)
    }
}

/**
 * The question over a scrim that covers the window (the Tags screen's): `size-panel-wide` wide, centred, 30 % down,
 * the buttons at the right; Keep picking has the focus, so Enter keeps. Esc keeps too (the screen's keys).
 */
@Composable
private fun LeaveDialog(state: TagItemsState, onKeep: () -> Unit, onLeave: () -> Unit) {
    val p = LocalPalette.current
    val s = LocalStrings.current
    val keep = remember { FocusRequester() }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        Box(Modifier.matchParentSize().background(p.scrim).pointerInput(Unit) { detectTapGestures { } })
        val shape = shapeToken("control")
        Column(
            Modifier
                .testTag("leave-dialog")
                .align(Alignment.TopCenter)
                .padding(top = maxHeight * 0.3f)
                .width(sizeToken("panel-wide"))
                .semantics { paneTitle = s.leaveTitle }
                .clip(shape)
                .background(p.bg)
                .border(sizeToken("rule-strong"), p.ink, shape)
                .padding(spaceToken("l")),
        ) {
            LeaveQuestion(state, onKeep, onLeave, keep, Modifier.widthIn(min = DIALOG_BUTTON_MIN)) { keepIt, leave ->
                Row(
                    Modifier.fillMaxWidth().padding(top = spaceToken("l"), bottom = spaceToken("s")),
                    horizontalArrangement = Arrangement.spacedBy(spaceToken("s"), Alignment.End),
                ) {
                    Tip(s.keyEscape) { keepIt() }
                    leave()
                }
            }
        }
    }
}
