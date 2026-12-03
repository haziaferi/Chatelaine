package com.hazia.chatelaine.ui.tags

import com.hazia.chatelaine.data.app.AppData
import com.hazia.chatelaine.ui.FailingApp
import com.hazia.chatelaine.ui.await
import com.hazia.chatelaine.ui.i18n.EnStrings
import com.hazia.chatelaine.ui.i18n.ItStrings
import com.hazia.chatelaine.ui.i18n.Strings
import com.hazia.chatelaine.ui.search.SearchModel
import com.hazia.chatelaine.ui.withApp
import kotlinx.coroutines.CoroutineScope
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The Tags screen's model (docs/design/tags.md) over a real database. */
class TagsModelTest {

    private suspend fun model(app: AppData, scope: CoroutineScope, strings: () -> Strings = { EnStrings }) =
        TagsModel(app, scope, strings).also { m -> m.state.await { !it.loading } }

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
        val sewing = inv.addTag("sewing")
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
        val after = m.state.await { it.open?.pathLine == "Under winter › wool" }
        assertNull(after.sheet)
        assertEquals(sewing, after.openId)

        // From a sub-tag, its parent is "now" and the top level is offered.
        m.openSheet(TagsSheet.Move)
        val again = m.state.await { it.moveTop != null && it.sheet == TagsSheet.Move }
        assertNull(again.moveTop!!.reason)
        assertEquals("now", again.moveTargets.single { it.path == "winter › wool" }.reason)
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
            "Le sue 2 sottoetichette salgono al primo livello; «red» diventa «red (paint)», perché al primo livello c’è " +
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
        assertEquals(listOf("Funzione", "Progetto", "Stagione", "Tipo luogo", "Altro"), it.state.value.kinds.map { k -> k.shownName })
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

    /** R47: a kind added, renamed or removed shows at once; removing asks first only when tags carry the kind. */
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

        // No tag carries it: removed at once.
        m.requestRemoveKind(added.id)
        assertNull(m.state.value.question)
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
        assertEquals("A kind called “project” exists already.", m.state.value.draftError)
        assertFalse(m.state.value.draftReady)
        assertFalse(m.submit())
        m.editDraft("")
        assertNull(m.state.value.draftError)
        assertFalse(m.state.value.draftReady)
        // In Italian, the shown name counts too.
        val it = model(app, scope) { ItStrings }
        it.openSheet(TagsSheet.RenameKind(it.state.value.kinds[1].id))
        it.editDraft("funzione")
        assertEquals("Esiste già un tipo «funzione».", it.state.value.draftError)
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
        assertEquals("A top-level tag called “Gifts” exists already.", m.state.value.draftError)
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
        assertEquals("“sewing” has a sub-tag called “Red Skirt” already.", m.state.value.draftError)
        assertFalse(m.state.value.draftReady)

        // New tag: a top-level tag with no kind.
        m.openSheet(TagsSheet.NewTag(null))
        m.editDraft("SEWING")
        assertEquals("A top-level tag called “SEWING” exists already.", m.state.value.draftError)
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
}
