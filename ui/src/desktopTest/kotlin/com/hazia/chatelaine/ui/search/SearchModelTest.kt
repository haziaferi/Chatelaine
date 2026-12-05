package com.hazia.chatelaine.ui.search

import com.hazia.chatelaine.ui.FailingApp
import com.hazia.chatelaine.ui.await
import com.hazia.chatelaine.ui.withApp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.test.Test
import kotlin.test.assertEquals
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

        model.setText("p")
        delay(100)
        model.setText("pi")
        model.state.await { it.resultsText == "pi" }
        delay(300)
        watch.cancel()

        val shown = synchronized(seen) { seen.toList() }
        assertTrue(shown.none { it.resultsText == "p" }, "a state carried the results for \"p\"")
        assertTrue(shown.none { s -> s.names().toSet() == setOf("paper", "pins") })
        assertEquals(listOf("pins"), model.state.value.names())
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
}
