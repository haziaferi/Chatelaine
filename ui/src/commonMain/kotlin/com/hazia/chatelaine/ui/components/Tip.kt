package com.hazia.chatelaine.ui.components

import androidx.compose.runtime.Composable

/**
 * [content] with a tooltip [text] (Windows: a shortcut, such as "Ctrl+A"), shown while the pointer rests on it, and,
 * when [onFocus], while it holds the keyboard focus (buttons and boxes; never a text field, whose tip would cover what
 * is typed and what it finds). None while [text] is null, and none on the phone, which has no pointer to rest.
 */
@Composable
expect fun Tip(text: String?, onFocus: Boolean = true, content: @Composable () -> Unit)
