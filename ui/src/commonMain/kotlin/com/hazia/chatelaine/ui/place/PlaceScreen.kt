package com.hazia.chatelaine.ui.place

import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import com.hazia.chatelaine.ui.components.LocalKeyboard
import com.hazia.chatelaine.ui.components.WithEnd
import com.hazia.chatelaine.ui.components.tabMovesOn
import kotlin.reflect.KMutableProperty0
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import com.hazia.chatelaine.ui.components.QuestionDialog
import kotlinx.coroutines.launch
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import com.hazia.chatelaine.data.FieldInput
import com.hazia.chatelaine.data.FieldType
import com.hazia.chatelaine.ui.components.CheckBox
import com.hazia.chatelaine.ui.components.ToggleChip
import com.hazia.chatelaine.data.TagCount
import com.hazia.chatelaine.data.app.AppData
import com.hazia.chatelaine.ui.components.ActionButton
import com.hazia.chatelaine.ui.components.ButtonKind
import com.hazia.chatelaine.ui.components.CheckRow
import com.hazia.chatelaine.ui.components.FailureBar
import com.hazia.chatelaine.ui.components.SHEET_FAILED_ICON
import com.hazia.chatelaine.ui.components.SHEET_FAILED_TEXT
import com.hazia.chatelaine.ui.components.Icon
import com.hazia.chatelaine.ui.components.IconButton
import com.hazia.chatelaine.ui.components.ItemRow
import com.hazia.chatelaine.ui.components.LineIcons
import com.hazia.chatelaine.ui.components.PickRow
import com.hazia.chatelaine.ui.components.SearchField
import com.hazia.chatelaine.ui.components.TagPicker
import com.hazia.chatelaine.ui.components.TagPickerMode
import com.hazia.chatelaine.ui.components.TypedWordField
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
import com.hazia.chatelaine.ui.fields.LinkRows
import com.hazia.chatelaine.ui.fields.LocalNewField
import com.hazia.chatelaine.ui.i18n.LocalStrings
import com.hazia.chatelaine.ui.i18n.Strings
import com.hazia.chatelaine.ui.item.FieldLabel
import com.hazia.chatelaine.ui.item.undoText
import com.hazia.chatelaine.ui.nav.Route
import com.hazia.chatelaine.ui.photo.AddPhotoBody
import com.hazia.chatelaine.ui.photo.LocalOpenCamera
import com.hazia.chatelaine.ui.photo.OutdatedLine
import com.hazia.chatelaine.ui.photo.PhotoAsk
import com.hazia.chatelaine.ui.photo.PhotoNotice
import com.hazia.chatelaine.ui.photo.PhotoViewFrame
import com.hazia.chatelaine.ui.places.PlaceListRow
import com.hazia.chatelaine.ui.places.placeRowTag
import com.hazia.chatelaine.ui.search.tagPath
import com.hazia.chatelaine.ui.theme.LocalPalette
import com.hazia.chatelaine.data.searchWords
import com.hazia.chatelaine.ui.components.UndoBar
import com.hazia.chatelaine.ui.itemOpensInPane
import com.hazia.chatelaine.ui.fields.AddFieldRows
import com.hazia.chatelaine.ui.fields.byFieldName
import com.hazia.chatelaine.ui.fields.fieldName
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.input.KeyboardType
import com.hazia.chatelaine.ui.fields.webAddress
import com.hazia.chatelaine.ui.components.rememberPicture
import com.hazia.chatelaine.ui.item.FieldFocus
import androidx.compose.foundation.layout.sizeIn

/*
 * The Place page (docs/design/place.md). The phone's page (`Route.Place`) is in `androidMain`; Windows shows the place
 * in Places' pane (decision 13), in `desktopMain`. What both draw the same ("same" in the record's table) is here.
 */

/**
 * A place's page on the phone (`Route.Place`). [onOpenPlace] opens another place's page (the path, a place inside),
 * [onOpenItem] an item, [onMarkItems] the marking screen (camera.md decision 7), [onClose] goes back. [photoBytes]
 * reads a stored picture.
 */
@Composable
fun PlaceScreen(
    model: PlaceModel,
    photoBytes: (String) -> ByteArray?,
    onOpenPlace: (String) -> Unit,
    onOpenItem: (String) -> Unit,
    onMarkItems: () -> Unit = {},
    onClose: () -> Unit,
) = PlacePageLayout(model, photoBytes, onOpenPlace, onOpenItem, onMarkItems, onClose)

/** The page's layout on this platform: the phone's screen in `androidMain`; on Windows, Places' pane. */
@Composable
internal expect fun PlacePageLayout(
    model: PlaceModel,
    photoBytes: (String) -> ByteArray?,
    onOpenPlace: (String) -> Unit,
    onOpenItem: (String) -> Unit,
    onMarkItems: () -> Unit,
    onClose: () -> Unit,
)

/** Where the actions sit under a section: the gutters, `space-l` above. */
private val sectionPad @Composable get() = Modifier.fillMaxWidth().padding(start = spaceToken("gutter"), end = spaceToken("gutter"), top = spaceToken("l"))

/**
 * The page's sections in the record's order (decision 2): Name, Where it is, the photo, Places inside, Items inside,
 * Tags, Notes, Fields. [onOpenPlace] opens a place of the path or inside; [onOpenItem] an item inside. [anchor] lets
 * Windows place a panel under the control that opened it. [photoBytes] reads a stored picture. [onMarkItems], the
 * phone's, puts Mark items under the photo (camera.md decision 7; Windows has it in the pane's command row). [focus] hears
 * which text field has the focus (Windows' keys).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PlaceSections(
    model: PlaceModel,
    state: PlacePageState,
    photoBytes: (String) -> ByteArray?,
    onOpenPlace: (String) -> Unit,
    onOpenItem: (String) -> Unit,
    nameModifier: Modifier = Modifier,
    anchor: (String) -> Modifier = { Modifier },
    onMarkItems: (() -> Unit)? = null,
    focus: FieldFocus = remember { FieldFocus() },
    covered: Boolean = false,
) {
    val place = state.place ?: return
    val p = LocalPalette.current
    val s = LocalStrings.current

    // Name (decision 1): edited where it is read; a blank one is refused.
    Column(sectionPad) {
        FieldLabel(s.nameLabel, "name-label")
        var had by remember { mutableStateOf(false) }
        SearchField(
            state.draftName,
            model::editName,
            nameModifier.onFocusChanged {
                if (had && !it.isFocused) model.save { commitName() }
                had = it.isFocused
                focus.name = it.isFocused
            },
            testTag = "place-name",
            placeholder = "",
            icon = null,
            label = s.nameLabel,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { model.save { commitName() } }),
        )
        if (state.nameRefused) {
            FailureBar(
                s.placeNameNeeded(state.draftName), Modifier.testTag("name-error").padding(top = spaceToken("s")),
                textTag = "name-error-text", iconTag = "name-error-icon", inline = true,
            )
        }
    }

    // Where it is (decision 3): the path's parts as links; at the top level, the box that makes it a site or not. Move place…
    // comes last, so the box stays put as it goes: a site has no Move.
    Column(Modifier.testTag("place-where").then(sectionPad)) {
        FieldLabel(s.whereItIs, "place-label")
        when {
            place.isSite -> BasicText(s.aSite, Modifier.testTag("place-path"), style = type("meta", p.sub))
            state.path.isEmpty() -> BasicText(s.topLevel, Modifier.testTag("place-path"), style = type("meta", p.sub))
            else -> FlowRow(
                Modifier.testTag("place-path"),
                horizontalArrangement = Arrangement.spacedBy(spaceToken("xs")),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                BasicText(s.placeInPrefix, style = type("meta", p.sub))
                state.path.forEachIndexed { i, part ->
                    if (i > 0) BasicText("›", Modifier.clearAndSetSemantics { }, style = type("meta", p.sub))
                    PathLink(part.name, s.openPlace(part.name), { onOpenPlace(part.id) }, "place-path-$i")
                }
            }
        }
        if (place.isSite || state.path.isEmpty()) {
            CheckRow(
                s.newPlaceSite, place.isSite, { model.save { setSite(!place.isSite) } }, testTag = "place-site",
                modifier = Modifier.padding(top = spaceToken("s")),
            )
        }
        if (!place.isSite) {
            ActionButton(
                s.movePlace, { model.openSheet(PlaceSheet.Move) }, testTag = "place-move", kind = ButtonKind.Secondary,
                modifier = anchor("place-move").padding(top = spaceToken("s")), icon = LineIcons.moveUnder,
            )
        }
    }

    // The photo (decisions 4, 10 and 12): 16:9, a tap opening it full size; with none, Add photo (phone: the Add a photo
    // sheet; Windows: the file picker). The outdated line under it (camera.md decision 5); the question after a change.
    val openCamera = LocalOpenCamera.current
    // Replacing a photo with marks asks first (camera.md "For the build").
    val newPhoto: () -> Unit = {
        model.save { newPhoto(if (openCamera != null) NewPhotoVia.Sheet else NewPhotoVia.Picker) }
    }
    Column(sectionPad) {
        val photo = state.photo
        if (photo != null) {
            PlacePhoto(model, photo.hash, photo.present, s.photoOf(place.name), state.marks, photoBytes, onOpenItem)
        } else {
            ActionButton(
                s.addPhoto, newPhoto, testTag = "place-photo-add", kind = ButtonKind.Secondary,
                modifier = anchor("place-photo-add"), icon = LineIcons.imageAdd,
            )
        }
        PhotoNotice(state.photoNotes, covered || state.covered, model::photoNoticeShown, Modifier.padding(top = spaceToken("s")))
        if (photo != null && place.photoOutdated) {
            OutdatedLine(
                "place-flag",
                if (openCamera != null) s.photoOutdatedLine(many = false) else s.photoOutdatedLineDesk,
                if (openCamera != null) s.newPhoto else s.replacePhoto,
                if (openCamera != null) LineIcons.camera else null,
                onNew = newPhoto,
                onClear = { model.save { clearOutdated() } },
                modifier = anchor("place-flag").padding(top = spaceToken("s")),
            )
        }
        val ask = state.askPlaces
        val scroll = remember(model) { QuestionScroll({ focus.any }, model::wentToQuestion) }
        if (photo != null && state.askPhoto) {
            PhotoQuestion(place.name, many = false, scroll = scroll, onClose = model::closePhotoQuestion) { outdated ->
                model.save { answerPhoto(outdated) }
            }
        } else if (ask != null) {
            PlacePhotosQuestion(ask, scroll = scroll, onClose = { model.save { closePlacePhotos() } }) { outdated ->
                model.save { answerPlacePhotos(outdated) }
            }
        }
        if (photo != null && onMarkItems != null) {
            ActionButton(
                s.markItems, onMarkItems, testTag = "place-photo-mark", kind = ButtonKind.Secondary,
                modifier = Modifier.fillMaxWidth().padding(top = spaceToken("s")), icon = LineIcons.box,
            )
        }
    }

    // Places inside, Items inside (decision 6): each list's container holds its label, rows and Here button.
    Column(Modifier.testTag("place-children")) {
        Column(sectionPad) {
            FieldLabel(s.placesInside, "children-label")
            if (state.children.isEmpty()) BasicText(s.noneInside, Modifier.testTag("place-children-none"), style = type("meta", p.sub))
        }
        state.children.forEach { row ->
            PlaceListRow(row, { onOpenPlace(row.place.id) }, placeRowTag(row.place.name, "place-child-"))
        }
        Box(sectionPad) {
            ActionButton(
                s.placeHere, { model.openSheet(PlaceSheet.NewPlace) }, testTag = "place-child-add", kind = ButtonKind.Secondary,
                modifier = anchor("place-child-add"), icon = LineIcons.plus,
            )
        }
    }
    Column(Modifier.testTag("place-items")) {
        Column(sectionPad) {
            FieldLabel(s.itemsInside, "items-label")
            if (state.items.isEmpty()) BasicText(s.noneInside, Modifier.testTag("place-items-none"), style = type("meta", p.sub))
        }
        state.items.forEachIndexed { i, row ->
            ItemRow(
                row.item.name, listOfNotNull(row.tags.takeIf { it.isNotEmpty() }), notPlaced = false,
                onClick = { onOpenItem(row.item.id) }, testTag = "place-item-$i", count = row.item.count, approx = row.item.approx,
            )
        }
        Box(sectionPad) {
            ActionButton(
                s.itemHere, { model.openSheet(PlaceSheet.NewItem) }, testTag = "place-item-add", kind = ButtonKind.Secondary,
                modifier = anchor("place-item-add"), icon = LineIcons.plus,
            )
        }
    }

    // Tags (R43), as the Item page's.
    Column(sectionPad) {
        FieldLabel(s.tagsLabel, "tags-label")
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
            s.tagAdd, { model.openSheet(PlaceSheet.AddTag) }, testTag = "tag-add", kind = ButtonKind.Secondary,
            modifier = anchor("tag-add").padding(top = spaceToken("l")), icon = LineIcons.plus,
        )
    }

    // Notes: Enter makes a new line; saved on leaving the field or the page.
    Column(sectionPad) {
        FieldLabel(s.notesLabel, "notes-label")
        PlaceNotes(model, state, focus)
    }

    // Fields (R43–R46).
    Column(Modifier.testTag("fields").then(sectionPad)) {
        FieldLabel(s.fieldsLabel, "fields-label")
        LaunchedEffect(model, focus) { focus.follow(model::cursorPlaced) }
        byFieldName(state.fields, s) { it.def }.forEachIndexed { i, row ->
            // By its field, as on an item's page.
            key(row.def.id) {
                FieldEntry(
                    row, i, state.fieldDrafts[row.def.id], { model.editField(row.def.id, it) }, { model.save { commitField(row.def.id) } },
                    onCheck = { on -> model.save { setCheck(row.def.id, on) } },
                    onChoice = { option -> model.save { toggleChoice(row.def.id, option) } },
                    links = LinkActions(
                        onOpen = { if (it.isPlace) onOpenPlace(it.id) else onOpenItem(it.id) },
                        onRemove = { target -> model.save { removeLink(row.def.id, target.id) } },
                        onPick = { model.openSheet(PlaceSheet.Link(row.def.id)) },
                        pickModifier = anchor("link-${row.def.id}"),
                    ),
                    onFocus = { focus.typed = it },
                    onRemove = if (row.alone) ({ model.save { removeField(row.def.id) } }) else null,
                    takesCursor = state.cursorIn == row.def.id && !state.covered, onCursor = model::cursorPlaced,
                )
            }
        }
        // With nothing left to add too: the sheet still offers "New field…".
        if (state.addable.any || LocalNewField.current != null) {
            ActionButton(
                s.addField, { model.openSheet(PlaceSheet.AddField) }, testTag = "field-add", kind = ButtonKind.Secondary,
                modifier = anchor("field-add").padding(top = spaceToken("s")), icon = LineIcons.plus,
            )
        }
    }
}

/**
 * A part of a place's path (`place-path-N`, `item-place-path-N`, place/up): `meta`, underlined, `size-target-min` at least both ways;
 * [strong] in `meta-strong` (the Item page's last part, its own place).
 */
@Composable
internal fun PathLink(text: String, description: String, onClick: () -> Unit, testTag: String, strong: Boolean = false) {
    val p = LocalPalette.current
    val source = remember { MutableInteractionSource() }
    Box(
        Modifier.testTag(testTag).sizeIn(minWidth = sizeToken("target-min"), minHeight = sizeToken("target-min"))
            .focusRing(source, shapeToken("control"))
            .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.CenterStart,
    ) {
        BasicText(
            // On the text, not on the button: a screen reader would read both.
            text, Modifier.semantics { contentDescription = description },
            style = type(if (strong) "meta-strong" else "meta", p.ink).copy(textDecoration = TextDecoration.Underline),
        )
    }
}

/**
 * The place's photo (`place-photo`): 16:9, `radius-control`, cropped to fill through its middle; "On its way" while its
 * file is not here. Its [marks] are thin frames without names (`place-region-N`, camera.md decision 6): a tap inside
 * one opens its item (the smallest there, R41), anywhere else the photo full size (decision 4).
 */
@Composable
private fun PlacePhoto(
    model: PlaceModel,
    hash: String,
    present: Boolean,
    description: String,
    marks: List<Mark>,
    photoBytes: (String) -> ByteArray?,
    onOpenItem: (String) -> Unit,
) {
    val p = LocalPalette.current
    val shape = shapeToken("control")
    val image = rememberPicture(hash, present, photoBytes)
    val window = cropWindow(aspectOf(image), 16f / 9f)
    val ui = rememberCoroutineScope()
    val source = remember { MutableInteractionSource() }
    val frames = marks.mapIndexed { i, m -> PhotoFrame(m.box, "place-region-$i", m.name, onClick = { onOpenItem(m.itemId) }) }
    FramedPicture(
        image, present, window, frames, crop = true,
        modifier = Modifier.then(LocalKeyboard.current.remembers("place-photo")).testTag("place-photo").fillMaxWidth().aspectRatio(16f / 9f).clip(shape).focusRing(source, shape, overPhoto = true)
            .background(p.selected)
            .focusable(interactionSource = source)
            .onKeyEvent { e ->
                val enter = e.key == Key.Enter || e.key == Key.NumPadEnter || e.key == Key.Spacebar
                if (e.type == KeyEventType.KeyUp && enter) { model.openPhoto(); true } else false
            }
            .semantics { contentDescription = description; role = Role.Button; onClick { model.openPhoto(); true } }
            .photoTaps(window, onTap = { x, y ->
                ui.launch { model.itemAt(x, y)?.let(onOpenItem) ?: model.openPhoto() }
            }),
    )
}

/** The focus passes from one field to the next within this. */
private const val FOCUS_SETTLES_MILLIS = 300L

/**
 * How a page scrolls to its photo question: once no field has the focus ([typing]), and once for a question: [went], kept
 * by the page's model, tells that it has.
 */
internal class QuestionScroll(val typing: () -> Boolean, val went: KMutableProperty0<Boolean>)

/**
 * The photo question (place.md decision 10, item.md P14, R31): a card with no fill and an `colour-info` edge and "i"
 * icon, the question about [name]'s photo or, [many], photos, Still right and It's outdated (outlined), and what It's
 * outdated does. [onAnswer] hears true for It's outdated; ✕ ([onClose]) closes the question with no answer. The question
 * after a move ([PlacePhotosQuestion]) passes its own [question] and [raiseLabel], with no hint line. Read out when it
 * appears, after what is being read. On a page, [scroll] takes the page to a question that opened out of sight (a
 * split's button is at the page's end); in Search it is null.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PhotoQuestion(
    name: String,
    many: Boolean,
    modifier: Modifier = Modifier,
    question: String? = null,
    raiseLabel: String? = null,
    scroll: QuestionScroll? = null,
    onClose: () -> Unit,
    onAnswer: (outdated: Boolean) -> Unit,
) {
    val p = LocalPalette.current
    val s = LocalStrings.current
    val shape = shapeToken("control")
    val seen = remember { BringIntoViewRequester() }
    if (scroll != null) {
        LaunchedEffect(scroll) {
            if (scroll.went.get()) return@LaunchedEffect
            // Between two fields none has the focus for a moment.
            do {
                snapshotFlow { scroll.typing() }.first { !it }
                delay(FOCUS_SETTLES_MILLIS)
            } while (scroll.typing())
            seen.bringIntoView()
            scroll.went.set(true)
        }
    }
    Column(
        modifier.bringIntoViewRequester(seen).testTag("outdated").padding(top = spaceToken("s")).fillMaxWidth()
            .border(sizeToken("rule-strong"), p.info, shape).padding(spaceToken("m")),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(spaceToken("s")), verticalAlignment = Alignment.Top) {
            Icon(LineIcons.info, color = p.info)
            WithEnd(
                { IconButton(LineIcons.x, s.close, onClose, testTag = "outdated-close") }, Modifier.weight(1f),
                space = spaceToken("s"), height = Alignment.Top, under = Alignment.End,
            ) {
                BasicText(
                    question ?: s.photoAsk(name, many),
                    Modifier.testTag("outdated-text").semantics { liveRegion = LiveRegionMode.Polite },
                    style = type("body", p.ink),
                )
            }
        }
        FlowRow(
            Modifier.padding(top = spaceToken("s")),
            horizontalArrangement = Arrangement.spacedBy(spaceToken("s")),
            verticalArrangement = Arrangement.spacedBy(spaceToken("s")),
        ) {
            ActionButton(s.stillRight(many), { onAnswer(false) }, testTag = "outdated-keep", kind = ButtonKind.Secondary)
            ActionButton(raiseLabel ?: s.itsOutdated(many), { onAnswer(true) }, testTag = "outdated-raise", kind = ButtonKind.Secondary)
        }
        if (question == null) BasicText(s.outdatedHint(many), Modifier.testTag("outdated-hint").padding(top = spaceToken("s")), style = type("meta", p.sub))
    }
}

/** The question about the photos of the places a move left and entered (search.md S3), in Search and on a page. */
@Composable
internal fun PlacePhotosQuestion(
    ask: PhotoAsk,
    modifier: Modifier = Modifier,
    scroll: QuestionScroll? = null,
    onClose: () -> Unit,
    onAnswer: (outdated: Boolean) -> Unit,
) {
    val s = LocalStrings.current
    val many = ask.names.size > 1
    PhotoQuestion(
        "", many, modifier, question = s.photosStillRight(ask.names), raiseLabel = s.retakeThem(many), scroll = scroll,
        onClose = onClose, onAnswer = onAnswer,
    )
}

/** Notes (`place-notes`): several lines, three lines high, underlined in `colour-accent`, as the Item page's. */
@Composable
private fun PlaceNotes(model: PlaceModel, state: PlacePageState, focus: FieldFocus) {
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
            .testTag("place-notes")
            .fillMaxWidth()
            .heightIn(min = with(LocalDensity.current) { (body.lineHeight * 3).toDp() } + spaceToken("s") * 2)
            .focusRing(source, shapeToken("control"))
            .bottomRule(sizeToken("rule-strong"), p.accent)
            .semantics { contentDescription = s.notesLabel }
            .onFocusChanged {
                if (had && !it.isFocused) model.save { commitNotes() }
                had = it.isFocused
                focus.notes = it.isFocused
            },
        textStyle = body,
        cursorBrush = SolidColor(p.ink),
        interactionSource = source,
        decorationBox = { inner -> Box(Modifier.padding(horizontal = spaceToken("xs"), vertical = spaceToken("s"))) { inner() } },
    )
}

/**
 * A field (`field-N-row`): its name (`field-N-label`, with [trailing] beside it: the Item page's Earlier values, and
 * [onRemove]'s ✕, `field-N-remove`, on a field added to this one item or place) over its
 * value (`field-N`). A text, number, date or web link field is typed into ([draft] while typed, [onEdit], [onCommit] on
 * leaving it or on Enter), an empty date saying how one is typed; a saved web address has Open beside it (`field-N-open`,
 * R44). A checkbox is ticked ([onCheck]); a choice list shows its picks as chips ([onChoice] toggles one); a link field
 * its links ([links]). Without the callback, the value reads as text. [onFocus] hears whether a typed field has the focus (the Item
 * pane's keys). Just added, it [takesCursor] (item.md P10), or the focus where it is not typed into, and comes into view
 * with its name; [onCursor] hears so.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FieldEntry(
    row: FieldRow,
    i: Int,
    draft: String?,
    onEdit: (String) -> Unit,
    onCommit: () -> Unit,
    onCheck: ((Boolean) -> Unit)? = null,
    onChoice: ((String) -> Unit)? = null,
    links: LinkActions? = null,
    onFocus: (Boolean) -> Unit = {},
    onRemove: (() -> Unit)? = null,
    takesCursor: Boolean = false,
    onCursor: () -> Unit = {},
    trailing: @Composable () -> Unit = {},
) {
    val p = LocalPalette.current
    val s = LocalStrings.current
    val name = fieldName(row.def, s)
    val shown = row.shown(s)
    val first = remember { FocusRequester() }
    val seen = remember { BringIntoViewRequester() }
    val ui = rememberCoroutineScope()
    LaunchedEffect(takesCursor) {
        if (!takesCursor) return@LaunchedEffect
        onCursor()
        // Not in this effect, which ends as [takesCursor] does.
        ui.launch {
            // A choice list without choices has nothing to focus, and a phone focuses no button on a touch.
            runCatching { first.requestFocus() }
            seen.bringIntoView()
        }
    }
    Column(Modifier.bringIntoViewRequester(seen).testTag("field-$i-row").fillMaxWidth().padding(top = spaceToken("s"))) {
        val end: @Composable () -> Unit = if (onRemove == null) trailing else ({
            Row(horizontalArrangement = Arrangement.spacedBy(spaceToken("s")), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f, fill = false)) { trailing() }
                IconButton(LineIcons.x, s.removeTagNamed(name), onRemove, testTag = "field-$i-remove", tint = p.sub)
            }
        })
        WithEnd(end, Modifier.fillMaxWidth(), space = spaceToken("s"), under = if (onRemove == null) Alignment.Start else Alignment.End) {
            BasicText(name, Modifier.testTag("field-$i-label").semantics { heading() }, style = type("meta-strong", p.sub))
        }
        val checked = (row.value as? FieldInput.Check)?.on == true
        val picked = (row.value as? FieldInput.Choice)?.optionIds.orEmpty()
        when {
            row.typed -> {
                var had by remember { mutableStateOf(false) }
                val address = if (row.def.type == FieldType.WEB_LINK && draft == null) webAddress(shown) else null
                val browser = LocalUriHandler.current
                Row(horizontalArrangement = Arrangement.spacedBy(spaceToken("s")), verticalAlignment = Alignment.CenterVertically) {
                    SearchField(
                        draft ?: shown,
                        onEdit,
                        Modifier.weight(1f).focusRequester(first).onFocusChanged {
                            if (had && !it.isFocused) onCommit()
                            if (had != it.isFocused) onFocus(it.isFocused)
                            had = it.isFocused
                        },
                        testTag = "field-$i",
                        placeholder = if (row.def.type == FieldType.DATE) s.dateHint(row.def.monthYear) else "",
                        icon = null,
                        label = name,
                        keyboardOptions = KeyboardOptions(keyboardType = fieldKeyboard(row.def.type), imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { onCommit() }),
                    )
                    if (address != null) {
                        ActionButton(
                            // With no browser to open it, nothing opens.
                            s.openLink, { runCatching { browser.openUri(address) } }, testTag = "field-$i-open",
                            kind = ButtonKind.Secondary, spoken = s.openLinkOf(name),
                        )
                    }
                }
            }
            row.def.type == FieldType.CHECKBOX && onCheck != null ->
                CheckBox(checked, { onCheck(!checked) }, name, testTag = "field-$i", modifier = Modifier.focusRequester(first))
            row.def.type == FieldType.CHOICE && onChoice != null -> FlowRow(
                Modifier.testTag("field-$i").padding(top = spaceToken("xs")),
                horizontalArrangement = Arrangement.spacedBy(spaceToken("s")),
                verticalArrangement = Arrangement.spacedBy(spaceToken("s")),
            ) {
                row.options.forEachIndexed { n, option ->
                    ToggleChip(option.name, option.id in picked, { onChoice(option.id) }, if (n == 0) Modifier.focusRequester(first) else Modifier, testTag = "field-$i-option-$n", icon = null)
                }
            }
            row.def.type == FieldType.LINK && links != null -> LinkRows(row, i, links, Modifier.focusRequester(first))
            else -> BasicText(shown, Modifier.testTag("field-$i").heightIn(min = sizeToken("target-min")), style = type("body", p.ink))
        }
    }
}

/** The phone's keyboard for typing a field of [type]: digits for a number and a date, an address's keys for a web link. */
internal fun fieldKeyboard(type: FieldType): KeyboardType = when (type) {
    FieldType.NUMBER -> KeyboardType.Decimal
    FieldType.DATE -> KeyboardType.Number
    FieldType.WEB_LINK -> KeyboardType.Uri
    else -> KeyboardType.Text
}

/** The sheet's or panel's title for [sheet]. */
internal fun placeSheetTitle(s: Strings, sheet: PlaceSheet, name: String): String = when (sheet) {
    PlaceSheet.Move -> s.movePlaceTitle(name)
    PlaceSheet.AddTag -> s.tagAdd
    PlaceSheet.AddField -> s.addField
    is PlaceSheet.Link -> s.linkTo
    PlaceSheet.NewPlace -> s.placeHere
    PlaceSheet.NewItem -> s.itemHere
    PlaceSheet.AddPhoto -> s.addPhotoTitle
}

/** What the sheet or panel holds for [sheet]; [focus] goes on what takes the focus as it opens. */
@Composable
internal fun PlaceSheetBody(model: PlaceModel, state: PlacePageState, sheet: PlaceSheet, focus: FocusRequester, fieldTestTag: String) {
    when (sheet) {
        PlaceSheet.Move -> MoveBody(model, state, focus)
        PlaceSheet.AddTag -> TagBody(model, state, focus, fieldTestTag)
        PlaceSheet.AddField -> FieldBody(model, state, focus)
        is PlaceSheet.Link -> model.linkPicker.collectAsState().value?.let { picker ->
            LaunchedEffect(Unit) { if (itemOpensInPane) focus.requestFocus() }
            LinkBody(picker, Modifier.focusRequester(focus)) { model.save { confirmLink() } }
        }
        PlaceSheet.NewPlace, PlaceSheet.NewItem -> NameBody(model, state, focus)
        // The phone's (decision 12): the camera or the gallery, the new photo replacing the one there.
        PlaceSheet.AddPhoto -> {
            val openCamera = LocalOpenCamera.current
            AddPhotoBody(
                onCamera = {
                    model.closeSheet()
                    openCamera?.invoke(Route.Camera(null, model.placeId, state.photo?.id))
                },
                onGallery = { model.save { addPhotoFromPicker() } },
            )
        }
    }
}

/**
 * The move picker (decision 7, R29): "Find a place", "Top level", then the tree, sites first, and a new place of the
 * name typed ([MovePicker]). The place itself and what it holds are greyed with the reason; its current parent reads "now". A row picks;
 * Move here, in the picker's foot ([placeSheetFoot]), moves there. The field takes the focus on Windows only: on the
 * phone it would bring the keyboard up over the places, as on the Item page's picker and Search's.
 */
@Composable
private fun MoveBody(model: PlaceModel, state: PlacePageState, focus: FocusRequester) {
    val s = LocalStrings.current
    LaunchedEffect(Unit) { if (itemOpensInPane) focus.requestFocus() }
    fun reason(kind: MoveKind): String? = when (kind) {
        MoveKind.Now -> s.now
        MoveKind.Self -> s.thisPlace
        MoveKind.Inside -> s.insideThisPlace
        MoveKind.Target -> null
    }
    MovePicker(
        state.moveText, model::setMoveText, state.moveRows, state.movePick, { model.pickMove(it) }, state.moveNew, { model.save { newMovePlace() } },
        Modifier.focusRequester(focus), note = ::reason,
    ) {
        PickRow(
            LineIcons.toTop, s.topLevel, { model.pickMove(null) }, testTag = "move-top",
            modifier = Modifier.padding(top = spaceToken("s")),
            count = reason(state.moveTop), enabled = state.moveTop == MoveKind.Target, picked = state.movePicked && state.movePick == null,
        )
    }
}

/** The foot of the sheet or panel [sheet], which stays in view: Move here, Link it, or nothing. */
internal fun placeSheetFoot(model: PlaceModel, state: PlacePageState, sheet: PlaceSheet): (@Composable () -> Unit)? = when (sheet) {
    PlaceSheet.Move -> ({ MoveConfirm(enabled = state.movePicked) { model.save { confirmMove() } } })
    is PlaceSheet.Link -> ({ model.linkPicker.collectAsState().value?.let { LinkFoot(it) { model.save { confirmLink() } } } })
    else -> null
}

/**
 * Add tag: the field, the matching tags not on the place yet, and a new top-level tag of the name typed. It stays open
 * for the next tag, as the Item page's.
 */
@Composable
private fun TagBody(model: PlaceModel, state: PlacePageState, focus: FocusRequester, fieldTestTag: String) {
    var text by remember { mutableStateOf("") }
    LaunchedEffect(Unit) { focus.requestFocus() }
    fun next() {
        text = ""
        focus.requestFocus()
    }
    val on = state.tags.mapTo(HashSet()) { it.id }
    val tree = state.allTags.associateBy { it.id }
    val words = searchWords(text)
    val matches = state.allTags.filter { it.id !in on }
        .map { it to tagPath(it, tree) }
        .filter { (tag, path) -> foundByPath(words, tag.name, path) }
        .sortedWith { a, b -> com.hazia.chatelaine.data.compareNames(a.second, b.second) }
    TagPicker(
        mode = TagPickerMode.Add,
        selectedCount = 1,
        tags = matches.map { TagCount(it.first, 0) },
        onPick = { tag ->
            next()
            model.save { addTag(tag.id) }
        },
        text = text,
        onText = { text = it },
        onNewTag = { name ->
            next()
            model.save { addNewTag(name) }
        },
        staysOpen = true,
        onSpent = { focus.requestFocus() },
        fieldTestTag = fieldTestTag,
        focusModifier = Modifier.focusRequester(focus),
        allTags = state.allTags,
        on = on,
        labels = matches.associate { it.first.id to it.second },
    )
}

/** Add field, as the Item page's ([AddFieldRows]). */
@Composable
private fun FieldBody(model: PlaceModel, state: PlacePageState, focus: FocusRequester) {
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    val newField = LocalNewField.current
    AddFieldRows(
        state.addable,
        onPick = { def -> model.save { addField(def.id) } },
        onReady = { preset -> model.save { addReady(preset) } },
        onNew = if (newField == null) null else {
            {
                model.closeSheet()
                newField(FieldOn.Place(model.placeId, state.place?.name.orEmpty()))
            }
        },
        first = Modifier.focusRequester(focus),
    )
}

/**
 * Place here and Item here: the name, and Add, which does nothing while the name is blank. After Add the field is empty
 * and has the cursor, for the next name; what was added shows over it ([PlaceSheetBar]).
 */
@Composable
private fun NameBody(model: PlaceModel, state: PlacePageState, focus: FocusRequester) {
    val s = LocalStrings.current
    LaunchedEffect(Unit) { focus.requestFocus() }
    val add: () -> Unit = {
        model.submit()
        focus.requestFocus()
    }
    FieldLabel(s.newPlaceName, "new-here-label")
    SearchField(
        state.draft, model::editDraft, Modifier.focusRequester(focus), testTag = "new-here-field", placeholder = "", icon = null,
        label = s.newPlaceName,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Go),
        // Not Done, as in Quick add: an action that adds and leaves the keyboard up.
        keyboardActions = KeyboardActions(onGo = { add() }),
    )
    ActionButton(
        s.add, add, testTag = "new-here-add", kind = ButtonKind.Primary, enabled = state.draft.isNotBlank(),
        modifier = Modifier.fillMaxWidth().padding(top = spaceToken("l"), bottom = spaceToken("s")),
    )
}

/**
 * Over what the sheet or panel holds, in view however far that is scrolled: its change was not saved, or what Add just
 * made, with Undo. Under the question about the name typed ([asking]) a failure has not been seen. Over the field, not
 * under Add: there Undo would come up where Add just was.
 */
@Composable
internal fun PlaceSheetBar(model: PlaceModel, state: PlacePageState, focus: FocusRequester, asking: Boolean, modifier: Modifier = Modifier) {
    val s = LocalStrings.current
    val added = state.added
    val undo: () -> Unit = {
        model.save { undoAdded() }
        focus.requestFocus()
    }
    when {
        state.saidInSheet -> {
            if (!asking) SideEffect { model.drawn(state, inSheet = true) }
            val name = state.failedHere?.name
            val text = when {
                name == null -> s.itemActionFailed
                itemOpensInPane -> s.saveFailedWindows(name)
                else -> s.saveFailed(name)
            }
            // An Undo that failed is offered again; the last one added has nothing to do with a new name that failed.
            val again = undo.takeIf { name == null && added != null }
            androidx.compose.runtime.key(state.failures) {
                FailureBar(text, modifier, SHEET_FAILED_TEXT, SHEET_FAILED_ICON, actionLabel = s.undo, onAction = again, actionTag = "added-undo")
            }
        }
        added != null -> androidx.compose.runtime.key(added.id) {
            UndoBar(
                s.addedItem(added.name), undo, modifier,
                undoTip = if (itemOpensInPane) s.keyUndo else null, textTag = "added-text", actionTag = "added-undo",
            )
        }
    }
}

/**
 * The delete question (decisions 8 and 9, R152): what moves where, the typed word (its field focused), and Keep it and
 * Delete place, disabled until the word is typed. An empty place's says only that it is final, Keep it focused.
 */
@Composable
internal fun PlaceDeleteQuestion(model: PlaceModel, state: PlacePageState, wide: Boolean) {
    val preview = state.deleting ?: return
    val s = LocalStrings.current
    val body = when {
        preview.empty -> s.cantUndo
        preview.parent != null -> s.deletePlaceBody(preview.items, preview.places, preview.parent)
        preview.site -> s.deleteSiteBody(preview.items, preview.places)
        else -> s.deleteTopPlaceBody(preview.items, preview.places)
    }
    val delete = { model.save { confirmDelete() } }
    androidx.compose.runtime.key(preview) {
        QuestionDialog(
            "delete", s.deletePlaceTitle(preview.name), body, s.keepIt, s.deletePlaceConfirm,
            model::cancelDelete, { delete() }, wide, ready = state.deleteReady,
            field = if (preview.empty) null else {
                { TypedWordField(state.typed, model::setTyped, onConfirm = { delete() }, word = state.word) }
            },
        )
    }
}

/**
 * The page's foot, as the Item page's: a write that failed shows its line, a new one for each failure; else a tag, a
 * field or a link taken off can be put back. [undoTip] is Undo's Windows tooltip.
 */
@Composable
internal fun PlaceFootBar(model: PlaceModel, state: PlacePageState, modifier: Modifier, undoTip: String? = null) {
    val undo = state.undo
    SideEffect { model.drawn(state) }
    when {
        state.failed && !state.saidInSheet -> androidx.compose.runtime.key(state.failures) {
            FailureBar(LocalStrings.current.itemActionFailed, modifier, textTag = "place-failed-text", iconTag = "place-failed-icon")
        }
        undo != null -> UndoBar(undoText(LocalStrings.current, undo), { model.save { undo() } }, modifier, undoTip = undoTip)
    }
}

/**
 * The place's photo full size (camera.md decision 4), titled with the place's name: the outdated line's New photo
 * (phone: the Add a photo sheet) or Replace… ([wide], Windows: a file) replaces it. [modifier] places it: the whole
 * screen on the phone, a dialog over the window on Windows.
 */
@Composable
internal fun PlacePhotoView(
    model: PlaceModel,
    state: PlacePageState,
    photoBytes: (String) -> ByteArray?,
    wide: Boolean,
    modifier: Modifier,
    onOpenItem: (String) -> Unit,
    close: FocusRequester = remember { FocusRequester() },
) {
    val place = state.place ?: return
    val photo = state.photo ?: return
    val s = LocalStrings.current
    val newPhoto: () -> Unit = { model.save { newPhoto(if (wide) NewPhotoVia.Picker else NewPhotoVia.Sheet) } }
    PhotoViewFrame(
        title = place.name,
        wide = wide,
        onClose = model::closePhoto,
        onDelete = { model.save { askDeletePhoto() } },
        deleting = state.deletingPhoto,
        onKeep = model::cancelDeletePhoto,
        onConfirmDelete = { model.save { confirmDeletePhoto() } },
        modifier = modifier,
        close = close,
        flag = if (!place.photoOutdated) null else {
            {
                OutdatedLine(
                    "photo-flag",
                    if (wide) s.photoOutdatedLineDesk else s.photoOutdatedLine(many = false),
                    if (wide) s.replacePhoto else s.newPhoto,
                    if (wide) null else LineIcons.camera,
                    onNew = newPhoto,
                    onClear = { model.save { clearOutdated() } },
                )
            }
        },
    ) {
        // The whole photo with its frames named (photo-region-N); a tap inside one opens its item (decision 6).
        val image = rememberPicture(photo.hash, photo.present, photoBytes)
        val whole = FrameBox(0.0, 0.0, 1.0, 1.0)
        val frames = state.marks.mapIndexed { i, m ->
            PhotoFrame(m.box, "photo-region-$i", m.name, name = m.name, onClick = { onOpenItem(m.itemId) })
        }
        FittedPhoto(aspectOf(image)) { fit ->
            FramedPicture(
                image, photo.present, whole, frames,
                modifier = fit.semantics { contentDescription = s.photoOf(place.name) }.photoTaps(whole, onTap = { x, y ->
                    state.marks.filter { it.box.holds(x, y) }.minWithOrNull(compareBy({ it.box.area }, { it.regionId }))
                        ?.let { onOpenItem(it.itemId) }
                }),
            )
        }
    }
}

/** The question before replacing a photo that has marks (camera.md "For the build"): Keep it focused, Replace photo. */
@Composable
internal fun PlaceReplaceQuestion(model: PlaceModel, state: PlacePageState, wide: Boolean) {
    val asked = state.replacing ?: return
    val s = LocalStrings.current
    QuestionDialog(
        stem = "replace",
        title = s.replacePhotoTitle,
        body = s.replacePhotoBody(asked.marks),
        keepLabel = s.keepTag,
        confirmLabel = s.replacePhotoConfirm,
        onKeep = model::keepPhoto,
        onConfirm = { model.save { confirmReplace() } },
        wide = wide,
    )
}

/** A stored picture's bytes (what [PlaceSections] shows); null while its file is not here. */
internal fun photoReader(app: AppData): (String) -> ByteArray? = { hash -> runCatching { app.photos.read(hash) }.getOrNull() }
