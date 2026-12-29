package com.hazia.chatelaine.ui.places

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.hazia.chatelaine.ui.SystemBack
import com.hazia.chatelaine.ui.components.ActionButton
import com.hazia.chatelaine.ui.components.ButtonKind
import com.hazia.chatelaine.ui.components.EmptyState
import com.hazia.chatelaine.ui.components.IconButton
import com.hazia.chatelaine.ui.components.LineIcons
import com.hazia.chatelaine.ui.components.Sheet
import com.hazia.chatelaine.ui.components.sizeToken
import com.hazia.chatelaine.ui.components.spaceToken
import com.hazia.chatelaine.ui.components.topRule
import com.hazia.chatelaine.ui.components.type
import com.hazia.chatelaine.ui.i18n.LocalStrings
import com.hazia.chatelaine.ui.nav.Navigator
import com.hazia.chatelaine.ui.nav.Route
import com.hazia.chatelaine.ui.theme.LocalPalette
import com.hazia.chatelaine.ui.components.Leaving
import com.hazia.chatelaine.ui.components.UnsavedQuestion

/**
 * The phone layout (docs/design/places.md): "Places" with back, the sites and places, and New place in the dock at
 * the foot (Search's). A row opens the Place page. New place is Search's bottom sheet. A place deleted on another
 * device leaves its notice at the foot for its time (place.md decision 11).
 */
@Composable
internal actual fun PlacesLayout(model: PlacesModel, nav: Navigator, pages: PlacePages) {
    val state by model.state.collectAsState()
    val p = LocalPalette.current
    val s = LocalStrings.current
    val leaving = remember(state.newOpen) { Leaving() }
    val closeNew = { leaving.leave(model.unsaved, model::closeNew) }
    SystemBack(enabled = state.newOpen, closeNew)

    Box(Modifier.testTag("places-screen").fillMaxSize().background(p.bg)) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = sizeToken("target"))
                    .padding(start = spaceToken("s"), end = spaceToken("s"), top = spaceToken("s"), bottom = spaceToken("s")),
                horizontalArrangement = Arrangement.spacedBy(spaceToken("xs")),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(LineIcons.back, s.back, { nav.back() }, testTag = "places-back")
                BasicText(s.placesTitle, Modifier.testTag("places-title").weight(1f).semantics { heading() }, style = type("title", p.ink))
            }
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = spaceToken("l"))) {
                if (state.empty) {
                    EmptyState(s.noPlacesTitle, s.noPlacesBody)
                } else {
                    PlacesList(state, { nav.open(Route.Place(it)) })
                }
            }
            PlacesFoot(state, Modifier.padding(horizontal = spaceToken("gutter"), vertical = spaceToken("s")))
            Row(
                Modifier.fillMaxWidth().topRule(sizeToken("rule"), p.rule)
                    .padding(horizontal = spaceToken("gutter"), vertical = spaceToken("s")),
                horizontalArrangement = Arrangement.End,
            ) {
                ActionButton(s.newPlace, model::openNew, testTag = "place-new", kind = ButtonKind.Secondary, icon = LineIcons.plus)
            }
        }

        if (state.newOpen) {
            val focus = remember { FocusRequester() }
            Sheet(s.newPlace, closeNew) { NewPlaceBody(model, state, focus) {} }
            UnsavedQuestion(leaving, wide = false) { focus.requestFocus() }
        }
    }
}
