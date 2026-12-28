package com.hazia.chatelaine.ui.photo

import com.hazia.chatelaine.data.app.LocalAppData
import com.hazia.chatelaine.data.io.ByteSource
import com.hazia.chatelaine.data.io.bytesInput
import com.hazia.chatelaine.ui.AppSession
import com.hazia.chatelaine.ui.await
import com.hazia.chatelaine.ui.nav.Route
import com.hazia.chatelaine.ui.place.FrameBox
import com.hazia.chatelaine.data.app.FileSettingsStore
import com.hazia.chatelaine.ui.testDir
import com.hazia.chatelaine.ui.withApp
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout

/** The question about places' photos (R31) where two screens have a part in it. */
class PhotoAskSessionTest {

    private fun session(app: LocalAppData, scope: CoroutineScope, undoMillis: Long = 10_000) =
        AppSession(app, FileSettingsStore(File(testDir(), "settings.json")), scope, deviceTag = "en-GB", undoMillis = { undoMillis })

    private suspend fun LocalAppData.photo(placeId: String, seed: Int) =
        photos.add(null, placeId, bytes(seed))

    private suspend fun LocalAppData.itemPhoto(itemId: String, seed: Int) = photos.add(itemId, null, bytes(seed))

    private fun bytes(seed: Int) = ByteSource { bytesInput(ByteArray(3000) { (it * seed).toByte() }) }

    /** Another screen and back: a new visit. */
    private suspend fun AppSession.leaveAndReturn(meanwhile: suspend () -> Unit = {}) {
        nav.open(Route.Settings)
        delay(100)
        meanwhile()
        nav.back()
        delay(200)
    }

    /**
     * camera.md decision 9: a mark that takes an item from another place raises the question about that place's photo on
     * the page marking goes back to, not about the photo just marked on; an undone one raises none.
     */
    @Test
    fun aMarkAsksAboutThePlaceTheItemLeft() = withApp { app, scope ->
        val inv = app.inventory
        val cabinet = inv.addPlace("Cabinet")
        val hall = inv.addPlace("Hall")
        val attic = inv.addPlace("Attic")
        listOf(cabinet, hall, attic).forEachIndexed { i, id -> app.photo(id, 3 + i) }
        val drain = inv.addItem("Drain cleaner", hall)
        val lamp = inv.addItem("Lamp", attic)
        val session = session(app, scope)
        val page = session.placePage(cabinet)
        page.state.await { it.photo != null }
        val marking = session.regions(cabinet)
        marking.state.await { !it.loading }
        for ((item, name) in listOf(drain to "Drain cleaner", lamp to "Lamp")) {
            marking.drawFrame(FrameBox(0.1, 0.1, 0.3, 0.3))
            marking.setFind(name)
            marking.pick(item)
            assertTrue(marking.confirm())
        }
        assertTrue(marking.undo()) // the lamp goes back to the attic
        assertNull(page.state.value.askPlaces)

        session.closeRegions(marking)
        assertEquals(listOf("Hall"), page.state.await { it.askPlaces != null }.askPlaces?.names)
        assertEquals(false, page.state.value.askPhoto)
    }

    /** R31: the visit to Search ends as another screen opens, and the next one may ask about the same photo. */
    @Test
    fun leavingSearchEndsItsVisit() = withApp { app, scope ->
        val inv = app.inventory
        val shelf = inv.addPlace("Shelf")
        app.photo(shelf, 3)
        val session = session(app, scope, undoMillis = 100)
        val selection = session.search.selection
        suspend fun move(name: String) {
            selection.toggle(inv.addItem(name))
            selection.moveTo(shelf)
            selection.state.await { it.lastMove == null }
        }
        move("Pins")
        selection.state.await { it.photoAsk != null }
        selection.closePhotoQuestion()
        selection.state.await { it.photoAsk == null }
        move("Needles")
        delay(300)
        assertNull(selection.state.value.photoAsk)

        session.nav.open(Route.Settings)
        delay(100)
        session.nav.back()
        delay(100)
        move("Thread")
        selection.state.await { it.photoAsk != null }

        // Still open as Search was left, and closed in the next visit: that visit has had it.
        session.nav.open(Route.Settings)
        delay(100)
        session.nav.back()
        delay(100)
        selection.closePhotoQuestion()
        selection.state.await { it.photoAsk == null }
        move("Buttons")
        delay(300)
        assertNull(selection.state.value.photoAsk)
    }

    /** R31 on Windows: the items open in Search's pane are in the same visit, so a photo is asked about in one of the two. */
    @Test
    fun searchAndItsPaneAskOnceBetweenThem() = withApp { app, scope ->
        val inv = app.inventory
        val shelf = inv.addPlace("Shelf")
        val attic = inv.addPlace("Attic") // no photo
        app.photo(shelf, 3)
        val (pins, needles, thread) = listOf("Pins", "Needles", "Thread").map { inv.addItem(it, shelf) }
        val session = session(app, scope, undoMillis = 100)
        val selection = session.search.selection
        selection.toggle(pins)
        selection.moveTo(attic)
        selection.state.await { it.photoAsk != null }

        // Still open at Search's foot: the pane does not say it too.
        val pane = session.itemPage(needles)
        pane.state.await { it.item?.placeId == shelf }
        assertTrue(pane.moveTo(attic))
        assertNull(pane.state.value.askPlaces)
        selection.closePhotoQuestion()
        selection.state.await { it.photoAsk == null }
        val next = session.itemPage(thread)
        next.state.await { it.item?.placeId == shelf }
        assertTrue(next.moveTo(attic))
        assertNull(next.state.value.askPlaces)
    }

    /** search.md S3: the question comes once Undo is over; a photo taken meanwhile shows the move already. */
    @Test
    fun aPhotoTakenWhileUndoShowsIsNotAskedAbout() = withApp { app, scope ->
        val inv = app.inventory
        val shelf = inv.addPlace("Shelf")
        val closet = inv.addPlace("Closet")
        app.photo(shelf, 3)
        app.photo(closet, 5)
        val pins = inv.addItem("Pins", shelf)
        val session = session(app, scope, undoMillis = 1_500)
        val selection = session.search.selection
        selection.toggle(pins)
        selection.moveTo(closet)
        session.nav.open(Route.Settings)
        app.photo(closet, 7)
        delay(100)
        session.nav.back()
        assertEquals(listOf("Shelf"), selection.state.await { it.photoAsk != null }.photoAsk?.names)
    }

    /** R31 on Windows: an item left open in the pane is in Search's new visit, for its own photo and the places'. */
    @Test
    fun anItemLeftInThePaneIsInTheNewVisit() = withApp { app, scope ->
        val inv = app.inventory
        val shelf = inv.addPlace("Shelf")
        val attic = inv.addPlace("Attic") // no photo
        val pins = inv.addItem("Pins", shelf)
        app.itemPhoto(pins, 3)
        val session = session(app, scope)
        val pane = session.itemPage(pins)
        pane.state.await { it.photos.size == 1 }
        assertTrue(pane.setQuantity(2, approx = false))
        assertTrue(pane.state.value.askPhoto)
        pane.closePhotoQuestion()
        assertTrue(pane.setQuantity(3, approx = false))
        assertFalse(pane.state.value.askPhoto)

        session.leaveAndReturn { app.photo(shelf, 5) }
        assertTrue(pane.setQuantity(4, approx = false))
        assertTrue(pane.state.value.askPhoto)
        pane.closePhotoQuestion()
        assertTrue(pane.moveTo(attic))
        assertEquals(listOf("Shelf"), pane.state.value.askPlaces?.names)
    }

    /** R31 on Windows: an item opened again in the pane, Search never left, is still in the same visit. */
    @Test
    fun anItemReopenedInThePaneIsInTheSameVisit() = withApp { app, scope ->
        val inv = app.inventory
        val pins = inv.addItem("Pins")
        val lamp = inv.addItem("Lamp")
        val other = inv.addItem("Thread")
        app.itemPhoto(pins, 3)
        val session = session(app, scope)
        suspend fun open(id: String) = session.itemPage(id).also { m -> m.state.await { !it.loading } }
        val first = open(pins)
        first.state.await { it.photos.size == 1 }
        assertTrue(first.setQuantity(2, approx = false))
        assertTrue(first.state.value.askPhoto)
        first.closePhotoQuestion()
        open(lamp)
        app.itemPhoto(lamp, 5) // new in this visit
        open(other)
        delay(200)
        for (id in listOf(pins, lamp)) {
            val again = open(id)
            again.state.await { it.photos.size == 1 }
            assertTrue(again.setQuantity(7, approx = false))
            assertFalse(again.state.value.askPhoto)
        }
    }

    /** P14: a count saved as the page is left asks nothing, and is not taken for asked: the next one may ask. */
    @Test
    fun aCountSavedByLeavingDoesNotUseUpTheQuestion() = withApp { app, scope ->
        val inv = app.inventory
        val pins = inv.addItem("Pins")
        val other = inv.addItem("Thread")
        app.itemPhoto(pins, 3)
        val session = session(app, scope)
        val first = session.itemPage(pins)
        first.state.await { it.photos.size == 1 }
        first.editCount("4")
        session.itemPage(other)
        withTimeout(5_000) { while (inv.getItem(pins)?.count != 4L) delay(20) }
        delay(200)
        assertFalse(first.state.value.askPhoto)
        val again = session.itemPage(pins)
        again.state.await { it.photos.size == 1 }
        assertTrue(again.setQuantity(5, approx = false))
        assertTrue(again.state.value.askPhoto)
    }

    /** R31: the question about the places waits behind the item's own; closed with the page unseen, it was not asked. */
    @Test
    fun aQuestionNeverSeenIsNotTakenForAsked() = withApp { app, scope ->
        val inv = app.inventory
        val shelf = inv.addPlace("Shelf")
        val attic = inv.addPlace("Attic") // no photo
        app.photo(shelf, 3)
        val pins = inv.addItem("Pins", shelf)
        val lamp = inv.addItem("Lamp", shelf)
        val thread = inv.addItem("Thread", shelf)
        app.itemPhoto(pins, 5)
        val session = session(app, scope)
        val first = session.itemPage(pins)
        first.state.await { it.photos.size == 1 }
        assertTrue(first.setQuantity(2, approx = false))
        assertTrue(first.moveTo(attic))
        assertTrue(first.state.value.askPhoto && first.state.value.askPlaces != null)

        val second = session.itemPage(lamp)
        second.state.await { it.item?.placeId == shelf }
        delay(200)
        assertTrue(second.moveTo(attic))
        assertEquals(listOf("Shelf"), second.state.value.askPlaces?.names)
        delay(200) // on screen
        val third = session.itemPage(thread)
        third.state.await { it.item?.placeId == shelf }
        delay(200)
        assertTrue(third.moveTo(attic))
        assertNull(third.state.value.askPlaces)
    }

    /** R31 on Windows: Places' pane is one visit too, until another screen opens. */
    @Test
    fun aPlaceReopenedInPlacesIsInTheSameVisit() = withApp { app, scope ->
        val inv = app.inventory
        val shelf = inv.addPlace("Shelf")
        val attic = inv.addPlace("Attic")
        app.photo(shelf, 3)
        val session = session(app, scope)
        session.nav.open(Route.Places)
        delay(200)
        suspend fun add(id: String, name: String): Boolean {
            val page = session.placePage(id)
            page.state.await { it.photo != null }
            page.addItemHere(name)
            return page.state.value.askPhoto.also { page.closePhotoQuestion() }
        }
        assertTrue(add(shelf, "Pins"))
        session.placePage(attic).state.await { !it.loading }
        app.photo(attic, 5)
        assertFalse(add(shelf, "Needles"))
        assertFalse(add(attic, "Lamp"), "a photo new in this visit")

        session.leaveAndReturn()
        assertTrue(add(shelf, "Thread"))
        assertTrue(add(attic, "Rug"))
    }
}
