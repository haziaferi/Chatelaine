package com.hazia.chatelaine.ui.trash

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
import androidx.compose.foundation.layout.width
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.hazia.chatelaine.ui.SystemBack
import com.hazia.chatelaine.ui.components.ActionButton
import com.hazia.chatelaine.ui.components.ButtonKind
import com.hazia.chatelaine.ui.components.EmptyState
import com.hazia.chatelaine.ui.components.FailureBar
import com.hazia.chatelaine.ui.components.Icon
import com.hazia.chatelaine.ui.components.IconButton
import com.hazia.chatelaine.ui.components.LineIcons
import com.hazia.chatelaine.ui.components.PLACE_PATH_SEPARATOR
import com.hazia.chatelaine.ui.components.UndoBar
import com.hazia.chatelaine.ui.components.bottomRule
import com.hazia.chatelaine.ui.components.shapeToken
import com.hazia.chatelaine.ui.components.sizeToken
import com.hazia.chatelaine.ui.components.spaceToken
import com.hazia.chatelaine.ui.components.type
import com.hazia.chatelaine.ui.i18n.LocalStrings
import com.hazia.chatelaine.ui.i18n.Strings
import com.hazia.chatelaine.ui.nav.Navigator
import com.hazia.chatelaine.ui.nav.Route
import com.hazia.chatelaine.ui.theme.LocalPalette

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
    val state by model.state.collectAsState()
    val p = LocalPalette.current
    val s = LocalStrings.current
    SystemBack(enabled = state.asking) { model.keep() }

    Box(Modifier.fillMaxSize().background(p.bg)) {
        Column(
            Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)
                .then(if (wide) Modifier.widthIn(max = sizeToken("content")) else Modifier),
        ) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = sizeToken("target"))
                    .padding(start = spaceToken("xs"), end = spaceToken("gutter"), top = spaceToken("s"), bottom = spaceToken("s")),
                horizontalArrangement = Arrangement.spacedBy(spaceToken("xs")),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(LineIcons.back, s.back, { nav.back() }, testTag = "trash-back")
                BasicText(s.navTrash, Modifier.testTag("trash-title").semantics { heading() }, style = type("title", p.ink))
            }
            when {
                state.loading -> Box(Modifier.weight(1f))
                state.empty -> Box(Modifier.weight(1f).fillMaxWidth()) { EmptyState(s.trashEmptyTitle, s.trashWhy) }
                else -> {
                    BasicText(
                        s.trashWhy,
                        Modifier.testTag("trash-why").padding(horizontal = spaceToken("gutter")).padding(bottom = spaceToken("s")),
                        style = type("meta", p.sub),
                    )
                    val focus = LocalFocusManager.current
                    LazyColumn(
                        Modifier.testTag("trash-list").weight(1f, fill = false).fillMaxWidth().onPreviewKeyEvent { e ->
                            // Decision 6: each row has one control, Restore, so the arrows step row by row.
                            when {
                                e.type != KeyEventType.KeyDown -> false
                                e.key == Key.DirectionDown -> focus.moveFocus(FocusDirection.Next)
                                e.key == Key.DirectionUp -> focus.moveFocus(FocusDirection.Previous)
                                else -> false
                            }
                        },
                    ) {
                        itemsIndexed(state.rows, key = { _, row -> row.itemId }) { i, row ->
                            TrashRowView(i, row) { model.launch { restore(row.itemId) } }
                        }
                    }
                    ActionButton(
                        s.emptyTrashAction, model::askEmpty, testTag = "trash-empty", kind = ButtonKind.Secondary,
                        icon = LineIcons.bin,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = spaceToken("gutter"), vertical = spaceToken("l")),
                    )
                }
            }
            TrashFoot(state, openItem, Modifier.padding(horizontal = spaceToken("gutter"), vertical = spaceToken("s")))
        }
        if (state.asking) EmptyQuestion(state.rows.size, model, wide)
    }
}

/** One deleted item: its name, "23 days left · Bathroom › Cabinet" (`-meta`, the warning icon `-soon`), Restore. */
@Composable
private fun TrashRowView(i: Int, row: TrashRow, onRestore: () -> Unit) {
    val p = LocalPalette.current
    val s = LocalStrings.current
    Row(
        Modifier.testTag("trash-row-$i").fillMaxWidth().bottomRule(sizeToken("rule"), p.rule)
            .padding(start = spaceToken("gutter"), end = spaceToken("gutter"), top = spaceToken("m"), bottom = spaceToken("m")),
        horizontalArrangement = Arrangement.spacedBy(spaceToken("s")),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spaceToken("xs"))) {
            BasicText(row.name, style = type("name", p.ink))
            Row(horizontalArrangement = Arrangement.spacedBy(spaceToken("xs")), verticalAlignment = Alignment.CenterVertically) {
                // The warning icon carries "soon" in colour-error; the words stay in ink's sub (look.md's status colours).
                if (row.soon) Icon(LineIcons.warning, Modifier.testTag("trash-row-$i-soon"), size = sizeToken("icon-small"), color = p.error)
                BasicText(rowMeta(s, row), Modifier.testTag("trash-row-$i-meta"), style = type("meta", p.sub))
            }
        }
        ActionButton(s.restore, onRestore, testTag = "trash-restore-$i", kind = ButtonKind.Secondary)
    }
}

/** "23 days left · Chest of drawers › Drawer 2", or "… · Not placed". */
internal fun rowMeta(s: Strings, row: TrashRow): String =
    s.daysLeft(row.daysLeft) + " · " + (if (row.place.isEmpty()) s.notPlacedLabel else row.place.joinToString(PLACE_PATH_SEPARATOR))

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

/**
 * "Empty the trash?" (decision 4): what goes for good, Keep them (outlined, focused, so Enter keeps) and Empty trash
 * (filled). Over a scrim, a third of the way down; on Windows `size-panel-wide` wide, the buttons at the right. Esc
 * keeps them.
 */
@Composable
private fun EmptyQuestion(n: Int, model: TrashModel, wide: Boolean) {
    val p = LocalPalette.current
    val s = LocalStrings.current
    val keep = remember { FocusRequester() }
    LaunchedEffect(Unit) { keep.requestFocus() }
    BoxWithConstraints(
        Modifier.fillMaxSize().onPreviewKeyEvent { e ->
            if (e.type == KeyEventType.KeyDown && e.key == Key.Escape) {
                model.keep()
                true
            } else {
                false
            }
        },
    ) {
        Box(Modifier.matchParentSize().background(p.scrim).pointerInput(Unit) { detectTapGestures { } })
        val shape = shapeToken("control")
        Column(
            Modifier
                .testTag("empty-trash-dialog")
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(start = spaceToken("gutter"), end = spaceToken("gutter"), top = maxHeight * 0.3f)
                .then(if (wide) Modifier.width(sizeToken("panel-wide")) else Modifier.fillMaxWidth())
                .semantics { paneTitle = s.emptyTrashTitle }
                .background(p.bg, shape)
                .border(sizeToken("rule-strong"), p.ink, shape)
                .padding(spaceToken("l")),
        ) {
            BasicText(s.emptyTrashTitle, Modifier.testTag("empty-trash-title").semantics { heading() }, style = type("title", p.ink))
            BasicText(s.emptyTrashBody(n), Modifier.testTag("empty-trash-body").padding(top = spaceToken("s")), style = type("body", p.ink))
            Row(
                Modifier.fillMaxWidth().padding(top = spaceToken("l"), bottom = spaceToken("s")),
                horizontalArrangement = if (wide) Arrangement.spacedBy(spaceToken("s"), Alignment.End) else Arrangement.spacedBy(spaceToken("s")),
            ) {
                val button = if (wide) Modifier.widthIn(min = DIALOG_BUTTON) else Modifier.weight(1f)
                ActionButton(
                    s.keepThem, model::keep, testTag = "empty-trash-keep", kind = ButtonKind.Secondary,
                    modifier = button.focusRequester(keep),
                )
                ActionButton(
                    s.emptyTrash, { model.launch { empty() } }, testTag = "empty-trash-confirm", kind = ButtonKind.Primary,
                    modifier = button,
                )
            }
        }
    }
}

/** The dialog buttons' least width on Windows, as the Item page's delete question. */
private val DIALOG_BUTTON = 120.dp
