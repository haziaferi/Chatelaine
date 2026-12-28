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
 * The results' list, whose first entry on a [crowded] screen is the screen's own head: as other [words] are searched for,
 * it starts at what was found, for which there would else be no room beside the keyboard; the head is a scroll away.
 */
@Composable
internal fun rememberResultsList(crowded: Boolean, words: List<String>): LazyListState {
    val list = rememberLazyListState()
    // Kept while the screen is away: back on it, the list stays where it was.
    var shown by rememberSaveable { mutableStateOf(words.joinToString(" ")) }
    LaunchedEffect(words) {
        val now = words.joinToString(" ")
        if (crowded && now != shown) list.scrollToItem(if (now.isEmpty()) 0 else 1)
        shown = now
    }
    return list
}
