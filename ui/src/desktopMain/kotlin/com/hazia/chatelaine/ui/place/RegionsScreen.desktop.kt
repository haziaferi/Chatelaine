package com.hazia.chatelaine.ui.place

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import com.hazia.chatelaine.ui.components.IconButton
import com.hazia.chatelaine.ui.components.LineIcons
import com.hazia.chatelaine.ui.components.Tip
import com.hazia.chatelaine.ui.components.rememberTabRound
import com.hazia.chatelaine.ui.components.sizeToken
import com.hazia.chatelaine.ui.components.spaceToken
import com.hazia.chatelaine.ui.components.startBar
import com.hazia.chatelaine.ui.components.takesKeys
import com.hazia.chatelaine.ui.components.type
import com.hazia.chatelaine.ui.i18n.LocalStrings
import com.hazia.chatelaine.ui.theme.LocalPalette
import com.hazia.chatelaine.ui.components.PickerFoot
import com.hazia.chatelaine.ui.components.keepsKeys

/**
 * Windows' marking screen (camera.md decision 10), in the window's main area: back (Esc) and "Mark items · <place>",
 * the photo as large as fits, and a `size-panel` side panel with the hint and the Marked list, the selected mark's bar
 * at its foot; the picker opens in the side panel. The mouse draws; a click selects, a double-click opens; Delete
 * removes the selected mark; Ctrl+Z takes back what the undo bar shows; Esc drops a frame being drawn, then closes the
 * picker, then leaves.
 */
@Composable
internal actual fun RegionsLayout(
    model: RegionsModel,
    photoBytes: (String) -> ByteArray?,
    onOpenItem: (String) -> Unit,
    onClose: () -> Unit,
) {
    val state by model.state.collectAsState()
    val p = LocalPalette.current
    val s = LocalStrings.current
    val root = remember { FocusRequester() }
    LaunchedEffect(state.gone) { if (state.gone) onClose() }
    LaunchedEffect(state.picking) { if (!state.picking) runCatching { root.requestFocus() } }

    fun onKey(e: KeyEvent): Boolean {
        if (e.type != KeyEventType.KeyDown) return false
        val plain = !e.isCtrlPressed && !e.isAltPressed && !e.isShiftPressed
        val st = model.state.value
        return when {
            e.key == Key.Escape -> {
                if (!model.dropFrame()) onClose()
                true
            }
            e.key == Key.Delete && plain && !st.picking && st.selected != null -> {
                model.save { removeSelected() }
                true
            }
            // While picking, the find field's own undo takes Ctrl+Z.
            e.key == Key.Z && e.isCtrlPressed && !e.isShiftPressed && !e.isAltPressed && !st.picking && st.undo != null -> {
                model.save { undo() }
                true
            }
            else -> false
        }
    }

    Column(
        Modifier.testTag("regions-screen").fillMaxSize().background(p.bg)
            .onPreviewKeyEvent(::onKey).keepsKeys(root).takesKeys(),
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = sizeToken("target"))
                .padding(start = spaceToken("s"), end = spaceToken("gutter"), top = spaceToken("s"), bottom = spaceToken("s")),
            horizontalArrangement = Arrangement.spacedBy(spaceToken("xs")),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Tip(s.keyEscape) { IconButton(LineIcons.back, s.backToPlace, onClose, testTag = "regions-back") }
            BasicText(
                s.markItemsOf(state.place?.name.orEmpty()), Modifier.testTag("regions-title").weight(1f).semantics { heading() },
                style = type("title", p.ink),
            )
        }
        Row(Modifier.weight(1f).fillMaxWidth()) {
            Box(Modifier.weight(1f).fillMaxHeight().padding(spaceToken("gutter"))) {
                RegionsPhoto(model, state, photoBytes, onOpenItem, wide = true)
            }
            Column(
                Modifier.width(sizeToken("panel")).fillMaxHeight().startBar(sizeToken("rule"), p.rule)
                    .semantics { paneTitle = if (state.picking) s.whichItem else s.markItems },
            ) {
                if (state.picking) SidePicker(model, state) else SideMarks(model, state, onOpenItem)
            }
        }
    }
}

/** The side panel's hint and Marked list; the undo bar and the selected mark's bar at its foot. */
@Composable
private fun androidx.compose.foundation.layout.ColumnScope.SideMarks(model: RegionsModel, state: RegionsState, onOpenItem: (String) -> Unit) {
    val p = LocalPalette.current
    val s = LocalStrings.current
    Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = spaceToken("gutter"))) {
        BasicText(s.markHintDesk, Modifier.testTag("regions-hint").padding(vertical = spaceToken("s")), style = type("meta", p.sub))
        MarkedList(model, state, onOpenItem, Modifier.padding(bottom = spaceToken("l")))
    }
    RegionsFootBar(model, state, Modifier.padding(horizontal = spaceToken("gutter"), vertical = spaceToken("s")), undoTip = s.keyUndo)
    state.selectedMark?.let { SelectedBar(model, it, onOpenItem) }
}

/** The picker in the side panel (`regions-picker`): "Which item is this?" and ✕ (Esc), its rows, Mark it at the foot. Tab stays in it. */
@Composable
private fun SidePicker(model: RegionsModel, state: RegionsState) {
    val p = LocalPalette.current
    val s = LocalStrings.current
    val focus = remember { FocusRequester() }
    val round = rememberTabRound()
    Column(Modifier.testTag("regions-picker").then(round.holds).fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start = spaceToken("gutter"), end = spaceToken("s"), top = spaceToken("s")),
            horizontalArrangement = Arrangement.spacedBy(spaceToken("s")),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicText(s.whichItem, Modifier.testTag("sheet-title").weight(1f).semantics { heading() }, style = type("title", p.ink))
            Tip(s.keyEscape) { IconButton(LineIcons.x, s.close, { model.dropFrame() }, testTag = "sheet-close", modifier = round.first) }
        }
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = spaceToken("gutter"))) {
            PickerBody(model, state, focus)
        }
        PickerFoot { PickerConfirm(model, state) }
        RegionsFootBar(model, state, Modifier.padding(horizontal = spaceToken("gutter"), vertical = spaceToken("s")), undoTip = s.keyUndo)
        round.End()
    }
}
