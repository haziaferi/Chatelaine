package com.hazia.chatelaine.ui.theme

import androidx.compose.runtime.Composable
import com.hazia.chatelaine.ui.i18n.Strings

/** Android's own menu, in the language Android has for the app (R18). */
@Composable
internal actual fun TextMenuIn(strings: Strings, content: @Composable () -> Unit) = content()
