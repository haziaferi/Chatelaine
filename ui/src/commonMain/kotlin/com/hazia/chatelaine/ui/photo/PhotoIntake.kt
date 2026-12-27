package com.hazia.chatelaine.ui.photo

import com.hazia.chatelaine.data.Photos
import com.hazia.chatelaine.data.io.ByteSource
import com.hazia.chatelaine.data.io.bytesSource
import com.hazia.chatelaine.ui.PlatformFiles
import kotlinx.coroutines.CancellationException

/** What became of adding a photo. */
enum class PhotoAdded { Added, NothingPicked, NotAPicture, Failed }

/** The photo view's delete question (camera.md decision 4): the photo, its [owner]'s name and how many [marks] go with it. */
data class PhotoDelete(val photoId: String, val owner: String, val marks: Int)

/**
 * Adds a photo to an item or a place (R41): from the platform's picker (the phone's gallery, a file on Windows) or from
 * a camera shot, always through the platform's shrink, so every photo is stored alike. A new photo lowers its owner's
 * outdated flag (Photos.add, R31). [replacing] names a photo that goes once the new one is stored: a place's one
 * photo, or the photo shown in the full view (camera.md decision 5).
 */
class PhotoIntake(private val photos: Photos, private val files: PlatformFiles) {

    /** [onPicked] once one is picked, before it is shrunk and stored, which takes a moment. */
    suspend fun fromPicker(itemId: String?, placeId: String?, replacing: String? = null, onPicked: () -> Unit = {}): PhotoAdded {
        val picked = guard { files.pickPhoto() } ?: return PhotoAdded.Failed
        val file = picked.value ?: return PhotoAdded.NothingPicked
        onPicked()
        return add(itemId, placeId, file.source, replacing)
    }

    suspend fun add(itemId: String?, placeId: String?, raw: ByteSource, replacing: String? = null): PhotoAdded {
        val jpeg = try {
            files.shrinkPhoto(raw)
        } catch (e: CancellationException) {
            throw e
        } catch (e: IllegalArgumentException) {
            return PhotoAdded.NotAPicture
        } catch (e: Exception) {
            return PhotoAdded.Failed
        }
        guard { photos.add(itemId, placeId, bytesSource(jpeg)) } ?: return PhotoAdded.Failed
        // The old photo goes only once the new one is in; a removal that fails leaves both, never neither.
        if (replacing != null) guard { photos.remove(replacing) }
        return PhotoAdded.Added
    }

    /** [block]'s result in a box, or null when it threw (a cancellation is passed on). */
    private suspend fun <T> guard(block: suspend () -> T): Box<T>? = try {
        Box(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    }

    private class Box<T>(val value: T)
}
