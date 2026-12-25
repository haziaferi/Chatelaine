package com.hazia.chatelaine.ui.place

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.hazia.chatelaine.ui.components.ActionButton
import com.hazia.chatelaine.ui.components.ButtonKind
import com.hazia.chatelaine.ui.components.LineIcons
import com.hazia.chatelaine.ui.components.PickRow
import com.hazia.chatelaine.ui.components.spaceToken
import com.hazia.chatelaine.ui.i18n.LocalStrings
import com.hazia.chatelaine.ui.theme.LocalPalette

/**
 * The places of a move picker (R29), one place or item at a time or several: a row each (`move-N`), indented `space-l`
 * a level, a match of the text typed by its path; the one [picked] is filled. [note] is what a row that is no target
 * says ("now", "This place"), greyed.
 */
@Composable
internal fun PlaceRows(rows: List<MoveRow>, picked: String?, onPick: (String) -> Unit, note: (MoveKind) -> String? = { null }) {
    val p = LocalPalette.current
    rows.forEachIndexed { i, row ->
        val fill = if (picked == row.place.id) Modifier.background(p.selected) else Modifier
        PickRow(
            if (row.place.isSite) LineIcons.house else LineIcons.pin, row.label, { onPick(row.place.id) }, testTag = "move-$i",
            modifier = Modifier.padding(start = spaceToken("l") * row.depth).then(fill),
            count = note(row.kind), enabled = row.kind == MoveKind.Target,
        )
    }
}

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
