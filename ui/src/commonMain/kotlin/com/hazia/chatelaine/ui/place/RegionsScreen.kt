package com.hazia.chatelaine.ui.place

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.hazia.chatelaine.ui.components.ActionButton
import com.hazia.chatelaine.ui.components.ButtonKind
import com.hazia.chatelaine.ui.components.FailureBar
import com.hazia.chatelaine.ui.components.Icon
import com.hazia.chatelaine.ui.components.IconButton
import com.hazia.chatelaine.ui.components.LineIcons
import com.hazia.chatelaine.ui.components.SearchField
import com.hazia.chatelaine.ui.components.UndoBar
import com.hazia.chatelaine.ui.components.WithEnd
import com.hazia.chatelaine.ui.components.bottomRule
import com.hazia.chatelaine.ui.components.enterDoes
import com.hazia.chatelaine.ui.components.focusRing
import com.hazia.chatelaine.ui.components.pickEnds
import com.hazia.chatelaine.ui.components.rememberPicture
import com.hazia.chatelaine.ui.components.rememberSource
import com.hazia.chatelaine.ui.components.sizeToken
import com.hazia.chatelaine.ui.components.spaceToken
import com.hazia.chatelaine.ui.components.topRule
import com.hazia.chatelaine.ui.components.type
import com.hazia.chatelaine.ui.i18n.LocalStrings
import com.hazia.chatelaine.ui.item.FieldLabel
import com.hazia.chatelaine.ui.item.TextButton
import com.hazia.chatelaine.ui.theme.LocalPalette

/*
 * The marking screen (docs/design/camera.md decisions 8–10): the phone's (`Route.Regions`) in `androidMain`, Windows'
 * (the window's main area, a side panel) in `desktopMain`. What both draw the same is here.
 */

/**
 * Marking items on a place's photo. [onOpenItem] opens an item (a Marked row, Open, Windows' double-click), [onClose]
 * leaves (back, Esc, or the place or its photo gone).
 */
@Composable
fun RegionsScreen(
    model: RegionsModel,
    photoBytes: (String) -> ByteArray?,
    onOpenItem: (String) -> Unit,
    onClose: () -> Unit,
) = RegionsLayout(model, photoBytes, onOpenItem, onClose)

@Composable
internal expect fun RegionsLayout(
    model: RegionsModel,
    photoBytes: (String) -> ByteArray?,
    onOpenItem: (String) -> Unit,
    onClose: () -> Unit,
)

/**
 * The whole photo (`regions-photo`), as large as fits, with its frames named (`region-N`, `-name`); the selected one
 * heavier, a frame being drawn or named dashed (`region-M`, after the marks). A drag draws a frame; a tap
 * or click selects the frame under it; [wide] (Windows), a double-click opens its item.
 */
@Composable
internal fun RegionsPhoto(
    model: RegionsModel,
    state: RegionsState,
    photoBytes: (String) -> ByteArray?,
    onOpenItem: (String) -> Unit,
    wide: Boolean,
    modifier: Modifier = Modifier,
    fill: Boolean = true,
) {
    val photo = state.photo ?: return
    val s = LocalStrings.current
    val image = rememberPicture(photo.hash, photo.present, photoBytes)
    val whole = FrameBox(0.0, 0.0, 1.0, 1.0)
    val frames = state.marks.mapIndexed { i, m ->
        PhotoFrame(
            m.box, "region-$i", m.name, name = m.name,
            look = if (m.regionId == state.selected) FrameLook.Selected else FrameLook.Plain,
            selectable = true, onClick = { model.select(m.regionId) },
        )
    } + listOfNotNull((state.drawing ?: state.pending)?.let { PhotoFrame(it, "region-${state.marks.size}", s.newFrame, look = FrameLook.New) })
    FittedPhoto(aspectOf(image), modifier, fill) { fit ->
        FramedPicture(
            image, photo.present, whole, frames,
            modifier = fit.testTag("regions-photo")
                .semantics { contentDescription = s.photoOf(state.place?.name.orEmpty()) }
                .photoDrags(model)
                .photoTaps(
                    whole,
                    onTap = model::tapAt,
                    onDoubleTap = if (!wide) null else { x, y -> model.markAt(x, y)?.let { onOpenItem(it.itemId) } },
                ),
        )
    }
}

/**
 * "Marked (3)" (`marked`): a row per mark (`marked-N`) opening its item, its ✕ (`marked-N-remove`) removing the mark
 * with Undo; the selected mark's row lit. Then "Not marked yet: …" (`marked-unmarked`) naming the place's items with
 * no mark.
 */
@Composable
internal fun MarkedList(model: RegionsModel, state: RegionsState, onOpenItem: (String) -> Unit, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    val s = LocalStrings.current
    Column(modifier.testTag("marked").fillMaxWidth()) {
        FieldLabel(s.markedCount(state.marks.size), "marked-label")
        state.marks.forEachIndexed { i, mark ->
            val source = rememberSource()
            val lit = mark.regionId == state.selected
            WithEnd(
                {
                    Row(horizontalArrangement = Arrangement.spacedBy(spaceToken("m")), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(LineIcons.x, s.removeMarkOn(mark.name), { model.save { remove(mark.regionId) } }, testTag = "marked-$i-remove")
                        Icon(LineIcons.chevron, color = p.sub)
                    }
                },
                Modifier.testTag("marked-$i").fillMaxWidth().heightIn(min = sizeToken("target"))
                    .background(if (lit) p.selected else Color.Transparent)
                    .bottomRule(sizeToken("rule"), p.rule)
                    .focusRing(source, RectangleShape)
                    .clickable(interactionSource = source, indication = null, role = Role.Button) { onOpenItem(mark.itemId) }
                    .semantics { selected = lit }
                    .padding(start = spaceToken("xs"), end = spaceToken("s"), top = spaceToken("s"), bottom = spaceToken("s")),
                space = spaceToken("m"),
                under = Alignment.End,
            ) {
                BasicText(mark.name, style = type("name", p.ink))
            }
        }
        if (state.unmarked.isNotEmpty()) {
            BasicText(
                s.notMarkedYet(state.unmarked.joinToString(", ")),
                Modifier.testTag("marked-unmarked").padding(start = spaceToken("xs"), end = spaceToken("xs"), top = spaceToken("xs")),
                style = type("meta", p.sub),
            )
        }
    }
}

/** The name in the selected mark's bar keeps this width, more at a larger text size: a button that would take it goes under. */
private val NAME_MIN = 120.dp

/** The selected mark's bar (`region-selected`): its name, Open (`region-open`), Remove mark (`region-remove`). */
@Composable
internal fun SelectedBar(model: RegionsModel, mark: Mark, onOpenItem: (String) -> Unit, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    val s = LocalStrings.current
    val nameMin = NAME_MIN * LocalDensity.current.fontScale
    FlowRow(
        modifier.testTag("region-selected").fillMaxWidth().background(p.surface).topRule(sizeToken("rule"), p.rule)
            .padding(start = spaceToken("gutter"), end = spaceToken("gutter"), top = spaceToken("s"), bottom = spaceToken("l")),
        horizontalArrangement = Arrangement.spacedBy(spaceToken("s")),
        verticalArrangement = Arrangement.spacedBy(spaceToken("s")),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(
            mark.name, Modifier.testTag("region-selected-name").weight(1f).widthIn(min = nameMin),
            style = type("name", p.ink),
        )
        ActionButton(s.openItem, { onOpenItem(mark.itemId) }, testTag = "region-open", kind = ButtonKind.Secondary, icon = LineIcons.chevron)
        TextButton(s.removeMark, LineIcons.x, { model.save { remove(mark.regionId) } }, testTag = "region-remove", strong = true, underlined = false)
    }
}

/** The undo bar (Search's): "Mark on Bleach removed" or "Moved Drain cleaner here", Undo; or a failed write's line. */
@Composable
internal fun RegionsFootBar(model: RegionsModel, state: RegionsState, modifier: Modifier = Modifier, undoTip: String? = null) {
    val s = LocalStrings.current
    val undo = state.undo
    SideEffect { model.drawn(state) }
    when {
        state.failed -> key(state.failures) {
            FailureBar(s.itemActionFailed, modifier, textTag = "regions-failed-text", iconTag = "regions-failed-icon")
        }
        undo != null -> key(state.undos) {
            UndoBar(
                when (undo) {
                    is RegionUndo.Removed -> s.markRemoved(undo.name)
                    is RegionUndo.Moved -> s.movedHere(undo.name)
                },
                { model.save { undo() } },
                modifier,
                textTag = "region-removed-text",
                actionTag = "region-undo",
                undoTip = undoTip,
            )
        }
    }
}

/**
 * The picker's body (decision 9): "Find an item" (`region-find`, focused), "In this place" (unmarked first, a marked
 * one reading "marked once"), "Other items" from what is typed (marking one moves it here), and a name no item has as
 * "New item “…”" / "Made here, in …" (`region-new`). Rows `region-item-N`. The keyboard's Done (Enter on Windows, on
 * the row picked too) does what the button at the foot says.
 */
@Composable
internal fun ColumnScope.PickerBody(model: RegionsModel, state: RegionsState, focus: FocusRequester) {
    val p = LocalPalette.current
    val s = LocalStrings.current
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    SearchField(
        state.find, model::setFind, Modifier.focusRequester(focus), testTag = "region-find", placeholder = s.findAnItem,
        icon = LineIcons.find, label = s.findAnItem,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
        // As the button at the foot; with nothing picked it is off, and Done only puts the keyboard away.
        keyboardActions = KeyboardActions(onDone = {
            if (model.state.value.picked != null) model.save { confirm() } else defaultKeyboardAction(ImeAction.Done)
        }),
    )
    val enter = Modifier.enterDoes({ model.state.value.picked != null }) { model.save { confirm() } }
    val newName = state.newName
    if (newName != null) {
        Heading(s.noItemCalled(newName), "region-new-heading")
        PickLine(
            s.newItemNamed(newName), s.madeHere(state.place?.name.orEmpty()), state.picked == RegionPick.New,
            { model.pickNew() }, "region-new", LineIcons.plus, enter,
        )
    }
    var n = 0
    if (state.inPlace.isNotEmpty()) {
        Heading(s.inThisPlace, "region-here-heading")
        state.inPlace.forEach { row ->
            val i = n++
            PickLine(
                row.item.name, null, state.picked == RegionPick.Existing(row.item.id), { model.pick(row.item.id) },
                "region-item-$i", LineIcons.pin, enter, meta = row.marks.takeIf { it > 0 }?.let(s::markedTimes),
            )
        }
    }
    Heading(s.otherItems, "region-other-heading")
    if (state.find.isBlank()) {
        BasicText(s.otherItemsHint, Modifier.testTag("region-other-hint").padding(bottom = spaceToken("s")), style = type("meta", p.sub))
    }
    state.others.forEach { row ->
        val i = n++
        PickLine(
            row.item.name, null, state.picked == RegionPick.Existing(row.item.id), { model.pick(row.item.id) },
            "region-item-$i", LineIcons.moveRight, enter,
        )
    }
}

/** The picker's foot: Mark it, or Make and mark it for a new item (`region-confirm`), until something is picked disabled. */
@Composable
internal fun PickerConfirm(model: RegionsModel, state: RegionsState, modifier: Modifier = Modifier) {
    val s = LocalStrings.current
    ActionButton(
        if (state.picked == RegionPick.New) s.makeAndMarkIt else s.markIt, { model.save { confirm() } },
        testTag = "region-confirm", kind = ButtonKind.Primary, enabled = state.picked != null, modifier = modifier.fillMaxWidth(),
    )
}

@Composable
private fun Heading(text: String, tag: String) {
    BasicText(
        text, Modifier.testTag(tag).padding(top = spaceToken("l"), bottom = spaceToken("xs")).semantics { heading() },
        style = type("meta-strong", LocalPalette.current.sub),
    )
}

/** A picker row: [icon], [label] over [sub], [meta] at its end; [picked] lit, with [enter] on it. */
@Composable
private fun PickLine(
    label: String,
    sub: String?,
    picked: Boolean,
    onClick: () -> Unit,
    tag: String,
    icon: com.hazia.chatelaine.ui.components.LineIcon,
    enter: Modifier,
    meta: String? = null,
) {
    val p = LocalPalette.current
    val source = rememberSource()
    Row(
        Modifier.testTag(tag).fillMaxWidth().heightIn(min = sizeToken("target"))
            .background(if (picked) p.selected else Color.Transparent)
            .bottomRule(sizeToken("rule"), p.rule)
            .focusRing(source, RectangleShape)
            .then(if (picked) enter else Modifier)
            .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick)
            .semantics { selected = picked }
            .padding(horizontal = spaceToken("xs"), vertical = spaceToken("xs")),
        horizontalArrangement = Arrangement.spacedBy(spaceToken("m")),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon)
        WithEnd(pickEnds(meta, picked, tag), Modifier.weight(1f), under = if (meta == null) Alignment.End else Alignment.Start) {
            Column {
                BasicText(label, style = type("body", p.ink))
                if (sub != null) BasicText(sub, style = type("meta", p.sub))
            }
        }
    }
}
