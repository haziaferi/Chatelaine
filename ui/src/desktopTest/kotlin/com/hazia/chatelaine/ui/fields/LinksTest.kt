package com.hazia.chatelaine.ui.fields

import com.hazia.chatelaine.data.FieldInput
import com.hazia.chatelaine.data.FieldType
import com.hazia.chatelaine.data.app.LocalAppData
import com.hazia.chatelaine.data.io.ByteSource
import com.hazia.chatelaine.data.io.bytesInput
import com.hazia.chatelaine.ui.await
import com.hazia.chatelaine.ui.i18n.EnStrings
import com.hazia.chatelaine.ui.i18n.ItStrings
import com.hazia.chatelaine.ui.item.ItemModel
import com.hazia.chatelaine.ui.item.ItemSheet
import com.hazia.chatelaine.ui.item.lostText
import com.hazia.chatelaine.ui.item.undoText
import com.hazia.chatelaine.ui.place.PlaceModel
import com.hazia.chatelaine.ui.place.PlaceSheet
import com.hazia.chatelaine.ui.withApp
import kotlinx.coroutines.CoroutineScope
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Filling in a link field (docs/design/fields.md decision 10), on an item's and a place's page. */
class LinksTest {

    private class Home(val cabinet: String, val cellar: String, val bleach: String, val gloves: String, val cloths: String, val goesWith: String, val refill: String)

    /** Bleach and Rubber gloves in Home › Bathroom › Cabinet; Bottle brush in Home › Cellar; Window cloths nowhere. */
    private suspend fun seed(app: LocalAppData): Home {
        val inv = app.inventory
        val home = inv.addPlace("Home", isSite = true)
        val cabinet = inv.addPlace("Cabinet", inv.addPlace("Bathroom", home))
        val cellar = inv.addPlace("Cellar", home)
        val bleach = inv.addItem("Bleach", cabinet)
        val gloves = inv.addItem("Rubber gloves", cabinet)
        val cloths = inv.addItem("Window cloths")
        val brush = inv.addItem("Bottle brush", cellar)
        inv.tag(listOf(gloves, cloths, brush), inv.addTag("cleaning"))
        inv.setQuantity(gloves, 3, approx = true)
        val goesWith = app.fields.define("Goes with", FieldType.LINK, multi = true)
        val refill = app.fields.define("Refill", FieldType.LINK)
        for (f in listOf(goesWith, refill)) {
            app.fields.attachToItem(f, bleach)
            app.fields.attachToPlace(f, cabinet)
        }
        return Home(cabinet, cellar, bleach, gloves, cloths, goesWith, refill)
    }

    private suspend fun page(app: LocalAppData, id: String, scope: CoroutineScope) =
        ItemModel(app, id, scope, { 10_000 }).also { m -> m.state.await { !it.loading } }

    private fun ItemModel.links(defId: String) = state.value.fields.single { it.def.id == defId }.links

    private fun List<LinkRow>.read() = map { "${it.label}${if (it.kind == LinkKind.Target) "" else " (${it.kind})"}" }

    /** Untyped: the other items in the same place, then the tree; typed: items as Search finds them, then places by path. */
    @Test
    fun whatThePickerLists() = withApp { app, scope ->
        val h = seed(app)
        app.fields.addLink(h.bleach, h.goesWith, h.cellar)
        val m = page(app, h.bleach, scope)
        m.openSheet(ItemSheet.Link(h.goesWith))
        val picker = m.linkPicker.value!!
        val open = picker.state.await { it.shownFor == "" }
        assertEquals(listOf("Rubber gloves"), open.items.read())
        assertEquals("cleaning · ≈3", open.items.single().target.detail(EnStrings, withPlace = false))
        assertEquals("cleaning · about 3", open.items.single().target.detail(EnStrings, withPlace = false, spoken = true))
        assertEquals(listOf("Home", "Bathroom", "Cabinet", "Cellar (Linked)"), open.places.read())
        assertEquals(listOf(0, 1, 2, 1), open.places.map { it.depth })

        // By the name, a tag or the place, as in Search; the item itself is there, greyed.
        picker.setText("cab")
        val found = picker.state.await { it.shownFor == "cab" }
        assertEquals(listOf("Bleach (Self)", "Rubber gloves"), found.items.read())
        assertEquals("cleaning · ≈3 · Home › Bathroom › Cabinet", found.items[1].target.detail(EnStrings))
        assertEquals(listOf("Home › Bathroom › Cabinet"), found.places.read())
        picker.setText("CLEAN")
        val tagged = picker.state.await { it.shownFor == "CLEAN" }
        assertEquals(listOf("Bottle brush", "Rubber gloves", "Window cloths"), tagged.items.read())
        assertEquals("cleaning · –", tagged.items[2].target.detail(ItStrings))
        assertEquals("cleaning · senza posto", tagged.items[2].target.detail(ItStrings, spoken = true))

        // A pick no longer listed is no pick, and what is greyed cannot be one.
        picker.pick(h.cloths)
        picker.setText("glov")
        assertNull(picker.state.await { it.shownFor == "glov" }.pick)
        picker.setText("zzz")
        assertTrue(picker.state.await { it.shownFor == "zzz" }.nothingFound)
        assertFalse(m.confirmLink())
        m.closeSheet()
        assertNull(m.linkPicker.value)
    }

    @Test
    fun linksAreAddedTakenOffAndPutBack() = withApp { app, scope ->
        val h = seed(app)
        val m = page(app, h.bleach, scope)
        for (id in listOf(h.cloths, h.cabinet)) {
            m.openSheet(ItemSheet.Link(h.goesWith))
            val picker = m.linkPicker.value!!
            assertEquals("", picker.state.value.text, "each opening starts anew")
            picker.setText("c")
            picker.state.await { it.shownFor == "c" }
            picker.pick(id)
            assertTrue(m.confirmLink())
            assertNull(m.state.value.sheet)
            m.state.await { s -> s.fields.single { it.def.id == h.goesWith }.links.any { it.id == id } }
        }
        assertEquals(listOf("cleaning · –", "Home › Bathroom"), m.links(h.goesWith).map { it.detail(EnStrings) })
        assertNull(m.state.value.undo)

        assertTrue(m.removeLink(h.goesWith, h.cloths))
        val gone = m.state.await { s -> s.fields.single { it.def.id == h.goesWith }.links.size == 1 }
        assertEquals("Removed “Window cloths” from “Goes with”", undoText(EnStrings, gone.undo!!))
        // Tapped twice: the offer is still there.
        assertTrue(m.removeLink(h.goesWith, h.cloths))
        assertEquals(gone.undo, m.state.value.undo)
        m.undo()
        m.state.await { s -> s.fields.single { it.def.id == h.goesWith }.links.map { it.id } == listOf(h.cloths, h.cabinet) }
        assertNull(m.state.value.undo)
    }

    /** R31: a link is not something a photo shows, so neither page asks about its photo after one. */
    @Test
    fun aLinkDoesNotAskAboutThePhoto() = withApp { app, scope ->
        val h = seed(app)
        app.photos.add(h.bleach, null, ByteSource { bytesInput(ByteArray(3000) { (it * 7).toByte() }) })
        app.photos.add(null, h.cabinet, ByteSource { bytesInput(ByteArray(3000) { (it * 7).toByte() }) })
        for (id in listOf(h.bleach, h.cabinet)) app.fields.addLink(id, h.goesWith, h.cloths)
        val item = page(app, h.bleach, scope)
        item.state.await { s -> s.photos.size == 1 && s.fields.any { it.links.isNotEmpty() } }
        assertTrue(item.removeLink(h.goesWith, h.cloths))
        assertFalse(item.state.value.askPhoto)
        val place = PlaceModel(app, h.cabinet, scope)
        place.state.await { s -> s.photo != null && s.fields.any { it.links.isNotEmpty() } }
        assertTrue(place.removeLink(h.goesWith, h.cloths))
        assertFalse(place.state.value.askPhoto)
        place.close()
    }

    /** An item placed nowhere has no "In this place": the places alone are listed. */
    @Test
    fun thePickerOfAnItemPlacedNowhere() = withApp { app, scope ->
        val h = seed(app)
        app.inventory.addItem("Sponge")
        app.fields.attachToItem(h.goesWith, h.cloths)
        val m = page(app, h.cloths, scope)
        m.openSheet(ItemSheet.Link(h.goesWith))
        val open = m.linkPicker.value!!.state.await { it.shownFor == "" }
        assertTrue(open.items.isEmpty())
        assertEquals(listOf("Home", "Bathroom", "Cabinet", "Cellar"), open.places.read())
    }

    /** A field of one link: the new one takes the old one's place, with Undo; its earlier values are read by name. */
    @Test
    fun oneLinkIsChanged() = withApp { app, scope ->
        val h = seed(app)
        app.fields.addLink(h.bleach, h.refill, h.cloths)
        val m = page(app, h.bleach, scope)
        m.openSheet(ItemSheet.Link(h.refill))
        val picker = m.linkPicker.value!!
        picker.state.await { it.shownFor == "" }
        picker.pick(h.gloves)
        assertTrue(m.confirmLink())
        val changed = m.state.await { s -> s.fields.single { it.def.id == h.refill }.links.singleOrNull()?.id == h.gloves }
        assertEquals("Collegamento rimosso: «Window cloths»", undoText(ItStrings, changed.undo!!))
        assertEquals("Rubber gloves", changed.fields.single { it.def.id == h.refill }.shown(EnStrings))

        app.inventory.trashItem(h.cloths)
        val was = m.earlierField(h.refill).last { (it.fieldInput as FieldInput.Link).ids == listOf(h.cloths) }
        assertEquals("Window cloths", lostText(EnStrings, m.state.value, was, m.linkNames(listOf(was))))
        app.inventory.restoreFromTrash(h.cloths)
        m.undo()
        m.state.await { s -> s.fields.single { it.def.id == h.refill }.links.singleOrNull()?.id == h.cloths }
    }

    /** A linked item put in the trash goes from the page, and is back with the item. */
    @Test
    fun aLinkFollowsTheTrash() = withApp { app, scope ->
        val h = seed(app)
        app.fields.addLink(h.bleach, h.goesWith, h.cloths)
        app.fields.addLink(h.bleach, h.goesWith, h.cellar)
        val m = page(app, h.bleach, scope)
        app.inventory.trashItem(h.cloths)
        m.state.await { s -> s.fields.single { it.def.id == h.goesWith }.links.size == 1 }
        assertTrue(m.removeLink(h.goesWith, h.cellar))
        app.inventory.restoreFromTrash(h.cloths)
        m.state.await { s -> s.fields.single { it.def.id == h.goesWith }.links.map { it.id } == listOf(h.cloths) }
    }

    @Test
    fun onAPlacesPage() = withApp { app, scope ->
        val h = seed(app)
        val m = PlaceModel(app, h.cabinet, scope)
        m.state.await { !it.loading }
        m.openSheet(PlaceSheet.Link(h.goesWith))
        val picker = m.linkPicker.value!!
        val open = picker.state.await { it.shownFor == "" }
        assertEquals(listOf("Bleach", "Rubber gloves"), open.items.read(), "what is in this place")
        assertEquals(listOf("Home", "Bathroom", "Cabinet (Self)", "Cellar"), open.places.read())
        picker.pick(h.cellar)
        assertTrue(m.confirmLink())
        m.state.await { s -> s.fields.single { it.def.id == h.goesWith }.links.singleOrNull()?.id == h.cellar }
        assertTrue(m.removeLink(h.goesWith, h.cellar))
        val gone = m.state.await { s -> s.fields.single { it.def.id == h.goesWith }.links.isEmpty() && s.undo != null }
        assertEquals("Removed “Cellar” from “Goes with”", undoText(EnStrings, gone.undo!!))
        assertTrue(m.removeLink(h.goesWith, h.cellar))
        assertEquals(gone.undo, m.state.value.undo)
        m.undo()
        m.state.await { s -> s.fields.single { it.def.id == h.goesWith }.links.singleOrNull()?.id == h.cellar }
    }
}
