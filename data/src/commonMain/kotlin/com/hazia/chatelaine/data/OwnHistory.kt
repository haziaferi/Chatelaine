package com.hazia.chatelaine.data

import com.hazia.chatelaine.core.sync.Group
import com.hazia.chatelaine.core.sync.Row
import com.hazia.chatelaine.core.sync.Stamp
import com.hazia.chatelaine.data.sync.OwnHistoryEntity
import com.hazia.chatelaine.data.sync.RecordCodec
import com.hazia.chatelaine.data.sync.StagedStore

/** How many earlier values of one field this device keeps of its own edits (R52). */
const val OWN_HISTORY_CAP = 50

/** The item's tags, as one field of its own history: the accepted tags' ids, sorted, joined by commas. */
internal const val TAGS = "tags"

/** The item groups whose own earlier values are kept (decision 6); the trash and photo flag are not. */
private val OWN_ITEM_GROUPS = setOf(NAME, NOTES, QUANTITY, PLACE, AWAY)

internal fun tagIdsValue(ids: Collection<String>) = ids.sorted().joinToString(",")

internal fun tagIdsOf(values: Map<String, Any?>): Set<String> =
    (values[TAGS] as String).split(',').filter { it.isNotEmpty() }.toSet()

/**
 * Records, inside one local write, what the groups it changed held before (R52): one entry per changed group, however
 * many edits of it the write made. A blank earlier value (no notes, no count, no place, no tags, not away) is not
 * kept: the field's first fill has nothing earlier, as a field value's first set has none, nor has one filled again
 * after it was emptied. A value the write keeps as lost (R54), being another device's, is not kept here
 * too. Imports and restores from sync go through [com.hazia.chatelaine.data.sync.RecordImport],
 * which records nothing here.
 */
internal class OwnHistoryRecorder(private val db: ChatelaineDatabase) {

    suspend fun record(store: StagedStore) {
        val entries = mutableListOf<OwnHistoryEntity>()
        val tagChanges = mutableMapOf<String, MutableMap<String, Boolean>>() // item id -> tag id -> carries it after
        for ((before, after) in store.edits()) {
            when ((before ?: after)?.table) {
                ITEM -> if (before != null && after != null) {
                    for (group in OWN_ITEM_GROUPS) changed(before, after, group)?.let(entries::add)
                }
                FIELD_VALUE -> if (before != null && after != null) changed(before, after, VALUE)?.let(entries::add)
                ITEM_TAG -> {
                    val link = (before ?: after)!!.groups.getValue(LINK).values
                    val carries = after != null && after.groups[SUGGESTED]?.values?.get("suggested") != true
                    tagChanges.getOrPut(link["itemId"] as String) { mutableMapOf() }[link["tagId"] as String] = carries
                }
            }
        }
        for ((itemId, changes) in tagChanges) tagsEntry(itemId, changes)?.let(entries::add)
        val lost = store.keptAsLost()
        entries.removeAll { (it.rowId to it.grp) in lost }
        if (entries.isEmpty()) return
        val sync = db.syncDao()
        sync.addOwn(entries)
        entries.map { Triple(it.tbl, it.rowId, it.grp) }.distinct().forEach { (t, id, g) -> sync.trimOwn(t, id, g, OWN_HISTORY_CAP) }
    }

    private fun changed(before: Row, after: Row, group: String): OwnHistoryEntity? {
        val was = before.groups[group] ?: return null
        if (after.groups[group]?.values == was.values) return null
        if (was.values.values.all { it == null || it == "" || it == false }) return null // a first fill: nothing earlier
        if (before.table == FIELD_VALUE && runCatching { decodeInput(was.values["json"] as String).holdsNothing }.getOrDefault(false)) return null
        return OwnHistoryEntity(0, before.id, before.table, group, RecordCodec.encodeGroup(was))
    }

    /** The item's tags before this write, when the write changed which tags it carries; null for an item made in it. */
    private suspend fun tagsEntry(itemId: String, changes: Map<String, Boolean>): OwnHistoryEntity? {
        if (db.itemDao().item(itemId) == null) return null
        val accepted = db.itemTagDao().linksOfItem(itemId).filter { !it.suggested }
        val before = accepted.map { it.tagId }.toSet()
        val after = before - changes.filterValues { !it }.keys + changes.filterValues { it }.keys
        if (after == before || before.isEmpty()) return null
        val stamp = accepted.map { it.toRow() }.flatMap { r -> r.groups.values.map { it.stamp } }.maxOrNull() ?: Stamp(0, "")
        return OwnHistoryEntity(0, itemId, ITEM, TAGS, RecordCodec.encodeGroup(Group(stamp, mapOf(TAGS to tagIdsValue(before)))))
    }
}
