package com.hazia.chatelaine.ui.components

import androidx.compose.runtime.Composable

/**
 * [content] with a tooltip [text] (Windows: a shortcut, such as "Ctrl+A"), shown while the pointer rests on it; none
 * while [text] is null, and none on the phone, which has no pointer to rest.
 */
@Composable
expect fun Tip(text: String?, content: @Composable () -> Unit)
