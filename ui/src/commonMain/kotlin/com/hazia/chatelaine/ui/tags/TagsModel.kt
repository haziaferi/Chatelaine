package com.hazia.chatelaine.ui.tags

import com.hazia.chatelaine.data.DEFAULT_KIND_NAMES
import com.hazia.chatelaine.data.DeletePreviewChanged
import com.hazia.chatelaine.data.FIELD_ATTACH
import com.hazia.chatelaine.data.FIELD_DEF
import com.hazia.chatelaine.data.ITEM
import com.hazia.chatelaine.data.ITEM_TAG
import com.hazia.chatelaine.data.KindTagCountChanged
import com.hazia.chatelaine.data.PLACE_TABLE
import com.hazia.chatelaine.data.PLACE_TAG
import com.hazia.chatelaine.data.TAG
import com.hazia.chatelaine.data.TAG_KIND
import com.hazia.chatelaine.data.Tag
import com.hazia.chatelaine.data.TagDeletePreview
import com.hazia.chatelaine.data.TagKind
import com.hazia.chatelaine.data.app.AppData
import com.hazia.chatelaine.data.byName
import com.hazia.chatelaine.data.compareNames
import com.hazia.chatelaine.data.sameItemName
import com.hazia.chatelaine.ui.i18n.AppLanguage
import com.hazia.chatelaine.ui.i18n.EnStrings
import com.hazia.chatelaine.ui.i18n.Strings
import com.hazia.chatelaine.ui.components.Unsaved
import com.hazia.chatelaine.ui.components.wordTyped
import com.hazia.chatelaine.ui.i18n.SubTagRenamed
import com.hazia.chatelaine.ui.i18n.stringsFor
import com.hazia.chatelaine.ui.search.SearchModel
import com.hazia.chatelaine.ui.search.tagPath
import com.hazia.chatelaine.ui.selection.UNDO_MILLIS
import kotlin.concurrent.Volatile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.hazia.chatelaine.data.foldForSearch
import com.hazia.chatelaine.data.searchWords
import com.hazia.chatelaine.ui.fields.fieldName
import com.hazia.chatelaine.ui.ScreenReads

/** A tag's row (`tag-row-N`): the [items] that carry the tag itself and its direct [subTags], for "4 items · 2 sub-tags". */
data class TagRow(val tag: Tag, val items: Int, val subTags: Int)

/** A kind's heading over its top-level tags (decision 1); [kindId] null for "No kind", which comes last. */
data class KindGroup(val kindId: String?, val title: String, val tags: List<TagRow>)

/**
 * A kind as the app shows it: a default kind not renamed in this language (R38, R82: `kindName`), any other by its
 * stored name.
 */
data class KindRow(val id: String, val shownName: String)

/**
 * The open tag's page: its [parent] (null at the top level), the path line ([pathLine]: "Top level", "Under crafts ›
 * sewing"), how many items "Show its items" shows ([showItems]: those that carry it or one of its sub-tags, as Search
 * counts them), the count line ([countLine], "No items carry it yet." at 0), its sub-tags by name, its kind.
 */
data class OpenTag(
    val tag: Tag,
    val parent: Tag?,
    val pathLine: String,
    val countLine: String,
    val showItems: Int,
    val subTags: List<TagRow>,
    val kind: KindRow?,
)

/** A row of the move picker: a tag's path ([id] null: "Top level"); not offered while it has a [reason] ("now", "has a “sewing”"). */
data class MoveTarget(val id: String?, val path: String, val reason: String?) {
    val offered: Boolean get() = reason == null
}

/** The sheet (phone) or panel (Windows) open over the Tags screen. */
sealed interface TagsSheet {
    /** New tag (top level, [parentId] null) or New sub-tag under [parentId] (decision 7). */
    data class NewTag(val parentId: String?) : TagsSheet

    /** Rename the open tag (decision 9). */
    data object Rename : TagsSheet

    /** Move the open tag under another (decision 2). */
    data object Move : TagsSheet

    /** The open tag's kind (R37). */
    data object Kind : TagsSheet

    data object NewKind : TagsSheet

    data class RenameKind(val kindId: String) : TagsSheet
}

/** A question asked before a change that cannot be undone (decisions 5 and 6), in the app's language. */
sealed interface TagsQuestion {
    val title: String
    val body: String

    data class DeleteTag(override val title: String, override val body: String) : TagsQuestion

    data class RemoveKind(override val title: String, override val body: String) : TagsQuestion
}

/** A kind being removed while its question shows: [tags] carry it. */
data class KindRemoval(val kindId: String, val tags: Int)

/**
 * What the Tags screen shows (docs/design/tags.md). [groups] are the top-level tags by kind and [kinds] the kinds for
 * Edit kinds; [openId] the tag whose page is open (the phone's page, Windows' pane) and [open] that page, [openRootId]
 * the top-level tag it sits under (its list row is marked). [sheet] is the sheet or panel open, with [draft] its field's
 * text and [draftFrom] the text it opened with; [draftError] the taken-name message and [draftReady] whether Add or Save may act. [moveTop] and [moveTargets]
 * are the move picker's rows for [moveText]. [question] asks before a delete ([deleting]) or a kind's removal
 * ([removingKind]); [typed] is what is typed in a delete's field, and [word] what it asks for (decision 5, R152). [failed] while the last write failed ([failures] counts them, so each is announced anew).
 * [openParents] are the parents the open tag may have without its page closing (where it was opened, and where this
 * screen moved it): seen anywhere else, it was moved on another device.
 */
data class TagsState(
    val loading: Boolean = true,
    val groups: List<KindGroup> = emptyList(),
    val kinds: List<KindRow> = emptyList(),
    val openId: String? = null,
    val open: OpenTag? = null,
    val openRootId: String? = null,
    val openParents: Set<String?> = emptySet(),
    val sheet: TagsSheet? = null,
    val draft: String = "",
    val draftFrom: String = "",
    val draftError: String? = null,
    val draftReady: Boolean = false,
    val moveText: String = "",
    val moveTop: MoveTarget? = null,
    val moveTargets: List<MoveTarget> = emptyList(),
    val deleting: TagDeletePreview? = null,
    val typed: String = "",
    val word: String = "",
    val removingKind: KindRemoval? = null,
    val question: TagsQuestion? = null,
    val failed: Boolean = false,
    val failures: Int = 0,
    val undo: TagsUndo? = null,
    val undoText: String? = null,
) {
    /** The delete question's confirm acts: its word is typed, or the tag is on nothing. */
    val deleteReady: Boolean get() = deleting != null && (deleting.empty || wordTyped(typed, word))
}

/**
 * A change on the Tags screen that Undo takes back (owner, 2026-12-06: every change that takes something away or
 * changes it has a safeguard; a quick one an Undo fully reverses gets the undo bar). Names are as stored, so an undone
 * rename of a built-in kind shows its translated name again.
 */
sealed interface TagsUndo {
    /** [tagId]'s kind went from [before] to [after] (null: none). */
    data class Kind(val tagId: String, val tagName: String, val before: String?, val after: String?) : TagsUndo

    /**
     * [tagId] moved from under [before] to under [after] (null: the top level), whose path was [afterPath]
     * ("sewing › red").
     */
    data class Moved(val tagId: String, val tagName: String, val before: String?, val after: String?, val afterPath: String?) :
        TagsUndo

    data class Renamed(val tagId: String, val before: String, val after: String) : TagsUndo

    data class KindRenamed(val kindId: String, val before: String, val after: String) : TagsUndo
}

/**
 * The Tags screen (R34, R35, R37, R38, R47, R152). While the screen is on screen ([reads]), tags, kinds and their items
 * are read at once and again after every change to them, here or elsewhere; off screen nothing is read, and the last
 * state stays until the next read lands. A read that fails leaves the last state. Texts come from [strings]
 * (the app's language), read again on [refresh]. Writes run where they are called, not cancelled with the caller; one
 * that fails shows [TagsState.failed].
 */
class TagsModel(
    private val app: AppData,
    private val scope: CoroutineScope,
    private val undoMillis: () -> Long = { UNDO_MILLIS },
    private val strings: () -> Strings = { EnStrings },
) {
    private val _state = MutableStateFlow(TagsState())
    val state: StateFlow<TagsState> = _state.asStateFlow()

    /** What the last read found; the state is derived from it and the person's choices. */
    private class Snapshot(
        val tags: List<Tag>,
        val tree: Map<String, Tag>,
        val children: Map<String?, List<Tag>>,
        val kinds: List<TagKind>,
        val own: Map<String, Int>,
        /** Per tag, the items carrying it or a sub-tag, each once. */
        val shown: Map<String, Int>,
        /** How many of this page's writes had ended when the read began: an older read cannot judge a newer undo. */
        val writesBefore: Long,
    )

    @Volatile
    private var snap: Snapshot? = null

    /** This page's writes ended so far, and the count when the undo bar's change was written. */
    @Volatile
    private var writesDone = 0L

    @Volatile
    private var undoWrittenAt = 0L

    /** Tags, kinds and their items, and the places and fields a delete names, read while the Tags screen is on screen. */
    internal val reads = ScreenReads(
        scope, { app.changes(TAG, TAG_KIND, ITEM, ITEM_TAG, PLACE_TABLE, PLACE_TAG, FIELD_DEF, FIELD_ATTACH) },
    ) { read() }

    private suspend fun read() {
        val writesBefore = writesDone
        val inv = app.inventory
        val tags = inv.tags()
        val kinds = inv.kinds()
        val own = inv.tagItemCounts()
        val shown = inv.subTreeItemCounts(tags.map { it.id })
        snap = Snapshot(tags, tags.associateBy { it.id }, tags.groupBy { it.parentId }, kinds, own, shown, writesBefore)
        // An open question is read again, so it says what its change would do now (decision 4): a delete's renames
        // and moves, a kind's tags. A tag gone closes its question with its page; a kind no tag has now keeps the
        // count it showed (its Remove then goes ahead without one).
        val asking = _state.value.deleting?.tag?.id
        val fresh = asking?.let { id ->
            try {
                inv.deletePreview(id)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
        }
        derive { s ->
            val removing = s.removingKind?.let { r ->
                val n = tags.count { it.kind == r.kindId }
                if (n > 0) r.copy(tags = n) else r
            }
            s.copy(deleting = if (fresh != null && s.deleting?.tag?.id == fresh.tag.id) fresh else s.deleting, removingKind = removing)
        }
    }

    /**
     * The texts again, in the language [strings] gives now (the app's language changed). A kind's rename field that
     * still holds the kind's name as shown in any language (unchanged by the person; a read may have shown the new
     * language first) takes the name shown now, so Save stays off until the person changes it.
     */
    fun refresh() = derive { s ->
        val sheet = s.sheet as? TagsSheet.RenameKind ?: return@derive s
        val kind = snap?.kinds?.firstOrNull { it.id == sheet.kindId } ?: return@derive s
        val unchanged = AppLanguage.entries.any { s.draft == shownName(kind, stringsFor(it)) }
        if (unchanged) shownName(kind, strings()).let { s.copy(draft = it, draftFrom = it) } else s
    }

    private fun derive(change: (TagsState) -> TagsState = { it }) = _state.update { derived(change(it), snap) }

    // ---- Opening a tag ----

    /** Opens [tagId]'s page (the phone) or shows it in the pane (Windows); any sheet or question closes. */
    fun open(tagId: String) = derive {
        val parent = snap?.tree?.get(tagId)?.parentId
        it.copy(openId = tagId, openParents = setOf(parent), sheet = null, deleting = null, removingKind = null)
    }

    /** To the open tag's parent (the phone's back from a sub-tag, Windows' Alt+Left); at the top level, nothing. */
    fun up() {
        val parent = _state.value.open?.parent ?: return
        open(parent.id)
    }

    /** Closes the open tag's page or pane, with the sheet or question about it. */
    fun close() = derive { it.copy(openId = null, sheet = it.sheet.takeIf { s -> !s.aboutTheTag() }, deleting = null) }

    // ---- Sheets and panels ----

    /** Opens [sheet], its field holding the name being changed (Rename) or nothing; a tag's sheets need its page open. */
    fun openSheet(sheet: TagsSheet) = derive { s ->
        val tag = s.open?.tag
        if (sheet.aboutTheTag() && (tag == null || (sheet is TagsSheet.NewTag && sheet.parentId != tag.id))) return@derive s
        val draft = when (sheet) {
            TagsSheet.Rename -> tag?.name.orEmpty()
            is TagsSheet.RenameKind -> s.kinds.firstOrNull { it.id == sheet.kindId }?.shownName ?: return@derive s
            else -> ""
        }
        s.copy(sheet = sheet, draft = draft, draftFrom = draft, moveText = "", deleting = null, removingKind = null)
    }

    fun closeSheet() = derive { it.copy(sheet = null) }

    fun editDraft(text: String) = derive { it.copy(draft = text) }

    /**
     * The name typed in the open sheet, which leaving it asks about: a new one, or another than the tag or kind has. The
     * name the field opened with is nothing typed, also once the tag or kind has another from a different device.
     */
    val unsaved: Unsaved?
        get() {
            val s = _state.value
            return when (val sheet = s.sheet) {
                is TagsSheet.NewTag, TagsSheet.NewKind -> Unsaved.name(s.draft)
                TagsSheet.Rename -> renamed(s, s.open?.tag?.name)
                is TagsSheet.RenameKind -> renamed(s, s.kinds.firstOrNull { it.id == sheet.kindId }?.shownName)
                TagsSheet.Move, TagsSheet.Kind, null -> null
            }
        }

    private fun renamed(s: TagsState, name: String?): Unsaved? =
        name?.takeIf { s.draft.isNotBlank() && s.draft != s.draftFrom && s.draft.trim() != it }?.let(Unsaved::Rename)

    /** The move picker's field: the paths that hold [text] are listed. */
    fun setMoveText(text: String) = derive { it.copy(moveText = text) }

    /**
     * Add or Save in the open sheet: a new tag (a sub-tag with its parent's kind), the open tag renamed, a new kind or a
     * kind renamed. The sheet closes first, in the same step as it is read, so a second quick Add does nothing. False when
     * it may not act (a blank, unchanged or taken name, or no sheet open) or the write failed.
     */
    suspend fun submit(): Boolean {
        val s = take({ s -> s.takeIf { it.sheet != null && it.draftReady } }) { it.copy(sheet = null) } ?: return false
        val sheet = requireNotNull(s.sheet)
        val name = s.draft.trim()
        val tag = s.open?.tag
        // A rename can be taken back: the name as stored just before it, not as shown (the screen may lag a write).
        var undo: TagsUndo? = null
        val ok = write {
            val inv = app.inventory
            when (sheet) {
                is TagsSheet.NewTag -> inv.addTag(name, sheet.parentId, sheet.parentId?.let { inv.getTag(it)?.kind })
                TagsSheet.Rename -> {
                    val id = requireNotNull(tag).id
                    val before = inv.getTag(id)?.name
                    inv.renameTag(id, name)
                    if (before != null && before != name) undo = TagsUndo.Renamed(id, before, name)
                }
                TagsSheet.NewKind -> inv.addKind(name)
                is TagsSheet.RenameKind -> {
                    val before = inv.kinds().firstOrNull { it.id == sheet.kindId }?.name
                    inv.renameKind(sheet.kindId, name)
                    if (before != null && before != name) undo = TagsUndo.KindRenamed(sheet.kindId, before, name)
                }
                TagsSheet.Move, TagsSheet.Kind -> Unit
            }
        }
        if (ok) undo?.let(::offerUndo)
        return ok
    }

    /** Moves the open tag under [parentId] (null: the top level); its page stays open. Undo moves it back. */
    suspend fun moveTo(parentId: String?): Boolean {
        val tag = _state.value.open?.tag ?: return false
        derive { it.copy(sheet = null, openParents = it.openParents + parentId) }
        val path = parentId?.let { id -> snap?.tree?.let { tree -> tree[id]?.let { tagPath(it, tree) } } }
        // Where it is as stored, not as shown (the screen may lag a write such as an Undo): already there, nothing
        // changes; else Undo puts it back there.
        var undo: TagsUndo? = null
        val ok = write {
            val now = app.inventory.getTag(tag.id)
            if (now == null || now.parentId != parentId) {
                app.inventory.setParent(tag.id, parentId)
                if (now != null) undo = TagsUndo.Moved(tag.id, now.name, now.parentId, parentId, path)
            }
        }
        if (ok) undo?.let(::offerUndo)
        return ok && undo != null
    }

    /** Gives the open tag the kind [kindId], or none (R37). Undo gives it back the kind it had. */
    suspend fun setKind(kindId: String?): Boolean {
        val tag = _state.value.open?.tag ?: return false
        derive { it.copy(sheet = null) }
        // The kind as stored, as [moveTo].
        var undo: TagsUndo? = null
        val ok = write {
            val now = app.inventory.getTag(tag.id)
            if (now == null || now.kind != kindId) {
                app.inventory.setKind(tag.id, kindId)
                if (now != null) undo = TagsUndo.Kind(tag.id, now.name, now.kind, kindId)
            }
        }
        if (ok) undo?.let(::offerUndo)
        return ok && undo != null
    }

    /**
     * Undo: the last change goes back (a rename, a move, a kind). Taken in one step, so a second quick Undo does
     * nothing. A change that can no longer be taken back (the name taken meanwhile, the old parent deleted) shows the
     * failure line.
     */
    suspend fun undo(): Boolean {
        val u = take({ it.undo }) { it.copy(undo = null) } ?: return false
        if (u is TagsUndo.Moved) derive { it.copy(openParents = it.openParents + u.before) }
        return write {
            val inv = app.inventory
            when (u) {
                is TagsUndo.Kind -> inv.setKind(u.tagId, u.before)
                is TagsUndo.Moved -> inv.setParent(u.tagId, u.before)
                is TagsUndo.Renamed -> inv.renameTag(u.tagId, u.before)
                is TagsUndo.KindRenamed -> inv.renameKind(u.kindId, u.before)
            }
        }
    }

    /** Shows the undo bar for [u], for [undoMillis] or until the next change (each change ends the one before). */
    private fun offerUndo(u: TagsUndo) {
        undoWrittenAt = writesDone
        derive { it.copy(undo = u) }
        scope.launch {
            delay(undoMillis())
            derive { if (it.undo === u) it.copy(undo = null) else it }
        }
    }

    // ---- Questions (decisions 5 and 6) ----

    /** Reads what deleting the open tag would do, and asks (R152). */
    suspend fun requestDelete() {
        val tag = _state.value.open?.tag ?: return
        val preview = try {
            withContext(NonCancellable) { app.inventory.deletePreview(tag.id) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            failed()
            return
        }
        derive { if (it.openId == tag.id) it.copy(deleting = preview, typed = "", removingKind = null, sheet = null) else it }
    }

    /**
     * Delete: the tag goes, its sub-tags move up (renamed where the question said); its page closes. The question goes
     * in the same step as it is read, so a second quick Delete does nothing. When the delete would no longer do what the
     * question said (a sync came in between), nothing is deleted and the question shows again, saying what it would do
     * now, its word field empty again, with no failure line (decision 4; the owner's default, 2026-12-03). Nothing
     * happens until the word is typed, unless the tag is on nothing (decision 5, R152).
     */
    suspend fun confirmDelete(): Boolean {
        val preview = take({ s -> s.deleting?.takeIf { s.deleteReady } }) { it.copy(deleting = null, typed = "") }
            ?: return false
        var now: TagDeletePreview? = null
        val ok = write(refused = { e -> (e as? DeletePreviewChanged)?.now?.also { now = it } != null }) {
            app.inventory.deleteTag(preview.tag.id, expected = preview)
        }
        now?.let { fresh ->
            derive {
                if (it.openId == fresh.tag.id && it.deleting == null) it.copy(deleting = fresh, removingKind = null, sheet = null) else it
            }
        }
        if (ok) derive { if (it.openId == preview.tag.id) it.copy(openId = null, sheet = null) else it }
        return ok
    }

    /** Keep it: the question goes, nothing changes. */
    fun cancelQuestion() = derive { it.copy(deleting = null, typed = "", removingKind = null) }

    /** What is typed in the delete question's word field. */
    fun setTyped(text: String) = derive { if (it.deleting != null) it.copy(typed = text) else it }

    /**
     * Asks before removing the kind [kindId], saying how many tags have it, none included (owner, 2026-12-06: a kind
     * no tag has went without a question, and nothing could bring it back).
     */
    suspend fun requestRemoveKind(kindId: String) {
        val count = try {
            withContext(NonCancellable) { app.inventory.kindTagCount(kindId) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            failed()
            return
        }
        derive { it.copy(removingKind = KindRemoval(kindId, count), deleting = null, sheet = null) }
    }

    /** Remove: the kind goes; its tags keep no kind. Read and closed in one step, as [confirmDelete]. */
    suspend fun confirmRemoveKind(): Boolean {
        val removal = take({ it.removingKind }) { it.copy(removingKind = null) } ?: return false
        return removeKind(removal.kindId, removal.tags)
    }

    /**
     * Removes [kindId] while [shown] tags have it (decision 6). When more or fewer have it now, nothing is removed and
     * the question asks with the count now; when none has it now, it goes without one.
     */
    private suspend fun removeKind(kindId: String, shown: Int): Boolean {
        var expected = shown
        while (true) {
            var now: Int? = null
            val ok = write(refused = { e -> (e as? KindTagCountChanged)?.now?.also { now = it } != null }) {
                app.inventory.deleteKind(kindId, expectedTags = expected)
            }
            val count = now ?: return ok
            if (count == 0) {
                expected = 0
                continue
            }
            // Asked again, unless the person opened something else meanwhile.
            derive {
                if (it.sheet == null && it.deleting == null && it.removingKind == null) {
                    it.copy(removingKind = KindRemoval(kindId, count))
                } else {
                    it
                }
            }
            return false
        }
    }

    // ---- Show its items ----

    /**
     * "Show its items": [search] filtered by the open tag alone, its sub-tags included; the screen then goes to Search.
     * The tag closes, so the next visit to Tags shows the list.
     */
    fun showItems(search: SearchModel) {
        val id = _state.value.open?.tag?.id ?: return
        search.showTag(id)
        close()
    }

    /** Runs [block] (a write the screen asked for) in the session's scope, so it ends after the screen has gone. */
    fun launch(block: suspend TagsModel.() -> Unit) {
        scope.launch { block() }
    }

    /**
     * Takes what [pick] finds in the state and changes the state by [clear] in one step (compare and set), so of two
     * quick taps only one acts; null when there is nothing to take.
     */
    private fun <T : Any> take(pick: (TagsState) -> T?, clear: (TagsState) -> TagsState): T? {
        while (true) {
            val s = _state.value
            val found = pick(s) ?: return null
            if (_state.compareAndSet(s, derived(clear(s), snap))) return found
        }
    }

    /**
     * One write, not cancelled with its caller; false when it failed, which shows the failure line, or was [refused]
     * (a change the person must be asked about again), which does not.
     */
    private suspend fun write(refused: (Exception) -> Boolean = { false }, block: suspend () -> Unit): Boolean {
        // The next change ends the undo bar of the one before (the Item page's and Search's rule).
        if (_state.value.undo != null) derive { it.copy(undo = null) }
        val ok = try {
            withContext(NonCancellable) { block() }
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (refused(e)) return false
            false
        } finally {
            writesDone++
        }
        if (ok) _state.update { it.copy(failed = false) } else failed()
        return ok
    }

    // The failure line takes the undo bar's place, so the bar's Undo (Ctrl+Z on Windows) goes with it.
    private fun failed() = _state.update { it.copy(failed = true, failures = it.failures + 1, undo = null, undoText = null) }

    // ---- What the state shows ----

    /** [s] with everything it shows derived from [snap] and its choices; as it is before the first read. */
    private fun derived(s: TagsState, snap: Snapshot?): TagsState {
        if (snap == null) return s
        val str = strings()
        val kinds = snap.kinds.map { KindRow(it.id, shownName(it, str)) }
        val kindById = kinds.associateBy { it.id }
        val order = byName<Tag> { it.name to it.id }
        fun row(t: Tag) = TagRow(t, snap.own[t.id] ?: 0, snap.children[t.id]?.size ?: 0)
        val top = snap.children[null].orEmpty().sortedWith(order)
        val groups = kinds.mapNotNull { k ->
            top.filter { it.kind == k.id }.takeIf { it.isNotEmpty() }?.let { KindGroup(k.id, k.shownName, it.map(::row)) }
        } + listOfNotNull(top.filter { it.kind == null }.takeIf { it.isNotEmpty() }?.let { KindGroup(null, str.kindNone, it.map(::row)) })

        // The open tag: gone, or moved elsewhere than this screen put it, its page closes (States).
        var x = s
        val found = s.openId?.let(snap.tree::get)
        if (s.openId != null && (found == null || found.parentId !in s.openParents)) {
            x = x.copy(openId = null, sheet = x.sheet.takeIf { !it.aboutTheTag() }, deleting = null)
        }
        val tag = x.openId?.let(snap.tree::get)
        val open = tag?.let { t ->
            val parent = t.parentId?.let(snap.tree::get)
            val show = snap.shown[t.id] ?: 0
            val own = snap.own[t.id] ?: 0
            OpenTag(
                tag = t,
                parent = parent,
                pathLine = if (parent == null) str.tagTopLevel else str.tagUnder(tagPath(parent, snap.tree)),
                countLine = if (show == 0) str.noItemsYet else str.tagCount(own, t.name, show - own),
                showItems = show,
                subTags = snap.children[t.id].orEmpty().sortedWith(order).map(::row),
                kind = t.kind?.let(kindById::get),
            )
        }
        val root = tag?.let { t ->
            var at = t
            val seen = mutableSetOf(t.id)
            while (true) {
                val up = at.parentId?.let(snap.tree::get) ?: break
                if (!seen.add(up.id)) break
                at = up
            }
            at.id
        }

        // The sheet's field: a name a sibling (or another kind) has is refused, with the message quoting the name it
        // has, not the draft's spelling (decisions 7 and 9).
        val name = x.draft.trim()
        var error: String? = null
        var ready = false
        when (val sheet = x.sheet) {
            is TagsSheet.NewTag -> {
                val parent = sheet.parentId?.let(snap.tree::get)
                val clash = if (name.isEmpty()) null else snap.children[sheet.parentId].orEmpty().firstOrNull { sameItemName(it.name, name) }
                if (clash != null) error = if (parent == null) str.tagTakenTop(clash.name) else str.tagTakenUnder(parent.name, clash.name)
                ready = name.isNotEmpty() && clash == null && (sheet.parentId == null || parent != null)
            }
            TagsSheet.Rename -> if (tag != null) {
                val parent = tag.parentId?.let(snap.tree::get)
                val clash = if (name.isEmpty()) null else
                    snap.children[tag.parentId].orEmpty().firstOrNull { it.id != tag.id && sameItemName(it.name, name) }
                if (clash != null) error = if (parent == null) str.tagTakenTop(clash.name) else str.tagTakenUnder(parent.name, clash.name)
                ready = name.isNotEmpty() && name != tag.name && clash == null
            }
            TagsSheet.NewKind -> {
                val clash = if (name.isEmpty()) null else takenKind(snap.kinds, kinds, null, name)
                if (clash != null) error = str.kindTaken(kindById[clash]?.shownName ?: name)
                ready = name.isNotEmpty() && clash == null
            }
            is TagsSheet.RenameKind -> kindById[sheet.kindId]?.let { k ->
                val clash = if (name.isEmpty()) null else takenKind(snap.kinds, kinds, k.id, name)
                if (clash != null) error = str.kindTaken(kindById[clash]?.shownName ?: name)
                ready = name.isNotEmpty() && name != k.shownName && clash == null
            }
            else -> Unit
        }

        // The move picker (decision 2, R35).
        var moveTop: MoveTarget? = null
        var moveTargets = emptyList<MoveTarget>()
        if (x.sheet == TagsSheet.Move && tag != null) {
            val own = subTree(tag.id, snap.children)
            fun reason(parentId: String?) = when {
                parentId == tag.parentId -> str.now
                snap.children[parentId].orEmpty().any { it.id != tag.id && sameItemName(it.name, tag.name) } -> str.hasChildNamed(tag.name)
                else -> null
            }
            moveTop = MoveTarget(null, str.tagTopLevel, reason(null))
            val words = searchWords(x.moveText)
            moveTargets = snap.tags.filter { it.id !in own }
                .map { MoveTarget(it.id, tagPath(it, snap.tree), reason(it.id)) }
                .filter { t -> foldForSearch(t.path).let { path -> words.all { it in path } } }
                .sortedWith { a, b -> compareNames(a.path, b.path).let { c -> if (c != 0) c else a.id.orEmpty().compareTo(b.id.orEmpty()) } }
        }

        // The questions, in this language.
        val deleting = x.deleting?.takeIf { it.tag.id == x.openId }
        val removing = x.removingKind?.takeIf { it.kindId in kindById }
        val question = when {
            deleting != null -> TagsQuestion.DeleteTag(str.deleteTagTitle(deleting.tag.name), deleteBody(str, deleting))
            removing != null -> TagsQuestion.RemoveKind(
                str.removeKindTitle(kindById.getValue(removing.kindId).shownName), str.removeKindBody(removing.tags),
            )
            else -> null
        }

        // The undo bar, in this language. It goes when Undo could no longer put back just this change: what it changed
        // was changed again or deleted (on another device), or what it would put back is gone. The value before the
        // change still counts: this read may predate the change's own write. A read begun before that write ended
        // may even show an older change of this page's, so it does not judge the bar at all.
        fun kindName(id: String?) = if (id == null) null else kindById[id]?.shownName
        fun storedKindName(id: String, name: String) = if (DEFAULT_KIND_NAMES[id] == name) str.kindName(id) else name
        val undo = x.undo?.takeIf { u ->
            snap.writesBefore < undoWrittenAt || when (u) {
                is TagsUndo.Kind -> snap.tree[u.tagId]?.let { it.kind == u.after || it.kind == u.before } == true &&
                    (u.before == null || u.before in kindById)
                is TagsUndo.Moved -> snap.tree[u.tagId]?.let { it.parentId == u.after || it.parentId == u.before } == true &&
                    (u.before == null || u.before in snap.tree)
                is TagsUndo.Renamed -> snap.tree[u.tagId]?.let { it.name == u.after || it.name == u.before } == true
                is TagsUndo.KindRenamed -> snap.kinds.firstOrNull { it.id == u.kindId }?.let { it.name == u.after || it.name == u.before } == true
            }
        }
        val undoText = when (undo) {
            null -> null
            is TagsUndo.Kind -> kindName(undo.after)?.let { str.tagKindSet(undo.tagName, it) } ?: str.tagKindCleared(undo.tagName)
            is TagsUndo.Moved -> undo.afterPath?.let { str.tagMovedUnder(undo.tagName, it) } ?: str.tagMovedTop(undo.tagName)
            is TagsUndo.Renamed -> str.tagRenamed(undo.before, undo.after)
            is TagsUndo.KindRenamed -> str.kindRenamed(storedKindName(undo.kindId, undo.before), undo.after)
        }

        return x.copy(
            undo = undo,
            undoText = undoText,
            loading = false,
            groups = groups,
            kinds = kinds,
            open = open,
            openRootId = root,
            draftError = error,
            draftReady = ready,
            moveTop = moveTop,
            moveTargets = moveTargets,
            deleting = deleting,
            removingKind = removing,
            question = question, word = if (deleting != null) str.deleteWord else "",
        )
    }

    private fun TagsSheet?.aboutTheTag() = this == TagsSheet.Rename || this == TagsSheet.Move || this == TagsSheet.Kind ||
        (this is TagsSheet.NewTag && parentId != null)

    /**
     * The id of a kind other than [except] that has [name], as stored or as shown, or null; a default kind that still
     * shows its built-in name has its name in every language (in English, "Funzione" is Function's).
     */
    private fun takenKind(stored: List<TagKind>, shown: List<KindRow>, except: String?, name: String): String? =
        stored.firstOrNull { it.id != except && sameItemName(it.name, name) }?.id
            ?: shown.firstOrNull { it.id != except && sameItemName(it.shownName, name) }?.id
            ?: stored.firstOrNull { k ->
                k.id != except && DEFAULT_KIND_NAMES[k.id] == k.name &&
                    AppLanguage.entries.any { sameItemName(stringsFor(it).kindName(k.id), name) }
            }?.id

    private fun shownName(kind: TagKind, str: Strings): String =
        if (DEFAULT_KIND_NAMES[kind.id] == kind.name) str.kindName(kind.id) else kind.name

    /**
     * Decision 5's question: where the sub-tags go (renamed ones said, decision 4), the items and places that lose the
     * tag, the fields it gave them, and that it is final.
     */
    private fun deleteBody(str: Strings, p: TagDeletePreview): String {
        val parts = mutableListOf<String>()
        val parent = p.parent?.name
        val renamed = p.moving.mapNotNull { m ->
            m.newName?.let { SubTagRenamed(m.tag.name, it, m.clash ?: m.tag.name, m.alongside) }
        }
        if (p.moving.isNotEmpty()) {
            val first = p.moving.first().tag.name
            parts += when {
                renamed.isEmpty() && parent == null -> str.deleteTagSubsTop(p.moving.size, first)
                renamed.isEmpty() -> str.deleteTagSubsUnder(p.moving.size, first, requireNotNull(parent))
                p.moving.size == 1 -> str.deleteTagRenamed(renamed.single(), parent)
                else -> str.deleteTagSubsRenamed(p.moving.size, renamed, parent)
            }
        }
        if (p.items + p.places > 0) {
            parts += str.deleteTagLoses(p.items, p.places, if (renamed.isEmpty()) null else p.tag.name, nothingElse = p.fields.isEmpty())
        }
        if (p.fields.isNotEmpty()) parts += str.deleteTagFields(p.fields.map { fieldName(it, str) })
        parts += str.cantUndo
        return parts.joinToString(" ")
    }

    private fun subTree(rootId: String, children: Map<String?, List<Tag>>): Set<String> {
        val seen = mutableSetOf<String>()
        val todo = ArrayDeque(listOf(rootId))
        while (todo.isNotEmpty()) {
            val id = todo.removeLast()
            if (seen.add(id)) children[id].orEmpty().forEach { todo += it.id }
        }
        return seen
    }
}
