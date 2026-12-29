package com.hazia.chatelaine.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusTarget
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import com.hazia.chatelaine.ui.SystemBack
import com.hazia.chatelaine.ui.i18n.LocalStrings

/** What was typed in a form and is not saved, as the question before it goes names it (docs/design/look.md, "Leaving with something typed"). */
sealed interface Unsaved {
    /** The [name] of something new. */
    data class Name(val name: String) : Unsaved

    /** Another name typed over [kept]. */
    data class Rename(val kept: String) : Unsaved

    /** The new field's form, [name] blank while it has none. */
    data class Field(val name: String) : Unsaved

    companion object {
        /** [text] as the name of something new; null while it is blank. */
        fun name(text: String): Unsaved? = text.trim().takeIf { it.isNotEmpty() }?.let(::Name)
    }
}

/**
 * Every way out of a form (✕, back, Esc, a tap outside it) goes through [leave]: with something typed there it asks
 * first, and only Delete leaves. Remember it by what is open, so that a form closed by itself takes its question along.
 */
internal class Leaving {
    internal var asked by mutableStateOf<Pair<Unsaved, () -> Unit>?>(null)
        private set

    /** How often the answer was Keep it. */
    internal var kept by mutableIntStateOf(0)
        private set

    val asking: Boolean get() = asked != null

    fun leave(unsaved: Unsaved?, go: () -> Unit) {
        if (unsaved == null) go() else asked = unsaved to go
    }

    fun keep() {
        if (asked != null) kept++
        asked = null
    }

    fun delete() {
        val go = asked?.second
        asked = null
        go?.invoke()
    }

    /**
     * A Windows screen's keys while it asks: Esc keeps, also pressed again before the question has the focus; the rest
     * are the question's own.
     */
    fun onKey(e: KeyEvent): Boolean {
        if (!asking || e.type != KeyEventType.KeyDown || e.key != Key.Escape) return false
        keep()
        return true
    }
}

/**
 * The question of [leaving], over the whole window, while it asks. [now] is what is unsaved at present: a name kept may
 * be renamed on another device meanwhile. [onKept] gives the keys back to the form.
 */
@Composable
internal fun UnsavedQuestion(leaving: Leaving, wide: Boolean, now: Unsaved? = null, onKept: () -> Unit) {
    LaunchedEffect(leaving.kept) { if (leaving.kept > 0) onKept() }
    val (asked, _) = leaving.asked ?: return
    val unsaved = now as? Unsaved.Rename ?: asked
    val s = LocalStrings.current
    // A touched button takes no focus on the phone: left to the field, the keyboard's Add would still save the name.
    // Held here and not only cleared, or Esc on a keyboard would reach nothing.
    val hold = remember { FocusRequester() }
    if (!wide) LaunchedEffect(Unit) { hold.requestFocus() }
    SystemBack(enabled = true, leaving::keep)
    val (title, body) = when (unsaved) {
        is Unsaved.Name -> s.deleteTitle(unsaved.name) to s.nameNotSaved
        is Unsaved.Rename -> s.deleteNewNameTitle to s.nameStays(unsaved.kept)
        is Unsaved.Field -> (if (unsaved.name.isBlank()) s.deleteNewFieldTitle else s.deleteTitle(unsaved.name)) to s.fieldNotSaved
    }
    Box(if (wide) Modifier else Modifier.focusRequester(hold).focusTarget()) {
        QuestionDialog("unsaved", title, body, s.keepIt, s.delete, leaving::keep, leaving::delete, wide)
    }
}
