package com.hazia.chatelaine.ui

import com.hazia.chatelaine.ui.photo.AskedPhotos
import com.hazia.chatelaine.data.app.AppData
import com.hazia.chatelaine.data.app.SettingsStore
import com.hazia.chatelaine.data.app.SyncRunner
import com.hazia.chatelaine.data.sync.SyncFolder
import com.hazia.chatelaine.ui.camera.CameraModel
import com.hazia.chatelaine.ui.i18n.AppLanguage
import com.hazia.chatelaine.ui.i18n.stringsFor
import com.hazia.chatelaine.ui.tags.TagItemsModel
import com.hazia.chatelaine.ui.tags.TagsModel
import com.hazia.chatelaine.ui.item.ItemModel
import com.hazia.chatelaine.ui.item.ItemPageState
import com.hazia.chatelaine.ui.item.ItemPages
import com.hazia.chatelaine.ui.item.UnsavedItem
import com.hazia.chatelaine.ui.nav.Navigator
import com.hazia.chatelaine.ui.nav.Route
import com.hazia.chatelaine.ui.place.PlaceModel
import com.hazia.chatelaine.ui.place.RegionsModel
import com.hazia.chatelaine.ui.places.PlacesModel
import com.hazia.chatelaine.ui.photo.PhotoIntake
import com.hazia.chatelaine.ui.fields.FieldOn
import com.hazia.chatelaine.ui.fields.FieldsModel
import com.hazia.chatelaine.ui.photo.PhotoNotes
import com.hazia.chatelaine.ui.trash.TrashModel
import com.hazia.chatelaine.ui.quickadd.QuickAddModel
import com.hazia.chatelaine.ui.quickadd.QuickAddVisits
import com.hazia.chatelaine.ui.search.SearchModel
import com.hazia.chatelaine.ui.search.SearchNotice
import com.hazia.chatelaine.ui.selection.UNDO_MILLIS
import com.hazia.chatelaine.ui.settings.SettingsModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Clock

/** The table the database's triggers fill with each local change waiting for export: what starts a sync. */
private const val SYNC_OUTBOX = "sync_outbox"

/**
 * What the app holds while its process lives (on the phone, in the Application), so a rotation or a new window keeps
 * the query, the filters and the selection: the [nav]igation, the [language] (the stored choice, else the device's
 * [deviceTag]), the screens' models (Quick add's for the length of a visit), and the folder [sync], started here.
 * Later screens add their models here.
 *
 * [files] are the platform's pickers and folders: [PlatformFiles.folder] turns the stored `settings.syncFolder` (a
 * path on Windows, a tree URI on the phone) into the folder the sync uses; one object per folder name, so the sync
 * keeps what it read with it. [onBackupFolderChanged] hears of a backup folder picked or stopped in Settings (the phone
 * schedules its daily work, Windows backs up at once); [onBackupsStarted] of backups started after a recovery (a backup
 * at once). [scope] should allow blocking file access (the sync's rounds run in it).
 */
class AppSession(
    val app: AppData,
    val settings: SettingsStore,
    private val scope: CoroutineScope,
    deviceTag: String,
    val files: PlatformFiles = NoPlatformFiles,
    private val onBackupFolderChanged: (String?) -> Unit = {},
    private val onBackupsStarted: () -> Unit = {},
    val undoMillis: () -> Long = { UNDO_MILLIS },
) : QuickAddVisits, ItemPages {
    val nav = Navigator()

    /** What failed as its screen was left, said at the foot of the screen now showing ([ChatelaineApp]). */
    val late = LateFailures()

    init {
        // This device's record, for the names of earlier values on every device (item.md P13); a failed write is
        // tried again at the next start.
        scope.launch { runCatching { app.devices.register(app.deviceId, thisDeviceKind) } }
    }

    private val deviceLanguage = MutableStateFlow(AppLanguage.resolve(null, deviceTag))

    val language: StateFlow<AppLanguage> = combine(settings.settings, deviceLanguage) { s, device -> AppLanguage.known(s.language) ?: device }
        .stateIn(scope, SharingStarted.Eagerly, AppLanguage.resolve(settings.settings.value.language, deviceTag))

    /** The device's own language, which may change while the app runs: "Same as the device" follows it. */
    fun deviceLanguageIs(deviceTag: String) {
        deviceLanguage.value = AppLanguage.resolve(null, deviceTag)
    }

    private val quickAddVisit = MutableStateFlow<QuickAddModel?>(null)

    /**
     * Search's model. An item shown in Windows' pane, by any way (a result, the arrows, a row of the list), ends the
     * open Quick add visit's undo of it (quick-add.md decision 5): Undo never deletes an item opened since.
     */
    val search = SearchModel(app, scope, undoMillis, { settings.settings.value.dismissedNotices }) { id ->
        quickAddVisit.value?.opening(id)
    }.also { model ->
        // Another screen ends the visit to Search: the next one may ask about the same photos again (R31).
        scope.launch {
            var away = false
            nav.stack.collect {
                val left = it.last() != Route.Search
                if (away && !left) model.selection.backInSearch()
                away = left
            }
        }
    }

    /** The Tags screen's model (docs/design/tags.md): its texts in the app's language, read again when it changes. */
    val tags = TagsModel(app, scope, undoMillis) { stringsFor(language.value) }.also { model ->
        scope.launch { language.collect { model.refresh() } }
    }

    /** The Places screen's model (docs/design/places.md). */
    val places = PlacesModel(app, scope, undoMillis = undoMillis)

    /** The trash's model (docs/design/trash.md). */
    val trash = TrashModel(app, scope, undoMillis = undoMillis, purges = { settings.settings.value.syncFolder == null })

    /** The Fields screen's model (docs/design/fields.md): the presets' names in the app's language, read again when it changes. */
    val fields = FieldsModel(app, scope, undoMillis = undoMillis, late = late, onAdded = ::fieldAdded) { stringsFor(language.value) }.also { model ->
        scope.launch { language.collect { model.refresh() } }
    }

    /** "New field…" made the field [defId] for the page [on], which the person is back on: the cursor goes in it (item.md P10). */
    private fun fieldAdded(on: FieldOn, defId: String) = when (on) {
        is FieldOn.Item -> pages.value.open?.takeIf { it.itemId == on.id }?.cursorTo(defId)
        is FieldOn.Place -> {
            val open = placePageModel.value?.takeIf { it.placeId == on.id }
            if (open != null) open.cursorTo(defId) else cursorInPlace.value = on.id to defId
        }
    }

    /** The field made for a place in Places' pane, whose model ended as the form opened: the next one's, if of that place. */
    private val cursorInPlace = MutableStateFlow<Pair<String, String>?>(null)

    /** Every new photo's way in (R41): the platform's picker or a camera shot, through the platform's shrink. */
    val photoIntake: PhotoIntake by lazy { PhotoIntake(app.photos, files) }

    private val cameraModel = MutableStateFlow<CameraModel?>(null)

    /**
     * The camera's model for [route] (camera.md decision 2): the open one when it is that route's, so turning the phone
     * keeps the shot not yet used; else a new one (its flash off), the older one closed. [closeCamera] ends it when its
     * route leaves the stack.
     */
    fun camera(route: Route.Camera): CameraModel {
        cameraModel.value?.let { if (it.route == route) return it }
        val made = CameraModel(app, route, photoIntake, scope)
        cameraModel.getAndUpdate { made }?.let(::endCamera)
        return made
    }

    /** Ends [model]'s camera, if it is still the open one. */
    fun closeCamera(model: CameraModel) {
        if (cameraModel.compareAndSet(model, null)) endCamera(model)
    }

    /** A photo still being stored is waited for: one that cannot be added has no camera to say it on. */
    private fun endCamera(model: CameraModel) {
        model.close()
        scope.launch { model.unseenFailure()?.let { late.say(LateFailure.Photo(it)) } }
    }

    private val placePageModel = MutableStateFlow<PlaceModel?>(null).also { open ->
        scope.launch { language.collect { open.value?.refresh() } }
    }

    /** On Windows the places open in Places' pane: one visit, until another screen opens, as Search's (R31). */
    private val placesVisit = AskedPhotos().also { visit ->
        scope.launch {
            nav.stack.map { it.last() }.distinctUntilChanged().collect {
                if (it == Route.Places || it is Route.Place) visit.newVisit(app)
            }
        }
    }

    /**
     * The Place page's model for [placeId]: the open one when it is that place's (a rotation keeps its drafts), else a
     * new one, the older one's drafts saved and closed. A place deleted on another device closes its page, and Places
     * says so (place.md decision 11).
     */
    fun placePage(placeId: String): PlaceModel {
        placePageModel.value?.let { if (it.placeId == placeId) return it }
        val visit = if (itemOpensInPane) placesVisit else AskedPhotos()
        val made = PlaceModel(app, placeId, scope, { stringsFor(language.value) }, photoIntake, undoMillis, visit) { gone ->
            places.placeGone(placeId, elsewhere = !gone.deletedHere)
            if (!gone.deletedHere || nav.stack.value.lastOrNull() == Route.Place(placeId)) {
                nav.closePlace(placeId)
            }
        }
        cursorInPlace.getAndUpdate { null }?.let { (place, defId) -> if (place == placeId) made.cursorTo(defId) }
        placePageModel.getAndUpdate { made }?.let(::endPlacePage)
        return made
    }

    /** Saves [model]'s drafts and ends it, if it is still the open Place page. */
    fun closePlacePage(model: PlaceModel) {
        if (placePageModel.compareAndSet(model, null)) endPlacePage(model)
    }

    /** The Place pages being ended, their saves still running: [flush] waits for them. */
    private val placesEnding = MutableStateFlow<Set<PlaceModel>>(emptySet())

    private fun endPlacePage(model: PlaceModel) {
        placesEnding.update { it + model }
        scope.launch {
            try {
                val saved = model.finish()
                // The page does not come back, so this is where what it could not do is said.
                val page = model.state.value
                if (!saved) late.say(LateFailure.NotSaved(page.place?.name))
                if (!page.gone) sayPhotos(page.photoNotes)
            } finally {
                model.close()
                placesEnding.update { it - model }
            }
        }
    }

    /** The photos a page left meanwhile could not add, and never showed so. */
    private fun sayPhotos(notes: PhotoNotes) = notes.unseen.values.forEach { late.say(LateFailure.Photo(it.result)) }

    private val regionsPage = MutableStateFlow<RegionsModel?>(null)

    /**
     * The marking screen's model for [placeId] (camera.md decisions 8–10): the open one when it is that place's (a
     * rotation keeps the frame being named), else a new one, the older one closed.
     */
    fun regions(placeId: String): RegionsModel {
        regionsPage.value?.let { if (it.placeId == placeId) return it }
        val made = RegionsModel(app, placeId, scope, undoMillis)
        regionsPage.getAndUpdate { made }?.let(::endRegions)
        return made
    }

    /** Ends [model]'s marking screen, if it is still the open one. */
    fun closeRegions(model: RegionsModel) {
        if (regionsPage.compareAndSet(model, null)) endRegions(model)
    }

    /** A mark still being saved is waited for: one that fails has no screen to say it on. */
    private fun endRegions(model: RegionsModel) {
        model.close()
        scope.launch {
            if (model.lostWrite()) late.say(LateFailure.NotSaved(model.state.value.place?.name))
            // The photos of the places marking took items from: the place's page asks, back on screen, or Search, where
            // an item opened from the marks shows on Windows.
            val from = model.takenFrom()
            placePageModel.value?.takeIf { it.placeId == model.placeId }?.takenFrom(from) ?: search.selection.takenFrom(from)
        }
    }

    private val tagItemsPage = MutableStateFlow<TagItemsModel?>(null)

    /**
     * The picking screen's model for [tagId]: the open one when it is that tag's (a rotation keeps the picks), else a
     * new one, the older one closed. [closeTagItems] ends it when its route leaves the stack.
     */
    fun tagItems(tagId: String): TagItemsModel {
        tagItemsPage.value?.let { if (it.tagId == tagId) return it }
        val made = TagItemsModel(app, scope, tagId, undoMillis)
        tagItemsPage.getAndUpdate { made }?.close()
        return made
    }

    /** Ends [model]'s picking screen, if it is still the open one. */
    fun closeTagItems(model: TagItemsModel) {
        if (tagItemsPage.compareAndSet(model, null)) model.close()
    }

    /** Quick add's model while a visit lasts, else null: on Windows, whether the visit is open in Search's pane. */
    override val quickAddOpen: StateFlow<QuickAddModel?> = quickAddVisit.asStateFlow()

    /**
     * This visit's Quick add model: a fresh one when no visit is open, else the same one, so a rotation, the Item page
     * or (on Windows) a result shown in the pane keeps the visit's list. The visit ends with [endQuickAdd]; on the
     * phone, when Quick add's screen leaves the back stack (`ChatelaineApp`, by the screen's own model).
     */
    /*
     * How a visit ends. Each end asked for makes its own [EndToken] and puts it in the model's `endToken`: the newest
     * one is current, and an older one's waiter does nothing. [quickAdd] takes the visit up again by clearing the token
     * (one compare-and-set), and a waiter ends the visit only by turning its own token into [Closing] (one
     * compare-and-set), so the two never both win. [Closing] is final: a quickAdd that meets it helps clear the visit
     * and starts a new one, never returning a model that is being closed.
     */

    /** One end of a visit: the failures seen when it was asked for, and whether a late failure shows Quick add again. */
    private class EndToken(val failuresSeen: Int, val reopen: Boolean)

    /** The token of a visit whose end has won: it is being closed. */
    private object Closing

    override fun quickAdd(): QuickAddModel {
        while (true) {
            val open = quickAddVisit.value
            if (open == null) {
                val made = QuickAddModel(app, scope, undoMillis)
                if (quickAddVisit.compareAndSet(null, made)) return made
                made.close()
                continue
            }
            val token = open.endToken.value
            if (token === Closing) {
                // Its end is under way: clear it (the waiter may not have yet), then start a new visit.
                quickAddVisit.compareAndSet(open, null)
                continue
            }
            // Taken up again: a pending end (the phone's New item within a save's time) is called off.
            if (open.endToken.compareAndSet(token, null)) return open
        }
    }

    /** Ends the Quick add visit, if one is open, as [endQuickAdd] (model) does: the next [quickAdd] starts empty. */
    override fun endQuickAdd() {
        quickAddVisit.value?.let { endQuickAdd(it) }
    }

    /**
     * Ends the visit of [model] only: a newer visit, opened since, stays open. A save still pending (Esc or ✕ right
     * after Enter) is waited for first; if it fails, the visit stays open with the failure bar and the name back in the
     * field, as for any failure, and when any end of it came from leaving Quick add's route ([reopen], the phone), that
     * screen shows again. A [quickAdd] meanwhile takes the visit up again and calls the end off.
     */
    fun endQuickAdd(model: QuickAddModel, reopen: Boolean = false) {
        // Those the screen has drawn, not those there are: one that came as it was left is news to the person.
        val failuresSeen = model.failuresSeen
        var token: EndToken
        while (true) {
            val previous = model.endToken.value
            if (previous === Closing) return
            // Once an end of this visit asked to show the screen again, a later one does too.
            token = EndToken(failuresSeen, reopen || (previous as? EndToken)?.reopen == true)
            if (model.endToken.compareAndSet(previous, token)) break
        }
        if (!model.savePending) {
            finishEnd(model, token)
            return
        }
        scope.launch {
            model.awaitSaves()
            finishEnd(model, token)
        }
    }

    /** What [token]'s end does once no save is pending, if it is still the current one. */
    private fun finishEnd(model: QuickAddModel, token: EndToken) {
        val state = model.state.value
        if (state.failures > token.failuresSeen) {
            // Called off, or asked for again since: what this one saw is not its to say.
            if (!model.endToken.compareAndSet(token, null)) return
            // The visit stays open, its bar and the name in the field; said so, it can be left the next time.
            model.drawn(state)
            if (token.reopen && quickAddVisit.value === model) nav.open(Route.QuickAdd)
        } else if (model.endToken.compareAndSet(token, Closing)) {
            quickAddVisit.compareAndSet(model, null)
            model.close()
        }
    }

    /** For tests only: whether the open visit has an end waiting for a pending save (tests wait for it). */
    val quickAddEnding: Boolean get() = quickAddVisit.value?.endToken?.value is EndToken

    /**
     * For tests only: ends the open visit, if any, and starts a new one with [model], such as one over a write that
     * fails on demand. The app itself opens visits with [quickAdd].
     */
    fun startQuickAdd(model: QuickAddModel = QuickAddModel(app, scope, undoMillis)): QuickAddModel {
        quickAddVisit.getAndUpdate { model }?.close()
        return model
    }

    /*
     * The Item pages, as one small state machine ([Pages], changed only by compare-and-set). A page is open (at most
     * one), held, or ended. Opening an item ends the open page; ending a page holds it under a fresh token while its
     * saves finish ([ItemModel.finish]). Only the finish holding the current token decides (an older one, from before
     * the page was taken up again, does nothing): saved, the page ends. Failed, it comes back where items open, once:
     * only when it has not come back since its last successful save, and only when nothing is open or about to open
     * there (no page open, Windows' pane free and not holding Quick add, the phone's top not an Item screen), so an
     * automatic reopen never ends or overrides a page the person opened, and a page whose saves keep failing can still
     * be left. Otherwise it stays held, unsaved, and Search offers it with "Open". Taking a held page up again
     * ([itemPage]) drops its token.
     *
     * Held unsaved pages stay until their item is saved through "Open" (the page then ends saved), or the item is
     * deleted. Nothing drops their drafts.
     */

    /** A page being ended ([unsaved] false: its finish runs) or held unsaved; [token] names its current end. */
    private class Held(val model: ItemModel, val token: Any, val unsaved: Boolean)

    /** [reopened]: the pages that came back after a failed end, since their last successful save. */
    private data class Pages(
        val open: ItemModel? = null,
        val held: Map<String, Held> = emptyMap(),
        val reopened: Set<String> = emptySet(),
    )

    private val pages = MutableStateFlow(Pages())

    /** For tests only: the open Item page's model, or null (the phone: its screen's; Windows: the item in Search's pane). */
    val openItemPage: ItemModel? get() = pages.value.open

    override val unsavedItems: StateFlow<List<UnsavedItem>> = pages
        .map { p -> p.held.values.filter { it.unsaved }.map { UnsavedItem(it.model.itemId, it.model.state.value.item?.name.orEmpty()) } }
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    private val _settles = MutableStateFlow(0)

    /** For tests only: ends of pages settled so far, so a test knows no further reopen is coming. */
    val itemPageSettles: StateFlow<Int> = _settles.asStateFlow()

    /** Sets [pages] from [from] to [to] if no one changed it meanwhile. */
    private fun move(from: Pages, to: Pages): Boolean = pages.compareAndSet(from, to)

    /**
     * The Item page's model for [itemId]: the open one when it is that item's (a rotation, back to Search's pane, or a
     * recomposition after it was deleted, so its notice stays), the held one for it, else a new one. A held one whose
     * item was deleted is not used: that page stays gone, and the item may be back (the line's Undo, item.md P12). The
     * page open before it is ended.
     */
    override fun itemPage(itemId: String): ItemModel {
        var made: ItemModel? = null
        while (true) {
            val p = pages.value
            p.open?.let { if (it.itemId == itemId) return it.also { made?.close() } }
            val kept = p.held[itemId]?.model
            val model = kept?.takeUnless { it.state.value.gone } ?: made ?: newPage(itemId).also { made = it }
            val ending = p.open
            val token = Any()
            var held = p.held - itemId
            if (ending != null) held = held + (ending.itemId to Held(ending, token, unsaved = false))
            if (move(p, p.copy(open = model, held = held))) {
                if (made != null && made !== model) made.close()
                // Its own end no longer counts, so it is closed here; its saves under way go on in the session's scope.
                if (kept !== model) kept?.close()
                if (ending != null) finishLater(ending, token)
                return model
            }
        }
    }

    override fun closeItemPage(itemId: String?) {
        while (true) {
            val p = pages.value
            val open = p.open ?: return
            if (itemId != null && open.itemId != itemId) return
            val token = Any()
            if (move(p, p.copy(open = null, held = p.held + (open.itemId to Held(open, token, unsaved = false))))) {
                finishLater(open, token)
                return
            }
        }
    }

    override fun openUnsaved(itemId: String) {
        if (itemOpensInPane) search.showInPane(itemId, focusName = true) else nav.open(Route.Item(itemId))
    }

    private fun newPage(itemId: String) =
        ItemModel(
            app, itemId, scope, undoMillis, photoIntake, { stringsFor(language.value) },
            // Windows shows it in Search: one visit (R31).
            askedPhotos = if (itemOpensInPane) search.selection.askedPhotos else AskedPhotos(),
        ) { gone -> itemGone(itemId, gone) }

    /** Ends [model]'s page once its saves are done and its drafts saved, if [token] is still its current end. */
    private fun finishLater(model: ItemModel, token: Any) {
        scope.launch {
            settle(model, token, model.finish())
            _settles.update { it + 1 }
        }
    }

    /** Whether nothing is open, or about to open, where items open: a page that failed to end may come back there. */
    private fun placeFree(p: Pages): Boolean {
        if (p.open != null) return false
        if (!itemOpensInPane) return nav.stack.value.last() !is Route.Item
        val pane = search.pane.value
        val quickInPane = quickAddVisit.value != null && !pane.overQuickAdd
        return pane.openId == null && !quickInPane
    }

    private fun settle(model: ItemModel, token: Any, saved: Boolean) {
        val id = model.itemId
        while (true) {
            val p = pages.value
            if (p.held[id]?.token !== token) return
            if (saved || model.state.value.gone) {
                if (move(p, p.copy(held = p.held - id, reopened = p.reopened - id))) {
                    model.state.value.let { if (!it.gone) sayPhotos(it.photoNotes) }
                    model.close()
                    return
                }
                continue
            }
            if (id !in p.reopened && placeFree(p)) {
                // The page comes back once, with its bar and drafts.
                if (move(p, p.copy(open = model, held = p.held - id, reopened = p.reopened + id))) {
                    if (itemOpensInPane) search.showInPane(id) else nav.open(Route.Item(id))
                    return
                }
                continue
            }
            if (move(p, p.copy(held = p.held - id + (id to Held(model, token, unsaved = true))))) return
        }
    }

    /**
     * Saves what the person typed before the process ends (Windows' window closing): ends the open Item page, then
     * waits until it and every held page have saved their drafts ([ItemModel.finish]: a held page that failed before
     * tries again), the Place page and the Fields page too, and until the Quick add visit's saves are done. A write
     * that fails stays failed: nothing more can be done for it here. Call it before [scope] is cancelled, under a time
     * limit.
     */
    suspend fun flush() {
        closeItemPage()
        val p = pages.value
        val items = (listOfNotNull(p.open) + p.held.values.map { it.model }).map { page -> suspend { page.finish(); Unit } }
        val places = (placesEnding.value + listOfNotNull(placePageModel.value)).map { page -> suspend { page.finish(); Unit } }
        for (finish in items + places + suspend { fields.commitPage() }) {
            try {
                finish()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // One page's unexpected failure must not keep the others from saving.
            }
        }
        quickAddVisit.value?.awaitSaves()
    }

    /**
     * Saves every page's drafts, the pages staying as they are: the phone calls it when the app goes to the background,
     * where Android may end the process without a word ([ItemModel.saveDrafts], [PlaceModel.saveDrafts]).
     */
    fun saveDrafts() {
        val p = pages.value
        val items = (listOfNotNull(p.open) + p.held.values.map { it.model }).map { page -> suspend { page.saveDrafts() } }
        val place = listOfNotNull(placePageModel.value).map { page -> suspend { page.saveDrafts() } }
        for (save in items + place + suspend { fields.saveDrafts() }) {
            scope.launch {
                try {
                    save()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // A failed save shows on its page's bar; the others still save.
                }
            }
        }
    }

    /** For tests only: whether a page for [itemId] is being ended, its saves still running (tests wait for it). */
    fun itemPageClosing(itemId: String): Boolean = pages.value.held[itemId]?.unsaved == false

    /** The page that showed once a deleted item's page had closed: [ChatelaineApp] says it there too (item.md decision 7). */
    var backFromGone: Route? = null
        private set

    /**
     * An item with a page was deleted. Its page on screen (item.md decisions 7 and 10): Search says so where its undo
     * bar sits, and Windows' pane empties; the phone's page closes itself, and the page it was opened from says so. A held page of it, not on screen, is just
     * released (its unsaved notice goes), with nothing said, unless its own delete ended only now: that one has its Undo
     * on the line. A page open under another screen ends here, since no screen of its own does it: opened again once the
     * item is back, it would still be the deleted one.
     */
    private fun itemGone(itemId: String, gone: ItemPageState) {
        while (true) {
            val p = pages.value
            val h = p.held[itemId]
            if (h == null || !h.unsaved && gone.deletedHere) {
                val top = nav.stack.value.last()
                val covered = top != if (itemOpensInPane) Route.Search else Route.Item(itemId)
                // An earlier page of it, further back, has nothing to show either.
                if (!itemOpensInPane) {
                    nav.closeItem(itemId)
                    backFromGone = nav.stack.value.last()
                }
                if (gone.deletedHere) {
                    search.showNotice(SearchNotice.Deleted(itemId, gone.item?.name.orEmpty()))
                } else if ((search.notice.value as? SearchNotice.Undoable)?.itemId != itemId) {
                    // Not for one deleted here a moment ago, opened from a list not read again yet: its line has Undo.
                    search.showNotice(SearchNotice.DeletedElsewhere)
                }
                if (gone.deletedHere) {
                    search.selection.noticeShown()
                    trash.noticeShown()
                }
                // The line is newer than the open visit's last add: its undo bar ends (quick-add.md decision 5).
                quickAddVisit.value?.noticeShown()
                // Shown over a Quick add visit, the pane goes back to it, which says so (quick-add.md decision 9).
                search.paneItemGone(itemId)
                if (covered) closeItemPage(itemId)
                return
            }
            if (!h.unsaved) return // being ended: its finish sees it gone, and ends it
            if (move(p, p.copy(held = p.held - itemId, reopened = p.reopened - itemId))) {
                h.model.close()
                return
            }
        }
    }

    private var folder: Pair<String, SyncFolder>? = null

    val sync = SyncRunner(
        sync = app::sync,
        folder = ::currentFolder,
        localWrites = app.changes(SYNC_OUTBOX),
        pending = app::pendingExport,
        scope = scope,
        wallMillis = { Clock.System.now().toEpochMilliseconds() },
    ).also { it.start() }

    /**
     * The folder `settings.syncFolder` names, made once per name; null while none is picked. One that cannot be opened
     * throws, and the round fails with it (Settings shows the failure), to be tried again the next time.
     */
    private fun currentFolder(): SyncFolder? {
        val name = settings.settings.value.syncFolder ?: return null
        folder?.let { (n, f) -> if (n == name) return f }
        return files.folder(name).also { folder = name to it }
    }

    /** The Settings screen's model (docs/design/settings.md). */
    val settingsScreen = SettingsModel(
        app, settings, files, sync, scope, onBackupFolderChanged, deviceLanguage = deviceLanguage,
        onBackupsStarted = onBackupsStarted,
    )
}
