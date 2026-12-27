package com.hazia.chatelaine.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged

/** True while something of the app's own outside every screen (the line at its foot, `LateFailureBar`) has the focus. */
internal val LocalKeysElsewhere = staticCompositionLocalOf<MutableState<Boolean>> { mutableStateOf(false) }

/**
 * A Windows screen's root, which hears its keys through [root]: when what had the focus goes (a row with the button
 * just clicked, a panel or a question closed), the focus comes back to the root. Without this it would be nowhere, and
 * no key would do anything until a click or Tab. Not while something outside the screen has it ([LocalKeysElsewhere]):
 * the root takes it once that is gone. The screen makes itself focusable after this modifier.
 */
@Composable
internal fun Modifier.keepsKeys(root: FocusRequester): Modifier {
    var had by remember { mutableStateOf(false) }
    var lost by remember { mutableIntStateOf(0) }
    val elsewhere by LocalKeysElsewhere.current
    LaunchedEffect(lost, elsewhere) { if (lost > 0 && !had && !elsewhere) root.requestFocus() }
    return onFocusChanged {
        if (had && !it.hasFocus) lost++
        had = it.hasFocus
    }.focusRequester(root)
}
