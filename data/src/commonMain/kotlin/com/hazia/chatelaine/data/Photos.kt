package com.hazia.chatelaine.data

import com.hazia.chatelaine.data.blob.BlobStore
import com.hazia.chatelaine.data.blob.Sha256
import com.hazia.chatelaine.data.blob.isIntact
import com.hazia.chatelaine.data.io.BUFFER
import com.hazia.chatelaine.data.io.ByteSource

/** A photo as a screen lists it: [present] is false while its file has not arrived from the device that took it. */
data class PhotoRef(val id: String, val hash: String, val takenAt: Long, val present: Boolean)

/**
 * The photos of items and places with their files (R41, R56): one call stores a picture and its record. The file is
 * read in pieces and stored under the SHA-256 of its bytes. Blocking file work: call it off the main thread.
 */
class Photos internal constructor(
    private val db: ChatelaineDatabase,
    private val inventory: Inventory,
    private val store: BlobStore,
) {
    /**
     * Stores the picture [jpeg] and records it on an item or a place, exactly one of them; its id. [jpeg] is read
     * twice, to name the file by its hash and then to store it; bytes that change between the two reads store nothing
     * and record nothing. The owner's "photo outdated" flag goes down (R31).
     */
    suspend fun add(ownerItemId: String?, ownerPlaceId: String?, jpeg: ByteSource): String {
        // Checked before any file is written, so a wrong call leaves nothing behind.
        require((ownerItemId == null) != (ownerPlaceId == null)) { "a photo is on an item or on a place, not both and not neither" }
        val hash = Sha256().also { h -> jpeg.open().use { input -> pieces(input::read) { b, n -> h.update(b, n) } } }.hex()
        // A copy already here is kept when it is whole; a damaged one is written again.
        val stored = store.isIntact(hash) || jpeg.open().use { store.writeFrom(hash, it) }
        check(stored) { "the picture changed while it was read" }
        return inventory.addPhoto(ownerItemId, ownerPlaceId, hash)
    }

    /** The photos of the item or place [ownerId], oldest first. */
    suspend fun of(ownerId: String): List<PhotoRef> {
        val dao = db.photoDao()
        return (dao.photosOfItem(ownerId) + dao.photosOfPlace(ownerId))
            .sortedWith(compareBy({ it.takenAt }, { it.id }))
            .map { PhotoRef(it.id, it.hash, it.takenAt, present = store.size(it.hash) != null) }
    }

    /** The ids of every place's photos. */
    suspend fun idsOnPlaces(): Set<String> = db.photoDao().idsOnPlaces().toSet()

    /** Removes the photo and its regions; its file stays until the sweep finds nothing naming it ([Inventory.removePhoto]). */
    suspend fun remove(photoId: String) = inventory.removePhoto(photoId)

    /** The picture stored under [hash], or null while its file has not arrived from the other device. */
    fun read(hash: String): ByteArray? = store.read(hash)

    private inline fun pieces(read: (ByteArray) -> Int, use: (ByteArray, Int) -> Unit) {
        val buffer = ByteArray(BUFFER)
        while (true) {
            val n = read(buffer)
            if (n < 0) return
            use(buffer, n)
        }
    }
}
