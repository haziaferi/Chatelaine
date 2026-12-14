package com.hazia.chatelaine.ui.photo

import com.hazia.chatelaine.data.io.ByteSource
import com.hazia.chatelaine.data.io.bytesInput
import com.hazia.chatelaine.data.io.readAll
import com.hazia.chatelaine.ui.PickedFile
import com.hazia.chatelaine.ui.settings.FakeFiles
import com.hazia.chatelaine.ui.withApp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** A photo from the picker or a camera shot reaches an item or a place through the platform's shrink (R41, R31). */
class PhotoIntakeTest {

    private fun source(bytes: ByteArray) = ByteSource { bytesInput(bytes) }


    private open class FakePhotoFiles : com.hazia.chatelaine.ui.PlatformFiles by FakeFiles() {
        var next: ByteArray? = null
        val shrunk = mutableListOf<ByteArray>()
        override suspend fun pickPhoto(): PickedFile? = next?.let { b -> PickedFile("in.jpg", ByteSource { bytesInput(b) }) }
        override suspend fun shrinkPhoto(source: ByteSource): ByteArray {
            val raw = source.open().readAll()
            require(!String(raw).startsWith("text")) { "not a picture" }
            shrunk += raw
            return "small:".toByteArray() + raw
        }
    }

    @Test
    fun pickedPhotoIsShrunkAndStoredOnTheItem() = withApp { app, _ ->
        val files = FakePhotoFiles().apply { next = ByteArray(4000) { it.toByte() } }
        val lamp = app.inventory.addItem("Lamp")
        val result = PhotoIntake(app.photos, files).fromPicker(lamp, null)

        assertEquals(PhotoAdded.Added, result)
        val stored = app.photos.of(lamp).single()
        val bytes = app.photos.read(stored.hash)!!
        assertTrue(String(bytes, 0, 6) == "small:", "stored the shrunk file")
        assertEquals(1, files.shrunk.size)
    }

    @Test
    fun nothingPickedChangesNothing() = withApp { app, _ ->
        val files = FakePhotoFiles()
        val lamp = app.inventory.addItem("Lamp")
        assertEquals(PhotoAdded.NothingPicked, PhotoIntake(app.photos, files).fromPicker(lamp, null))
        assertTrue(app.photos.of(lamp).isEmpty())
    }

    @Test
    fun notAPictureIsRefused() = withApp { app, _ ->
        val files = FakePhotoFiles().apply { next = "text, not a picture".toByteArray() }
        val lamp = app.inventory.addItem("Lamp")
        assertEquals(PhotoAdded.NotAPicture, PhotoIntake(app.photos, files).fromPicker(lamp, null))
        assertTrue(app.photos.of(lamp).isEmpty())
    }

    @Test
    fun newPhotoClearsTheFlag() = withApp { app, _ ->
        val files = FakePhotoFiles().apply { next = ByteArray(3000) { (it * 3).toByte() } }
        val lamp = app.inventory.addItem("Lamp")
        app.photos.add(lamp, null, source(ByteArray(2000) { (it * 7).toByte() }))
        app.inventory.setPhotoOutdated(lamp, true)
        assertTrue(app.inventory.getItem(lamp)!!.photoOutdated)

        PhotoIntake(app.photos, files).fromPicker(lamp, null)

        assertFalse(app.inventory.getItem(lamp)!!.photoOutdated)
        assertEquals(2, app.photos.of(lamp).size, "an item's new photo is added beside the others")
    }

    @Test
    fun replacingAPlacePhotoKeepsOne() = withApp { app, _ ->
        val files = FakePhotoFiles().apply { next = ByteArray(3000) { (it * 5).toByte() } }
        val cabinet = app.inventory.addPlace("Cabinet")
        app.photos.add(null, cabinet, source(ByteArray(2000) { (it * 7).toByte() }))
        val old = app.photos.of(cabinet).single()

        assertEquals(PhotoAdded.Added, PhotoIntake(app.photos, files).fromPicker(null, cabinet, replacing = old.id))

        val now = app.photos.of(cabinet).single()
        assertTrue(now.id != old.id)
    }

    @Test
    fun cameraShotGoesThroughTheSameShrink() = withApp { app, _ ->
        val files = FakePhotoFiles()
        val cabinet = app.inventory.addPlace("Cabinet")
        assertEquals(PhotoAdded.Added, PhotoIntake(app.photos, files).add(null, cabinet, source(ByteArray(1000) { 1 })))
        assertEquals(1, files.shrunk.size)
        assertEquals(1, app.photos.of(cabinet).size)
    }
}
