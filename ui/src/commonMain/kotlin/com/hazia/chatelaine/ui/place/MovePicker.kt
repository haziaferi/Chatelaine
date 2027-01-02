package com.hazia.chatelaine.ui.place

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.hazia.chatelaine.ui.components.ActionButton
import com.hazia.chatelaine.ui.components.ButtonKind
import com.hazia.chatelaine.ui.components.LineIcons
import com.hazia.chatelaine.ui.components.PickRow
import com.hazia.chatelaine.ui.components.SearchField
import com.hazia.chatelaine.ui.components.spaceToken
import com.hazia.chatelaine.ui.components.treePaths
import com.hazia.chatelaine.ui.components.type
import com.hazia.chatelaine.ui.i18n.LocalStrings
import com.hazia.chatelaine.ui.itemOpensInPane
import com.hazia.chatelaine.ui.theme.LocalPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** How many places a move picker offers under "Recent places" (item.md P15). */
internal const val RECENT_PLACES = 3

/**
 * The name a move picker's last row offers a new place by (place.md decision 7): the [text] typed, trimmed; none while
 * nothing is, nor for the place just [made] of it.
 */
internal fun placeToMake(text: String, made: String?): String? = text.trim().takeIf { it.isNotEmpty() && it != made }

/**
 * A move picker (place.md decision 7, R29), one place or item at a time or several: "Find a place"; [top]; the places used
 * last ([recent], `move-earlier-N`), then every place ([rows], `move-N`), under the heading "All places" when [allHeading],
 * indented `space-l` a level, a match of the [text] typed by its path. The one [picked] is lit, with a check. [note] is
 * what a row that is no target says ("now", "This place"), greyed. With [none] there is no place yet, and it says so. The
 * last row (`move-new`) makes a place of the [newName] typed.
 */
@Composable
internal fun MovePicker(
    text: String,
    onText: (String) -> Unit,
    rows: List<MoveRow>,
    picked: String?,
    onPick: (String) -> Unit,
    newName: String?,
    onNew: () -> Unit,
    focusModifier: Modifier = Modifier,
    recent: List<MoveRow> = emptyList(),
    allHeading: Boolean = recent.isNotEmpty(),
    none: Boolean = false,
    note: (MoveKind) -> String? = { null },
    top: @Composable () -> Unit = {},
) {
    val s = LocalStrings.current
    val field = remember { FocusRequester() }
    val scope = rememberCoroutineScope()
    val pause = LocalViewConfiguration.current.doubleTapTimeoutMillis
    // The place just made is listed over the row that made it: the second press of a double one, on the row now there, picks nothing.
    var resting by remember { mutableStateOf(false) }
    val pick: (String) -> Unit = { if (!resting) onPick(it) }
    SearchField(
        text, onText, focusModifier.focusRequester(field), testTag = "move-field", placeholder = s.findPlace,
        icon = LineIcons.find, label = s.findPlace,
    )
    top()
    if (recent.isNotEmpty()) {
        MoveHeading(s.recentPlaces, "move-earlier-heading")
        recent.forEachIndexed { i, row ->
            PickRow(LineIcons.clock, row.label, { pick(row.place.id) }, testTag = "move-earlier-$i", picked = picked == row.place.id)
        }
    }
    if (none) {
        BasicText(
            s.noPlacesTitle, Modifier.testTag("move-none").padding(top = spaceToken("l"), bottom = spaceToken("s")),
            style = type("meta", LocalPalette.current.sub),
        )
    } else if (allHeading) {
        MoveHeading(s.allPlaces, "move-all-heading")
    }
    val spoken = treePaths(rows, { it.depth }, { it.label })
    rows.forEachIndexed { i, row ->
        PickRow(
            if (row.place.isSite) LineIcons.house else LineIcons.pin, row.label, { pick(row.place.id) }, testTag = "move-$i",
            modifier = Modifier.padding(start = spaceToken("l") * row.depth),
            count = note(row.kind), enabled = row.kind == MoveKind.Target, picked = picked == row.place.id, spoken = spoken[i],
        )
    }
    if (newName != null) {
        PickRow(
            LineIcons.plus, s.newPlaceNamed(newName),
            {
                resting = true
                scope.launch {
                    delay(pause)
                    resting = false
                }
                onNew()
                // The row goes, and on Windows the keys with it; the phone's field would bring the keyboard up.
                if (itemOpensInPane) field.requestFocus()
            },
            testTag = "move-new",
        )
    }
}

@Composable
private fun MoveHeading(text: String, tag: String) = BasicText(
    text, Modifier.testTag(tag).padding(top = spaceToken("l"), bottom = spaceToken("xs")).semantics { heading() },
    style = type("meta-strong", LocalPalette.current.sub),
)

/**
 * "Move here", a move picker's one primary button. It goes in the picker's foot, under the places that scroll, as the
 * approved pages draw it: in view however many places there are.
 */
@Composable
internal fun MoveConfirm(enabled: Boolean, onMove: () -> Unit) {
    ActionButton(
        LocalStrings.current.moveHere, onMove, testTag = "move-confirm", kind = ButtonKind.Primary, enabled = enabled,
        modifier = Modifier.fillMaxWidth(),
    )
}
