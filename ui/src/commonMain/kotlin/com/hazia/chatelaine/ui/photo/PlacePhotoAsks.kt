package com.hazia.chatelaine.ui.photo

import com.hazia.chatelaine.data.PHOTO
import com.hazia.chatelaine.data.PLACE_TABLE
import com.hazia.chatelaine.data.Place
import com.hazia.chatelaine.data.app.AppData
import com.hazia.chatelaine.data.byName
import kotlin.concurrent.Volatile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.withLock

/** The question about the photos of the places a move left and entered (search.md S3): [placeIds], and their [names] in the same order. */
data class PhotoAsk(val placeIds: List<String>, val names: List<String>)

/**
 * What one visit knows of its photo questions (R31): the photos there were as it began, and those asked about since. A
 * page has its own; on Windows Search and the items open in its pane share one, and so do the places open in Places'
 * pane: reopened there, a page is still in the same visit.
 */
class AskedPhotos {
    /** One question about places' photos at a time, over all who ask in this visit. */
    internal val lock = Mutex()

    private val reading = Mutex()

    /** Null until read. */
    @Volatile
    private var first: Set<String>? = null

    private val asked = MutableStateFlow<Set<String>>(emptySet())

    /** Those who ask in this visit, each with the photos of its question still open. */
    private val askers = MutableStateFlow<Map<Any, () -> Set<String>>>(emptyMap())

    internal fun join(asker: Any, open: () -> Set<String>) = askers.update { it + (asker to open) }

    internal fun leave(asker: Any) = askers.update { it - asker }

    /** Reads the photos there are, the first time; a read that fails is tried again the next time. */
    internal suspend fun begin(app: AppData) = reading.withLock {
        if (first == null) first = photosNow(app)
    }

    /** Its screen shows again: a new visit, which asks anew, but not about the photos of a question still open. */
    internal suspend fun newVisit(app: AppData) = lock.withLock {
        reading.withLock { first = photosNow(app) }
        asked.value = askers.value.values.flatMapTo(HashSet()) { it() }
    }

    /** Whether [photo] was there as the visit began and has not been asked about in it. */
    internal fun mayAsk(photo: String): Boolean = photo in first.orEmpty() && photo !in asked.value

    /** [photos] are asked about; those that were not before. */
    internal fun ask(photos: Set<String>): Set<String> = photos - asked.getAndUpdate { it + photos }

    /** The question about [photos] was taken back, or never seen. */
    internal fun forget(photos: Set<String>) = asked.update { it - photos }
}

/** The photos there are now; null when they cannot be read. */
internal suspend fun photosNow(app: AppData): Set<String>? = try {
    app.photos.ids()
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    null
}

/**
 * Asks about the photos of the places things were moved out of and into (R31, search.md S3), for one page or for Search.
 * Each photo is asked about once in a visit ([visit]); one added since the visit began, or marked outdated, not at all.
 * An open question takes in the next move's places, and drops a place that no longer needs it (a new photo, the flag
 * raised or the place deleted elsewhere). [show] hears the question as it is now, null for none.
 */
internal class PlacePhotoAsks(
    private val app: AppData,
    scope: CoroutineScope,
    private val visit: AskedPhotos = AskedPhotos(),
    private val show: (PhotoAsk?) -> Unit,
) {
    private val lock get() = visit.lock

    /** The photo asked about, by its place's id. */
    @Volatile
    private var open: Map<String, String> = emptyMap()

    /** The photos asked about here that were on screen ([wasSeen]). */
    @Volatile
    private var seen: Set<String> = emptySet()

    init {
        visit.join(this) { open.values.toSet() }
        scope.launch {
            visit.begin(app)
            app.changes(PLACE_TABLE, PHOTO).collect { if (open.isNotEmpty()) ask(emptyList()) }
        }
    }

    /**
     * Something was moved out of or into [placeIds]. Asked only some time after the move, [then] holds the photos there
     * were as it was made (`photosNow`): one added since shows it already.
     */
    suspend fun moved(placeIds: Collection<String>, then: Set<String>? = null) {
        if (placeIds.isNotEmpty()) ask(placeIds, then)
    }

    /** A read that fails leaves the question as it was: the move is saved, and each place's page still has its photo. */
    private suspend fun ask(more: Collection<String>, then: Set<String>? = null) = lock.withLock {
        val before = open
        visit.begin(app)
        val found = try {
            photosOf(before.keys + more)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return@withLock
        }
        val now = found.filter { (place, photo) ->
            before[place.id] == photo || (place.id in more && (then == null || photo in then) && visit.mayAsk(photo))
        }
        open = now.associate { (place, photo) -> place.id to photo }
        visit.ask(open.values.toSet())
        show(if (now.isEmpty()) null else PhotoAsk(now.map { it.first.id }, now.map { it.first.name }))
    }

    /** The places among [ids] with a photo not marked outdated, by name, each with its newest photo. */
    private suspend fun photosOf(ids: Set<String>): List<Pair<Place, String>> {
        val inventory = app.inventory
        val withPhotos = inventory.photographed(ids)
        if (withPhotos.isEmpty()) return emptyList()
        return inventory.places().filter { it.id in withPhotos && !it.photoOutdated }.sortedWith(byName { it.name to it.id })
            .mapNotNull { place -> app.photos.of(place.id).lastOrNull()?.let { place to it.id } }
    }

    /** The question goes, answered or closed with ✕: the places it was about. */
    suspend fun close(): List<String> = lock.withLock {
        val ids = open.keys.toList()
        open = emptyMap()
        show(null)
        ids
    }

    /** "Retake them": raises the flag of each of [placeIds] that still has a photo. */
    suspend fun retake(placeIds: List<String>) {
        val inventory = app.inventory
        inventory.photographed(placeIds).forEach { inventory.setPhotoOutdated(it, true) }
    }

    /** The question shows: on a page it can wait behind the page's own. */
    fun wasSeen() {
        seen = seen + open.values
    }

    /** The page is closed, its question with it: one that was never on screen has not been asked. */
    fun end() {
        visit.leave(this)
        visit.forget(open.values.toSet() - seen)
    }
}
