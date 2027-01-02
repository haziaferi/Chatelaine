package com.hazia.chatelaine.ui

import com.hazia.chatelaine.ui.components.Keyboard
import com.hazia.chatelaine.ui.components.LocalKeyboard
import com.hazia.chatelaine.ui.components.watchedBy
import com.hazia.chatelaine.ui.fields.FieldOn
import com.hazia.chatelaine.ui.fields.FieldsScreen
import com.hazia.chatelaine.ui.fields.LocalNewField
import com.hazia.chatelaine.ui.trash.TrashScreen
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import com.hazia.chatelaine.ui.camera.CameraScreen
import com.hazia.chatelaine.ui.components.LocalKeysElsewhere
import com.hazia.chatelaine.ui.components.sizeToken
import com.hazia.chatelaine.ui.components.spaceToken
import com.hazia.chatelaine.ui.item.ItemScreen
import com.hazia.chatelaine.ui.photo.LocalOpenCamera
import com.hazia.chatelaine.ui.nav.Route
import com.hazia.chatelaine.ui.place.PlaceScreen
import com.hazia.chatelaine.ui.place.RegionsScreen
import com.hazia.chatelaine.ui.place.photoReader
import com.hazia.chatelaine.ui.places.PlacePages
import com.hazia.chatelaine.ui.places.PlacesScreen
import com.hazia.chatelaine.ui.quickadd.QuickAddScreen
import com.hazia.chatelaine.ui.search.SearchScreen
import com.hazia.chatelaine.ui.search.NoticeBar
import com.hazia.chatelaine.ui.settings.SettingsScreen
import com.hazia.chatelaine.ui.tags.TagItemsScreen
import com.hazia.chatelaine.ui.tags.TagsScreen
import com.hazia.chatelaine.ui.theme.ChatelaineTheme
import com.hazia.chatelaine.ui.theme.LocalPalette
import androidx.compose.runtime.saveable.rememberSaveableStateHolder

/**
 * The app, on both platforms: the theme in the [session]'s language (it changes at once, without a restart), light or
 * [dark] as the system is set, and the screen for the route on top of the navigator. The phone's back and Windows'
 * Esc go back one step once the screen has nothing of its own to close.
 */
@Composable
fun ChatelaineApp(session: AppSession, dark: Boolean = isSystemInDarkTheme()) {
    val language by session.language.collectAsState()
    val stack by session.nav.stack.collectAsState()
    val nav = session.nav
    val photoBytes = remember(session) { photoReader(session.app) }
    // What failed as its screen was left has nowhere else to show: at the foot, under whatever screen is there.
    val late = session.late.waiting.collectAsState().value.firstOrNull()
    // Back on the page a deleted item was opened from (item.md decision 7). Search and Quick add have a bar of their own.
    val gone = session.search.notice.collectAsState().value
        ?.takeIf { stack.last().let { it == session.backFromGone && it != Route.Search && it != Route.QuickAdd } }
    val barBelow = late != null || gone != null
    // An item opens as its own page on the phone; on Windows in Search's pane (item.md W1), back on Search.
    val openItem: (String) -> Unit = { id ->
        if (itemOpensInPane) {
            session.search.showInPane(id, focusName = true)
            while (nav.stack.value.last() != Route.Search) if (!nav.back()) break
        } else {
            nav.open(Route.Item(id))
        }
    }
    // A place opens as its own page on the phone; on Windows in Places' pane (places.md decision 6).
    val openPlace: (String) -> Unit = { id ->
        if (itemOpensInPane) {
            session.places.open(id)
            nav.open(Route.Places)
        } else {
            nav.open(Route.Place(id))
        }
    }
    // Each page of the stack keeps where it was scrolled to while another shows on top of it, until it leaves the stack.
    val kept = rememberSaveableStateHolder()
    val pages = pageKeys(stack)
    val known = remember { mutableSetOf<String>() }
    LaunchedEffect(pages) {
        known.filter { it !in pages }.forEach(kept::removeState)
        known.clear()
        known += pages
    }
    // Places left for good, also from a screen over it: what was typed to find a place goes.
    val inPlaces = Route.Places in stack
    LaunchedEffect(inPlaces) { if (!inPlaces) session.places.setFind("") }
    // "New field…" on an item's or a place's Add field: the Fields screen's new field for it (fields.md decision 4).
    val newField: (FieldOn) -> Unit = { on ->
        session.fields.startNew(on)
        nav.open(Route.Fields)
    }
    // The phone's camera (camera.md); Windows has none (R21), so its pages offer the file picker instead.
    val openCamera: ((Route.Camera) -> Unit)? = if (itemOpensInPane) null else { route -> nav.open(route) }
    val elsewhere = remember { mutableStateOf(false) }
    val keyboard = remember { Keyboard() }
    ChatelaineTheme(language, dark) { CompositionLocalProvider(
        LocalNewField provides newField, LocalOpenCamera provides openCamera, LocalKeysElsewhere provides elsewhere, LocalKeyboard provides keyboard,
    ) {
        SystemBack(enabled = stack.size > 1) { nav.back() }
        val onEsc = unhandledEsc { nav.back() }
        Column(
            Modifier
                .fillMaxSize()
                .background(LocalPalette.current.bg)
                .watchedBy(keyboard)
                // Reached when the screen did not take the Esc itself (a panel to close, a selection to clear).
                .onKeyEvent { e -> e.type == KeyEventType.KeyDown && e.key == Key.Escape && onEsc() },
        ) {
            // With a bar there, it and not the screen keeps clear of the system's bar (or the keyboard) below.
            val foot = WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)
            Box(Modifier.weight(1f).fillMaxWidth().then(if (barBelow) Modifier.consumeWindowInsets(foot) else Modifier)) {
            kept.SaveableStateProvider(pages.last()) { when (val top = stack.last()) {
                Route.Search -> SearchScreen(session.search, nav, session, session, openPlace)
                Route.QuickAdd -> {
                    val model = session.quickAdd()
                    QuickAddScreen(model, nav, session.search.notice, session.search::undoDelete)
                    // The visit ends when its route leaves the stack (not for a rotation or the Item page on top);
                    // by its own model, so a newer visit is never ended by an older screen.
                    DisposableEffect(model) {
                        onDispose {
                            if (Route.QuickAdd !in nav.stack.value) {
                                // A pending save that fails brings the screen back, with its bar and the name.
                                session.endQuickAdd(model, reopen = true)
                            }
                        }
                    }
                }
                is Route.Item -> if (itemOpensInPane) {
                    // Windows has no Item screen (item.md W1): the item shows in Search's pane instead.
                    LaunchedEffect(top) {
                        session.search.showInPane(top.id, focusName = true)
                        if (nav.stack.value.lastOrNull() == top) nav.back()
                    }
                } else {
                    val model = session.itemPage(top.id)
                    ItemScreen(model, nav)
                    // The page ends when its route leaves the stack (not for a rotation), its drafts saved first.
                    DisposableEffect(model) {
                        onDispose { if (top !in nav.stack.value) session.closeItemPage(top.id) }
                    }
                }
                Route.Tags -> TagsScreen(session.tags, nav, session.search)
                is Route.TagItems -> {
                    val model = session.tagItems(top.tagId)
                    TagItemsScreen(model, nav)
                    // Its picks end when its route leaves the stack (not for a rotation).
                    DisposableEffect(model) { onDispose { if (top !in nav.stack.value) session.closeTagItems(model) } }
                }
                Route.Settings -> SettingsScreen(session.settingsScreen, nav)
                Route.Trash -> TrashScreen(session.trash, nav, wide = itemOpensInPane, openItem = openItem)
                Route.Fields -> FieldsScreen(session.fields, nav) { id, isPlace ->
                    if (isPlace) openPlace(id) else openItem(id)
                }
                Route.Places -> PlacesScreen(
                    session.places, nav,
                    PlacePages(session::placePage, session::closePlacePage, photoBytes, openItem) { nav.open(Route.Regions(it)) },
                )
                is Route.Place -> {
                    val model = session.placePage(top.id)
                    PlaceScreen(model, photoBytes, { nav.open(Route.Place(it)) }, openItem, { nav.open(Route.Regions(top.id)) }) { nav.back() }
                    // The page ends when its route leaves the stack (not for a rotation), its drafts saved first.
                    DisposableEffect(model) { onDispose { if (top !in nav.stack.value) session.closePlacePage(model) } }
                }
                is Route.Regions -> {
                    val model = session.regions(top.placeId)
                    RegionsScreen(model, photoBytes, openItem) { if (nav.stack.value.lastOrNull() == top) nav.back() }
                    // The screen ends when its route leaves the stack (not for a rotation).
                    DisposableEffect(model) { onDispose { if (top !in nav.stack.value) session.closeRegions(model) } }
                }
                is Route.Camera -> {
                    val model = session.camera(top)
                    CameraScreen(model) { if (nav.stack.value.lastOrNull() == top) nav.back() }
                    // The camera ends when its route leaves the stack (not for a rotation, which keeps the shot).
                    DisposableEffect(model) { onDispose { if (top !in nav.stack.value) session.closeCamera(model) } }
                }
            } }
            }
            if (barBelow) {
                Column(
                    Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
                        .widthIn(max = sizeToken("content")).padding(horizontal = spaceToken("gutter"), vertical = spaceToken("s")),
                    verticalArrangement = Arrangement.spacedBy(spaceToken("s")),
                ) {
                    if (gone != null) NoticeBar(gone, session.search::undoDelete, textTag = "gone-text", actionTag = "gone-undo")
                    if (late != null) LateFailureBar(late, { session.late.close(late) }, Modifier)
                }
            }
        }
    } }
}

/** A key for each page of [stack], its own also when a route is in it twice (a place opened from its own item). */
private fun pageKeys(stack: List<Route>): List<String> {
    val seen = HashMap<Route, Int>()
    return stack.map { route ->
        val n = seen.getOrElse(route) { 0 } + 1
        seen[route] = n
        "$route $n"
    }
}
