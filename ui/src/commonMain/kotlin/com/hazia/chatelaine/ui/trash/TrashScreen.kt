package com.hazia.chatelaine.ui.trash

import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.BasicText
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
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import com.hazia.chatelaine.ui.ReadWhileShown
import com.hazia.chatelaine.ui.SystemBack
import com.hazia.chatelaine.ui.components.ActionButton
import com.hazia.chatelaine.ui.components.ButtonKind
import com.hazia.chatelaine.ui.components.EmptyState
import com.hazia.chatelaine.ui.components.FailureBar
import com.hazia.chatelaine.ui.components.Icon
import com.hazia.chatelaine.ui.components.IconButton
import com.hazia.chatelaine.ui.components.LineIcons
import com.hazia.chatelaine.ui.components.NO_PLACE
import com.hazia.chatelaine.ui.components.PLACE_PATH_SEPARATOR
import com.hazia.chatelaine.ui.components.QuestionDialog
import com.hazia.chatelaine.ui.components.Tip
import com.hazia.chatelaine.ui.components.UndoBar
import com.hazia.chatelaine.ui.components.WithEnd
import com.hazia.chatelaine.ui.components.bottomRule
import com.hazia.chatelaine.ui.components.crowded
import com.hazia.chatelaine.ui.components.keepsKeys
import com.hazia.chatelaine.ui.components.sizeToken
import com.hazia.chatelaine.ui.components.spaceToken
import com.hazia.chatelaine.ui.components.takesKeys
import com.hazia.chatelaine.ui.components.type
import com.hazia.chatelaine.ui.i18n.LocalStrings
import com.hazia.chatelaine.ui.i18n.Strings
import com.hazia.chatelaine.ui.nav.Navigator
import com.hazia.chatelaine.ui.nav.Route
import com.hazia.chatelaine.ui.theme.LocalPalette
import com.hazia.chatelaine.ui.components.LocalKeyboard

/**
 * The trash (docs/design/trash.md), reached from Settings: the title and back, what the trash is, the deleted items
 * newest first, each with its days left (the warning icon at three or fewer), its place and Restore; "Empty trash…"
 * under the list, which asks first (Keep them focused). After a restore the notice says where the item is, with Open.
 * [wide] is Windows: the list held to `size-content` under the title, and the question a dialog over the window;
 * Esc closes the question first, then goes back (the app's Esc); Up and Down move between the rows' Restore.
 * [openItem] is the notice's Open: the Item page, or on Windows Search's pane.
 */
@Composable
fun TrashScreen(model: TrashModel, nav: Navigator, wide: Boolean, openItem: (String) -> Unit = { nav.open(Route.Item(it)) }) {
    ReadWhileShown(model.reads)
    val state by model.state.collectAsState()
    val p = LocalPalette.current
    val s = LocalStrings.current
    SystemBack(enabled = state.asking) { model.keep() }

    val focus = LocalFocusManager.current
    val root = remember { FocusRequester() }
    val list = remember { FocusRequester() }
    val next = remember { FocusRequester() }
    var rootFocused by remember { mutableStateOf(false) }
    var listFocused by remember { mutableStateOf(false) }
    // The row being restored and its place in the list: once it has gone, the next row's Restore takes the focus.
    var restoring by remember { mutableStateOf<Pair<String, Int>?>(null) }
    if (wide) {
        val keyboard = LocalKeyboard.current
        var asked by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) { root.requestFocus() }
        LaunchedEffect(state.asking) {
            if (state.asking) keyboard.opened() else if (asked && !keyboard.back()) root.requestFocus()
            asked = state.asking
        }
        LaunchedEffect(state.rows) {
            if (restoring?.let { (id, _) -> state.rows.none { it.itemId == id } } == true) {
                if (state.rows.isNotEmpty()) next.requestFocus()
                restoring = null
            }
        }
    }

    /** Decision 6: each row has one control, Restore, so the arrows step row by row; from the screen, to the first. */
    fun onKey(e: KeyEvent): Boolean = when {
        e.type != KeyEventType.KeyDown || model.state.value.asking -> false
        e.key == Key.DirectionDown && rootFocused -> list.requestFocus()
        e.key == Key.DirectionDown && listFocused -> focus.moveFocus(FocusDirection.Next)
        e.key == Key.DirectionUp && listFocused -> focus.moveFocus(FocusDirection.Previous)
        else -> false
    }

    Box(
        Modifier.fillMaxSize().background(p.bg).then(
            if (wide) {
                Modifier.onPreviewKeyEvent(::onKey).keepsKeys(root).onFocusChanged { rootFocused = it.isFocused }.takesKeys()
            } else {
                Modifier
            },
        ),
    ) {
        BoxWithConstraints(
            Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)
                .then(if (wide) Modifier.widthIn(max = sizeToken("content")) else Modifier),
        ) {
            val crowded = crowded(maxHeight)
            Column(Modifier.fillMaxSize()) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = sizeToken("target"))
                        .padding(start = spaceToken("xs"), end = spaceToken("gutter"), top = spaceToken("s"), bottom = spaceToken("s")),
                    horizontalArrangement = Arrangement.spacedBy(spaceToken("xs")),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Tip(if (wide) s.keyEscape else null) { IconButton(LineIcons.back, s.back, { nav.back() }, testTag = "trash-back") }
                    BasicText(s.navTrash, Modifier.testTag("trash-title").semantics { heading() }, style = type("title", p.ink))
                }
                when {
                    state.loading -> Box(Modifier.weight(1f))
                    state.empty -> Box(Modifier.weight(1f).fillMaxWidth()) { EmptyState(s.trashEmptyTitle, s.trashWhy) }
                    else -> {
                        val why = @Composable {
                            BasicText(
                                s.trashWhy,
                                Modifier.testTag("trash-why").padding(horizontal = spaceToken("gutter")).padding(bottom = spaceToken("s")),
                                style = type("meta", p.sub),
                            )
                        }
                        val empty = @Composable {
                            ActionButton(
                                s.emptyTrashAction, model::askEmpty, testTag = "trash-empty", kind = ButtonKind.Secondary,
                                icon = LineIcons.bin,
                                modifier = Modifier.fillMaxWidth().padding(horizontal = spaceToken("gutter"), vertical = spaceToken("l")),
                            )
                        }
                        if (!crowded) why()
                        LazyColumn(
                            Modifier.testTag("trash-list").weight(1f, fill = false).fillMaxWidth()
                                .onFocusChanged { listFocused = it.hasFocus }.focusRequester(list).focusGroup(),
                        ) {
                            if (crowded) item("why") { why() }
                            itemsIndexed(state.rows, key = { _, row -> row.itemId }) { i, row ->
                                val takesNext = restoring?.let { minOf(it.second, state.rows.lastIndex) == i } == true
                                TrashRowView(i, row, if (takesNext) Modifier.focusRequester(next) else Modifier) {
                                    restoring = row.itemId to i
                                    model.launch { restore(row.itemId) }
                                }
                            }
                            if (crowded) item("empty") { empty() }
                        }
                        if (!crowded) empty()
                    }
                }
                TrashFoot(state, openItem, Modifier.padding(horizontal = spaceToken("gutter"), vertical = spaceToken("s")))
            }
        }
        if (state.asking) EmptyQuestion(state.rows.size, model, wide)
    }
}

/** One deleted item: its name, "23 days left · Bathroom › Cabinet" (`-meta`, the warning icon `-soon`), Restore. */
@Composable
private fun TrashRowView(i: Int, row: TrashRow, restoreModifier: Modifier, onRestore: () -> Unit) {
    val p = LocalPalette.current
    val s = LocalStrings.current
    // Restore goes under a name whose words it would break (R154).
    WithEnd(
        end = {
            ActionButton(
                s.restore, onRestore, testTag = "trash-restore-$i", kind = ButtonKind.Secondary,
                // Every row's button reads "Restore": a screen reader hears which item.
                modifier = restoreModifier, spoken = s.restoreNamed(row.name),
            )
        },
        modifier = Modifier.testTag("trash-row-$i").fillMaxWidth().bottomRule(sizeToken("rule"), p.rule)
            .padding(start = spaceToken("gutter"), end = spaceToken("gutter"), top = spaceToken("m"), bottom = spaceToken("m")),
        space = spaceToken("s"),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(spaceToken("xs"))) {
            BasicText(row.name, style = type("name", p.ink))
            Row(horizontalArrangement = Arrangement.spacedBy(spaceToken("xs")), verticalAlignment = Alignment.CenterVertically) {
                // The warning icon carries "soon" in colour-error; the words stay in ink's sub (look.md's status colours).
                if (row.soon) Icon(LineIcons.warning, Modifier.testTag("trash-row-$i-soon"), size = sizeToken("icon-small"), color = p.error)
                val shown = rowMeta(s, row)
                val said = rowMeta(s, row, spoken = true)
                var meta = Modifier.testTag("trash-row-$i-meta")
                if (said != shown) meta = meta.clearAndSetSemantics { text = AnnotatedString(said) }
                BasicText(shown, meta, style = type("meta", p.sub))
            }
        }
    }
}

/** "23 days left · Chest of drawers › Drawer 2", or "… · –" ([spoken]: "… · Not placed"). */
internal fun rowMeta(s: Strings, row: TrashRow, spoken: Boolean = false): String {
    val noPlace = if (spoken) s.notPlacedLabel else NO_PLACE
    return s.daysLeft(row.daysLeft) + " · " + row.place.joinToString(PLACE_PATH_SEPARATOR).ifEmpty { noPlace }
}

/** Where the undo bar sits: the notice after a restore, with Open (`restored-text`, `restored-open`), or a failure. */
@Composable
private fun TrashFoot(state: TrashState, openItem: (String) -> Unit, modifier: Modifier) {
    val s = LocalStrings.current
    val back = state.restored
    when {
        back != null -> key(state.notices) {
            val text = when {
                back.place != null -> s.restoredIn(back.name, back.place)
                back.placeLost -> s.restoredUnplaced(back.name)
                else -> s.restoredNoPlace(back.name)
            }
            UndoBar(
                text, { openItem(back.itemId) }, modifier,
                actionLabel = s.openItem, textTag = "restored-text", actionTag = "restored-open",
            )
        }
        state.failed -> key(state.failures) {
            FailureBar(s.itemActionFailed, modifier, textTag = "trash-failed-text", iconTag = "trash-failed-icon")
        }
    }
}

/** "Empty the trash?" (decision 4): what goes for good, Keep them (focused) and Empty trash; Esc keeps them. */
@Composable
private fun EmptyQuestion(n: Int, model: TrashModel, wide: Boolean) {
    val s = LocalStrings.current
    QuestionDialog(
        "empty-trash", s.emptyTrashTitle, s.emptyTrashBody(n), s.keepThem, s.emptyTrash,
        model::keep, { model.launch { empty() } }, wide,
    )
}
