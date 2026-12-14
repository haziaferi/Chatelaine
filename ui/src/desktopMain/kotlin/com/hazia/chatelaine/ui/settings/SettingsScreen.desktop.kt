package com.hazia.chatelaine.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.hazia.chatelaine.ui.components.IconButton
import com.hazia.chatelaine.ui.components.LineIcons
import com.hazia.chatelaine.ui.components.Tip
import com.hazia.chatelaine.ui.components.shapeToken
import com.hazia.chatelaine.ui.components.sizeToken
import com.hazia.chatelaine.ui.components.spaceToken
import com.hazia.chatelaine.ui.components.type
import com.hazia.chatelaine.ui.i18n.LocalStrings
import com.hazia.chatelaine.ui.item.DIALOG_BUTTON_MIN
import com.hazia.chatelaine.ui.nav.Navigator
import com.hazia.chatelaine.ui.nav.Route
import com.hazia.chatelaine.ui.theme.LocalPalette

/**
 * The Windows layout (W1 to W4): the top bar (back to Search, "Settings"), then one column at `size-content`, left-aligned
 * under the title, the page scrolling; the language list at `size-panel`. Pick a folder and Change folder open the
 * system's folder picker, Restore a backup… its file picker. Esc closes the question first, then goes back to Search
 * (the app's Esc); Tab follows the page.
 */
@Composable
internal actual fun SettingsLayout(model: SettingsModel, nav: Navigator) {
    val state by model.state.collectAsState()
    val p = LocalPalette.current
    val s = LocalStrings.current
    val rootFocus = remember { FocusRequester() }
    LaunchedEffect(state.askingStartBackups) { if (!state.askingStartBackups) rootFocus.requestFocus() }

    Box(
        Modifier
            .testTag("settings-screen")
            .fillMaxSize()
            .background(p.bg)
            .onPreviewKeyEvent { e ->
                // The question takes Esc first (W3); otherwise Esc reaches the app, which goes back to Search.
                if (e.type == KeyEventType.KeyDown && e.key == Key.Escape && model.state.value.askingStartBackups) {
                    model.cancelStartBackups()
                    true
                } else {
                    false
                }
            }
            .focusRequester(rootFocus)
            .focusable(),
    ) {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = sizeToken("target"))
                    .padding(start = spaceToken("s"), end = spaceToken("gutter"), top = spaceToken("s"), bottom = spaceToken("s")),
                horizontalArrangement = Arrangement.spacedBy(spaceToken("xs")),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Tip(s.keyEscape) { IconButton(LineIcons.back, s.backToSearch, { nav.back() }, testTag = "settings-back") }
                BasicText(
                    s.settingsTitle, Modifier.testTag("settings-title").weight(1f).semantics { heading() },
                    style = type("title", p.ink),
                )
            }
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
                Column(
                    Modifier.testTag("settings-column").widthIn(max = sizeToken("content"))
                        .padding(start = spaceToken("gutter"), end = spaceToken("gutter"), bottom = spaceToken("l")),
                ) {
                    SettingsContent(
                        // The column has the gutter; the sections add none.
                        model, state, side = 0.dp,
                        languageWidth = sizeToken("panel"), noteTextMax = sizeToken("panel-wide"),
                        onTrash = { nav.open(Route.Trash) },
                        onFields = { nav.open(Route.Fields) },
                    )
                }
            }
        }
        if (state.askingStartBackups) StartBackupsDialog(model, state)
    }
}

/**
 * The question over a scrim that covers the window (the Item page's W4): `size-panel-wide` wide, centred, 30 % down,
 * the buttons at the right; Keep waiting has the focus, so Enter keeps waiting. Esc keeps waiting too.
 */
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
                .align(Alignment.TopCenter)
                .padding(top = maxHeight * 0.3f)
                .width(sizeToken("panel-wide"))
                .semantics { paneTitle = s.startBackupsTitle }
                .clip(shape)
                .background(p.bg)
                .border(sizeToken("rule-strong"), p.ink, shape)
                .padding(spaceToken("l")),
        ) {
            StartBackupsBody(model, state, keep, Modifier.widthIn(min = DIALOG_BUTTON_MIN)) { keepWaiting, confirm ->
                Row(
                    Modifier.fillMaxWidth().padding(top = spaceToken("l"), bottom = spaceToken("s")),
                    horizontalArrangement = Arrangement.spacedBy(spaceToken("s"), Alignment.End),
                ) {
                    Tip(s.keyEscape) { keepWaiting() }
                    confirm()
                }
            }
        }
    }
}
