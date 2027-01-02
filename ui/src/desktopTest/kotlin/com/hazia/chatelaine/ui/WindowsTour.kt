package com.hazia.chatelaine.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import androidx.compose.ui.unit.Density
import com.hazia.chatelaine.data.DATABASE_NAME
import com.hazia.chatelaine.data.FieldInput
import com.hazia.chatelaine.data.FieldType
import com.hazia.chatelaine.data.app.FileSettingsStore
import com.hazia.chatelaine.data.app.LOCAL_DIR
import com.hazia.chatelaine.data.app.LocalAppData
import com.hazia.chatelaine.data.io.bytesSource
import com.hazia.chatelaine.ui.fields.ChoiceRow
import com.hazia.chatelaine.ui.fields.FieldsModel
import com.hazia.chatelaine.ui.item.ItemGroup
import com.hazia.chatelaine.ui.item.ItemModel
import com.hazia.chatelaine.ui.item.ItemSheet
import com.hazia.chatelaine.ui.nav.Route
import com.hazia.chatelaine.ui.photo.PhotoFakeFiles
import com.hazia.chatelaine.ui.place.FrameBox
import com.hazia.chatelaine.ui.place.PlaceModel
import com.hazia.chatelaine.ui.place.PlaceSheet
import com.hazia.chatelaine.ui.tags.TagsSheet
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import java.awt.Color
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.File
import javax.imageio.ImageIO
import kotlin.random.Random
import kotlin.time.Duration.Companion.minutes

/** The ids of what the tour's screens show. */
internal class TourSeed(
    val wardrobe: String, val sink: String, val scarf: String, val buttons: String, val red: String, val sewing: String,
    val finish: String,
)

/**
 * Every Windows screen, panel and question, one after the other, for checks that hold on all of them (R154): [visit]
 * runs at each stop with its name and, where something is open over the screen, that thing's tag.
 */
@OptIn(ExperimentalTestApi::class)
internal fun windowsTour(
    language: String,
    fontScale: Float = 1f,
    dark: Boolean = false,
    visit: SkikoComposeUiTest.(stop: String, over: String?) -> Unit,
) {
    onTour({ }, ::tourSeed, language, fontScale, dark) { session, seed -> WindowsTour(this, session, seed, visit).run() }
    // The question about backups that wait comes only after a database file that would not open (R50).
    onTour({ File(it, DATABASE_NAME).writeBytes(Random(7).nextBytes(4096)) }, { }, language, fontScale, dark) { session, _ ->
        runOnIdle { session.nav.open(Route.Settings) }
        for ((stop, opens, over) in listOf(
            Triple("Settings, backups waiting", "notice-start-backups", null),
            Triple("Settings: Start backups", "start-backups-dialog", "start-backups-dialog"),
        )) {
            waitUntil(timeoutMillis = 5_000) { onAllNodes(hasTestTag(opens)).fetchSemanticsNodes().isNotEmpty() }
            waitForIdle()
            visit(stop, over)
            if (over == null) onNodeWithTag(opens).performScrollTo().performClick()
        }
    }
}

/** The app in a window, on a data folder of its own that [before] makes ready and [seed] fills. */
@OptIn(ExperimentalTestApi::class)
private fun <T> onTour(
    before: (File) -> Unit,
    seed: suspend (LocalAppData) -> T,
    language: String,
    fontScale: Float,
    dark: Boolean,
    walk: suspend SkikoComposeUiTest.(AppSession, T) -> Unit,
) {
    val dir = testDir()
    before(dir)
    val app = testApp(dir)
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    try {
        val seeded = runBlocking { seed(app) }
        val settings = FileSettingsStore(File(dir, "$LOCAL_DIR/settings.json"))
        runBlocking { settings.update { it.copy(language = language) } }
        // Undo stays for as long as a slow machine takes to look at it.
        val session = AppSession(app, settings, scope, deviceTag = "en-GB", files = PhotoFakeFiles(), undoMillis = { 600_000 })
        // The app's smallest promised width (look.md), and high enough to show a pane's first controls.
        runSkikoComposeUiTest(size = Size(1280f, 800f), density = Density(1f, fontScale), testTimeout = 3.minutes) {
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(1f, fontScale)) { ChatelaineApp(session, dark) }
            }
            walk(session, seeded)
        }
    } finally {
        runBlocking { scope.coroutineContext.job.cancelAndJoin() }
        app.close()
        dir.deleteRecursively()
    }
}

/** A flat [colour] 400 × 300 picture. */
internal fun tourPicture(colour: Color) = bytesSource(
    ByteArrayOutputStream().also { out ->
        val image = BufferedImage(400, 300, BufferedImage.TYPE_INT_RGB)
        image.createGraphics().apply { color = colour; fillRect(0, 0, 400, 300); dispose() }
        ImageIO.write(image, "jpg", out)
    }.toByteArray(),
)

private suspend fun tourSeed(app: LocalAppData): TourSeed {
    val inv = app.inventory
    val home = inv.addPlace("Casa di Bologna", isSite = true)
    val room = inv.addPlace("Camera da letto", home)
    val wardrobe = inv.addPlace("Armadio della camera", room)
    val sink = inv.addPlace("Mobile sotto il lavello", home)
    inv.addPlace("Ripiano in alto", wardrobe)
    val scarf = inv.addItem("Asciugacapelli", wardrobe)
    inv.rename(scarf, "Sciarpa di lana") // gives it an earlier name
    val buttons = inv.addItem("Bottoni di madreperla", wardrobe)
    inv.addItem("Candeggina delicata", sink)
    inv.addItem("Spille")
    inv.setQuantity(buttons, 24, approx = true)
    inv.setNotes(scarf, "Lavare a mano")
    val sewing = inv.addTag("cucito")
    val red = inv.addTag("rosso", sewing)
    val winter = inv.addTag("inverno")
    inv.tag(listOf(scarf, buttons), red)
    inv.tag(listOf(scarf), winter)
    inv.tagPlace(wardrobe, winter)
    inv.addKind("Stagione")
    val photo = app.photos.add(null, wardrobe, tourPicture(Color.GRAY))
    inv.addRegion(photo, 0.3, 0.3, 0.4, 0.4, buttons)
    inv.setPhotoOutdated(wardrobe, true)
    app.photos.add(scarf, null, tourPicture(Color.LIGHT_GRAY))
    app.photos.add(scarf, null, tourPicture(Color.DARK_GRAY))
    inv.setPhotoOutdated(scarf, true)
    val finish = app.fields.define("Finitura", FieldType.CHOICE, options = listOf("Rovere", "Bianco"))
    val width = app.fields.define("Larghezza", FieldType.NUMBER, unit = "cm")
    val manual = app.fields.define("Istruzioni", FieldType.WEB_LINK)
    val locked = app.fields.define("Chiuso a chiave", FieldType.CHECKBOX)
    val bought = app.fields.define("Comprato il", FieldType.DATE)
    val link = app.fields.define("Collegati", FieldType.LINK, multi = true)
    val one = app.fields.define("Va con", FieldType.LINK)
    for (field in listOf(finish, width, manual, locked, bought, link, one)) {
        app.fields.attachToPlace(field, wardrobe)
        app.fields.attachToItem(field, scarf)
    }
    for (cm in listOf(10.0, 12.0)) app.fields.set(scarf, width, FieldInput.Number(cm, "cm"))
    for (owner in listOf(wardrobe, scarf)) {
        app.fields.set(owner, manual, FieldInput.Web("https://example.org"))
        app.fields.addLink(owner, link, buttons)
        app.fields.addLink(owner, one, sink)
    }
    app.fields.attachToTag(finish, winter)
    inv.trashItem(inv.addItem("Asciugabiancheria pieghevole"))
    inv.trashItem(inv.addItem("Ombrello rotto", sink))
    return TourSeed(wardrobe, sink, scarf, buttons, red, sewing, finish)
}

@OptIn(ExperimentalTestApi::class)
private class WindowsTour(
    private val ui: SkikoComposeUiTest,
    private val session: AppSession,
    private val seed: TourSeed,
    private val visit: SkikoComposeUiTest.(String, String?) -> Unit,
) {
    private val nav get() = session.nav
    private var at = "the start"

    private fun exists(tag: String) = ui.onAllNodes(hasTestTag(tag), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    private fun wait(tag: String, there: Boolean = true) = until("$tag (there: $there)") { exists(tag) == there }

    private fun until(what: String, met: () -> Boolean) = try {
        ui.waitUntil(timeoutMillis = 5_000, condition = met)
    } catch (e: Throwable) {
        throw AssertionError("the tour waited for $what, at “$at”", e)
    }

    /** Does [act], waits for [shows], and lets the caller look at [name]; [over] is the tag of what covers the screen. */
    private fun stop(name: String, shows: String, over: String? = null, act: () -> Unit) {
        at = name
        ui.runOnIdle(act)
        wait(shows)
        ui.waitForIdle()
        visit(ui, name, over)
    }

    private fun end(gone: String, act: () -> Unit) {
        ui.runOnIdle(act)
        wait(gone, there = false)
        ui.waitForIdle()
    }

    private fun click(tag: String) {
        ui.onNodeWithTag(tag).performClick()
    }

    private fun go(route: Route) {
        while (nav.stack.value.size > 1) nav.back()
        nav.open(route)
    }

    fun run() {
        wait("nav-places")
        search()
        item()
        tags()
        places()
        fields()
        trashAndSettings()
    }

    private fun search() {
        val sel = session.search.selection
        stop("Search", "nav-places") { }
        click("search-field")
        stop("Search, tags suggested", "suggest-tag-0") { session.search.setText("cuc") }
        stop("Search, nothing found", "empty-title") { session.search.setText("zzz") }
        ui.runOnIdle { session.search.setText("") }
        wait("row-3")
        stop("Search, a tag filter", "filter-tag") { session.search.addTagFilter(seed.red) }
        ui.runOnIdle { session.search.removeTagFilter(seed.red) }
        wait("row-3")
        stop("Search, selecting", "tag-add") { sel.selectAll(listOf(seed.scarf, seed.buttons)) }
        click("tag-add")
        stop("Add tag to several", "tag-panel", "tag-panel") { }
        click("pop-close")
        wait("tag-panel", there = false)
        click("tag-remove")
        stop("Remove tag from several", "tag-panel", "tag-panel") { }
        click("pop-close")
        wait("tag-panel", there = false)
        click("search-move")
        stop("Move several", "move-title", "item-pane") { }
        click("move-close")
        wait("move-title", there = false)
        stop("Search, tag removed", "undo-text") { runBlocking { sel.removeTag(seed.red) } }
        ui.runOnIdle { runBlocking { sel.undoRemoval() } }
        stop("Search, tag added", "undo-text") { runBlocking { sel.addNewTag("for the winter") } }
        ui.runOnIdle { runBlocking { sel.undoAddition() } }
        stop("Search, selection cleared", "undo-text") { sel.clearWithUndo() }
        stop("Quick add", "quick-field") { nav.open(Route.QuickAdd) }
        ui.runOnIdle { go(Route.Search) }
    }

    private fun item() {
        lateinit var model: ItemModel
        ui.runOnIdle { nav.open(Route.Item(seed.scarf)) }
        wait("item-photo-0")
        ui.runOnIdle { model = session.itemPage(seed.scarf) }
        until("the item's fields") { model.state.value.fields.size == FIELDS }
        stop("An item", "item-photo-0") { }
        val sheets = listOf(
            "Split" to ItemSheet.Split, "Add tag" to ItemSheet.AddTag, "Add field" to ItemSheet.AddField,
            "Earlier names" to ItemSheet.Earlier(ItemGroup.entries.first()),
        )
        for ((name, sheet) in sheets) {
            stop("An item: $name", "item-panel", "item-panel") { model.openSheet(sheet) }
            end("item-panel") { model.closeSheet() }
        }
        stop("An item: Move", "move-field", "item-panel") { model.openMove() }
        end("item-panel") { model.closeSheet() }
        val link = model.state.value.fields.last { it.def.type == FieldType.LINK }.def.id
        stop("An item: Link", "link-find", "item-panel") { model.openSheet(ItemSheet.Link(link)) }
        end("item-panel") { model.closeSheet() }
        ui.runOnIdle { runBlocking { model.removeTag(seed.red) } }
        wait("tag-1", there = false)
        stop("An item: tag removed", "undo-text") { }
        ui.runOnIdle { runBlocking { model.undo() } }
        stop("An item: photo", "photo-dialog", "photo-dialog") { model.openPhoto(0) }
        stop("An item: Delete photo", "photo-delete-dialog", "photo-delete-dialog") { runBlocking { model.askDeletePhoto() } }
        end("photo-dialog") { model.cancelDeletePhoto(); model.closePhoto() }
        val before = model.state.value.fields.indexOfFirst { it.def.type == FieldType.NUMBER }
        stop("An item: a field's earlier values", "item-panel", "item-panel") {
            model.openSheet(ItemSheet.FieldEarlier(model.state.value.fields[before].def.id))
        }
        end("item-panel") { model.closeSheet() }
        ui.runOnIdle { runBlocking { session.app.inventory.setPhotoOutdated(seed.scarf, false) } }
        until("the photo to be right again") { !model.state.value.item!!.photoOutdated }
        stop("An item: is the photo right", "outdated") { runBlocking { model.stepCount(1) } }
        ui.runOnIdle { model.closePhotoQuestion() }
        ui.runOnIdle { model.save { delete() } }
        until("the line after the delete") { session.search.notice.value != null }
        stop("An item: deleted", "undo-text") { }
        end("undo-text") { session.search.undoDelete() }
    }

    private fun tags() {
        val model = session.tags
        ui.runOnIdle { go(Route.Tags) }
        until("the tags") { !model.state.value.loading }
        stop("Tags", "kind-new") { }
        stop("Tags, one open", "tag-pane") { model.open(seed.sewing) }
        val kind = model.state.value.kinds.last().id
        val sheets = listOf(
            "New tag" to TagsSheet.NewTag(null), "New sub-tag" to TagsSheet.NewTag(seed.sewing), "Rename" to TagsSheet.Rename,
            "Move" to TagsSheet.Move, "Kind" to TagsSheet.Kind, "New kind" to TagsSheet.NewKind, "Rename kind" to TagsSheet.RenameKind(kind),
        )
        for ((name, sheet) in sheets) {
            stop("Tags: $name", "tags-panel", "tags-panel") { model.openSheet(sheet) }
            end("tags-panel") { model.closeSheet() }
        }
        stop("Tags: Delete tag", "delete-dialog", "delete-dialog") { runBlocking { model.requestDelete() } }
        end("delete-dialog") { model.cancelQuestion() }
        stop("Tags: Remove kind", "kind-remove-dialog", "kind-remove-dialog") { runBlocking { model.requestRemoveKind(kind) } }
        end("kind-remove-dialog") { model.cancelQuestion() }
        stop("Tags, moved", "undo-text") { model.open(seed.red); runBlocking { model.setKind(kind) } }
        stop("Tags: Add items", "tag-items-screen") { nav.open(Route.TagItems(seed.sewing)) }
        // Out of view at twice the text size, where the places make the rows taller.
        wait("row-0")
        ui.onNode(hasScrollToNodeAction() and hasAnyAncestor(hasTestTag("tag-items-screen"))).performScrollToNode(hasTestTag("row-3"))
        click("row-3")
        click("tag-items-close")
        stop("Tags: Add items, left", "leave-dialog", "leave-dialog") { }
        click("leave-keep")
        wait("leave-dialog", there = false)
        ui.runOnIdle { model.close() }
    }

    private fun places() {
        ui.runOnIdle { go(Route.Places) }
        until("the places") { !session.places.state.value.loading }
        stop("Places", "place-new") { }
        stop("Places: found", "place-row-armadio-della-camera") { session.places.setFind("armadio") }
        ui.runOnIdle { session.places.setFind("") }
        stop("Places: New place", "places-panel", "places-panel") { session.places.openNew() }
        end("places-panel") { session.places.closeNew() }
        lateinit var model: PlaceModel
        ui.runOnIdle { session.places.open(seed.wardrobe) }
        wait("place-photo-mark")
        ui.runOnIdle { model = session.placePage(seed.wardrobe) }
        until("the place's fields") { model.state.value.fields.size == FIELDS }
        stop("A place", "place-photo-mark") { }
        val link = model.state.value.fields.last { it.def.type == FieldType.LINK }.def.id
        val sheets = listOf(
            "Add tag" to PlaceSheet.AddTag, "Add field" to PlaceSheet.AddField, "Link" to PlaceSheet.Link(link),
            "New place here" to PlaceSheet.NewPlace, "New item here" to PlaceSheet.NewItem,
        )
        for ((name, sheet) in sheets) {
            stop("A place: $name", "place-panel", "place-panel") { model.openSheet(sheet) }
            end("place-panel") { model.closeSheet() }
        }
        stop("A place: Move", "move-field", "place-panel") { model.openMove() }
        end("place-panel") { model.closeSheet() }
        stop("A place: photo", "photo-dialog", "photo-dialog") { model.openPhoto() }
        stop("A place: Delete photo", "photo-delete-dialog", "photo-delete-dialog") { runBlocking { model.askDeletePhoto() } }
        end("photo-dialog") { model.cancelDeletePhoto(); model.closePhoto() }
        stop("A place: Delete", "delete-dialog", "delete-dialog") { runBlocking { model.requestDelete() } }
        end("delete-dialog") { model.cancelDelete() }
        stop("A place: Replace photo", "replace-dialog", "replace-dialog") { runBlocking { model.newPhoto(openCamera = null) } }
        end("replace-dialog") { model.keepPhoto() }
        ui.runOnIdle { runBlocking { session.app.inventory.setPhotoOutdated(seed.wardrobe, false) } }
        until("the place's photo to be right again") { model.state.value.place?.photoOutdated == false }
        stop("A place: is the photo right", "outdated-close") {
            runBlocking { model.addItemHere("Asciugamano") }
        }
        ui.runOnIdle { model.closePhotoQuestion() }
        stop("Mark items", "region-0") { nav.open(Route.Regions(seed.wardrobe)) }
        val regions = session.regions(seed.wardrobe)
        stop("Mark items: one selected", "region-selected") { regions.select(regions.state.value.marks.first().regionId) }
        stop("Mark items: Which item", "sheet-title", "regions-picker") { regions.drawFrame(FrameBox(0.05, 0.05, 0.2, 0.2)) }
        end("sheet-title") { regions.dropFrame() }
        ui.runOnIdle { go(Route.Search) }
        wait("row-3")
        stop("Search, moved: is the photo right", "outdated-close") {
            val sel = session.search.selection
            sel.selectAll(listOf(seed.buttons))
            sel.openMove()
            sel.pickMove(seed.sink)
            runBlocking { sel.confirmMove() }
            // The next action ends the undo bar, which shows before the question.
            repeat(2) { sel.toggle(seed.scarf) }
        }
        ui.runOnIdle { session.search.selection.closePhotoQuestion() }
    }

    private fun fields() {
        val model: FieldsModel = session.fields
        stop("Fields", "field-row-0") { go(Route.Fields) }
        stop("A field", "field-choice-1") { model.open(seed.finish) }
        stop("A field: Add tag", "fields-panel", "fields-panel") { model.openTagPicker() }
        end("fields-panel") { model.closeTagPicker() }
        stop("A field: Delete", "delete-dialog", "delete-dialog") { model.askDelete() }
        end("delete-dialog") { model.keep() }
        stop("A field: Remove choice", "choice-remove-dialog", "choice-remove-dialog") {
            runBlocking { model.askRemoveChoice(ChoiceRow("oak", "Rovere", count = 2)) }
        }
        end("choice-remove-dialog") { model.keepChoice() }
        ui.runOnIdle { model.setNewChoice("Noce") }
        click("field-close")
        stop("A field: a choice not saved", "unsaved-dialog", "unsaved-dialog") { }
        click("unsaved-confirm")
        wait("unsaved-dialog", there = false)
        for (type in FieldType.entries) stop("New field, $type", "field-new-title") { model.startNew(); model.pickType(type) }
        ui.runOnIdle { model.closeNew(); model.open(null) }
    }

    private fun trashAndSettings() {
        stop("Trash", "trash-row-0") { go(Route.Trash) }
        stop("Trash: Empty", "empty-trash-dialog", "empty-trash-dialog") { session.trash.askEmpty() }
        end("empty-trash-dialog") { session.trash.keep() }
        stop("Trash, one restored", "restored-open") {
            runBlocking { session.trash.restore(session.trash.state.value.rows.first().itemId) }
        }
        stop("Settings", "settings-screen") { go(Route.Settings) }
    }

    private companion object {
        /** How many fields the seed gives the scarf and the wardrobe. */
        const val FIELDS = 7
    }
}
