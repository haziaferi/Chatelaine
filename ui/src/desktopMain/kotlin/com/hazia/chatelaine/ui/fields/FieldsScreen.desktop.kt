package com.hazia.chatelaine.ui.fields

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import com.hazia.chatelaine.ui.components.ActionButton
import com.hazia.chatelaine.ui.components.ButtonKind
import com.hazia.chatelaine.ui.components.IconButton
import com.hazia.chatelaine.ui.components.LineIcons
import com.hazia.chatelaine.ui.components.LocalKeyboard
import com.hazia.chatelaine.ui.components.Panel
import com.hazia.chatelaine.ui.components.Tip
import com.hazia.chatelaine.ui.components.keepsKeys
import com.hazia.chatelaine.ui.components.sizeToken
import com.hazia.chatelaine.ui.components.spaceToken
import com.hazia.chatelaine.ui.components.startBar
import com.hazia.chatelaine.ui.components.takesKeys
import com.hazia.chatelaine.ui.components.type
import com.hazia.chatelaine.ui.i18n.LocalStrings
import com.hazia.chatelaine.ui.nav.Navigator
import com.hazia.chatelaine.ui.nav.Route
import com.hazia.chatelaine.ui.theme.LocalPalette
import com.hazia.chatelaine.ui.components.Leaving
import com.hazia.chatelaine.ui.components.UnsavedQuestion

/**
 * The Windows layout (docs/design/fields.md decision 9): the top bar (back to Settings, "Fields", New field), the list
 * on the left, and the open field or the new one in a pane beside it (`size-pane`), its row marked; "Pick a field" while
 * none is open. Keys: Ctrl+N a new field; Delete, with no text field focused, the open field's delete question (a
 * preset: none); Esc closes the tag picker or a question first, then puts back a name or choice being typed, then closes
 * the pane, then goes back to Settings. A new field's form with something in it, or a new choice's name, is asked about
 * before anything takes its place.
 */
@Composable
internal actual fun FieldsLayout(model: FieldsModel, nav: Navigator, openOwner: (String, Boolean) -> Unit) {
    val state by model.state.collectAsState()
    val p = LocalPalette.current
    val s = LocalStrings.current
    val rootFocus = remember { FocusRequester() }
    var textFocused by remember { mutableStateOf(false) }
    val draft = state.draft
    val page = state.page
    // A new field begun on an item's pane belongs to it: finished or closed, the person is back there.
    val fromPage = draft?.on != null
    val leaving = remember(draft?.form, state.openId) { Leaving() }
    fun leave(go: () -> Unit) = leaving.leave(model.unsaved, go)
    val closeNew: () -> Unit = { leave { if (model.closeNew() && fromPage) nav.leave(Route.Fields) } }
    // The page stays open under a place's, so its typed choice is emptied here.
    val openOwnerAsked: (String, Boolean) -> Unit = { id, isPlace -> leave { model.setNewChoice(""); openOwner(id, isPlace) } }
    // Fields may be further down too, under a place opened from it: what goes is emptied here, not only by the screen.
    val goBack = { leave { model.closeNew(); model.setNewChoice(""); nav.back() } }
    val formFocus = remember(draft?.form) { FocusRequester() }
    val choiceFocus = remember(state.openId) { FocusRequester() }

    // The screen holds the keys whenever the pane's own field is gone (opened, closed, or the new field added), so
    // Esc and Ctrl+N keep working after the focused field leaves.
    LaunchedEffect(draft != null, state.openId) { if (draft == null) rootFocus.requestFocus() }
    // The tag picker or a question gives them back to the button it was opened from.
    val keyboard = LocalKeyboard.current
    val covered = state.tagPicking || state.deleting || state.removing != null
    LaunchedEffect(covered) { if (covered) keyboard.opened(state.openId) else keyboard.back(state.openId) }

    fun onKey(e: KeyEvent): Boolean {
        if (e.type != KeyEventType.KeyDown) return false
        val st = model.state.value
        if (leaving.asking) return leaving.onKey(e)
        if (st.removing != null || st.deleting) return false
        return when {
            e.key == Key.Escape -> {
                when {
                    st.tagPicking -> model.closeTagPicker()
                    st.draft != null -> closeNew()
                    st.openId != null -> if (!model.revertPage()) leave { model.open(null) }
                    else -> nav.back()
                }
                true
            }
            st.tagPicking -> false
            e.key == Key.N && e.isCtrlPressed && !e.isAltPressed && !e.isShiftPressed -> {
                leave { model.startNew() }
                true
            }
            e.key == Key.Delete && !textFocused && st.page?.preset == false && st.draft == null -> {
                model.askDelete()
                true
            }
            else -> false
        }
    }

    Box(
        Modifier
            .testTag("fields-screen")
            .fillMaxSize()
            .background(p.bg)
            .onPreviewKeyEvent(::onKey)
            .keepsKeys(rootFocus)
            .takesKeys(),
    ) {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = sizeToken("target"))
                    .padding(start = spaceToken("s"), end = spaceToken("gutter"), top = spaceToken("s"), bottom = spaceToken("s")),
                horizontalArrangement = Arrangement.spacedBy(spaceToken("xs")),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Tip(s.keyEscape) { IconButton(LineIcons.back, s.back, goBack, testTag = "fields-back") }
                BasicText(s.navFields, Modifier.testTag("fields-title").weight(1f).semantics { heading() }, style = type("title", p.ink))
                Tip(s.keyNewTag) {
                    ActionButton(s.newField, { leave { model.startNew() } }, testTag = "field-new", kind = ButtonKind.Secondary, icon = LineIcons.plus)
                }
            }
            Row(Modifier.weight(1f).fillMaxWidth()) {
                Column(Modifier.weight(1f).fillMaxHeight()) {
                    Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = spaceToken("l"))) {
                        FieldsList(state, { id -> leave { model.open(id) } }, state.openId)
                    }
                    FieldsFoot(
                        model, state,
                        Modifier.widthIn(max = sizeToken("content")).padding(horizontal = spaceToken("gutter"), vertical = spaceToken("s")),
                        covered = leaving.asking,
                    )
                }
                when {
                    draft != null -> FieldPane(s.newField, "field-new-title", closeNew, null, closeTag = "field-new-close") {
                        Box(Modifier.onFocusChanged { textFocused = it.hasFocus }) {
                            Column {
                                // Each new form begins afresh, the focus in its Name.
                                key(draft.form) {
                                    NewFieldBody(model, state, draft, formFocus, failureHere = false) { id ->
                                        if (fromPage) nav.leave(Route.Fields) else model.open(id)
                                    }
                                }
                            }
                        }
                    }
                    page != null -> key(page.def.id) {
                        FieldPane(
                            fieldName(page.def, s), "field-pane-title",
                            { leave { model.open(null) } },
                            if (page.preset) null else model::askDelete,
                        ) {
                            // A choice's row can go while its name has the focus: then the pane has none.
                            Box(Modifier.onFocusChanged { if (!it.hasFocus) textFocused = false }) {
                                Column { FieldPageBody(model, page, openOwnerAsked, deleteHere = false, choiceFocus) { textFocused = it } }
                            }
                        }
                    }
                    else -> EmptyPane()
                }
            }
        }

        if (state.tagPicking) {
            Box(Modifier.matchParentSize().pointerInput(Unit) { detectTapGestures { model.closeTagPicker() } })
            val focus = remember { FocusRequester() }
            LaunchedEffect(Unit) { focus.requestFocus() }
            Panel(
                title = s.tagAdd,
                onClose = model::closeTagPicker,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = sizeToken("target"), end = spaceToken("gutter"), bottom = spaceToken("gutter"))
                    .testTag("fields-panel")
                    .semantics { paneTitle = s.tagAdd }
                    .pointerInput(Unit) { detectTapGestures { } },
                width = sizeToken("panel"),
                closeTip = s.keyEscape,
            ) {
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                    FieldTagPicker(model, state, "pop-field", Modifier.focusRequester(focus))
                }
            }
        }
        FieldQuestions(model, state, wide = true)
        UnsavedQuestion(leaving, wide = true) { if (draft != null) formFocus.requestFocus() else choiceFocus.requestFocus() }
    }
}

/**
 * The pane (`field-pane`): its title and the close with its Esc tip, Delete… under them when [onDelete] is given (two
 * rows, as the Item pane's, so every language fits at any text size), and [body], scrolling.
 */
@Composable
private fun FieldPane(
    title: String,
    titleTag: String,
    onClose: () -> Unit,
    onDelete: (() -> Unit)?,
    closeTag: String = "field-close",
    body: @Composable () -> Unit,
) {
    val p = LocalPalette.current
    val s = LocalStrings.current
    Column(
        Modifier
            .testTag("field-pane")
            .width(sizeToken("pane"))
            .fillMaxHeight()
            .startBar(sizeToken("rule"), p.rule)
            .padding(horizontal = spaceToken("gutter"), vertical = spaceToken("s")),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spaceToken("xs"))) {
            BasicText(title, Modifier.testTag(titleTag).weight(1f).semantics { heading() }, style = type("title", p.ink))
            Tip(s.keyEscape) { IconButton(LineIcons.x, s.close, onClose, testTag = closeTag) }
        }
        if (onDelete != null) {
            Tip(s.keyDelete) {
                ActionButton(
                    s.deleteFieldAction, onDelete, testTag = "field-delete", kind = ButtonKind.Secondary, icon = LineIcons.bin,
                    modifier = Modifier.padding(vertical = spaceToken("xs")),
                )
            }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) { body() }
    }
}

/** The pane while no field is open (`field-pane-empty`): "Pick a field to see it here." */
@Composable
private fun EmptyPane() {
    val p = LocalPalette.current
    Box(
        Modifier.testTag("field-pane-empty").width(sizeToken("pane")).fillMaxHeight()
            .startBar(sizeToken("rule"), p.rule).padding(spaceToken("gutter")),
        contentAlignment = Alignment.TopStart,
    ) {
        BasicText(LocalStrings.current.pickField, style = type("meta", p.sub))
    }
}
