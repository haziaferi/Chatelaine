package com.hazia.chatelaine.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalLocalization
import androidx.compose.ui.platform.PlatformLocalization
import com.hazia.chatelaine.ui.i18n.Strings

@Composable
internal actual fun TextMenuIn(strings: Strings, content: @Composable () -> Unit) {
    val words = remember(strings) {
        object : PlatformLocalization {
            override val copy = strings.menuCopy
            override val cut = strings.menuCut
            override val paste = strings.menuPaste
            override val selectAll = strings.menuSelectAll
        }
    }
    CompositionLocalProvider(LocalLocalization provides words, content = content)
}
