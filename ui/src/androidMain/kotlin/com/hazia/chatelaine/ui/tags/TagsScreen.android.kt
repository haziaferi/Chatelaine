package com.hazia.chatelaine.ui.tags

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
import androidx.compose.runtime.key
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
import com.hazia.chatelaine.ui.components.ActionButton
import com.hazia.chatelaine.ui.components.ButtonKind
import com.hazia.chatelaine.ui.components.IconButton
import com.hazia.chatelaine.ui.components.LineIcons
import com.hazia.chatelaine.ui.components.Sheet
import com.hazia.chatelaine.ui.components.shapeToken
import com.hazia.chatelaine.ui.components.sizeToken
import com.hazia.chatelaine.ui.components.spaceToken
import com.hazia.chatelaine.ui.components.topRule
import com.hazia.chatelaine.ui.components.type
import com.hazia.chatelaine.ui.i18n.LocalStrings
import com.hazia.chatelaine.ui.item.TextButton
import com.hazia.chatelaine.ui.nav.Navigator
import com.hazia.chatelaine.ui.nav.Route
import com.hazia.chatelaine.ui.search.SearchModel
import com.hazia.chatelaine.ui.theme.LocalPalette

/**
 * The phone layout (docs/design/tags.md): the list under "Tags" (the tags by kind, New tag, Edit kinds); a row opens
 * the tag's page in its place, its name as the title, with Show its items, its sub-tags, New sub-tag, Rename, Move
 * under…, Kind and, at the page's end under a rule, Delete tag. Back closes a sheet or a question first, then goes up
 * to the parent tag's page, then to the list, then to Search. The sheets are Search's bottom sheet; the questions are
 * the Item page's dialog, Keep it focused. A write that fails shows its line at the screen's foot.
 */
@Composable
internal actual fun TagsLayout(model: TagsModel, nav: Navigator, search: SearchModel) {
    val state by model.state.collectAsState()
    val p = LocalPalette.current
    val s = LocalStrings.current
    val open = state.open
    val sheet = state.sheet
    val question = state.question

    fun back() {
        when {
            question != null -> model.cancelQuestion()
            sheet != null -> model.closeSheet()
            open?.parent != null -> model.up()
            open != null -> model.close()
            else -> nav.back()
        }
    }
    SystemBack(enabled = question != null || sheet != null || open != null) { back() }

    Box(Modifier.testTag("tags-screen").fillMaxSize().background(p.bg)) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = sizeToken("target"))
                    .padding(start = spaceToken("s"), end = spaceToken("s"), top = spaceToken("s"), bottom = spaceToken("s")),
                horizontalArrangement = Arrangement.spacedBy(spaceToken("xs")),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(LineIcons.back, s.back, ::back, testTag = "tags-back")
                BasicText(
                    open?.tag?.name ?: s.tagsTitle,
                    Modifier.testTag(if (open == null) "tags-title" else "tag-title").weight(1f).semantics { heading() },
                    style = type("title", p.ink),
                )
            }

            // A new page for each tag, scrolled to its top.
            key(open?.tag?.id) {
                Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = spaceToken("l"))) {
                    if (open == null) {
                        TagList(state, model) {
                            Column(Modifier.fillMaxWidth().padding(start = spaceToken("gutter"), end = spaceToken("gutter"), top = spaceToken("l"))) {
                                ActionButton(
                                    s.newTag, { model.openSheet(TagsSheet.NewTag(null)) }, testTag = "tag-new",
                                    kind = ButtonKind.Secondary, modifier = Modifier.fillMaxWidth(), icon = LineIcons.plus, contentStart = true,
                                )
                            }
                        }
                    } else {
                        TagPage(open, model, { showItemsInSearch(model, search, nav) }, actsTop = spaceToken("l"), onAddItems = { nav.open(Route.TagItems(open.tag.id)) }) {
                            ActionButton(
                                s.rename, { model.openSheet(TagsSheet.Rename) }, testTag = "tag-rename", kind = ButtonKind.Secondary,
                                modifier = Modifier.fillMaxWidth(), icon = LineIcons.pencil, contentStart = true,
                            )
                            ActionButton(
                                s.moveUnder, { model.openSheet(TagsSheet.Move) }, testTag = "tag-move", kind = ButtonKind.Secondary,
                                modifier = Modifier.fillMaxWidth(), icon = LineIcons.moveUnder, contentStart = true,
                            )
                            ActionButton(
                                s.kindIs(open.kind?.shownName ?: s.kindNone), { model.openSheet(TagsSheet.Kind) }, testTag = "tag-kind",
                                kind = ButtonKind.Secondary, modifier = Modifier.fillMaxWidth(), icon = LineIcons.kind, contentStart = true,
                            )
                        }
                        // Delete at the page's end, under a rule (the Item page's place for it).
                        Box(
                            Modifier.fillMaxWidth()
                                .padding(start = spaceToken("gutter"), end = spaceToken("gutter"), top = spaceToken("l"))
                                .topRule(sizeToken("rule"), p.rule)
                                .padding(top = spaceToken("l")),
                        ) {
                            TextButton(s.deleteTag, LineIcons.bin, { model.launch { requestDelete() } }, testTag = "tag-delete", strong = true)
                        }
                    }
                }
            }

            TagsFootBar(state, model, Modifier.padding(horizontal = spaceToken("gutter"), vertical = spaceToken("s")))
        }

        if (sheet != null) {
            val focus = remember(sheet) { FocusRequester() }
            Sheet(sheetTitle(s, sheet, state), model::closeSheet, titleTag = sheetTitleTag(sheet, "sheet-title")) {
                SheetBody(model, state, sheet, focus)
            }
        }

        if (question != null) QuestionDialog(model, question)
    }
}

/** A question over a scrim (the Item page's dialog): `space-gutter` from the sides, 30 % down; the buttons share the row. */
@Composable
private fun QuestionDialog(model: TagsModel, question: TagsQuestion) {
    val p = LocalPalette.current
    val keep = remember { FocusRequester() }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        Box(Modifier.matchParentSize().background(p.scrim).pointerInput(Unit) { detectTapGestures { } })
        val shape = shapeToken("control")
        Column(
            Modifier
                .testTag("${questionStem(question)}-dialog")
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(start = spaceToken("gutter"), end = spaceToken("gutter"), top = maxHeight * 0.3f)
                .fillMaxWidth()
                .semantics { paneTitle = question.title }
                .clip(shape)
                .background(p.bg)
                .border(sizeToken("rule-strong"), p.ink, shape)
                .padding(spaceToken("l")),
        ) {
            QuestionBody(question, model, keep, Modifier.fillMaxWidth()) { keepIt, confirm ->
                Row(
                    Modifier.fillMaxWidth().padding(top = spaceToken("l"), bottom = spaceToken("s")),
                    horizontalArrangement = Arrangement.spacedBy(spaceToken("s")),
                ) {
                    Box(Modifier.weight(1f)) { keepIt() }
                    Box(Modifier.weight(1f)) { confirm() }
                }
            }
        }
    }
}
