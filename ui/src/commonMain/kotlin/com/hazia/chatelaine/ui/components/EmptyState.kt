package com.hazia.chatelaine.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.hazia.chatelaine.ui.theme.LocalPalette

/**
 * An empty state: [title] in `name` type (`empty-title`), [body], if any, in `meta` `colour-sub` (`empty-body`), and an
 * optional [action] under them, such as "Clear search" (`clear-search`, a ghost button).
 */
@Composable
fun EmptyState(
    title: String,
    body: String?,
    modifier: Modifier = Modifier,
    titleTag: String = "empty-title",
    bodyTag: String = "empty-body",
    action: (@Composable () -> Unit)? = null,
) {
    val p = LocalPalette.current
    Column(
        modifier.fillMaxWidth().padding(horizontal = spaceToken("gutter"), vertical = spaceToken("l")),
        verticalArrangement = Arrangement.spacedBy(spaceToken("s")),
    ) {
        BasicText(title, Modifier.testTag(titleTag), style = type("name", p.ink))
        if (body != null) BasicText(body, Modifier.testTag(bodyTag), style = type("meta", p.sub))
        action?.invoke()
    }
}
