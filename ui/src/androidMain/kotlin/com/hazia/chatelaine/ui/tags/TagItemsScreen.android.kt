package com.hazia.chatelaine.ui.tags

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import com.hazia.chatelaine.ui.SystemBack
import com.hazia.chatelaine.ui.components.IconButton
import com.hazia.chatelaine.ui.components.ItemRow
import com.hazia.chatelaine.ui.components.LineIcons
import com.hazia.chatelaine.ui.components.SearchField
import com.hazia.chatelaine.ui.components.shapeToken
import com.hazia.chatelaine.ui.components.sizeToken
import com.hazia.chatelaine.ui.components.spaceToken
import com.hazia.chatelaine.ui.components.topRule
import com.hazia.chatelaine.ui.components.type
import com.hazia.chatelaine.ui.i18n.LocalStrings
import com.hazia.chatelaine.ui.nav.Navigator
import com.hazia.chatelaine.ui.search.ResultCount
import com.hazia.chatelaine.ui.search.SearchEmpty
import com.hazia.chatelaine.ui.search.notPlaced
import com.hazia.chatelaine.ui.theme.LocalPalette

/**
 * The phone layout, as Search's (field at the bottom, in thumb reach): the title and ✕; every result with its box
 * (selection is on from the start); the matching tags above the field while typing; the filters and the field; the
 * save bar at the foot. A tap anywhere on a row ticks or unticks it. Back: the keyboard first (Android's own), then a
 * narrowed list, then the question, if picks are not saved.
 */
@Composable
actual fun TagItemsScreen(model: TagItemsModel, nav: Navigator) {
    val state by model.state.collectAsState()
    val search by model.search.state.collectAsState()
    val p = LocalPalette.current
    val s = LocalStrings.current
    var asking by rememberSaveable { mutableStateOf(false) }
    LeaveWhenDone(state, model.tagId, nav)

    SystemBack(enabled = true) { if (asking) asking = false else model.back(nav) { asking = true } }

    Box(Modifier.fillMaxSize().background(p.bg)) {
        Column(Modifier.testTag("tag-items-screen").fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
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
                IconButton(LineIcons.x, s.close, { model.close(nav) { asking = true } }, testTag = "tag-items-close")
            }

            val results = search.results
            when {
                search.loading -> Spacer(Modifier.weight(1f))
                results.isEmpty() -> Box(Modifier.weight(1f).fillMaxWidth()) { SearchEmpty(search, model.search) }
                else -> Column(Modifier.weight(1f)) {
                    ResultCount(results.size)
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
                                notes = listOfNotNull(through?.let(s::throughSubTag)),
                                locked = through != null,
                                opens = false,
                            )
                        }
                    }
                }
            }

            TagItemsSuggestions(model, search)

            Column(Modifier.fillMaxWidth().topRule(sizeToken("rule"), p.rule)) {
                if (search.text.isBlank()) TagItemsFilters(model, search)
                SearchField(
                    search.text, model.search::setText,
                    Modifier.fillMaxWidth().padding(horizontal = spaceToken("gutter"), vertical = spaceToken("s")),
                )
            }

            TagItemsSaveBar(model, state, state.hidden(results.map { it.id }))
        }

        if (asking) LeaveDialog(state, { asking = false }, nav::back)
    }
}

/** The question over a scrim (the Tags screen's): `space-gutter` from the sides, 30 % down; the buttons share the row. */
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
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(start = spaceToken("gutter"), end = spaceToken("gutter"), top = maxHeight * 0.3f)
                .fillMaxWidth()
                .semantics { paneTitle = s.leaveTitle }
                .clip(shape)
                .background(p.bg)
                .border(sizeToken("rule-strong"), p.ink, shape)
                .padding(spaceToken("l")),
        ) {
            LeaveQuestion(state, onKeep, onLeave, keep, Modifier.fillMaxWidth()) { keepIt, leave ->
                Row(
                    Modifier.fillMaxWidth().padding(top = spaceToken("l"), bottom = spaceToken("s")),
                    horizontalArrangement = Arrangement.spacedBy(spaceToken("s")),
                ) {
                    Box(Modifier.weight(1f)) { keepIt() }
                    Box(Modifier.weight(1f)) { leave() }
                }
            }
        }
    }
}
