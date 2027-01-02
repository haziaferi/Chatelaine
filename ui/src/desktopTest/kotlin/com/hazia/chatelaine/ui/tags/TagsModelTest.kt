package com.hazia.chatelaine.ui.tags

import com.hazia.chatelaine.data.FieldType
import com.hazia.chatelaine.data.app.AppData
import com.hazia.chatelaine.data.sync.DirectorySyncFolder
import com.hazia.chatelaine.ui.FailingApp
import com.hazia.chatelaine.ui.HookedApp
import com.hazia.chatelaine.ui.await
import com.hazia.chatelaine.ui.components.Unsaved
import com.hazia.chatelaine.ui.i18n.EnStrings
import com.hazia.chatelaine.ui.i18n.ItStrings
import com.hazia.chatelaine.ui.i18n.Strings
import com.hazia.chatelaine.ui.search.SearchModel
import com.hazia.chatelaine.ui.testApp
import com.hazia.chatelaine.ui.testDir
import com.hazia.chatelaine.ui.withApp
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The Tags screen's model (docs/design/tags.md) over a real database. */
class TagsModelTest {

    /** A model as the Tags screen on screen has it ([TagsModel.reads]), after its first read. */
    private suspend fun model(app: AppData, scope: CoroutineScope, undoMillis: Long = 10_000, strings: () -> Strings = { EnStrings }) =
        TagsModel(app, scope, { undoMillis }, strings).also { m ->
            m.reads.shown()
            m.state.await { !it.loading }
        }

    private fun TagsState.groupNames() = groups.map { it.title }
    private fun TagsState.namesIn(title: String) = groups.single { it.title == title }.tags.map { it.tag.name }

    /** R37, decision 1: the top-level tags under their kind's heading, kinds in order, then "No kind" last. */
    @Test
    fun listGroupsTopLevelTagsByKind() = withApp { app, scope ->
        val inv = app.inventory
        val kinds = inv.kinds().associate { it.name to it.id }
        val sewing = inv.addTag("sewing", kindId = kinds.getValue("function"))
        inv.addTag("cleaning", kindId = kinds.getValue("function"))
        inv.addTag("curtains", kindId = kinds.getValue("project"))
        inv.addTag("gifts")
        val skirt = inv.addTag("red skirt", sewing, kindId = kinds.getValue("function"))
        inv.addTag("hand sewing kit", sewing)
        val items = List(5) { inv.addItem("thing $it") }
        inv.tag(items.take(4), sewing)
        inv.tag(items.drop(2), skirt)

        val m = model(app, scope)
        val s = m.state.await { st -> st.groups.sumOf { it.tags.size } == 4 }

        assertEquals(listOf("Function", "Project", "No kind"), s.groupNames())
        assertEquals(listOf("cleaning", "sewing"), s.namesIn("Function"))
        assertEquals(listOf("gifts"), s.namesIn("No kind"))
        val row = s.groups[0].tags.single { it.tag.id == sewing }
        assertEquals(4, row.items)
        assertEquals(2, row.subTags)
        assertEquals("4 items · 2 sub-tags", EnStrings.tagMeta(row.items, row.subTags))
        assertEquals("4 items", EnStrings.tagMeta(4, 0))
        assertEquals("1 item · 1 sub-tag", EnStrings.tagMeta(1, 1))

        // A tag's page: its path, its count line, its sub-tags by name, its kind.
        m.open(sewing)
        val open = m.state.await { it.open != null }.open!!
        assertEquals("Top level", open.pathLine)
        assertEquals(5, open.showItems)
        assertEquals("4 carry “sewing”, 1 more through its sub-tags", open.countLine)
        assertEquals(listOf("hand sewing kit", "red skirt"), open.subTags.map { it.tag.name })
        assertEquals("Function", open.kind?.shownName)
        m.open(skirt)
        val sub = m.state.await { it.open?.tag?.id == skirt }.open!!
        assertEquals("Under sewing", sub.pathLine)
        assertEquals("3 carry “red skirt”", sub.countLine)
        assertTrue(sub.subTags.isEmpty())
        // The list marks the top-level tag the open one sits under (Windows' edge).
        assertEquals(sewing, m.state.value.openRootId)
        m.up()
        m.state.await { it.open?.tag?.id == sewing }
        m.close()
        assertNull(m.state.await { it.open == null }.openId)
    }

    /** No tags yet: the list holds no group, only New tag and Edit kinds (States). A tag with no items says so. */
    @Test
    fun noTagsYetAndATagWithNoItems() = withApp { app, scope ->
        val m = model(app, scope)
        assertTrue(m.state.value.groups.isEmpty())
        assertEquals(5, m.state.value.kinds.size)
        val id = app.inventory.addTag("gifts")
        m.state.await { it.groups.isNotEmpty() }
        m.open(id)
        val open = m.state.await { it.open != null }.open!!
        assertEquals(0, open.showItems)
        assertEquals("No items carry it yet.", open.countLine)
    }

    /**
     * R35, decision 2: the move picker offers "Top level" first and every tag path except the tag's own sub-tree; where it
     * is now is marked "now", a tag that has a child of its name "has a “sewing”", neither offered.
     */
    @Test
    fun moveLeavesOutItsOwnSubTreeAndMarksNowAndTakenParents() = withApp { app, scope ->
        val inv = app.inventory
        val function = inv.kinds().single { it.name == "function" }.id
        val sewing = inv.addTag("sewing", kindId = function)
        val skirt = inv.addTag("red skirt", sewing)
        inv.addTag("hem", skirt)
        val crafts = inv.addTag("crafts")
        inv.addTag("Sewing", crafts)
        inv.addTag("cleaning")
        val winter = inv.addTag("winter")
        val wool = inv.addTag("wool", winter)

        val m = model(app, scope)
        m.state.await { st -> st.groups.sumOf { it.tags.size } == 4 }
        m.open(sewing)
        m.state.await { it.open != null }
        m.openSheet(TagsSheet.Move)
        val s = m.state.await { it.moveTop != null }

        val top = s.moveTop!!
        assertEquals("Top level", top.path)
        assertEquals("now", top.reason)
        val paths = s.moveTargets.map { it.path }
        assertEquals(listOf("cleaning", "crafts", "crafts › Sewing", "winter", "winter › wool"), paths)
        assertEquals("has a “sewing”", s.moveTargets.single { it.path == "crafts" }.reason)
        assertTrue(s.moveTargets.filter { it.path != "crafts" }.all { it.reason == null })

        // The field narrows the paths.
        m.setMoveText("WOO")
        assertEquals(listOf("winter › wool"), m.state.await { it.moveTargets.size == 1 }.moveTargets.map { it.path })

        // Moved: the page stays open and says where it is now; a moved tag keeps its kind (decision 10).
        assertTrue(m.moveTo(wool))
        assertEquals(wool, inv.getTag(sewing)?.parentId)
        assertEquals(function, inv.getTag(sewing)?.kind)
        val after = m.state.await { it.open?.pathLine == "Under winter › wool" }
        assertNull(after.sheet)
        assertEquals(sewing, after.openId)

        // From a sub-tag, its parent is "now" and the top level is offered.
        m.openSheet(TagsSheet.Move)
        val again = m.state.await { it.moveTop != null && it.sheet == TagsSheet.Move }
        assertNull(again.moveTop!!.reason)
        assertEquals("now", again.moveTargets.single { it.path == "winter › wool" }.reason)

        // Back at the top level, it shows in its kind's group, the kind kept all along (decision 10).
        assertTrue(m.moveTo(null))
        assertNull(inv.getTag(sewing)?.parentId)
        assertEquals(function, inv.getTag(sewing)?.kind)
        val top2 = m.state.await { st -> st.groups.any { g -> g.kindId == function && g.tags.any { it.tag.id == sewing } } }
        assertEquals(listOf("sewing"), top2.namesIn("Function"))
    }

    /** A tag moved or deleted on another device while its page is open: the page closes (States). */
    @Test
    fun aTagMovedOrDeletedElsewhereClosesItsPage() = withApp { app, scope ->
        val inv = app.inventory
        val sewing = inv.addTag("sewing")
        val crafts = inv.addTag("crafts")
        val m = model(app, scope)
        m.state.await { st -> st.groups.sumOf { it.tags.size } == 2 }
        m.open(sewing)
        m.state.await { it.open != null }
        inv.setParent(sewing, crafts)
        m.state.await { it.openId == null }
        m.open(crafts)
        m.state.await { it.open != null }
        inv.deleteTag(crafts)
        m.state.await { it.openId == null }
    }

    /** R152, decision 5: the delete asks first; sewing goes, red skirt moves to the top level and its items keep it. */
    @Test
    fun deleteAsksFirstAndMovesSubTagsUp() = withApp { app, scope ->
        val inv = app.inventory
        val sewing = inv.addTag("sewing")
        val skirt = inv.addTag("red skirt", sewing)
        val items = List(6) { inv.addItem("thing $it") }
        inv.tag(items.take(4), sewing)
        inv.tag(items.drop(4), skirt)

        val m = model(app, scope)
        m.state.await { !it.loading && it.groups.isNotEmpty() }
        m.open(sewing)
        m.state.await { it.open != null }
        m.requestDelete()
        val q = assertNotNull(m.state.await { it.question != null }.question)
        assertEquals("Delete “sewing”?", q.title)
        assertEquals(
            "Its sub-tag “red skirt” moves up to the top level. 4 items lose this tag; nothing else changes. This can’t be undone.",
            q.body,
        )
        // Asking changes nothing; Keep it drops the question.
        assertNotNull(inv.getTag(sewing))
        m.cancelQuestion()
        assertNull(m.state.await { it.question == null }.question)

        m.requestDelete()
        m.state.await { it.question != null }
        m.setTyped("DELETE")
        assertTrue(m.confirmDelete())
        assertNull(inv.getTag(sewing))
        assertNull(inv.getTag(skirt)?.parentId)
        assertEquals(items.drop(4).toSet(), inv.itemsWith(skirt).map { it.id }.toSet())
        val s = m.state.await { it.openId == null && it.groups.flatMap { g -> g.tags }.any { r -> r.tag.id == skirt } }
        assertNull(s.question)
    }

    /** Decision 5's other sentences: under a parent, several sub-tags, no items. */
    @Test
    fun theDeleteQuestionSaysWhereSubTagsGo() = withApp { app, scope ->
        val inv = app.inventory
        val crafts = inv.addTag("crafts")
        val sewing = inv.addTag("sewing", crafts)
        inv.addTag("red skirt", sewing)
        inv.addTag("buttons", sewing)
        val m = model(app, scope)
        m.state.await { it.groups.isNotEmpty() }
        m.open(sewing)
        m.state.await { it.open != null }
        m.requestDelete()
        val q = m.state.await { it.question != null }.question!!
        assertEquals("Its 2 sub-tags move up under “crafts”. This can’t be undone.", q.body)
    }

    /** Decision 4: a sub-tag that would sit beside one of its name is renamed, and the question says so first. */
    @Test
    fun deleteRenamesASubTagThatWouldClash() = withApp { app, scope ->
        val inv = app.inventory
        val fabric = inv.addTag("fabric")
        val red = inv.addTag("red", fabric)
        inv.addTag("red")
        val items = List(3) { inv.addItem("ribbon $it") }
        inv.tag(items, fabric)

        val m = model(app, scope)
        m.state.await { it.groups.isNotEmpty() }
        m.open(fabric)
        m.state.await { it.open != null }
        m.requestDelete()
        val q = m.state.await { it.question != null }.question!!
        assertEquals(
            "Its sub-tag “red” moves up to the top level, renamed “red (fabric)” because a top-level “red” is already " +
                "there. 3 items lose “fabric”. This can’t be undone.",
            q.body,
        )
        m.setTyped("DELETE")
        assertTrue(m.confirmDelete())
        assertEquals("red (fabric)", inv.getTag(red)?.name)

        // Several sub-tags, one renamed; in Italian too.
        val paint = inv.addTag("paint")
        inv.addTag("red", paint)
        inv.addTag("blue", paint)
        var strings: Strings = ItStrings
        val it = model(app, scope) { strings }
        it.state.await { st -> st.groups.flatMap { g -> g.tags }.any { r -> r.tag.id == paint } }
        it.open(paint)
        it.state.await { st -> st.open != null }
        it.requestDelete()
        assertEquals(
            "Le sue 2 sub-etichette si spostano al primo livello; «red» diventa «red (paint)», perché al primo livello c’è " +
                "già «red». Non si può annullare.",
            it.state.await { st -> st.question != null }.question!!.body,
        )
        strings = EnStrings
        it.refresh()
        assertEquals(
            "Its 2 sub-tags move up to the top level; “red” becomes “red (paint)” because a top-level “red” is already " +
                "there. This can’t be undone.",
            it.state.await { st -> st.question?.title == "Delete “paint”?" }.question!!.body,
        )
    }

    /** R38: a new install offers Function, Project, Season, Place-like and Other, in the app's language. */
    @Test
    fun freshInstallOffersFiveKinds() = withApp { app, scope ->
        val en = model(app, scope)
        assertEquals(listOf("Function", "Project", "Season", "Place-like", "Other"), en.state.value.kinds.map { it.shownName })
        val it = model(app, scope) { ItStrings }
        assertEquals(listOf("Funzione", "Progetto", "Stagione", "Luogo d’uso", "Altro"), it.state.value.kinds.map { k -> k.shownName })
    }

    /** A field that still holds the name it opened with has nothing typed in it, whatever another device did since. */
    @Test
    fun aNameChangedElsewhereIsNothingTyped() = withApp { app, scope ->
        val inv = app.inventory
        val sewing = inv.addTag("sewing")
        val kind = inv.kinds().first().id
        val m = model(app, scope)
        m.state.await { !it.loading }
        m.open(sewing)
        m.openSheet(TagsSheet.Rename)
        inv.renameTag(sewing, "mending")
        m.state.await { it.open?.tag?.name == "mending" }
        assertNull(m.unsaved)
        m.editDraft("hems")
        assertEquals(Unsaved.Rename("mending"), m.unsaved)

        m.openSheet(TagsSheet.RenameKind(kind))
        inv.renameKind(kind, "Use")
        m.state.await { s -> s.kinds.any { it.shownName == "Use" } }
        assertNull(m.unsaved)
    }

    /** R82: a renamed default kind shows its new name in both languages; a user tag's name never changes with them. */
    @Test
    fun renamedKindShowsItsNewNameInBothLanguages() = withApp { app, scope ->
        val inv = app.inventory
        val function = inv.kinds().first().id
        val tag = inv.addTag("Funzione", kindId = function)
        var strings: Strings = EnStrings
        val m = model(app, scope) { strings }
        m.state.await { it.groups.isNotEmpty() }
        assertEquals("Function", m.state.value.groups.single().title)
        strings = ItStrings
        m.refresh()
        assertEquals("Funzione", m.state.await { it.kinds.first().shownName == "Funzione" }.groups.single().title)
        assertEquals("Funzione", m.state.value.groups.single().tags.single().tag.name)

        inv.renameKind(function, "Purpose")
        m.state.await { it.kinds.first().shownName == "Purpose" }
        strings = EnStrings
        m.refresh()
        val s = m.state.await { it.groups.single().title == "Purpose" }
        assertEquals("Purpose", s.kinds.first().shownName)
        assertEquals("Funzione", s.groups.single().tags.single().tag.name)
        assertEquals(tag, s.groups.single().tags.single().tag.id)
    }

    /** R47: a kind added, renamed or removed shows at once; removing always asks first. */
    @Test
    fun kindEditsShowAtOnce() = withApp { app, scope ->
        val inv = app.inventory
        val m = model(app, scope)
        m.openSheet(TagsSheet.NewKind)
        m.editDraft("  colour ")
        assertTrue(m.state.value.draftReady)
        assertTrue(m.submit())
        val added = m.state.await { it.kinds.size == 6 }.kinds.last()
        assertEquals("colour", added.shownName)
        assertNull(m.state.value.sheet)

        m.openSheet(TagsSheet.RenameKind(added.id))
        assertEquals("colour", m.state.value.draft)
        assertFalse(m.state.value.draftReady, "unchanged")
        m.editDraft("Colour")
        assertTrue(m.submit())
        m.state.await { it.kinds.last().shownName == "Colour" }

        // No tag carries it: still asked, as no undo follows (decision 6).
        m.requestRemoveKind(added.id)
        val none = m.state.value.question!!
        assertEquals("Remove the kind “Colour”?", none.title)
        assertEquals("No tag has it. This can’t be undone.", none.body)
        assertEquals(6, inv.kinds().size)
        assertTrue(m.confirmRemoveKind())
        m.state.await { it.kinds.size == 5 }

        // Two tags carry Season: the question first.
        val season = inv.kinds()[2].id
        val a = inv.addTag("winter", kindId = season)
        inv.addTag("summer", kindId = season)
        m.state.await { it.groups.isNotEmpty() }
        m.requestRemoveKind(season)
        val q = m.state.await { it.question != null }.question!!
        assertEquals("Remove the kind “Season”?", q.title)
        assertEquals("Its 2 tags move to No kind. The tags and their items stay. This can’t be undone.", q.body)
        assertEquals(5, inv.kinds().size)
        assertTrue(m.confirmRemoveKind())
        val s = m.state.await { it.kinds.size == 4 }
        assertEquals(listOf("No kind"), s.groupNames())
        assertNull(inv.getTag(a)?.kind)
        assertEquals("Its tag moves to No kind. The tag and its items stay. This can’t be undone.", EnStrings.removeKindBody(1))
    }

    /** Decision 9: a kind's name is its own among the kinds, as shown and as stored. */
    @Test
    fun kindNameTakenIsRefused() = withApp { app, scope ->
        val m = model(app, scope)
        m.openSheet(TagsSheet.NewKind)
        m.editDraft(" project")
        // The message quotes the kind as shown, not the draft's spelling.
        assertEquals("A kind called “Project” exists already.", m.state.value.draftError)
        assertFalse(m.state.value.draftReady)
        assertFalse(m.submit())
        m.editDraft("")
        assertNull(m.state.value.draftError)
        assertFalse(m.state.value.draftReady)
        // In Italian, the shown name counts too.
        val it = model(app, scope) { ItStrings }
        it.openSheet(TagsSheet.RenameKind(it.state.value.kinds[1].id))
        it.editDraft("funzione")
        assertEquals("Esiste già un tipo «Funzione».", it.state.value.draftError)
        assertEquals(5, app.inventory.kinds().size)
    }

    /** Decision 9: Save stays off while the name is blank or unchanged; a sibling's name is refused. */
    @Test
    fun renameTagToBlankIsRefused() = withApp { app, scope ->
        val inv = app.inventory
        val sewing = inv.addTag("sewing")
        inv.addTag("gifts")
        val m = model(app, scope)
        m.state.await { st -> st.groups.sumOf { it.tags.size } == 2 }
        m.open(sewing)
        m.state.await { it.open != null }
        m.openSheet(TagsSheet.Rename)
        assertEquals("sewing", m.state.value.draft)
        assertFalse(m.state.value.draftReady)
        m.editDraft("   ")
        assertFalse(m.state.value.draftReady)
        assertFalse(m.submit())
        m.editDraft("Gifts ")
        assertEquals("A top-level tag called “gifts” exists already.", m.state.value.draftError)
        assertFalse(m.submit())
        m.editDraft(" cucito ")
        assertTrue(m.submit())
        assertEquals("cucito", inv.getTag(sewing)?.name)
        m.state.await { it.open?.tag?.name == "cucito" }
    }

    /** Decision 7: a new sub-tag takes its parent's kind; a name a sibling has is refused, with the message. */
    @Test
    fun newSubTagTakesTheParentsKind() = withApp { app, scope ->
        val inv = app.inventory
        val function = inv.kinds().first().id
        val sewing = inv.addTag("sewing", kindId = function)
        val m = model(app, scope)
        m.state.await { it.groups.isNotEmpty() }
        m.open(sewing)
        m.state.await { it.open != null }
        m.openSheet(TagsSheet.NewTag(sewing))
        m.editDraft("red skirt")
        assertTrue(m.submit())
        val skirt = inv.childrenOf(sewing).single()
        assertEquals("red skirt", skirt.name)
        assertEquals(function, skirt.kind)
        m.state.await { it.open?.subTags?.size == 1 }

        m.openSheet(TagsSheet.NewTag(sewing))
        m.editDraft("Red Skirt")
        assertEquals("“sewing” has a sub-tag called “red skirt” already.", m.state.value.draftError)
        assertFalse(m.state.value.draftReady)

        // New tag: a top-level tag with no kind.
        m.openSheet(TagsSheet.NewTag(null))
        m.editDraft("SEWING")
        // The stored name, not the draft's spelling.
        assertEquals("A top-level tag called “sewing” exists already.", m.state.value.draftError)
        m.editDraft("gifts")
        assertTrue(m.submit())
        assertNull(inv.tags().single { it.name == "gifts" }.kind)
    }

    /** "Show its items": Search with only this tag as a filter and an empty field, its sub-tags' items included (R81). */
    @Test
    fun showItemsFiltersSearchByTheTag() = withApp { app, scope ->
        val inv = app.inventory
        val sewing = inv.addTag("sewing")
        val skirt = inv.addTag("red skirt", sewing)
        val gifts = inv.addTag("gifts")
        val pins = inv.addItem("Pins")
        val hem = inv.addItem("Hem tape")
        inv.addItem("Scarf")
        inv.tag(listOf(pins), sewing)
        inv.tag(listOf(hem), skirt)
        val search = SearchModel(app, scope)
        search.setText("scarf")
        search.addTagFilter(gifts)
        search.setUnplacedOnly(true)

        val m = model(app, scope)
        m.state.await { it.groups.isNotEmpty() }
        m.open(sewing)
        m.state.await { it.open != null }
        m.showItems(search)

        val s = search.state.await { st -> st.filters.map { it.id } == listOf(sewing) && st.results.size == 2 }
        assertEquals("", s.text)
        assertFalse(s.unplacedOnly)
        assertEquals(setOf(pins, hem), s.results.map { it.id }.toSet())
        // The tag closes on the way: the next visit to Tags shows the list, not its page.
        assertNull(m.state.await { it.openId == null }.open)
    }

    /** A write that fails shows the Item page's line where the undo bar sits (States); the next one that works clears it. */
    @Test
    fun aFailedWriteSaysSo() = withApp { app, scope ->
        val failing = FailingApp(app)
        val m = model(failing, scope)
        m.openSheet(TagsSheet.NewTag(null))
        m.editDraft("gifts")
        failing.failing = true
        assertFalse(m.submit())
        assertTrue(m.state.value.failed)
        assertEquals(1, m.state.value.failures)
        failing.failing = false
        m.openSheet(TagsSheet.NewTag(null))
        m.editDraft("gifts")
        assertTrue(m.submit())
        assertFalse(m.state.value.failed)
    }

    /** The sentence of one sub-tag moving up to the top level, renamed because [clash] is there already. */
    private fun renameText(sub: String, newName: String, clash: String) =
        "Its sub-tag “$sub” moves up to the top level, renamed “$newName” because a top-level “$clash” is already there."

    /**
     * Decision 4, the owner's option C: the delete question says what the delete does before it acts. A clash synced in
     * after the question was asked: Delete is refused, nothing is deleted, and the question asks again naming the
     * rename (Keep it focused, no failure line); Delete then goes ahead.
     */
    @Test
    fun aDeleteWhoseRenamesChangedAsksAgain() = withApp { app, scope ->
        val inv = app.inventory
        val fabric = inv.addTag("fabric")
        val red = inv.addTag("red", fabric)
        val hooked = HookedApp(app)
        val m = model(hooked, scope)
        m.state.await { it.groups.isNotEmpty() }
        m.open(fabric)
        m.state.await { it.open != null }
        m.requestDelete()
        assertEquals(
            "Its sub-tag “red” moves up to the top level. This can’t be undone.",
            m.state.await { it.question != null }.question!!.body,
        )
        // Off screen for a moment (its reads stopped), so the question cannot follow the change before Delete.
        m.reads.hidden()
        hooked.following.await { it == 0 }
        inv.addTag("Red")
        m.setTyped("DELETE")
        assertFalse(m.confirmDelete())
        assertNotNull(inv.getTag(fabric))
        assertEquals(fabric, inv.getTag(red)?.parentId)
        assertEquals("red", inv.getTag(red)?.name)
        val s = m.state.value
        assertFalse(s.failed)
        assertEquals(fabric, s.openId)
        assertEquals("${renameText("red", "red (fabric)", "Red")} This can’t be undone.", s.question?.body)

        m.setTyped("DELETE")
        assertTrue(m.confirmDelete())
        assertNull(inv.getTag(fabric))
        assertEquals("red (fabric)", inv.getTag(red)?.name)
    }

    /** Decision 4 and 6: an open question follows a sync while it shows: a clash that arrives, a kind's new tag. */
    @Test
    fun anOpenQuestionFollowsChanges() = withApp { app, scope ->
        val inv = app.inventory
        val fabric = inv.addTag("fabric")
        inv.addTag("red", fabric)
        val m = model(app, scope)
        m.state.await { it.groups.isNotEmpty() }
        m.open(fabric)
        m.state.await { it.open != null }
        m.requestDelete()
        m.state.await { it.question != null }
        inv.addTag("Red")
        m.state.await { it.question?.body == "${renameText("red", "red (fabric)", "Red")} This can’t be undone." }
        m.cancelQuestion()

        val colour = inv.addKind("colour")
        inv.setKind(inv.addTag("a"), colour)
        m.state.await { it.kinds.size == 6 }
        m.requestRemoveKind(colour)
        assertEquals(
            "Its tag moves to No kind. The tag and its items stay. This can’t be undone.",
            m.state.await { it.question != null }.question!!.body,
        )
        inv.setKind(inv.addTag("b"), colour)
        m.state.await { it.question?.body == "Its 2 tags move to No kind. The tags and their items stay. This can’t be undone." }
    }

    /**
     * Decision 6 (L3): Remove with a count that changed since the question is refused and asks again with the count
     * now, also when no tag had the kind as it asked.
     */
    @Test
    fun aKindRemovalWhoseCountChangedAsksAgain() = withApp { app, scope ->
        val inv = app.inventory
        val hooked = HookedApp(app)
        val colour = inv.addKind("colour")
        val a = inv.addTag("a")
        val m = model(hooked, scope)
        m.state.await { it.kinds.size == 6 && it.groups.isNotEmpty() }
        m.reads.hidden()
        hooked.following.await { it == 0 }

        // No tag has it as Remove asks; "a" gets it before the answer.
        m.requestRemoveKind(colour)
        assertEquals("No tag has it. This can’t be undone.", m.state.value.question?.body)
        inv.setKind(a, colour)
        assertFalse(m.confirmRemoveKind())
        assertTrue(inv.kinds().any { it.id == colour })
        assertEquals(colour, inv.getTag(a)?.kind)
        assertFalse(m.state.value.failed)
        assertEquals("Its tag moves to No kind. The tag and its items stay. This can’t be undone.", m.state.value.question?.body)

        // A second tag gets it while the question shows (off screen, so it is not read): Remove asks again.
        inv.setKind(inv.addTag("b"), colour)
        assertFalse(m.confirmRemoveKind())
        assertTrue(inv.kinds().any { it.id == colour })
        assertEquals(
            "Its 2 tags move to No kind. The tags and their items stay. This can’t be undone.",
            m.state.value.question?.body,
        )
        assertFalse(m.state.value.failed)
        assertTrue(m.confirmRemoveKind())
        assertTrue(inv.kinds().none { it.id == colour })
        assertNull(inv.getTag(a)?.kind)
    }

    /** M2, the owner's option A: Tags reads only while its screen is on screen; shown again, it reads at once. */
    @Test
    fun readsOnlyWhileShown() = withApp { app, scope ->
        val inv = app.inventory
        val sewing = inv.addTag("sewing")
        val hooked = HookedApp(app)
        val m = TagsModel(hooked, scope)
        inv.addItem("Pins")
        delay(300)
        assertEquals(0, hooked.uses.get())
        assertEquals(0, hooked.following.value)
        assertTrue(m.state.value.loading)

        m.reads.shown()
        m.state.await { !it.loading && it.groups.isNotEmpty() }
        hooked.following.await { it == 1 }
        m.reads.hidden()
        hooked.following.await { it == 0 }
        val read = hooked.uses.get()

        // Off screen: an item tagged is not read; the last state stays.
        inv.tag(listOf(inv.addItem("Thimble")), sewing)
        delay(300)
        assertEquals(read, hooked.uses.get())
        assertEquals(0, m.state.value.groups.single().tags.single().items)

        m.reads.shown()
        m.state.await { it.groups.single().tags.single().items == 1 }
        assertTrue(hooked.uses.get() > read)
    }

    /** L2: two quick taps on Delete delete once, with no failure line. */
    @Test
    fun twoConfirmsAtOnceDeleteOnce() = withApp { app, scope ->
        val inv = app.inventory
        val sewing = inv.addTag("sewing")
        // The first tap is held where it derives its state, so the second comes in between.
        val held = AtomicReference<Thread?>(null)
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        val m = model(app, scope) {
            if (held.compareAndSet(Thread.currentThread(), null)) {
                entered.countDown()
                release.await()
            }
            EnStrings
        }
        m.state.await { it.groups.isNotEmpty() }
        m.open(sewing)
        m.state.await { it.open != null }
        m.requestDelete()
        m.state.await { it.question != null }
        m.setTyped("DELETE")
        val one = Executors.newSingleThreadExecutor()
        try {
            val first = async(one.asCoroutineDispatcher()) {
                held.set(Thread.currentThread())
                m.confirmDelete()
            }
            check(entered.await(5, TimeUnit.SECONDS)) { "the first tap was not held" }
            val second = async(Dispatchers.Default) { m.confirmDelete() }
            val secondDone = withTimeout(5_000) { second.await() }
            release.countDown()
            val firstDone = withTimeout(5_000) { first.await() }
            assertEquals(setOf(true, false), setOf(firstDone, secondDone))
        } finally {
            release.countDown()
            one.shutdown()
        }
        assertNull(inv.getTag(sewing))
        assertFalse(m.state.value.failed)
    }

    /** L4 is in [showItemsFiltersSearchByTheTag]. L5: a kind's rename field follows a language change while unchanged. */
    @Test
    fun aKindRenameFieldFollowsTheLanguage() = withApp { app, scope ->
        var strings: Strings = EnStrings
        val m = model(app, scope) { strings }
        val function = m.state.value.kinds.first().id
        m.openSheet(TagsSheet.RenameKind(function))
        assertEquals("Function", m.state.value.draft)
        strings = ItStrings
        m.refresh()
        assertEquals("Funzione", m.state.value.draft)
        assertFalse(m.state.value.draftReady)
        assertFalse(m.submit())
        // A name the person typed stays.
        m.editDraft("Scopo")
        strings = EnStrings
        m.refresh()
        assertEquals("Scopo", m.state.value.draft)
        assertTrue(m.state.value.draftReady)
    }

    /** L5: a read in the new language lands before [TagsModel.refresh]; the unchanged field still follows. */
    @Test
    fun aKindRenameFieldFollowsTheLanguageAfterARead() = withApp { app, scope ->
        var strings: Strings = EnStrings
        val m = model(app, scope) { strings }
        val function = m.state.value.kinds.first().id
        m.openSheet(TagsSheet.RenameKind(function))
        assertEquals("Function", m.state.value.draft)
        strings = ItStrings
        app.inventory.addTag("gifts")
        m.state.await { it.groups.isNotEmpty() && it.kinds.first().shownName == "Funzione" }
        m.refresh()
        assertEquals("Funzione", m.state.value.draft)
        assertFalse(m.state.value.draftReady)
    }

    /** A Remove refused because the count changed asks again only if nothing else was opened meanwhile. */
    @Test
    fun aRefusedRemoveDoesNotCoverWhatOpenedMeanwhile() = withApp { app, scope ->
        val inv = app.inventory
        val hooked = HookedApp(app)
        val colour = inv.addKind("colour")
        inv.setKind(inv.addTag("a"), colour)
        val b = inv.addTag("b")
        val m = model(hooked, scope)
        m.state.await { it.kinds.size == 6 && it.groups.isNotEmpty() }
        m.requestRemoveKind(colour)
        m.state.await { it.question != null }
        m.reads.hidden()
        hooked.following.await { it == 0 }

        // As Remove writes, "b" gets the kind and the person opens New kind.
        val next = hooked.uses.get() + 1
        hooked.onUse = { n ->
            if (n == next) {
                runBlocking { inv.setKind(b, colour) }
                m.openSheet(TagsSheet.NewKind)
            }
        }
        assertFalse(m.confirmRemoveKind())
        hooked.onUse = null
        assertTrue(inv.kinds().any { it.id == colour })
        assertEquals(TagsSheet.NewKind, m.state.value.sheet)
        assertNull(m.state.value.question)
        assertFalse(m.state.value.failed)
    }

    /** L6: a default kind's name in the other language is taken too, while the kind still shows its built-in name. */
    @Test
    fun aKindsNameInTheOtherLanguageIsTaken() = withApp { app, scope ->
        val en = model(app, scope)
        en.openSheet(TagsSheet.NewKind)
        en.editDraft("funzione ")
        assertEquals("A kind called “Function” exists already.", en.state.value.draftError)
        assertFalse(en.state.value.draftReady)
        assertFalse(en.submit())
        val it = model(app, scope) { ItStrings }
        it.openSheet(TagsSheet.RenameKind(it.state.value.kinds.last().id))
        it.editDraft("Season")
        assertEquals("Esiste già un tipo «Stagione».", it.state.value.draftError)
        // Renamed, Function no longer holds "Funzione".
        app.inventory.renameKind(en.state.value.kinds.first().id, "Purpose")
        en.state.await { it.kinds.first().shownName == "Purpose" }
        en.editDraft("Funzione")
        assertNull(en.state.value.draftError)
        assertTrue(en.state.value.draftReady)
        assertEquals(5, app.inventory.kinds().size)
    }

    /** L7: several sub-tags renamed, joined with "; " in the order they are listed. */
    @Test
    fun severalRenamedSubTagsAreJoined() = withApp { app, scope ->
        val inv = app.inventory
        val fabric = inv.addTag("fabric")
        inv.addTag("red", fabric)
        inv.addTag("blue", fabric)
        inv.addTag("green", fabric)
        inv.addTag("Red")
        inv.addTag("BLUE")
        val m = model(app, scope)
        m.state.await { st -> st.groups.sumOf { it.tags.size } == 3 }
        m.open(fabric)
        m.state.await { it.open != null }
        m.requestDelete()
        assertEquals(
            "Its 3 sub-tags move up to the top level; “blue” becomes “blue (fabric)” because a top-level “BLUE” is " +
                "already there; “red” becomes “red (fabric)” because a top-level “Red” is already there. This can’t be undone.",
            m.state.await { it.question != null }.question!!.body,
        )
    }

    /**
     * L1: two sub-tags of one name (made on two devices, then synced) moving up together; the one renamed is so
     * because the other moves up too, and the question says that, not "a top-level … is already there".
     */
    @Test
    fun twoSubTagsOfOneNameMovingUpSaySo() = runBlocking {
        val dirs = List(3) { testDir() }
        val a = testApp(dirs[0])
        val b = testApp(dirs[1])
        val folder = DirectorySyncFolder(File(dirs[2], "sync").also { it.mkdirs() }.toPath())
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val wool = a.inventory.addTag("wool")
            a.sync(folder)
            b.sync(folder)
            a.inventory.addTag("grey", wool)
            b.inventory.addTag("Grey", wool)
            a.sync(folder)
            b.sync(folder)
            a.sync(folder)
            val moving = a.inventory.deletePreview(wool).moving
            assertEquals(2, moving.size)
            val renamed = moving.single { it.newName != null }
            val kept = moving.single { it.newName == null }

            var strings: Strings = EnStrings
            val m = model(a, scope) { strings }
            m.state.await { it.groups.isNotEmpty() }
            m.open(wool)
            m.state.await { it.open?.subTags?.size == 2 }
            m.requestDelete()
            assertEquals(
                "Its 2 sub-tags move up to the top level; “${renamed.tag.name}” becomes “${renamed.newName}” because " +
                    "“${kept.tag.name}” moves up too. This can’t be undone.",
                m.state.await { it.question != null }.question!!.body,
            )
            strings = ItStrings
            m.refresh()
            assertEquals(
                "Le sue 2 sub-etichette si spostano al primo livello; «${renamed.tag.name}» diventa «${renamed.newName}», " +
                    "perché si sposta anche un’altra sub-etichetta «${kept.tag.name}». Non si può annullare.",
                m.state.await { it.question?.title == "Eliminare «wool»?" }.question!!.body,
            )
        } finally {
            scope.coroutineContext.job.cancelAndJoin()
            a.close()
            b.close()
            dirs.forEach { it.deleteRecursively() }
        }
    }

    /**
     * The undo bar (decision 6): a kind changed, a move, a tag or kind renamed is taken back by Undo, with a line that
     * says what changed; choosing what the tag already has changes nothing and offers no Undo.
     */
    @Test
    fun undoTakesBackAKindAMoveAndARename() = withApp { app, scope ->
        val inv = app.inventory
        val kinds = inv.kinds()
        val function = kinds.single { it.name == "function" }.id
        val season = kinds.single { it.name == "season" }.id
        val sewing = inv.addTag("sewing", kindId = function)
        val winter = inv.addTag("winter")
        var strings: Strings = EnStrings
        val m = model(app, scope) { strings }
        m.open(sewing)
        m.state.await { it.open != null }

        assertFalse(m.setKind(function), "the kind it has")
        assertNull(m.state.value.undo)
        assertTrue(m.setKind(season))
        assertEquals("“sewing” now has the kind Season", m.state.await { it.undoText != null }.undoText)
        assertTrue(m.undo())
        assertEquals(function, inv.getTag(sewing)?.kind)
        assertNull(m.state.value.undoText)
        assertFalse(m.undo(), "taken once")

        assertTrue(m.setKind(null))
        assertEquals("“sewing” now has no kind", m.state.await { it.undoText != null }.undoText)
        assertTrue(m.undo())
        assertEquals(function, inv.getTag(sewing)?.kind)

        assertFalse(m.moveTo(null), "where it is")
        assertNull(m.state.value.undo)
        assertTrue(m.moveTo(winter))
        assertEquals("Moved “sewing” under “winter”", m.state.await { it.undoText != null }.undoText)
        assertTrue(m.undo())
        assertNull(inv.getTag(sewing)?.parentId)
        m.state.await { st -> st.groups.any { g -> g.tags.any { it.tag.id == sewing } } }

        // A sub-tag moved to the top level, the line in Italian.
        inv.setParent(sewing, winter)
        m.state.await { it.open?.tag?.parentId == winter }
        strings = ItStrings
        assertTrue(m.moveTo(null))
        assertEquals("Etichetta «sewing» spostata al primo livello", m.state.await { it.undoText != null }.undoText)
        assertTrue(m.undo())
        assertEquals(winter, inv.getTag(sewing)?.parentId)
        strings = EnStrings

        m.openSheet(TagsSheet.Rename)
        m.editDraft("stitching")
        assertTrue(m.submit())
        assertEquals("Renamed “sewing” to “stitching”", m.state.await { it.undoText != null }.undoText)
        assertTrue(m.undo())
        assertEquals("sewing", inv.getTag(sewing)?.name)
        m.state.await { it.open?.tag?.name == "sewing" }

        // A kind with its default name: the line shows the name as shown, Undo puts the default back.
        m.openSheet(TagsSheet.RenameKind(function))
        m.editDraft("Use")
        assertTrue(m.submit())
        assertEquals("Renamed the kind “Function” to “Use”", m.state.await { it.undoText != null }.undoText)
        assertTrue(m.undo())
        assertEquals("function", inv.kinds().single { it.id == function }.name)
        assertEquals("Function", m.state.await { st -> st.kinds.any { it.shownName == "Function" } }.kinds.single { it.id == function }.shownName)
    }

    /** The undo bar ends at the next change, and after its time; a tag deleted meanwhile takes it away. */
    @Test
    fun undoEndsAtTheNextChangeOrAfterItsTime() = withApp { app, scope ->
        val inv = app.inventory
        val season = inv.kinds().single { it.name == "season" }.id
        val sewing = inv.addTag("sewing")
        val winter = inv.addTag("winter")
        val m = model(app, scope, undoMillis = 300)
        m.open(sewing)
        m.state.await { it.open != null }

        assertTrue(m.setKind(season))
        assertTrue(m.moveTo(winter))
        // The move's bar replaced the kind's: Undo moves it back, the kind stays.
        assertTrue(m.state.value.undo is TagsUndo.Moved)
        assertTrue(m.undo())
        assertNull(inv.getTag(sewing)?.parentId)
        assertEquals(season, inv.getTag(sewing)?.kind)

        assertTrue(m.setKind(null))
        assertNotNull(m.state.value.undo)
        m.state.await { it.undo == null }
        assertFalse(m.undo())
        assertNull(inv.getTag(sewing)?.kind)

        // Deleted elsewhere while its bar shows: the bar goes.
        val m2 = model(app, scope)
        m2.open(winter)
        m2.state.await { it.open != null }
        assertTrue(m2.setKind(season))
        assertNotNull(m2.state.value.undo)
        inv.deleteTag(winter)
        m2.state.await { it.undo == null && it.undoText == null }
    }

    /**
     * Undo never overwrites a change from another device: the bar goes when what it changed is changed again there,
     * or when what it would put back is gone. A failure line takes the bar's place, and its Undo with it.
     */
    @Test
    fun undoGoesWhenItCouldNoLongerTakeBackJustThisChange() = withApp { app, scope ->
        val inv = app.inventory
        val season = inv.kinds().single { it.name == "season" }.id
        val project = inv.kinds().single { it.name == "project" }.id
        val sewing = inv.addTag("sewing", kindId = season)
        val failing = FailingApp(app)
        val m = model(failing, scope)
        m.open(sewing)
        m.state.await { it.open != null }

        // Renamed again elsewhere.
        m.openSheet(TagsSheet.Rename)
        m.editDraft("stitching")
        assertTrue(m.submit())
        m.state.await { it.undoText != null && it.open?.tag?.name == "stitching" }
        inv.renameTag(sewing, "craft")
        m.state.await { it.undo == null && it.open?.tag?.name == "craft" }
        assertFalse(m.undo())
        assertEquals("craft", inv.getTag(sewing)?.name)

        // The kind it would put back removed.
        assertTrue(m.setKind(project))
        m.state.await { it.undoText != null && it.open?.tag?.kind == project }
        inv.deleteKind(season)
        m.state.await { it.undo == null }
        assertEquals(project, inv.getTag(sewing)?.kind)

        // A failure while a bar shows.
        assertTrue(m.setKind(null))
        m.state.await { it.undoText != null }
        failing.failing = true
        m.requestRemoveKind(project)
        failing.failing = false
        assertTrue(m.state.value.failed)
        assertNull(m.state.value.undo)
        assertFalse(m.undo())
        assertNull(inv.getTag(sewing)?.kind)
    }

    /** R152 as changed 2026-12-12: the delete goes ahead only once the word is typed; capitals and spaces aside. */
    @Test
    fun deleteWaitsForTheTypedWord() = withApp { app, scope ->
        val inv = app.inventory
        val sewing = inv.addTag("sewing")
        inv.tag(listOf(inv.addItem("pins")), sewing)
        val m = model(app, scope)
        m.state.await { it.groups.isNotEmpty() }
        m.open(sewing)
        m.state.await { it.open != null }
        m.requestDelete()
        assertEquals("DELETE", m.state.await { it.question != null }.word)
        assertFalse(m.confirmDelete(), "nothing typed")
        m.setTyped("DELET")
        assertFalse(m.confirmDelete(), "not the word")
        assertNotNull(inv.getTag(sewing))
        assertNotNull(m.state.value.question, "the question stays while the word is not typed")
        m.cancelQuestion()
        m.requestDelete()
        assertEquals("", m.state.await { it.question != null }.typed, "a new question starts empty")
        m.setTyped("  delete ")
        assertTrue(m.confirmDelete())
        assertNull(inv.getTag(sewing))
    }

    /** Decision 5, R152: a tag on nothing gets the question without the word. */
    @Test
    fun aTagOnNothingNeedsNoWord() = withApp { app, scope ->
        val inv = app.inventory
        val gifts = inv.addTag("gifts")
        val m = model(app, scope)
        m.state.await { it.groups.isNotEmpty() }
        m.open(gifts)
        m.state.await { it.open != null }
        m.requestDelete()
        val s = m.state.await { it.question != null }
        assertEquals("This can’t be undone.", s.question!!.body)
        assertTrue(s.deleteReady)
        assertTrue(m.confirmDelete())
        assertNull(inv.getTag(gifts))
        assertNull(m.state.value.question)
    }

    /** Decision 5: a tag put on an item (a sync) while the plain question shows is not deleted by it: the word is asked for. */
    @Test
    fun aTagPutOnAnItemMeanwhileAsksForTheWord() = withApp { app, scope ->
        val inv = app.inventory
        val gifts = inv.addTag("gifts")
        val hooked = HookedApp(app)
        val m = model(hooked, scope)
        m.state.await { it.groups.isNotEmpty() }
        m.open(gifts)
        m.state.await { it.open != null }
        m.requestDelete()
        assertTrue(m.state.await { it.question != null }.deleteReady)
        // Off screen for a moment (its reads stopped), so the question cannot follow the change before Delete.
        m.reads.hidden()
        hooked.following.await { it == 0 }
        val scarf = inv.addItem("scarf")
        inv.tag(listOf(scarf), gifts)
        assertFalse(m.confirmDelete())
        assertNotNull(inv.getTag(gifts))
        val s = m.state.value
        assertFalse(s.failed)
        assertEquals("1 item loses this tag; nothing else changes. This can’t be undone.", s.question?.body)
        assertFalse(s.deleteReady)
        assertFalse(m.confirmDelete())

        // Back on screen the question follows the tag itself: on nothing again, it asks for no word.
        m.reads.shown()
        inv.untag(listOf(scarf), gifts)
        m.state.await { it.question != null && it.deleteReady }
        assertTrue(m.confirmDelete())
        assertNull(inv.getTag(gifts))
    }

    /** The word follows the app's language (R18): ELIMINA in Italian. */
    @Test
    fun theWordFollowsTheLanguage() = withApp { app, scope ->
        val sewing = app.inventory.addTag("sewing")
        app.inventory.tag(listOf(app.inventory.addItem("pins")), sewing)
        val m = model(app, scope) { ItStrings }
        m.state.await { it.groups.isNotEmpty() }
        m.open(sewing)
        m.state.await { it.open != null }
        m.requestDelete()
        assertEquals("ELIMINA", m.state.await { it.question != null }.word)
        m.setTyped("DELETE")
        assertFalse(m.confirmDelete())
        m.setTyped("Elimina")
        assertTrue(m.confirmDelete())
    }

    /** R152: the question counts the places that carry the tag, not items in the trash, and names the fields it gives. */
    @Test
    fun theDeleteQuestionCountsPlacesAndNamesTheFields() = withApp { app, scope ->
        val inv = app.inventory
        val fabric = inv.addTag("fabric")
        val items = listOf("Ribbon", "Lace", "Old lace").map { inv.addItem(it) }
        inv.tag(items, fabric)
        inv.trashItem(items.last())
        inv.tagPlace(inv.addPlace("Drawer"), fabric)
        val m = model(app, scope)
        m.state.await { it.groups.isNotEmpty() }
        m.open(fabric)
        m.state.await { it.open != null }
        m.requestDelete()
        assertEquals(
            "2 items and 1 place lose this tag; nothing else changes. This can’t be undone.",
            m.state.await { it.question != null }.question!!.body,
        )
        m.cancelQuestion()

        for (name in listOf("Colour", "Size")) app.fields.attachToTag(app.fields.define(name, FieldType.TEXT), fabric)
        m.requestDelete()
        assertEquals(
            "2 items and 1 place lose this tag. The fields “Colour” and “Size” no longer show where only this tag put " +
                "them. This can’t be undone.",
            m.state.await { it.question != null }.question!!.body,
        )
    }

    /** The move picker ignores accents, as Search does. */
    @Test
    fun theMovePickerIgnoresAccents() = withApp { app, scope ->
        val beans = app.inventory.addTag("grani")
        app.inventory.addTag("caffè")
        app.inventory.addTag("cleaning")
        val m = model(app, scope)
        m.state.await { st -> st.groups.sumOf { it.tags.size } == 3 }
        m.open(beans)
        m.state.await { it.open != null }
        m.openSheet(TagsSheet.Move)
        m.state.await { it.moveTargets.size == 2 }
        m.setMoveText("caffe")
        assertEquals(listOf("caffè"), m.state.await { it.moveTargets.size == 1 }.moveTargets.map { it.path })
    }

    /** R46: what carries a tag also has the fields of the tags above it, so losing the tag loses those too. */
    @Test
    fun theDeleteQuestionNamesTheFieldsOfTheTagsAbove() = withApp { app, scope ->
        val inv = app.inventory
        val clothes = inv.addTag("clothes")
        val shirts = inv.addTag("shirts", clothes)
        val linen = inv.addTag("linen shirts", shirts)
        app.fields.attachToTag(app.fields.define("Size", FieldType.TEXT), clothes)
        inv.tag(listOf(inv.addItem("Blue shirt")), linen)
        val m = model(app, scope)
        m.state.await { it.groups.isNotEmpty() }

        suspend fun fields(): List<String> = inv.deletePreview(shirts).fields.map { it.name }
        // Only its sub-tag's items: they keep Size, as linen shirts moves up under clothes.
        assertEquals(emptyList(), fields())
        inv.tag(listOf(inv.addItem("White shirt")), shirts)
        assertEquals(listOf("Size"), fields())
        m.open(shirts)
        m.state.await { it.open?.tag?.id == shirts }
        m.requestDelete()
        val body = m.state.await { it.question != null }.question!!.body
        assertTrue("“Size”" in body, body)
        assertFalse("nothing else changes" in body, body)
    }

    /** Decision 4: it follows the places and the fields it names too, also when only they change. */
    @Test
    fun anOpenQuestionFollowsPlacesAndFields() = withApp { app, scope ->
        val inv = app.inventory
        val wearable = inv.addTag("wearable")
        val shed = inv.addPlace("Shed")
        val m = model(app, scope)
        m.state.await { it.groups.isNotEmpty() }
        m.open(wearable)
        m.state.await { it.open != null }
        m.requestDelete()
        m.state.await { it.question != null }
        inv.tagPlace(shed, wearable)
        m.state.await { it.question != null && "1 place" in it.question!!.body }
        app.fields.define("Size", FieldType.TEXT, tagIds = listOf(wearable))
        m.state.await { it.question != null && "“Size”" in it.question!!.body }
    }
}
