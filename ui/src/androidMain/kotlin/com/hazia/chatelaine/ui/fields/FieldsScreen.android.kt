package com.hazia.chatelaine.ui.fields

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.hazia.chatelaine.ui.SystemBack
import com.hazia.chatelaine.ui.components.ActionButton
import com.hazia.chatelaine.ui.components.ButtonKind
import com.hazia.chatelaine.ui.components.IconButton
import com.hazia.chatelaine.ui.components.LineIcons
import com.hazia.chatelaine.ui.components.Sheet
import com.hazia.chatelaine.ui.components.sizeToken
import com.hazia.chatelaine.ui.components.spaceToken
import com.hazia.chatelaine.ui.components.topRule
import com.hazia.chatelaine.ui.components.type
import com.hazia.chatelaine.ui.i18n.LocalStrings
import com.hazia.chatelaine.ui.nav.Navigator
import com.hazia.chatelaine.ui.nav.Route
import com.hazia.chatelaine.ui.theme.LocalPalette
import com.hazia.chatelaine.ui.components.Leaving
import com.hazia.chatelaine.ui.components.UnsavedQuestion
import com.hazia.chatelaine.ui.components.TitleRow

/**
 * The phone layout (docs/design/fields.md): "Fields" with back, the two sections, and New field in the dock at the
 * foot (as Places'). A row opens the field's page in place of the list, back returning to it; New field is Search's
 * bottom sheet, and so is "+ Add tag"'s picker. Opened from an item's or a place's page, the new field's sheet shows
 * at once, and Add field or its close goes back to that page.
 */
@Composable
internal actual fun FieldsLayout(model: FieldsModel, nav: Navigator, openOwner: (String, Boolean) -> Unit) {
    val state by model.state.collectAsState()
    val p = LocalPalette.current
    val s = LocalStrings.current
    val page = state.page
    val draft = state.draft
    // A new field begun on an item's page belongs to it: finished or closed, the person is back there.
    val fromPage = draft?.on != null
    val leaving = remember(draft?.form, state.openId) { Leaving() }
    val closeNew: () -> Unit = { leaving.leave(model.unsaved) { if (model.closeNew() && fromPage) nav.leave(Route.Fields) } }
    val closePage = { leaving.leave(model.unsaved) { model.open(null) } }
    // The page stays open under the item's or the place's, so its typed choice is emptied here.
    val openOwnerAsked: (String, Boolean) -> Unit = { id, isPlace ->
        leaving.leave(model.unsaved) { model.setNewChoice(""); openOwner(id, isPlace) }
    }
    val formFocus = remember(draft?.form) { FocusRequester() }
    val choiceFocus = remember(state.openId) { FocusRequester() }
    SystemBack(enabled = state.tagPicking) { model.closeTagPicker() }
    SystemBack(enabled = !state.tagPicking && draft != null) { closeNew() }
    SystemBack(enabled = draft == null && state.openId != null && !state.tagPicking, closePage)

    Box(Modifier.testTag("fields-screen").fillMaxSize().background(p.bg)) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            TitleRow(
                { IconButton(LineIcons.back, s.back, { if (state.openId != null) closePage() else nav.back() }, testTag = "fields-back") }, atStart = true,
                Modifier.fillMaxWidth().heightIn(min = sizeToken("target"))
                    .padding(start = spaceToken("s"), end = spaceToken("s"), top = spaceToken("s"), bottom = spaceToken("s")),
            ) {
                val title = page?.let { fieldName(it.def, s) } ?: s.navFields
                BasicText(title, Modifier.testTag("fields-title").semantics { heading() }, style = type("title", p.ink))
            }
            // A new page for each field, scrolled to its top; the list's own place is kept while one shows.
            val listScroll = rememberScrollState()
            key(state.openId) {
                val scroll = if (state.openId == null) listScroll else rememberScrollState()
                Column(
                    Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll)
                        .then(if (page != null) Modifier.padding(horizontal = spaceToken("gutter")) else Modifier)
                        .padding(bottom = spaceToken("l")),
                ) {
                    if (page != null) FieldPageBody(model, page, openOwnerAsked, deleteHere = true, choiceFocus)
                    else if (state.openId == null) FieldsList(state, model::open)
                }
            }
            FieldsFoot(
                model, state, Modifier.padding(horizontal = spaceToken("gutter"), vertical = spaceToken("s")),
                covered = draft != null || state.tagPicking || leaving.asking,
            )
            if (state.openId == null) {
                Row(
                    Modifier.fillMaxWidth().topRule(sizeToken("rule"), p.rule)
                        .padding(horizontal = spaceToken("gutter"), vertical = spaceToken("s")),
                    horizontalArrangement = Arrangement.End,
                ) {
                    ActionButton(s.newField, { model.startNew() }, testTag = "field-new", kind = ButtonKind.Secondary, icon = LineIcons.plus)
                }
            }
        }

        if (draft != null) {
            Sheet(s.newField, closeNew, titleTag = "field-new-title") {
                NewFieldBody(model, state, draft, formFocus, failureHere = true) { id ->
                    if (fromPage) nav.leave(Route.Fields) else model.open(id)
                }
            }
        }
        if (state.tagPicking) {
            val focus = remember { FocusRequester() }
            // Its field takes the focus, so the keyboard comes up with it, as Search's Add tag.
            LaunchedEffect(Unit) { focus.requestFocus() }
            Sheet(s.tagAdd, model::closeTagPicker) {
                FieldTagPicker(model, state, "sheet-field", Modifier.focusRequester(focus))
            }
        }
        // Back answers a question first, as Keep it (composed last, so it is the one back reaches).
        SystemBack(enabled = state.removing != null || state.deleting) {
            model.keepChoice()
            model.keep()
        }
        FieldQuestions(model, state, wide = false)
        UnsavedQuestion(leaving, wide = false) { if (draft != null) formFocus.requestFocus() else choiceFocus.requestFocus() }
    }
}
