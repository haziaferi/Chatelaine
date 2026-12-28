package com.hazia.chatelaine.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.hazia.chatelaine.ui.i18n.LocalStrings
import com.hazia.chatelaine.ui.theme.LocalPalette

/**
 * A one-line text field over a `size-rule-strong` underline in `colour-accent`, with [icon] (if any) before the text
 * and [placeholder] while empty, on as many lines as it needs, the field keeping their height as one types; [label] is what a screen reader names it. Focused, it shows the build's focus ring, as
 * the buttons do (search.md decision 13: the always-on underline shows no change on focus). Search's field by default
 * (`search-field`, the find icon; its label says in full what the short placeholder leaves out); the tag picker's
 * (`sheet-field`, `pop-field`) passes the tag icon and no placeholder; Quick add's (`quick-field`) no icon, labelled by
 * its title.
 */
@Composable
fun SearchField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "search-field",
    placeholder: String = LocalStrings.current.searchPlaceholder,
    icon: LineIcon? = LineIcons.find,
    label: String = if (placeholder == LocalStrings.current.searchPlaceholder) LocalStrings.current.searchSpoken else placeholder,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    val p = LocalPalette.current
    val source = rememberSource()
    val shape = shapeToken("control")
    // The text with its selection. Text set from outside (a page opening, a field cleared) puts the caret at its end,
    // not selected (item.md W3); typing keeps the selection the person makes.
    // Only a change of [value] itself counts: the owner's state may show a keystroke a frame late.
    var field by remember { mutableStateOf(TextFieldValue(value, TextRange(value.length))) }
    var given by remember { mutableStateOf(value) }
    if (value != given) {
        given = value
        if (value != field.text) field = TextFieldValue(value, TextRange(value.length))
    }
    BasicTextField(
        value = field,
        onValueChange = {
            field = it
            if (it.text != value) onValueChange(it.text)
        },
        modifier = modifier
            .testTag(testTag)
            .fillMaxWidth()
            .heightIn(min = sizeToken("target"))
            // No clip: it would round off the underline's ends. The ring draws over the underline.
            .focusRing(source, shape)
            .bottomRule(sizeToken("rule-strong"), p.accent)
            .semantics { contentDescription = label },
        singleLine = true,
        textStyle = type("body", p.ink),
        cursorBrush = SolidColor(p.ink),
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        interactionSource = source,
        decorationBox = { inner ->
            Row(
                Modifier.heightIn(min = sizeToken("target")).padding(horizontal = spaceToken("xs")),
                horizontalArrangement = Arrangement.spacedBy(spaceToken("s")),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (icon != null) Icon(icon, color = p.sub)
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (placeholder.isNotEmpty()) {
                        // A hint the field's name already says is not read a second time.
                        val s = LocalStrings.current
                        val named = label == placeholder || label == s.searchSpoken || label == s.linkFindSpoken
                        BasicText(
                            placeholder,
                            when {
                                value.isNotEmpty() -> Modifier.alpha(0f).clearAndSetSemantics { }
                                named -> Modifier.semantics { hideFromAccessibility() }
                                else -> Modifier
                            },
                            style = type("body", p.sub),
                        )
                    }
                    inner()
                }
            }
        },
    )
}

/** What a field with [hint] in it, and an [icon] before it, needs beside a button: the whole hint on one line, or [least]. */
@Composable
internal fun fieldMin(hint: String, least: Dp = 0.dp, icon: Boolean = false): Dp {
    val words = rememberTextMeasurer().measure(hint, type("body", LocalPalette.current.sub), maxLines = 1).size.width
    val before = if (icon) sizeToken("icon") + spaceToken("s") else 0.dp
    return maxOf(least, with(LocalDensity.current) { words.toDp() } + before + spaceToken("xs") * 2 + 1.dp)
}
