package com.hazia.chatelaine.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import com.hazia.chatelaine.ui.components.IconButton
import com.hazia.chatelaine.ui.components.LineIcons
import com.hazia.chatelaine.ui.components.spaceToken
import com.hazia.chatelaine.ui.components.type
import com.hazia.chatelaine.ui.i18n.LocalStrings
import com.hazia.chatelaine.ui.item.ItemScreen
import com.hazia.chatelaine.ui.nav.Navigator
import com.hazia.chatelaine.ui.nav.Route
import com.hazia.chatelaine.ui.quickadd.QuickAddScreen
import com.hazia.chatelaine.ui.search.SearchScreen
import com.hazia.chatelaine.ui.tags.TagsScreen
import com.hazia.chatelaine.ui.theme.ChatelaineTheme
import com.hazia.chatelaine.ui.theme.LocalPalette

/**
 * The app, on both platforms: the theme in the [session]'s language (it changes at once, without a restart) and the
 * system's light or dark setting, and the screen for the route on top of the navigator. The phone's back and Windows'
 * Esc go back one step once the screen has nothing of its own to close.
 */
@Composable
fun ChatelaineApp(session: AppSession) {
    val language by session.language.collectAsState()
    val stack by session.nav.stack.collectAsState()
    val nav = session.nav
    ChatelaineTheme(language, isSystemInDarkTheme()) {
        SystemBack(enabled = stack.size > 1) { nav.back() }
        Box(
            Modifier
                .fillMaxSize()
                .background(LocalPalette.current.bg)
                // Reached when the screen did not take the Esc itself (a panel to close, a selection to clear).
                .onKeyEvent { e -> e.type == KeyEventType.KeyDown && e.key == Key.Escape && nav.back() },
        ) {
            val s = LocalStrings.current
            when (val top = stack.last()) {
                Route.Search -> SearchScreen(session.search, nav, session, session)
                Route.QuickAdd -> {
                    val model = session.quickAdd()
                    QuickAddScreen(model, nav, session.search.notice)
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
                Route.Settings -> StandIn(s.navSettings, nav)
            }
        }
    }
}

/**
 * A screen not designed yet (R93: no screen without an approved design): its [title], a back control and one line.
 * Settings shows this until its task builds it.
 */
@Composable
private fun StandIn(title: String, nav: Navigator) {
    val p = LocalPalette.current
    val s = LocalStrings.current
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Column(
        Modifier
            .testTag("placeholder-screen")
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .focusRequester(focus)
            .focusable(),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = spaceToken("xs"), end = spaceToken("gutter"), top = spaceToken("s")),
            horizontalArrangement = Arrangement.spacedBy(spaceToken("xs")),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(LineIcons.x, s.close, { nav.back() }, testTag = "placeholder-back")
            BasicText(title, Modifier.testTag("placeholder-title").weight(1f), style = type("title", p.ink))
        }
        BasicText(
            s.comesLater,
            Modifier.testTag("placeholder-text").padding(horizontal = spaceToken("gutter"), vertical = spaceToken("l")),
            style = type("meta", p.sub),
        )
    }
}
