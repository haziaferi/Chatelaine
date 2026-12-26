package com.hazia.chatelaine.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import com.hazia.chatelaine.ui.components.FailureBar
import com.hazia.chatelaine.ui.components.LocalKeysElsewhere
import com.hazia.chatelaine.ui.fields.RefusedName
import com.hazia.chatelaine.ui.fields.fieldName
import com.hazia.chatelaine.ui.i18n.LocalStrings
import com.hazia.chatelaine.ui.photo.PhotoAdded
import com.hazia.chatelaine.ui.photo.photoFailedText
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * What failed, or was refused, as its screen was left: that screen never drew it, so the app says it at the foot of the
 * screen now showing (look.md, "A failure after its screen has gone"). Not data classes: the same failure twice is two.
 */
sealed interface LateFailure {
    /** A photo not added, from an item's or a place's page or from the camera. */
    class Photo(val result: PhotoAdded) : LateFailure

    /** A field left with a name another one has. */
    class NameTaken(val refused: RefusedName) : LateFailure

    /** A new field not added, its form closed meanwhile: a field is called [taken] already. */
    class NewFieldTaken(val taken: String) : LateFailure

    /** Changes not saved: those of the place called [name] (its marks too), or with none those of a field. */
    class NotSaved(val name: String?) : LateFailure
}

/** The [LateFailure]s to say, the oldest first, each until it is closed. */
class LateFailures {
    private val _waiting = MutableStateFlow<List<LateFailure>>(emptyList())
    val waiting: StateFlow<List<LateFailure>> = _waiting.asStateFlow()

    internal fun say(failure: LateFailure) = _waiting.update { it + failure }

    fun close(failure: LateFailure) = _waiting.update { it - failure }

    /** The field [defId] has another name now, or is gone: that it keeps the old one is no longer so. */
    internal fun renamed(defId: String) =
        _waiting.update { all -> all.filterNot { it is LateFailure.NameTaken && it.refused.defId == defId } }
}

/**
 * The changes that failed and whose line has not been on the screen yet: what each was to do, with the number of its
 * failure. One leaves once it has been [shown], or [done] after all: asked for again (from a sheet still open, say), it
 * was saved this time. Part of a screen's state, so that a write and a drawing at once agree.
 */
data class Unseen(private val numbers: Map<String, Int> = emptyMap()) {
    val any: Boolean get() = numbers.isNotEmpty()

    internal fun failed(what: String, number: Int): Unseen = Unseen(numbers + (what to number))

    internal fun done(what: String): Unseen = if (what in numbers) Unseen(numbers - what) else this

    /** A line has been on the screen that stands for every failure up to the [upTo]th. */
    internal fun shown(upTo: Int): Unseen = keeping { it > upTo }

    /** The line of the [number]th failure alone has been. */
    internal fun shownOnly(number: Int): Unseen = keeping { it != number }

    private fun keeping(left: (Int) -> Boolean): Unseen =
        if (numbers.values.all(left)) this else Unseen(numbers.filterValues(left))
}

/**
 * How many of its failures a screen has shown. The screen counts them as it draws their line ([drawn]), so one that
 * comes as it is left, after its last drawing, is known not to have been seen, however near the two are. One whose line
 * another line, a sheet or a question hides is not counted either.
 */
internal class Drawn {
    private val _count = MutableStateFlow(0)
    val count: Int get() = _count.value

    fun drawn(failures: Int) = _count.update { maxOf(it, failures) }
}

/**
 * [failure] as the failure bar, with Close: it stays until then, as it is not about the screen above it. It is outside
 * that screen, so while it has the keys (Tab reaches Close) the screen is told not to take them back
 * ([LocalKeysElsewhere]); Esc closes it too. Pressed with the mouse, Close leaves the keys where they are: in a name
 * being typed, or in a question that is open.
 */
@Composable
internal fun LateFailureBar(failure: LateFailure, onClose: () -> Unit, modifier: Modifier) {
    val s = LocalStrings.current
    val text = when (failure) {
        is LateFailure.Photo -> photoFailedText(s, failure.result)
        is LateFailure.NameTaken -> s.fieldNameKept(fieldName(failure.refused.name), fieldName(failure.refused.taken))
        is LateFailure.NewFieldTaken -> s.fieldNameTaken(fieldName(failure.taken))
        is LateFailure.NotSaved -> failure.name?.let(s::itemSaveFailedNamed) ?: s.itemActionFailed
    }
    val elsewhere = LocalKeysElsewhere.current
    // A new bar for each, so that each is read out.
    key(failure) {
        // Closed while it has the keys: they go back to the screen.
        DisposableEffect(Unit) { onDispose { elsewhere.value = false } }
        val pressed = remember { Pressed() }
        Box(
            Modifier
                .onFocusChanged { elsewhere.value = it.hasFocus }
                .onKeyEvent { e -> (e.type == KeyEventType.KeyDown && e.key == Key.Escape).also { if (it) onClose() } }
                .focusProperties { canFocus = !pressed.now }
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) pressed.now = awaitPointerEvent(PointerEventPass.Initial).changes.any { it.pressed }
                    }
                },
        ) {
            FailureBar(
                text, modifier, textTag = "late-failed-text", iconTag = "late-failed-icon",
                actionLabel = s.close, onAction = onClose, actionTag = "late-failed-close",
            )
        }
    }
}

/** Whether a mouse button or a finger is down on the bar: read as something in it asks for the keys, so no state. */
private class Pressed {
    var now = false
}
