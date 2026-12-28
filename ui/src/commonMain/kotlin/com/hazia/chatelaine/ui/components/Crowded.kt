package com.hazia.chatelaine.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** The text size from which a screen can be crowded, and the height it then takes, at the usual size, for all to stay. */
private const val LARGE_TEXT = 1.3f
private val ROOM = 360.dp

/**
 * True when a screen [height] tall (with the keyboard up, what is left) has no room, at the person's text size, for
 * everything that otherwise stays in view: its title then scrolls with its list, and what is typed in stays.
 */
@Composable
internal fun crowded(height: Dp): Boolean {
    val scale = LocalDensity.current.fontScale
    return scale >= LARGE_TEXT && height < ROOM * scale
}
