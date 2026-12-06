package com.hazia.chatelaine.ui.tags

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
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
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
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
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.max
import com.hazia.chatelaine.ui.components.ActionButton
import com.hazia.chatelaine.ui.components.ButtonKind
import com.hazia.chatelaine.ui.components.IconButton
import com.hazia.chatelaine.ui.components.LineIcons
import com.hazia.chatelaine.ui.components.Panel
import com.hazia.chatelaine.ui.components.Tip
import com.hazia.chatelaine.ui.components.shapeToken
import com.hazia.chatelaine.ui.components.sizeToken
import com.hazia.chatelaine.ui.components.spaceToken
import com.hazia.chatelaine.ui.components.startBar
import com.hazia.chatelaine.ui.components.type
import com.hazia.chatelaine.ui.i18n.LocalStrings
import com.hazia.chatelaine.ui.item.DIALOG_BUTTON_MIN
import com.hazia.chatelaine.ui.item.TextButton
import com.hazia.chatelaine.ui.nav.Navigator
import com.hazia.chatelaine.ui.nav.Route
import com.hazia.chatelaine.ui.search.SearchModel
import com.hazia.chatelaine.ui.theme.LocalPalette
import kotlin.math.roundToInt

private fun KeyEvent.plain() = !isCtrlPressed && !isAltPressed && !isShiftPressed

/**
 * The Windows layout (W1 to W5): the top bar (back to Search, "Tags", New tag), the list of tags by kind with Edit
 * kinds on the left, and the open tag in a pane beside it (`size-pane`), its commands in the pane's header (Rename,
 * Move under…, Kind, Delete… last) and a back arrow on a sub-tag. New tag, Rename, Move, Kind and the kinds' sheets are
 * Search's panels, under the control that opened them; the questions are dialogs over the window, Keep it focused.
 * Keys: Ctrl+N New tag, F2 Rename, Ctrl+M Move, Delete asks to delete the open tag, Alt+Left its parent; the arrows
 * show the next or previous tag of the list in the pane, Enter the first; Esc closes a panel or a question first, then
 * the pane, then goes back to Search (the app's Esc).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal actual fun TagsLayout(model: TagsModel, nav: Navigator, search: SearchModel) {
    val state by model.state.collectAsState()
    val p = LocalPalette.current
    val s = LocalStrings.current
    val density = LocalDensity.current
    val open = state.open
    val sheet = state.sheet
    val question = state.question
    val rootFocus = remember { FocusRequester() }
    var rootFocused by remember { mutableStateOf(false) }
    var origin by remember { mutableStateOf(Rect.Zero) }
    val anchors = remember { mutableStateMapOf<String, Rect>() }
    fun anchored(name: String) = Modifier.onGloballyPositioned { anchors[name] = it.boundsInRoot() }

    LaunchedEffect(Unit) { rootFocus.requestFocus() }
    // As a panel or question closes, or another tag shows in the pane (a click, the arrows), the keys come back to the
    // screen, so the list's keys and the open tag's act at once.
    LaunchedEffect(sheet == null && question == null, state.openId) {
        if (sheet == null && question == null) rootFocus.requestFocus()
    }

    /** The list's rows in order: the top-level tags as the kinds' groups list them. */
    fun rows() = model.state.value.groups.flatMap { g -> g.tags.map { it.tag.id } }

    fun onKey(e: KeyEvent): Boolean {
        if (e.type != KeyEventType.KeyDown) return false
        val st = model.state.value
        if (st.question != null) {
            if (e.key != Key.Escape) return false
            model.cancelQuestion()
            return true
        }
        if (st.sheet != null) {
            if (e.key != Key.Escape) return false
            model.closeSheet()
            return true
        }
        val tag = st.open?.tag
        return when {
            e.key == Key.N && e.isCtrlPressed && !e.isAltPressed && !e.isShiftPressed -> {
                model.openSheet(TagsSheet.NewTag(null))
                true
            }
            // No text field is drawn while no panel is open: Ctrl+Z is the undo bar's.
            e.key == Key.Z && e.isCtrlPressed && !e.isAltPressed && !e.isShiftPressed && st.undo != null -> {
                model.launch { undo() }
                true
            }
            tag != null && e.key == Key.F2 && e.plain() -> {
                model.openSheet(TagsSheet.Rename)
                true
            }
            tag != null && e.key == Key.M && e.isCtrlPressed && !e.isAltPressed && !e.isShiftPressed -> {
                model.openSheet(TagsSheet.Move)
                true
            }
            // No text field is drawn while no panel is open: Delete is the open tag's (W5).
            tag != null && e.key == Key.Delete && e.plain() -> {
                model.launch { requestDelete() }
                true
            }
            tag != null && e.key == Key.DirectionLeft && e.isAltPressed && !e.isCtrlPressed -> {
                model.up()
                true
            }
            e.key == Key.Escape && st.openId != null -> {
                model.close()
                rootFocus.requestFocus()
                true
            }
            !rootFocused -> false
            e.key == Key.DirectionDown || e.key == Key.DirectionUp -> {
                val ids = rows()
                if (ids.isNotEmpty()) {
                    val at = ids.indexOf(st.openRootId)
                    val next = when {
                        at < 0 -> 0
                        e.key == Key.DirectionDown -> minOf(at + 1, ids.lastIndex)
                        else -> maxOf(at - 1, 0)
                    }
                    model.open(ids[next])
                }
                true
            }
            (e.key == Key.Enter || e.key == Key.NumPadEnter) && st.openId == null -> {
                rows().firstOrNull()?.let(model::open)
                true
            }
            else -> false
        }
    }

    Box(
        Modifier
            .testTag("tags-screen")
            .fillMaxSize()
            .background(p.bg)
            .onGloballyPositioned { origin = it.boundsInRoot() }
            .onPreviewKeyEvent(::onKey)
            .focusRequester(rootFocus)
            .onFocusChanged { rootFocused = it.isFocused }
            .focusable(),
    ) {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = sizeToken("target"))
                    .padding(start = spaceToken("s"), end = spaceToken("gutter"), top = spaceToken("s"), bottom = spaceToken("s")),
                horizontalArrangement = Arrangement.spacedBy(spaceToken("xs")),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Tip(s.keyEscape) { IconButton(LineIcons.back, s.backToSearch, { model.close(); nav.back() }, testTag = "tags-back") }
                BasicText(s.tagsTitle, Modifier.testTag("tags-title").weight(1f).semantics { heading() }, style = type("title", p.ink))
                Tip(s.keyNewTag) {
                    ActionButton(
                        s.newTag, { model.openSheet(TagsSheet.NewTag(null)) }, testTag = "tag-new", kind = ButtonKind.Secondary,
                        modifier = anchored("tag-new"), icon = LineIcons.plus,
                    )
                }
            }
            Row(Modifier.weight(1f).fillMaxWidth()) {
                Column(Modifier.weight(1f).fillMaxHeight()) {
                    Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = spaceToken("l"))) {
                        TagList(state, model, openRootId = state.openRootId, anchor = ::anchored)
                    }
                    TagsFootBar(
                        state,
                        model,
                        Modifier.widthIn(max = sizeToken("content")).padding(horizontal = spaceToken("gutter"), vertical = spaceToken("s")),
                        undoTip = s.keyUndo,
                    )
                }
                if (open != null) {
                    key(open.tag.id) { TagPane(open, model, ::anchored, { nav.open(Route.TagItems(open.tag.id)) }) { showItemsInSearch(model, search, nav) } }
                }
            }
        }

        if (sheet != null) {
            // A click outside the panel closes it.
            Box(Modifier.matchParentSize().pointerInput(Unit) { detectTapGestures { model.closeSheet() } })
            val under = anchors[anchorOf(sheet, state)] ?: Rect.Zero
            val panelWidth = sizeToken("panel")
            val widthPx = with(density) { panelWidth.toPx() }
            val gutter = with(density) { spaceToken("gutter").toPx() }
            val x = (under.right - origin.left - widthPx).coerceIn(0f, (origin.width - widthPx - gutter).coerceAtLeast(0f))
            val y = (under.bottom - origin.top + with(density) { spaceToken("xs").toPx() }).coerceAtLeast(0f)
            // Down to the window's bottom gutter at most; the content scrolls inside.
            val room = with(density) { (origin.height - y - gutter).coerceAtLeast(0f).toDp() }
            val focus = remember(sheet) { FocusRequester() }
            val title = sheetTitle(s, sheet, state)
            Panel(
                title = title,
                onClose = model::closeSheet,
                modifier = Modifier
                    .offset { IntOffset(x.roundToInt(), y.roundToInt()) }
                    .heightIn(max = max(room, sizeToken("target") * 3))
                    .testTag("tags-panel")
                    .semantics { paneTitle = title }
                    // Clicks on the panel stay on it.
                    .pointerInput(Unit) { detectTapGestures { } },
                width = panelWidth,
                closeTip = s.keyEscape,
                titleTag = sheetTitleTag(sheet, "pop-title"),
            ) {
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                    SheetBody(model, state, sheet, focus)
                }
            }
        }

        if (question != null) QuestionDialog(model, question)
    }
}

/** The control a panel opens under (W4): the button that opened it. */
private fun anchorOf(sheet: TagsSheet, state: TagsState): String = when (sheet) {
    is TagsSheet.NewTag -> if (sheet.parentId == null) "tag-new" else "tag-new-sub"
    TagsSheet.Rename -> "tag-rename"
    TagsSheet.Move -> "tag-move"
    TagsSheet.Kind -> "tag-kind"
    TagsSheet.NewKind -> "kind-new"
    is TagsSheet.RenameKind -> "kind-${state.kinds.indexOfFirst { it.id == sheet.kindId }}-edit"
}

/**
 * The open tag's pane (`size-pane`, W1 to W3): a back arrow to its parent on a sub-tag (Alt+Left), its name and ✕
 * (Esc), then its commands in the header (Rename, Move under…, Kind: …, Delete… last), then its page.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TagPane(open: OpenTag, model: TagsModel, anchored: (String) -> Modifier, onAddItems: () -> Unit, onShowItems: () -> Unit) {
    val p = LocalPalette.current
    val s = LocalStrings.current
    Column(
        Modifier
            .testTag("tag-pane")
            .width(sizeToken("pane"))
            .fillMaxHeight()
            .background(p.bg)
            .startBar(sizeToken("rule"), p.rule),
    ) {
        Column(Modifier.fillMaxWidth().padding(top = spaceToken("s"), bottom = spaceToken("s"))) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = sizeToken("target"))
                    .padding(start = if (open.parent != null) spaceToken("s") else spaceToken("gutter"), end = spaceToken("s")),
                horizontalArrangement = Arrangement.spacedBy(spaceToken("xs")),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (open.parent != null) {
                    Tip(s.keyUp) { IconButton(LineIcons.back, s.back, model::up, testTag = "tag-up") }
                }
                BasicText(open.tag.name, Modifier.testTag("tag-title").weight(1f).semantics { heading() }, style = type("title", p.ink))
                Tip(s.keyEscape) { IconButton(LineIcons.x, s.close, model::close, testTag = "tag-close") }
            }
            FlowRow(
                Modifier.fillMaxWidth().padding(start = spaceToken("gutter"), end = spaceToken("gutter"), top = spaceToken("xs")),
                horizontalArrangement = Arrangement.spacedBy(spaceToken("s")),
                verticalArrangement = Arrangement.spacedBy(spaceToken("s")),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Tip(s.keyRename) {
                    ActionButton(
                        s.rename, { model.openSheet(TagsSheet.Rename) }, testTag = "tag-rename", kind = ButtonKind.Ghost,
                        modifier = anchored("tag-rename"), icon = LineIcons.pencil,
                    )
                }
                Tip(s.keyMove) {
                    ActionButton(
                        s.moveUnder, { model.openSheet(TagsSheet.Move) }, testTag = "tag-move", kind = ButtonKind.Ghost,
                        modifier = anchored("tag-move"), icon = LineIcons.moveUnder,
                    )
                }
                ActionButton(
                    s.kindIs(open.kind?.shownName ?: s.kindNone), { model.openSheet(TagsSheet.Kind) }, testTag = "tag-kind",
                    kind = ButtonKind.Ghost, modifier = anchored("tag-kind"), icon = LineIcons.kind,
                )
                Tip(s.keyDelete) {
                    TextButton(s.deleteTagWindows, LineIcons.bin, { model.launch { requestDelete() } }, testTag = "tag-delete", strong = true)
                }
            }
        }
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = spaceToken("l"))) {
            TagPage(open, model, onShowItems, actsTop = spaceToken("m"), anchor = anchored, onAddItems = onAddItems)
        }
    }
}

/**
 * A question over a scrim that covers the window (the Item page's W4): `size-panel-wide` wide, centred, 30 % down, the
 * buttons at the right; Keep it has the focus, so Enter keeps. Esc keeps too (the screen's keys).
 */
@Composable
private fun QuestionDialog(model: TagsModel, question: TagsQuestion) {
    val p = LocalPalette.current
    val s = LocalStrings.current
    val keep = remember { FocusRequester() }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        Box(Modifier.matchParentSize().background(p.scrim).pointerInput(Unit) { detectTapGestures { } })
        val shape = shapeToken("control")
        Column(
            Modifier
                .testTag("${questionStem(question)}-dialog")
                .align(Alignment.TopCenter)
                .padding(top = maxHeight * 0.3f)
                .width(sizeToken("panel-wide"))
                .semantics { paneTitle = question.title }
                .clip(shape)
                .background(p.bg)
                .border(sizeToken("rule-strong"), p.ink, shape)
                .padding(spaceToken("l")),
        ) {
            QuestionBody(question, model, keep, Modifier.widthIn(min = DIALOG_BUTTON_MIN)) { keepIt, confirm ->
                Row(
                    Modifier.fillMaxWidth().padding(top = spaceToken("l"), bottom = spaceToken("s")),
                    horizontalArrangement = Arrangement.spacedBy(spaceToken("s"), Alignment.End),
                ) {
                    Tip(s.keyEscape) { keepIt() }
                    confirm()
                }
            }
        }
    }
}
