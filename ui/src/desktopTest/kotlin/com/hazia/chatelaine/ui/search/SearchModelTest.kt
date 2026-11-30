package com.hazia.chatelaine.ui.search

import com.hazia.chatelaine.ui.await
import com.hazia.chatelaine.ui.withApp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Search and its results (docs/design/search.md), through the model the screen draws. */
class SearchModelTest {

    private fun SearchState.names() = results.map { it.name }

    @Test
    fun typingNarrowsTheResults() = withApp { app, scope ->
        listOf("fabric scissors", "pins", "thread spool").forEach { app.inventory.addItem(it) }
        val model = SearchModel(app, scope)
        model.state.await { !it.loading && it.results.size == 3 }

        model.setText("pi")
        // The field shows the text at once; the results follow 150 ms after the last keystroke.
        assertEquals("pi", model.state.value.text)
        assertEquals(3, model.state.value.results.size)
        assertEquals(listOf("pins"), model.state.await { it.names() == listOf("pins") }.names())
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
