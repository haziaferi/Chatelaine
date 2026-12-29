package com.hazia.chatelaine.ui.search

import com.hazia.chatelaine.data.app.AppData
import com.hazia.chatelaine.data.app.RecoveryState
import com.hazia.chatelaine.ui.FailingApp
import com.hazia.chatelaine.ui.await
import com.hazia.chatelaine.ui.withApp
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource

/** Search and its results (docs/design/search.md), through the model the screen draws. */
class SearchModelTest {

    private fun SearchState.names() = results.map { it.name }

    @Test
    fun typingNarrowsTheResults() = withApp { app, scope ->
        listOf("fabric scissors", "pins", "thread spool").forEach { app.inventory.addItem(it) }
        val model = SearchModel(app, scope)
        model.state.await { !it.loading && it.results.size == 3 }

        val typed = TimeSource.Monotonic.markNow()
        model.setText("pi")
        // The field shows the text at once; the results follow 150 ms after the last keystroke.
        assertEquals("pi", model.state.value.text)
        assertEquals(3, model.state.value.results.size)
        val state = model.state.await { it.resultsText == "pi" }
        assertTrue(typed.elapsedNow() >= 150.milliseconds, "results after ${typed.elapsedNow()}")
        assertEquals(listOf("pins"), state.names())
    }

    /** A keystroke 100 ms after another restarts the pause: the first text's results are never shown. */
    @Test
    fun aKeystrokeWithinThePauseNeverShowsTheEarlierResults() = withApp { app, scope ->
        listOf("pins", "paper", "buttons").forEach { app.inventory.addItem(it) }
        val model = SearchModel(app, scope)
        model.state.await { !it.loading && it.results.size == 3 }
        val seen = mutableListOf<SearchState>()
        val watch = scope.launch { model.state.collect { synchronized(seen) { seen += it } } }

        // On a busy PC the second keystroke can come after the pause, which says nothing about it: typed again then.
        var tries = 0
        do {
            check(++tries <= 20) { "the PC was too slow to type twice within the pause" }
            model.setText("")
            model.state.await { it.resultsText == "" && it.results.size == 3 }
            synchronized(seen) { seen.clear() }
            val typed = TimeSource.Monotonic.markNow()
            model.setText("p")
            delay(100)
            model.setText("pi")
            val gap = typed.elapsedNow()
            model.state.await { it.resultsText == "pi" }
            delay(300)
        } while (gap >= 130.milliseconds)
        watch.cancel()

        val shown = synchronized(seen) { seen.toList() }
        assertTrue(shown.none { it.resultsText == "p" }, "a state carried the results for \"p\"")
        assertTrue(shown.none { s -> s.names().toSet() == setOf("paper", "pins") })
        assertEquals(listOf("pins"), model.state.value.names())
    }

    /** The line after a delete (item.md P12): its Undo brings the item back, once; one no longer in the trash is left. */
    @Test
    fun undoOfADelete() = withApp { app, scope ->
        val inv = app.inventory
        val pins = inv.addItem("pins")
        val model = SearchModel(app, scope)
        inv.trashItem(pins)
        model.showNotice(SearchNotice.Deleted(pins, "pins"))
        model.undoDelete()
        model.undoDelete()
        assertNull(model.notice.value)
        model.state.await { it.names() == listOf("pins") }
        delay(200)
        assertNull(model.notice.value, "pressed twice, nothing failed")

        // Emptied from the trash meanwhile, or restored there: nothing to do, and nothing to say.
        inv.trashItem(pins)
        inv.emptyTrash(setOf(pins), Long.MAX_VALUE / 2)
        model.showNotice(SearchNotice.Deleted(pins, "pins"))
        model.undoDelete()
        delay(200)
        assertNull(model.notice.value)

        // Deleted elsewhere: nothing here takes it back.
        model.showNotice(SearchNotice.DeletedElsewhere)
        model.undoDelete()
        assertEquals(SearchNotice.DeletedElsewhere, model.notice.value)
    }

    /** The line ends by itself, its failed Undo's too, and the item stays in the trash. */
    @Test
    fun theLineAfterADeleteEndsByItself() = withApp { app, scope ->
        val pins = app.inventory.addItem("pins")
        app.inventory.trashItem(pins)
        val model = SearchModel(app, scope, undoMillis = { 300 })
        for (line in listOf(SearchNotice.Deleted(pins, "pins"), SearchNotice.UndoFailed(pins))) {
            model.showNotice(line)
            assertEquals<SearchNotice?>(line, model.notice.value)
            model.notice.await { it == null }
        }
        model.undoDelete()
        assertEquals(1, app.inventory.trash().size)
    }

    /** The empty state names the text whose results it shows, not the text still waiting for its results. */
    @Test
    fun resultsCarryTheTextTheyBelongTo() = withApp { app, scope ->
        app.inventory.addItem("pins")
        val model = SearchModel(app, scope)
        model.state.await { !it.loading && it.resultsText == "" }

        model.setText("zipper")
        assertEquals("", model.state.value.resultsText)
        val state = model.state.await { it.resultsText == "zipper" }
        assertTrue(state.results.isEmpty())
    }

    /** The approved rows: "sewing · red skirt" on the pins, the sub-tag's path "sewing › red skirt" on the zip. */
    @Test
    fun rowTagsShowSubTagPaths() = withApp { app, scope ->
        val sewing = app.inventory.addTag("sewing")
        val red = app.inventory.addTag("red skirt", sewing)
        val garden = app.inventory.addTag("garden")
        val pins = app.inventory.addItem("pins")
        val zip = app.inventory.addItem("zip")
        val buttons = app.inventory.addItem("buttons")
        app.inventory.tag(listOf(pins), sewing)
        app.inventory.tag(listOf(pins, zip), red)
        app.inventory.tag(listOf(pins), garden)
        app.inventory.suggestTag(buttons, "garden")
        val model = SearchModel(app, scope)

        val rows = model.state.await { !it.loading && it.results.size == 3 && it.rowTags.size == 3 }.rowTags

        assertEquals(listOf("garden", "sewing", "red skirt"), rows[pins])
        assertEquals(listOf("sewing › red skirt"), rows[zip])
        assertEquals(emptyList(), rows[buttons], "a suggestion is not on the row")
    }

    /** Each suggested tag with how many items its filter shows, sub-tags included ("sewing · 6 items"). */
    @Test
    fun tagMatchesCarryTheirFilterCounts() = withApp { app, scope ->
        val sewing = app.inventory.addTag("sewing")
        val red = app.inventory.addTag("red skirt", sewing)
        val kit = app.inventory.addTag("hand sewing kit")
        val ids = listOf("fabric scissors", "pins", "zip", "buttons").map { app.inventory.addItem(it) }
        app.inventory.tag(ids.take(2), sewing)
        app.inventory.tag(listOf(ids[2]), red)
        app.inventory.tag(listOf(ids[3]), kit)
        app.inventory.suggestTag(ids[3], "sewing")
        val model = SearchModel(app, scope)

        model.setText("sew")
        val state = model.state.await { it.resultsText == "sew" && it.tagMatches.size == 2 }

        assertEquals(mapOf(sewing to 3, kit to 1), state.tagMatchCounts)
    }

    /** A read that fails keeps the last results, and the next change reads again. */
    @Test
    fun aFailedReadKeepsTheLastStateAndRecovers() = withApp { real, scope ->
        val app = FailingApp(real)
        val pins = real.inventory.addItem("pins")
        val model = SearchModel(app, scope)
        model.state.await { it.names() == listOf("pins") }

        app.failing = true
        real.inventory.rename(pins, "glass pins")
        app.awaitFailure()
        assertEquals(listOf("pins"), model.state.value.names())

        app.failing = false
        real.inventory.rename(pins, "glass-head pins")
        assertEquals(listOf("glass-head pins"), model.state.await { it.names() == listOf("glass-head pins") }.names())
    }

    /** R81: a parent tag's name finds the items of its sub-tags. */
    @Test
    fun parentTagTextFindsSubTagItems() = withApp { app, scope ->
        val sewing = app.inventory.addTag("sewing")
        val red = app.inventory.addTag("red skirt", sewing)
        val zip = app.inventory.addItem("zip")
        app.inventory.tag(listOf(zip), red)
        app.inventory.addItem("pins")
        val model = SearchModel(app, scope)

        model.setText("sewing")
        val state = model.state.await { it.text == "sewing" && it.names() == listOf("zip") }
        assertEquals(listOf(zip), state.results.map { it.id })
        assertEquals(listOf("sewing"), model.state.await { it.tagMatches.isNotEmpty() }.tagMatches.map { it.name })
    }

    @Test
    fun tagFilterNarrowsToTagAndSubTags() = withApp { app, scope ->
        val sewing = app.inventory.addTag("sewing")
        val red = app.inventory.addTag("red skirt", sewing)
        val garden = app.inventory.addTag("garden")
        val scissors = app.inventory.addItem("fabric scissors")
        val zip = app.inventory.addItem("zip")
        val rake = app.inventory.addItem("rake")
        app.inventory.addItem("buttons")
        app.inventory.tag(listOf(scissors), sewing)
        app.inventory.tag(listOf(zip), red)
        app.inventory.tag(listOf(rake), garden)
        val model = SearchModel(app, scope)
        model.state.await { !it.loading && it.results.size == 4 }

        model.addTagFilter(sewing)
        val state = model.state.await { it.filters.map { f -> f.id } == listOf(sewing) && it.results.size == 2 }
        assertEquals(setOf(scissors, zip), state.results.map { it.id }.toSet())

        model.removeTagFilter(sewing)
        assertTrue(model.state.await { it.filters.isEmpty() && it.results.size == 4 }.filters.isEmpty())
    }

    @Test
    fun unplacedFilterAndItsCount() = withApp { app, scope ->
        val drawer = app.inventory.addPlace("drawer")
        val tape = app.inventory.addItem("tape measure")
        val pins = app.inventory.addItem("pins")
        val buttons = app.inventory.addItem("buttons")
        app.inventory.placeItem(tape, drawer)
        val model = SearchModel(app, scope)
        assertEquals(2, model.state.await { !it.loading && it.results.size == 3 }.unplacedCount)

        model.setUnplacedOnly(true)
        val on = model.state.await { it.unplacedOnly && it.results.size == 2 }
        assertEquals(setOf(pins, buttons), on.results.map { it.id }.toSet())
        assertEquals(2, on.unplacedCount)

        // The count is of the current search, the toggle aside.
        model.setUnplacedOnly(false)
        model.setText("pins")
        assertEquals(1, model.state.await { !it.unplacedOnly && it.names() == listOf("pins") }.unplacedCount)
    }

    @Test
    fun resultsFollowAnEditMadeElsewhere() = withApp { app, scope ->
        val pins = app.inventory.addItem("pins")
        val model = SearchModel(app, scope)
        model.state.await { it.names() == listOf("pins") }

        app.inventory.rename(pins, "glass-head pins")

        assertEquals(listOf("glass-head pins"), model.state.await { it.names() == listOf("glass-head pins") }.names())
    }

    @Test
    fun deletedFilterTagIsDropped() = withApp { app, scope ->
        val sewing = app.inventory.addTag("sewing")
        val scissors = app.inventory.addItem("fabric scissors")
        app.inventory.addItem("pins")
        app.inventory.tag(listOf(scissors), sewing)
        val model = SearchModel(app, scope)
        model.addTagFilter(sewing)
        model.state.await { it.filters.size == 1 && it.results.size == 1 }

        app.inventory.deleteTag(sewing)

        val state = model.state.await { it.filters.isEmpty() && it.results.size == 2 }
        assertTrue(state.filters.isEmpty())
    }

    /**
     * search.md S5: each row's place, the last two parts of its path; the whole path when a word matched a part above
     * them; "Taken out" for an away item, nothing for an unplaced one.
     */
    @Test
    fun eachResultShowsItsPlace() = withApp { app, scope ->
        val inv = app.inventory
        val home = inv.addPlace("Home", isSite = true)
        val bathroom = inv.addPlace("Bathroom", home)
        val cabinet = inv.addPlace("Cabinet under the sink", bathroom)
        val bleach = inv.addItem("Bleach")
        val sponges = inv.addItem("Sponges")
        inv.addItem("Pins")
        inv.moveItems(listOf(bleach, sponges), cabinet)
        val model = SearchModel(app, scope)
        val all = model.state.await { !it.loading && it.results.size == 3 }
        assertEquals(listOf("Bathroom", "Cabinet under the sink"), all.rowPlaces[bleach]?.parts)
        assertEquals(PlaceLine(), all.rowPlaces[all.results.single { it.name == "Pins" }.id])

        model.setText("home bleach")
        val full = model.state.await { it.resultsText == "home bleach" }
        assertEquals(listOf("Bleach"), full.names())
        assertEquals(listOf("Home", "Bathroom", "Cabinet under the sink"), full.rowPlaces[bleach]?.parts)
        assertEquals(listOf("home", "bleach"), full.resultWords)
    }

    /** The matched words, for bold: case and accents ignored, touching matches merged. */
    @Test
    fun matchRangesFoldCaseAndAccents() {
        assertEquals(listOf(0..3), matchRanges("Café au lait", listOf("cafe")))
        assertEquals(listOf(11..14), matchRanges("Bathroom › Sink", listOf("sink")))
        assertEquals(listOf(0..5), matchRanges("winter", listOf("win", "ter")))
        assertTrue(matchRanges("pins", emptyList()).isEmpty())
    }

    /**
     * R11's move part at model level (search.md S2): search "winter", select all 12, move them to the shelf in one
     * action; the summer dress stays, and "cellar" now finds the 12.
     */
    @Test
    fun seasonalSwapMovesTheWinterClothes() = withApp { app, scope ->
        val inv = app.inventory
        val wardrobe = inv.addPlace("Wardrobe")
        val cellar = inv.addPlace("Cellar")
        val unit = inv.addPlace("Shelving unit", cellar)
        val shelf = inv.addPlace("Shelf 3", unit)
        val winter = inv.addTag("winter")
        val coats = (1..12).map { inv.addItem("winter thing $it") }
        val dress = inv.addItem("summer dress")
        inv.tag(coats, winter)
        inv.moveItems(coats + dress, wardrobe)
        val model = SearchModel(app, scope)
        model.state.await { !it.loading && it.results.size == 13 }

        model.setText("winter")
        val found = model.state.await { it.resultsText == "winter" && it.results.size == 12 }
        model.selection.selectAll(found.results.map { it.id })
        model.selection.moveTo(shelf)

        coats.forEach { assertEquals(shelf, inv.getItem(it)?.placeId) }
        assertEquals(wardrobe, inv.getItem(dress)?.placeId)
        model.setText("cellar")
        val moved = model.state.await { it.resultsText == "cellar" }
        assertEquals(12, moved.results.size)
        assertEquals(listOf("Cellar", "Shelving unit", "Shelf 3"), moved.rowPlaces[coats[0]]?.parts)
    }

    /** The recovery note needs the kept files' folder listed: once, and again when the note may change; not per keystroke. */
    @Test
    fun typingDoesNotLookForARecoveryAgain() = withApp { app, scope ->
        val asked = AtomicInteger()
        val counting = object : AppData by app {
            override suspend fun recovery(): RecoveryState = app.recovery().also { asked.incrementAndGet() }
        }
        app.inventory.addItem("pins")
        val model = SearchModel(counting, scope)
        model.state.await { !it.loading && it.results.size == 1 }
        delay(300)
        val before = asked.get()

        model.setText("pi")
        model.state.await { it.resultsText == "pi" }
        app.inventory.addItem("pincushion")
        model.state.await { it.results.size == 2 }

        assertEquals(before, asked.get())
    }
}
