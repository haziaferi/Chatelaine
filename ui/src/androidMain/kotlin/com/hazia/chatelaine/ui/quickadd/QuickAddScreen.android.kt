package com.hazia.chatelaine.ui.quickadd

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import com.hazia.chatelaine.ui.components.EmptyState
import com.hazia.chatelaine.ui.components.FailureBar
import com.hazia.chatelaine.ui.components.IconButton
import com.hazia.chatelaine.ui.components.LineIcons
import com.hazia.chatelaine.ui.components.SearchField
import com.hazia.chatelaine.ui.components.UndoBar
import com.hazia.chatelaine.ui.components.WithEnd
import com.hazia.chatelaine.ui.components.crowded
import com.hazia.chatelaine.ui.components.fieldMin
import com.hazia.chatelaine.ui.components.sizeToken
import com.hazia.chatelaine.ui.components.spaceToken
import com.hazia.chatelaine.ui.components.topRule
import com.hazia.chatelaine.ui.components.type
import com.hazia.chatelaine.ui.i18n.LocalStrings
import com.hazia.chatelaine.ui.nav.Navigator
import com.hazia.chatelaine.ui.search.SearchNotice
import com.hazia.chatelaine.ui.search.NoticeBar
import kotlinx.coroutines.flow.StateFlow
import com.hazia.chatelaine.ui.nav.Route
import com.hazia.chatelaine.ui.theme.LocalPalette
import com.hazia.chatelaine.ui.components.Leaving
import com.hazia.chatelaine.ui.components.UnsavedQuestion
import com.hazia.chatelaine.ui.SystemBack

/**
 * The phone layout (decisions 1, 3, 5, 8, 11, 12): the title and ✕ at the top, this visit's items under them (or the
 * first-visit hint), the undo or failure bar, and at the bottom, above the keyboard, the field and Add. The field has
 * the focus on open; the keyboard's action key adds, and the keyboard stays up for the next name. Back closes the
 * keyboard first (Android's own order), then leaves, as ✕ does; with a name in the field both ask first.
 */
@Composable
actual fun QuickAddScreen(model: QuickAddModel, nav: Navigator, notice: StateFlow<SearchNotice?>, onUndoDelete: () -> Unit) {
    val state by model.state.collectAsState()
    val p = LocalPalette.current
    val s = LocalStrings.current
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val leaving = remember { Leaving() }
    var left by remember { mutableStateOf(false) }
    val leave = {
        leaving.leave(model.unsaved) {
            left = true
            model.letGo()
            nav.back()
        }
    }
    SystemBack(enabled = state.text.isNotBlank(), leave)

    Column(
        Modifier.testTag("quick-screen").fillMaxSize().background(p.bg).windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = sizeToken("target"))
                .padding(start = spaceToken("gutter"), end = spaceToken("s"), top = spaceToken("s"), bottom = spaceToken("s")),
            horizontalArrangement = Arrangement.spacedBy(spaceToken("xs")),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicText(
                s.quickAddTitle,
                Modifier.testTag("quick-title").weight(1f).semantics { heading() },
                style = type("title", p.ink),
            )
            IconButton(LineIcons.x, s.close, leave, testTag = "quick-close")
        }

        // Over the dock, and measured after it: the field and Add always have their room.
        BoxWithConstraints(Modifier.weight(1f)) {
            val short = crowded(maxHeight)
            Column(Modifier.fillMaxSize()) {
                if (state.added.isEmpty()) {
                    Box(Modifier.weight(1f).fillMaxWidth().then(if (short) Modifier.verticalScroll(rememberScrollState()) else Modifier)) {
                        EmptyState(s.quickEmptyTitle, s.quickEmptyBody, titleTag = "quick-empty-title", bodyTag = "quick-empty-body")
                    }
                } else {
                    val count = @Composable {
                        BasicText(
                            s.addedCount(state.added.size),
                            Modifier.testTag("added-count").fillMaxWidth().semantics { heading() }
                                .padding(start = spaceToken("gutter"), end = spaceToken("gutter"), top = spaceToken("l"), bottom = spaceToken("xs")),
                            style = type("meta-strong", p.sub),
                        )
                    }
                    if (!short) count()
                    LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = rememberAddedListState(state)) {
                        if (short) item("count") { count() }
                        addedRows(model, state) { nav.open(Route.Item(it)) }
                    }
                }

                // Under the question, or on the way out after it, a failure's bar has not been seen.
                if (!leaving.asking && !left) SideEffect { model.drawn(state) }
                val bar = Modifier.padding(horizontal = spaceToken("gutter"), vertical = spaceToken("s"))
                val failed = state.failedName
                val last = state.lastAdd
                // Back from an item opened from the list and deleted there: "Deleted “Pins”", with its own Undo.
                val deleted by notice.collectAsState()
                val shownNotice = deleted
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    when {
                        // A new bar for each failed attempt, so a repeated failure is announced again.
                        failed != null -> key(state.failures) { FailureBar(s.saveFailed(failed), bar) }
                        last != null -> UndoBar(s.addedItem(last.name), model::undo, bar)
                        shownNotice != null -> NoticeBar(shownNotice, onUndoDelete, bar)
                    }
                }
            }
        }

        // The dock: the field and Add, above the keyboard; Add goes under a field it would leave narrower than its hint.
        WithEnd(
            { AddButton(model, state.text, Modifier.widthIn(min = QUICK_ADD_MIN_WIDTH_PHONE)) },
            Modifier.fillMaxWidth().topRule(sizeToken("rule"), p.rule)
                .padding(start = spaceToken("gutter"), end = spaceToken("gutter"), top = spaceToken("s"), bottom = spaceToken("s") * 2),
            space = spaceToken("s"), least = fieldMin(s.itemName),
        ) {
            SearchField(
                state.text,
                model::setText,
                Modifier.focusRequester(focus),
                testTag = "quick-field",
                placeholder = s.itemName,
                icon = null,
                // Decision 11: the title names the field; the placeholder stays.
                label = s.quickAddTitle,
                // Not Done, which would close the keyboard: an action that adds and leaves it up. Names start capitalised.
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { model.submit() }),
            )
        }
    }
    UnsavedQuestion(leaving, wide = false) { focus.requestFocus() }
}
