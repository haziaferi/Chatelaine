package com.hazia.chatelaine.ui.place

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.hazia.chatelaine.ui.SystemBack
import com.hazia.chatelaine.ui.components.IconButton
import com.hazia.chatelaine.ui.components.LineIcons
import com.hazia.chatelaine.ui.components.sizeToken
import com.hazia.chatelaine.ui.components.spaceToken
import com.hazia.chatelaine.ui.components.topRule
import com.hazia.chatelaine.ui.components.type
import com.hazia.chatelaine.ui.i18n.LocalStrings
import com.hazia.chatelaine.ui.theme.LocalPalette
import com.hazia.chatelaine.ui.components.PickerFoot

/**
 * The phone's marking screen (camera.md decisions 8 and 9): back and "Mark items", the hint, the whole photo with its
 * frames, the Marked list; the selected mark's bar at the foot. The picker is a half sheet under the photo with no
 * scrim, so the frame being named stays in view. Back closes the picker (dropping its frame), then drops the
 * selection, then leaves.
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
    LaunchedEffect(state.gone) { if (state.gone) onClose() }

    fun back() {
        when {
            model.dropFrame() -> Unit
            state.selected != null -> model.select(null)
            else -> onClose()
        }
    }
    SystemBack(enabled = state.picking || state.selected != null) { back() }

    Box(Modifier.testTag("regions-screen").fillMaxSize().background(p.bg)) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = sizeToken("target"))
                    .padding(start = spaceToken("s"), end = spaceToken("s"), top = spaceToken("s"), bottom = spaceToken("s")),
                horizontalArrangement = Arrangement.spacedBy(spaceToken("xs")),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(LineIcons.back, s.backToPlace, ::back, testTag = "regions-back")
                BasicText(s.markItems, Modifier.testTag("regions-title").weight(1f).semantics { heading() }, style = type("title", p.ink))
            }
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState(), enabled = state.drawing == null)) {
                BasicText(
                    s.markHint, Modifier.testTag("regions-hint").padding(horizontal = spaceToken("gutter"), vertical = spaceToken("s")),
                    style = type("meta", p.sub),
                )
                // A tall photo is held to the top half of the screen, so the picker under it leaves it in view.
                RegionsPhoto(model, state, photoBytes, onOpenItem, wide = false, Modifier.heightIn(max = 420.dp), fill = false)
                MarkedList(model, state, onOpenItem, Modifier.padding(horizontal = spaceToken("gutter"), vertical = spaceToken("l")))
            }
            // The picker's sheet has it while it is open: it covers this one.
            if (!state.picking) RegionsFootBar(model, state, Modifier.padding(horizontal = spaceToken("gutter"), vertical = spaceToken("s")))
            val selected = state.selectedMark
            if (selected != null && !state.picking) SelectedBar(model, selected, onOpenItem)
        }

        if (state.picking) PickerSheet(model, state)
    }
}

/**
 * The picker as a half sheet (52 % of the screen) under the photo, with no scrim over it: "Which item is this?" and ✕,
 * the picker's rows, and Mark it at the foot.
 */
@Composable
private fun PickerSheet(model: RegionsModel, state: RegionsState) {
    val p = LocalPalette.current
    val s = LocalStrings.current
    val focus = remember { FocusRequester() }
    // Named on the whole screen, not on the sheet: a screen reader leaves out what a named pane covers.
    BoxWithConstraints(Modifier.fillMaxSize().semantics { paneTitle = s.whichItem }, contentAlignment = Alignment.BottomCenter) {
        val half = maxHeight * 0.52f
        Column(
            Modifier
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .fillMaxWidth()
                // Of the whole screen, with the keyboard up too: then it takes what is left over it.
                .height(half)
                .background(p.bg)
                .topRule(sizeToken("rule-strong"), p.ink)
                // Taps on the sheet stay on the sheet.
                .pointerInput(Unit) { detectTapGestures { } },
        ) {
            Row(
                Modifier.fillMaxWidth().padding(start = spaceToken("gutter"), end = spaceToken("s"), top = spaceToken("l")),
                horizontalArrangement = Arrangement.spacedBy(spaceToken("s")),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BasicText(s.whichItem, Modifier.testTag("sheet-title").weight(1f).semantics { heading() }, style = type("title", p.ink))
                IconButton(LineIcons.x, s.close, { model.dropFrame() }, testTag = "sheet-close")
            }
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(start = spaceToken("gutter"), end = spaceToken("gutter"), top = spaceToken("xs"), bottom = spaceToken("s")),
            ) {
                PickerBody(model, state, focus)
            }
            RegionsFootBar(model, state, Modifier.padding(horizontal = spaceToken("gutter"), vertical = spaceToken("s")))
            PickerFoot { PickerConfirm(model, state) }
        }
    }
}
