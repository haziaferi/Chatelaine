package com.hazia.chatelaine.ui.components

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hazia.chatelaine.ui.search.SearchState

/** The text size from which a screen can be crowded, and the height it then takes, at the usual size, for all to stay. */
private const val LARGE_TEXT = 1.3f
private val ROOM = 360.dp

/**
 * True when a screen [height] tall (with the keyboard up, what is left) has no room, at the person's text size, for
 * everything that otherwise stays in view: part of it then scrolls with the list, and what is typed in stays.
 */
@Composable
internal fun crowded(height: Dp): Boolean {
    val scale = LocalDensity.current.fontScale
    return scale >= LARGE_TEXT && height < ROOM * scale
}

/**
 * The results' list. Another [search] starts at its first result: a list otherwise stays at the item it showed, with those
 * found before it out of view above. On a [crowded] screen the first entry is the screen's own head: other words start
 * after it, for there would else be no room for a result beside the keyboard; the head is a scroll away.
 */
@Composable
internal fun rememberResultsList(crowded: Boolean, search: SearchState): LazyListState {
    val list = rememberLazyListState()
    // Kept while the screen is away: back on it, the list stays where it was.
    var shown by rememberSaveable { mutableStateOf(search.asked) }
    LaunchedEffect(search.asked) {
        if (search.asked == shown) return@LaunchedEffect
        shown = search.asked
        list.scrollToItem(if (crowded && search.resultWords.isNotEmpty()) 1 else 0)
    }
    return list
}
