package com.hazia.chatelaine.ui.fields

import com.hazia.chatelaine.data.FIELD_ATTACH
import com.hazia.chatelaine.data.FIELD_DEF
import com.hazia.chatelaine.data.FIELD_OPTION
import com.hazia.chatelaine.data.FIELD_VALUE
import com.hazia.chatelaine.data.FieldDef
import com.hazia.chatelaine.data.FieldNameTaken
import com.hazia.chatelaine.data.FieldType
import com.hazia.chatelaine.data.ITEM
import com.hazia.chatelaine.data.PLACE_TABLE
import com.hazia.chatelaine.data.Presets
import com.hazia.chatelaine.data.TAG
import com.hazia.chatelaine.data.Tag
import com.hazia.chatelaine.data.app.AppData
import com.hazia.chatelaine.data.byName
import com.hazia.chatelaine.data.foldForSearch
import com.hazia.chatelaine.data.searchWords
import com.hazia.chatelaine.ui.LateFailure
import com.hazia.chatelaine.ui.LateFailures
import com.hazia.chatelaine.ui.Saves
import com.hazia.chatelaine.ui.components.Unsaved
import com.hazia.chatelaine.ui.ScreenReads
import com.hazia.chatelaine.ui.Unseen
import com.hazia.chatelaine.ui.i18n.EnStrings
import com.hazia.chatelaine.ui.i18n.Strings
import com.hazia.chatelaine.ui.search.tagPath
import com.hazia.chatelaine.ui.selection.tagNamed
import kotlinx.coroutines.sync.Mutex
import com.hazia.chatelaine.ui.selection.UNDO_MILLIS
import com.hazia.chatelaine.ui.wrote
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.time.Clock

/** The units R44 offers a number, as chips (fields.md, `field-unit-N`). */
val FIELD_UNITS = listOf("g", "kg", "ml", "l", "pieces", "packs", "cm", "months")

/** A row of the list (fields.md decision 2): the field, the names of its tags, and how many single items and places. */
data class FieldRow(val def: FieldDef, val tags: List<String>, val items: Int, val places: Int)

/** What a new field opened from an item's or a place's page goes on (R46): "On Bleach". */
sealed interface FieldOn {
    val id: String
    val name: String

    data class Item(override val id: String, override val name: String) : FieldOn
    data class Place(override val id: String, override val name: String) : FieldOn
}

/**
 * The new field's form (decision 3): its name, its [type] (null until one is picked), the type's settings, the tags it
 * goes on, and [on], the item or place it was opened from. [nameTaken] holds the other field's name after a refusal.
 * [takenShown] once the form has shown it. [form] numbers the forms opened: what ends late is told from the form open
 * since. [failure] is the number of the last failure of this form ([FieldsState.failures]).
 */
data class FieldDraft(
    val name: String = "",
    val type: FieldType? = null,
    val choices: List<String> = listOf(""),
    val multi: Boolean = false,
    val unit: String? = null,
    val monthYear: Boolean = false,
    val tags: List<Tag> = emptyList(),
    val on: FieldOn? = null,
    val nameTaken: String? = null,
    val takenShown: Boolean = false,
    val form: Int = 0,
    val failure: Int = 0,
) {
    /** Something was typed or picked in it (a type's settings come only after the type). */
    val begun: Boolean get() = name.isNotBlank() || type != null || tags.isNotEmpty()
}

/**
 * A page of the field [defId] left with a name that is [taken]: the field keeps its own [name], and the list says so.
 * Not a data class: the same name refused again is a new notice, with its own time.
 */
class RefusedName(val defId: String, val name: String, val taken: String)

/**
 * A choice on a field's page with how many items and places have it picked (decision 7); [inUse] also when only items in
 * the trash do, which [count] leaves out.
 */
data class ChoiceRow(val id: String, val name: String, val count: Int, val inUse: Boolean = count > 0)

/** A single item or place the field was added to, from its page, with its place's name (decision 5). */
data class SingleOwner(val id: String, val name: String, val place: String?, val isPlace: Boolean)

/**
 * A field's page (decisions 5 and 6): the field, the name being edited ([name], refused as [nameTaken]) and the one its
 * box holds with nothing typed ([kept], a preset's in the interface's language), its choices
 * ([fixedChoices]: renamed only, R45) with the names being typed over them ([choiceDrafts], by choice) and the one typed
 * for a new choice ([newChoice]), its tags, the
 * single items and places it was added to, and how many hold a value ([valueCount], what a delete takes), which leaves
 * out items in the trash: [trashedValues] when one of those holds a value.
 */
data class FieldPage(
    val def: FieldDef,
    val name: String,
    val kept: String = name,
    val nameTaken: String? = null,
    val choices: List<ChoiceRow> = emptyList(),
    val choiceDrafts: Map<String, String> = emptyMap(),
    val newChoice: String = "",
    val fixedChoices: Boolean = false,
    val tags: List<Tag> = emptyList(),
    val singles: List<SingleOwner> = emptyList(),
    val valueCount: Int = 0,
    val trashedValues: Boolean = false,
) {
    val preset: Boolean get() = def.ofModule
}

/**
 * What the Fields screen shows (docs/design/fields.md). [yours] and [inventory] are the list's two sections. [openId]
 * is the field open (Windows' pane, the phone's page) with its [page]; [draft] while a new field is being made.
 * [tagPicking] while "+ Add tag" is open, filtered by [tagText] to [tagMatches], each labelled by its path in
 * [tagLabels]; [allTags] are every tag, so a new tag is offered only under a name that is free.
 * [removing] while the question about a choice in use shows, [deleting] while the delete question shows. [refused] for a
 * while after a page was left with a name another field has. [forms] counts the new field's forms opened. [failed] for a
 * while after a write that failed, [failures] counting them; [unseen] those not shown yet.
 */
data class FieldsState(
    val loading: Boolean = true,
    val yours: List<FieldRow> = emptyList(),
    val inventory: List<FieldRow> = emptyList(),
    val openId: String? = null,
    val page: FieldPage? = null,
    val draft: FieldDraft? = null,
    val tagPicking: Boolean = false,
    val tagText: String = "",
    val tagMatches: List<Tag> = emptyList(),
    val tagLabels: Map<String, String> = emptyMap(),
    val allTags: List<Tag>? = null,
    val removing: ChoiceRow? = null,
    val deleting: Boolean = false,
    val refused: RefusedName? = null,
    val failed: Boolean = false,
    val failures: Int = 0,
    val unseen: Unseen = Unseen(),
    val forms: Int = 0,
) {
    val own: Int get() = yours.size
    val presets: Int get() = inventory.size
}

/**
 * The Fields screen (R43–R46). The list and the open field are read while it is on screen ([reads]), again after every
 * change to fields, tags, items or places, here or on another device; a read that fails leaves the last state.
 * [late] takes what failed as the screen was [left], or a form closed. [onAdded] hears of a field made for a page that
 * asked for it, as its form closes. [now] is the wall clock, for what the trash can still give back. [strings] are the
 * interface's: the presets are named in its language, and [refresh] reads the open page again when that changes.
 */
class FieldsModel(
    private val app: AppData,
    private val scope: CoroutineScope,
    private val undoMillis: () -> Long = { UNDO_MILLIS },
    private val late: LateFailures = LateFailures(),
    private val onAdded: (FieldOn, String) -> Unit = { _, _ -> },
    private val now: () -> Long = { Clock.System.now().toEpochMilliseconds() },
    private val strings: () -> Strings = { EnStrings },
) {
    private val _state = MutableStateFlow(FieldsState())
    val state: StateFlow<FieldsState> = _state.asStateFlow()

    private var tags: Map<String, Tag> = emptyMap()

    /** Saves asked for by [launch] and not ended yet. */
    private val saves = Saves(scope)

    /** The list and the open field, read while the screen is on screen. */
    internal val reads =
        ScreenReads(scope, { app.changes(FIELD_DEF, FIELD_OPTION, FIELD_ATTACH, FIELD_VALUE, TAG, ITEM, PLACE_TABLE) }) { read() }

    /** The interface's language changed: the open page's name is shown in it, unless one is being typed. */
    fun refresh() = editPage { page ->
        val kept = nameToEdit(page.def, strings())
        page.copy(name = if (page.name == page.kept) kept else page.name, kept = kept)
    }

    private suspend fun read() {
        val fields = app.fields
        tags = app.inventory.tags().associateBy { it.id }
        val rows = fields.allDefs().map { def ->
            val t = fields.targets(def.id)
            FieldRow(def, t.tagIds.mapNotNull { tags[it]?.let { tag -> tagPath(tag, tags) } }.sorted(), t.itemIds.size, t.placeIds.size)
        }
        val (presets, own) = rows.partition { it.def.ofModule }
        _state.update {
            it.copy(
                loading = false,
                yours = own,
                inventory = presets.filter { r -> r.def.presetModule == Presets.INVENTORY },
            )
        }
        _state.value.openId?.let { readPage(it) }
        if (_state.value.tagPicking) readTags()
    }

    private suspend fun readPage(defId: String) {
        val fields = app.fields
        val inventory = app.inventory
        val def = fields.getDef(defId)
        if (def == null) {
            _state.update { if (it.openId == defId) it.copy(openId = null, page = null, deleting = false, removing = null) else it }
            return
        }
        val counts = if (def.type == FieldType.CHOICE) fields.choiceCounts(defId) else emptyMap()
        val choices = if (def.type == FieldType.CHOICE) {
            val used = fields.choicesInUse(defId, now())
            fields.options(defId).map { ChoiceRow(it.id, it.name, counts[it.id] ?: 0, it.id in used) }
        } else {
            emptyList()
        }
        val t = fields.targets(defId)
        val items = t.itemIds.mapNotNull { id ->
            inventory.getItem(id)?.let { item ->
                SingleOwner(id, item.name, item.placeId?.let { p -> inventory.getPlace(p)?.name }, isPlace = false)
            }
        }
        val places = t.placeIds.mapNotNull { id ->
            inventory.getPlace(id)?.let { place ->
                SingleOwner(id, place.name, place.parentId?.let { p -> inventory.getPlace(p)?.name }, isPlace = true)
            }
        }
        val fixed = Presets.of(def.presetModule, def.presetKey)?.fixedChoices == true
        _state.update { st ->
            if (st.openId != defId) return@update st
            val old = st.page?.takeIf { it.def.id == defId }
            val stored = choices.associate { it.id to it.name }
            val shown = old?.choices.orEmpty().associate { it.id to it.name }
            val kept = nameToEdit(def, strings())
            st.copy(
                page = FieldPage(
                    def = def,
                    // A name being typed stays as typed, one saved meanwhile too; a rename from elsewhere shows while
                    // nothing is typed here that is not saved.
                    name = if (old != null && (old.name.trim() != old.kept || old.name.trim() == kept)) old.name else kept,
                    kept = kept,
                    nameTaken = old?.nameTaken,
                    choices = choices,
                    // So with a choice's: one saved as typed goes when another name has come in since.
                    choiceDrafts = old?.choiceDrafts.orEmpty()
                        .filter { (id, text) -> id in stored && (shown[id] != text.trim() || stored[id] == text.trim()) },
                    newChoice = old?.newChoice.orEmpty(),
                    fixedChoices = fixed,
                    tags = t.tagIds.mapNotNull { tags[it] }.sortedWith(byName { tag -> tag.name to tag.id }),
                    singles = (items + places).sortedWith(byName { o -> o.name to o.id }),
                    valueCount = fields.valueCount(defId),
                    trashedValues = fields.trashHoldsValues(defId, now()),
                ),
            )
        }
    }

    // ---- opening a field (decisions 5, 6, 9) ----

    /**
     * Opens [defId] (the phone's page, Windows' pane); null closes it. A new field's form closes. What was being typed on
     * the page before is saved (decision 5).
     */
    fun open(defId: String?) {
        saveLeft()
        changeForm {
            it.copy(openId = defId, page = null, draft = null, tagPicking = false, removing = null, deleting = false)
        }
        if (defId != null) scope.launch { guarded { readPage(defId) } }
    }

    /**
     * What leaving the form or the page asks about: the new field's form with anything in it, none while Add saves it, or
     * the name typed for a new choice. What is typed over a name is saved instead (decision 5).
     */
    val unsaved: Unsaved?
        get() {
            val st = _state.value
            val form = st.draft ?: return st.page?.let { Unsaved.name(it.newChoice) }
            return if (form.begun && form.form !in added.value) Unsaved.Field(form.name.trim()) else null
        }

    // ---- a new field (decision 3) ----

    /** Opens the new field's form; [on] is the item or place it was opened from (R46). */
    fun startNew(on: FieldOn? = null) {
        saveLeft()
        changeForm {
            val form = it.forms + 1
            it.copy(
                openId = null, page = null, draft = FieldDraft(on = on, form = form), forms = form,
                tagPicking = false, removing = null, deleting = false,
            )
        }
    }

    /** Closes the new field's form; false when it has closed by itself just now, its field added. */
    fun closeNew(): Boolean = changeForm {
        // The form has said its own failure: the list has nothing to add.
        val said = it.draft != null && it.draft.failure == it.failures && !it.unseen.any
        it.copy(draft = null, tagPicking = false, failed = it.failed && !said)
    } != null

    /** Ends the form that shows, if any, as [change] says, and returns it. A taken name it has not shown yet goes to [late]. */
    private fun changeForm(change: (FieldsState) -> FieldsState): FieldDraft? {
        val was = _state.getAndUpdate(change).draft
        was?.nameTaken?.takeIf { !was.takenShown }?.let { late.say(LateFailure.NewFieldTaken(it)) }
        return was
    }

    /** The form has drawn the line under its name ([FieldDraft.nameTaken]). */
    internal fun nameTakenShown() = editDraft { if (it.nameTaken == null || it.takenShown) it else it.copy(takenShown = true) }

    /** The form has drawn the line of its own failure ([FieldDraft.failure]). */
    internal fun formFailureShown(draft: FieldDraft) {
        if (shown { it.shownOnly(draft.failure) }) endFailure(draft.failure)
    }

    private fun editDraft(change: (FieldDraft) -> FieldDraft) = _state.update { st -> st.draft?.let { st.copy(draft = change(it)) } ?: st }

    fun setDraftName(text: String) = editDraft { it.copy(name = text, nameTaken = null) }

    /** Picks the type; its settings start empty. Null ("Change") unfolds the seven rows again. */
    fun pickType(type: FieldType?) =
        editDraft { it.copy(type = type, choices = listOf(""), multi = false, unit = null, monthYear = false) }

    fun setDraftChoice(index: Int, text: String) =
        editDraft { d -> d.copy(choices = d.choices.mapIndexed { i, c -> if (i == index) text else c }) }

    fun addDraftChoice() = editDraft { it.copy(choices = it.choices + "") }

    fun removeDraftChoice(index: Int) =
        editDraft { d -> d.copy(choices = d.choices.filterIndexed { i, _ -> i != index }.ifEmpty { listOf("") }) }

    fun setDraftMulti(on: Boolean) = editDraft { it.copy(multi = on) }

    fun setDraftUnit(unit: String?) = editDraft { it.copy(unit = unit) }

    fun setDraftMonthYear(on: Boolean) = editDraft { it.copy(monthYear = on) }

    /**
     * Add field on the form [d]: makes the field, puts it on its tags and on the item or place it was opened from, closes
     * the form and returns the field's id. Does nothing (null) while the name is empty or no type is picked, or on a
     * second tap; a name another field has is refused, and said. The form closed meanwhile, the field is added all the
     * same, but there is nothing left to go on from: null then too, and a form opened since stays as it is.
     */
    suspend fun addField(d: FieldDraft? = _state.value.draft): String? {
        if (d == null || d.form in added.getAndUpdate { it + d.form }) return null
        var id: String? = null
        try {
            id = makeField(d)
        } finally {
            if (id == null) added.update { it - d.form }
        }
        if (id == null) return null
        saved(newField(d))
        val was = _state.getAndUpdate { if (it.showsForm(d)) it.copy(draft = null, tagPicking = false) else it }
        if (!was.showsForm(d)) return null
        d.on?.let { onAdded(it, id) }
        return id
    }

    /** The forms whose field is being added, or is. */
    private val added = MutableStateFlow<Set<Int>>(emptySet())

    private fun newField(d: FieldDraft) = "new field ${d.form}"

    private fun FieldsState.showsForm(d: FieldDraft) = draft?.form == d.form

    /** [taken] is the name of another field already: said in the form [d], or once that is closed at the app's foot. */
    private fun refusedNew(d: FieldDraft, taken: String) {
        val was = _state.getAndUpdate { if (it.showsForm(d)) it.copy(draft = it.draft?.copy(nameTaken = taken, takenShown = false)) else it }
        if (!was.showsForm(d)) late.say(LateFailure.NewFieldTaken(taken))
    }

    private suspend fun makeField(d: FieldDraft): String? {
        val name = d.name.trim()
        val type = d.type ?: return null
        if (name.isEmpty()) return null
        val choices = d.choices.map { it.trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }
        takenBy(name, null)?.let { taken ->
            refusedNew(d, taken)
            return null
        }
        return try {
            withContext(NonCancellable) {
                app.fields.define(
                    name, type,
                    unit = d.unit.takeIf { type == FieldType.NUMBER },
                    multi = d.multi && (type == FieldType.CHOICE || type == FieldType.LINK),
                    options = if (type == FieldType.CHOICE) choices else emptyList(),
                    monthYear = d.monthYear && type == FieldType.DATE,
                    tagIds = d.tags.map { it.id },
                    itemId = (d.on as? FieldOn.Item)?.id,
                    placeId = (d.on as? FieldOn.Place)?.id,
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: FieldNameTaken) {
            refusedNew(d, e.taken)
            null
        } catch (_: Exception) {
            if (_state.value.showsForm(d)) failed(newField(d)) else late.say(LateFailure.NotSaved(null))
            null
        }
    }

    // ---- a field's page (decisions 5–8) ----

    private fun editPage(change: (FieldPage) -> FieldPage) = _state.update { st -> st.page?.let { st.copy(page = change(it)) } ?: st }

    fun setName(text: String) = editPage { it.copy(name = text, nameTaken = null) }

    /** Saves the name being typed; an empty one goes back to the field's name, a taken one is refused and said. */
    suspend fun commitName() {
        saveName(_state.value.page ?: return)
    }

    /**
     * Saves the name typed on [page]. A taken one is said on the page; for a page [left], on the list, by that save
     * alone: one from the page itself that ends after it has closed says nothing, or the list would say it twice.
     */
    private suspend fun saveName(page: FieldPage, left: Boolean = false) {
        fun here(change: (FieldPage) -> FieldPage) = editPage { if (it.def.id == page.def.id) change(it) else it }
        val name = page.name.trim()
        val what = "name ${page.def.id}"
        if (name.isEmpty()) {
            here { it.copy(name = it.kept, nameTaken = null) }
            return dropped(what)
        }
        if (name == page.kept) return dropped(what)
        fun taken(by: String) {
            if (left) refused(RefusedName(page.def.id, fieldName(page.def, strings()), by))
            // Not under a name typed since: this is not about that one.
            else here { if (it.name == page.name) it.copy(nameTaken = by) else it }
        }
        takenBy(name, page.def.id)?.let { return taken(it) }
        // A preset called by its built-in name again, in any language, is stored as the app named it, so it goes on
        // following the interface's language.
        val preset = Presets.of(page.def.presetModule, page.def.presetKey)
        val stored = preset?.takeIf { p -> presetNames(p.key, p.name).any { it.equals(name, ignoreCase = true) } }?.name ?: name
        try {
            // The box shows the name as the app writes it, a space at its end kept, unless it was typed into since.
            fun written(now: FieldPage, shown: String) = when {
                now.name != page.name -> now
                name == shown -> now.copy(nameTaken = null)
                else -> now.copy(name = shown + page.name.substring(page.name.trimEnd().length), nameTaken = null)
            }
            if (stored == page.def.name) here { now -> written(now, now.kept) }
            else {
                withContext(NonCancellable) { app.fields.rename(page.def.id, stored) }
                // Not from what the page holds now: that may be another device's name, read while the write waited.
                val shown = nameToEdit(page.def.copy(name = stored), strings())
                here { now -> written(if (now.kept == page.kept) now.renamed(stored) else now, shown) }
                // The field has another name now: nothing says any more that it keeps the old one.
                _state.update { if (it.refused?.defId == page.def.id) it.copy(refused = null) else it }
                late.renamed(page.def.id)
            }
            saved(what)
        } catch (e: CancellationException) {
            throw e
        } catch (e: FieldNameTaken) {
            dropped(what) // that it is taken is what there is to say
            taken(e.taken)
        } catch (_: Exception) {
            failed(what)
        }
    }

    /**
     * The page once its field is saved as [stored]: known here at once, as with another screen on top of this one nothing
     * is read. A name with nothing typed over it (the page left and opened again meanwhile) shows the new one.
     */
    private fun FieldPage.renamed(stored: String): FieldPage {
        val def = def.copy(name = stored)
        val shown = nameToEdit(def, strings())
        return copy(def = def, name = if (name == kept) shown else name, kept = shown)
    }

    /** The name, as shown, of the field other than [exceptId] that is called [name] in any language; null when none is. */
    private suspend fun takenBy(name: String, exceptId: String?): String? = try {
        fieldCalled(app.fields.allDefs(), name, exceptId)?.let { fieldName(it, strings()) }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        // The write that follows says what is wrong.
        null
    }

    /** The page is left: what was being typed on it is read now, before another takes its place, and saved. */
    private fun saveLeft() {
        val page = _state.value.page ?: return
        if (page.name.trim() != page.kept || page.choiceDrafts.isNotEmpty()) launch { savePage(page, left = true) }
    }

    /** While the person is still [typing], a choice's text with a space at its end stays as typed. [left]: as [saveName]. */
    private suspend fun savePage(page: FieldPage, typing: Boolean = false, left: Boolean = false) {
        saveName(page, left)
        page.choiceDrafts.forEach { (id, text) ->
            if (saveChoice(page, id, text)) endChoice(page, id, text, saved = true, typing)
        }
    }

    /** Waits for the saves under way (a page just left), then saves what is typed on the open page (the app closing). */
    suspend fun commitPage() {
        saves.ended()
        leaving.ended()
        savePage(_state.value.page ?: return)
    }

    /**
     * As [commitPage], the page staying open (the phone's app going to the background, Windows' window losing the
     * focus): a name blank for now is left.
     */
    suspend fun saveDrafts() {
        saves.ended()
        val page = _state.value.page ?: return
        savePage(page.copy(name = page.name.ifBlank { page.kept }), typing = true)
    }

    /**
     * Esc in the name's or a choice's field (decision 9): what is typed goes, the stored names show again. False when
     * nothing was typed.
     */
    fun revertPage(): Boolean {
        var had = false
        editPage {
            had = it.name != it.kept || it.choiceDrafts.isNotEmpty()
            it.copy(name = it.kept, nameTaken = null, choiceDrafts = emptyMap())
        }
        return had
    }

    /**
     * Renames a choice; false when it is refused (empty, or a name another choice of the field has, case and outer
     * spaces aside: decision 7), so its row can show the name it keeps.
     */
    suspend fun renameChoice(optionId: String, name: String): Boolean {
        return saveChoice(_state.value.page ?: return false, optionId, name)
    }

    private suspend fun saveChoice(page: FieldPage, optionId: String, name: String): Boolean {
        val trimmed = name.trim()
        if (page.choices.any { it.id == optionId && it.name == trimmed }) return true
        if (trimmed.isEmpty() || choiceTaken(page, trimmed, optionId)) return false
        return write("choice $optionId") { app.fields.renameOption(page.def.id, optionId, trimmed) }
    }

    /** A choice's name as typed on its row; [commitChoice], or leaving the page, saves it. */
    fun setChoice(optionId: String, text: String) = editPage { it.copy(choiceDrafts = it.choiceDrafts + (optionId to text)) }

    /** Saves a choice's typed name (Enter, or leaving its row); a refused one goes back to the name it keeps. */
    suspend fun commitChoice(optionId: String) {
        val page = _state.value.page ?: return
        val text = page.choiceDrafts[optionId] ?: return
        endChoice(page, optionId, text, saveChoice(page, optionId, text))
    }

    /**
     * The typed name [text] of a choice of [page] is done with, unless typed into since, or left as typed with a space at
     * its end while [typing] goes on; [saved]: the row's name is that one now, unless a read has brought another.
     */
    private fun endChoice(page: FieldPage, optionId: String, text: String, saved: Boolean, typing: Boolean = false) = editPage { now ->
        if (now.def.id != page.def.id) return@editPage now
        val was = page.choices.firstOrNull { it.id == optionId }?.name
        val done = now.choiceDrafts[optionId] == text && !(typing && text != text.trim())
        now.copy(
            choiceDrafts = if (done) now.choiceDrafts - optionId else now.choiceDrafts,
            choices = if (saved) now.choices.map { if (it.id == optionId && it.name == was) it.copy(name = text.trim()) else it } else now.choices,
        )
    }

    fun setNewChoice(text: String) = editPage { it.copy(newChoice = text) }

    /** Adds a choice; a name the field already has adds nothing (decision 7). */
    suspend fun addChoice(name: String) {
        val page = _state.value.page ?: return
        val trimmed = name.trim()
        if (trimmed.isEmpty() || page.fixedChoices || choiceTaken(page, trimmed, null)) return
        write("new choice ${page.def.id}") { app.fields.addOption(page.def.id, trimmed) }
    }

    private fun choiceTaken(page: FieldPage, name: String, exceptId: String?) =
        page.choices.any { it.id != exceptId && it.name.trim().equals(name, ignoreCase = true) }

    /** The screen left (its route off the stack): what was being typed is saved, and nothing stays open for next time. */
    suspend fun leave() {
        val page = _state.value.page
        changeForm {
            it.copy(openId = null, page = null, draft = null, tagPicking = false, tagText = "", removing = null, deleting = false)
        }
        page?.let { savePage(it, left = true) }
    }

    @Volatile
    private var refusedSeen: RefusedName? = null

    /** The time the failure line on the screen has left. */
    @Volatile
    private var failureTime: Job? = null

    /**
     * The screen has drawn the line of [state]: its failure, or the name that was refused, has been seen, and the time
     * after which the line goes begins.
     */
    internal fun drawn(state: FieldsState) {
        // One line at a time: a name refused meanwhile waits behind a failure's.
        if (state.failed) {
            if (shown { it.shown(state.failures) }) endFailure(state.failures)
        } else if (state.refused !== refusedSeen) {
            refusedSeen = state.refused
            state.refused?.let(::endRefused)
        }
    }

    /** Whether any of the failures not shown yet now has been: [left] says which are not. */
    private fun shown(left: (Unseen) -> Unseen): Boolean {
        val was = _state.getAndUpdate { s -> left(s.unseen).let { if (it === s.unseen) s else s.copy(unseen = it) } }.unseen
        return left(was) !== was
    }

    private fun endFailure(number: Int) {
        failureTime?.cancel()
        failureTime = scope.launch {
            delay(undoMillis())
            // Only this line's time ends: a later one keeps its own, and one that something hides waits.
            _state.update { if (it.failures == number) it.copy(failed = it.unseen.any) else it }
        }
    }

    private fun endRefused(name: RefusedName) {
        scope.launch {
            delay(undoMillis())
            _state.update { if (it.refused === name) it.copy(refused = null) else it }
        }
    }

    /** What [left] says once the saves have ended. */
    private val leaving = Saves(scope)

    /**
     * [leave], in the session's scope. What failed or was refused and was not shown, too late for the screen or hidden
     * on it, goes to [late] instead, and is no longer the screen's to say.
     */
    fun left() {
        launch { leave() }
        leaving.start {
            saves.ended()
            val was = _state.getAndUpdate { st ->
                st.copy(refused = st.refused?.takeIf { it === refusedSeen }, failed = st.failed && !st.unseen.any, unseen = Unseen())
            }
            if (was.unseen.any) late.say(LateFailure.NotSaved(null))
            was.refused?.takeIf { it !== refusedSeen }?.let { late.say(LateFailure.NameTaken(it)) }
        }
    }

    /** A choice's ✕ (decision 7): an unused choice goes at once, one in use asks first. */
    suspend fun askRemoveChoice(choice: ChoiceRow) {
        if (!choice.inUse) removeChoice(choice) else _state.update { it.copy(removing = choice) }
    }

    fun keepChoice() = _state.update { it.copy(removing = null) }

    suspend fun confirmRemoveChoice() {
        val choice = _state.value.removing ?: return
        _state.update { it.copy(removing = null) }
        removeChoice(choice)
    }

    private suspend fun removeChoice(choice: ChoiceRow) {
        val page = _state.value.page ?: return
        write("choice ${choice.id}") { app.fields.removeOption(page.def.id, choice.id) }
    }

    suspend fun setMulti(on: Boolean) = page { write("several $it") { app.fields.setMulti(it, on) } }

    suspend fun setUnit(unit: String?) = page { write("unit $it") { app.fields.setUnit(it, unit) } }

    suspend fun setMonthYear(on: Boolean) = page { write("month and year $it") { app.fields.setMonthYear(it, on) } }

    suspend fun setHidden(hidden: Boolean) = page { write("hidden $it") { app.fields.setHidden(it, hidden) } }

    suspend fun takeOffTag(tagId: String) = page { write("tag $it $tagId") { app.fields.detachFromTag(it, tagId) } }

    fun askDelete() = _state.update { st -> if (st.page?.preset == false) st.copy(deleting = true) else st }

    fun keep() = _state.update { it.copy(deleting = false) }

    /** Delete field: it goes with its values, for good (decision 8); the page closes. */
    suspend fun delete() {
        val page = _state.value.page ?: return
        _state.update { it.copy(deleting = false) }
        if (write("delete ${page.def.id}") { app.fields.delete(page.def.id) }) {
            _state.update { if (it.openId == page.def.id) it.copy(openId = null, page = null) else it }
            late.renamed(page.def.id)
        }
    }

    private suspend fun page(block: suspend (String) -> Unit) {
        _state.value.page?.def?.id?.let { block(it) }
    }

    // ---- + Add tag, on the new field's form and the field's page ----

    fun openTagPicker() {
        _state.update { it.copy(tagPicking = true, tagText = "") }
        scope.launch { guarded { readTags() } }
    }

    fun closeTagPicker() = _state.update { it.copy(tagPicking = false, tagText = "") }

    fun setTagText(text: String) {
        _state.update { it.copy(tagText = text) }
        scope.launch { guarded { readTags() } }
    }

    private suspend fun readTags() {
        if (tags.isEmpty()) tags = app.inventory.tags().associateBy { it.id }
        val st = _state.value
        val taken = (st.draft?.tags ?: st.page?.tags).orEmpty().map { it.id }.toSet()
        val words = searchWords(st.tagText)
        val labels = tags.values.associate { it.id to tagPath(it, tags) }
        val matches = tags.values
            .filter { it.id !in taken }
            .filter { tag -> foldForSearch(labels.getValue(tag.id)).let { path -> words.all { it in path } } }
            .sortedWith(byName { labels.getValue(it.id) to it.id })
        _state.update {
            it.copy(
                tagMatches = matches,
                tagLabels = labels,
                allTags = tags.values.toList(),
            )
        }
    }

    /** Puts the field on [tag]: on the new field's form, or saved at once on a field's page. The picker closes. */
    suspend fun pickTag(tag: Tag) {
        closeTagPicker()
        val st = _state.value
        when {
            st.draft != null -> editDraft { d -> if (d.tags.any { it.id == tag.id }) d else d.copy(tags = d.tags + tag) }
            st.page != null -> write("tag ${st.page.def.id} ${tag.id}") { app.fields.attachToTag(st.page.def.id, tag.id) }
        }
    }

    /**
     * "Add as a new tag": a top-level tag named [name] (or the one of that name already there), then as [pickTag]. Does
     * nothing on a second Enter or tap while the first still saves.
     */
    suspend fun newTag(name: String) {
        if (!makingTag.tryLock()) return
        try {
            var made: Tag? = null
            val saved = write(NEW_TAG) {
                val inventory = app.inventory
                made = tagNamed(inventory.tags(), name) ?: inventory.getTag(inventory.addTag(name.trim()))
            }
            if (!saved) return
            tags = emptyMap()
            made?.let { pickTag(it) }
        } finally {
            makingTag.unlock()
        }
    }

    private val makingTag = Mutex()

    fun takeOffDraftTag(tagId: String) = editDraft { d -> d.copy(tags = d.tags.filter { it.id != tagId }) }

    // ---- writes ----

    /** Runs [block] (a write the screen asked for) in the session's scope. */
    fun launch(block: suspend FieldsModel.() -> Unit) = saves.start { block() }

    /** One write; false when it failed, which shows. [what] tells the same change asked for again from any other. */
    private suspend fun write(what: String, block: suspend () -> Unit): Boolean =
        wrote(block).also { if (it) saved(what) else failed(what) }

    private suspend fun guarded(block: suspend () -> Unit) {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // The last good state stays.
        }
    }

    private fun refused(name: RefusedName) = _state.update { it.copy(refused = name) }

    /** [what] is not saved. Its line shows until it has been on the screen for a while ([drawn]). */
    private fun failed(what: String) = _state.update {
        val n = it.failures + 1
        // The form's own, or that of the tag picker over it.
        val mine = it.draft?.takeIf { d -> what == newField(d) || what == NEW_TAG }
        it.copy(failed = true, failures = n, unseen = it.unseen.failed(what, n), draft = mine?.copy(failure = n) ?: it.draft)
    }

    /** [what] is saved: the failure line goes, unless it stands for another change that has not been shown yet. */
    private fun saved(what: String) = _state.update { st ->
        val unseen = st.unseen.done(what)
        st.copy(unseen = unseen, failed = st.failed && unseen.any)
    }

    /** [what] is not asked for any more, nothing written: as [saved], but a line that has been shown keeps its time. */
    private fun dropped(what: String) = _state.update { st ->
        val unseen = st.unseen.done(what)
        if (unseen === st.unseen) st else st.copy(unseen = unseen, failed = st.failed && unseen.any)
    }
}

/** The name of a new tag's write (`FieldsModel.newTag`): the tag picker's, over the form or a field's page. */
private const val NEW_TAG = "new tag"
