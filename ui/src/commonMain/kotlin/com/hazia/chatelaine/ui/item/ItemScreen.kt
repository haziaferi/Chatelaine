package com.hazia.chatelaine.ui.item

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hazia.chatelaine.data.FieldInput
import com.hazia.chatelaine.data.EarlierValue
import androidx.compose.foundation.Image
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import com.hazia.chatelaine.data.DeviceKind
import com.hazia.chatelaine.data.PhotoRef
import com.hazia.chatelaine.data.compareNames
import com.hazia.chatelaine.ui.components.LocalKeyboard
import com.hazia.chatelaine.ui.components.PickRow
import com.hazia.chatelaine.ui.components.WithEnd
import com.hazia.chatelaine.ui.components.tabMovesOn
import com.hazia.chatelaine.ui.place.FieldEntry
import com.hazia.chatelaine.ui.place.MoveKind
import com.hazia.chatelaine.ui.place.PathLink
import com.hazia.chatelaine.ui.place.PhotoQuestion
import com.hazia.chatelaine.ui.place.PlacePhotosQuestion
import com.hazia.chatelaine.ui.place.QuestionScroll
import com.hazia.chatelaine.ui.photo.LocalOpenCamera
import com.hazia.chatelaine.ui.photo.OutdatedLine
import com.hazia.chatelaine.ui.photo.PhotoNotice
import com.hazia.chatelaine.ui.search.tagPath
import com.hazia.chatelaine.ui.thisDeviceKind
import com.hazia.chatelaine.ui.components.ActionButton
import com.hazia.chatelaine.ui.components.ButtonKind
import com.hazia.chatelaine.ui.components.FailureBar
import com.hazia.chatelaine.ui.components.SHEET_FAILED_ICON
import com.hazia.chatelaine.ui.components.SHEET_FAILED_TEXT
import com.hazia.chatelaine.ui.components.Icon
import com.hazia.chatelaine.ui.components.IconButton
import com.hazia.chatelaine.ui.components.LineIcon
import com.hazia.chatelaine.ui.components.LineIcons
import com.hazia.chatelaine.ui.components.SearchField
import com.hazia.chatelaine.ui.components.TagPicker
import com.hazia.chatelaine.ui.components.TagPickerMode
import com.hazia.chatelaine.ui.components.ToggleChip
import com.hazia.chatelaine.ui.components.UndoBar
import com.hazia.chatelaine.ui.components.bottomRule
import com.hazia.chatelaine.ui.components.focusRing
import com.hazia.chatelaine.ui.components.shapeToken
import com.hazia.chatelaine.ui.components.sizeToken
import com.hazia.chatelaine.ui.components.spaceToken
import com.hazia.chatelaine.ui.components.type
import com.hazia.chatelaine.ui.fields.FieldOn
import com.hazia.chatelaine.ui.fields.LinkActions
import com.hazia.chatelaine.ui.fields.LinkBody
import com.hazia.chatelaine.ui.fields.LinkFoot
import com.hazia.chatelaine.ui.fields.LocalNewField
import com.hazia.chatelaine.ui.fields.fieldName
import com.hazia.chatelaine.ui.i18n.LocalStrings
import com.hazia.chatelaine.ui.i18n.Strings
import com.hazia.chatelaine.ui.nav.Navigator

import com.hazia.chatelaine.ui.theme.LocalPalette
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant
import com.hazia.chatelaine.ui.place.PlaceRows
import com.hazia.chatelaine.ui.place.MoveConfirm
import com.hazia.chatelaine.ui.place.placePath
import com.hazia.chatelaine.ui.fields.AddFieldRows
import com.hazia.chatelaine.ui.fields.byFieldName
import com.hazia.chatelaine.ui.components.rememberPicture
import androidx.compose.ui.platform.LocalDensity

/**
 * The Item page (docs/design/item.md). The phone's layout is a screen of its own, in `androidMain`; Windows' lives in
 * Search's item pane (W1), in `desktopMain`, where this function draws that pane's content on its own. Both draw the
 * record's test tags.
 */
@Composable
expect fun ItemScreen(model: ItemModel, nav: Navigator)

/* What both layouts share: the record's elements whose look and behaviour are the same on both ("same" in its table). */

/**
 * Where the open Item page's model is kept ([com.hazia.chatelaine.ui.AppSession]): one page at a time. [itemPage]
 * gives the open page's model for [itemId], or ends the open one and opens a page for it; [closeItemPage] ends the
 * open page (only that of [itemId], when given), its drafts saved first.
 */
interface ItemPages {
    fun itemPage(itemId: String): ItemModel
    fun closeItemPage(itemId: String? = null)

    /** Closed pages whose changes could not be saved, oldest first: Search names the newest, with "Open". */
    val unsavedItems: StateFlow<List<UnsavedItem>>

    /** Takes an unsaved page up again where items open (the phone's Item screen, Windows' pane). */
    fun openUnsaved(itemId: String)
}

/** A closed Item page whose changes are held, unsaved: its item and the name it showed. */
data class UnsavedItem(val itemId: String, val name: String)

/** How Many's field is this wide (the record: not a token on purpose, sized to a short number). */
val QUANTITY_FIELD_WIDTH = 96.dp

/** The split picker's field is this wide (as [QUANTITY_FIELD_WIDTH]). */
val SPLIT_FIELD_WIDTH = 72.dp

/** What the page's fields report to the layout: which text field has the focus (Windows' keys depend on it). */
internal class FieldFocus {
    var name by mutableStateOf(false)
    var quantity by mutableStateOf(false)
    var notes by mutableStateOf(false)

    /** A typed field of Fields (P10). */
    var typed by mutableStateOf(false)
    val any: Boolean get() = name || quantity || notes || typed

    /** Calls [onTaken] each time the focus goes to another kind of text field: the person writes on there. */
    suspend fun follow(onTaken: () -> Unit) =
        snapshotFlow { listOf(name, quantity, notes, typed).indexOf(true) }.drop(1).collect { if (it >= 0) onTaken() }
}

/**
 * What sits at the page's foot (the screen's on the phone, the pane's on Windows): the failure bar after a write that
 * failed (Quick add's decision 12 pattern: warning icon, ink edge, read out at once, a new bar for each failure), else
 * the undo bar. [undoTip] is Undo's Windows tooltip.
 */
@Composable
internal fun ItemFootBar(model: ItemModel, state: ItemPageState, modifier: Modifier, undoTip: String? = null) {
    val s = LocalStrings.current
    val undo = state.undo
    SideEffect { model.drawn(state) }
    when {
        state.failure != null && !state.saidInSheet -> key(state.failures) {
            FailureBar(if (state.failure == ItemFailure.Change) s.itemSaveFailed else s.itemActionFailed, modifier)
        }
        undo != null -> UndoBar(undoText(s, undo), { model.save { undo() } }, modifier, undoTip = undoTip)
    }
}

/** A field's label row (`name-label` …): a heading in `meta-strong` `colour-sub`, `size-target` tall, and [trailing]. */
@Composable
internal fun FieldLabel(text: String, testTag: String, trailing: @Composable () -> Unit = {}) {
    WithEnd(
        trailing,
        // The row is the heading (its Earlier values button stays a button of its own).
        Modifier.testTag(testTag).semantics(mergeDescendants = true) { heading() }.fillMaxWidth()
            .heightIn(min = sizeToken("target")),
        space = spaceToken("s"),
    ) {
        BasicText(text, style = type("meta-strong", LocalPalette.current.sub))
    }
}

/**
 * A text button: [icon] and [label], no outline. "Earlier values" (`name-earlier`: clock at `size-icon-small`, `meta`,
 * `size-target-min` tall) or, [strong], "Delete item" (`item-delete`: bin, `action`, underlined, `size-target` tall).
 */
@Composable
internal fun TextButton(
    label: String,
    icon: LineIcon,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
    strong: Boolean = false,
) {
    val p = LocalPalette.current
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val shape = shapeToken("control")
    Row(
        modifier
            .testTag(testTag)
            .then(LocalKeyboard.current.remembers(testTag))
            .heightIn(min = sizeToken(if (strong) "target" else "target-min"))
            .clip(shape)
            .focusRing(source, shape)
            .background(if (pressed) p.selected else Color.Transparent)
            .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = spaceToken(if (strong) "m" else "s")),
        horizontalArrangement = Arrangement.spacedBy(spaceToken(if (strong) "s" else "xs")),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, size = sizeToken(if (strong) "icon" else "icon-small"))
        val style = if (strong) type("action", p.ink).copy(textDecoration = TextDecoration.Underline) else type("meta", p.ink)
        BasicText(label, style = style, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * − or + (`qty-less`, `split-more` …): a `size-target` square with a `colour-edge` outline; disabled, its icon
 * `colour-sub`. [next] is the button that takes the keys where this press is the last one this button takes.
 */
@Composable
internal fun StepButton(
    icon: LineIcon,
    description: String,
    onClick: () -> Unit,
    testTag: String,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    next: FocusRequester? = null,
) {
    var focused by remember { mutableStateOf(false) }
    val p = LocalPalette.current
    val shape = shapeToken("control")
    Box(
        Modifier.size(sizeToken("target")).clip(shape).background(p.surface).border(sizeToken("rule"), p.edge, shape),
    ) {
        IconButton(
            icon, description,
            {
                if (focused) next?.requestFocus()
                onClick()
            },
            testTag = testTag, modifier = modifier.onFocusChanged { focused = it.isFocused }, enabled = enabled,
        )
    }
}

/**
 * A field like Search's, for a number (How many, the split picker): [width] wide, centred digits, a numeric keyboard
 * whose action key saves ([onDone]). Only digits are taken.
 */
@Composable
internal fun NumberField(
    value: String,
    onValue: (String) -> Unit,
    width: Dp,
    testTag: String,
    label: String,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = LocalPalette.current
    val source = remember { MutableInteractionSource() }
    BasicTextField(
        value = value,
        onValueChange = { t -> onValue(t.filter(Char::isDigit).take(MAX_DIGITS)) },
        modifier = modifier
            // A hardware Enter (Windows) saves as the keyboard's action key does.
            .onPreviewKeyEvent { e ->
                val enter = e.key == Key.Enter || e.key == Key.NumPadEnter
                if (enter && e.type == KeyEventType.KeyDown) onDone()
                enter
            }
            .testTag(testTag)
            .width(width)
            .heightIn(min = sizeToken("target"))
            .focusRing(source, shapeToken("control"))
            .bottomRule(sizeToken("rule-strong"), p.accent)
            .semantics { contentDescription = label },
        singleLine = true,
        textStyle = type("body", p.ink).copy(textAlign = TextAlign.Center),
        cursorBrush = SolidColor(p.ink),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        interactionSource = source,
        decorationBox = { inner ->
            Box(Modifier.heightIn(min = sizeToken("target")).padding(horizontal = spaceToken("xs")), contentAlignment = Alignment.Center) {
                if (value.isEmpty()) BasicText("–", style = type("body", p.sub).copy(textAlign = TextAlign.Center))
                inner()
            }
        },
    )
}

private const val MAX_DIGITS = 9

/**
 * The page's sections, the same on both layouts (P9–P14): the photos (and the photo question after a new count, a split or a move), Name
 * (with the refused-name message), Place, How many, Tags, Notes and Fields, each under its label with "Earlier values"
 * when it has any. [nameModifier] goes on the Name field (Windows' focus on open); [focus] reports the fields' focus to the layout; [anchor] lets Windows place a panel under
 * the control that opened it; [onOpenPlace] opens a place of the path, or one linked to, [onOpenItem] an item linked
 * to. Each field saves on its own: Enter (Name, How many, a typed field), leaving the field, or leaving the page.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ItemSections(
    model: ItemModel,
    state: ItemPageState,
    focus: FieldFocus,
    onOpenPlace: (String) -> Unit,
    onOpenItem: (String) -> Unit,
    nameModifier: Modifier = Modifier,
    quantityModifier: Modifier = Modifier,
    tagAddModifier: Modifier = Modifier,
    earlierModifier: (ItemGroup) -> Modifier = { Modifier },
    anchor: (String) -> Modifier = { Modifier },
) {
    val item = state.item ?: return
    val p = LocalPalette.current
    val s = LocalStrings.current
    val section = Modifier.fillMaxWidth().padding(start = spaceToken("gutter"), end = spaceToken("gutter"), top = spaceToken("l"))

    @Composable
    fun earlier(group: ItemGroup) {
        if (group in state.hasEarlier) {
            TextButton(
                s.earlierValues, LineIcons.clock, { model.openSheet(ItemSheet.Earlier(group)) },
                testTag = "${earlierPrefix(group)}-earlier", modifier = earlierModifier(group),
            )
        }
    }

    // The photos (P11), oldest first, then Add photo; the outdated line under them (camera.md decision 5); the question
    // after a new count, a split or a move (P14).
    val openCamera = LocalOpenCamera.current
    // Phone: the Add a photo sheet; Windows: the file picker at once (R21).
    val addPhoto: () -> Unit = {
        if (openCamera != null) model.openSheet(ItemSheet.AddPhoto()) else model.save { addPhotoFromPicker() }
    }
    Column(section) {
        PhotoStrip(model, state.photos, item.name, addPhoto, anchor("item-photo-add"))
        PhotoNotice(state.photoNotes, state.covered, model::photoNoticeShown, Modifier.padding(top = spaceToken("s")))
        if (item.photoOutdated && state.photos.isNotEmpty()) {
            val many = state.photos.size > 1
            OutdatedLine(
                "item-flag",
                if (openCamera != null) s.photoOutdatedLine(many) else s.photoOutdatedAddDesk(many),
                if (openCamera != null) s.newPhoto else s.addPhotoFile,
                if (openCamera != null) LineIcons.camera else LineIcons.imageAdd,
                onNew = addPhoto,
                onClear = { model.save { clearOutdated() } },
                modifier = Modifier.padding(top = spaceToken("s")),
                many = many,
            )
        }
        val ask = state.askPlaces
        val scroll = remember(model) { QuestionScroll({ focus.any }, model::wentToQuestion) }
        if (state.askPhoto) {
            PhotoQuestion(item.name, many = state.photos.size > 1, scroll = scroll, onClose = model::closePhotoQuestion) { outdated ->
                model.save { answerPhoto(outdated) }
            }
        } else if (ask != null) {
            PlacePhotosQuestion(ask, scroll = scroll, onClose = { model.save { closePlacePhotos() } }) { outdated ->
                model.save { answerPlacePhotos(outdated) }
            }
        }
    }

    // Name: edited where it is read (decision 9); a blank one is refused (decision 2).
    Column(section) {
        FieldLabel(s.nameLabel, "name-label") { earlier(ItemGroup.NAME) }
        var had by remember { mutableStateOf(false) }
        SearchField(
            state.draftName,
            model::editName,
            nameModifier.onFocusChanged {
                focus.name = it.isFocused
                if (had && !it.isFocused) model.save { commitName() }
                had = it.isFocused
            },
            testTag = "item-name",
            placeholder = "",
            icon = null,
            label = s.nameLabel,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { model.save { commitName() } }),
        )
        if (state.nameRefused) {
            FailureBar(
                s.nameNeeded(state.draftName),
                Modifier.testTag("name-error").padding(top = spaceToken("s")),
                textTag = "name-error-text",
                iconTag = "name-error-icon",
                inline = true,
            )
        }
    }

    // Place (P9, R30): the path, its parts links, the last bold; taken out, one line with its place; unplaced, "Not
    // placed". Move… (Place it… when unplaced), and Take out or Put back.
    Column(Modifier.testTag("item-place").then(section)) {
        FieldLabel(s.placeLabel, "place-label") { earlier(ItemGroup.PLACE) }
        val path = state.path
        when (state.placeState) {
            PlaceState.Unplaced -> Row(
                Modifier.testTag("item-place-none"),
                horizontalArrangement = Arrangement.spacedBy(spaceToken("xs")),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(LineIcons.pin, size = sizeToken("icon-small"), color = p.sub)
                BasicText(s.notPlacedLabel, style = type("meta", p.sub))
            }
            PlaceState.Placed -> FlowRow(
                Modifier.testTag("item-place-path"),
                horizontalArrangement = Arrangement.spacedBy(spaceToken("xs")),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                path.forEachIndexed { i, part ->
                    if (i > 0) BasicText("›", Modifier.clearAndSetSemantics { }, style = type("meta", p.sub))
                    PathLink(part.name, s.openPlace(part.name), { onOpenPlace(part.id) }, "item-place-path-$i", strong = i == path.lastIndex)
                }
            }
            PlaceState.Away -> BasicText(
                s.takenOutLine(path.joinToString(" › ") { it.name }), Modifier.testTag("item-place-path"), style = type("body", p.ink),
            )
        }
        FlowRow(
            Modifier.padding(top = spaceToken("s")),
            horizontalArrangement = Arrangement.spacedBy(spaceToken("s")),
            verticalArrangement = Arrangement.spacedBy(spaceToken("s")),
        ) {
            val unplaced = state.placeState == PlaceState.Unplaced
            ActionButton(
                if (unplaced) s.placeIt else s.move, model::openMove, testTag = "item-move", kind = ButtonKind.Secondary,
                modifier = anchor("item-move"), icon = LineIcons.moveRight,
            )
            // One button for both, so that the keyboard's focus stays on it as it turns from one into the other.
            val placed = state.placeState == PlaceState.Placed
            if (!unplaced) {
                ActionButton(
                    if (placed) s.takeOut else s.putBack, { model.save { if (placed) takeOut() else putBack() } },
                    testTag = if (placed) "item-takeout" else "item-putback", kind = ButtonKind.Secondary,
                    icon = if (placed) LineIcons.takeOut else LineIcons.putBack, keysName = "item-out",
                )
            }
        }
    }

    // How many (decision 3, R26).
    Column(section) {
        FieldLabel(s.quantityLabel, "quantity-label") { earlier(ItemGroup.QUANTITY) }
        QuantityRow(model, state, focus, quantityModifier)
    }

    // Tags (decision 5).
    Column(section) {
        FieldLabel(s.tagsLabel, "tags-label") { earlier(ItemGroup.TAGS) }
        state.tags.forEachIndexed { i, tag ->
            val label = state.tagLabels.getOrElse(i) { tag.name }
            Row(
                Modifier.testTag("tag-$i").semantics(mergeDescendants = true) {}.fillMaxWidth().heightIn(min = sizeToken("target"))
                    .bottomRule(sizeToken("rule"), p.rule).padding(start = spaceToken("xs")),
                horizontalArrangement = Arrangement.spacedBy(spaceToken("m")),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(LineIcons.tag)
                WithEnd(
                    { IconButton(LineIcons.x, s.removeTagNamed(label), { model.save { removeTag(tag.id) } }, testTag = "tag-$i-remove", tint = p.sub) },
                    Modifier.weight(1f), under = Alignment.End,
                ) { BasicText(label, style = type("body", p.ink)) }
            }
        }
        ActionButton(
            s.tagAdd, { model.openSheet(ItemSheet.AddTag) }, testTag = "item-tag-add", kind = ButtonKind.Secondary,
            modifier = tagAddModifier.fillMaxWidth().padding(top = spaceToken("l")), icon = LineIcons.plus, contentStart = true,
        )
    }

    // Notes: Enter makes a new line (decision 1); saved on leaving the field or the page.
    Column(section) {
        FieldLabel(s.notesLabel, "notes-label") { earlier(ItemGroup.NOTES) }
        NotesField(model, state, focus)
    }

    // Fields (P10, R43–R46): each edited as its type reads; Add field while there is a field the item does not have.
    Column(Modifier.testTag("fields").then(section)) {
        FieldLabel(s.fieldsLabel, "fields-label")
        LaunchedEffect(model, focus) { focus.follow(model::cursorPlaced) }
        byFieldName(state.fields, s) { it.def }.forEachIndexed { i, row ->
            val id = row.def.id
            // By its field: one that comes by sync above the field being typed in does not take the cursor.
            key(id) {
                FieldEntry(
                    row, i, state.fieldDrafts[id],
                    onEdit = { model.editField(id, it) },
                    onCommit = { model.save { commitField(id) } },
                    onCheck = { on -> model.save { setCheck(id, on) } },
                    onChoice = { option -> model.save { toggleChoice(id, option) } },
                    links = LinkActions(
                        onOpen = { if (it.isPlace) onOpenPlace(it.id) else onOpenItem(it.id) },
                        onRemove = { target -> model.save { removeLink(id, target.id) } },
                        onPick = { model.openSheet(ItemSheet.Link(id)) },
                        pickModifier = anchor("link-$id"),
                    ),
                    onFocus = { focus.typed = it },
                    onRemove = if (row.alone) ({ model.save { removeField(id) } }) else null,
                    takesCursor = state.cursorIn == id && !state.covered, onCursor = model::cursorPlaced,
                ) {
                    if (id in state.fieldsEarlier) {
                        TextButton(
                            s.earlierValues, LineIcons.clock, { model.openSheet(ItemSheet.FieldEarlier(id)) },
                            testTag = "field-$i-earlier", modifier = anchor("field-earlier-$id"),
                        )
                    }
                }
            }
        }
        // With nothing left to add too: the sheet still offers "New field…".
        if (state.addable.any || LocalNewField.current != null) {
            ActionButton(
                s.addField, { model.openSheet(ItemSheet.AddField) }, testTag = "field-add", kind = ButtonKind.Secondary,
                modifier = anchor("field-add").fillMaxWidth().padding(top = spaceToken("l")), icon = LineIcons.plus, contentStart = true,
            )
        }
    }
}

/**
 * The test tag's stem of [group]'s "Earlier values" button: `name-earlier`, `quantity-earlier`, `notes-earlier`,
 * `place-earlier` (the Place section's, away values with it), `tags-earlier`.
 */
internal fun earlierPrefix(group: ItemGroup) = when (group) {
    ItemGroup.NAME -> "name"
    ItemGroup.NOTES -> "notes"
    ItemGroup.QUANTITY -> "quantity"
    ItemGroup.PLACE, ItemGroup.AWAY -> "place"
    ItemGroup.TAGS -> "tags"
}

/**
 * The thumbnails (P11, `item-photos`): 64 dp squares, `radius-control`, `space-s` apart, oldest first, cropped to fill.
 * A photo whose file has not arrived from the other device is a dashed tile with a cloud, "On its way" under it. A
 * thumbnail opens the photo full size (camera.md decision 4). "Add photo" (`item-photo-add`) follows, even with none.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PhotoStrip(model: ItemModel, photos: List<PhotoRef>, name: String, onAdd: () -> Unit, addModifier: Modifier) {
    val p = LocalPalette.current
    val s = LocalStrings.current
    val shape = shapeToken("control")
    val side = PHOTO_THUMB
    FlowRow(
        Modifier.testTag("item-photos").fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(spaceToken("s")),
        verticalArrangement = Arrangement.spacedBy(spaceToken("s")),
    ) {
        photos.forEachIndexed { i, photo ->
            val which = s.photoOf(if (photos.size > 1) s.photoCount(name, i + 1, photos.size) else name)
            if (!photo.present) {
                Column(Modifier.testTag("item-photo-$i-wait").widthIn(min = side), horizontalAlignment = Alignment.CenterHorizontally) {
                    val edge = p.edge
                    Box(
                        Modifier.size(side).drawBehind {
                            val w = 1.dp.toPx()
                            drawRoundRect(
                                edge, style = Stroke(w, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))),
                                cornerRadius = CornerRadius(4.dp.toPx()),
                            )
                        }.semantics { contentDescription = which },
                        contentAlignment = Alignment.Center,
                    ) { Icon(LineIcons.cloud, color = p.sub) }
                    BasicText(s.photoOnItsWay, Modifier.testTag("item-photo-$i-text"), style = type("meta", p.sub))
                }
            } else {
                val image = rememberPicture(photo.hash, present = true, model::photoBytes, shortSide = with(LocalDensity.current) { side.roundToPx() })
                val source = remember { MutableInteractionSource() }
                Box(
                    Modifier.then(LocalKeyboard.current.remembers("item-photo-$i")).testTag("item-photo-$i").size(side).clip(shape).focusRing(source, shape, overPhoto = true).background(p.selected)
                        .clickable(interactionSource = source, indication = null, role = Role.Button) { model.openPhoto(i) }
                        .semantics { contentDescription = which },
                ) {
                    if (image != null) Image(image, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
                }
            }
        }
        ActionButton(
            s.addPhoto, onAdd, testTag = "item-photo-add", kind = ButtonKind.Secondary, icon = LineIcons.imageAdd,
            modifier = addModifier.heightIn(min = side),
        )
    }
}

/** A thumbnail's side (P11: 64 dp; not a token on purpose, the photo's own size). */
private val PHOTO_THUMB = 64.dp

/**
 * − and + around the number, and About (decision 3). − stops at 0; at 0 or with no number About goes off and is not
 * offered. The number typed is saved on the keyboard's action key (Windows: Enter) or on leaving the field; while
 * typed, a synced count does not replace it.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuantityRow(model: ItemModel, state: ItemPageState, focus: FieldFocus, modifier: Modifier) {
    val item = state.item ?: return
    val s = LocalStrings.current
    var had by remember { mutableStateOf(false) }
    // The draft lives in the model: a synced count does not replace it while typed, and closing the page saves it.
    val count = item.count
    // − and + step from what the field holds now (a typed count, else the stored one).
    val shown = if (state.countEdit.dirty) state.draftCount.toLongOrNull() else count
    val more = remember { FocusRequester() }
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(spaceToken("s")),
        verticalArrangement = Arrangement.spacedBy(spaceToken("s")),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        StepButton(
            LineIcons.minus, s.oneLess, { model.save { stepCount(-1) } },
            testTag = "qty-less", enabled = (shown ?: 0) > 0, next = more.takeIf { shown == 1L },
        )
        NumberField(
            state.draftCount,
            model::editCount,
            QUANTITY_FIELD_WIDTH,
            testTag = "item-quantity",
            label = s.quantityLabel,
            onDone = { model.save { commitCount() } },
            modifier = modifier.onFocusChanged {
                focus.quantity = it.isFocused
                if (had && !it.isFocused) model.save { leaveCount() }
                had = it.isFocused
            },
        )
        StepButton(
            LineIcons.plus, s.oneMore,
            { model.save { stepCount(1) } },
            testTag = "qty-more", modifier = Modifier.focusRequester(more),
        )
        if (count != null && count > 0) {
            ToggleChip(
                s.about, item.approx,
                { on -> model.save { setAbout(on) } },
                Modifier.padding(start = spaceToken("m")),
                testTag = "qty-about",
                icon = if (item.approx) LineIcons.check else null,
                minHeight = sizeToken("target"),
            )
        }
    }
}

/** Notes (`item-notes`): several lines, three lines high, an underline in `colour-accent`; Enter makes a new line. */
@Composable
private fun NotesField(model: ItemModel, state: ItemPageState, focus: FieldFocus) {
    val p = LocalPalette.current
    val s = LocalStrings.current
    val source = remember { MutableInteractionSource() }
    var had by remember { mutableStateOf(false) }
    val body = type("body", p.ink)
    BasicTextField(
        value = state.draftNotes,
        onValueChange = model::editNotes,
        modifier = Modifier
            .tabMovesOn()
            .testTag("item-notes")
            .fillMaxWidth()
            .heightIn(min = with(androidx.compose.ui.platform.LocalDensity.current) { (body.lineHeight * 3).toDp() } + spaceToken("s") * 2)
            .focusRing(source, shapeToken("control"))
            .bottomRule(sizeToken("rule-strong"), p.accent)
            .semantics { contentDescription = s.notesLabel }
            .onFocusChanged {
                focus.notes = it.isFocused
                if (had && !it.isFocused) model.save { commitNotes() }
                had = it.isFocused
            },
        textStyle = body,
        cursorBrush = SolidColor(p.ink),
        interactionSource = source,
        decorationBox = { inner -> Box(Modifier.padding(horizontal = spaceToken("xs"), vertical = spaceToken("s"))) { inner() } },
    )
}

/**
 * The undo bar's text for [undo]: a tag (`tagRemovedOne`), a field (`fieldRemovedOne`) or a link taken off
 * (`linkRemoved`), or a split (`splitDone`).
 */
internal fun undoText(s: Strings, undo: ItemUndo): String = when (undo) {
    is ItemUndo.TagRemoved -> s.tagRemovedOne(undo.label)
    is ItemUndo.FieldRemoved -> s.fieldRemovedOne(fieldName(undo.def, s))
    is ItemUndo.LinkRemoved -> s.linkRemoved(undo.name, fieldName(undo.def, s))
    is ItemUndo.Split -> s.splitDone(undo.name, undo.parts)
}

/** The sheet's or panel's title for [sheet]. */
internal fun sheetTitle(s: Strings, sheet: ItemSheet, name: String): String = when (sheet) {
    ItemSheet.Split -> s.splitTitle(name)
    ItemSheet.AddTag -> s.tagAdd
    is ItemSheet.Earlier -> when (sheet.group) {
        ItemGroup.NAME -> s.earlierNames
        ItemGroup.NOTES -> s.earlierNotes
        ItemGroup.QUANTITY -> s.earlierCounts
        ItemGroup.PLACE, ItemGroup.AWAY -> s.earlierPlaces
        ItemGroup.TAGS -> s.earlierTags
    }
    ItemSheet.Move -> s.movePlaceTitle(name)
    ItemSheet.AddField -> s.addField
    is ItemSheet.FieldEarlier -> s.earlierValues
    is ItemSheet.Link -> s.linkTo
    is ItemSheet.AddPhoto -> s.addPhotoTitle
}

/**
 * What a split does and its confirm (decision 6): a counted item makes its count ("Makes 3 items of 1"); one with no
 * count or an "about" count gets the picker, from 2, starting at the about number. [onDone] after Make N items.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SplitBody(model: ItemModel, state: ItemPageState, onDone: () -> Unit, confirmModifier: Modifier = Modifier) {
    val item = state.item ?: return
    val p = LocalPalette.current
    val s = LocalStrings.current
    val counted = state.splitsIntoCount
    val start = if (counted) (item.count ?: 2L).toInt() else maxOf(2, (item.count ?: 2L).toInt())
    var parts by remember(item.id) { mutableIntStateOf(start) }
    var text by remember(item.id) { mutableStateOf(start.toString()) }
    fun set(n: Int) {
        parts = n.coerceAtLeast(2)
        text = parts.toString()
    }
    BasicText(
        s.splitWhy(item.name),
        Modifier.testTag("split-why").padding(top = spaceToken("xs")),
        style = type("meta", p.sub),
    )
    if (counted) {
        BasicText(
            s.splitMakesCounted(parts),
            Modifier.testTag("split-makes").padding(vertical = spaceToken("s")),
            style = type("body", p.ink),
        )
    } else {
        val fewer = remember { FocusRequester() }
        val more = remember { FocusRequester() }
        FlowRow(
            Modifier.padding(vertical = spaceToken("s")),
            horizontalArrangement = Arrangement.spacedBy(spaceToken("m")),
            verticalArrangement = Arrangement.spacedBy(spaceToken("m")),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            StepButton(
                LineIcons.minus, s.splitFewer, { set(parts - 1) }, testTag = "split-less", enabled = parts > 2,
                modifier = Modifier.focusRequester(fewer), next = more.takeIf { parts == 3 },
            )
            NumberField(
                text,
                {
                    text = it
                    it.toIntOrNull()?.let { n -> if (n >= 2) parts = n }
                },
                SPLIT_FIELD_WIDTH,
                testTag = "split-count",
                label = s.splitCountLabel,
                onDone = { set(parts) },
            )
            StepButton(
                LineIcons.plus, s.splitMore, { set(parts + 1) }, testTag = "split-more", enabled = parts < MAX_PARTS,
                modifier = Modifier.focusRequester(more), next = fewer.takeIf { parts == MAX_PARTS - 1 },
            )
            BasicText(s.splitMakes(parts), Modifier.testTag("split-makes"), style = type("body", p.ink))
        }
    }
    val n = parts
    ActionButton(
        s.splitConfirm(n),
        {
            onDone()
            model.save { split(n) }
        },
        testTag = "split-confirm",
        kind = ButtonKind.Primary,
        modifier = confirmModifier.fillMaxWidth().padding(top = spaceToken("l"), bottom = spaceToken("s")),
    )
}

/** As many parts as a split makes at most from the picker: a set of things, not a stock count. */
private const val MAX_PARTS = 999

/**
 * The earlier values of a group ([ItemSheet.Earlier]) or a field ([ItemSheet.FieldEarlier]) (P13): "Now: …", the note,
 * and each value, this device's own and those another device's edit replaced, with where and when it was written and
 * Restore. After a restore the list is read again; a restore the data layer refuses closes the sheet ([onClose]), as
 * does an empty list.
 */
@Composable
internal fun EarlierBody(model: ItemModel, state: ItemPageState, sheet: ItemSheet, onClose: () -> Unit, focus: FocusRequester? = null) {
    val item = state.item ?: return
    val p = LocalPalette.current
    val s = LocalStrings.current
    var values by remember(sheet) { mutableStateOf<List<EarlierValue>?>(null) }
    var linked by remember(sheet) { mutableStateOf(emptyMap<String, String>()) }
    var reads by remember(sheet) { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(sheet, reads, state.item) {
        values = try {
            when (sheet) {
                is ItemSheet.Earlier -> model.earlier(sheet.group)
                is ItemSheet.FieldEarlier -> model.earlierField(sheet.defId).also { linked = model.linkNames(it) }
                else -> emptyList()
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            values
        }
    }
    val now = when (sheet) {
        is ItemSheet.Earlier -> when (sheet.group) {
            ItemGroup.NAME -> item.name
            ItemGroup.NOTES -> item.notes
            ItemGroup.QUANTITY -> countText(s, item.count, item.approx)
            ItemGroup.PLACE, ItemGroup.AWAY -> when (state.placeState) {
                PlaceState.Unplaced -> s.notPlacedLabel
                PlaceState.Placed -> state.path.joinToString(" › ") { it.name }
                PlaceState.Away -> s.takenOutLine(state.path.joinToString(" › ") { it.name })
            }
            ItemGroup.TAGS -> state.tagLabels.joinToString(", ").ifEmpty { "–" }
        }
        is ItemSheet.FieldEarlier -> state.fields.firstOrNull { it.def.id == sheet.defId }?.shown(s)?.ifEmpty { "–" } ?: "–"
        else -> ""
    }
    BasicText(s.earlierNow(now), Modifier.testTag("earlier-now").padding(top = spaceToken("xs")), style = type("body", p.ink))
    BasicText(s.earlierWhyOwn, Modifier.testTag("earlier-why").padding(top = spaceToken("xs")), style = type("meta", p.sub))
    values?.forEachIndexed { i, lost ->
        // Restore goes under a value whose words it would break (R154).
        WithEnd(
            end = {
                ActionButton(
                    s.restore,
                    {
                        scope.launch {
                            if (model.restore(lost)) reads++ else onClose()
                        }
                    },
                    testTag = "earlier-$i-restore",
                    kind = ButtonKind.Secondary,
                    modifier = if (i == 0 && focus != null) Modifier.focusRequester(focus) else Modifier,
                    // With what it brings back, as the trash's; a note, which may be long, was read with its row.
                    spoken = if (sheet is ItemSheet.Earlier && sheet.group == ItemGroup.NOTES) null else s.restoreNamed(lostText(s, state, lost, linked)),
                )
            },
            modifier = Modifier.testTag("earlier-$i").semantics(mergeDescendants = true) {}.fillMaxWidth()
                .bottomRule(sizeToken("rule"), p.rule).padding(vertical = spaceToken("s")),
            space = spaceToken("s"),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(spaceToken("xs"))) {
                BasicText(lostText(s, state, lost, linked), Modifier.testTag("earlier-$i-value"), style = type("name", p.ink))
                BasicText(earlierWho(s, state, lost), Modifier.testTag("earlier-$i-who"), style = type("meta", p.sub))
            }
        }
    }
    // Windows: the first Restore takes the focus, once the values are read.
    if (focus != null) LaunchedEffect(sheet, values == null) { if (!values.isNullOrEmpty()) focus.requestFocus() }
    // Nothing left to restore (the last one restored elsewhere): the sheet has nothing to show.
    LaunchedEffect(values) { if (values?.isEmpty() == true) onClose() }
}

/** How a count reads in the earlier values: "3", "About 3", or "–" when not counted. */
internal fun countText(s: Strings, count: Long?, approx: Boolean): String = when {
    count == null -> "–"
    approx -> "${s.about} $count"
    else -> count.toString()
}

/**
 * What an earlier value held, as its section reads it: a name, a count, a place's path, the tags, a field's value.
 * [linked] names what links pointed to, by id; one gone for good is left out.
 */
internal fun lostText(
    s: Strings, state: ItemPageState, lost: EarlierValue, linked: Map<String, String> = emptyMap(),
): String = when (lost.group) {
    ItemGroup.NAME.key -> lost.values["name"] as? String ?: ""
    ItemGroup.NOTES.key -> lost.values["notes"] as? String ?: ""
    ItemGroup.QUANTITY.key -> countText(s, lost.values["count"] as? Long, lost.values["approx"] == true)
    ItemGroup.PLACE.key -> {
        val id = lost.values["placeId"] as? String
        if (id == null) s.notPlacedLabel else placePath(id, state.places).ifEmpty { "–" }
    }
    ItemGroup.AWAY.key -> if (lost.values["away"] == true) s.takenOut else s.inItsPlace
    ItemGroup.TAGS.key -> lost.tagIds.mapNotNull { state.tagTree[it] }.map { tagPath(it, state.tagTree) }
        .sortedWith(::compareNames).joinToString(", ").ifEmpty { "–" }
    else -> {
        val row = state.fields.firstOrNull { it.def.id == lost.values["defId"] }
        val input = lost.fieldInput
        if (input is FieldInput.Link) input.ids.mapNotNull(linked::get).joinToString(", ").ifEmpty { "–" }
        else if (row == null || input == null) "–" else row.copy(value = input).shown(s).ifEmpty { "–" }
    }
}

/**
 * Where and when an earlier value was written (P13): this device ("This phone", "This PC"), another by its record's
 * kind ("Phone", "Windows PC"), or "Another device" while its record has not arrived; then the day and time.
 */
internal fun earlierWho(s: Strings, state: ItemPageState, lost: EarlierValue): String {
    val device = lost.stamp.device
    val kind = if (device == state.deviceId) null else state.devices[device]
    val who = when {
        device == state.deviceId -> if (thisDeviceKind == DeviceKind.PHONE) s.deviceThisPhone else s.deviceThisPc
        kind == DeviceKind.PHONE -> s.devicePhone
        kind == DeviceKind.PC -> s.devicePc
        else -> s.deviceOther
    }
    return s.valueFromDevice(who, shortDate(s, lost.stamp.hlc))
}

/**
 * [millis] as the app's language writes a day and time short, in this device's time zone ("1 Dec, 18:40"), the year
 * added when it is not this one.
 */
internal fun shortDate(s: Strings, millis: Long, now: Long = kotlin.time.Clock.System.now().toEpochMilliseconds()): String {
    val zone = TimeZone.currentSystemDefault()
    val t = Instant.fromEpochMilliseconds(millis).toLocalDateTime(zone)
    val thisYear = Instant.fromEpochMilliseconds(now).toLocalDateTime(zone).year
    return if (t.year == thisYear) s.shortDate(t.day, t.month.ordinal + 1, t.hour, t.minute)
    else s.shortDateYear(t.day, t.month.ordinal + 1, t.year, t.hour, t.minute)
}

/**
 * Search's tag picker for this one item (decision 5): the type-ahead, a pick, or a new tag. After either it stays open
 * for the next tag, the field emptied and the cursor in it ([focus]). A name a tag has already offers no new tag, so a
 * name the item carries offers nothing.
 */
@Composable
internal fun TagAddBody(model: ItemModel, fieldTestTag: String, focus: FocusRequester) {
    val picker by model.tagPicker.collectAsState()
    val pickerState = picker?.state?.collectAsState()?.value
    val matches = pickerState?.pickMatches.orEmpty()
    // Kept through a rotation, as the picker's filter is: the field and the list it filters stay in step.
    var text by rememberSaveable { mutableStateOf("") }
    fun type(typed: String) {
        text = typed
        picker?.setPickText(typed)
    }
    fun next() {
        type("")
        focus.requestFocus()
    }
    TagPicker(
        mode = TagPickerMode.Add,
        selectedCount = 1,
        // Tags the item has already are not offered again.
        tags = matches.filter { it.items == 0 },
        allTags = pickerState?.allTags,
        on = pickerState?.tagCounts.orEmpty().mapTo(HashSet()) { it.tag.id },
        labels = pickerState?.pickLabels.orEmpty(),
        onPick = { tag ->
            next()
            model.save { addTag(tag.id) }
        },
        text = text,
        onText = ::type,
        onNewTag = { name ->
            next()
            model.save { addNewTag(name) }
        },
        staysOpen = true,
        onSpent = { focus.requestFocus() },
        fieldTestTag = fieldTestTag,
        focusModifier = Modifier.focusRequester(focus),
    )
}

/** Over what the Add tag sheet or panel holds, in view however far that is scrolled: its tag was not saved. */
@Composable
internal fun ItemSheetBar(model: ItemModel, state: ItemPageState, modifier: Modifier = Modifier) {
    if (!state.saidInSheet) return
    SideEffect { model.drawn(state, inSheet = true) }
    key(state.failures) { FailureBar(LocalStrings.current.itemActionFailed, modifier, SHEET_FAILED_TEXT, SHEET_FAILED_ICON) }
}

/**
 * The place picker (P15, R29): "Find a place", up to three earlier places (`move-earlier-N`), then every place as a
 * tree, sites first, indented `space-l` a level, the current place reading "now". A row picks; Move here, in the
 * picker's foot ([MoveFoot]), moves there.
 */
@Composable
internal fun MoveBody(model: ItemModel, state: ItemPageState, focusModifier: Modifier) {
    val s = LocalStrings.current
    val p = LocalPalette.current
    SearchField(
        state.moveText, model::setMoveText, focusModifier, testTag = "move-field", placeholder = s.findPlace,
        icon = LineIcons.find, label = s.findPlace,
    )
    @Composable
    fun heading(text: String, tag: String) = BasicText(
        text, Modifier.testTag(tag).padding(top = spaceToken("l"), bottom = spaceToken("xs")).semantics { heading() },
        style = type("meta-strong", p.sub),
    )
    if (state.moveEarlier.isNotEmpty()) {
        heading(s.earlierPlaces, "move-earlier-heading")
        state.moveEarlier.forEachIndexed { i, place ->
            PickRow(
                LineIcons.clock, placePath(place.id, state.places), { model.pickMove(place.id) }, testTag = "move-earlier-$i",
                picked = state.movePick == place.id,
            )
        }
        heading(s.allPlaces, "move-all-heading")
    }
    PlaceRows(state.moveRows, state.movePick, model::pickMove) { if (it == MoveKind.Now) s.now else null }
}

/** The place picker's foot: Move here, once a row is picked. */
@Composable
internal fun MoveFoot(model: ItemModel, state: ItemPageState) =
    MoveConfirm(enabled = state.movePick != null) { model.save { confirmMove() } }

/** The link picker (fields.md decision 10). */
@Composable
internal fun ItemLinkBody(model: ItemModel, focusModifier: Modifier) {
    val picker = model.linkPicker.collectAsState().value ?: return
    LinkBody(picker, focusModifier) { model.save { confirmLink() } }
}

/** The foot of [sheet], which stays in view: Move here, Link it, or nothing. */
internal fun itemSheetFoot(model: ItemModel, state: ItemPageState, sheet: ItemSheet): (@Composable () -> Unit)? = when (sheet) {
    ItemSheet.Move -> ({ MoveFoot(model, state) })
    is ItemSheet.Link -> ({ model.linkPicker.collectAsState().value?.let { LinkFoot(it) { model.save { confirmLink() } } } })
    else -> null
}

/** Add field (P10): what the item can still get ([AddFieldRows]), and "New field…". */
@Composable
internal fun AddFieldBody(model: ItemModel, state: ItemPageState, focusModifier: Modifier) {
    val newField = LocalNewField.current
    val item = state.item
    AddFieldRows(
        state.addable,
        onPick = { def -> model.save { addField(def.id) } },
        onReady = { preset -> model.save { addReady(preset) } },
        onNew = if (newField == null || item == null) null else {
            {
                model.closeSheet()
                newField(FieldOn.Item(item.id, item.name))
            }
        },
        first = focusModifier,
    )
}
