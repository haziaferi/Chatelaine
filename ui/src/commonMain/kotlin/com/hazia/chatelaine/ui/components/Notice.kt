package com.hazia.chatelaine.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import com.hazia.chatelaine.ui.i18n.LocalStrings
import com.hazia.chatelaine.ui.theme.LocalPalette

/**
 * The recovery pointer (`recovery-note`), shown while backups wait for a recovery (settings.md decision 9): [text] in
 * `meta` inside a `colour-edge` outline, and a Settings button (`recovery-settings`) that leads to the details.
 */
@Composable
fun Notice(
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
    text: String = LocalStrings.current.recoveryPointer,
) {
    val p = LocalPalette.current
    val shape = shapeToken("control")
    Column(
        modifier
            .testTag("recovery-note")
            .fillMaxWidth()
            .clip(shape)
            .border(sizeToken("rule"), p.edge, shape)
            .padding(start = spaceToken("m"), end = spaceToken("xs"), top = spaceToken("xs"), bottom = spaceToken("xs")),
        verticalArrangement = Arrangement.spacedBy(spaceToken("s")),
    ) {
        BasicText(text, style = type("meta", p.ink))
        NavButton(LocalStrings.current.navSettings, LineIcons.gear, onSettings, testTag = "recovery-settings")
    }
}
