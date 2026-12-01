package com.hazia.chatelaine.ui.quickadd

import com.hazia.chatelaine.data.SearchQuery
import com.hazia.chatelaine.ui.FailingApp
import com.hazia.chatelaine.ui.await
import com.hazia.chatelaine.ui.withApp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class QuickAddModelTest {

    /** R25, R29, R30: a name is enough; the item has no place, so it is in the inbox, and Search finds it. */
    @Test
    fun addByNameOnlyIsUnplaced() = withApp { app, scope ->
        val model = QuickAddModel(app, scope)
        val id = assertNotNull(model.add("scale remover"))
        val item = assertNotNull(app.inventory.getItem(id))
        assertEquals("scale remover", item.name)
        assertNull(item.placeId)
        assertEquals(listOf(id), app.inventory.search(SearchQuery("scale")).map { it.id })
        assertEquals(listOf(id), app.inventory.search(SearchQuery(unplacedOnly = true)).map { it.id })
        assertEquals(listOf(id), model.state.value.added.map { it.id })
    }

    @Test
    fun blankNameAddsNothing() = withApp { app, scope ->
        val model = QuickAddModel(app, scope)
        assertNull(model.add(""))
        assertNull(model.add("   "))
        assertEquals(emptyList(), app.inventory.items())
        assertEquals(emptyList(), model.state.value.added)
        assertNull(model.state.value.lastAdd)
    }

    @Test
    fun spacesAreTrimmed() = withApp { app, scope ->
        val model = QuickAddModel(app, scope)
        val id = assertNotNull(model.add("  pins  "))
        assertEquals("pins", app.inventory.getItem(id)!!.name)
    }

    /** R28: identical things may be separate items. */
    @Test
    fun sameNameTwiceMakesTwoItems() = withApp { app, scope ->
        val model = QuickAddModel(app, scope)
        val first = assertNotNull(model.add("Pins"))
        val second = assertNotNull(model.add("Pins"))
        assertNotEquals(first, second)
        assertEquals(2, app.inventory.items().size)
        // Newest first, and both say another item has their name.
        assertEquals(listOf(second, first), model.state.value.added.map { it.id })
        assertEquals(setOf(first, second), model.state.value.sameName)
    }

    /** Decision 4: names compare as Search does, ignoring case and outer spaces. */
    @Test
    fun sameNameIgnoresCaseAndSpaces() = withApp { app, scope ->
        app.inventory.addItem("Pins")
        val model = QuickAddModel(app, scope)
        val pins = assertNotNull(model.add("pins "))
        val thimble = assertNotNull(model.add("thimble"))
        assertEquals(setOf(pins), model.state.value.sameName)
        assertTrue(thimble !in model.state.value.sameName)
    }

    @Test
    fun enterClearsTheFieldAfterAnAdd() = withApp { app, scope ->
        val model = QuickAddModel(app, scope)
        model.setText("Thimble")
        assertNotNull(model.add())
        assertEquals("", model.state.value.text)
        assertEquals("Thimble", model.state.value.lastAdd?.name)
    }

    /** Decision 5: Undo deletes the item and drops its row. */
    @Test
    fun undoDeletesTheItemAndItsRow() = withApp { app, scope ->
        val model = QuickAddModel(app, scope)
        val pins = assertNotNull(model.add("Pins"))
        val thimble = assertNotNull(model.add("Thimble"))
        assertEquals(thimble, model.state.value.lastAdd?.id)
        model.undoLast()
        assertNull(app.inventory.getItem(thimble))
        assertNotNull(app.inventory.getItem(pins))
        assertEquals(listOf(pins), model.state.value.added.map { it.id })
        assertNull(model.state.value.lastAdd)
        // One undo per add: nothing more to take back.
        model.undoLast()
        assertNotNull(app.inventory.getItem(pins))
    }

    @Test
    fun undoEndsOnTimeOrWithTheNextAdd() = withApp { app, scope ->
        val model = QuickAddModel(app, scope, undoMillis = 300)
        val pins = assertNotNull(model.add("Pins"))
        assertEquals(pins, model.state.value.lastAdd?.id)
        val thimble = assertNotNull(model.add("Thimble"))
        // The next add brings its own.
        assertEquals(thimble, model.state.value.lastAdd?.id)
        model.state.await { it.lastAdd == null }
        assertEquals(2, model.state.value.added.size)
    }

    /** Decision 12: a failed save keeps the name in the field and reports it; Add tries again. */
    @Test
    fun aFailedSaveKeepsTheTextAndReportsTheName() = withApp { real, scope ->
        val app = FailingApp(real)
        val model = QuickAddModel(app, scope)
        model.setText("Thimble")
        app.failing = true
        assertNull(model.add())
        assertEquals("Thimble", model.state.value.text)
        assertEquals("Thimble", model.state.value.failedName)
        assertNull(model.state.value.lastAdd)

        app.failing = false
        val id = assertNotNull(model.add())
        assertNull(model.state.value.failedName)
        assertEquals("", model.state.value.text)
        assertEquals(listOf(id), model.state.value.added.map { it.id })
    }

    @Test
    fun anItemDeletedElsewhereLeavesTheList() = withApp { app, scope ->
        val model = QuickAddModel(app, scope)
        val pins = assertNotNull(model.add("Pins"))
        val thimble = assertNotNull(model.add("Thimble"))
        app.inventory.deleteItem(pins)
        model.state.await { s -> s.added.map { it.id } == listOf(thimble) }
    }
}
