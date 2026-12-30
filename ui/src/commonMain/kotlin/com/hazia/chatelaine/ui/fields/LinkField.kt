package com.hazia.chatelaine.ui.fields

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import com.hazia.chatelaine.data.searchWords
import com.hazia.chatelaine.ui.components.ActionButton
import com.hazia.chatelaine.ui.components.ButtonKind
import com.hazia.chatelaine.ui.components.Icon
import com.hazia.chatelaine.ui.components.IconButton
import com.hazia.chatelaine.ui.components.LineIcons
import com.hazia.chatelaine.ui.components.PickRow
import com.hazia.chatelaine.ui.components.PickerHeading
import com.hazia.chatelaine.ui.components.SearchField
import com.hazia.chatelaine.ui.components.bottomRule
import com.hazia.chatelaine.ui.components.focusRing
import com.hazia.chatelaine.ui.components.rememberSource
import com.hazia.chatelaine.ui.components.sizeToken
import com.hazia.chatelaine.ui.components.spaceToken
import com.hazia.chatelaine.ui.components.treePaths
import com.hazia.chatelaine.ui.components.type
import com.hazia.chatelaine.ui.i18n.LocalStrings
import com.hazia.chatelaine.ui.place.FieldRow
import com.hazia.chatelaine.ui.theme.LocalPalette
import com.hazia.chatelaine.ui.components.WithEnd

/** What the page does for a link field: open a link, take one off, and open the picker, whose button gets [pickModifier]. */
internal class LinkActions(
    val onOpen: (LinkTarget) -> Unit,
    val onRemove: (LinkTarget) -> Unit,
    val onPick: () -> Unit,
    val pickModifier: Modifier = Modifier,
)

/**
 * A link field's links (fields.md decision 10), the page's field [i]: a row each (`link-I-N`), which opens it, with ✕
 * (`-remove`) to take it off; then Add link… (`link-add-I`), or Change… (`link-change-I`) when the one it takes is there;
 * [pickFocus] goes on that button.
 */
@Composable
internal fun LinkRows(row: FieldRow, i: Int, actions: LinkActions, pickFocus: Modifier = Modifier) {
    val p = LocalPalette.current
    val s = LocalStrings.current
    row.links.forEachIndexed { n, target ->
        val source = rememberSource()
        Row(
            Modifier.testTag("link-$i-$n").fillMaxWidth().heightIn(min = sizeToken("target"))
                .bottomRule(sizeToken("rule"), p.rule)
                .focusRing(source, RectangleShape)
                .clickable(interactionSource = source, indication = null, role = Role.Button) { actions.onOpen(target) }
                .padding(start = spaceToken("xs"), top = spaceToken("s"), bottom = spaceToken("s")),
            horizontalArrangement = Arrangement.spacedBy(spaceToken("m")),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Read too: an item's name and line can be the same as a place's.
            if (target.isPlace) Icon(placeIcon(target), Modifier.semantics { contentDescription = s.placeLabel }, color = p.sub)
            WithEnd(
                {
                    Row(horizontalArrangement = Arrangement.spacedBy(spaceToken("m")), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            LineIcons.x, s.removeTagNamed(target.name), { actions.onRemove(target) }, testTag = "link-$i-$n-remove", tint = p.sub,
                        )
                        Icon(LineIcons.chevron, color = p.sub)
                    }
                },
                Modifier.weight(1f), under = Alignment.End,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(spaceToken("xs"))) {
                    BasicText(target.name, style = type("name", p.ink))
                    val detail = target.detail(s)
                    if (detail.isNotEmpty()) {
                        val said = target.detail(s, spoken = true)
                        BasicText(
                            detail, Modifier.testTag("link-$i-$n-meta").clearAndSetSemantics { text = AnnotatedString(said) },
                            style = type("meta", p.sub),
                        )
                    }
                }
            }
        }
    }
    val change = !row.def.multi && row.links.isNotEmpty()
    ActionButton(
        if (change) s.changeLink else s.addLink, actions.onPick, testTag = if (change) "link-change-$i" else "link-add-$i",
        kind = ButtonKind.Secondary, modifier = Modifier.padding(top = spaceToken("s"), bottom = spaceToken("m")).then(actions.pickModifier).then(pickFocus),
        icon = if (change) null else LineIcons.plus, keysName = "link-pick-button-$i",
    )
}

private fun placeIcon(target: LinkTarget) = if (target.isSite) LineIcons.house else LineIcons.pin

/**
 * The link picker's list (fields.md decision 10): the field (`link-find`), then the items in the same place and every
 * place, or what is found for the text typed, items first (`link-pick-N`, through both). What cannot be picked is
 * greyed with the reason. Enter on the field or on the row picked does what Link it does ([onConfirm]).
 */
@Composable
internal fun LinkBody(picker: LinkPicker, focusModifier: Modifier, onConfirm: () -> Unit) {
    val p = LocalPalette.current
    val s = LocalStrings.current
    val state by picker.state.collectAsState()
    val enter = Modifier.onPreviewKeyEvent { e ->
        val plain = !e.isCtrlPressed && !e.isAltPressed && !e.isShiftPressed
        val acts = plain && (e.key == Key.Enter || e.key == Key.NumPadEnter) && picker.state.value.pick != null
        if (acts && e.type == KeyEventType.KeyDown) onConfirm()
        acts
    }
    SearchField(
        state.text, picker::setText, focusModifier.then(enter), testTag = "link-find", placeholder = s.searchPlaceholder,
        icon = LineIcons.find, label = s.linkFindSpoken,
    )
    val words = searchWords(state.shownFor.orEmpty())

    @Composable
    fun row(row: LinkRow, n: Int, spoken: String = row.label) {
        val picked = state.pick == row.target.id
        PickRow(
            if (row.target.isPlace) placeIcon(row.target) else null, row.label, { picker.pick(row.target.id) }, testTag = "link-pick-$n",
            modifier = Modifier.padding(start = spaceToken("l") * row.depth).then(if (picked) enter else Modifier),
            count = when (row.kind) {
                LinkKind.Target -> null
                LinkKind.Linked -> s.linkedAlready
                LinkKind.Self -> s.linkSelf(row.target.isPlace)
            },
            enabled = row.kind == LinkKind.Target, picked = picked,
            sub = if (row.target.isPlace) null else row.target.detail(s, withPlace = state.searched),
            subSpoken = if (row.target.isPlace) null else row.target.detail(s, withPlace = state.searched, spoken = true),
            words = words, spoken = spoken,
        )
    }
    if (state.items.isNotEmpty()) {
        PickerHeading(
            if (state.searched) s.itemsHeading else s.inThisPlace,
            Modifier.testTag(if (state.searched) "link-items" else "link-here"),
        )
        state.items.forEachIndexed { n, r -> row(r, n) }
    }
    if (state.places.isNotEmpty()) {
        PickerHeading(
            if (state.searched) s.placesHeading(sites = false) else s.allPlaces,
            Modifier.testTag("link-places"),
        )
        val spoken = treePaths(state.places, { it.depth }, { it.label })
        state.places.forEachIndexed { n, r -> row(r, state.items.size + n, spoken[n]) }
    }
    if (state.nothingFound) {
        BasicText(
            s.linkNothing(state.shownFor.orEmpty().trim()), Modifier.testTag("link-none").padding(vertical = spaceToken("l")),
            style = type("body", p.ink),
        )
    }
}

/** The link picker's foot: Link it (`link-confirm`), once a row is picked. */
@Composable
internal fun LinkFoot(picker: LinkPicker, onConfirm: () -> Unit) {
    val state by picker.state.collectAsState()
    ActionButton(
        LocalStrings.current.linkIt, onConfirm, testTag = "link-confirm", kind = ButtonKind.Primary, enabled = state.pick != null,
        modifier = Modifier.fillMaxWidth(),
    )
}
