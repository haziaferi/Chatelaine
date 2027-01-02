package com.hazia.chatelaine.ui.places

import com.hazia.chatelaine.ui.GatedApp
import com.hazia.chatelaine.ui.HookedApp
import com.hazia.chatelaine.ui.await
import com.hazia.chatelaine.ui.components.Unsaved
import com.hazia.chatelaine.ui.i18n.EnStrings
import com.hazia.chatelaine.ui.i18n.ItStrings
import com.hazia.chatelaine.ui.withApp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.async
import kotlinx.coroutines.delay

/** The Places screen's model (docs/design/places.md) over a real database. */
class PlacesModelTest {

    /** Decision 2: sites, then the top-level places outside a site, by name; a place inside one is not listed. */
    @Test
    fun sitesThenPlaces() = withApp { app, scope ->
        val inv = app.inventory
        val home = inv.addPlace("Home", isSite = true)
        inv.addPlace("Allotment", isSite = true)
        inv.addPlace("Kitchen", home)
        inv.addPlace("storage unit")
        inv.addPlace("Car")
        val m = PlacesModel(app, scope).also { it.reads.shown() }
        val s = m.state.await { !it.loading && it.places.size == 2 }
        assertEquals(listOf("Allotment", "Home"), s.sites.map { it.place.name })
        assertEquals(listOf("Car", "storage unit"), s.places.map { it.place.name })
        assertFalse(s.empty)
    }

    /** Decision 3: the count runs through the whole tree; a part at zero is left out; "Empty" for none. */
    @Test
    fun countsRunThroughTheTree() = withApp { app, scope ->
        val inv = app.inventory
        val home = inv.addPlace("Home", isSite = true)
        val kitchen = inv.addPlace("Kitchen", home)
        val drawer = inv.addPlace("Drawer", kitchen)
        repeat(3) { inv.placeItem(inv.addItem("spoon $it"), drawer) }
        inv.placeItem(inv.addItem("kettle"), kitchen)
        inv.addPlace("Shed")
        val m = PlacesModel(app, scope).also { it.reads.shown() }
        val s = m.state.await { !it.loading && it.places.isNotEmpty() && it.sites.isNotEmpty() }
        val c = s.sites.single().count
        assertEquals(4, c.items)
        assertEquals(2, c.places)
        assertEquals("4 items · 2 places", EnStrings.placeCount(c.items, c.places))
        assertEquals("Empty", EnStrings.placeCount(0, 0))
        assertEquals("1 item", EnStrings.placeCount(1, 0))
        assertEquals("1 posto", ItStrings.placeCount(0, 1))
        assertEquals("Vuoto", ItStrings.placeCount(0, 0))
    }

    /** Decision 5: no places yet. */
    @Test
    fun emptyWithNoPlaces() = withApp { app, scope ->
        val m = PlacesModel(app, scope).also { it.reads.shown() }
        assertTrue(m.state.await { !it.loading }.empty)
    }

    /** Decision 4: New place adds a top-level place or a site; an empty name does nothing. */
    @Test
    fun newPlaceAddsAPlaceOrASite() = withApp { app, scope ->
        val m = PlacesModel(app, scope).also { it.reads.shown() }
        m.state.await { !it.loading }
        m.openNew()
        m.editDraft("   ")
        assertNull(m.add())
        assertTrue(m.state.value.newOpen)
        m.editDraft(" Garden ")
        m.setDraftSite(true)
        val id = assertNotNull(m.add())
        val place = assertNotNull(app.inventory.getPlace(id))
        assertEquals("Garden", place.name)
        assertTrue(place.isSite)
        assertNull(place.parentId)
        assertFalse(m.state.value.newOpen)
        m.state.await { s -> s.sites.any { it.place.id == id } }

        m.openNew()
        assertFalse(m.state.value.draftSite)
        m.editDraft("Loft")
        val loft = assertNotNull(m.add())
        assertFalse(app.inventory.getPlace(loft)!!.isSite)
    }

    /** Place.md decision 11: the notice shows for its time, only for a delete on another device. */
    @Test
    fun theNoticeShowsForItsTime() = withApp { app, scope ->
        val m = PlacesModel(app, scope, undoMillis = { 200 }).also { it.reads.shown() }
        m.open("x")
        m.placeGone("x", elsewhere = false)
        assertNull(m.state.value.openId)
        assertFalse(m.state.value.deletedElsewhere)
        m.open("y")
        m.placeGone("y", elsewhere = true)
        assertTrue(m.state.value.deletedElsewhere)
        m.state.await { !it.deletedElsewhere }
    }

    /** Two quick taps on Add place make one place; a name being saved is not asked about. */
    @Test
    fun aSecondAddDoesNothing() = withApp { real, scope ->
        val app = GatedApp(real)
        val m = PlacesModel(app, scope).also { it.reads.shown() }
        m.state.await { !it.loading }
        m.openNew()
        m.editDraft("Garage")
        val gate = GatedApp.Gate(fail = false)
        app.gate = gate
        assertEquals(Unsaved.Name("Garage"), m.unsaved)
        val first = scope.async { m.add() }
        gate.awaitEntered()
        val whileSaving = m.unsaved
        val second = scope.async { m.add() }
        while (!second.isCompleted && gate.entries.get() < 2) delay(5)
        app.gate = null
        gate.open.countDown()
        first.await()
        second.await()
        assertNull(whileSaving)
        assertEquals(listOf("Garage"), real.inventory.places().map { it.name })
    }

    /** A change made while the screen is closed reads nothing here; the screen opened, it reads at once. */
    @Test
    fun readsOnlyWhileShown() = withApp { app, scope ->
        val hooked = HookedApp(app)
        val m = PlacesModel(hooked, scope)
        app.inventory.addPlace("Shed")
        delay(300)
        assertEquals(0, hooked.uses.get(), "reads while closed")
        assertEquals(0, hooked.following.value, "tables followed while closed")

        m.reads.shown()
        m.state.await { it.places.size == 1 }
        m.reads.hidden()
        hooked.following.await { it == 0 }
        val read = hooked.uses.get()
        app.inventory.addPlace("Car")
        delay(300)
        assertEquals(read, hooked.uses.get(), "reads once closed again")
        m.reads.shown()
        m.state.await { it.places.size == 2 }
    }

    /** Decision 7: what is typed finds places anywhere by their path, as in the pickers, reading nothing; empty, the list is back. */
    @Test
    fun whatIsTypedFindsPlacesByTheirPath() = withApp { app, scope ->
        val inv = app.inventory
        val home = inv.addPlace("Home", isSite = true)
        val bathroom = inv.addPlace("Bathroom", home)
        val cabinet = inv.addPlace("Càbinet", bathroom)
        inv.placeItem(inv.addItem("soap"), cabinet)
        val shed = inv.addPlace("Shed")
        val hooked = HookedApp(app)
        val m = PlacesModel(hooked, scope).also { it.reads.shown() }
        m.state.await { !it.loading && it.sites.size == 1 && it.places.size == 1 }
        delay(300)
        val read = hooked.uses.get()

        m.setFind("home CAB")
        val found = m.state.value
        assertTrue(found.finding)
        assertEquals(listOf("Home › Bathroom › Càbinet"), found.found.map { it.path })
        assertEquals(1, found.found.single().row.count.items)
        assertEquals(listOf(cabinet), found.listed)
        m.setFind("home")
        assertEquals(listOf(home), m.state.value.listed, "a word must be in the place's own name")
        m.setFind("attic")
        assertTrue(m.state.value.found.isEmpty())
        m.setFind(" ")
        assertFalse(m.state.value.finding)
        assertEquals(listOf(home, shed), m.state.value.listed)
        assertEquals(read, hooked.uses.get(), "reads while typing")

        // One that comes in meanwhile is found as it lands, and one just added empties the field.
        m.setFind("attic")
        val attic = inv.addPlace("Attic", home)
        m.state.await { it.listed == listOf(attic) }
        m.openNew()
        m.editDraft("Garage")
        assertNotNull(m.add())
        assertEquals("", m.state.value.find)
        assertTrue(m.state.value.found.isEmpty())
    }
}
