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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import com.hazia.chatelaine.ui.i18n.LocalStrings
import com.hazia.chatelaine.ui.theme.LocalPalette

/**
 * A one-line text field over a `size-rule-strong` underline in `colour-accent`, with [icon] (if any) before the text
 * and [placeholder] while empty; [label] is what a screen reader names it. Focused, it shows the build's focus ring, as
 * the buttons do (search.md decision 13: the always-on underline shows no change on focus). Search's field by default
 * (`search-field`, the find icon); the tag picker's (`sheet-field`, `pop-field`) passes the tag icon and no
 * placeholder; Quick add's (`quick-field`) no icon, labelled by its title.
 */
@Composable
fun SearchField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "search-field",
    placeholder: String = LocalStrings.current.searchPlaceholder,
    icon: LineIcon? = LineIcons.find,
    label: String = placeholder,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    val p = LocalPalette.current
    val source = rememberSource()
    val shape = shapeToken("control")
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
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
                    if (value.isEmpty() && placeholder.isNotEmpty()) {
                        BasicText(placeholder, style = type("body", p.sub), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    inner()
                }
            }
        },
    )
}
