package com.hazia.chatelaine.ui.places

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import com.hazia.chatelaine.ui.components.ActionButton
import com.hazia.chatelaine.ui.components.ButtonKind
import com.hazia.chatelaine.ui.components.CheckBox
import com.hazia.chatelaine.ui.components.FailureBar
import com.hazia.chatelaine.ui.components.Icon
import com.hazia.chatelaine.ui.components.LineIcons
import com.hazia.chatelaine.ui.components.SearchField
import com.hazia.chatelaine.ui.components.UndoBar
import com.hazia.chatelaine.ui.components.bottomRule
import com.hazia.chatelaine.ui.components.focusRing
import com.hazia.chatelaine.ui.components.rememberSource
import com.hazia.chatelaine.ui.components.sizeToken
import com.hazia.chatelaine.ui.components.spaceToken
import com.hazia.chatelaine.ui.components.startBar
import com.hazia.chatelaine.ui.components.type
import com.hazia.chatelaine.ui.i18n.LocalStrings
import com.hazia.chatelaine.ui.item.FieldLabel
import com.hazia.chatelaine.ui.nav.Navigator
import com.hazia.chatelaine.ui.place.InsideRow
import com.hazia.chatelaine.ui.place.PlaceModel
import com.hazia.chatelaine.ui.tags.GroupHeading
import com.hazia.chatelaine.ui.theme.LocalPalette

/**
 * The Places screen (docs/design/places.md): the phone's list in `androidMain`, Windows' list with the open place in
 * a pane beside it (decision 6) in `desktopMain`. [pages] reaches the Place page's model (Windows' pane).
 */
@Composable
fun PlacesScreen(model: PlacesModel, nav: Navigator, pages: PlacePages) {
    PlacesLayout(model, nav, pages)
}

@Composable
internal expect fun PlacesLayout(model: PlacesModel, nav: Navigator, pages: PlacePages)

/**
 * What the Places screen needs from the session for a place's page: its model ([open]), the end of it ([close]), a
 * stored picture's bytes ([photoBytes]), and how an item opens ([openItem]: the Item page on the phone, Search's pane
 * on Windows), and how its marking screen opens ([openRegions], camera.md decision 10).
 */
class PlacePages(
    val open: (String) -> PlaceModel,
    val close: (PlaceModel) -> Unit,
    val photoBytes: (String) -> ByteArray?,
    val openItem: (String) -> Unit,
    val openRegions: (String) -> Unit = {},
)

/** A row's test tag: `place-row-` and the name in lower case, its spaces as dashes (`place-row-home`). */
fun placeRowTag(name: String, prefix: String = "place-row-") = prefix + name.trim().lowercase().replace(Regex("\\s+"), "-")

/**
 * A place's row (place/open, decision 3): the house (a site) or the pin, its name and what it holds, and the ›; at least
 * `size-target` tall over a `colour-rule` rule. [open] (Windows) marks the row of the place shown in the pane.
 */
@Composable
internal fun PlaceListRow(row: InsideRow, onClick: () -> Unit, testTag: String, modifier: Modifier = Modifier, open: Boolean = false) {
    val p = LocalPalette.current
    val s = LocalStrings.current
    val source = rememberSource()
    val pressed by source.collectIsPressedAsState()
    var m = modifier
        .testTag(testTag)
        .fillMaxWidth()
        .heightIn(min = sizeToken("target"))
        .background(if (pressed) p.selected else Color.Transparent)
        .bottomRule(sizeToken("rule"), p.rule)
    if (open) m = m.startBar(sizeToken("rule-strong"), p.ink)
    Row(
        m.focusRing(source, RectangleShape)
            .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick)
            .semantics { if (open) selected = true }
            .padding(start = spaceToken("gutter"), end = spaceToken("s"), top = spaceToken("s"), bottom = spaceToken("s")),
        horizontalArrangement = Arrangement.spacedBy(spaceToken("m")),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(if (row.place.isSite) LineIcons.house else LineIcons.pin)
        Column(Modifier.weight(1f)) {
            BasicText(row.place.name, style = type("name", p.ink))
            BasicText(s.placeCount(row.count.items, row.count.places), style = type("meta", p.sub))
        }
        Icon(LineIcons.chevron, color = p.sub)
    }
}

/** The list (decision 2): "Sites", then "Places"; a section with nothing in it is left out. */
@Composable
internal fun PlacesList(state: PlacesState, onOpen: (String) -> Unit, openId: String? = null) {
    val s = LocalStrings.current
    if (state.sites.isNotEmpty()) {
        GroupHeading(s.sitesHeading, "sites-heading")
        state.sites.forEach { PlaceListRow(it, { onOpen(it.place.id) }, placeRowTag(it.place.name), open = it.place.id == openId) }
    }
    if (state.places.isNotEmpty()) {
        GroupHeading(s.placesHeading, "places-heading")
        state.places.forEach { PlaceListRow(it, { onOpen(it.place.id) }, placeRowTag(it.place.name), open = it.place.id == openId) }
    }
}

/**
 * New place's sheet or panel (decision 4): Name, the site check, what the new place is, and Add place, which does
 * nothing while the name is empty. The keyboard's action key (Windows: Enter) adds. [onAdded] hears the new place's id.
 */
@Composable
internal fun NewPlaceBody(model: PlacesModel, state: PlacesState, focus: FocusRequester, onAdded: (String) -> Unit) {
    val p = LocalPalette.current
    val s = LocalStrings.current
    LaunchedEffect(Unit) { focus.requestFocus() }
    val ready = state.draft.isNotBlank()
    val add: () -> Unit = { if (model.state.value.draft.isNotBlank()) model.launch { add()?.let(onAdded) } }
    FieldLabel(s.newPlaceName, "new-place-label")
    SearchField(
        state.draft,
        model::editDraft,
        Modifier.focusRequester(focus),
        testTag = "new-place-field",
        placeholder = "",
        icon = null,
        label = s.newPlaceName,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { add() }),
    )
    Row(
        Modifier.testTag("new-place-site").fillMaxWidth().heightIn(min = sizeToken("target")).padding(top = spaceToken("s"))
            .clickable(role = Role.Checkbox) { model.setDraftSite(!state.draftSite) },
        horizontalArrangement = Arrangement.spacedBy(spaceToken("xs")),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CheckBox(state.draftSite, { model.setDraftSite(!state.draftSite) }, s.newPlaceSite, testTag = "new-place-site-box")
        BasicText(s.newPlaceSite, Modifier.weight(1f), style = type("body", p.ink))
    }
    BasicText(s.newPlaceWhere(state.draftSite), Modifier.testTag("new-place-where").padding(top = spaceToken("s")), style = type("meta", p.sub))
    ActionButton(
        s.addPlace, add, testTag = "new-place-add", kind = ButtonKind.Primary, enabled = ready,
        modifier = Modifier.fillMaxWidth().padding(top = spaceToken("l"), bottom = spaceToken("s")),
    )
}

/** The screen's foot: a place deleted on another device, or a write that failed. */
@Composable
internal fun PlacesFoot(state: PlacesState, modifier: Modifier) {
    val s = LocalStrings.current
    when {
        state.failed -> FailureBar(s.itemActionFailed, modifier, textTag = "places-failed-text", iconTag = "places-failed-icon")
        // As Search's notice of an item deleted on another device: the undo bar's place, with no Undo.
        state.deletedElsewhere -> UndoBar(s.placeDeletedElsewhere, null, modifier.testTag("place-deleted"))
    }
}
