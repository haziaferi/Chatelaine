package com.hazia.chatelaine.ui.i18n

import com.hazia.chatelaine.ui.settings.ResumedBy
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Every text of the app in both languages, as docs/design/sentences.md writes it: the page to proofread. First the
 * sentences built from a count, a day, a name or a list, since a wrong article, gender or plural shows only once the
 * number is filled in; then the fixed ones, in the order [Strings] has them, by screen.
 * After a change of wording the test fails and leaves the new page in ui/build/sentences.md, to read and copy over.
 */
class SentencesTest {

    /** What the sentences are about, in one language. */
    private class Words(
        val item: String, val items: List<String>, val place: String, val inner: String, val tag: String, val sub: String,
        val subs: List<String>, val other: String, val kind: String, val field: String, val fields: List<String>, val type: String,
        val word: String, val places: List<String>, val placeWithE: String,
    )

    private val words = mapOf(
        AppLanguage.IT to Words(
            "Forbici", listOf("Forbici", "Spugne", "Candeggina", "Batterie"), "Bagno", "Casa › Bagno › Mobiletto", "vestiti",
            "gonna rossa", listOf("rosso", "lana"), "pittura", "Funzione", "Marca", listOf("Taglia", "Colore", "Materiale", "Stagione"),
            "Testo", "ELIMINA", listOf("Bagno", "Armadio", "Cantina", "Garage"), "Entrata",
        ),
        AppLanguage.EN to Words(
            "Scissors", listOf("Scissors", "Sponges", "Bleach", "Batteries"), "Bathroom", "Home › Bathroom › Cabinet", "clothes",
            "red skirt", listOf("red", "wool"), "paint", "Function", "Brand", listOf("Size", "Colour", "Material", "Season"),
            "Text", "DELETE", listOf("Bathroom", "Wardrobe", "Cellar", "Garage"), "Entrance",
        ),
    )

    private class Row(val name: String, val case: String, val text: Strings.(Words) -> String?)

    private fun counts(name: String, vararg n: Int, text: Strings.(Words, Int) -> String?) =
        n.map { count -> Row(name, "$count") { text(it, count) } }

    private fun one(name: String, case: String = "", text: Strings.(Words) -> String?) = listOf(Row(name, case, text))

    private fun moment(day: Day, date: Int = 8) = Moment(day, date, 12, 18, 5)

    private val rows: List<Row> = listOf(
        // Search, the selection and Quick add.
        AppLanguage.entries.flatMap { l -> one("languageName", l.name) { languageName(l) } },
        counts("filterNotPlaced", 1, 3) { _, n -> filterNotPlaced(n) },
        one("countSpoken", "3") { countSpoken(3, false) },
        one("countSpoken", "about 3") { countSpoken(3, true) },
        one("removeFilter") { removeFilter(it.tag) },
        counts("itemCount", 0, 1, 2) { _, n -> itemCount(n) },
        counts("selectedCount", 1, 2) { _, n -> selectedCount(n) },
        counts("selectAll", 1, 2) { _, n -> selectAll(n) },
        one("selectItem") { selectItem(it.item) },
        counts("addTagTitle", 1, 2) { _, n -> addTagTitle(n) },
        counts("removeTagTitle", 1, 2) { _, n -> removeTagTitle(n) },
        one("onCount", "1 of 3") { onCount(1, 3) },
        one("addAsNewTag") { addAsNewTag(it.tag) },
        counts("removedTag", 1, 2) { w, n -> removedTag(w.tag, n) },
        counts("addedTag", 1, 2) { w, n -> addedTag(w.tag, n) },
        one("emptyResultsTitle") { emptyResultsTitle(it.item) },
        counts("addedCount", 1, 2) { _, n -> addedCount(n) },
        one("newPlaceNamed") { newPlaceNamed(it.place) },
        one("addedItem") { addedItem(it.item) },
        one("saveFailed") { saveFailed(it.item) },
        one("saveFailedWindows") { saveFailedWindows(it.item) },
        counts("moveManyTitle", 1, 2) { _, n -> moveManyTitle(n) },
        counts("movedMany", 1, 2) { w, n -> movedMany(n, w.place) },
        counts("photosStillRight", 1, 2, 3, 4) { w, n -> photosStillRight(w.places.take(n)) },
        one("photosStillRight", "2, the last with an E") { photosStillRight(listOf(it.place, it.placeWithE)) },
        one("retakeThem", "one photo") { retakeThem(false) },
        one("retakeThem", "several") { retakeThem(true) },
        // The Item page.
        one("nameNeeded") { nameNeeded(it.item) },
        one("removeTagNamed") { removeTagNamed(it.tag) },
        one("tagRemovedOne") { tagRemovedOne(it.tag) },
        one("splitTitle") { splitTitle(it.item) },
        one("splitWhy") { splitWhy(it.item) },
        counts("splitMakesCounted", 2) { _, n -> splitMakesCounted(n) },
        counts("splitMakes", 2) { _, n -> splitMakes(n) },
        counts("splitConfirm", 2) { _, n -> splitConfirm(n) },
        counts("splitDone", 2) { w, n -> splitDone(w.item, n) },
        one("earlierNow") { earlierNow(it.item) },
        one("itemSaveFailedNamed") { itemSaveFailedNamed(it.item) },
        counts("itemSaveFailedMore", 1, 2) { w, n -> itemSaveFailedMore(w.item, n) },
        one("shortDate", "8 Dec") { shortDate(8, 12, 18, 5) },
        one("shortDateYear", "8 Dec") { shortDateYear(8, 12, 2026, 18, 5) },
        one("valueFromDevice") { valueFromDevice(deviceThisPc, shortDateYear(8, 12, 2026, 18, 5)) },
        one("deleteTitle") { deleteTitle(it.item) },
        one("nameStays") { nameStays(it.tag) },
        one("deletedItem") { deletedItem(it.item) },
        one("takenOutLine") { takenOutLine(it.inner) },
        one("photoOf") { photoOf(it.item) },
        one("openPlace") { openPlace(it.place) },
        // The Tags screen.
        listOf("kind-function", "kind-project", "kind-season").flatMap { id -> one("kindName", id) { kindName(id) } },
        one("tagMeta", "1, none") { tagMeta(1, 0) },
        one("tagMeta", "2, 1 sub-tag") { tagMeta(2, 1) },
        one("tagMeta", "2, 2 sub-tags") { tagMeta(2, 2) },
        one("renameKindNamed") { renameKindNamed(it.kind) },
        one("removeKindNamed") { removeKindNamed(it.kind) },
        one("tagUnder") { tagUnder(it.tag) },
        counts("showItems", 1, 2) { _, n -> showItems(n) },
        one("tagCount", "1, none more") { tagCount(1, it.tag, 0) },
        one("tagCount", "none, 1 through a sub-tag") { tagCount(0, it.tag, 1) },
        one("tagCount", "none, 2 through sub-tags") { tagCount(0, it.tag, 2) },
        one("tagCount", "2, 1 more") { tagCount(2, it.tag, 1) },
        one("tagCount", "2, 2 more") { tagCount(2, it.tag, 2) },
        one("addItemsTitle") { addItemsTitle(it.tag) },
        one("pickedCount", "0") { pickedCount(0, 0, 0) },
        one("pickedCount", "1 to add") { pickedCount(1, 0, 0) },
        one("pickedCount", "2 to add, 1 to take off, 1 hidden") { pickedCount(2, 1, 1) },
        one("pickedCount", "1 to add, 2 to take off, 2 hidden") { pickedCount(1, 2, 2) },
        one("saveTagging", "0") { saveTagging(0, 0) },
        one("saveTagging", "1 to add") { saveTagging(1, 0) },
        one("saveTagging", "2 to take off") { saveTagging(0, 2) },
        one("saveTagging", "1 and 1") { saveTagging(1, 1) },
        one("throughSubTag") { throughSubTag("${it.tag} › ${it.sub}") },
        one("leaveBody", "1 to add") { leaveBody(1, 0, it.tag) },
        one("leaveBody", "2 to add") { leaveBody(2, 0, it.tag) },
        one("leaveBody", "1 to take off") { leaveBody(0, 1, it.tag) },
        one("leaveBody", "1 and 1") { leaveBody(1, 1, it.tag) },
        one("kindIs") { kindIs(it.kind) },
        one("kindIs", "no kind") { kindIs(kindNone) },
        one("moveTitle") { moveTitle(it.tag) },
        one("moveWhy") { moveWhy(it.tag) },
        one("hasChildNamed") { hasChildNamed(it.tag) },
        one("kindTitle") { kindTitle(it.tag) },
        one("newSubTagWhere") { newSubTagWhere(it.tag) },
        one("tagTakenTop") { tagTakenTop(it.tag) },
        one("tagTakenUnder") { tagTakenUnder(it.tag, it.sub) },
        one("renameTagTitle") { renameTagTitle(it.tag) },
        one("renameKindTitle") { renameKindTitle(it.kind) },
        one("kindTaken") { kindTaken(it.kind) },
        one("deleteTagTitle") { deleteTagTitle(it.tag) },
        counts("deleteTagSubsTop", 1, 2) { w, n -> deleteTagSubsTop(n, w.sub) },
        counts("deleteTagSubsUnder", 1, 2) { w, n -> deleteTagSubsUnder(n, w.sub, w.tag) },
        one("deleteTagRenamed", "to the top, a tag is there") {
            deleteTagRenamed(SubTagRenamed(it.subs[0], "${it.subs[0]} (${it.other})", it.subs[0]), null)
        },
        one("deleteTagRenamed", "under a tag, another goes up with it") {
            deleteTagRenamed(SubTagRenamed(it.subs[0], "${it.subs[0]} (${it.other})", it.subs[0], alongside = true), it.tag)
        },
        one("deleteTagSubsRenamed", "2 of 3, under a tag") { w ->
            deleteTagSubsRenamed(3, w.subs.map { SubTagRenamed(it, "$it (${w.other})", it) }, w.tag)
        },
        one("deleteTagLoses", "1 item, nothing else") { deleteTagLoses(1, 0, null, true) },
        one("deleteTagLoses", "2 items, 1 place") { deleteTagLoses(2, 1, null, false) },
        one("deleteTagLoses", "1 item, a sub-tag renamed") { deleteTagLoses(1, 0, it.other, false) },
        counts("deleteTagFields", 1, 2, 3, 4) { w, n -> deleteTagFields(w.fields.take(n)) },
        one("removeKindTitle") { removeKindTitle(it.kind) },
        counts("removeKindBody", 0, 1, 2) { _, n -> removeKindBody(n) },
        one("tagKindSet") { tagKindSet(it.tag, it.kind) },
        one("tagKindCleared") { tagKindCleared(it.tag) },
        one("tagMovedUnder") { tagMovedUnder(it.sub, it.tag) },
        one("tagMovedTop") { tagMovedTop(it.sub) },
        one("tagRenamed") { tagRenamed(it.tag, it.other) },
        one("kindRenamed") { kindRenamed(it.kind, it.other) },
        // Settings.
        one("syncedAt", "today") { syncedAt(moment(Day.Today)) },
        one("syncedAt", "yesterday") { syncedAt(moment(Day.Yesterday)) },
        listOf(1, 7, 8, 11).flatMap { d -> one("syncedAt", "$d Dec") { syncedAt(moment(Day.Earlier, d)) } },
        one("lastSyncedAt", "never") { lastSyncedAt(null) },
        listOf(7, 8, 11).flatMap { d -> one("lastSyncedAt", "$d Dec") { lastSyncedAt(moment(Day.Earlier, d)) } },
        one("lastBackup", "never") { lastBackup(null) },
        one("lastBackup", "yesterday") { lastBackup(moment(Day.Yesterday)) },
        listOf(7, 8, 11).flatMap { d -> one("lastBackup", "$d Dec") { lastBackup(moment(Day.Earlier, d)) } },
        one("lastBackupHeld", "never") { lastBackupHeld(null) },
        one("lastBackupHeld", "yesterday") { lastBackupHeld(moment(Day.Yesterday)) },
        one("lastBackupHeld", "8 Dec") { lastBackupHeld(moment(Day.Earlier)) },
        AppLanguage.entries.flatMap { l -> one("languageDevice", l.name) { languageDevice(l) } },
        counts("noticeKept", 0, 1, 2) { _, n -> noticeKept("chatelaine-2026-12-08.db", n) },
        ResumedBy.entries.flatMap { by -> one("noticeDoneBody", by.name) { noticeDoneBody(by, "chatelaine-2026-12-08.db") } },
        one("restoreNotBackup") { restoreNotBackup("notes.zip") },
        one("startBackupsBody", "never") { startBackupsBody(null, null) },
        listOf(7, 8, 11).flatMap { d -> one("startBackupsBody", "$d Dec") { startBackupsBody(d, 12) } },
        one("dataFolderUnusable") { dataFolderUnusable("C:\\Chatelaine") },
        one("databaseUnopenable") { databaseUnopenable("C:\\Chatelaine") },
        // Places and the Place page.
        one("placesHeading", "no sites") { placesHeading(false) },
        one("placesHeading", "under the sites") { placesHeading(true) },
        one("placeCount", "0") { placeCount(0, 0) },
        one("placeCount", "1 item, 1 place") { placeCount(1, 1) },
        one("placeCount", "2 items, 2 places") { placeCount(2, 2) },
        one("newPlaceWhere", "a place") { newPlaceWhere(false) },
        one("newPlaceWhere", "a site") { newPlaceWhere(true) },
        one("movePlaceTitle") { movePlaceTitle(it.place) },
        one("deletePlaceTitle") { deletePlaceTitle(it.place) },
        one("deletePlaceBody", "0") { deletePlaceBody(0, 0, it.place) },
        one("deletePlaceBody", "1 item") { deletePlaceBody(1, 0, it.place) },
        one("deletePlaceBody", "1 item, 1 place") { deletePlaceBody(1, 1, it.place) },
        one("deletePlaceBody", "2 items, 2 places") { deletePlaceBody(2, 2, it.place) },
        one("deleteSiteBody", "0") { deleteSiteBody(0, 0) },
        one("deleteSiteBody", "1 item") { deleteSiteBody(1, 0) },
        one("deleteSiteBody", "1 item, 1 place") { deleteSiteBody(1, 1) },
        one("deleteSiteBody", "2 items, 2 places") { deleteSiteBody(2, 2) },
        one("deleteSiteBody", "2 places") { deleteSiteBody(0, 2) },
        one("deleteTopPlaceBody", "0") { deleteTopPlaceBody(0, 0) },
        one("deleteTopPlaceBody", "1 place") { deleteTopPlaceBody(0, 1) },
        one("deleteTopPlaceBody", "2 places") { deleteTopPlaceBody(0, 2) },
        one("deleteTopPlaceBody", "1 item, 1 place") { deleteTopPlaceBody(1, 1) },
        one("deleteTopPlaceBody", "2 items, 2 places") { deleteTopPlaceBody(2, 2) },
        one("placeNameNeeded") { placeNameNeeded(it.place) },
        one("typeWord") { typeWord(it.word) },
        listOf(false, true).flatMap { many ->
            val case = if (many) "several" else "one"
            one("photoAsk", case) { photoAsk(it.item, many) } + one("stillRight", case) { stillRight(many) } +
                one("itsOutdated", case) { itsOutdated(many) } + one("outdatedHint", case) { outdatedHint(many) }
        },
        // The trash.
        counts("trashSummary", 0, 1, 2) { _, n -> trashSummary(n) },
        counts("daysLeft", 1, 2) { _, n -> daysLeft(n) },
        one("restoreNamed") { restoreNamed(it.item) },
        one("restoredIn") { restoredIn(it.item, it.place) },
        one("restoredUnplaced") { restoredUnplaced(it.item) },
        one("restoredNoPlace") { restoredNoPlace(it.item) },
        counts("emptyTrashBody", 1, 2) { _, n -> emptyTrashBody(n) },
        // Fields.
        one("fieldsCount", "0") { fieldsCount(0, 0) },
        one("fieldsCount", "1 and 3") { fieldsCount(1, 3) },
        one("fieldsCount", "2 and 0") { fieldsCount(2, 0) },
        one("fieldWhere", "nothing") { fieldWhere(it.type, emptyList(), 0, 0) },
        one("fieldWhere", "1 tag") { fieldWhere(it.type, listOf(it.tag), 0, 0) },
        one("fieldWhere", "1 tag, 2 items") { fieldWhere(it.type, listOf(it.tag), 2, 0) },
        one("fieldWhere", "2 tags") { fieldWhere(it.type, listOf(it.tag, it.other), 0, 0) },
        one("fieldWhere", "2 tags, 1 item, 1 place") { fieldWhere(it.type, listOf(it.tag, it.other), 1, 1) },
        one("fieldWhere", "2 places") { fieldWhere(it.type, emptyList(), 0, 2) },
        one("fieldNameTaken") { fieldNameTaken(it.field) },
        one("fieldNameKept") { fieldNameKept(it.field, it.fields[0]) },
        one("fieldHidden") { fieldHidden(it.type) },
        one("fieldTypeFolded") { fieldTypeFolded(it.type) },
        one("linkSelf", "an item") { linkSelf(false) },
        one("linkSelf", "a place") { linkSelf(true) },
        one("linkNothing") { linkNothing(it.item) },
        one("linkRemoved") { linkRemoved(it.item, it.field) },
        one("fieldRemovedOne") { fieldRemovedOne(it.field) },
        one("fieldTypeFixed") { fieldTypeFixed(it.type) },
        counts("choiceCount", 0, 1, 2) { _, n -> choiceCount(n) },
        counts("choiceName", 2) { _, n -> choiceName(n) },
        listOf("expiry_date", "opened_on", "months_after_opening", "brand", "model", "purchase_date").flatMap { key ->
            one("presetName", key) { presetName(key) ?: "(as stored)" }
        },
        listOf("g", "pieces", "packs", "months").flatMap { u ->
            one("unitName", "$u, 1") { "1 " + unitName(u, true) } + one("unitName", "$u, 2") { "2 " + unitName(u, false) }
        },
        one("fieldDate", "a day") { fieldDate(8, 3, 2027) },
        one("fieldDate", "a month") { fieldDate(null, 3, 2027) },
        one("dateHint", "a day") { dateHint(false) },
        one("dateHint", "a month") { dateHint(true) },
        one("openLinkOf") { openLinkOf(it.field) },
        one("takeOffTag") { takeOffTag(it.tag) },
        one("onItem") { onItem(it.item) },
        one("presetOnSingleItems", "0") { presetOnSingleItems(0, 0) },
        one("presetOnSingleItems", "1 item") { presetOnSingleItems(1, 0) },
        one("presetOnSingleItems", "2 items, 1 place") { presetOnSingleItems(2, 1) },
        one("presetOnSingleItems", "2 places") { presetOnSingleItems(0, 2) },
        one("removeChoiceTitle") { removeChoiceTitle(it.subs[0]) },
        counts("removeChoiceBody", 0, 1, 2) { _, n -> removeChoiceBody(n) },
        one("deleteFieldTitle") { deleteFieldTitle(it.field) },
        counts("deleteFieldBody", 0, 1, 2) { _, n -> deleteFieldBody(n) },
        // Photos, marks and the camera.
        one("photoCount", "1 of 2") { photoCount(it.item, 1, 2) },
        counts("deletePhotoBody", 0, 1, 2) { w, n -> deletePhotoBody(w.place, n) },
        one("photoOutdatedLine", "one") { photoOutdatedLine(false) },
        one("photoOutdatedLine", "several") { photoOutdatedLine(true) },
        one("photoOutdatedAddDesk", "one") { photoOutdatedAddDesk(false) },
        one("photoOutdatedAddDesk", "several") { photoOutdatedAddDesk(true) },
        one("markItemsOf") { markItemsOf(it.place) },
        counts("markedCount", 1, 2) { _, n -> markedCount(n) },
        one("notMarkedYet", "1") { notMarkedYet(it.item) },
        one("notMarkedYet", "2") { notMarkedYet(it.items.take(2).joinToString(", ")) },
        counts("markedTimes", 1, 2) { _, n -> markedTimes(n) },
        one("noItemCalled") { noItemCalled(it.item) },
        one("newItemNamed") { newItemNamed(it.item) },
        one("madeHere") { madeHere(it.place) },
        one("removeMarkOn") { removeMarkOn(it.item) },
        one("markRemoved") { markRemoved(it.item) },
        one("movedHere") { movedHere(it.item) },
        counts("replacePhotoBody", 1, 2) { _, n -> replacePhotoBody(n) },
    ).flatten()

    private fun page(): List<String> = PAGE_HEAD.lines() + rows.map { row ->
        val case = if (row.case.isEmpty()) "" else " (${row.case})"
        "| `${row.name}`$case | " + listOf(AppLanguage.IT, AppLanguage.EN).joinToString(" | ") { l ->
            row.text(stringsFor(l), words.getValue(l)).toString().trim()
        } + " |"
    } + FIXED_HEAD.lines().let { listOf("") + it } + fixed()

    /** The fixed texts, under the heading of their screen. */
    private fun fixed(): List<String> {
        val source = File("src/commonMain/kotlin/com/hazia/chatelaine/ui/i18n/Strings.kt").readLines()
        var screen = ""
        return source.flatMap { line ->
            HEADING.find(line)?.let { screen = it.groupValues[1] }
            val name = FIXED.find(line)?.groupValues?.get(1) ?: return@flatMap emptyList()
            val get = Strings::class.java.getMethod("get" + name.replaceFirstChar { it.uppercase() })
            val texts = listOf(AppLanguage.IT, AppLanguage.EN).map { l ->
                val text = get.invoke(stringsFor(l))
                if (text is List<*>) text.joinToString(" · ") else text.toString()
            }
            val heading = screen.takeIf { it.isNotEmpty() }?.let { listOf("| **$it** | | |") }.orEmpty()
            screen = ""
            heading + "| `$name` | ${texts.joinToString(" | ")} |"
        }
    }

    /** Each sentence reads as the page the owner proofreads has it. */
    @Test
    fun everySentenceReadsAsThePageHasIt() {
        val now = page()
        File("build/sentences.md").apply { parentFile.mkdirs() }.writeText(now.joinToString("\n", postfix = "\n"))
        val written = File("../docs/design/sentences.md").takeIf { it.exists() }?.readLines().orEmpty()
        val changed = now.filter { it !in written } + written.filter { it !in now }.map { "gone: $it" }
        assertEquals(emptyList(), changed, "docs/design/sentences.md does not have these; the page as it is now: ui/build/sentences.md")
        assertEquals(now, written)
    }

    /** A sentence function added to [Strings] has a row on the page. */
    @Test
    fun noSentenceIsLeftOut() {
        val functions = Strings::class.java.methods.filter { it.parameterCount > 0 && it.declaringClass == Strings::class.java }
        assertEquals(emptyList(), functions.map { it.name }.distinct().sorted() - rows.map { it.name }.toSet())
    }

    private companion object {
        val PAGE_HEAD = """
            # Sentences

            Every text of the app in both languages, for proofreading: first the sentences built from a count, a date, a
            name or a list, then the fixed texts, by screen. `SentencesTest` compares this page with the app; after a change
            of wording, copy `ui/build/sentences.md` here.

            | Text | Italiano | English |
            |---|---|---|
        """.trimIndent()

        val FIXED_HEAD = """
            ## Fixed texts

            | Text | Italiano | English |
            |---|---|---|
        """.trimIndent()

        /** "// ---- Tags (docs/design/tags.md) ----": the screen. */
        val HEADING = Regex("""^ {4}// -{4} (.+?)(?: \(.*)? -{4}$""")
        val FIXED = Regex("""^ {4}val (\w+): """)
    }
}
