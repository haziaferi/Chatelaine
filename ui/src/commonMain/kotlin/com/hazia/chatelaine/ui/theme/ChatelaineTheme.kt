package com.hazia.chatelaine.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import com.hazia.chatelaine.ui.i18n.AppLanguage
import com.hazia.chatelaine.ui.i18n.LocalStrings
import com.hazia.chatelaine.ui.i18n.Strings
import com.hazia.chatelaine.ui.i18n.stringsFor

val LocalTokens = staticCompositionLocalOf { Tokens }
val LocalPalette = staticCompositionLocalOf { Tokens.light }

/** The app's theme: the look's tokens, the palette for [dark], and the strings for [language]. No Material theme. */
@Composable
fun ChatelaineTheme(language: AppLanguage, dark: Boolean, content: @Composable () -> Unit) {
    val strings = stringsFor(language)
    CompositionLocalProvider(
        LocalTokens provides Tokens,
        LocalPalette provides if (dark) Tokens.dark else Tokens.light,
        LocalStrings provides strings,
    ) {
        TextMenuIn(strings, content)
    }
}

/** [content] with the menu of its text fields (Cut, Copy, Paste) in the app's language, where the system would not have it so. */
@Composable
internal expect fun TextMenuIn(strings: Strings, content: @Composable () -> Unit)
