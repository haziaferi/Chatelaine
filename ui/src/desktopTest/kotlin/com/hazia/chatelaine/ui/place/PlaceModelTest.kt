package com.hazia.chatelaine.ui.place

import kotlinx.coroutines.withContext
import com.hazia.chatelaine.data.FieldInput
import com.hazia.chatelaine.data.FieldType
import com.hazia.chatelaine.data.Presets
import com.hazia.chatelaine.data.PlaceDeleteChanged
import com.hazia.chatelaine.data.PlaceDeleteShape
import com.hazia.chatelaine.data.io.ByteSource
import com.hazia.chatelaine.data.io.bytesInput
import com.hazia.chatelaine.data.app.LocalAppData
import com.hazia.chatelaine.data.sync.DirectorySyncFolder
import com.hazia.chatelaine.ui.FailingFields
import com.hazia.chatelaine.ui.GatedApp
import com.hazia.chatelaine.ui.HookedApp
import com.hazia.chatelaine.ui.SlowFields
import com.hazia.chatelaine.ui.item.ItemUndo
import com.hazia.chatelaine.ui.await
import com.hazia.chatelaine.ui.components.Unsaved
import com.hazia.chatelaine.ui.i18n.EnStrings
import com.hazia.chatelaine.ui.i18n.ItStrings
import com.hazia.chatelaine.ui.places.PlacesModel
import com.hazia.chatelaine.ui.testApp
import com.hazia.chatelaine.ui.testDir
import com.hazia.chatelaine.ui.withApp
import java.io.File
import java.util.concurrent.CountDownLatch
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull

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
        assertEquals(PlaceDeletePreview("Cabinet under the sink", 4, 1, "Bathroom", bathroom, site = false), p)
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
        app.inventory.addItem("Vino", id)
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

    /**
     * A delete whose effect changed since the question was read deletes nothing and asks again with the new numbers; for
     * the word too, when the place was empty (decision 9).
     */
    @Test
    fun aStaleQuestionAsksAgain() = withApp { app, scope ->
        val inv = app.inventory
        val id = inv.addPlace("Shed")
        val m = PlaceModel(app, id, scope)
        m.state.await { !it.loading }
        m.requestDelete()
        assertEquals(0, m.state.await { it.deleting != null }.deleting!!.items)
        assertTrue(m.state.value.deleteReady)
        inv.placeItem(inv.addItem("rake"), id)
        assertFalse(m.confirmDelete())
        assertNotNull(inv.getPlace(id))
        val s = m.state.value
        assertEquals(1, s.deleting?.items)
        assertEquals("", s.typed)
        assertFalse(s.deleteReady)
        assertFalse(m.confirmDelete())
        m.setTyped("DELETE")
        assertTrue(m.confirmDelete())
        assertNull(inv.getPlace(id))
        m.close()
    }

    /** A place whose notes are emptied as the question opens (the cursor left them) goes with the word once typed. */
    @Test
    fun aPlaceEmptiedUnderItsQuestionGoes() = withApp { app, scope ->
        val inv = app.inventory
        val id = inv.addPlace("Shed")
        inv.setPlaceNotes(id, "the left key")
        val m = PlaceModel(app, id, scope)
        m.state.await { !it.loading }
        m.requestDelete()
        assertFalse(m.state.await { it.deleting != null }.deleting!!.empty)
        inv.setPlaceNotes(id, "")
        m.setTyped("delete")
        assertTrue(m.confirmDelete())
        assertNull(inv.getPlace(id))
        m.close()
    }

    /** Decision 9, R152: an empty place, or an empty site, is deleted without a word typed. */
    @Test
    fun anEmptyPlaceNeedsNoWord() = withApp { app, scope ->
        val inv = app.inventory
        for (id in listOf(inv.addPlace("Shed"), inv.addPlace("Old flat", isSite = true))) {
            val m = PlaceModel(app, id, scope)
            m.state.await { !it.loading }
            m.requestDelete()
            assertTrue(m.state.await { it.deleting != null }.deleting!!.empty)
            assertTrue(m.state.value.deleteReady)
            assertTrue(m.confirmDelete())
            assertNull(inv.getPlace(id))
            m.close()
        }
    }

    /** Decision 9: what is typed on the page and not saved yet is something the place holds. */
    @Test
    fun aPlaceWithNotesBeingTypedAsksForTheWord() = withApp { app, scope ->
        val inv = app.inventory
        val id = inv.addPlace("Shed")
        val width = app.fields.define("Width", FieldType.TEXT, placeId = id)
        val m = PlaceModel(app, id, scope)
        m.state.await { it.fields.size == 1 }
        m.editNotes("the left key")
        m.requestDelete()
        assertFalse(m.state.await { it.deleting != null }.deleteReady)
        m.cancelDelete()
        m.revertNotes()
        m.editField(width, "60 cm")
        m.requestDelete()
        assertFalse(m.state.await { it.deleting != null }.deleteReady)
        assertFalse(m.confirmDelete())
        m.setTyped("delete")
        assertTrue(m.confirmDelete())
        assertNull(inv.getPlace(id))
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

        assertTrue(m.state.value.addable.own.any { it.id == volume })
        m.addField(volume)
        m.state.await { s -> s.fields.any { it.def.id == volume } }
        m.editField(volume, "12,5")
        assertTrue(m.commitField(volume))
        m.state.await { s -> s.fields.single { it.def.id == volume }.shown(EnStrings) == "12.5 l" }
        m.editField(volume, "a lot")
        assertFalse(m.commitField(volume))
        assertTrue(volume !in m.state.value.fieldDrafts)
        m.close()
    }

    /**
     * P10: while a field added is still being saved, the person writes on elsewhere, or opens another sheet: the cursor
     * stays with them. Left alone, or added after it, the field gets it; one that was not saved asks for none.
     */
    @Test
    fun aFieldSavedLateTakesNoCursorFromWhereOneWrites() = withApp { real, scope ->
        val slow = SlowFields(real)
        val broken = FailingFields(slow)
        val id = real.inventory.addPlace("Pantry")
        val brand = real.fields.define("Brand", FieldType.TEXT)
        val size = real.fields.define("Size", FieldType.TEXT)
        val m = PlaceModel(broken, id, scope)
        m.state.await { !it.loading }
        suspend fun after(add: suspend PlaceModel.() -> Unit, meanwhile: () -> Unit): String? {
            val gate = CountDownLatch(1)
            slow.gate = gate
            val adding = scope.launch { m.add() }
            val asked = withTimeoutOrNull(2_000) { m.state.first { it.cursorIn != null } }
            meanwhile()
            slow.gate = null
            gate.countDown()
            adding.join()
            assertTrue(asked != null, "asked for before the save ends, so that it can be taken back")
            return m.state.value.cursorIn
        }
        assertEquals(null, after({ addField(brand) }) { m.cursorPlaced() })
        assertEquals(null, after({ addReady(Presets.READY_MADE[0]) }) { m.cursorPlaced() })
        assertEquals(null, after({ addReady(Presets.READY_MADE[1]) }) {
            m.openSheet(PlaceSheet.AddTag)
            m.closeSheet()
        })
        val last = after({ addReady(Presets.READY_MADE[2]) }) {}
        assertEquals(real.fields.allDefs().single { it.presetKey == Presets.READY_MADE[2].key }.id, last)
        assertEquals(size, after({ addField(size) }) {})
        m.state.await { it.fields.size == 5 }

        broken.failing = true
        m.addField(brand)
        assertEquals(null, m.state.value.cursorIn)
        broken.failing = false
    }

    /** R44: a date, or a number, emptied and left is empty; half-way through, or never filled in, nothing is written. */
    @Test
    fun aValueIsEmptied() = withApp { app, scope ->
        val id = app.inventory.addPlace("Pantry")
        val expiry = app.fields.define("Best before", FieldType.DATE, placeId = id)
        val weight = app.fields.define("Weight", FieldType.NUMBER, unit = "kg", placeId = id)
        app.fields.set(id, expiry, FieldInput.Date(2027, 3, 31))
        app.fields.set(id, weight, FieldInput.Number(5.0, "kg"))
        val m = PlaceModel(app, id, scope)
        m.state.await { it.fields.size == 2 }
        fun value(def: String) = m.state.value.fields.single { it.def.id == def }
        m.editField(expiry, "")
        // Left for a moment: what is being typed is not over yet.
        m.saveDrafts()
        assertEquals(FieldInput.Date(2027, 3, 31), app.fields.get(id, expiry))
        assertTrue(m.commitField(expiry))
        m.state.await { value(expiry).shown(EnStrings).isEmpty() }
        assertEquals(FieldInput.EMPTIED, app.fields.get(id, expiry))
        assertEquals(emptyMap(), m.state.value.fieldDrafts)

        // A number's digits taken out, and its unit left there.
        m.editField(weight, " kg")
        m.saveDrafts()
        assertEquals(FieldInput.Number(5.0, "kg"), app.fields.get(id, weight))
        assertTrue(m.commitField(weight))
        assertEquals(FieldInput.EMPTIED, app.fields.get(id, weight))
        m.state.await { value(weight).shown(EnStrings).isEmpty() }
        // What does not read as a number is still put back.
        m.editField(weight, "some")
        assertFalse(m.commitField(weight))
        assertEquals(FieldInput.EMPTIED, app.fields.get(id, weight))

        // A field never filled in stays so.
        app.fields.define("Width", FieldType.NUMBER, placeId = id).let { width ->
            m.state.await { it.fields.size == 3 }
            m.editField(width, " ")
            assertTrue(m.commitField(width))
            assertNull(app.fields.get(id, width))
            assertEquals(emptyMap(), m.state.value.fieldDrafts)
        }
        val manual = app.fields.define("Manual", FieldType.WEB_LINK, placeId = id)
        app.fields.set(id, manual, FieldInput.Web("https://example.org"))
        m.state.await { s -> s.fields.any { it.def.id == manual && it.shown(EnStrings).isNotEmpty() } }
        m.editField(manual, "")
        assertTrue(m.commitField(manual))
        assertEquals(FieldInput.EMPTIED, app.fields.get(id, manual))
        m.close()
    }

    /** R46: ✕ takes a field added here off, with what is typed in it saved; Undo brings both back. */
    @Test
    fun aFieldTakenOffComesBackWithItsValue() = withApp { real, scope ->
        val app = FailingFields(real)
        val id = real.inventory.addPlace("Pantry")
        val brand = real.fields.define("Brand", FieldType.TEXT, placeId = id)
        val m = PlaceModel(app, id, scope)
        m.state.await { it.fields.singleOrNull()?.alone == true }
        m.editField(brand, "Acme")
        // Not saved: the field stays with its text, though it could be taken off.
        app.failNext()
        assertFalse(m.removeField(brand))
        assertEquals("Acme", m.state.value.fieldDrafts[brand])
        assertNull(m.state.value.undo)
        assertTrue(m.removeField(brand))
        m.state.await { it.fields.isEmpty() }
        assertEquals("Brand", (m.state.value.undo as ItemUndo.FieldRemoved).def.name)
        assertFalse(m.removeField(brand))
        m.undo()
        assertEquals("Acme", m.state.await { it.fields.size == 1 }.fields.single().shown(EnStrings))
        assertNull(m.state.value.undo)

        // Added again from Add field, there is nothing to take back; deleted meanwhile, nothing to bring back.
        assertTrue(m.removeField(brand))
        m.state.await { it.fields.isEmpty() }
        m.addField(brand)
        assertNull(m.state.value.undo)
        m.state.await { it.fields.size == 1 }
        assertTrue(m.removeField(brand))
        real.fields.delete(brand)
        m.undo()
        assertNull(m.state.value.undo)
        assertFalse(m.state.value.failed)
        m.close()
    }

    /** A top-level place (not a site): its items become unplaced, its places move to the top level, and it says so. */
    @Test
    fun aTopLevelPlaceDeleteSaysWhereThingsGo() = withApp { app, scope ->
        val inv = app.inventory
        val cellar = inv.addPlace("Cellar")
        val unit = inv.addPlace("Shelving unit", cellar)
        val jar = inv.addItem("jar")
        inv.placeItem(jar, cellar)
        val m = PlaceModel(app, cellar, scope)
        m.state.await { !it.loading }
        m.requestDelete()
        val p = assertNotNull(m.state.await { it.deleting != null }.deleting)
        assertEquals(PlaceDeletePreview("Cellar", 1, 1, null, null, site = false), p)
        assertEquals(
            "Its 1 item becomes unplaced; its 1 place moves to the top level. Its photo, tags, notes and fields go. " +
                "This can’t be undone.",
            EnStrings.deleteTopPlaceBody(p.items, p.places),
        )
        assertEquals(
            "Its 1 item, with what it holds, moves up to Bathroom. Its photo, tags, notes and fields go. This can’t be undone.",
            EnStrings.deletePlaceBody(1, 0, "Bathroom"),
        )
        m.setTyped("DELETE")
        assertTrue(m.confirmDelete())
        assertNull(inv.getItem(jar)?.placeId)
        assertNull(inv.getPlace(unit)?.parentId)
        m.close()
    }

    /** A delete given what the person was asked about refuses, and deletes nothing, when it would now move otherwise. */
    @Test
    fun aDeleteRefusesWhenItWouldNowMoveOtherwise() = withApp { app, _ ->
        val inv = app.inventory
        val bathroom = inv.addPlace("Bathroom")
        val cabinet = inv.addPlace("Cabinet", bathroom)
        inv.placeItem(inv.addItem("soap"), cabinet)
        val e = assertFailsWith<PlaceDeleteChanged> { inv.deletePlace(cabinet, PlaceDeleteShape(0, 0, bathroom)) }
        assertEquals(PlaceDeleteShape(1, 0, bathroom), e.now)
        assertNotNull(inv.getPlace(cabinet))
        inv.deletePlace(cabinet, PlaceDeleteShape(1, 0, bathroom))
        assertNull(inv.getPlace(cabinet))
    }

    /** Decision 10, R31: an item or a place added here asks once in a visit; the answer is stored; no photo, no question. */
    @Test
    fun thePhotoQuestionAfterAddingSomething() = withApp { app, scope ->
        val inv = app.inventory
        val cabinet = inv.addPlace("Cabinet")
        val drawer = inv.addPlace("Drawer")
        app.photos.add(null, cabinet, ByteSource { bytesInput(ByteArray(3000) { (it * 7).toByte() }) })
        val m = PlaceModel(app, cabinet, scope)
        m.state.await { it.photo != null }
        assertFalse(m.state.value.askPhoto)
        assertNotNull(m.addItemHere("Sponges"))
        assertTrue(m.state.value.askPhoto)
        m.closePhotoQuestion()
        assertFalse(m.state.value.askPhoto)
        assertFalse(assertNotNull(inv.getPlace(cabinet)).photoOutdated)
        assertNotNull(m.addPlaceHere("Shelf"))
        assertFalse(m.state.value.askPhoto, "once in a visit")
        m.close()

        val again = PlaceModel(app, cabinet, scope)
        again.state.await { it.photo != null }
        assertNotNull(again.addPlaceHere("Basket"))
        assertTrue(again.state.value.askPhoto)
        again.answerPhoto(outdated = true)
        assertFalse(again.state.value.askPhoto)
        assertTrue(assertNotNull(inv.getPlace(cabinet)).photoOutdated)
        again.close()

        val plain = PlaceModel(app, drawer, scope)
        plain.state.await { !it.loading }
        assertNotNull(plain.addItemHere("Pins"))
        assertFalse(plain.state.value.askPhoto)
        plain.close()
    }

    /** R31: a name, notes or a tag change nothing the photo shows; a photo added in the visit shows the place as it is. */
    @Test
    fun otherChangesDoNotAskAboutThePhoto() = withApp { app, scope ->
        val inv = app.inventory
        val cabinet = inv.addPlace("Cabinet")
        val tag = inv.addTag("cleaning")
        app.photos.add(null, cabinet, ByteSource { bytesInput(ByteArray(3000) { (it * 7).toByte() }) })
        val m = PlaceModel(app, cabinet, scope)
        m.state.await { it.photo != null }
        m.editName("Cabinet under the sink")
        assertTrue(m.commitName())
        m.editNotes("bleach and sponges")
        assertTrue(m.commitNotes())
        m.addTag(tag)
        m.state.await { it.tags.size == 1 }
        m.removeTag(tag)
        m.addNewTag("wet")
        assertFalse(m.state.value.askPhoto)
        val old = m.state.value.photo?.id
        app.photos.add(null, cabinet, ByteSource { bytesInput(ByteArray(3000) { (it * 5).toByte() }) })
        m.state.await { it.photo?.id != old }
        assertNotNull(m.addItemHere("Sponges"))
        assertFalse(m.state.value.askPhoto)
        m.close()
    }

    /** R31: a place moved asks about the photos of the place it was in and the one it is in now, not about its own. */
    @Test
    fun movingAPlaceAsksAboutThePlacesItLeftAndEntered() = withApp { app, scope ->
        val inv = app.inventory
        val bathroom = inv.addPlace("Bathroom")
        val kitchen = inv.addPlace("Kitchen")
        val cabinet = inv.addPlace("Cabinet", bathroom)
        listOf(bathroom, kitchen, cabinet).forEachIndexed { i, id ->
            app.photos.add(null, id, ByteSource { bytesInput(ByteArray(3000) { b -> (b * (3 + i)).toByte() }) })
        }
        val m = PlaceModel(app, cabinet, scope)
        m.state.await { it.photo != null }
        assertTrue(m.moveTo(kitchen))
        assertEquals(listOf("Bathroom", "Kitchen"), m.state.value.askPlaces?.names)
        assertFalse(m.state.value.askPhoto)
        m.answerPlacePhotos(outdated = true)
        assertNull(m.state.value.askPlaces)
        assertTrue(assertNotNull(inv.getPlace(bathroom)).photoOutdated)
        assertTrue(assertNotNull(inv.getPlace(kitchen)).photoOutdated)
        assertFalse(assertNotNull(inv.getPlace(cabinet)).photoOutdated)
        m.close()
    }

    /** A move a sync made impossible (the target now inside this place) is refused, and the picker shows it so. */
    @Test
    fun aMoveMadeImpossibleMeanwhileShowsTheRowsAsTheyAre() = withApp { app, scope ->
        val inv = app.inventory
        val cabinet = inv.addPlace("Cabinet")
        val kitchen = inv.addPlace("Kitchen")
        val m = PlaceModel(app, cabinet, scope)
        m.state.await { !it.loading }
        m.openMove()
        m.state.await { s -> s.moveRows.any { it.place.id == kitchen && it.kind == MoveKind.Target } }
        m.pickMove(kitchen)
        inv.movePlace(kitchen, cabinet)
        assertFalse(m.confirmMove())
        assertNull(inv.getPlace(cabinet)?.parentId)
        val s = m.state.await { st -> st.moveRows.any { it.place.id == kitchen && it.kind == MoveKind.Inside } }
        assertFalse(s.movePicked)
        assertEquals(PlaceSheet.Move, s.sheet)
        m.close()
    }

    /** Decision 11: a place deleted on another device closes the page, and Places says so for its time. */
    @Test
    fun deletedOnTheOtherDeviceClosesWithANotice() = twoDevices { a, b, folder, scope ->
        val id = a.inventory.addPlace("Attic")
        a.sync(folder)
        b.sync(folder)
        val places = PlacesModel(b, scope, undoMillis = { 300 }).also { it.reads.shown() }
        places.open(id)
        var gone: PlacePageState? = null
        val watched = PlaceModel(b, id, scope, { EnStrings }) { s ->
            gone = s
            places.placeGone(id, elsewhere = !s.deletedHere)
        }
        watched.state.await { !it.loading }
        // Watched from here: the notice may have come and gone by the time the sync below returns.
        val notice = async(start = CoroutineStart.UNDISPATCHED) { places.state.first { it.deletedElsewhere } }
        a.inventory.deletePlace(id)
        a.sync(folder)
        b.sync(folder)
        watched.state.await { it.gone }
        assertFalse(assertNotNull(gone).deletedHere)
        assertNull(withTimeout(5_000) { notice.await() }.openId)
        places.state.await { !it.deletedElsewhere }
        watched.close()
    }

    /** As the Item page's: what was saved while typing went on does not return over a newer one (R54). */
    @Test
    fun whatWasSavedWhileTypingDoesNotReturnOverANewerOne() = twoDevices { a, b, folder, scope ->
        for (typed in listOf("Top shelf", "Top ")) {
            val id = a.inventory.addPlace("Shelf of ${typed.length}")
            val height = a.fields.define("Height of ${typed.length}", FieldType.NUMBER, unit = "cm")
            a.fields.attachToPlace(height, id)
            a.sync(folder)
            b.sync(folder)
            val m = PlaceModel(a, id, scope)
            m.state.await { it.fields.size == 1 }
            m.editName(typed)
            m.editField(height, "1")
            m.saveDrafts()
            a.sync(folder)
            b.sync(folder)
            assertEquals(typed.trim(), b.inventory.getPlace(id)?.name)
            b.inventory.renamePlace(id, "Highest shelf")
            b.fields.set(id, height, FieldInput.Number(2.0, "cm"))
            b.sync(folder)
            a.sync(folder)
            m.state.await { it.place?.name == "Highest shelf" && it.fields.single().value == FieldInput.Number(2.0, "cm") }
            assertEquals("Highest shelf", m.state.value.draftName)
            assertEquals(emptyMap(), m.state.value.fieldDrafts)
            assertTrue(m.finish())
            assertEquals("Highest shelf", a.inventory.getPlace(id)?.name)
            assertEquals(FieldInput.Number(2.0, "cm"), a.fields.get(id, height))
            m.close()
            a.inventory.renamePlace(id, "Done ${typed.length}")
        }
    }

    /** Two devices on one sync folder, and a real scope; everything closed afterwards. */
    private fun twoDevices(block: suspend CoroutineScope.(LocalAppData, LocalAppData, DirectorySyncFolder, CoroutineScope) -> Unit) = runBlocking {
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

    /** As the Item page's: Esc while the save is being written shows the name that was stored. */
    @Test
    fun escDuringASaveShowsWhatWasSaved() = withApp { real, scope ->
        val id = real.inventory.addPlace("Shelf")
        val app = GatedApp(real)
        val m = PlaceModel(app, id, scope)
        m.state.await { !it.loading }
        m.editName("Top shelf")
        val gate = GatedApp.Gate(fail = false).also { app.gate = it }
        val saving = scope.async { m.commitName() }
        gate.awaitEntered()
        app.gate = null
        m.revertName()
        gate.open.countDown()
        saving.await()
        assertEquals("Top shelf", m.state.await { it.place?.name == "Top shelf" }.draftName)
        m.close()
    }

    /**
     * Two quick taps on Add in Item here make one item, not asked about while it saves; what is typed meanwhile is the next
     * one's name and stays; a failed one gives the name back, unless something is typed there by then. The sheet stays open.
     */
    @Test
    fun aSecondAddDoesNothingAndAFailedOneKeepsTheName() = withApp { real, scope ->
        val id = real.inventory.addPlace("Hall")
        val app = GatedApp(real)
        val m = PlaceModel(app, id, scope)
        m.state.await { !it.loading }
        m.openSheet(PlaceSheet.NewItem)
        m.editDraft("Coat")
        val gate = GatedApp.Gate(fail = false)
        app.gate = gate
        assertEquals(Unsaved.Name("Coat"), m.unsaved)
        val first = scope.async { m.submitDraft() }
        gate.awaitEntered()
        val whileSaving = m.unsaved
        val second = scope.async { m.submitDraft() }
        while (!second.isCompleted && gate.entries.get() < 2) delay(5)
        m.editDraft("Scarf")
        app.gate = null
        gate.open.countDown()
        assertNotNull(first.await())
        assertNull(second.await())
        assertNull(whileSaving)
        assertEquals(listOf("Coat"), real.inventory.items().map { it.name })
        assertEquals(PlaceSheet.NewItem, m.state.value.sheet)
        assertEquals("Scarf", m.state.value.draft)

        m.editDraft("Hat")
        app.failing = true
        assertNull(m.submitDraft())
        app.failing = false
        assertEquals(PlaceSheet.NewItem, m.state.value.sheet)
        assertEquals("Hat", m.state.value.draft)
        assertEquals("Hat", m.state.value.failedHere?.name)
        assertTrue(m.state.value.saidInSheet)

        val slow = GatedApp.Gate(fail = true)
        app.gate = slow
        m.submit()
        slow.awaitEntered()
        m.editDraft("Belt")
        app.gate = null
        slow.open.countDown()
        assertFalse(m.finish(), "not saved, and not shown yet")
        assertEquals("Belt", m.state.value.draft)
        assertEquals("Hat", m.state.value.failedHere?.name)
        m.drawn(m.state.value, inSheet = true)
        assertNotNull(m.submitDraft())
        assertNull(m.state.value.failedHere, "the next one saved, once the failure has been shown")
        m.close()
    }

    /** Decision 6: the sheet stays open for the next name, and offers to take back the last one, a place or an item. */
    @Test
    fun theSheetsStayOpenWithUndoForTheLastOne() = withApp { real, scope ->
        val inv = real.inventory
        val app = GatedApp(real)
        val hall = inv.addPlace("Hall")
        val m = PlaceModel(app, hall, scope)
        m.state.await { !it.loading }
        suspend fun add(name: String): String? {
            m.editDraft(name)
            return m.submitDraft()
        }
        m.openSheet(PlaceSheet.NewItem)
        val coat = assertNotNull(add(" Coat "))
        assertEquals(HereAdded(coat, "Coat", place = false), m.state.value.added)
        assertEquals("", m.state.value.draft)
        val hat = assertNotNull(add("Hat"))
        assertEquals(hat, m.state.value.added?.id)
        m.undoAdded()
        assertNull(m.state.value.added)
        m.undoAdded() // nothing more to take back
        assertEquals(listOf("Coat"), inv.items().map { it.name })
        assertEquals(PlaceSheet.NewItem, m.state.value.sheet)
        add("Gloves")
        m.closeSheet()
        assertNull(m.state.value.added)
        m.undoAdded()
        assertEquals(setOf("Coat", "Gloves"), inv.items().map { it.name }.toSet())

        m.openSheet(PlaceSheet.NewPlace)
        add("Shelf")
        val hook = assertNotNull(add("Hook"))
        assertEquals(HereAdded(hook, "Hook", place = true), m.state.value.added)
        app.failing = true
        m.undoAdded()
        app.failing = false
        assertTrue(m.state.value.saidInSheet)
        assertEquals(hook, m.state.value.added?.id, "a failed Undo is offered again")
        m.undoAdded()
        assertFalse(m.state.value.failed)
        assertEquals(setOf("Hall", "Shelf"), inv.places().map { it.name }.toSet())
        m.close()
    }

    /** Decision 6: Undo is there for as long as every other. */
    @Test
    fun theSheetsUndoEndsByItself() = withApp { app, scope ->
        val m = PlaceModel(app, app.inventory.addPlace("Hall"), scope, undoMillis = { 60 })
        m.state.await { !it.loading }
        m.openSheet(PlaceSheet.NewItem)
        m.editDraft("Coat")
        assertNotNull(m.submitDraft())
        m.state.await { it.added == null }
        assertEquals(PlaceSheet.NewItem, m.state.value.sheet)
        m.close()
    }

    /** Decision 6: the end of the first one's time does not take the second one's Undo away. */
    @Test
    fun theNextAddBringsItsOwnTime() = withApp { app, scope ->
        val offers = java.util.concurrent.atomic.AtomicInteger()
        val m = PlaceModel(
            app, app.inventory.addPlace("Hall"), scope, undoMillis = { if (offers.getAndIncrement() == 0) 300 else 60_000 },
        )
        m.state.await { !it.loading }
        m.openSheet(PlaceSheet.NewItem)
        m.editDraft("Coat")
        assertNotNull(m.submitDraft())
        m.editDraft("Gloves")
        val gloves = assertNotNull(m.submitDraft())
        delay(600)
        assertEquals(gloves, m.state.value.added?.id)
        m.close()
    }

    /** Decision 14: Ctrl+Z while the last name is still being saved waits for it, and leaves the one before alone. */
    @Test
    fun ctrlZTakesBackTheNameStillBeingSaved() = withApp { real, scope ->
        val hall = real.inventory.addPlace("Hall")
        val app = GatedApp(real)
        val m = PlaceModel(app, hall, scope)
        m.state.await { !it.loading }
        m.openSheet(PlaceSheet.NewItem)
        m.editDraft("Coat")
        assertNotNull(m.submitDraft())
        val gate = GatedApp.Gate(fail = false)
        app.gate = gate
        m.editDraft("Gloves")
        val saving = scope.launch { m.submitDraft() }
        withContext(Dispatchers.IO) { gate.awaitEntered() }
        // The add has the turn already, or the gate holds a read of the list: then it comes next.
        m.state.await { it.draft.isEmpty() }
        delay(100)
        val undo = scope.launch { m.undoLast() }
        delay(100)
        app.gate = null
        gate.open.countDown()
        saving.join()
        undo.join()
        assertEquals(listOf("Coat"), real.inventory.items().map { it.name })
        m.close()
    }

    /** Decisions 6 and 10: the photo question waits for the sheet to close, and does not come for what was taken back. */
    @Test
    fun thePhotoQuestionWaitsForTheSheet() = withApp { real, scope ->
        val app = GatedApp(real)
        val cabinet = real.inventory.addPlace("Cabinet")
        real.photos.add(null, cabinet, ByteSource { bytesInput(ByteArray(3000) { (it * 7).toByte() }) })
        val m = PlaceModel(app, cabinet, scope)
        m.state.await { it.photo != null }
        suspend fun add(name: String) {
            m.editDraft(name)
            assertNotNull(m.submitDraft())
        }
        m.openSheet(PlaceSheet.NewItem)
        add("Sponges")
        m.undoAdded()
        m.closeSheet()
        assertFalse(m.state.value.askPhoto, "nothing was added in the end")

        // Closed while the add is still saved: the question comes with it, and there is no sheet to offer Undo in.
        m.openSheet(PlaceSheet.NewItem)
        m.editDraft("Bleach")
        val gate = GatedApp.Gate(fail = false)
        app.gate = gate
        m.submit()
        gate.awaitEntered()
        m.closeSheet()
        val early = m.state.value.askPhoto
        app.gate = null
        gate.open.countDown()
        assertTrue(m.finish())
        assertTrue(real.inventory.items().any { it.name == "Bleach" })
        assertFalse(early)
        assertTrue(m.state.value.askPhoto)
        assertNull(m.state.value.added)
        m.close()

        val again = PlaceModel(app, cabinet, scope)
        again.state.await { it.photo != null }
        again.openSheet(PlaceSheet.NewPlace)
        for (name in listOf("Shelf", "Basket")) {
            again.editDraft(name)
            assertNotNull(again.submitDraft())
            assertFalse(again.state.value.askPhoto, "after $name, the sheet open")
        }
        again.undoAdded()
        again.closeSheet()
        assertTrue(again.state.value.askPhoto)
        again.close()
    }

    /** item.md decision 5, on a place: Add tag stays open after a tag, and says itself that one was not saved. */
    @Test
    fun addTagStaysOpen() = withApp { real, scope ->
        val app = GatedApp(real)
        val warm = real.inventory.addTag("warm")
        val m = PlaceModel(app, real.inventory.addPlace("Hall"), scope)
        m.state.await { !it.loading }
        m.openSheet(PlaceSheet.AddTag)
        m.addTag(warm)
        m.addNewTag("damp")
        m.state.await { it.tags.size == 2 }
        assertEquals(PlaceSheet.AddTag, m.state.value.sheet)
        app.failing = true
        m.addNewTag("dark")
        app.failing = false
        assertTrue(m.state.value.saidInSheet)
        m.closeSheet()
        assertTrue(m.state.value.failed && !m.state.value.saidInSheet, "the page's foot says it once the sheet is closed")
        m.close()
    }

    /** R31: a photo already marked outdated is not asked about again: its line, with its own Still right, says it. */
    @Test
    fun noPhotoQuestionWhileThePhotoIsOutdated() = withApp { app, scope ->
        val inv = app.inventory
        val cabinet = inv.addPlace("Cabinet")
        app.photos.add(null, cabinet, ByteSource { bytesInput(ByteArray(3000) { (it * 7).toByte() }) })
        inv.setPhotoOutdated(cabinet, true)
        val m = PlaceModel(app, cabinet, scope)
        m.state.await { it.photo != null && it.place?.photoOutdated == true }
        assertTrue(m.addItemHere("Sponges") != null)
        assertFalse(m.state.value.askPhoto)
        m.close()
    }

    /** R31: a field put on the place, still empty, changes nothing a photo shows: no question, as on an item. */
    @Test
    fun anEmptyFieldDoesNotAskAboutThePhoto() = withApp { app, scope ->
        val cabinet = app.inventory.addPlace("Cabinet")
        app.photos.add(null, cabinet, ByteSource { bytesInput(ByteArray(3000) { (it * 7).toByte() }) })
        val width = app.fields.define("Width", FieldType.NUMBER)
        val m = PlaceModel(app, cabinet, scope)
        m.state.await { it.photo != null }
        m.addField(width)
        m.state.await { it.fields.size == 1 }
        assertFalse(m.state.value.askPhoto)
        m.close()
    }

    /** R44: a choice renamed in Fields, or on the other device, shows on an open Place page. */
    @Test
    fun aRenamedChoiceShowsOnTheOpenPage() = withApp { app, scope ->
        val drawer = app.inventory.addPlace("Drawer")
        val lined = app.fields.define("Lining", FieldType.CHOICE, options = listOf("Felt"))
        app.fields.attachToPlace(lined, drawer)
        val m = PlaceModel(app, drawer, scope)
        val felt = m.state.await { it.fields.size == 1 }.fields.single().options.single()
        app.fields.renameOption(lined, felt.id, "Velvet")
        m.state.await { s -> s.fields.single().options.map { it.name } == listOf("Velvet") }
        m.close()
    }

    /** Closing the app right after a tick or an Add on the page waits for that save, as the Item page's does. */
    @Test
    fun closingWaitsForASaveJustAskedFor() = withApp { app, scope ->
        val inv = app.inventory
        val drawer = inv.addPlace("Drawer")
        val sewing = inv.addTag("sewing")
        val m = PlaceModel(app, drawer, scope)
        m.state.await { !it.loading }
        val gate = CompletableDeferred<Unit>()
        m.save { gate.await(); addTag(sewing) }

        val closing = async { m.finish() }
        delay(200)
        val waited = !closing.isCompleted
        gate.complete(Unit)
        assertTrue(closing.await())
        assertTrue(waited, "the save was still under way")
        assertEquals(listOf(sewing), inv.tagsOfPlace(drawer).map { it.id })
        m.close()
    }

    /**
     * Leaving the app half-way through a date (to look it up in another one) keeps what is typed as it is: it does not
     * read as a date yet, and saving would throw it away. One cleared to be typed again is not saved as empty either.
     */
    @Test
    fun saveDraftsLeavesAFieldBeingTyped() = withApp { app, scope ->
        val id = app.inventory.addPlace("Shelf")
        val opened = app.fields.define("Bought", FieldType.DATE)
        val brand = app.fields.define("Brand", FieldType.TEXT)
        listOf(opened, brand).forEach { app.fields.attachToPlace(it, id) }
        app.fields.set(id, brand, FieldInput.Text("Acme"))
        val m = PlaceModel(app, id, scope)
        m.state.await { it.fields.size == 2 }
        m.editField(opened, "2026-")
        m.editField(brand, "")
        m.saveDrafts()
        assertEquals(mapOf(opened to "2026-", brand to ""), m.state.value.fieldDrafts)
        assertEquals(FieldInput.Text("Acme"), app.fields.get(id, brand))
        m.close()
    }

    /** A year typed half-way reads as 20xx: leaving the app keeps it typed and the old date saved; leaving the field saves it. */
    @Test
    fun saveDraftsLeavesAYearBeingTyped() = withApp { app, scope ->
        val id = app.inventory.addPlace("Shelf")
        val expiry = app.fields.define("Expiry", FieldType.DATE, placeId = id)
        app.fields.set(id, expiry, FieldInput.Date(2026, 6, 15))
        val m = PlaceModel(app, id, scope)
        m.state.await { it.fields.size == 1 }
        for (half in listOf("31/3/20", "mar 31 20")) {
            m.editField(expiry, half)
            m.saveDrafts()
            assertEquals(mapOf(expiry to half), m.state.value.fieldDrafts)
            assertEquals(FieldInput.Date(2026, 6, 15), app.fields.get(id, expiry))
        }
        m.editField(expiry, "31/3/27")
        assertTrue(m.commitField(expiry))
        assertEquals(FieldInput.Date(2027, 3, 31), app.fields.get(id, expiry))
        m.close()
    }

    /** As the Item page's picker: a pick what is typed has taken off the list is dropped; Top level always shows, and stays. */
    @Test
    fun aPickNotListedAnyMoreIsDropped() = withApp { app, scope ->
        val inv = app.inventory
        val home = inv.addPlace("Home", isSite = true)
        val shelf = inv.addPlace("Shelf", home)
        val cellar = inv.addPlace("Cellar", home)
        val garage = inv.addPlace("Garage", home)
        val m = PlaceModel(app, shelf, scope)
        m.state.await { !it.loading }
        m.openMove()
        m.state.await { it.moveRows.size == 4 }
        m.pickMove(cellar)
        m.setMoveText("gar")
        val s = m.state.await { s -> s.moveRows.map { it.place.id } == listOf(garage) }
        assertFalse(s.movePicked)
        assertFalse(m.confirmMove())
        assertEquals(home, inv.getPlace(shelf)?.parentId)

        m.pickMove(null)
        m.setMoveText("cell")
        assertTrue(m.state.await { s2 -> s2.moveRows.map { it.place.id } == listOf(cellar) }.movePicked)
        m.close()
    }

    /** place.md's `tag-N` is the Item page's: a tag taken off offers Undo, which puts it back. */
    @Test
    fun aTagTakenOffOffersUndo() = withApp { app, scope ->
        val inv = app.inventory
        val id = inv.addPlace("Hall")
        val coats = inv.addTag("coats")
        inv.tagPlace(id, coats)
        val m = PlaceModel(app, id, scope)
        m.state.await { it.tags.size == 1 }
        m.removeTag(coats)
        val s = m.state.await { it.tags.isEmpty() }
        assertEquals(ItemUndo.TagRemoved(coats, "coats"), s.undo)
        m.undo()
        val back = m.state.await { it.tags.size == 1 }
        assertNull(back.undo)
        assertEquals(listOf(coats), inv.tagsOfPlace(id).map { it.id })
        m.close()
    }

    /** The Undo goes after its time, and with the next tag put on (one bar, for the last thing done). */
    @Test
    fun theTagUndoEnds() = withApp { app, scope ->
        val inv = app.inventory
        val id = inv.addPlace("Hall")
        val coats = inv.addTag("coats")
        val shoes = inv.addTag("shoes")
        inv.tagPlace(id, coats)
        val m = PlaceModel(app, id, scope)
        m.state.await { it.tags.size == 1 }
        m.removeTag(coats)
        assertNotNull(m.state.value.undo)
        m.addTag(shoes)
        assertNull(m.state.value.undo)
        m.close()

        val quick = PlaceModel(app, id, scope, undoMillis = { 50 })
        quick.state.await { it.tags.size == 1 }
        quick.removeTag(shoes)
        quick.state.await { it.tags.isEmpty() && it.undo == null }
        quick.close()
    }

    /** Decision 10: the question goes when it is answered or the page is left, not when something is opened over the page. */
    @Test
    fun thePhotoQuestionWaitsWhileAnotherThingIsOpen() = withApp { app, scope ->
        val inv = app.inventory
        val cabinet = inv.addPlace("Cabinet")
        app.photos.add(null, cabinet, ByteSource { bytesInput(ByteArray(3000) { (it * 7).toByte() }) })
        val m = PlaceModel(app, cabinet, scope)
        m.state.await { it.photo != null }
        assertTrue(m.addItemHere("Sponges") != null)
        m.openSheet(PlaceSheet.Move)
        m.closeSheet()
        assertTrue(m.state.value.askPhoto)
        m.openPhoto()
        m.closePhoto()
        assertTrue(m.state.value.askPhoto)
        m.requestDelete()
        assertTrue(m.state.value.deleting != null)
        m.cancelDelete()
        assertTrue(m.state.value.askPhoto)
        // A new photo is its own answer.
        app.photos.add(null, cabinet, ByteSource { bytesInput(ByteArray(3000) { (it * 5).toByte() }) })
        m.state.await { !it.askPhoto }
        m.close()
    }

    /** Typing in the move picker filters the places already read: no keystroke asks the database again. */
    @Test
    fun typingInTheMovePickerReadsNothing() = withApp { app, scope ->
        val inv = app.inventory
        val shelf = inv.addPlace("Shelf")
        val cellar = inv.addPlace("Cellar")
        val hooked = HookedApp(app)
        val m = PlaceModel(hooked, shelf, scope)
        m.state.await { !it.loading }
        m.openMove()
        m.state.await { it.moveRows.size == 2 }
        delay(300)
        val read = hooked.uses.get()

        m.setMoveText("cel")
        m.state.await { s -> s.moveRows.map { it.place.id } == listOf(cellar) }
        delay(100)
        assertEquals(read, hooked.uses.get(), "reads while typing")

        // A place that comes in meanwhile (a sync) is listed as it lands.
        m.setMoveText("")
        inv.addPlace("Attic")
        m.state.await { it.moveRows.size == 3 }
        m.close()
    }

    /** As the Item page's: saved while the person is still typing, the name and a typed field stay as typed. */
    @Test
    fun saveDraftsLeavesTheTypedTextAsItIs() = withApp { app, scope ->
        val id = app.inventory.addPlace("Shelf")
        val height = app.fields.define("Height", FieldType.NUMBER, unit = "cm")
        app.fields.attachToPlace(height, id)
        val m = PlaceModel(app, id, scope, strings = { ItStrings })
        m.state.await { it.fields.size == 1 }
        m.editName("Top ")
        m.editField(height, "1,")
        m.saveDrafts()
        assertEquals("Top", app.inventory.getPlace(id)?.name)
        assertEquals(FieldInput.Number(1.0, "cm"), app.fields.get(id, height))
        m.state.await { it.place?.name == "Top" && it.fields.single().value != null }
        assertEquals("Top ", m.state.value.draftName)
        assertEquals("1,", m.state.value.fieldDrafts[height])

        m.editName("Top shelf")
        m.editField(height, "1,5")
        assertTrue(m.finish())
        assertEquals("Top shelf", app.inventory.getPlace(id)?.name)
        assertEquals(FieldInput.Number(1.5, "cm"), app.fields.get(id, height))
        assertEquals(emptyMap(), m.state.value.fieldDrafts)
        m.close()
    }

    /** A save that waits for the person (the gallery picker over the page) does not hold back the drafts. */
    @Test
    fun saveDraftsDoesNotWaitForAPicker() = withApp { app, scope ->
        val id = app.inventory.addPlace("Shelf")
        val m = PlaceModel(app, id, scope)
        m.state.await { it.place != null }
        val picked = CompletableDeferred<Unit>()
        m.save { picked.await() }
        m.editNotes("Behind the door")
        withTimeoutOrNull(2_000) { m.saveDrafts() }
        assertEquals("Behind the door", app.inventory.getPlace(id)?.notes)
        picked.complete(Unit)
        m.finish()
        m.close()
    }

    /** Decision 3: the box makes a top-level place a site and back; a picker open as another device does so closes. */
    @Test
    fun theBoxMakesASiteAndBack() = withApp { app, scope ->
        val inv = app.inventory
        val garden = inv.addPlace("Garden")
        val shed = inv.addPlace("Shed", garden)
        val m = PlaceModel(app, garden, scope)
        m.state.await { it.place != null }
        assertTrue(m.setSite(true))
        m.state.await { it.place?.isSite == true }
        assertEquals(listOf(shed), m.state.value.children.map { it.place.id })
        assertTrue(m.setSite(false))
        m.state.await { it.place?.isSite == false }

        m.openMove()
        m.state.await { it.moveRows.isNotEmpty() }
        m.pickMove(null)
        inv.setPlaceSite(garden, true)
        val s = m.state.await { it.place?.isSite == true }
        assertNull(s.sheet)
        assertFalse(m.confirmMove())
        m.close()
    }

    /** Decision 7: the picker's last row makes one place of the name typed, however quick a second tap, and picks it. */
    @Test
    fun aNewPlaceInThePickerIsMadeOnceAndPicked() = withApp { real, scope ->
        val shelf = real.inventory.addPlace("Shelf")
        val app = GatedApp(real)
        val m = PlaceModel(app, shelf, scope)
        m.state.await { it.place != null }
        m.openMove()
        m.state.await { it.moveRows.size == 1 }
        assertNull(m.state.value.moveNew)
        assertFalse(m.newMovePlace(), "nothing typed, nothing made")
        m.setMoveText("  Cellar ")
        assertEquals("Cellar", m.state.value.moveNew)
        val gate = GatedApp.Gate(fail = false)
        app.gate = gate
        val first = scope.async { m.newMovePlace() }
        gate.awaitEntered()
        assertFalse(m.newMovePlace())
        app.gate = null
        gate.open.countDown()
        assertTrue(first.await())
        val s = m.state.value
        val cellar = real.inventory.places().single { it.name == "Cellar" }
        assertNull(cellar.parentId)
        assertTrue(s.movePicked)
        assertEquals(cellar.id, s.movePick)
        assertNull(s.moveNew, "the row for the name just made")
        assertFalse(m.newMovePlace())

        m.setMoveText("Cellar 2")
        assertEquals("Cellar 2", m.state.value.moveNew)
        assertFalse(m.state.await { it.moveRows.isEmpty() }.movePicked)
        m.setMoveText("cellar")
        m.state.await { it.moveRows.size == 1 }
        m.pickMove(cellar.id)
        assertTrue(m.confirmMove())
        assertEquals(cellar.id, real.inventory.getPlace(shelf)?.parentId)
        m.close()
    }
}
