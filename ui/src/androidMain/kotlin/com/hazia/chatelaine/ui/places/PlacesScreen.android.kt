package com.hazia.chatelaine.ui.places

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.layout.onSizeChanged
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
import com.hazia.chatelaine.ui.components.crowded
import com.hazia.chatelaine.ui.components.fieldMin
import com.hazia.chatelaine.ui.components.sizeToken
import com.hazia.chatelaine.ui.components.spaceToken
import com.hazia.chatelaine.ui.components.topRule
import com.hazia.chatelaine.ui.components.type
import com.hazia.chatelaine.ui.i18n.LocalStrings
import com.hazia.chatelaine.ui.nav.Navigator
import com.hazia.chatelaine.ui.nav.Route
import com.hazia.chatelaine.ui.search.FIELD_MIN
import com.hazia.chatelaine.ui.theme.LocalPalette
import com.hazia.chatelaine.ui.components.Leaving
import com.hazia.chatelaine.ui.components.UnsavedQuestion

/**
 * The phone layout (docs/design/places.md): "Places" with back, the sites and places, and "Find a place" beside New place
 * in the dock at the foot (Search's). A row opens the Place page. New place is Search's bottom sheet, and opens the page of
 * the place it adds. A place deleted on another
 * device leaves its notice at the foot for its time (place.md decision 11).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal actual fun PlacesLayout(model: PlacesModel, nav: Navigator, pages: PlacePages) {
    val state by model.state.collectAsState()
    val p = LocalPalette.current
    val s = LocalStrings.current
    val leaving = remember(state.newOpen) { Leaving() }
    val closeNew = { leaving.leave(model.unsaved, model::closeNew) }
    SystemBack(enabled = state.newOpen, closeNew)

    val clearFind = { model.setFind("") }
    SystemBack(enabled = !state.newOpen && state.find.isNotEmpty(), clearFind)

    Box(Modifier.testTag("places-screen").fillMaxSize().background(p.bg)) {
        BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            val crowded = crowded(maxHeight)
            var headHeight by remember { mutableIntStateOf(0) }
            val scroll = rememberPlacesScroll(state.find) { if (crowded) headHeight else 0 }
            val head = @Composable {
                Row(
                    Modifier.fillMaxWidth().onSizeChanged { headHeight = it.height }.heightIn(min = sizeToken("target"))
                        .padding(start = spaceToken("s"), end = spaceToken("s"), top = spaceToken("s"), bottom = spaceToken("s")),
                    horizontalArrangement = Arrangement.spacedBy(spaceToken("xs")),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // As the system's back: the whole list first.
                    IconButton(LineIcons.back, s.back, { if (state.find.isNotEmpty()) clearFind() else nav.back() }, testTag = "places-back")
                    BasicText(s.placesTitle, Modifier.testTag("places-title").weight(1f).semantics { heading() }, style = type("title", p.ink))
                }
            }
            Column(Modifier.fillMaxSize()) {
                if (!crowded) head()
                Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll).padding(bottom = spaceToken("l"))) {
                    if (crowded) head()
                    if (state.empty) {
                        EmptyState(s.noPlacesTitle, s.noPlacesBody)
                    } else {
                        PlacesList(state, { nav.open(Route.Place(it)) })
                    }
                }
                PlacesFoot(state, Modifier.padding(horizontal = spaceToken("gutter"), vertical = spaceToken("s")))
                // As Search's dock: New place goes under a field it would leave too narrow.
                FlowRow(
                    Modifier.fillMaxWidth().topRule(sizeToken("rule"), p.rule)
                        .padding(horizontal = spaceToken("gutter"), vertical = spaceToken("s")),
                    horizontalArrangement = Arrangement.spacedBy(spaceToken("s")),
                    verticalArrangement = Arrangement.spacedBy(spaceToken("s")),
                ) {
                    PlacesFind(model, state, Modifier.weight(1f).widthIn(min = fieldMin(s.findPlace, FIELD_MIN, icon = true)))
                    ActionButton(s.newPlace, model::openNew, testTag = "place-new", kind = ButtonKind.Secondary, icon = LineIcons.plus)
                }
            }
        }

        if (state.newOpen) {
            val focus = remember { FocusRequester() }
            Sheet(s.newPlace, closeNew) {
                NewPlaceBody(model, state, focus) {
                    // Left meanwhile, the new place's page would come up over another screen.
                    if (nav.stack.value.last() == Route.Places) nav.open(Route.Place(it))
                }
            }
            UnsavedQuestion(leaving, wide = false) { focus.requestFocus() }
        }
    }
}
