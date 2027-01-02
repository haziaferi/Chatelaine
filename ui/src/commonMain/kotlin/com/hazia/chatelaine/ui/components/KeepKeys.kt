package com.hazia.chatelaine.ui.components

import androidx.compose.foundation.focusable
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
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
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import com.hazia.chatelaine.ui.theme.LocalPalette

/** True while something of the app's own outside every screen (the line at its foot, `LateFailureBar`) has the focus. */
internal val LocalKeysElsewhere = staticCompositionLocalOf<MutableState<Boolean>> { mutableStateOf(false) }

/**
 * Windows' keyboard: whether a key was pressed last, not the pointer ([last]), and which button has the focus ([remembers]),
 * so that a panel, a question or the photo gives the keys back to the button it was opened from: [opened] as it opens,
 * [back] as it closes. Only when it was opened with the keyboard: after a click the screen has the keys, as it always had.
 * An Enter still held as it closes does nothing more until it is let go: its repeats would press that button.
 */
internal class Keyboard {
    var last by mutableStateOf(false)
    private val buttons = mutableMapOf<String, FocusRequester>()
    private var at: String? = null
    private var from: Pair<String, Any?>? = null
    private var enterDown = false
    private var enterSpent = false

    fun remembers(name: String): Modifier = Modifier.focusRequester(buttons.getOrPut(name) { FocusRequester() }).onFocusChanged {
        if (it.isFocused) at = name else if (at == name) at = null
    }

    /** [on]: what the screen shows as it opens. */
    fun opened(on: Any? = null) {
        from = at?.takeIf { last }?.let { it to on }
    }

    /** Hears every key first; true for one that is spent. */
    fun heard(e: KeyEvent): Boolean {
        val down = e.type == KeyEventType.KeyDown
        if (down) last = true
        if (e.key != Key.Enter && e.key != Key.NumPadEnter) return false
        enterDown = down
        if (!down) enterSpent = false
        return enterSpent
    }

    /** False when there is no such button (any more), or the screen shows something else than it did. */
    fun back(on: Any? = null): Boolean {
        enterSpent = enterDown
        val (name, shown) = from ?: return false
        from = null
        return shown == on && buttons.getValue(name).requestFocus()
    }
}

internal val LocalKeyboard = staticCompositionLocalOf { Keyboard() }

/** Tells [keyboard] what the person uses, from every key and every press of the pointer in the window. */
internal fun Modifier.watchedBy(keyboard: Keyboard): Modifier = onPreviewKeyEvent(keyboard::heard).pointerInput(keyboard) {
    awaitPointerEventScope {
        while (true) if (awaitPointerEvent(PointerEventPass.Initial).type == PointerEventType.Press) keyboard.last = false
    }
}

/**
 * Makes a screen or a pane focusable, for its keys. While it has the focus itself, and the keyboard is in use, the focus
 * ring goes round it; not where something in it is [marked] instead (the open row, which the arrows move from).
 */
@Composable
internal fun Modifier.takesKeys(marked: Boolean = false): Modifier {
    val source = rememberSource()
    return focusRing(source, RectangleShape, shown = !marked && LocalKeyboard.current.last).focusable(interactionSource = source)
}

/**
 * The row of what the pane beside the list shows (Windows): a `size-rule-strong` ink edge at its start; it comes into
 * view as it opens, so the arrows never leave it behind.
 */
@Composable
internal fun Modifier.openRow(open: Boolean): Modifier {
    val view = remember { BringIntoViewRequester() }
    var was by remember { mutableStateOf(open) }
    LaunchedEffect(open) {
        // Not one open from the start: back on the screen, the list stays where it was.
        if (open && !was) view.bringIntoView()
        was = open
    }
    val marked = if (open) startBar(sizeToken("rule-strong"), LocalPalette.current.ink) else this
    return marked.bringIntoViewRequester(view)
}

/** In a text field of several lines Tab moves on, as everywhere else, and Enter makes a new line. */
@Composable
internal fun Modifier.tabMovesOn(): Modifier {
    val focus = LocalFocusManager.current
    return onPreviewKeyEvent { e ->
        if (e.type != KeyEventType.KeyDown || e.key != Key.Tab || e.isCtrlPressed || e.isAltPressed) return@onPreviewKeyEvent false
        focus.moveFocus(if (e.isShiftPressed) FocusDirection.Previous else FocusDirection.Next)
        true
    }
}

/**
 * A Windows screen's root, which hears its keys through [root]: when what had the focus goes (a row with the button
 * just clicked, a panel or a question closed), the focus comes back to the root, or to what [first] gives it to. Without
 * this it would be nowhere, and no key would do anything until a click or Tab. Not while something outside the screen has
 * it ([LocalKeysElsewhere]): the root takes it once that is gone. The screen makes itself focusable after this modifier.
 */
@Composable
internal fun Modifier.keepsKeys(root: FocusRequester, first: () -> Boolean = { false }): Modifier {
    var had by remember { mutableStateOf(false) }
    var lost by remember { mutableIntStateOf(0) }
    val elsewhere by LocalKeysElsewhere.current
    LaunchedEffect(lost, elsewhere) { if (lost > 0 && !had && !elsewhere && !first()) root.requestFocus() }
    return onFocusChanged {
        if (had && !it.hasFocus) lost++
        had = it.hasFocus
    }.focusRequester(root)
}

/** Enter alone does [act] while [ready]: in a picker, on its field and on the row picked, which would only pick it again. */
internal fun Modifier.enterDoes(ready: () -> Boolean, act: () -> Unit): Modifier = onPreviewKeyEvent { e ->
    val plain = !e.isCtrlPressed && !e.isAltPressed && !e.isShiftPressed
    val acts = plain && (e.key == Key.Enter || e.key == Key.NumPadEnter) && ready()
    if (acts && e.type == KeyEventType.KeyDown) act()
    acts
}
