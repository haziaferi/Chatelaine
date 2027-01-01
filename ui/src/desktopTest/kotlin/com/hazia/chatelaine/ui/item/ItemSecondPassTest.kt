package com.hazia.chatelaine.ui.item

import com.hazia.chatelaine.ui.FailingApp
import kotlinx.coroutines.delay
import com.hazia.chatelaine.core.sync.Stamp
import com.hazia.chatelaine.data.DeviceKind
import com.hazia.chatelaine.data.EarlierValue
import com.hazia.chatelaine.data.FieldInput
import com.hazia.chatelaine.data.ITEM
import com.hazia.chatelaine.data.FieldType
import com.hazia.chatelaine.data.Presets
import com.hazia.chatelaine.data.app.AppData
import com.hazia.chatelaine.data.io.ByteSource
import com.hazia.chatelaine.data.io.bytesInput
import com.hazia.chatelaine.ui.await
import com.hazia.chatelaine.ui.i18n.EnStrings
import com.hazia.chatelaine.ui.i18n.ItStrings
import com.hazia.chatelaine.ui.place.MoveKind
import com.hazia.chatelaine.ui.withApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The Item page's second pass (docs/design/item.md P9–P15): place, away, fields, photos, the trash, earlier values. */
class ItemSecondPassTest {

    private suspend fun page(app: AppData, id: String, scope: CoroutineScope) =
        ItemModel(app, id, scope, { 10_000 }).also { m -> m.state.await { !it.loading } }

    private fun ItemPageState.pathNames() = path.map { it.name }

    /** P15 and R30: unplaced, placed from the picker, taken out, put back; earlier places offered newest first. */
    @Test
    fun placeStatesInOrder() = withApp { app, scope ->
        val inv = app.inventory
        val home = inv.addPlace("Home", isSite = true)
        val bathroom = inv.addPlace("Bathroom", home)
        val cabinet = inv.addPlace("Cabinet", bathroom)
        val id = inv.addItem("Plasters")
        val m = page(app, id, scope)
        assertEquals(PlaceState.Unplaced, m.state.value.placeState)

        m.openMove()
        val open = m.state.await { it.moveRows.size == 3 }
        assertEquals(listOf("Home", "Bathroom", "Cabinet"), open.moveRows.map { it.place.name })
        assertEquals(listOf(0, 1, 2), open.moveRows.map { it.depth })
        assertTrue(open.moveRecent.isEmpty())
        m.pickMove(cabinet)
        assertTrue(m.confirmMove())
        val placed = m.state.await { it.placeState == PlaceState.Placed }
        assertNull(placed.sheet)
        assertEquals(listOf("Home", "Bathroom", "Cabinet"), placed.pathNames())

        assertTrue(m.takeOut())
        m.state.await { it.placeState == PlaceState.Away }
        assertEquals(listOf("Home", "Bathroom", "Cabinet"), m.state.value.pathNames())
        assertTrue(m.putBack())
        m.state.await { it.placeState == PlaceState.Placed }

        assertTrue(m.moveTo(bathroom))
        m.state.await { it.item?.placeId == bathroom }
        m.openMove()
        val again = m.state.await { it.moveRows.isNotEmpty() && it.moveRecent.isNotEmpty() }
        // The current place reads "now"; the place it was in before is offered first.
        assertEquals(listOf(cabinet), again.moveRecent.map { it.place.id })
        assertEquals(MoveKind.Now, again.moveRows.single { it.place.id == bathroom }.kind)
        // Typing filters the tree flat, and hides the recent places.
        m.setMoveText("cab")
        val found = m.state.await { it.moveRows.size == 1 }
        assertEquals("Cabinet", found.moveRows.single().place.name)
        assertTrue(found.moveRecent.isEmpty())
        m.closeSheet()

        // Moving an item taken out puts it back (R30).
        assertTrue(m.takeOut())
        m.state.await { it.placeState == PlaceState.Away }
        assertTrue(m.moveTo(cabinet))
        val back = m.state.await { it.item?.placeId == cabinet }
        assertFalse(back.item!!.away)
    }

    /** P10, R43: each typed field saves as its type; a value that does not read as its type is put back. */
    @Test
    fun everyFieldTypeIsEditable() = withApp { app, scope ->
        val f = app.fields
        val id = app.inventory.addItem("Flour")
        val text = f.define("Brand", FieldType.TEXT)
        val number = f.define("Weight", FieldType.NUMBER, unit = "g")
        val date = f.define("Bought", FieldType.DATE)
        val check = f.define("Opened", FieldType.CHECKBOX)
        val choice = f.define("Shelf", FieldType.CHOICE, options = listOf("Top", "Bottom"))
        val web = f.define("Shop", FieldType.WEB_LINK)
        for (def in listOf(text, number, date, check, choice, web)) f.attachToItem(def, id)
        val m = page(app, id, scope)
        m.state.await { it.fields.size == 6 }

        suspend fun typed(def: String, value: String): Boolean {
            m.editField(def, value)
            return m.commitField(def)
        }
        assertTrue(typed(text, "Mill & Co"))
        assertTrue(typed(number, "500 g"))
        assertTrue(typed(date, "2027-03-01"))
        assertTrue(typed(web, "https://example.org"))
        assertTrue(m.setCheck(check, true))
        val top = f.options(choice).first { it.name == "Top" }.id
        assertTrue(m.toggleChoice(choice, top))

        assertEquals(FieldInput.Text("Mill & Co"), f.get(id, text))
        assertEquals(500.0, (f.get(id, number) as FieldInput.Number).n)
        assertEquals(FieldInput.Date(2027, 3, 1), f.get(id, date))
        assertEquals(FieldInput.Web("https://example.org"), f.get(id, web))
        assertEquals(FieldInput.Check(true), f.get(id, check))
        assertEquals(listOf(top), (f.get(id, choice) as FieldInput.Choice).optionIds)
        // One pick only: picking the other replaces it; picking it again clears it.
        val bottom = f.options(choice).first { it.name == "Bottom" }.id
        m.toggleChoice(choice, bottom)
        assertEquals(listOf(bottom), (f.get(id, choice) as FieldInput.Choice).optionIds)
        m.toggleChoice(choice, bottom)
        assertEquals(emptyList(), (f.get(id, choice) as FieldInput.Choice).optionIds)

        // Not a number: nothing saved, the draft goes.
        assertFalse(typed(number, "lots"))
        assertEquals(500.0, (f.get(id, number) as FieldInput.Number).n)
        assertTrue(text !in m.state.value.fieldDrafts && number !in m.state.value.fieldDrafts)
    }

    /** P10: Add field offers Dates (the Inventory presets) and Ready-made (the rest), and adds the one picked. */
    @Test
    fun addFieldGroups() = withApp { app, scope ->
        val id = app.inventory.addItem("Milk")
        val brand = app.fields.define("Brand", FieldType.TEXT)
        val m = page(app, id, scope)
        val s = m.state.await { it.addable.own.isNotEmpty() }.addable
        assertTrue(s.dates.isNotEmpty())
        assertTrue(s.dates.all { it.presetModule == Presets.INVENTORY })
        assertEquals(listOf(brand), s.own.map { it.id })
        m.openSheet(ItemSheet.AddField)
        m.addField(brand)
        val added = m.state.await { st -> st.fields.any { it.def.id == brand } }
        assertNull(added.sheet)
        assertTrue(added.addable.own.isEmpty())
    }

    /** P12, R152: delete moves the item to the trash. */
    @Test
    fun deleteGoesToTheTrash() = withApp { app, scope ->
        val id = app.inventory.addItem("Pins")
        val m = page(app, id, scope)
        m.delete()
        assertTrue(m.state.value.gone)
        assertNull(app.inventory.getItem(id))
        assertEquals(listOf(id), app.inventory.trash().map { it.item.id })
    }

    /** P13, R52: the earlier values of the place (away with it), the tags and a field come back with Restore. */
    @Test
    fun earlierValuesRestore() = withApp { app, scope ->
        val inv = app.inventory
        val shelf = inv.addPlace("Shelf")
        val drawer = inv.addPlace("Drawer")
        val sewing = inv.addTag("sewing")
        val brand = app.fields.define("Brand", FieldType.TEXT)
        val id = inv.addItem("Pins")
        app.fields.attachToItem(brand, id)
        val m = page(app, id, scope)

        m.moveTo(shelf)
        m.state.await { it.item?.placeId == shelf }
        m.moveTo(drawer)
        m.state.await { ItemGroup.PLACE in it.hasEarlier && it.item?.placeId == drawer }
        val wasShelf = m.earlier(ItemGroup.PLACE).last { it.values["placeId"] == shelf }
        assertEquals("Shelf", lostText(EnStrings, m.state.value, wasShelf))
        assertTrue(m.restore(wasShelf))
        m.state.await { it.item?.placeId == shelf }

        m.takeOut()
        m.putBack()
        m.state.await { it.item?.away == false }
        val away = m.earlier(ItemGroup.PLACE).filter { it.group == ItemGroup.AWAY.key }
        assertTrue(away.isNotEmpty())
        assertEquals(EnStrings.takenOut, lostText(EnStrings, m.state.value, away.last()))

        m.addTag(sewing)
        m.state.await { st -> st.tags.map { it.id } == listOf(sewing) }
        m.removeTag(sewing)
        m.state.await { it.tags.isEmpty() && ItemGroup.TAGS in it.hasEarlier }
        val tagged = m.earlier(ItemGroup.TAGS).last { it.tagIds == setOf(sewing) }
        assertEquals("sewing", lostText(EnStrings, m.state.value, tagged))
        assertTrue(m.restore(tagged))
        m.state.await { st -> st.tags.map { it.id } == listOf(sewing) }

        m.editField(brand, "Acme")
        m.commitField(brand)
        m.editField(brand, "Bolt")
        m.commitField(brand)
        m.state.await { brand in it.fieldsEarlier }
        val acme = m.earlierField(brand).last { it.fieldInput == FieldInput.Text("Acme") }
        assertEquals("Acme", lostText(EnStrings, m.state.value, acme))
        // Written here: this device, by its kind.
        assertTrue(earlierWho(EnStrings, m.state.value, acme).startsWith(EnStrings.deviceThisPc + ", "))
        assertTrue(m.restore(acme))
        assertEquals(FieldInput.Text("Acme"), app.fields.get(id, brand))
    }

    private suspend fun AppData.photo(itemId: String?, placeId: String?, seed: Int) =
        photos.add(itemId, placeId, ByteSource { bytesInput(ByteArray(5000) { (it * seed).toByte() }) })

    /** P14, R31: a new count of an item with photos asks whether they still show it; "It’s outdated" marks them. */
    @Test
    fun photoQuestionAfterANewCount() = withApp { app, scope ->
        val bare = app.inventory.addItem("Spoon")
        val plain = page(app, bare, scope)
        assertTrue(plain.setQuantity(2, approx = false))
        assertFalse(plain.state.value.askPhoto)

        val id = app.inventory.addItem("Lamp")
        app.photo(id, null, 7)
        val m = page(app, id, scope)
        m.state.await { it.photos.size == 1 }
        m.editCount("2")
        assertTrue(m.commitCount())
        assertTrue(m.state.value.askPhoto)
        m.answerPhoto(outdated = true)
        assertFalse(m.state.value.askPhoto)
        m.state.await { it.item?.photoOutdated == true }
    }

    /** R31: a name, notes, a tag, a field, About, no count, a place without a photo and Take out change nothing the photo shows. */
    @Test
    fun otherChangesDoNotAskAboutThePhoto() = withApp { app, scope ->
        val inv = app.inventory
        val shelf = inv.addPlace("Shelf")
        val id = inv.addItem("Lamp")
        inv.setQuantity(id, 3, false)
        app.photo(id, null, 7)
        val tag = inv.addTag("light")
        val spare = app.fields.define("Spare", FieldType.CHECKBOX)
        app.fields.attachToItem(spare, id)
        val m = page(app, id, scope)
        m.state.await { it.photos.size == 1 && it.fields.size == 1 }
        m.editName("Desk lamp")
        assertTrue(m.commitName())
        m.editNotes("from the study")
        assertTrue(m.commitNotes())
        m.addTag(tag)
        m.removeTag(tag)
        m.addNewTag("study")
        assertTrue(m.setCheck(spare, true))
        assertTrue(m.setAbout(true))
        assertTrue(m.moveTo(shelf))
        m.state.await { it.item?.placeId == shelf }
        assertTrue(m.takeOut())
        m.state.await { it.item?.away == true }
        assertTrue(m.putBack())
        m.editCount("")
        assertTrue(m.commitCount())
        assertFalse(m.state.value.askPhoto)
        assertNull(m.state.value.askPlaces)
    }

    /** R31: once in a visit, whatever the answer; a new visit asks again. */
    @Test
    fun thePhotoQuestionIsAskedOnceInAVisit() = withApp { app, scope ->
        val id = app.inventory.addItem("Lamp")
        app.photo(id, null, 7)
        val m = page(app, id, scope)
        m.state.await { it.photos.size == 1 }
        assertTrue(m.setQuantity(2, approx = false))
        assertTrue(m.state.value.askPhoto)
        m.closePhotoQuestion()
        assertFalse(m.state.value.askPhoto)
        assertFalse(app.inventory.getItem(id)!!.photoOutdated)
        assertTrue(m.setQuantity(3, approx = false))
        assertFalse(m.state.value.askPhoto)
        m.close()

        val again = page(app, id, scope)
        again.state.await { it.photos.size == 1 }
        assertTrue(again.setQuantity(4, approx = false))
        assertTrue(again.state.value.askPhoto)
    }

    /** R31: a photo added in this visit shows the item as it is now: no question about it. */
    @Test
    fun aPhotoAddedInTheVisitIsNotAskedAbout() = withApp { app, scope ->
        val id = app.inventory.addItem("Lamp")
        val m = page(app, id, scope)
        app.photo(id, null, 7)
        m.state.await { it.photos.size == 1 }
        assertTrue(m.setQuantity(2, approx = false))
        assertFalse(m.state.value.askPhoto)
    }

    /** R31: − and + ask once they stop, so the question never moves them away under the finger; back where it was, nothing asks. */
    @Test
    fun stepsAskOnceTheyStop() = withApp { app, scope ->
        val id = app.inventory.addItem("Lamp")
        app.inventory.setQuantity(id, 5, false)
        app.photo(id, null, 7)
        val m = ItemModel(app, id, scope, { 10_000 }, stepPause = 400)
        m.state.await { it.photos.size == 1 }
        assertTrue(m.stepCount(1))
        assertTrue(m.stepCount(-1))
        assertFalse(m.state.value.askPhoto)
        delay(900)
        assertFalse(m.state.value.askPhoto, "5 again")

        assertTrue(m.stepCount(-1))
        assertTrue(m.stepCount(-1))
        assertFalse(m.state.value.askPhoto)
        m.state.await { it.askPhoto }
        assertEquals(3L, app.inventory.getItem(id)?.count)
    }

    /** P14: a split asks too; its Undo takes the question back, and a later count may still ask. */
    @Test
    fun aSplitAsksAndItsUndoTakesTheQuestionBack() = withApp { app, scope ->
        val id = app.inventory.addItem("Lamp")
        app.inventory.setQuantity(id, 3, false)
        app.photo(id, null, 7)
        val m = page(app, id, scope)
        m.state.await { it.photos.size == 1 }
        assertEquals(3, m.split(3).size)
        assertTrue(m.state.value.askPhoto)
        m.undo()
        assertFalse(m.state.value.askPhoto)
        assertTrue(m.setQuantity(4, approx = false))
        assertTrue(m.state.value.askPhoto)
    }

    /** R31, search.md S3: a move asks about the photos of the place left and the one entered, once each in a visit. */
    @Test
    fun aMoveAsksAboutThePlacesPhotos() = withApp { app, scope ->
        val inv = app.inventory
        val drawers = inv.addPlace("Chest of drawers")
        val closet = inv.addPlace("Closet")
        val attic = inv.addPlace("Attic") // no photo
        app.photo(null, drawers, 3)
        app.photo(null, closet, 5)
        val id = inv.addItem("Scarf", drawers)
        app.photo(id, null, 7)
        val m = page(app, id, scope)
        m.state.await { it.photos.size == 1 && it.item?.placeId == drawers }

        assertTrue(m.moveTo(closet))
        assertEquals(listOf("Chest of drawers", "Closet"), m.state.value.askPlaces?.names)
        assertFalse(m.state.value.askPhoto)
        m.closePlacePhotos()
        assertNull(m.state.value.askPlaces)
        assertFalse(inv.getPlace(closet)!!.photoOutdated)

        m.state.await { it.item?.placeId == closet }
        assertTrue(m.moveTo(attic))
        assertNull(m.state.value.askPlaces)
    }

    /** R31: a place's photo added while the item's page is open (its place opened from there) shows it as it is: not asked about. */
    @Test
    fun aPlacesPhotoAddedInTheVisitIsNotAskedAbout() = withApp { app, scope ->
        val inv = app.inventory
        val drawers = inv.addPlace("Chest of drawers")
        val closet = inv.addPlace("Closet")
        app.photo(null, drawers, 3)
        app.photo(null, closet, 5)
        val id = inv.addItem("Scarf", drawers)
        val m = page(app, id, scope)
        m.state.await { it.item?.placeId == drawers }
        delay(200) // the visit has begun: its photos are read
        app.photo(null, drawers, 7)
        assertTrue(m.moveTo(closet))
        assertEquals(listOf("Closet"), m.state.value.askPlaces?.names)
    }

    /** "Retake them" marks the places' photos; one marked meanwhile leaves the question by itself. */
    @Test
    fun retakeThemMarksThePlacesPhotos() = withApp { app, scope ->
        val inv = app.inventory
        val drawers = inv.addPlace("Chest of drawers")
        val closet = inv.addPlace("Closet")
        app.photo(null, drawers, 3)
        app.photo(null, closet, 5)
        val id = inv.addItem("Scarf", drawers)
        val m = page(app, id, scope)
        m.state.await { it.item?.placeId == drawers }
        assertTrue(m.moveTo(closet))
        inv.setPhotoOutdated(drawers, true)
        m.state.await { it.askPlaces?.names == listOf("Closet") }
        m.answerPlacePhotos(outdated = true)
        assertNull(m.state.value.askPlaces)
        assertTrue(inv.getPlace(closet)!!.photoOutdated)
    }

    /** P13: a value from another year says the year. */
    @Test
    fun shortDateAddsTheYearWhenNotThisOne() {
        val zone = TimeZone.currentSystemDefault()
        val then = LocalDateTime(2020, 3, 4, 9, 5).toInstant(zone).toEpochMilliseconds()
        val now = LocalDateTime(2026, 6, 1, 12, 0).toInstant(zone).toEpochMilliseconds()
        assertTrue("2020" in shortDate(EnStrings, then, now))
        assertFalse("2026" in shortDate(EnStrings, now, now))
    }

    /** P13: another device by its record's kind, and "Another device" while its record has not arrived. */
    @Test
    fun earlierValuesNameTheOtherDevice() {
        val state = ItemPageState(deviceId = "here", devices = mapOf("ph" to DeviceKind.PHONE, "pc" to DeviceKind.PC))
        fun from(device: String) = EarlierValue(
            EarlierValue.Kind.OVERWRITTEN, ITEM, "item", ItemGroup.NAME.key, mapOf("name" to "Pins"), Stamp(0L, device), 1L,
        )
        for (s in listOf(EnStrings, ItStrings)) {
            assertTrue(earlierWho(s, state, from("ph")).startsWith(s.devicePhone + ", "))
            assertTrue(earlierWho(s, state, from("pc")).startsWith(s.devicePc + ", "))
            assertTrue(earlierWho(s, state, from("unknown")).startsWith(s.deviceOther + ", "))
        }
        assertTrue(earlierWho(EnStrings, state, from("ph")).startsWith("Phone, "))
        assertTrue(earlierWho(EnStrings, state, from("pc")).startsWith("Windows PC, "))
        assertTrue(earlierWho(EnStrings, state, from("unknown")).startsWith("Another device, "))
    }

    /**
     * R29: the picker finds places as Search does: accents ignored, each word anywhere in the path, one in the place's
     * own name; a match reads with its path, so two places of one name can be told apart.
     */
    @Test
    fun thePickerFindsPlacesByTheirPath() = withApp { app, scope ->
        val inv = app.inventory
        val home = inv.addPlace("Casa", isSite = true)
        val bedroom = inv.addPlace("Camera", home)
        val dresser = inv.addPlace("Comò", bedroom)
        inv.addPlace("Cassetto", dresser)
        inv.addPlace("Cassetto", inv.addPlace("Cucina", home))
        val m = page(app, inv.addItem("Plasters"), scope)
        m.openMove()
        m.state.await { it.moveRows.size == 6 }

        m.setMoveText("como")
        assertEquals(listOf("Casa › Camera › Comò"), m.state.await { it.moveRows.size == 1 }.moveRows.map { it.label })
        m.setMoveText("cassetto")
        assertEquals(
            listOf("Casa › Camera › Comò › Cassetto", "Casa › Cucina › Cassetto"),
            m.state.await { it.moveRows.size == 2 }.moveRows.map { it.label },
        )
        m.setMoveText("como cassetto")
        assertEquals(listOf("Casa › Camera › Comò › Cassetto"), m.state.await { it.moveRows.size == 1 }.moveRows.map { it.label })
        m.setMoveText("")
        assertEquals(listOf("Casa", "Camera"), m.state.await { it.moveRows.size == 6 }.moveRows.take(2).map { it.label })
        m.close()
    }

    /** A pick whose row what is typed has taken off the list is no pick: Move here never moves to a row out of sight. */
    @Test
    fun aPickNotListedAnyMoreIsDropped() = withApp { app, scope ->
        val inv = app.inventory
        val cellar = inv.addPlace("Cellar")
        val garage = inv.addPlace("Garage")
        val id = inv.addItem("Plasters")
        val m = page(app, id, scope)
        m.openMove()
        m.state.await { it.moveRows.size == 2 }
        m.pickMove(cellar)
        m.setMoveText("c")
        m.state.await { it.moveRows.size == 1 }
        assertEquals(cellar, m.state.value.movePick, "still listed, still picked")
        m.setMoveText("gar")
        val s = m.state.await { s -> s.moveRows.map { it.place.id } == listOf(garage) }
        assertNull(s.movePick)
        assertTrue(!m.confirmMove())
        assertNull(inv.getItem(id)?.placeId)
        m.close()
    }

    /** P14, as the Place page: the question waits under a sheet or the photo view, until it is answered or a new photo comes. */
    @Test
    fun thePhotoQuestionWaitsWhileAnotherThingIsOpen() = withApp { app, scope ->
        val id = app.inventory.addItem("Lamp")
        app.photos.add(id, null, ByteSource { bytesInput(ByteArray(5000) { (it * 7).toByte() }) })
        val m = page(app, id, scope)
        m.state.await { it.photos.size == 1 }
        assertTrue(m.setQuantity(2, approx = false))
        m.openSheet(ItemSheet.Move)
        m.closeSheet()
        assertTrue(m.state.value.askPhoto)
        m.openPhoto(0)
        m.closePhoto()
        assertTrue(m.state.value.askPhoto)
        app.photos.add(id, null, ByteSource { bytesInput(ByteArray(5000) { (it * 5).toByte() }) })
        m.state.await { !it.askPhoto }
    }

    /** R45: Add field offers the ready-made fields not made yet, and makes the one picked; one with its name hides it. */
    @Test
    fun aReadyMadeFieldIsMadeWhenPicked() = withApp { app, scope ->
        app.fields.define("Modello", FieldType.TEXT)
        val id = app.inventory.addItem("Drill")
        val m = page(app, id, scope)
        val ready = m.state.await { it.addable.ready.isNotEmpty() }.addable.ready
        // "Modello" is the Italian name of "model": the person has that field.
        assertEquals(listOf("brand", "purchase_date"), ready.map { it.key })
        m.addReady(ready.first())
        val s = m.state.await { it.fields.size == 1 }
        assertEquals("brand", s.fields.single().def.presetKey)
        assertEquals(listOf("purchase_date"), m.state.await { it.addable.ready.size == 1 }.addable.ready.map { it.key })

        // On another item it is one of the person's fields.
        val other = page(app, app.inventory.addItem("Saw"), scope)
        assertTrue(other.state.await { it.addable.own.size == 2 }.addable.own.any { it.presetKey == "brand" })
    }

    /** R82 and R109: an Italian page reads and takes dates and numbers as Italian writes them. */
    @Test
    fun italianDatesAndNumbers() = withApp { app, scope ->
        val id = app.inventory.addItem("Farina")
        val weight = app.fields.define("Peso", FieldType.NUMBER, unit = "g")
        val bought = app.fields.define("Comprata", FieldType.DATE)
        for (f in listOf(weight, bought)) app.fields.attachToItem(f, id)
        val m = ItemModel(app, id, scope, { 10_000 }, strings = { ItStrings })
        m.state.await { it.fields.size == 2 }
        m.editField(weight, "1.500")
        assertTrue(m.commitField(weight))
        assertEquals(FieldInput.Number(1500.0, "g"), app.fields.get(id, weight))
        m.editField(bought, "31/3/2027")
        assertTrue(m.commitField(bought))
        assertEquals(FieldInput.Date(2027, 3, 31), app.fields.get(id, bought))
        val rows = m.state.await { s -> s.fields.all { it.value != null } }.fields.associateBy { it.def.id }
        assertEquals("1500 g", rows.getValue(weight).shown(ItStrings))
        assertEquals("31/03/2027", rows.getValue(bought).shown(ItStrings))
    }

    /** R52: an earlier value of a choice list says which choice it was, not how many. */
    @Test
    fun anEarlierChoiceIsNamed() = withApp { app, scope ->
        val id = app.inventory.addItem("Jar")
        val shelf = app.fields.define("Shelf", FieldType.CHOICE, options = listOf("Top", "Bottom"))
        app.fields.attachToItem(shelf, id)
        val (top, bottom) = app.fields.options(shelf).map { it.id }
        val m = page(app, id, scope)
        m.state.await { it.fields.size == 1 }
        m.toggleChoice(shelf, top)
        m.toggleChoice(shelf, bottom)
        val s = m.state.await { shelf in it.fieldsEarlier }
        val was = m.earlierField(shelf).last { it.fieldInput == FieldInput.Choice(listOf(top)) }
        assertEquals("Top", lostText(EnStrings, s, was))
    }

    /** P15: three recent places: this item's own earlier ones first, then the last used on this device, each once. */
    @Test
    fun recentPlacesAreTheItemsOwnThenTheDevices() = withApp { app, scope ->
        val inv = app.inventory
        val (attic, box, cellar, drawer) = listOf("Attic", "Box", "Cellar", "Drawer").map { inv.addPlace(it) }
        val id = inv.addItem("Drill", attic)
        inv.placeItem(id, box) // its own earlier place: Attic
        for ((name, place) in listOf("Saw" to attic, "Tape" to cellar, "Pins" to drawer, "Glue" to box)) inv.placeItem(inv.addItem(name), place)
        val m = page(app, id, scope)
        m.openMove()
        val s = m.state.await { it.moveRecent.size == 3 }
        assertEquals(listOf(attic, drawer, cellar), s.moveRecent.map { it.place.id })

        // Picked there, it is lit in the tree too, and Move here takes it.
        m.pickMove(drawer)
        assertTrue(m.confirmMove())
        assertEquals(drawer, app.inventory.getItem(id)?.placeId)
    }

    /** place.md decision 7: a new place from the picker is picked; one not saved is said in the picker, its name kept. */
    @Test
    fun aNewPlaceFromThePicker() = withApp { real, scope ->
        val id = real.inventory.addItem("Drill")
        val app = FailingApp(real)
        val m = page(app, id, scope)
        m.openMove()
        m.setMoveText("Attic")
        app.failing = true
        assertFalse(m.newMovePlace())
        assertTrue(m.state.value.saidInSheet)
        assertEquals("Attic", m.state.value.moveNew)
        assertNull(m.state.value.movePick)
        app.failing = false
        assertTrue(m.newMovePlace())
        assertFalse(m.state.value.saidInSheet)
        val attic = real.inventory.places().single()
        assertEquals(attic.id, m.state.await { it.moveRows.size == 1 }.movePick)
        assertNull(m.state.value.moveNew)
        assertTrue(m.confirmMove())
        assertEquals(attic.id, real.inventory.getItem(id)?.placeId)
    }
}
