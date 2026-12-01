package com.hazia.chatelaine.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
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
 * A one-line text field over a `size-rule-strong` underline in `colour-accent`, with [icon] before the text and
 * [placeholder] while empty. Search's field by default (`search-field`, the find icon); the tag picker's
 * (`sheet-field`, `pop-field`) passes the tag icon and no placeholder.
 */
@Composable
fun SearchField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "search-field",
    placeholder: String = LocalStrings.current.searchPlaceholder,
    icon: LineIcon = LineIcons.find,
    label: String = placeholder,
) {
    val p = LocalPalette.current
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier
            .testTag(testTag)
            .fillMaxWidth()
            .heightIn(min = sizeToken("target"))
            .bottomRule(sizeToken("rule-strong"), p.accent)
            .semantics { contentDescription = label },
        singleLine = true,
        textStyle = type("body", p.ink),
        cursorBrush = SolidColor(p.ink),
        decorationBox = { inner ->
            Row(
                Modifier.heightIn(min = sizeToken("target")).padding(horizontal = spaceToken("xs")),
                horizontalArrangement = Arrangement.spacedBy(spaceToken("s")),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(icon, color = p.sub)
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
