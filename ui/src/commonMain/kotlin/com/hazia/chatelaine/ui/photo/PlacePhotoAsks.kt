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
import kotlinx.coroutines.sync.withLock

/** The question about the photos of the places a move left and entered (search.md S3): [placeIds], and their [names] in the same order. */
data class PhotoAsk(val placeIds: List<String>, val names: List<String>)

/**
 * Asks about the photos of the places things were moved out of and into (R31, search.md S3), for one page or for Search.
 * Each photo is asked about once in a visit, one marked outdated not at all. An open question takes in the next move's
 * places, and drops a place that no longer needs it (a new photo, the flag raised or the place deleted elsewhere). [show]
 * hears the question as it is now, null for none.
 */
internal class PlacePhotoAsks(private val app: AppData, scope: CoroutineScope, private val show: (PhotoAsk?) -> Unit) {
    private val lock = Mutex()

    /** The photo asked about, by its place's id. */
    @Volatile
    private var open: Map<String, String> = emptyMap()

    /** The photos asked about in this visit. */
    @Volatile
    private var asked: Set<String> = emptySet()

    init {
        scope.launch {
            app.changes(PLACE_TABLE, PHOTO).collect { if (open.isNotEmpty()) ask(emptyList()) }
        }
    }

    /** Something was moved out of or into [placeIds]. */
    suspend fun moved(placeIds: Collection<String>) {
        if (placeIds.isNotEmpty()) ask(placeIds)
    }

    /** A read that fails leaves the question as it was: the move is saved, and each place's page still has its photo. */
    private suspend fun ask(more: Collection<String>) = lock.withLock {
        val before = open
        val found = try {
            photosOf(before.keys + more)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return@withLock
        }
        val now = found.filter { (place, photo) -> before[place.id] == photo || (place.id in more && photo !in asked) }
        open = now.associate { (place, photo) -> place.id to photo }
        asked = asked + open.values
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

    /** The page was left and may be shown again (Search): its next visit asks anew, but not about a question still open. */
    fun newVisit() {
        asked = open.values.toSet()
    }
}
