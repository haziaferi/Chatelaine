package com.hazia.chatelaine.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import com.hazia.chatelaine.ui.SystemBack
import com.hazia.chatelaine.ui.components.IconButton
import com.hazia.chatelaine.ui.components.LineIcons
import com.hazia.chatelaine.ui.components.shapeToken
import com.hazia.chatelaine.ui.components.sizeToken
import com.hazia.chatelaine.ui.components.spaceToken
import com.hazia.chatelaine.ui.components.type
import com.hazia.chatelaine.ui.i18n.LocalStrings
import com.hazia.chatelaine.ui.nav.Navigator
import com.hazia.chatelaine.ui.nav.Route
import com.hazia.chatelaine.ui.theme.LocalPalette

/**
 * The phone layout (docs/design/settings.md): "Settings" under a back arrow, then the page, scrolling. Back closes the
 * question first, then returns to Search. Pick a folder, Change folder and Restore a backup… open the system's pickers.
 */
@Composable
internal actual fun SettingsLayout(model: SettingsModel, nav: Navigator) {
    val state by model.state.collectAsState()
    val p = LocalPalette.current
    val s = LocalStrings.current
    SystemBack(enabled = state.askingStartBackups) { model.cancelStartBackups() }

    Box(Modifier.testTag("settings-screen").fillMaxSize().background(p.bg)) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = sizeToken("target"))
                    .padding(start = spaceToken("s"), end = spaceToken("s"), top = spaceToken("s"), bottom = spaceToken("s")),
                horizontalArrangement = Arrangement.spacedBy(spaceToken("xs")),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(LineIcons.back, s.back, { nav.back() }, testTag = "settings-back")
                BasicText(
                    s.settingsTitle, Modifier.testTag("settings-title").weight(1f).semantics { heading() },
                    style = type("title", p.ink),
                )
            }
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = spaceToken("l"))) {
                SettingsContent(model, state, side = spaceToken("gutter"), onTrash = { nav.open(Route.Trash) }, onFields = { nav.open(Route.Fields) })
            }
        }
        if (state.askingStartBackups) StartBackupsDialog(model, state)
    }
}

/** The question over a scrim (the Item page's dialog): `space-gutter` from the sides, 30 % down; the buttons share the row. */
@Composable
private fun StartBackupsDialog(model: SettingsModel, state: SettingsState) {
    val p = LocalPalette.current
    val s = LocalStrings.current
    val keep = remember { FocusRequester() }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        Box(Modifier.matchParentSize().background(p.scrim).pointerInput(Unit) { detectTapGestures { } })
        val shape = shapeToken("control")
        Column(
            Modifier
                .testTag("start-backups-dialog")
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(start = spaceToken("gutter"), end = spaceToken("gutter"), top = maxHeight * 0.3f)
                .fillMaxWidth()
                .semantics { paneTitle = s.startBackupsTitle }
                .clip(shape)
                .background(p.bg)
                .border(sizeToken("rule-strong"), p.ink, shape)
                .padding(spaceToken("l")),
        ) {
            StartBackupsBody(model, state, keep, Modifier.fillMaxWidth()) { keepWaiting, confirm ->
                Row(
                    Modifier.fillMaxWidth().padding(top = spaceToken("l"), bottom = spaceToken("s")),
                    horizontalArrangement = Arrangement.spacedBy(spaceToken("s")),
                ) {
                    Box(Modifier.weight(1f)) { keepWaiting() }
                    Box(Modifier.weight(1f)) { confirm() }
                }
            }
        }
    }
}
