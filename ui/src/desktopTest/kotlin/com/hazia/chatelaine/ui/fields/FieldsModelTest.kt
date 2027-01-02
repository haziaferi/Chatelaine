package com.hazia.chatelaine.ui.fields

import com.hazia.chatelaine.data.FieldInput
import com.hazia.chatelaine.data.FieldType
import com.hazia.chatelaine.data.Fields
import com.hazia.chatelaine.data.Presets
import com.hazia.chatelaine.data.app.AppData
import com.hazia.chatelaine.ui.FailingFields
import com.hazia.chatelaine.ui.HookedApp
import com.hazia.chatelaine.ui.SlowFields
import com.hazia.chatelaine.ui.await
import com.hazia.chatelaine.ui.i18n.EnStrings
import com.hazia.chatelaine.ui.i18n.ItStrings
import com.hazia.chatelaine.ui.i18n.Strings
import com.hazia.chatelaine.ui.withApp
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.CoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.plus
import kotlinx.coroutines.runBlocking

/** The Fields screen (docs/design/fields.md, R43–R46), through the model it draws. */
class FieldsModelTest {

    /** Decision 2: your own fields, then the Inventory presets; each row says what it is and where it goes. */
    @Test
    fun listsYoursThenInventory() = withApp { app, scope ->
        app.fields.ensureInventoryPresets()
        val inv = app.inventory
        val clothes = inv.addTag("clothes")
        val shirt = inv.addItem("Shirt")
        val brand = app.fields.define("Brand", FieldType.TEXT)
        app.fields.attachToTag(brand, clothes)
        app.fields.attachToItem(brand, shirt)

        val model = FieldsModel(app, scope).also { it.reads.shown() }
        val state = model.state.await { !it.loading && it.yours.isNotEmpty() }
        assertEquals(listOf("Brand"), state.yours.map { it.def.name })
        assertEquals(listOf("clothes"), state.yours[0].tags)
        assertEquals(1, state.yours[0].items)
        assertEquals(3, state.inventory.size)
        assertTrue(state.inventory.all { it.def.presetModule == Presets.INVENTORY })
    }

    /** Decision 3 and R43: a field of each type, made on a tag, on an item, on a place, with its settings. */
    @Test
    fun aNewFieldOfEachKindGoesWhereItWasMade() = withApp { app, scope ->
        val inv = app.inventory
        val pantry = inv.addTag("pantry")
        val rice = inv.addItem("Rice")
        val drawer = inv.addPlace("Drawer")
        val model = FieldsModel(app, scope).also { it.reads.shown() }
        model.state.await { !it.loading }

        // A choice list on a tag, several picks, blanks and repeats dropped.
        model.startNew()
        model.setDraftName("Shelf")
        model.pickType(FieldType.CHOICE)
        model.setDraftChoice(0, "Top")
        model.addDraftChoice()
        model.setDraftChoice(1, " top ")
        model.addDraftChoice()
        model.setDraftChoice(2, "Bottom")
        model.addDraftChoice()
        model.setDraftMulti(true)
        model.pickTag(inv.tags().first { it.id == pantry })
        val shelf = model.addField()!!
        assertNull(model.state.value.draft)
        val shelfDef = app.fields.getDef(shelf)!!
        assertTrue(shelfDef.multi)
        assertEquals(listOf("Top", "Bottom"), app.fields.options(shelf).map { it.name })
        assertEquals(setOf(pantry), app.fields.targets(shelf).tagIds.toSet())

        // A number with its unit, on an item it was opened from.
        model.startNew(FieldOn.Item(rice, "Rice"))
        model.setDraftName("Weight")
        model.pickType(FieldType.NUMBER)
        model.setDraftUnit("kg")
        val weight = model.addField()!!
        assertEquals("kg", app.fields.getDef(weight)!!.unit)
        assertEquals(listOf(rice), app.fields.targets(weight).itemIds)

        // A date shown as month and year, on a place.
        model.startNew(FieldOn.Place(drawer, "Drawer"))
        model.setDraftName("Checked")
        model.pickType(FieldType.DATE)
        model.setDraftMonthYear(true)
        val checked = model.addField()!!
        assertTrue(app.fields.getDef(checked)!!.monthYear)
        assertEquals(listOf(drawer), app.fields.targets(checked).placeIds)

        // The other four types are made plainly.
        for ((i, t) in listOf(FieldType.TEXT, FieldType.CHECKBOX, FieldType.LINK, FieldType.WEB_LINK).withIndex()) {
            model.startNew()
            model.setDraftName("Kind $i")
            model.pickType(t)
            val id = model.addField()!!
            assertEquals(t, app.fields.getDef(id)!!.type)
        }
        val state = model.state.await { it.yours.size == 7 }
        assertEquals("Shelf", state.yours.first { it.def.id == shelf }.def.name)
    }

    /** Decision 3: Add field does nothing until a name and a type; a name another field has is refused and said. */
    @Test
    fun addNeedsANameAndATypeAndAFreeName() = withApp { app, scope ->
        app.fields.define("Brand", FieldType.TEXT)
        val model = FieldsModel(app, scope).also { it.reads.shown() }
        model.state.await { it.yours.size == 1 }
        model.startNew()
        assertNull(model.addField())
        model.setDraftName("brand")
        assertNull(model.addField())
        model.pickType(FieldType.TEXT)
        assertNull(model.addField())
        assertEquals("Brand", model.state.value.draft?.nameTaken)
        model.setDraftName("Maker")
        assertNull(model.state.value.draft?.nameTaken)
        assertTrue(model.addField() != null)
    }

    /** Decision 6 and R45: a preset is renamed and hidden but not deleted; its fixed choices are renamed only. */
    @Test
    fun aPresetIsRenamedAndHiddenNotDeleted() = withApp { app, scope ->
        app.fields.ensureInventoryPresets()
        val model = FieldsModel(app, scope).also { it.reads.shown() }
        val expiry = model.state.await { it.inventory.size == 3 }.inventory.first { it.def.presetKey == "expiry_date" }.def
        model.open(expiry.id)
        model.state.await { it.page?.def?.id == expiry.id }
        assertTrue(model.state.value.page!!.preset)

        model.setName("Best before")
        model.commitName()
        model.setHidden(true)
        model.state.await { it.page?.def?.name == "Best before" && it.page?.def?.hidden == true }
        // The list is read before the page, so one read may bring the page's change alone.
        model.state.await { s -> s.inventory.first { it.def.id == expiry.id }.def.hidden }

        model.askDelete()
        assertFalse(model.state.value.deleting)
        assertTrue(app.fields.getDef(expiry.id) != null)
    }

    /** Decision 7: an unused choice goes at once; one in use asks, says how many hold it, and Keep it keeps it. */
    @Test
    fun aChoiceInUseAsksBeforeItGoes() = withApp { app, scope ->
        val inv = app.inventory
        val rice = inv.addItem("Rice")
        val shelf = app.fields.define("Shelf", FieldType.CHOICE, options = listOf("Top", "Bottom"))
        val top = app.fields.options(shelf).first { it.name == "Top" }.id
        app.fields.attachToItem(shelf, rice)
        app.fields.set(rice, shelf, FieldInput.Choice(listOf(top)))
        val model = FieldsModel(app, scope).also { it.reads.shown() }
        model.state.await { it.yours.size == 1 }
        model.open(shelf)
        val page = model.state.await { it.page?.choices?.size == 2 }.page!!
        assertEquals(1, page.choices.first { it.name == "Top" }.count)

        model.askRemoveChoice(page.choices.first { it.name == "Bottom" })
        model.state.await { it.page?.choices?.size == 1 }

        val inUse = model.state.value.page!!.choices.single()
        model.askRemoveChoice(inUse)
        assertEquals(inUse, model.state.value.removing)
        model.keepChoice()
        assertNull(model.state.value.removing)
        model.askRemoveChoice(inUse)
        model.confirmRemoveChoice()
        model.state.await { it.page?.choices?.isEmpty() == true }
    }

    /** Decision 8: Delete field asks, says how many values go, and takes it whole; the page closes. */
    @Test
    fun deleteTakesTheFieldWhole() = withApp { app, scope ->
        val inv = app.inventory
        val shirt = inv.addItem("Shirt")
        val brand = app.fields.define("Brand", FieldType.TEXT)
        app.fields.attachToItem(brand, shirt)
        app.fields.set(shirt, brand, FieldInput.Text("Acme"))
        val model = FieldsModel(app, scope).also { it.reads.shown() }
        model.state.await { it.yours.size == 1 }
        model.open(brand)
        assertEquals(1, model.state.await { it.page != null }.page!!.valueCount)

        model.askDelete()
        assertTrue(model.state.value.deleting)
        model.keep()
        assertFalse(model.state.value.deleting)
        model.askDelete()
        model.delete()

        val state = model.state.await { it.yours.isEmpty() }
        assertNull(state.openId)
        assertNull(app.fields.getDef(brand))
        assertNull(app.fields.get(shirt, brand))
    }

    /** Decision 5: a tag's ✕ takes the field off it; the field and its values on single items stay. */
    @Test
    fun takingATagOffKeepsTheField() = withApp { app, scope ->
        val inv = app.inventory
        val clothes = inv.addTag("clothes")
        val brand = app.fields.define("Brand", FieldType.TEXT)
        app.fields.attachToTag(brand, clothes)
        val model = FieldsModel(app, scope).also { it.reads.shown() }
        model.state.await { it.yours.size == 1 }
        model.open(brand)
        model.state.await { it.page?.tags?.size == 1 }
        model.takeOffTag(clothes)
        model.state.await { it.page?.tags?.isEmpty() == true }
        assertTrue(app.fields.getDef(brand) != null)
    }

    /** Decision 7: a choice named as another of the field's (case aside) is refused quietly, not as a failure. */
    @Test
    fun aChoiceNameIsTakenOnce() = withApp { app, scope ->
        val shelf = app.fields.define("Shelf", FieldType.CHOICE, options = listOf("Top", "Bottom"))
        val model = FieldsModel(app, scope).also { it.reads.shown() }
        model.state.await { it.yours.size == 1 }
        model.open(shelf)
        val bottom = model.state.await { it.page?.choices?.size == 2 }.page!!.choices.first { it.name == "Bottom" }

        assertFalse(model.renameChoice(bottom.id, " top "))
        model.addChoice("TOP")
        assertTrue(model.renameChoice(bottom.id, "Middle"))
        model.state.await { st -> st.page?.choices?.map { it.name } == listOf("Top", "Middle") }
        assertFalse(model.state.value.failed)
        assertEquals(listOf("Top", "Middle"), app.fields.options(shelf).map { it.name })
    }

    /** Leaving the screen saves the name being typed and keeps nothing open for the next visit. */
    @Test
    fun leavingClosesWhatWasOpen() = withApp { app, scope ->
        val rice = app.inventory.addItem("Rice")
        val brand = app.fields.define("Brand", FieldType.TEXT)
        val model = FieldsModel(app, scope).also { it.reads.shown() }
        model.state.await { it.yours.size == 1 }
        model.open(brand)
        model.state.await { it.page != null }
        model.setName("Maker")
        model.leave()
        assertEquals("Maker", app.fields.getDef(brand)!!.name)
        assertNull(model.state.value.openId)

        model.startNew(FieldOn.Item(rice, "Rice"))
        model.leave()
        assertNull(model.state.value.draft)
    }

    /** A choice's name saved as the phone's app went to the background does not come back over a newer one (R54). */
    @Test
    fun aSavedChoiceNameDoesNotReturnOverANewerOne() = withApp { app, scope ->
        val shelf = app.fields.define("Shelf", FieldType.CHOICE, options = listOf("Red"))
        val model = FieldsModel(app, scope).also { it.reads.shown() }
        model.state.await { it.yours.size == 1 }
        model.open(shelf)
        val red = model.state.await { it.page?.choices?.size == 1 }.page!!.choices.single()
        model.setChoice(red.id, "Reds")
        model.saveDrafts()
        model.state.await { st -> st.page?.choices?.map { it.name } == listOf("Reds") }

        app.fields.renameOption(shelf, red.id, "Crimson") // as a sync brings it
        model.state.await { st -> st.page?.choices?.map { it.name } == listOf("Crimson") }
        model.leave()
        assertEquals(listOf("Crimson"), app.fields.options(shelf).map { it.name })
    }

    /** The same for a choice left with a space at its end, which stays as typed after the save. */
    @Test
    fun aSavedChoiceLeftAsTypedDoesNotReturnOverANewerOne() = withApp { app, scope ->
        val shelf = app.fields.define("Shelf", FieldType.CHOICE, options = listOf("Red"))
        val hooked = HookedApp(app)
        val model = FieldsModel(hooked, scope).also { it.reads.shown() }
        model.state.await { it.yours.size == 1 }
        model.open(shelf)
        val red = model.state.await { it.page?.choices?.size == 1 }.page!!.choices.single()
        model.setChoice(red.id, "Dark ")
        model.saveDrafts()
        model.state.await { st -> st.page?.choices?.map { it.name } == listOf("Dark") }
        assertEquals("Dark ", model.state.value.page!!.choiceDrafts[red.id])

        app.fields.renameOption(shelf, red.id, "Crimson") // as a sync brings it
        model.state.await { st -> st.page?.choices?.map { it.name } == listOf("Crimson") }
        assertEquals(emptyMap(), model.state.value.page!!.choiceDrafts)
        model.leave()
        assertEquals(listOf("Crimson"), app.fields.options(shelf).map { it.name })

        // With another page on top nothing is read, and the save itself is known.
        model.open(shelf)
        model.state.await { it.page?.choices?.size == 1 }
        model.setChoice(red.id, "Pale ")
        model.reads.hidden()
        hooked.following.await { it == 0 }
        model.saveDrafts()
        app.fields.renameOption(shelf, red.id, "White")
        model.saveDrafts()
        assertEquals(listOf("White"), app.fields.options(shelf).map { it.name })
    }

    /** A field's name saved once, with another page on top of it, is not saved again over a newer one (R54). */
    @Test
    fun aSavedNameDoesNotReturnOverANewerOne() = withApp { app, scope ->
        val size = app.fields.define("Size", FieldType.TEXT)
        val hooked = HookedApp(app)
        val model = FieldsModel(hooked, scope).also { it.reads.shown() }
        model.state.await { it.yours.size == 1 }
        model.open(size)
        model.state.await { it.page != null }
        model.setName("Sizes")
        model.reads.hidden()
        hooked.following.await { it == 0 }
        model.saveDrafts()
        assertEquals("Sizes", app.fields.getDef(size)!!.name)

        app.fields.rename(size, "Measure") // as a sync brings it
        model.saveDrafts()
        assertEquals("Measure", app.fields.getDef(size)!!.name)

        // Back on the screen the newer name shows, and leaving saves nothing over it.
        model.reads.shown()
        model.state.await { it.page?.name == "Measure" }
        model.leave()
        assertEquals("Measure", app.fields.getDef(size)!!.name)
    }

    /** A name saved while it is being typed stays as typed, through the read that follows the save. */
    @Test
    fun saveDraftsLeavesTheSpaceOfANameBeingTyped() = withApp { app, scope ->
        val size = app.fields.define("Size", FieldType.TEXT)
        val model = FieldsModel(app, scope).also { it.reads.shown() }
        model.state.await { it.yours.size == 1 }
        model.open(size)
        model.state.await { it.page != null }
        model.setName("Sizes ")
        model.saveDrafts()
        assertEquals("Sizes", app.fields.getDef(size)!!.name)
        model.state.await { it.page?.def?.name == "Sizes" }
        delay(200)
        assertEquals("Sizes ", model.state.value.page!!.name)

        app.fields.rename(size, "Measure")
        model.state.await { it.page?.name == "Measure" }
        model.leave()
        assertEquals("Measure", app.fields.getDef(size)!!.name)
    }

    /** A field left and opened again while its name is still being saved shows the new name, and keeps it. */
    @Test
    fun aFieldOpenedAgainWhileItsNameIsSavedShowsTheNewOne() = withApp { app, scope ->
        val size = app.fields.define("Size", FieldType.TEXT)
        val held = HeldFields(app)
        val model = FieldsModel(held, scope)
        model.open(size)
        model.state.await { it.page != null }
        model.setName("Sizes")
        val before = held.uses.get()
        held.holdAt = before + 2 // the check for a name in use passes, the write waits
        model.open(null)
        assertTrue(held.reached.await(5, TimeUnit.SECONDS))
        model.open(size)
        assertEquals("Size", model.state.await { it.page != null }.page!!.name)
        held.go.countDown()
        model.commitPage()
        assertEquals("Sizes", model.state.value.page!!.name)
        assertEquals("Sizes", app.fields.getDef(size)!!.name)
    }

    /** [real], the use of its fields with the number [holdAt] held until [go]. */
    private class HeldFields(private val real: AppData) : AppData by real {
        val uses = AtomicInteger()
        @Volatile var holdAt = 0
        val reached = CountDownLatch(1)
        val go = CountDownLatch(1)
        override val fields: Fields
            get() {
                if (uses.incrementAndGet() == holdAt) {
                    reached.countDown()
                    go.await()
                }
                return real.fields
            }
    }

    /** Closing the app right after leaving a field's page waits for the name typed on it to be saved. */
    @Test
    fun closingWaitsForAPageJustLeft() = withApp { app, scope ->
        val brand = app.fields.define("Brand", FieldType.TEXT)
        val slow = SlowFields(app)
        val model = FieldsModel(slow, scope).also { it.reads.shown() }
        model.state.await { it.yours.size == 1 }
        model.open(brand)
        model.state.await { it.page != null }
        model.setName("Maker")
        val gate = CountDownLatch(1)
        slow.gate = gate
        model.open(null)

        val closing = async(Dispatchers.IO) { model.commitPage() }
        delay(200)
        val waited = !closing.isCompleted
        gate.countDown()
        closing.await()
        assertTrue(waited, "the name was still being saved")
        assertEquals("Maker", app.fields.getDef(brand)!!.name)
    }

    /**
     * Decision 5: a page left with a name another field has: the list says so, also when the save has ended before the
     * page has closed. The thread that leaves it is held here until then, as a busy computer may hold it.
     */
    @Test
    fun aTakenNameLeftIsSaidHoweverSoonItsSaveEnds() = withApp { app, scope ->
        val size = app.fields.define("Size", FieldType.TEXT)
        val brand = app.fields.define("Brand", FieldType.TEXT)
        val ways = listOf<Pair<String, FieldsModel.() -> Unit>>(
            "closed" to { open(null) }, "another opened" to { open(brand) }, "a new field begun" to { startNew() },
        )
        for ((way, goOn) in ways) {
            val leaving = AtomicReference<Thread>()
            var model: FieldsModel? = null
            val held = object : CoroutineDispatcher() {
                override fun dispatch(context: CoroutineContext, block: Runnable) {
                    Dispatchers.Default.dispatch(context, block)
                    if (leaving.compareAndSet(Thread.currentThread(), null)) {
                        runBlocking { model!!.state.await { it.refused != null || it.page?.nameTaken != null } }
                    }
                }
            }
            model = FieldsModel(app, scope + held)
            model.open(size)
            model.state.await { it.page?.def?.id == size }
            model.setName("Brand")
            leaving.set(Thread.currentThread())
            model.goOn()
            assertEquals("Size" to "Brand", model.state.value.refused?.let { it.name to it.taken }, way)
            assertNull(leaving.get(), way)
            assertEquals("Size", app.fields.getDef(size)?.name, way)
        }
    }

    /** A click on the page's Close saves the name twice, as its box loses the keys and as the page closes: the list says it once. */
    @Test
    fun aTakenNameSavedTwiceAsItsPageClosesIsSaidOnce() = withApp { app, scope ->
        val size = app.fields.define("Size", FieldType.TEXT)
        app.fields.define("Brand", FieldType.TEXT)
        val slow = SlowFields(app)
        val model = FieldsModel(slow, scope)
        model.open(size)
        model.state.await { it.page?.def?.id == size }
        model.setName("Brand")
        val (first, second) = List(2) { CountDownLatch(1) }
        slow.gate = first
        val box = scope.launch { model.commitName() }
        slow.awaitEntered()
        slow.gate = second
        model.open(null)
        slow.awaitEntered()
        first.countDown()
        box.join()
        val early = model.state.value.refused
        slow.gate = null
        second.countDown()
        model.state.await { it.refused != null }
        assertNull(early, "said by the save the page began as it closed")
    }

    /** The list's line on a name not taken goes once its field has another name: it would no longer be true. */
    @Test
    fun aFreeNameAfterATakenOneEndsTheLine() = withApp { app, scope ->
        val size = app.fields.define("Size", FieldType.TEXT)
        app.fields.define("Brand", FieldType.TEXT)
        val model = FieldsModel(app, scope)
        model.leaveNamed(size, "Brand")
        model.state.await { it.refused != null }
        model.leaveNamed(size, "Large")
        model.state.await { it.refused == null }
        assertEquals("Large", app.fields.getDef(size)?.name)
    }

    /** The same name refused twice in a row: the second line has its whole time, not what was left of the first's. */
    @Test
    fun theSameNameRefusedAgainIsSaidForItsWholeTime() = withApp { app, scope ->
        val size = app.fields.define("Size", FieldType.TEXT)
        app.fields.define("Brand", FieldType.TEXT)
        val model = FieldsModel(app, scope, undoMillis = { 1_500 })
        scope.launch { model.state.collect { model.drawn(it) } } // the list, showing it
        model.leaveNamed(size, "Brand")
        val first = model.state.await { it.refused != null }.refused
        delay(1_000)
        model.leaveNamed(size, "Brand")
        model.state.await { it.refused != null && it.refused !== first }
        val since = System.nanoTime()
        model.state.await { it.refused == null }
        // The first line had half a second left at most.
        val millis = (System.nanoTime() - since) / 1_000_000
        assertTrue(millis >= 1_000, "gone after $millis ms")
    }

    /** Refused while a sheet covers the list, a name waits: its time begins once the list shows it. */
    @Test
    fun aRefusedNameWaitsUntilTheListShowsIt() = withApp { app, scope ->
        val size = app.fields.define("Size", FieldType.TEXT)
        app.fields.define("Brand", FieldType.TEXT)
        val model = FieldsModel(app, scope, undoMillis = { 200 })
        model.leaveNamed(size, "Brand")
        model.state.await { it.refused != null }
        delay(600)
        assertEquals("Brand", model.state.value.refused?.taken)
        model.drawn(model.state.value)
        model.state.await { it.refused == null }
    }

    /** The form's line ends with its time; one of the list's, hidden by the form all along, waits and has its own. */
    @Test
    fun theFormsLineDoesNotEndTheLists() = withApp { real, scope ->
        val size = real.fields.define("Size", FieldType.TEXT)
        val app = FailingFields(real)
        val model = FieldsModel(app, scope, undoMillis = { 300 })
        model.open(size)
        model.state.await { it.page != null }
        model.setName("Length")
        app.failing = true
        model.startNew()
        model.state.await { it.failures == 1 }
        model.setDraftName("Weight")
        model.pickType(FieldType.TEXT)
        assertNull(model.addField())
        model.formFailureShown(model.state.value.draft!!)
        delay(700)
        model.closeNew()
        assertTrue(model.state.value.failed)
        model.drawn(model.state.value)
        assertTrue(model.state.value.failed)
        model.state.await { !it.failed }
    }

    /** On an item gone meanwhile the field cannot be put: none is left made, so Add field says the same again. */
    @Test
    fun aFieldThatCannotBePutOnItsItemIsNotMade() = withApp { app, scope ->
        val model = FieldsModel(app, scope)
        model.startNew(FieldOn.Item("gone", "Shirt"))
        model.setDraftName("Size")
        model.pickType(FieldType.TEXT)
        repeat(2) {
            assertNull(model.addField())
            assertTrue(model.state.value.failed)
            assertNull(model.state.value.draft?.nameTaken)
        }
        assertTrue(app.fields.allDefs().none { it.name == "Size" })
    }

    /** "There’s already a field called…" goes from under a name once that name is saved: the other field gave it up. */
    @Test
    fun aNameFreedSinceIsSavedAndNothingSaysItIsTaken() = withApp { app, scope ->
        val size = app.fields.define("Size", FieldType.TEXT)
        val brand = app.fields.define("Brand", FieldType.TEXT)
        val model = FieldsModel(app, scope)
        model.open(size)
        model.state.await { it.page?.def?.id == size }
        model.setName("Brand")
        model.commitName()
        assertEquals("Brand", model.state.value.page?.nameTaken)
        app.fields.rename(brand, "Maker")
        model.commitName()
        assertEquals("Brand", app.fields.getDef(size)?.name)
        assertNull(model.state.value.page?.nameTaken)
    }

    /** A name typed over while the one before it was looked up: what is said is not about the new one. */
    @Test
    fun aRefusalOfANameTypedOverIsNotSaid() = withApp { app, scope ->
        val size = app.fields.define("Size", FieldType.TEXT)
        app.fields.define("Brand", FieldType.TEXT)
        val slow = SlowFields(app)
        val model = FieldsModel(slow, scope)
        model.open(size)
        model.state.await { it.page?.def?.id == size }
        model.setName("Brand")
        val gate = CountDownLatch(1)
        slow.gate = gate
        val saving = async(Dispatchers.IO) { model.commitName() }
        delay(200)
        model.setName("Brands")
        gate.countDown()
        saving.await()
        assertNull(model.state.value.page?.nameTaken)
    }

    /** Opens [defId], types [name] and leaves the page. */
    private suspend fun FieldsModel.leaveNamed(defId: String, name: String) {
        open(defId)
        state.await { it.page?.def?.id == defId }
        setName(name)
        open(null)
    }

    /** `deleteFieldBodyTrash`: only an item in the trash holds a value; not once its days are over. */
    @Test
    fun aValueOnlyInTheTrashIsKnown() = withApp { app, scope ->
        val shirt = app.inventory.addItem("Shirt")
        val brand = app.fields.define("Brand", FieldType.TEXT)
        app.fields.attachToItem(brand, shirt)
        app.fields.set(shirt, brand, FieldInput.Text("Acme"))
        app.inventory.trashItem(shirt)
        val at = app.inventory.trash().single().trashedAt
        for ((now, held) in listOf(at to true, at + 30 * 86_400_000L to false)) {
            val model = FieldsModel(app, scope, now = { now }).also { it.reads.shown() }
            model.open(brand)
            val page = model.state.await { it.page != null }.page!!
            assertEquals(0, page.valueCount)
            assertEquals(held, page.trashedValues)
        }
    }

    /** Decision 2: the list counts the items the page lists: one in the trash is in neither. */
    @Test
    fun theListLeavesOutItemsInTheTrash() = withApp { app, scope ->
        val shirt = app.inventory.addItem("Shirt")
        val coat = app.inventory.addItem("Coat")
        val brand = app.fields.define("Brand", FieldType.TEXT)
        listOf(shirt, coat).forEach { app.fields.attachToItem(brand, it) }
        app.inventory.trashItem(coat)
        val model = FieldsModel(app, scope).also { it.reads.shown() }
        assertEquals(1, model.state.await { it.yours.size == 1 }.yours.single().items)
        model.open(brand)
        assertEquals(listOf("Shirt"), model.state.await { it.page != null }.page!!.singles.map { it.name })
    }

    /** R82: a preset's page has its name in the interface's language, and follows a change of language. */
    @Test
    fun aPresetIsNamedInTheInterfaceLanguage() = withApp { app, scope ->
        app.fields.ensureInventoryPresets()
        var language: Strings = ItStrings
        val model = FieldsModel(app, scope) { language }.also { it.reads.shown() }
        val expiry = model.state.await { it.inventory.size == 3 }.inventory.first { it.def.presetKey == "expiry_date" }.def
        model.open(expiry.id)
        assertEquals("Data di scadenza", model.state.await { it.page?.def?.id == expiry.id }.page!!.name)

        // Left as it is, nothing is renamed: the stored name still follows the language.
        model.commitName()
        assertEquals("expiry date", app.fields.getDef(expiry.id)!!.name)
        language = EnStrings
        model.refresh()
        assertEquals("Expiry date", model.state.await { it.page?.name != "Data di scadenza" }.page!!.name)
    }

    /** Renamed, a preset keeps that name in both languages; called by its own name again, it follows them again. */
    @Test
    fun aPresetGivenItsNameBackFollowsTheLanguageAgain() = withApp { app, scope ->
        app.fields.ensureInventoryPresets()
        val model = FieldsModel(app, scope) { ItStrings }.also { it.reads.shown() }
        val expiry = model.state.await { it.inventory.size == 3 }.inventory.first { it.def.presetKey == "expiry_date" }.def
        model.open(expiry.id)
        model.state.await { it.page?.def?.id == expiry.id }
        model.setName("Entro il")
        model.commitName()
        model.state.await { it.page?.def?.name == "Entro il" }
        model.setName("Data di scadenza")
        model.commitName()
        model.state.await { it.page?.def?.name == "expiry date" }
    }

    /**
     * Its own name typed in another case or language is saved as the app's, and the box shows it as the app writes it:
     * nothing is left to save over a newer name from another device.
     */
    @Test
    fun aPresetGivenItsNameBackInAnotherFormIsSaved() {
        for ((strings, typed, shown) in listOf(
            Triple(EnStrings, "expiry date ", "Expiry date "), Triple(ItStrings, "Expiry date", "Data di scadenza"),
        )) withApp { app, scope ->
            app.fields.ensureInventoryPresets()
            val expiry = app.fields.allDefs().first { it.presetKey == "expiry_date" }.id
            app.fields.rename(expiry, "Best before")
            val model = FieldsModel(app, scope) { strings }
            model.open(expiry)
            model.state.await { it.page?.def?.name == "Best before" }
            model.setName(typed)
            model.commitName()
            assertEquals("expiry date", app.fields.getDef(expiry)!!.name)
            assertEquals(shown, model.state.value.page!!.name)
            model.reads.shown()
            app.fields.rename(expiry, "Use by")
            assertEquals("Use by", model.state.await { it.page?.def?.name == "Use by" }.page!!.name)
            model.commitPage()
            assertEquals("Use by", app.fields.getDef(expiry)!!.name)
        }
    }

    /** So is one that never had another name: the box follows, and the space of a name still being typed stays. */
    @Test
    fun aPresetsOwnNameBeingTypedKeepsItsSpace() = withApp { app, scope ->
        app.fields.ensureInventoryPresets()
        val expiry = app.fields.allDefs().first { it.presetKey == "expiry_date" }.id
        val model = FieldsModel(app, scope) { EnStrings }
        model.open(expiry)
        model.state.await { it.page != null }
        model.setName("expiry date ")
        model.saveDrafts()
        assertEquals("Expiry date ", model.state.value.page!!.name)
        assertEquals("expiry date", app.fields.getDef(expiry)!!.name)
    }

    /** Another device's name, read while the save waits for its turn, does not show in place of the one then saved. */
    @Test
    fun aNameReadWhileTheSaveWaitsDoesNotShowOverIt() = withApp { app, scope ->
        val size = app.fields.define("Size", FieldType.TEXT)
        val held = HeldFields(app)
        val model = FieldsModel(held, scope)
        model.open(size)
        model.state.await { it.page != null }
        model.setName("Length")
        held.holdAt = held.uses.get() + 2 // the check for a name in use passes, the write waits
        val saving = scope.launch { model.commitName() }
        assertTrue(held.reached.await(5, TimeUnit.SECONDS))
        app.fields.rename(size, "Width")
        model.reads.shown()
        model.state.await { it.page?.kept == "Width" }
        model.reads.hidden()
        held.go.countDown()
        saving.join()
        assertEquals("Length", model.state.value.page!!.name)
        assertEquals("Length", app.fields.getDef(size)!!.name)
    }

    /** A name is taken in the language it is read in, and in the other one: "marca" and "brand" are one field. */
    @Test
    fun aPresetsNameIsTakenInTheLanguageItIsReadIn() = withApp { app, scope ->
        app.fields.ensureInventoryPresets()
        val shelf = app.fields.define("Shelf", FieldType.TEXT)
        val model = FieldsModel(app, scope) { ItStrings }.also { it.reads.shown() }
        model.state.await { it.yours.size == 1 }
        model.startNew()
        model.pickType(FieldType.TEXT)
        for (name in listOf("data di scadenza", "Expiry date")) {
            model.setDraftName(name)
            assertNull(model.addField())
            assertEquals("Data di scadenza", model.state.await { it.draft?.nameTaken != null }.draft!!.nameTaken, name)
        }
        assertEquals(4, app.fields.allDefs().size)

        model.closeNew()
        model.open(shelf)
        model.state.await { it.page?.def?.id == shelf }
        model.setName("Aperto il")
        model.commitName()
        assertEquals("Aperto il", model.state.await { it.page?.nameTaken != null }.page!!.nameTaken)
        assertEquals("Shelf", app.fields.getDef(shelf)!!.name)
    }

    /** R45: a ready-made field is listed with the person's own, and can be deleted. */
    @Test
    fun aReadyMadeFieldIsListedWithYours() = withApp { app, scope ->
        app.fields.ensureInventoryPresets()
        val brand = app.fields.definePreset(Presets.READY_MADE.first())
        val model = FieldsModel(app, scope).also { it.reads.shown() }
        val state = model.state.await { it.inventory.size == 3 && it.yours.isNotEmpty() }
        assertEquals(listOf(brand), state.yours.map { it.def.id })
        model.open(brand)
        assertFalse(model.state.await { it.page?.def?.id == brand }.page!!.preset)
        model.askDelete()
        assertTrue(model.state.await { it.deleting }.deleting)
    }

    /** A change made while the screen is closed reads nothing here; the screen opened, it reads at once. */
    @Test
    fun readsOnlyWhileShown() = withApp { app, scope ->
        val hooked = HookedApp(app)
        val m = FieldsModel(hooked, scope)
        app.inventory.addTag("sewing")
        delay(300)
        assertEquals(0, hooked.uses.get(), "reads while closed")
        assertEquals(0, hooked.following.value, "tables followed while closed")

        m.reads.shown()
        m.state.await { !it.loading }
        m.reads.hidden()
        hooked.following.await { it == 0 }
        val read = hooked.uses.get()
        app.fields.define("Shade", FieldType.TEXT)
        delay(300)
        assertEquals(read, hooked.uses.get(), "reads once closed again")
        m.reads.shown()
        m.state.await { s -> s.yours.any { it.def.name == "Shade" } }
    }

    /** A choice being typed when the window loses the focus is saved, and its text stays as typed. */
    @Test
    fun saveDraftsLeavesTheSpaceOfAChoiceBeingTyped() = withApp { app, scope ->
        val shelf = app.fields.define("Shelf", FieldType.CHOICE, options = listOf("Red"))
        val model = FieldsModel(app, scope).also { it.reads.shown() }
        model.state.await { it.yours.size == 1 }
        model.open(shelf)
        val red = model.state.await { it.page?.choices?.size == 1 }.page!!.choices.single()
        model.setChoice(red.id, "Dark ")
        model.saveDrafts()
        assertEquals(listOf("Dark"), app.fields.options(shelf).map { it.name })
        assertEquals("Dark ", model.state.value.page!!.choiceDrafts[red.id])
        model.setChoice(red.id, "Dark red")
        model.commitPage()
        assertEquals(listOf("Dark red"), app.fields.options(shelf).map { it.name })
    }

    /** R152: a choice only items in the trash use shows no use, and still asks: a restored item would come back without it. */
    @Test
    fun aChoiceOfATrashedItemAsksBeforeItGoes() = withApp { app, scope ->
        val rice = app.inventory.addItem("Rice")
        val shelf = app.fields.define("Shelf", FieldType.CHOICE, options = listOf("Top"))
        val top = app.fields.options(shelf).single().id
        app.fields.attachToItem(shelf, rice)
        app.fields.set(rice, shelf, FieldInput.Choice(listOf(top)))
        app.inventory.trashItem(rice)
        val model = FieldsModel(app, scope).also { it.reads.shown() }
        model.state.await { it.yours.size == 1 }
        model.open(shelf)
        val choice = model.state.await { it.page?.choices?.size == 1 }.page!!.choices.single()
        assertEquals(0, choice.count)
        model.askRemoveChoice(choice)
        assertEquals(choice, model.state.value.removing)
        assertEquals(listOf("Top"), app.fields.options(shelf).map { it.name })
        model.confirmRemoveChoice()
        model.state.await { it.page?.choices?.isEmpty() == true }
    }
}
