package com.hazia.chatelaine.ui.place

import com.hazia.chatelaine.data.app.LocalAppData
import com.hazia.chatelaine.data.io.ByteSource
import com.hazia.chatelaine.data.io.bytesInput
import com.hazia.chatelaine.ui.GatedApp
import com.hazia.chatelaine.ui.await
import com.hazia.chatelaine.ui.nav.Route
import com.hazia.chatelaine.ui.withApp
import kotlinx.coroutines.CoroutineScope
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.async
import kotlinx.coroutines.delay

/** The marking screen's model (docs/design/camera.md decisions 8–10, R41, R29) over a real database. */
class RegionsModelTest {

    private class Cabinet(val place: String, val photo: String, val bleach: String, val gloves: String)

    /** "Cabinet under the sink" with a photo, Bleach and Rubber gloves in it. */
    private suspend fun cabinet(app: LocalAppData): Cabinet {
        val inv = app.inventory
        val place = inv.addPlace("Cabinet under the sink")
        val bleach = inv.addItem("Bleach", place)
        val gloves = inv.addItem("Rubber gloves", place)
        val photo = app.photos.add(null, place, ByteSource { bytesInput(ByteArray(3000) { (it * 7).toByte() }) })
        return Cabinet(place, photo, bleach, gloves)
    }

    private suspend fun model(app: LocalAppData, scope: CoroutineScope, place: String, undoMillis: Long = 10_000) =
        RegionsModel(app, place, scope, { undoMillis }).also { m -> m.state.await { !it.loading } }

    /** R41: a frame drawn and an item picked saves a region; a tap inside it finds the item (itemAt). */
    @Test
    fun aFrameDrawnAndAnItemPickedSavesARegion() = withApp { app, scope ->
        val c = cabinet(app)
        val m = model(app, scope, c.place)

        m.drawFrame(FrameBox(0.1, 0.2, 0.3, 0.4))
        assertTrue(m.state.value.picking)
        m.pick(c.bleach)
        assertTrue(m.confirm())

        val region = app.inventory.regions(c.photo).single()
        assertEquals(listOf(0.1, 0.2), listOf(region.x, region.y).map { Math.round(it * 1000) / 1000.0 })
        assertEquals(c.bleach, app.inventory.itemAt(c.photo, 0.2, 0.3))
        val s = m.state.await { it.marks.size == 1 }
        assertFalse(s.picking)
        assertEquals("Bleach", s.marks.single().name)
        assertEquals(listOf("Rubber gloves"), s.unmarked)
        assertNull(s.undo, "an item of this place marks with no undo bar")
        m.close()
    }

    /** Decision 8: a frame is held inside the photo; one smaller than the least size was a tap, and opens nothing. */
    @Test
    fun framesAreClampedAndATapIsNoFrame() = withApp { app, scope ->
        val c = cabinet(app)
        val m = model(app, scope, c.place)

        m.startFrame(0.9, 0.8)
        m.dragFrame(1.4, 1.3)
        m.endFrame()
        val box = assertNotNull(m.state.value.pending)
        assertEquals(0.9, box.x, 1e-9)
        assertEquals(0.1, box.w, 1e-9)
        assertEquals(0.2, box.h, 1e-9)
        assertTrue(m.dropFrame())
        assertFalse(m.dropFrame())

        m.startFrame(0.5, 0.5)
        m.dragFrame(0.51, 0.6)
        m.endFrame()
        assertFalse(m.state.value.picking)
        m.close()
    }

    /** Decision 9: In this place lists unmarked items first; a marked one counts its marks. */
    @Test
    fun unmarkedItemsComeFirst() = withApp { app, scope ->
        val c = cabinet(app)
        val sponges = app.inventory.addItem("Sponges", c.place)
        app.inventory.addRegion(c.photo, 0.1, 0.1, 0.1, 0.1, c.bleach)
        app.inventory.addRegion(c.photo, 0.3, 0.1, 0.1, 0.1, c.bleach)
        app.inventory.addRegion(c.photo, 0.5, 0.1, 0.1, 0.1, sponges)
        val m = model(app, scope, c.place)
        m.state.await { it.marks.size == 3 }

        m.drawFrame(FrameBox(0.6, 0.6, 0.2, 0.2))
        val rows = m.state.value.inPlace
        assertEquals(listOf("Rubber gloves", "Bleach", "Sponges"), rows.map { it.item.name })
        assertEquals(listOf(0, 2, 1), rows.map { it.marks })
        assertEquals(listOf("Rubber gloves"), m.state.value.unmarked)
        m.close()
    }

    /** Decision 8: ✕ removes the mark with an undo bar; Undo marks the same area again. */
    @Test
    fun removeWithUndo() = withApp { app, scope ->
        val c = cabinet(app)
        app.inventory.addRegion(c.photo, 0.1, 0.2, 0.3, 0.4, c.bleach)
        val m = model(app, scope, c.place)
        val mark = m.state.await { it.marks.size == 1 }.marks.single()
        m.select(mark.regionId)

        assertTrue(m.remove(mark.regionId))
        assertTrue(app.inventory.regions(c.photo).isEmpty())
        val undo = assertIs<RegionUndo.Removed>(m.state.value.undo)
        assertEquals("Bleach", undo.name)
        assertNull(m.state.value.selected)

        assertTrue(m.undo())
        val back = app.inventory.regions(c.photo).single()
        assertEquals(listOf(0.1, 0.2, 0.3, 0.4), listOf(back.x, back.y, back.w, back.h))
        assertEquals(c.bleach, back.itemId)
        assertNull(m.state.value.undo)
        m.close()
    }

    /** The undo bar goes after its time. */
    @Test
    fun theUndoBarTimesOut() = withApp { app, scope ->
        val c = cabinet(app)
        app.inventory.addRegion(c.photo, 0.1, 0.2, 0.3, 0.4, c.bleach)
        val m = model(app, scope, c.place, undoMillis = 50)
        val mark = m.state.await { it.marks.size == 1 }.marks.single()
        m.remove(mark.regionId)
        m.state.await { it.undo == null }
        assertTrue(app.inventory.regions(c.photo).isEmpty())
        m.close()
    }

    /** Decision 9: marking an item from another place moves it here, with Undo, which moves it back. */
    @Test
    fun markingAnItemFromElsewhereMovesItWithUndo() = withApp { app, scope ->
        val c = cabinet(app)
        val hall = app.inventory.addPlace("Hall")
        val drain = app.inventory.addItem("Drain cleaner", hall)
        val m = model(app, scope, c.place)

        m.drawFrame(FrameBox(0.5, 0.5, 0.2, 0.2))
        assertTrue(m.state.value.others.isEmpty(), "other places show once a name is typed")
        m.setFind("drain")
        assertEquals(listOf("Drain cleaner"), m.state.value.others.map { it.item.name })
        assertEquals("drain", m.state.value.newName, "no item is called that")
        m.setFind("drain cleaner")
        assertNull(m.state.value.newName, "an item has that name")
        m.pick(drain)
        assertTrue(m.confirm())

        assertEquals(c.place, app.inventory.getItem(drain)?.placeId)
        assertEquals(drain, app.inventory.itemAt(c.photo, 0.6, 0.6))
        val undo = assertIs<RegionUndo.Moved>(m.state.value.undo)
        assertEquals("Drain cleaner", undo.name)
        assertEquals(setOf(hall), m.takenFrom(), "whose photo may be out of date (R31)")

        assertTrue(m.undo())
        assertEquals(emptySet(), m.takenFrom())
        assertEquals(hall, app.inventory.getItem(drain)?.placeId)
        assertNull(app.inventory.itemAt(c.photo, 0.6, 0.6))
        m.close()
    }

    /** R29's third path: a name no item has, Make and mark it: the item is saved in this place with its region. */
    @Test
    fun makeAndMarkItSavesTheItemHere() = withApp { app, scope ->
        val c = cabinet(app)
        val m = model(app, scope, c.place)

        m.drawFrame(FrameBox(0.5, 0.5, 0.2, 0.2))
        m.setFind("  Drain cleaner ")
        assertEquals("Drain cleaner", m.state.value.newName)
        m.pickNew()
        assertEquals(RegionPick.New, m.state.value.picked)
        assertTrue(m.confirm())

        val item = app.inventory.items().single { it.name == "Drain cleaner" }
        assertEquals(c.place, item.placeId)
        assertEquals(item.id, app.inventory.itemAt(c.photo, 0.6, 0.6))
        val s = m.state.await { it.marks.any { mark -> mark.name == "Drain cleaner" } }
        assertFalse(s.picking)
        assertNull(s.undo)
        m.close()
    }

    /** Decision 9: with no item matching what is typed, the new item is picked by itself, and dropped once one matches. */
    @Test
    fun theNewItemIsPickedByItselfWhileNothingMatches() = withApp { app, scope ->
        val c = cabinet(app)
        val m = model(app, scope, c.place)
        m.drawFrame(FrameBox(0.5, 0.5, 0.2, 0.2))
        assertNull(m.state.value.picked, "nothing typed")

        m.setFind("Drain")
        assertEquals(RegionPick.New, m.state.value.picked)
        m.setFind("Ble")
        assertEquals("Ble", m.state.value.newName)
        assertNull(m.state.value.picked, "Bleach matches")
        m.setFind("Blex")
        assertEquals(RegionPick.New, m.state.value.picked)
        m.setFind(" ")
        assertNull(m.state.value.picked)

        // An item that comes meanwhile, as from the other device.
        m.setFind("Drain")
        app.inventory.addItem("Drain cleaner", app.inventory.addPlace("Hall"))
        assertNull(m.state.await { it.others.isNotEmpty() }.picked)

        // The next frame starts with nothing picked.
        m.setFind("Blex")
        assertTrue(m.dropFrame())
        m.drawFrame(FrameBox(0.1, 0.1, 0.2, 0.2))
        assertNull(m.state.value.picked)
        m.close()
    }

    /** Decision 9: what was picked by hand stays picked while it can be, whatever is typed after it. */
    @Test
    fun aPickMadeByHandIsKept() = withApp { app, scope ->
        val c = cabinet(app)
        val m = model(app, scope, c.place)
        m.drawFrame(FrameBox(0.5, 0.5, 0.2, 0.2))

        m.setFind("Ble")
        m.pickNew()
        m.setFind("Bl")
        assertEquals(RegionPick.New, m.state.value.picked, "though Bleach matches")
        m.setFind("Blex")
        m.setFind("Blea")
        assertEquals(RegionPick.New, m.state.value.picked, "still by hand")

        m.pick(c.bleach)
        m.setFind("Bleac")
        assertEquals(RegionPick.Existing(c.bleach), m.state.value.picked)
        m.setFind("Bleacx")
        assertEquals(RegionPick.New, m.state.value.picked, "Bleach is no longer listed")
        m.setFind("Bleac")
        assertNull(m.state.value.picked, "that one was not picked by hand")

        // Tapped while it was picked already: now it is a pick by hand.
        m.setFind("Blex")
        m.pickNew()
        m.setFind("Ble")
        assertEquals(RegionPick.New, m.state.value.picked)
        m.setFind("bleach")
        assertNull(m.state.value.picked, "an item has that name")
        m.close()
    }

    /** Decision 8: a tap selects the smallest mark under it (as itemAt), elsewhere it drops the selection. */
    @Test
    fun aTapSelectsTheSmallestMark() = withApp { app, scope ->
        val c = cabinet(app)
        app.inventory.addRegion(c.photo, 0.0, 0.0, 0.8, 0.8, c.gloves)
        app.inventory.addRegion(c.photo, 0.2, 0.2, 0.1, 0.1, c.bleach)
        val m = model(app, scope, c.place)
        m.state.await { it.marks.size == 2 }

        m.tapAt(0.25, 0.25)
        assertEquals("Bleach", m.state.value.selectedMark?.name)
        m.tapAt(0.5, 0.5)
        assertEquals("Rubber gloves", m.state.value.selectedMark?.name)
        m.tapAt(0.9, 0.9)
        assertNull(m.state.value.selected)
        m.close()
    }

    /** The photo gone (deleted elsewhere), the screen leaves. */
    @Test
    fun aPhotoGoneEndsTheScreen() = withApp { app, scope ->
        val c = cabinet(app)
        val m = model(app, scope, c.place)
        app.photos.remove(c.photo)
        m.state.await { it.gone }
        m.close()
    }

    /** camera.md "For the build": replacing a place's photo that has marks asks first; with none it goes straight on. */
    @Test
    fun replacingAPhotoWithMarksAsksFirst() = withApp { app, scope ->
        val c = cabinet(app)
        val page = PlaceModel(app, c.place, scope)
        page.state.await { it.photo != null }

        val opened = mutableListOf<Route.Camera>()
        val openCamera: (Route.Camera) -> Unit = { opened += it }
        val camera = Route.Camera(null, c.place, replacing = c.photo)

        page.newPhoto(openCamera)
        assertNull(page.state.value.replacing)
        assertEquals(listOf(camera), opened)
        opened.clear()

        app.inventory.addRegion(c.photo, 0.1, 0.1, 0.2, 0.2, c.bleach)
        app.inventory.addRegion(c.photo, 0.5, 0.1, 0.2, 0.2, c.gloves)
        page.state.await { it.marks.size == 2 }
        page.openPhoto()
        page.newPhoto(openCamera)
        assertEquals(PhotoReplace(2), page.state.value.replacing)
        page.keepPhoto()
        assertNull(page.state.value.replacing)
        page.confirmReplace(openCamera)
        assertEquals(emptyList(), opened, "nothing was asked any more")

        page.newPhoto(openCamera)
        page.confirmReplace(openCamera)
        assertNull(page.state.value.replacing)
        assertEquals(listOf(camera), opened)
        assertFalse(page.state.value.viewingPhoto, "back from the camera is the page")
        page.close()
    }

    /** Decision 6: the Place page knows its photo's marks, and a tap inside one finds its item. */
    @Test
    fun thePlacePageFindsTheItemOfAMark() = withApp { app, scope ->
        val c = cabinet(app)
        app.inventory.addRegion(c.photo, 0.1, 0.2, 0.3, 0.4, c.bleach)
        val page = PlaceModel(app, c.place, scope)
        val s = page.state.await { it.marks.size == 1 }
        assertEquals("Bleach", s.marks.single().name)
        assertEquals(c.bleach, page.itemAt(0.2, 0.3))
        assertNull(page.itemAt(0.9, 0.9))
        page.close()
    }

    /** Decision 6: a 4:3 photo on the 16:9 page shows its middle: the top and bottom eighths are cut. */
    @Test
    fun theCropKeepsThePhotosMiddle() {
        val w = cropWindow(4f / 3f, 16f / 9f)
        assertEquals(0.0, w.x, 1e-6)
        assertEquals(1.0, w.w, 1e-6)
        assertEquals(0.125, w.y, 1e-6)
        assertEquals(0.75, w.h, 1e-6)
        val wide = cropWindow(2f, 16f / 9f)
        assertEquals(1.0, wide.h, 1e-6)
        assertEquals((1 - 8.0 / 9.0) / 2, wide.x, 1e-6)
    }

    /** R30: Undo of a mark that moved a taken-out item here takes it out again, in its old place. */
    @Test
    fun undoOfAMarkPutsBackTakenOut() = withApp { app, scope ->
        val c = cabinet(app)
        val garage = app.inventory.addPlace("Garage")
        val drill = app.inventory.addItem("Drill", garage)
        app.inventory.setAway(drill, true)
        val m = model(app, scope, c.place)
        m.drawFrame(FrameBox(0.1, 0.1, 0.2, 0.2))
        m.setFind("Drill")
        m.pick(drill)
        assertTrue(m.confirm())
        assertTrue(m.undo())
        assertEquals(garage, app.inventory.getItem(drill)?.placeId)
        assertEquals(true, app.inventory.getItem(drill)?.away)
        m.close()
    }

    /** Two quick taps on Make and mark it make one item with one mark. */
    @Test
    fun aSecondConfirmDoesNothing() = withApp { app, scope ->
        val c = cabinet(app)
        val gated = GatedApp(app)
        val m = RegionsModel(gated, c.place, scope).also { m -> m.state.await { !it.loading } }
        m.drawFrame(FrameBox(0.1, 0.1, 0.2, 0.2))
        m.setFind("Drain cleaner")
        m.pickNew()
        val gate = GatedApp.Gate(fail = false)
        gated.gate = gate
        val first = scope.async { m.confirm() }
        gate.awaitEntered()
        val second = scope.async { m.confirm() }
        while (!second.isCompleted && gate.entries.get() < 2) delay(5)
        gated.gate = null
        gate.open.countDown()
        assertEquals(listOf(true, false), listOf(first.await(), second.await()))
        assertEquals(1, app.inventory.items().count { it.name == "Drain cleaner" })
        assertEquals(1, app.inventory.regions(c.photo).size)
        m.close()
    }

    /** The item finder ignores accents, as Search does, and drops a pick that what is typed has taken off the list. */
    @Test
    fun findingIgnoresAccentsAndDropsAHiddenPick() = withApp { app, scope ->
        val c = cabinet(app)
        val machine = app.inventory.addItem("Caffè in grani", app.inventory.addPlace("Hall"))
        val m = model(app, scope, c.place)
        m.drawFrame(FrameBox(0.5, 0.5, 0.2, 0.2))
        m.setFind("caffe")
        assertEquals(listOf(machine), m.state.value.others.map { it.item.id })
        m.pick(machine)
        m.setFind("bleach")
        assertNull(m.state.value.picked)
        assertFalse(m.confirm())
        m.close()
    }
}
