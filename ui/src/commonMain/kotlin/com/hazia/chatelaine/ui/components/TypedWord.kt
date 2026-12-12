package com.hazia.chatelaine.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import com.hazia.chatelaine.ui.i18n.LocalStrings
import com.hazia.chatelaine.ui.theme.LocalPalette

/**
 * Whether [typed] is the delete question's [word] (place.md decision 9, R152): capitals and the spaces around it are
 * not checked.
 */
fun wordTyped(typed: String, word: String): Boolean = typed.trim().equals(word.trim(), ignoreCase = true)

/**
 * The typed-word part of a delete that cannot be undone (places, sites, tags): "Type DELETE to go ahead." and its
 * field (`<stem>-type-label`, `<stem>-type`); [word] is the word asked for, in the app's language. The field takes the focus as the question opens (the phone's keyboard
 * comes up with it); Enter confirms ([onConfirm]) only once the word is in. Capitals on, no autocorrect.
 */
@Composable
fun TypedWordField(
    value: String,
    onValue: (String) -> Unit,
    onConfirm: () -> Unit,
    word: String = LocalStrings.current.deleteWord,
    stem: String = "delete",
    modifier: Modifier = Modifier,
) {
    val s = LocalStrings.current
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val confirm = { if (wordTyped(value, word)) onConfirm() }
    Column(modifier.fillMaxWidth()) {
        BasicText(
            s.typeWord(word),
            Modifier.testTag("$stem-type-label").padding(top = spaceToken("l")),
            style = type("body", LocalPalette.current.ink),
        )
        SearchField(
            value,
            onValue,
            Modifier
                .fillMaxWidth()
                .padding(top = spaceToken("xs"))
                .focusRequester(focus)
                // A hardware Enter (Windows) acts as the keyboard's action key; it never makes a new line.
                .onPreviewKeyEvent { e ->
                    val enter = e.key == Key.Enter || e.key == Key.NumPadEnter
                    if (enter && e.type == KeyEventType.KeyDown) confirm()
                    enter
                },
            testTag = "$stem-type",
            placeholder = "",
            icon = null,
            label = s.typeWord(word),
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Characters,
                autoCorrectEnabled = false,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(onDone = { confirm() }),
        )
    }
}
