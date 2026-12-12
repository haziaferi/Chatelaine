package com.hazia.chatelaine.ui.place

import com.hazia.chatelaine.data.FieldType
import com.hazia.chatelaine.data.app.LocalAppData
import com.hazia.chatelaine.data.sync.DirectorySyncFolder
import com.hazia.chatelaine.ui.await
import com.hazia.chatelaine.ui.i18n.EnStrings
import com.hazia.chatelaine.ui.i18n.ItStrings
import com.hazia.chatelaine.ui.places.PlacesModel
import com.hazia.chatelaine.ui.testApp
import com.hazia.chatelaine.ui.testDir
import com.hazia.chatelaine.ui.withApp
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The Place page's model (docs/design/place.md) over a real database. */
class PlaceModelTest {

    /** Decisions 2, 3 and 6: the path above it, the places and items it holds, with their counts and tags. */
    @Test
    fun contentsAndPathLoad() = withApp { app, scope ->
        val inv = app.inventory
        val home = inv.addPlace("Home", isSite = true)
        val bathroom = inv.addPlace("Bathroom", home)
        val cabinet = inv.addPlace("Cabinet under the sink", bathroom)
        val shelf = inv.addPlace("Top shelf", cabinet)
        inv.addPlace("Box", shelf)
        val soap = inv.addItem("soap")
        val sponge = inv.addItem("sponge")
        inv.placeItem(soap, cabinet)
        inv.placeItem(sponge, shelf)
        inv.tag(listOf(soap), inv.addTag("cleaning"))

        val m = PlaceModel(app, cabinet, scope)
        val s = m.state.await { !it.loading }
        assertEquals(listOf("Home", "Bathroom"), s.path.map { it.name })
        assertEquals("Cabinet under the sink", s.draftName)
        assertEquals(listOf("Top shelf"), s.children.map { it.place.name })
        assertEquals(1, s.children.single().count.items)
        assertEquals(1, s.children.single().count.places)
        assertEquals(listOf("soap"), s.items.map { it.item.name })
        assertEquals("cleaning", s.items.single().tags)
        m.close()
    }

    /** Decision 1: the name is edited where it is read, trimmed; a blank one is refused and the stored one comes back. */
    @Test
    fun nameAndNotesSave() = withApp { app, scope ->
        val inv = app.inventory
        val id = inv.addPlace("Hall")
        val m = PlaceModel(app, id, scope)
        m.state.await { !it.loading }
        m.editName("  Hallway ")
        assertTrue(m.commitName())
        assertEquals("Hallway", inv.getPlace(id)?.name)
        m.editName("   ")
        assertFalse(m.commitName())
        val s = m.state.value
        assertTrue(s.nameRefused)
        assertEquals("Hallway", s.draftName)
        m.editNotes("the coats")
        assertTrue(m.commitNotes())
        assertEquals("the coats", inv.getPlace(id)?.notes)
        m.close()
    }

    /** Decision 8, R152: the question names what moves up and where; a part at zero is left out; a site's reads apart. */
    @Test
    fun aDeleteNamesWhatMovesWhere() = withApp { app, scope ->
        val inv = app.inventory
        val home = inv.addPlace("Home", isSite = true)
        val bathroom = inv.addPlace("Bathroom", home)
        val cabinet = inv.addPlace("Cabinet under the sink", bathroom)
        inv.addPlace("Top shelf", cabinet)
        repeat(4) { inv.placeItem(inv.addItem("thing $it"), cabinet) }

        val m = PlaceModel(app, cabinet, scope)
        m.state.await { !it.loading }
        m.requestDelete()
        val p = assertNotNull(m.state.await { it.deleting != null }.deleting)
        assertEquals(PlaceDeletePreview("Cabinet under the sink", 4, 1, "Bathroom"), p)
        assertEquals(
            "Its 4 items and 1 place, with what they hold, move up to Bathroom. Its photo, tags, notes and fields go. " +
                "This can’t be undone.",
            EnStrings.deletePlaceBody(p.items, p.places, p.parent!!),
        )
        m.close()

        val site = PlaceModel(app, home, scope)
        site.state.await { !it.loading }
        site.requestDelete()
        val q = assertNotNull(site.state.await { it.deleting != null }.deleting)
        assertNull(q.parent)
        assertEquals(
            "Its 1 place stays, with no site above it. Its photo, tags, notes and fields go. This can’t be undone.",
            EnStrings.deleteSiteBody(q.items, q.places),
        )
        assertEquals("Its photo, tags, notes and fields go. This can’t be undone.", EnStrings.deletePlaceBody(0, 0, "Home"))
        site.close()
    }

    /** Decision 9, R152: nothing is deleted until the word is typed; then the items move up and the page is gone. */
    @Test
    fun theDeleteWaitsForTheWord() = withApp { app, scope ->
        val inv = app.inventory
        val bathroom = inv.addPlace("Bathroom")
        val cabinet = inv.addPlace("Cabinet", bathroom)
        val soap = inv.addItem("soap")
        inv.placeItem(soap, cabinet)
        var gone: PlacePageState? = null
        val m = PlaceModel(app, cabinet, scope, { EnStrings }) { gone = it }
        m.state.await { !it.loading }
        m.requestDelete()
        assertEquals("DELETE", m.state.await { it.deleting != null }.word)
        assertFalse(m.confirmDelete())
        m.setTyped("DELET")
        assertFalse(m.state.value.deleteReady)
        assertFalse(m.confirmDelete())
        assertNotNull(inv.getPlace(cabinet))
        m.setTyped(" delete ")
        assertTrue(m.state.value.deleteReady)
        assertTrue(m.confirmDelete())
        assertNull(inv.getPlace(cabinet))
        assertEquals(bathroom, inv.getItem(soap)?.placeId)
        assertTrue(m.state.value.gone)
        assertTrue(assertNotNull(gone).deletedHere)
        m.close()
    }

    /** The word follows the app's language: ELIMINA in Italian. */
    @Test
    fun theWordIsItalianInItalian() = withApp { app, scope ->
        val id = app.inventory.addPlace("Cantina")
        val m = PlaceModel(app, id, scope, { ItStrings })
        m.state.await { !it.loading }
        m.requestDelete()
        m.state.await { it.deleting != null }
        m.setTyped("DELETE")
        assertFalse(m.confirmDelete())
        m.setTyped("elimina")
        assertTrue(m.confirmDelete())
        m.close()
    }

    /** A delete whose effect changed since the question was read deletes nothing and asks again with the new numbers. */
    @Test
    fun aStaleQuestionAsksAgain() = withApp { app, scope ->
        val inv = app.inventory
        val id = inv.addPlace("Shed")
        val m = PlaceModel(app, id, scope)
        m.state.await { !it.loading }
        m.requestDelete()
        assertEquals(0, m.state.await { it.deleting != null }.deleting!!.items)
        inv.placeItem(inv.addItem("rake"), id)
        m.setTyped("DELETE")
        assertFalse(m.confirmDelete())
        assertNotNull(inv.getPlace(id))
        val s = m.state.value
        assertEquals(1, s.deleting?.items)
        assertEquals("", s.typed)
        m.close()
    }

    /** Decision 7, R32: the picker greys the place and what it holds; a move into its own tree is refused. */
    @Test
    fun aMoveRefusesItsOwnSubtree() = withApp { app, scope ->
        val inv = app.inventory
        val home = inv.addPlace("Home", isSite = true)
        val bathroom = inv.addPlace("Bathroom", home)
        val cabinet = inv.addPlace("Cabinet", bathroom)
        val shelf = inv.addPlace("Shelf", cabinet)
        val kitchen = inv.addPlace("Kitchen", home)

        val m = PlaceModel(app, cabinet, scope)
        m.state.await { !it.loading }
        m.openMove()
        val rows = m.state.await { it.moveRows.isNotEmpty() }.moveRows.associate { it.place.name to it.kind }
        assertEquals(MoveKind.Self, rows["Cabinet"])
        assertEquals(MoveKind.Inside, rows["Shelf"])
        assertEquals(MoveKind.Now, rows["Bathroom"])
        assertEquals(MoveKind.Target, rows["Kitchen"])
        assertEquals(MoveKind.Target, m.state.value.moveTop)

        assertFalse(m.moveTo(shelf))
        assertEquals(bathroom, inv.getPlace(cabinet)?.parentId)
        assertFalse(m.state.value.failed)

        assertTrue(m.moveTo(kitchen))
        assertEquals(kitchen, inv.getPlace(cabinet)?.parentId)
        assertNull(m.state.value.sheet)
        assertEquals(listOf("Home", "Kitchen"), m.state.await { s -> s.path.map { it.name } == listOf("Home", "Kitchen") }.path.map { it.name })

        m.openMove()
        m.setMoveText("she")
        val found = m.state.await { s -> s.moveRows.map { it.place.name } == listOf("Shelf") }.moveRows
        assertEquals(MoveKind.Inside, found.single().kind)
        m.close()
    }

    /** Decision 6: Place here and Item here add inside this place; a blank name adds nothing. */
    @Test
    fun placeHereAndItemHereAddInside() = withApp { app, scope ->
        val inv = app.inventory
        val id = inv.addPlace("Garage")
        val m = PlaceModel(app, id, scope)
        m.state.await { !it.loading }
        assertNull(m.addPlaceHere("  "))
        val shelf = assertNotNull(m.addPlaceHere("Shelf"))
        val drill = assertNotNull(m.addItemHere("drill"))
        assertEquals(id, inv.getPlace(shelf)?.parentId)
        assertEquals(id, inv.getItem(drill)?.placeId)
        m.state.await { it.children.size == 1 && it.items.size == 1 }
        m.close()
    }

    /** R43–R46: tags go on and off; a field added shows, and a typed value saves; one that does not read is put back. */
    @Test
    fun tagsAndFields() = withApp { app, scope ->
        val inv = app.inventory
        val id = inv.addPlace("Pantry")
        val dry = inv.addTag("dry food")
        val volume = app.fields.define("volume", FieldType.NUMBER, unit = "l")
        val m = PlaceModel(app, id, scope)
        m.state.await { !it.loading }
        m.addTag(dry)
        m.state.await { it.tagLabels == listOf("dry food") }
        m.addNewTag("cool")
        m.state.await { it.tagLabels == listOf("cool", "dry food") }
        m.removeTag(dry)
        m.state.await { it.tagLabels == listOf("cool") }

        assertTrue(m.state.value.addable.any { it.id == volume })
        m.addField(volume)
        m.state.await { s -> s.fields.any { it.def.id == volume } }
        m.editField(volume, "12,5")
        assertTrue(m.commitField(volume))
        m.state.await { s -> s.fields.single { it.def.id == volume }.shown == "12.5 l" }
        m.editField(volume, "a lot")
        assertFalse(m.commitField(volume))
        assertTrue(volume !in m.state.value.fieldDrafts)
        m.close()
    }

    /** Decision 11: a place deleted on another device closes the page, and Places says so for its time. */
    @Test
    fun deletedOnTheOtherDeviceClosesWithANotice() = twoDevices { a, b, folder, scope ->
        val id = a.inventory.addPlace("Attic")
        a.sync(folder)
        b.sync(folder)
        val places = PlacesModel(b, scope, noticeMillis = 300)
        places.open(id)
        var gone: PlacePageState? = null
        val watched = PlaceModel(b, id, scope, { EnStrings }) { s ->
            gone = s
            places.placeGone(id, elsewhere = !s.deletedHere)
        }
        watched.state.await { !it.loading }
        a.inventory.deletePlace(id)
        a.sync(folder)
        b.sync(folder)
        watched.state.await { it.gone }
        assertFalse(assertNotNull(gone).deletedHere)
        val p = places.state.await { it.deletedElsewhere }
        assertNull(p.openId)
        places.state.await { !it.deletedElsewhere }
        watched.close()
    }

    /** Two devices on one sync folder, and a real scope; everything closed afterwards. */
    private fun twoDevices(block: suspend (LocalAppData, LocalAppData, DirectorySyncFolder, CoroutineScope) -> Unit) = runBlocking {
        val dirA = testDir()
        val dirB = testDir()
        val shared = testDir()
        val a = testApp(dirA)
        val b = testApp(dirB)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            block(a, b, DirectorySyncFolder(File(shared, "sync").also { it.mkdirs() }.toPath()), scope)
        } finally {
            scope.coroutineContext.job.cancelAndJoin()
            a.close()
            b.close()
            listOf(dirA, dirB, shared).forEach { it.deleteRecursively() }
        }
    }
}
