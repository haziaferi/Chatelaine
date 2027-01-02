package com.hazia.chatelaine.ui.selection

import com.hazia.chatelaine.data.ITEM_TAG
import com.hazia.chatelaine.data.TagCount
import com.hazia.chatelaine.data.app.AppData
import com.hazia.chatelaine.data.io.ByteSource
import com.hazia.chatelaine.data.io.bytesInput
import com.hazia.chatelaine.ui.FailingApp
import com.hazia.chatelaine.ui.GatedApp
import com.hazia.chatelaine.ui.HookedApp
import com.hazia.chatelaine.ui.await
import com.hazia.chatelaine.ui.search.SearchModel
import com.hazia.chatelaine.ui.withApp
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Several items at once (R05) and the selection toolbar's contract (docs/design/search.md). */
class SelectionModelTest {

    /** R05: two of four selected; one action makes the tag and puts it on those two only. */
    @Test
    fun addNewTagToSelectedInOneAction() = withApp { app, scope ->
        val ids = listOf("fabric scissors", "pins", "thread spool", "zip").map { app.inventory.addItem(it) }
        val model = SelectionModel(app, scope)
        model.toggle(ids[1])
        model.toggle(ids[3])

        val red = model.addNewTag("red skirt")

        assertEquals("red skirt", app.inventory.getTag(red)?.name)
        assertEquals(setOf(ids[1], ids[3]), app.inventory.itemsWith(red).map { it.id }.toSet())
        assertTrue(app.inventory.tagsOf(ids[0]).isEmpty())
        assertTrue(app.inventory.tagsOf(ids[2]).isEmpty())
        val counts = model.state.await { it.tagCounts.isNotEmpty() }.tagCounts
        assertEquals(listOf("red skirt" to 2), counts.map { it.tag.name to it.items })
    }

    /**
     * A tag write that fails sets `writeFailed` (each failure counted), cleared by the next write or a change of the
     * selection; `tagNames` holds every tag's name, so a picker offers no second tag of a name.
     */
    @Test
    fun aFailedWriteIsReportedUntilTheNextOne() = withApp { real, scope ->
        real.inventory.addTag("sewing")
        val pins = real.inventory.addItem("pins")
        val app = FailingApp(real)
        val model = SelectionModel(app, scope)
        model.toggle(pins)
        model.setPickerOpen(true)
        assertEquals(listOf("sewing"), model.state.await { it.tagNames != null }.tagNames)
        app.failing = true
        model.write { addNewTag("red skirt") }
        val failed = model.state.await { it.writeFailed }
        assertEquals(1, failed.failures)
        app.failing = false
        model.write { addNewTag("red skirt") }
        model.state.await { !it.writeFailed }
        withTimeout(5_000) { while (real.inventory.tagsOf(pins).none { it.name == "red skirt" }) delay(20) }
        app.failing = true
        model.write { addNewTag("blue") }
        assertEquals(2, model.state.await { it.writeFailed }.failures)
        app.failing = false
        model.toggle(pins)
        assertFalse(model.state.value.writeFailed)
    }

    /** The failure ends on its own after the undo bar's time, as the undo bar does. */
    @Test
    fun aFailedWriteEndsOnTime() = withApp { real, scope ->
        val pins = real.inventory.addItem("pins")
        val app = FailingApp(real)
        val model = SelectionModel(app, scope, undoMillis = { 300 })
        model.toggle(pins)
        app.failing = true
        model.write { addNewTag("red skirt") }
        model.state.await { it.writeFailed }
        model.state.await { !it.writeFailed }
    }

    /**
     * Every tag's name and the matches' paths are read only while the add picker is open; a sub-tag's row reads
     * "sewing › buttons".
     */
    @Test
    fun namesAndPathsOnlyWhileThePickerIsOpen() = withApp { app, scope ->
        val sewing = app.inventory.addTag("sewing")
        val buttons = app.inventory.addTag("buttons", parentId = sewing)
        val model = SelectionModel(app, scope)
        model.setPickText("butt")
        // The same read as the matches: closed, it reads no names and no paths.
        val closed = model.state.await { it.pickMatches.isNotEmpty() }
        assertTrue(closed.tagNames == null && closed.pickLabels.isEmpty())
        model.setPickerOpen(true)
        val open = model.state.await { it.pickLabels.isNotEmpty() }
        assertEquals(mapOf(buttons to "sewing › buttons"), open.pickLabels)
        // The add picker makes top-level tags: only the top-level names count as taken.
        assertEquals(listOf("sewing"), open.tagNames)
        model.setPickerOpen(false)
        model.state.await { it.tagNames == null && it.pickLabels.isEmpty() }
    }

    /**
     * A name is refused only among siblings, and the picker makes a top-level tag: a sub-tag of the name is not reused
     * (a new top-level tag is made), a top-level one is.
     */
    @Test
    fun aNewTagReusesOnlyATopLevelTag() = withApp { app, scope ->
        val sewing = app.inventory.addTag("sewing")
        val sub = app.inventory.addTag("buttons", parentId = sewing)
        val pins = app.inventory.addItem("pins")
        val model = SelectionModel(app, scope)
        model.toggle(pins)
        val top = model.addNewTag("buttons")
        assertTrue(top != sub)
        assertEquals(null, app.inventory.getTag(top)?.parentId)
        assertEquals(listOf(top), app.inventory.tagsOf(pins).map { it.id })
        assertEquals(top, model.addNewTag(" Buttons"))
        assertEquals(3, app.inventory.tags().size)
        assertEquals(null, tagNamed(app.inventory.tags().filter { it.id != top }, "buttons"))
    }

    /** The Remove picker's rows show paths too: the selected items' tags are labelled while a picker is open. */
    @Test
    fun theSelectedItemsTagsHavePaths() = withApp { app, scope ->
        val sewing = app.inventory.addTag("sewing")
        val buttons = app.inventory.addTag("buttons", parentId = sewing)
        val pins = app.inventory.addItem("pins")
        app.inventory.tag(listOf(pins), buttons)
        val model = SelectionModel(app, scope)
        model.toggle(pins)
        model.setPickerOpen(true)
        assertEquals("sewing › buttons", model.state.await { buttons in it.pickLabels }.pickLabels[buttons])
    }

    /** A names read that fails while a picker is open is tried again shortly, with no change to read for. */
    @Test
    fun aFailedNamesReadIsTriedAgain() = withApp { real, scope ->
        real.inventory.addTag("sewing")
        val app = FailingApp(real)
        val model = SelectionModel(app, scope)
        model.state.await { it.tagNames == null }
        app.failing = true
        model.setPickerOpen(true)
        app.awaitFailure()
        assertEquals(null, model.state.value.tagNames)
        app.failing = false
        assertEquals(listOf("sewing"), model.state.await { it.tagNames != null }.tagNames)
    }

    /** A new tag named as one that exists (one made since the picker read the names) puts that tag on: one name, one tag. */
    @Test
    fun aNewTagWithATakenNameUsesThatTag() = withApp { app, scope ->
        val sewing = app.inventory.addTag("sewing")
        val pins = app.inventory.addItem("pins")
        val model = SelectionModel(app, scope)
        model.toggle(pins)
        assertEquals(sewing, model.addNewTag(" Sewing"))
        assertEquals(1, app.inventory.tags().size)
        assertEquals(listOf(sewing), app.inventory.tagsOf(pins).map { it.id })
    }

    @Test
    fun removeTagFromSelected() = withApp { app, scope ->
        val sewing = app.inventory.addTag("sewing")
        val ids = listOf("fabric scissors", "pins", "thread spool", "zip").map { app.inventory.addItem(it) }
        app.inventory.tag(ids, sewing)
        val model = SelectionModel(app, scope)
        model.toggle(ids[0])
        model.toggle(ids[1])
        model.state.await { it.tagCounts.singleOrNull()?.items == 2 }

        model.removeTag(sewing)

        assertEquals(setOf(ids[2], ids[3]), app.inventory.itemsWith(sewing).map { it.id }.toSet())
        val removal = model.state.value.lastRemoval
        assertEquals(sewing, removal?.tagId)
        assertEquals(setOf(ids[0], ids[1]), removal?.itemIds?.toSet())
        // A real change: the counts had the tag on both, and now on none.
        assertTrue(model.state.await { it.tagCounts.isEmpty() }.tagCounts.isEmpty())
        // The next action ends the chance to undo.
        model.toggle(ids[2])
        assertNull(model.state.value.lastRemoval)
    }

    @Test
    fun tagCountsShowSomeOrAll() = withApp { app, scope ->
        val sewing = app.inventory.addTag("sewing")
        val red = app.inventory.addTag("red skirt", sewing)
        val pins = app.inventory.addItem("pins")
        val zip = app.inventory.addItem("zip")
        app.inventory.tag(listOf(pins, zip), sewing)
        app.inventory.tag(listOf(pins), red)
        val model = SelectionModel(app, scope)

        model.toggle(pins)
        model.toggle(zip)

        val state = model.state.await { it.selected == setOf(pins, zip) && it.tagCounts.size == 2 }
        assertEquals(listOf("sewing" to 2, "red skirt" to 1), state.tagCounts.map { it.tag.name to it.items })
    }

    @Test
    fun addingATagSomeAlreadyHaveMakesNoDuplicate() = withApp { app, scope ->
        val sewing = app.inventory.addTag("sewing")
        val pins = app.inventory.addItem("pins")
        val zip = app.inventory.addItem("zip")
        app.inventory.tag(listOf(pins), sewing)
        val model = SelectionModel(app, scope)
        model.selectAll(listOf(pins, zip))

        model.addTag(sewing)

        assertEquals(listOf(sewing), app.inventory.tagsOf(pins).map { it.id })
        assertEquals(listOf(sewing), app.inventory.tagsOf(zip).map { it.id })
        val counts = model.state.await { it.tagCounts.singleOrNull()?.items == 2 }.tagCounts
        assertEquals(listOf(sewing to 2), counts.map { it.tag.id to it.items })
    }

    /** R05 at scale: one call, one write, so one batch of outbox rows (one per new link). */
    @Test
    fun bulkTagThousandItemsInOneWrite() = withApp { app, scope ->
        val ids = (1..1000).map { app.inventory.addItem("item $it") }
        val sewing = app.inventory.addTag("sewing")
        val model = SelectionModel(app, scope)
        model.selectAll(ids)
        val queued = app.pendingExport()
        val commits = AtomicInteger()
        val watch = scope.launch { app.changes(ITEM_TAG).collect { commits.incrementAndGet() } }
        withTimeout(5_000) { while (commits.get() < 1) delay(10) } // the emission at start

        model.addTag(sewing)

        withTimeout(5_000) { while (commits.get() < 2) delay(10) }
        delay(500)
        watch.cancel()
        assertEquals(2, commits.get(), "one commit to the links after the first emission")
        assertEquals(queued + 1000, app.pendingExport())
        assertEquals(ids.toSet(), app.inventory.itemsWith(sewing).map { it.id }.toSet())
        val state = model.state.await { it.tagCounts.singleOrNull()?.items == 1000 }
        assertEquals(listOf(TagCount(app.inventory.getTag(sewing)!!, 1000)), state.tagCounts)
    }

    /** Record decision 3: the selection is kept when the search changes; "Select all" adds what is shown. */
    @Test
    fun selectionAcrossANewQueryFollowsTheRecord() = withApp { app, scope ->
        val pins = app.inventory.addItem("pins")
        val zip = app.inventory.addItem("zip")
        val zipBag = app.inventory.addItem("zip bag")
        app.inventory.addItem("buttons")
        val search = SearchModel(app, scope)
        search.selection.toggle(pins)

        search.setText("zip")
        val shown = search.state.await { it.results.size == 2 }.results.map { it.id }
        assertEquals(setOf(pins), search.selection.state.value.selected)

        search.selection.selectAll(shown)
        assertEquals(setOf(pins, zip, zipBag), search.selection.state.value.selected)
    }

    @Test
    fun deletedItemLeavesTheSelection() = withApp { app, scope ->
        val pins = app.inventory.addItem("pins")
        val zip = app.inventory.addItem("zip")
        val model = SelectionModel(app, scope)
        model.selectAll(listOf(pins, zip))

        app.inventory.deleteItem(pins)

        assertEquals(setOf(zip), model.state.await { it.selected == setOf(zip) }.selected)
    }

    /** Record decision 6: Undo puts the tag back on exactly the selected items that carried it. */
    @Test
    fun undoRemovalRestoresExactlyThoseItems() = withApp { app, scope ->
        val sewing = app.inventory.addTag("sewing")
        val scissors = app.inventory.addItem("fabric scissors")
        val pins = app.inventory.addItem("pins")
        val spool = app.inventory.addItem("thread spool")
        val zip = app.inventory.addItem("zip")
        app.inventory.tag(listOf(scissors, pins, spool), sewing)
        val model = SelectionModel(app, scope)
        model.selectAll(listOf(scissors, pins, zip))

        model.removeTag(sewing)
        assertEquals(setOf(scissors, pins), model.state.value.lastRemoval?.itemIds?.toSet())
        assertEquals(listOf(spool), app.inventory.itemsWith(sewing).map { it.id })

        model.undoRemoval()

        assertEquals(setOf(scissors, pins, spool), app.inventory.itemsWith(sewing).map { it.id }.toSet())
        assertTrue(app.inventory.tagsOf(zip).isEmpty())
        assertNull(model.state.value.lastRemoval)
    }

    /** Remove and Undo touch the accepted tags the list counts; a suggestion stays a suggestion. */
    @Test
    fun removeAndUndoUseAcceptedLinksOnly() = withApp { app, scope ->
        val sewing = app.inventory.addTag("sewing")
        val pins = app.inventory.addItem("pins")
        val zip = app.inventory.addItem("zip")
        app.inventory.tag(listOf(pins), sewing)
        app.inventory.suggestTag(zip, "sewing")
        val model = SelectionModel(app, scope)
        model.selectAll(listOf(pins, zip))

        model.removeTag(sewing)
        assertEquals(listOf(pins), model.state.value.lastRemoval?.itemIds)
        assertTrue(app.inventory.isSuggested(zip, sewing), "the suggestion is left alone")

        model.undoRemoval()
        assertTrue(app.inventory.tagsOf(pins).any { it.id == sewing })
        assertTrue(app.inventory.isSuggested(zip, sewing), "Undo does not accept the suggestion")
    }

    /** A suggestion of the tag made after the removal does not stop Undo: the item gets the tag back, accepted. */
    @Test
    fun undoPutsTheTagBackOverASuggestionMadeMeanwhile() = withApp { app, scope ->
        val sewing = app.inventory.addTag("sewing")
        val pins = app.inventory.addItem("pins")
        val zip = app.inventory.addItem("zip")
        app.inventory.tag(listOf(pins, zip), sewing)
        val model = SelectionModel(app, scope)
        model.selectAll(listOf(pins, zip))
        model.removeTag(sewing)

        app.inventory.suggestTag(pins, "sewing")
        model.undoRemoval()

        assertFalse(app.inventory.isSuggested(pins, sewing), "accepted again")
        assertEquals(setOf(pins, zip), app.inventory.tagsOfItems(listOf(pins, zip)).filterValues { tags -> tags.any { it.id == sewing } }.keys)
    }

    /** Nothing was removed, so there is nothing to undo. */
    @Test
    fun removeTagWithNoCarriersLeavesNoUndo() = withApp { app, scope ->
        val sewing = app.inventory.addTag("sewing")
        val garden = app.inventory.addTag("garden")
        val pins = app.inventory.addItem("pins")
        app.inventory.tag(listOf(pins), sewing)
        val model = SelectionModel(app, scope)
        model.toggle(pins)
        model.removeTag(sewing)
        assertEquals(sewing, model.state.value.lastRemoval?.tagId)

        model.removeTag(garden)

        assertNull(model.state.value.lastRemoval)
    }

    /** search.md S7: the bar counts the selected items that did not have the tag, and Undo takes it off exactly those. */
    @Test
    fun undoAdditionTakesTheTagOffExactlyThoseItems() = withApp { app, scope ->
        val red = app.inventory.addTag("red")
        val (scarf, coat, hat, glove) = listOf("scarf", "coat", "hat", "glove").map { app.inventory.addItem(it) }
        app.inventory.tag(listOf(scarf, glove), red)
        val model = SelectionModel(app, scope)
        model.selectAll(listOf(scarf, coat, hat))

        model.addTag(red)

        val addition = model.state.value.lastAddition
        assertEquals(red to "red", addition?.let { it.tagId to it.tagName })
        assertEquals(setOf(coat, hat), addition?.itemIds?.toSet())
        assertTrue(model.canUndo)

        model.undoAddition()

        assertEquals(setOf(scarf, glove), app.inventory.itemsWith(red).map { it.id }.toSet())
        assertNull(model.state.value.lastAddition)
        assertEquals(setOf(scarf, coat, hat), model.state.value.selected, "the selection stays, as after a removal")
    }

    /** What another device or page changed meanwhile stays: Undo touches only the items this action gave the tag. */
    @Test
    fun undoAdditionLeavesWhatChangedMeanwhile() = withApp { app, scope ->
        val red = app.inventory.addTag("red")
        val (scarf, coat, hat, glove) = listOf("scarf", "coat", "hat", "glove").map { app.inventory.addItem(it) }
        val model = SelectionModel(app, scope)
        model.selectAll(listOf(scarf, coat, hat))
        model.addTag(red)
        assertEquals(setOf(scarf, coat, hat), model.state.value.lastAddition?.itemIds?.toSet())

        app.inventory.untag(listOf(scarf), red)
        app.inventory.tag(listOf(glove), red)
        app.inventory.trashItem(hat)
        model.undoAddition()

        assertEquals(listOf(glove), app.inventory.itemsWith(red).map { it.id })
        app.inventory.restoreFromTrash(hat)
        assertTrue(app.inventory.tagsOf(hat).isEmpty(), "taken off in the trash too")
    }

    /** The tag deleted meanwhile: Undo ends quietly. */
    @Test
    fun undoAdditionOfADeletedTagEndsQuietly() = withApp { app, scope ->
        val red = app.inventory.addTag("red")
        val coat = app.inventory.addItem("coat")
        val model = SelectionModel(app, scope)
        model.toggle(coat)
        model.addTag(red)
        assertEquals(listOf(coat), model.state.value.lastAddition?.itemIds)

        app.inventory.deleteTag(red)
        model.undoAddition()

        assertNull(model.state.value.lastAddition)
        assertTrue(app.inventory.tagsOf(coat).isEmpty())
    }

    /** A tag made in the picker has the same Undo: it comes off the items, and stays a tag. */
    @Test
    fun aNewTagsAdditionIsUndone() = withApp { app, scope ->
        val ids = listOf("scarf", "coat").map { app.inventory.addItem(it) }
        val model = SelectionModel(app, scope)
        model.selectAll(ids)

        val red = model.addNewTag(" red")

        val addition = model.state.value.lastAddition
        assertEquals("red", addition?.tagName)
        assertEquals(ids.toSet(), addition?.itemIds?.toSet())
        model.undoAddition()
        assertTrue(app.inventory.itemsWith(red).isEmpty())
        assertEquals(listOf(red), app.inventory.tags().map { it.id })
    }

    /** Every selected item had the tag: nothing changed, so no bar, and an older one ends, as after a removal of none. */
    @Test
    fun addTagThatAllHaveLeavesNoUndo() = withApp { app, scope ->
        val red = app.inventory.addTag("red")
        val wool = app.inventory.addTag("wool")
        val coat = app.inventory.addItem("coat")
        app.inventory.tag(listOf(coat), red)
        val model = SelectionModel(app, scope)
        model.toggle(coat)
        model.addTag(wool)
        assertEquals(wool, model.state.value.lastAddition?.tagId)

        model.addTag(red)

        assertNull(model.state.value.lastAddition)
        assertFalse(model.canUndo)
    }

    /** The bar ends on time, at the next action, and for a removal, whose Undo is then the one offered. */
    @Test
    fun anAdditionsUndoEndsAsARemovals() = withApp { app, scope ->
        val red = app.inventory.addTag("red")
        val (coat, hat) = listOf("coat", "hat").map { app.inventory.addItem(it) }
        val model = SelectionModel(app, scope, undoMillis = { 2_000 })
        model.toggle(coat)
        model.addTag(red)
        assertEquals(red, model.state.value.lastAddition?.tagId)
        model.toggle(hat)
        assertNull(model.state.value.lastAddition)

        model.addTag(red)
        assertEquals(listOf(hat), model.state.value.lastAddition?.itemIds)
        model.removeTag(red)
        assertNull(model.state.value.lastAddition)
        assertEquals(red, model.state.value.lastRemoval?.tagId)

        model.addTag(red)
        assertNull(model.state.value.lastRemoval)
        assertEquals(red, model.state.value.lastAddition?.tagId)
        model.state.await { it.lastAddition == null }
    }

    /** An item deleted a moment before "Add tag" does not stop the others being tagged. */
    @Test
    fun addTagSkipsAnItemDeletedMomentsEarlier() = withApp { app, scope ->
        val sewing = app.inventory.addTag("sewing")
        val pins = app.inventory.addItem("pins")
        val zip = app.inventory.addItem("zip")
        val model = SelectionModel(app, scope)
        model.selectAll(listOf(pins, zip))

        app.inventory.deleteItem(pins)
        model.addTag(sewing)

        assertEquals(listOf(zip), app.inventory.itemsWith(sewing).map { it.id })
        assertEquals(setOf(zip), model.state.await { it.selected == setOf(zip) }.selected)
    }

    /** The picker's own type-ahead: the matching tags, each with how many selected items carry it. */
    @Test
    fun pickTextMatchesTagsWithSelectedCounts() = withApp { app, scope ->
        val sewing = app.inventory.addTag("sewing")
        val red = app.inventory.addTag("red skirt", sewing)
        app.inventory.addTag("garden")
        val pins = app.inventory.addItem("pins")
        val zip = app.inventory.addItem("zip")
        app.inventory.tag(listOf(pins), red)
        val model = SelectionModel(app, scope)
        model.selectAll(listOf(pins, zip))

        model.setPickText("red")
        val red1 = model.state.await { it.pickMatches.isNotEmpty() }.pickMatches
        assertEquals(listOf(red to 1), red1.map { it.tag.id to it.items })

        model.setPickText("se")
        val se = model.state.await { s -> s.pickMatches.map { it.tag.id } == listOf(sewing) }.pickMatches
        assertEquals(listOf(0), se.map { it.items }, "no selected item carries sewing itself")
    }

    /** A read that fails keeps the last state, and the next change reads again. */
    @Test
    fun aFailedRefreshKeepsTheLastStateAndRecovers() = withApp { real, scope ->
        val app = FailingApp(real)
        val sewing = real.inventory.addTag("sewing")
        val pins = real.inventory.addItem("pins")
        val model = SelectionModel(app, scope)
        model.toggle(pins)
        model.state.await { it.selected == setOf(pins) }

        app.failing = true
        real.inventory.tag(listOf(pins), sewing)
        app.awaitFailure()
        assertTrue(model.state.value.tagCounts.isEmpty())

        app.failing = false
        real.inventory.rename(pins, "glass pins")
        assertEquals(1, model.state.await { it.tagCounts.isNotEmpty() }.tagCounts.single().items)
    }

    /** Decision 6, kept in the model so it holds across screens: the tag's name, and the end after its time. */
    @Test
    fun removalKeepsTheTagNameAndEndsAfterItsTime() = withApp { app, scope ->
        val sewing = app.inventory.addTag("sewing")
        val ids = listOf("fabric scissors", "pins").map { app.inventory.addItem(it) }
        app.inventory.tag(ids, sewing)
        // A time well past the check below, so a slow machine cannot reach it first.
        val model = SelectionModel(app, scope, undoMillis = { 2_000 })
        ids.forEach(model::toggle)

        model.removeTag(sewing)

        assertEquals("sewing", model.state.value.lastRemoval?.tagName)
        // Still there before its time runs out.
        delay(100)
        assertEquals("sewing", model.state.value.lastRemoval?.tagName)
        assertNull(model.state.await { it.lastRemoval == null }.lastRemoval)
    }

    /** The tag writes run in the model's scope, so they finish even when the screen that asked has gone. */
    @Test
    fun aWriteAskedForFinishesInTheModelsScope() = withApp { app, scope ->
        val ids = listOf("fabric scissors", "pins").map { app.inventory.addItem(it) }
        val model = SelectionModel(app, scope)
        ids.forEach(model::toggle)
        model.write { addNewTag("red skirt") }
        withTimeout(5_000) {
            while (app.inventory.tags().none { it.name == "red skirt" }) delay(20)
        }
    }

    /** The Add picker with nothing typed lists every tag, by path (phone walk, 2026-12-06), each with its count. */
    @Test
    fun anOpenPickerListsEveryTagBeforeTyping() = withApp { app, scope ->
        val pins = app.inventory.addItem("Pins")
        val sewing = app.inventory.addTag("sewing")
        val red = app.inventory.addTag("red skirt", parentId = sewing)
        app.inventory.addTag("cleaning")
        app.inventory.tag(listOf(pins), red)
        val model = SelectionModel(app, scope)
        model.toggle(pins)
        assertTrue(model.state.await { it.tagCounts.isNotEmpty() }.pickMatches.isEmpty())

        model.setPickerOpen(true)
        val open = model.state.await { it.pickMatches.size == 3 }
        assertEquals(listOf("cleaning", "sewing", "sewing › red skirt"), open.pickMatches.map { open.pickLabels[it.tag.id] })
        assertEquals(listOf(0, 0, 1), open.pickMatches.map { it.items })

        model.setPickText("clea")
        assertEquals(listOf("cleaning"), model.state.await { it.pickMatches.size == 1 }.pickMatches.map { it.tag.name })
    }

    /** Back clears a selection with Undo (owner, 2026-12-06): Undo brings it back; the next action ends the chance. */
    @Test
    fun backClearsTheSelectionWithUndo() = withApp { app, scope ->
        val ids = listOf("Pins", "Zip", "Thread").map { app.inventory.addItem(it) }
        val model = SelectionModel(app, scope)
        ids.forEach(model::toggle)

        model.clearWithUndo()
        assertTrue(model.state.value.selected.isEmpty())
        assertEquals(ids.toSet(), model.state.value.lastCleared)
        model.undoClear()
        assertEquals(ids.toSet(), model.state.value.selected)
        assertNull(model.state.value.lastCleared)

        model.clearWithUndo()
        model.toggle(ids[0])
        assertNull(model.state.value.lastCleared)
        model.undoClear()
        assertEquals(setOf(ids[0]), model.state.value.selected)
    }

    /** The chance to undo a clear ends after the undo bar's time. */
    @Test
    fun theUndoOfAClearEndsOnTime() = withApp { app, scope ->
        val pins = app.inventory.addItem("Pins")
        val model = SelectionModel(app, scope, undoMillis = { 300 })
        model.toggle(pins)
        model.clearWithUndo()
        model.state.await { it.lastCleared == null }
        assertTrue(model.state.value.selected.isEmpty())
    }

    /** search.md S2, R11's move part: the selected items go to one place in one action; Undo puts each back. */
    @Test
    fun moveSelectedItemsAndUndo() = withApp { app, scope ->
        val inv = app.inventory
        val wardrobe = inv.addPlace("Wardrobe")
        val shelf = inv.addPlace("Shelf 3")
        val coat = inv.addItem("winter coat")
        val scarf = inv.addItem("wool scarf")
        val loose = inv.addItem("gloves")
        inv.moveItems(listOf(coat, scarf), wardrobe)
        val model = SelectionModel(app, scope, undoMillis = { 2_000 })
        listOf(coat, scarf, loose).forEach(model::toggle)

        model.moveTo(shelf)

        listOf(coat, scarf, loose).forEach { assertEquals(shelf, inv.getItem(it)?.placeId) }
        val moved = model.state.value
        assertTrue(moved.selected.isEmpty())
        assertEquals("Shelf 3", moved.lastMove?.placeName)
        model.undoMove()
        assertEquals(wardrobe, inv.getItem(coat)?.placeId)
        assertEquals(wardrobe, inv.getItem(scarf)?.placeId)
        assertNull(inv.getItem(loose)?.placeId)
        assertNull(model.state.value.lastMove)
    }

    private suspend fun AppData.photo(itemId: String?, placeId: String?, seed: Int) =
        photos.add(itemId, placeId, ByteSource { bytesInput(ByteArray(3000) { b -> (b * seed).toByte() }) })

    /**
     * search.md S3: once Undo's time is over, one question about the photos of the places the items left and entered, not
     * about the items' own; "Retake them" flags those places.
     */
    @Test
    fun thePhotoQuestionAfterABulkMove() = withApp { app, scope ->
        val inv = app.inventory
        val cabinet = inv.addPlace("Cabinet")
        val shelf = inv.addPlace("Shelf")
        val box = inv.addPlace("Box") // no photo
        app.photo(null, cabinet, 3)
        app.photo(null, shelf, 5)
        val sponges = inv.addItem("Sponges", shelf)
        val remover = inv.addItem("Scale remover", box)
        val gloves = inv.addItem("Rubber gloves")
        app.photo(sponges, null, 7)
        val model = SelectionModel(app, scope, undoMillis = { 300 })
        listOf(sponges, remover, gloves).forEach(model::toggle)
        model.moveTo(cabinet)
        assertNull(model.state.value.photoAsk)

        val ask = model.state.await { it.photoAsk != null }.photoAsk!!
        assertEquals(listOf("Cabinet", "Shelf"), ask.names)
        model.answerPhotos(outdated = true)
        assertTrue(inv.getPlace(cabinet)!!.photoOutdated)
        assertTrue(inv.getPlace(shelf)!!.photoOutdated)
        assertFalse(inv.getPlace(box)!!.photoOutdated)
        assertFalse(inv.getItem(sponges)!!.photoOutdated)
        assertNull(model.state.value.photoAsk)
    }

    /** No place with a photo, no question, whatever the items have; nor for items that were in that place already. */
    @Test
    fun noPhotoQuestionWithoutPlacePhotosOrWithoutAMove() = withApp { app, scope ->
        val inv = app.inventory
        val shelf = inv.addPlace("Shelf")
        val closet = inv.addPlace("Closet")
        app.photo(null, closet, 5)
        val pins = inv.addItem("pins")
        app.photo(pins, null, 7)
        val scarf = inv.addItem("Scarf", closet)
        val model = SelectionModel(app, scope, undoMillis = { 200 })
        model.toggle(pins)
        model.moveTo(shelf)
        model.state.await { it.lastMove == null }
        model.toggle(scarf)
        model.moveTo(closet)
        model.state.await { it.lastMove == null }
        delay(300)
        assertNull(model.state.value.photoAsk)
    }

    /** An undone move asks nothing. */
    @Test
    fun anUndoneMoveAsksNothing() = withApp { app, scope ->
        val inv = app.inventory
        val shelf = inv.addPlace("Shelf")
        app.photo(null, shelf, 5)
        val model = SelectionModel(app, scope, undoMillis = { 200 })
        model.toggle(inv.addItem("pins"))
        model.moveTo(shelf)
        model.undoMove()
        delay(500)
        assertNull(model.state.value.photoAsk)
    }

    /** search.md S3: a question still unanswered when a second move ends asks about both moves' places together. */
    @Test
    fun anUnansweredPhotoQuestionTakesInTheNextMove() = withApp { app, scope ->
        val inv = app.inventory
        val shelf = inv.addPlace("Shelf")
        val box = inv.addPlace("Box")
        app.photo(null, shelf, 3)
        app.photo(null, box, 5)
        val sponges = inv.addItem("Sponges")
        val gloves = inv.addItem("Rubber gloves")
        val model = SelectionModel(app, scope, undoMillis = { 200 })
        model.toggle(sponges)
        model.moveTo(shelf)
        model.state.await { it.photoAsk != null }
        model.toggle(gloves)
        model.moveTo(box)
        val ask = model.state.await { it.photoAsk?.placeIds?.size == 2 }.photoAsk!!
        assertEquals(listOf("Box", "Shelf"), ask.names)
    }

    /** ✕ closes the question with no flag raised; a photo asked about is not asked about again until Search was left. */
    @Test
    fun aClosedPhotoQuestionComesBackOnlyInANewVisit() = withApp { app, scope ->
        val inv = app.inventory
        val shelf = inv.addPlace("Shelf")
        app.photo(null, shelf, 3)
        val model = SelectionModel(app, scope, undoMillis = { 200 })
        model.toggle(inv.addItem("Sponges"))
        model.moveTo(shelf)
        model.state.await { it.photoAsk != null }
        model.closePhotoQuestion()
        model.state.await { it.photoAsk == null }
        assertFalse(inv.getPlace(shelf)!!.photoOutdated)

        model.toggle(inv.addItem("Gloves"))
        model.moveTo(shelf)
        model.state.await { it.lastMove == null }
        delay(300)
        assertNull(model.state.value.photoAsk)

        model.backInSearch()
        model.toggle(inv.addItem("Cloths"))
        model.moveTo(shelf)
        model.state.await { it.photoAsk != null }
    }

    /** An open question drops a place that gets a new photo: it shows what is in it now. */
    @Test
    fun aNewPhotoLeavesTheQuestion() = withApp { app, scope ->
        val inv = app.inventory
        val shelf = inv.addPlace("Shelf")
        val box = inv.addPlace("Box")
        app.photo(null, shelf, 3)
        app.photo(null, box, 5)
        val model = SelectionModel(app, scope, undoMillis = { 200 })
        model.toggle(inv.addItem("Sponges", box))
        model.moveTo(shelf)
        model.state.await { it.photoAsk?.names == listOf("Box", "Shelf") }
        app.photo(null, box, 7)
        model.state.await { it.photoAsk?.names == listOf("Shelf") }
        app.photo(null, shelf, 9)
        model.state.await { it.photoAsk == null }
    }

    /** R30: Undo of a move takes the item out again when it was taken out; one whose old place went stays where it is. */
    @Test
    fun undoOfAMovePutsBackTakenOut() = withApp { app, scope ->
        val inv = app.inventory
        val garage = inv.addPlace("Garage")
        val attic = inv.addPlace("Attic")
        val shelf = inv.addPlace("Shelf")
        val drill = inv.addItem("Drill", garage)
        val saw = inv.addItem("Saw", attic)
        inv.setAway(drill, true)
        val model = SelectionModel(app, scope, undoMillis = { 60_000 })
        listOf(drill, saw).forEach(model::toggle)
        model.moveTo(shelf)
        inv.deletePlace(attic)

        model.undoMove()

        assertEquals(garage, inv.getItem(drill)?.placeId)
        assertEquals(true, inv.getItem(drill)?.away)
        assertEquals(shelf, inv.getItem(saw)?.placeId)
    }

    /** R31: a place whose photo is marked outdated already is not asked about. */
    @Test
    fun aPhotoAlreadyOutdatedIsNotAskedAbout() = withApp { app, scope ->
        val inv = app.inventory
        val shelf = inv.addPlace("Shelf")
        val box = inv.addPlace("Box")
        app.photo(null, shelf, 3)
        app.photo(null, box, 5)
        inv.setPhotoOutdated(shelf, true)
        val model = SelectionModel(app, scope, undoMillis = { 200 })
        model.toggle(inv.addItem("Sponges", box))
        model.moveTo(shelf)
        assertEquals(listOf("Box"), model.state.await { it.photoAsk != null }.photoAsk!!.names)
    }

    /** A read that fails as a move's Undo ends asks nothing; uncaught, it would end the phone's app. */
    @Test
    fun aFailedReadAfterAMoveAsksNothing() = withApp { real, _ ->
        val inv = real.inventory
        val shelf = inv.addPlace("Shelf")
        val pins = inv.addItem("Pins")
        val app = FailingApp(real)
        val uncaught = java.util.Collections.synchronizedList(mutableListOf<Throwable>())
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default + CoroutineExceptionHandler { _, e -> uncaught += e })
        try {
            val model = SelectionModel(app, scope, undoMillis = { 60_000 })
            model.toggle(pins)
            model.moveTo(shelf)
            delay(300) // the reads the move itself caused are over
            app.failing = true
            model.undoClear() // nothing to bring back: changes nothing
            model.clear() // the next action ends Undo, and the question is read for
            app.awaitFailure()
            delay(300)
            assertEquals(emptyList(), uncaught.toList())
            assertNull(model.state.value.photoAsk)
        } finally {
            scope.coroutineContext.job.cancelAndJoin()
        }
    }

    /** As the Item page's picker: a pick what is typed has taken off the list is dropped. */
    @Test
    fun aPickNotListedAnyMoreIsDropped() = withApp { app, scope ->
        val cellar = app.inventory.addPlace("Cellar")
        val garage = app.inventory.addPlace("Garage")
        val pins = app.inventory.addItem("Pins")
        val m = SelectionModel(app, scope)
        m.toggle(pins)
        m.openMove()
        m.state.await { it.moveRows.size == 2 }
        m.pickMove(cellar)
        m.setMoveText("gar")
        assertNull(m.state.await { s -> s.moveRows.map { it.place.id } == listOf(garage) }.movePick)
        m.confirmMove()
        assertNull(app.inventory.getItem(pins)?.placeId)
    }

    /** Typing in the move picker filters the places read as it opened: no keystroke asks the database again. */
    @Test
    fun typingInTheMovePickerReadsNothing() = withApp { app, scope ->
        val inv = app.inventory
        val cellar = inv.addPlace("Cellar")
        inv.addPlace("Garage")
        val pins = inv.addItem("Pins")
        val hooked = HookedApp(app)
        val m = SelectionModel(hooked, scope)
        m.toggle(pins)
        m.openMove()
        m.state.await { it.moveRows.size == 2 }
        // The selection is read as well, and the places again after it: all of that ends first.
        var read = -1
        while (read != hooked.uses.get()) {
            read = hooked.uses.get()
            delay(500)
        }

        m.setMoveText("cel")
        m.state.await { s -> s.moveRows.map { it.place.id } == listOf(cellar) }
        delay(100)
        assertEquals(read, hooked.uses.get(), "reads while typing")

        // A place that comes in meanwhile (a sync) is listed as it lands.
        m.setMoveText("")
        inv.addPlace("Attic")
        m.state.await { it.moveRows.size == 3 }
    }

    /** The picker drawn anew while it is open (the phone's theme changed) follows the places again, and keeps its pick. */
    @Test
    fun theMovePickerDrawnAgainFollowsPlacesAgain() = withApp { app, scope ->
        val cellar = app.inventory.addPlace("Cellar")
        val pins = app.inventory.addItem("Pins")
        val m = SelectionModel(app, scope)
        m.toggle(pins)
        m.openMove()
        m.state.await { it.moveRows.size == 1 }
        m.pickMove(cellar)
        m.closeMove()
        m.followMove()
        delay(200)
        app.inventory.addPlace("Attic")
        m.state.await { it.moveRows.size == 2 }
        assertEquals(cellar, m.state.value.movePick)
    }

    /** A read still under way as the picker closes does not start following the places again. */
    @Test
    fun aMovePickerClosedWhileItReadsFollowsNothing() = withApp { real, scope ->
        real.inventory.addPlace("Cellar")
        val pins = real.inventory.addItem("Pins")
        val app = GatedApp(real)
        val m = SelectionModel(app, scope)
        m.toggle(pins)
        delay(300) // the reads the selection caused are over
        val gate = GatedApp.Gate(fail = false)
        app.gate = gate
        m.openMove()
        gate.awaitEntered()
        m.closeMove()
        app.gate = null
        gate.open.countDown()
        delay(300)
        real.inventory.addPlace("Attic")
        delay(300)
        assertTrue(m.state.value.moveRows.none { it.place.name == "Attic" }, "the places were read for a closed picker")
    }

    /** search.md S2: the last places used on this device, while nothing is typed; with no place at all, that is known once read. */
    @Test
    fun theMovePickerOffersTheLastPlacesUsed() = withApp { app, scope ->
        val inv = app.inventory
        val pins = inv.addItem("Pins")
        val m = SelectionModel(app, scope)
        m.toggle(pins)
        assertFalse(m.state.value.moveNone)
        m.openMove()
        m.state.await { it.moveNone }
        m.closeMove()

        val home = inv.addPlace("Home", isSite = true)
        val used = listOf("Attic", "Box", "Cellar", "Drawer").map { inv.addPlace(it, home) }
        for (place in used) inv.placeItem(inv.addItem("thing"), place)
        m.openMove()
        val s = m.state.await { it.moveRecent.size == 3 && it.moveRows.size == 5 }
        assertFalse(s.moveNone)
        assertEquals(listOf("Home › Drawer", "Home › Cellar", "Home › Box"), s.moveRecent.map { it.label })
        m.setMoveText("att")
        assertTrue(m.state.await { it.moveRows.size == 1 }.moveRecent.isEmpty())
    }

    /** place.md decision 7: a new place from the picker is made once and picked; one not saved says so, and can be tried again. */
    @Test
    fun aNewPlaceFromTheMovePicker() = withApp { real, scope ->
        val pins = real.inventory.addItem("Pins")
        val app = FailingApp(real)
        val m = SelectionModel(app, scope)
        m.toggle(pins)
        m.openMove()
        m.state.await { it.moveNone }
        m.setMoveText(" Attic ")
        assertEquals("Attic", m.state.value.moveNew)
        app.failing = true
        m.write { newMovePlace() }
        assertTrue(m.state.await { it.writeFailed }.moveFailed)
        app.failing = false
        m.write { newMovePlace() }
        m.write { newMovePlace() }
        val s = m.state.await { it.movePick != null }
        val attic = real.inventory.places().single()
        assertEquals(attic.id, s.movePick)
        assertNull(s.moveNew)
        assertFalse(s.writeFailed)
        m.confirmMove()
        assertEquals(attic.id, real.inventory.getItem(pins)?.placeId)
    }
}
