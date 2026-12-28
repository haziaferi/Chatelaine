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
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.withLock

/** The question about the photos of the places a move left and entered (search.md S3): [placeIds], and their [names] in the same order. */
data class PhotoAsk(val placeIds: List<String>, val names: List<String>)

/**
 * The places' photos asked about in one visit (R31). A page has its own; on Windows the items open in Search's pane, so
 * their pages share Search's: one visit asks once, wherever the move was made.
 */
class AskedPhotos {
    internal val lock = Mutex()

    @Volatile
    internal var asked: Set<String> = emptySet()

    /** Those who ask in this visit, for the questions still open. */
    internal val askers = MutableStateFlow<Set<PlacePhotoAsks>>(emptySet())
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

    /** The places' photos there were as this visit began; null until read. */
    @Volatile
    private var first: Set<String>? = null

    init {
        visit.askers.update { it + this }
        scope.launch {
            lock.withLock { readFirst() }
            app.changes(PLACE_TABLE, PHOTO).collect { if (open.isNotEmpty()) ask(emptyList()) }
        }
    }

    /**
     * Something was moved out of or into [placeIds]. Asked only some time after the move, [then] holds the photos there
     * were as it was made ([photosNow]): one added since shows it already.
     */
    suspend fun moved(placeIds: Collection<String>, then: Set<String>? = null) {
        if (placeIds.isNotEmpty()) ask(placeIds, then)
    }

    /** The places' photos there are now; null when they cannot be read. */
    suspend fun photosNow(): Set<String>? = try {
        app.photos.idsOnPlaces()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    private suspend fun readFirst(): Set<String>? = first ?: photosNow().also { first = it }

    /** A read that fails leaves the question as it was: the move is saved, and each place's page still has its photo. */
    private suspend fun ask(more: Collection<String>, then: Set<String>? = null) = lock.withLock {
        val before = open
        val known = readFirst() ?: return@withLock
        val found = try {
            photosOf(before.keys + more)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return@withLock
        }
        val now = found.filter { (place, photo) ->
            before[place.id] == photo || (place.id in more && photo in known && (then == null || photo in then) && photo !in visit.asked)
        }
        open = now.associate { (place, photo) -> place.id to photo }
        visit.asked += open.values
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

    /** Search shows again: a new visit, which asks anew, but not about the photos of a question still open. */
    suspend fun newVisit() = lock.withLock {
        visit.asked = visit.askers.value.flatMapTo(HashSet()) { it.open.values }
        first = null
        readFirst()
        Unit
    }

    /** The page is closed, its question with it. */
    fun end() = visit.askers.update { it - this }
}
