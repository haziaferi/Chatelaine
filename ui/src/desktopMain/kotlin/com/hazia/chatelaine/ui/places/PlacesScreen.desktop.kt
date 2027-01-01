package com.hazia.chatelaine.ui.places

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import com.hazia.chatelaine.ui.components.ActionButton
import com.hazia.chatelaine.ui.components.ButtonKind
import com.hazia.chatelaine.ui.components.EmptyState
import com.hazia.chatelaine.ui.components.IconButton
import com.hazia.chatelaine.ui.components.LineIcons
import com.hazia.chatelaine.ui.components.LocalKeyboard
import com.hazia.chatelaine.ui.components.Panel
import com.hazia.chatelaine.ui.components.Tip
import com.hazia.chatelaine.ui.components.sizeToken
import com.hazia.chatelaine.ui.components.spaceToken
import com.hazia.chatelaine.ui.components.startBar
import com.hazia.chatelaine.ui.components.takesKeys
import com.hazia.chatelaine.ui.components.type
import com.hazia.chatelaine.ui.i18n.LocalStrings
import com.hazia.chatelaine.ui.nav.Navigator
import com.hazia.chatelaine.ui.place.PlaceOverlays
import com.hazia.chatelaine.ui.place.PlacePane
import com.hazia.chatelaine.ui.place.anchoredPanel
import com.hazia.chatelaine.ui.place.placeKey
import com.hazia.chatelaine.ui.place.rememberPaneFrame
import com.hazia.chatelaine.ui.theme.LocalPalette
import com.hazia.chatelaine.ui.components.Leaving
import com.hazia.chatelaine.ui.components.UnsavedQuestion
import com.hazia.chatelaine.ui.components.keepsKeys
import com.hazia.chatelaine.ui.item.FieldFocus

/**
 * The Windows layout (docs/design/places.md decision 6): the top bar (back to Search, "Places", New place), the sites
 * and places on the left under "Find a place", and the open place in a pane beside them, its row marked; "Pick a place"
 * while none is open. New place is Search's panel under its button. Keys: Ctrl+N New place, Ctrl+F the field; the arrows
 * show the next or previous place in the pane, Enter the first, from the field too, which keeps the cursor; the open
 * place's keys (Delete, Esc) as place.md decision 14; Esc with nothing open empties the field, then goes back to Search
 * (the app's Esc).
 */
@Composable
internal actual fun PlacesLayout(model: PlacesModel, nav: Navigator, pages: PlacePages) {
    val state by model.state.collectAsState()
    val p = LocalPalette.current
    val s = LocalStrings.current
    val frame = rememberPaneFrame()
    val rootFocus = remember { FocusRequester() }
    var rootFocused by remember { mutableStateOf(false) }
    val findFocus = remember { FocusRequester() }
    var findFocused by remember { mutableStateOf(false) }
    val openId = state.openId
    val paneFields = remember(openId) { FieldFocus() }
    // The pane's model, for the place open; ended (its drafts saved) as another opens or the screen goes.
    val page = remember(openId) { openId?.let(pages.open) }
    DisposableEffect(page) { onDispose { page?.let(pages.close) } }
    val pageState = page?.state?.collectAsState()?.value
    // A name typed in New place's panel, or in one of the open place's, is asked about before the panel goes.
    val leavingNew = remember(state.newOpen) { Leaving() }
    val closeNew = { leavingNew.leave(model.unsaved, model::closeNew) }
    val newFocus = remember(state.newOpen) { FocusRequester() }
    val leaving = remember(page, pageState?.sheet) { Leaving() }

    LaunchedEffect(Unit) { rootFocus.requestFocus() }
    // Whatever was over the pane (a panel, a question, the photo) took the focus with it: the keys come back to the button
    // it was opened from, or here.
    val keyboard = LocalKeyboard.current
    LaunchedEffect(state.newOpen || pageState?.covered == true, openId) {
        when {
            state.newOpen || pageState?.covered == true -> keyboard.opened(openId)
            // A place opened from the field: typing goes on.
            findFocused -> Unit
            !keyboard.back(openId) -> rootFocus.requestFocus()
        }
    }

    fun rows() = model.state.value.listed

    fun openRow(id: String) {
        rootFocus.requestFocus()
        model.open(id)
    }

    fun onKey(e: KeyEvent): Boolean {
        if (e.type != KeyEventType.KeyDown) return false
        val st = model.state.value
        if (leavingNew.asking) return leavingNew.onKey(e)
        if (st.newOpen) {
            if (e.key != Key.Escape) return false
            closeNew()
            return true
        }
        if (page != null && placeKey(e, page, paneFields.any, leaving, besideFocused = findFocused) { model.open(null) }) return true
        if (page?.state?.value?.covered == true) return false
        return when {
            e.key == Key.N && e.isCtrlPressed && !e.isAltPressed && !e.isShiftPressed -> {
                model.openNew()
                true
            }
            e.key == Key.F && e.isCtrlPressed && !e.isAltPressed && !e.isShiftPressed -> {
                findFocus.requestFocus()
                true
            }
            e.key == Key.Escape && st.find.isNotEmpty() -> {
                model.setFind("")
                true
            }
            !(rootFocused || findFocused) -> false
            e.key == Key.DirectionDown || e.key == Key.DirectionUp -> {
                val ids = rows()
                if (ids.isNotEmpty()) {
                    val at = ids.indexOf(st.openId)
                    val next = when {
                        at < 0 -> 0
                        e.key == Key.DirectionDown -> minOf(at + 1, ids.lastIndex)
                        else -> maxOf(at - 1, 0)
                    }
                    model.open(ids[next])
                }
                true
            }
            (e.key == Key.Enter || e.key == Key.NumPadEnter) && (st.openId == null || st.finding && st.openId !in rows()) -> {
                rows().firstOrNull()?.let(model::open)
                true
            }
            else -> false
        }
    }

    Box(
        Modifier
            .testTag("places-screen")
            .fillMaxSize()
            .background(p.bg)
            .then(frame.origin)
            .onPreviewKeyEvent(::onKey)
            .keepsKeys(rootFocus)
            .onFocusChanged { rootFocused = it.isFocused }
            .takesKeys(marked = rows().contains(openId)),
    ) {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = sizeToken("target"))
                    .padding(start = spaceToken("s"), end = spaceToken("gutter"), top = spaceToken("s"), bottom = spaceToken("s")),
                horizontalArrangement = Arrangement.spacedBy(spaceToken("xs")),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Tip(s.keyEscape) { IconButton(LineIcons.back, s.backToSearch, { nav.back() }, testTag = "places-back") }
                BasicText(s.placesTitle, Modifier.testTag("places-title").weight(1f).semantics { heading() }, style = type("title", p.ink))
                Tip(s.keyNewTag) {
                    ActionButton(
                        s.newPlace, model::openNew, testTag = "place-new", kind = ButtonKind.Secondary,
                        modifier = frame.anchored("place-new"), icon = LineIcons.plus,
                    )
                }
            }
            Row(Modifier.weight(1f).fillMaxWidth()) {
                Column(Modifier.weight(1f).fillMaxHeight()) {
                    Box(Modifier.widthIn(max = sizeToken("content")).padding(horizontal = spaceToken("gutter"), vertical = spaceToken("s"))) {
                        // As Search's field: its key shows on the pointer only.
                        Tip(s.keyFind, onFocus = false) {
                            PlacesFind(model, state, Modifier.focusRequester(findFocus).onFocusChanged { findFocused = it.isFocused })
                        }
                    }
                    Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberPlacesScroll(state.find)).padding(bottom = spaceToken("l"))) {
                        if (state.empty) EmptyState(s.noPlacesTitle, s.noPlacesBody) else PlacesList(state, ::openRow, openId, keys = rootFocused && keyboard.last)
                    }
                    PlacesFoot(
                        state,
                        Modifier.widthIn(max = sizeToken("content")).padding(horizontal = spaceToken("gutter"), vertical = spaceToken("s")),
                    )
                }
                if (page != null) {
                    key(page) {
                        PlacePane(
                            page, pages.photoBytes, model::open, pages.openItem, { model.open(null) }, frame, paneFields,
                            onMarkItems = { pages.openRegions(page.placeId) }, covered = state.newOpen,
                        )
                    }
                } else if (!state.empty) {
                    EmptyPane()
                }
            }
        }

        if (state.newOpen) {
            Box(Modifier.matchParentSize().pointerInput(Unit) { detectTapGestures { closeNew() } })
            Panel(
                title = s.newPlace,
                onClose = closeNew,
                modifier = Modifier
                    .anchoredPanel(frame.anchors["place-new"] ?: Rect.Zero, frame.bounds)
                    .testTag("places-panel")
                    .semantics { paneTitle = s.newPlace }
                    .pointerInput(Unit) { detectTapGestures { } },
                width = sizeToken("panel"),
                closeTip = s.keyEscape,
                titleTag = "pop-title",
            ) {
                NewPlaceBody(model, state, newFocus) { model.open(it) }
            }
            UnsavedQuestion(leavingNew, wide = true) { newFocus.requestFocus() }
        }

        if (page != null) PlaceOverlays(page, frame, leaving, pages.photoBytes, pages.openItem)
    }
}

/** The pane while no place is open (`place-pane-empty`): "Pick a place to see it here." */
@Composable
private fun EmptyPane() {
    val p = LocalPalette.current
    Box(
        Modifier.testTag("place-pane-empty").width(sizeToken("pane")).fillMaxHeight()
            .startBar(sizeToken("rule"), p.rule).padding(spaceToken("gutter")),
        contentAlignment = Alignment.TopStart,
    ) {
        BasicText(LocalStrings.current.pickPlace, style = type("meta", p.sub))
    }
}
