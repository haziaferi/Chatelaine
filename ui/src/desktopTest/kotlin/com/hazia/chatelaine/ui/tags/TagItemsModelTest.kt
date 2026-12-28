package com.hazia.chatelaine.ui.tags

import com.hazia.chatelaine.ui.FailingApp
import com.hazia.chatelaine.ui.await
import com.hazia.chatelaine.ui.withApp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** A tag page's "Add items…" (tags.md, "Adding items from a tag"; owner, 2026-12-06). */
class TagItemsModelTest {

    /**
     * On "sewing": an item carrying it shows ticked and can be unticked; one carrying only "red skirt" shows ticked
     * through it and cannot change here; the rest are open to pick.
     */
    @Test
    fun carriersAndSubTagCarriersShowTicked() = withApp { app, scope ->
        val (thread, pins, zip) = listOf("Red thread", "Pins", "Zip").map { app.inventory.addItem(it) }
        val sewing = app.inventory.addTag("sewing")
        val red = app.inventory.addTag("red skirt", parentId = sewing)
        app.inventory.tag(listOf(thread), sewing)
        app.inventory.tag(listOf(pins), red)
        val model = TagItemsModel(app, scope, sewing)

        val s = model.state.await { it.tag != null }
        assertEquals(setOf(thread), s.carriers)
        assertEquals(mapOf(pins to "red skirt"), s.through)
        assertTrue(s.ticked(thread) && s.ticked(pins) && !s.ticked(zip))

        model.toggle(pins)
        assertEquals(s, model.state.value)
        model.toggle(thread)
        model.toggle(zip)
        assertEquals(setOf(thread), model.state.value.toRemove)
        assertEquals(setOf(zip), model.state.value.toAdd)
        assertFalse(model.state.value.ticked(thread))
        model.close()
    }

    /**
     * The owner's case: picks gathered under several searches stay; the save tags them all in one write and leaves
     * the parent an item also carries.
     */
    @Test
    fun picksSurviveSearchesAndSaveTogether() = withApp { app, scope ->
        val names = listOf("Red thread", "Pins", "Fabric scissors", "Paper model", "Wool scarf")
        val ids = names.map { app.inventory.addItem(it) }
        val sewing = app.inventory.addTag("sewing")
        val drawings = app.inventory.addTag("drawings")
        val red = app.inventory.addTag("red skirt", parentId = sewing)
        app.inventory.tag(ids.take(3), sewing)
        app.inventory.tag(listOf(ids[3]), drawings)
        val model = TagItemsModel(app, scope, red)
        model.state.await { it.tag != null }

        model.search.addTagFilter(sewing)
        model.search.state.await { it.results.size == 3 }
        model.toggle(ids[0])
        model.toggle(ids[1])
        model.search.removeTagFilter(sewing)
        model.search.addTagFilter(drawings)
        val shown = model.search.state.await { it.results.size == 1 }.results.map { it.id }
        model.toggle(ids[3])
        assertEquals(2, model.state.value.hidden(shown))

        model.save()
        // A tick while the save runs is refused: the screen leaves when it ends, and the tick would be lost unsaid.
        model.toggle(ids[4])
        assertFalse(ids[4] in model.state.value.toAdd)
        model.state.await { it.saved }
        assertEquals(setOf(ids[0], ids[1], ids[3]), app.inventory.itemsWith(red).map { it.id }.toSet())
        assertEquals(setOf("sewing", "red skirt"), app.inventory.tagsOf(ids[0]).map { it.name }.toSet())
        assertFalse(model.state.value.changes)
        model.close()
    }

    /** A pick that came true meanwhile (another device tagged it) is dropped; so is one whose item was deleted. */
    @Test
    fun picksThatCameTrueOrWentAreDropped() = withApp { app, scope ->
        val (pins, zip) = listOf("Pins", "Zip").map { app.inventory.addItem(it) }
        val red = app.inventory.addTag("red skirt")
        val model = TagItemsModel(app, scope, red)
        model.state.await { it.tag != null }
        model.toggle(pins)
        model.toggle(zip)

        app.inventory.tag(listOf(pins), red)
        app.inventory.deleteItem(zip)

        val s = model.state.await { it.toAdd.isEmpty() }
        assertEquals(setOf(pins), s.carriers)
        model.close()
    }

    /** A save that fails changes nothing and keeps the picks; the tag deleted meanwhile makes the screen leave. */
    @Test
    fun aFailedSaveKeepsThePicksAndADeletedTagLeaves() = withApp { real, scope ->
        val pins = real.inventory.addItem("Pins")
        val red = real.inventory.addTag("red skirt")
        val app = FailingApp(real)
        val model = TagItemsModel(app, scope, red, undoMillis = { 300 })
        model.state.await { it.tag != null }
        model.toggle(pins)
        app.failing = true
        model.save()
        val failed = model.state.await { it.writeFailed }
        assertEquals(setOf(pins), failed.toAdd)
        assertTrue(real.inventory.tagsOf(pins).isEmpty())
        app.failing = false

        real.inventory.deleteTag(red)
        model.state.await { it.gone }
        model.close()
    }
}
