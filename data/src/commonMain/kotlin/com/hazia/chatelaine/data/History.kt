package com.hazia.chatelaine.data

import com.hazia.chatelaine.core.sync.Row
import com.hazia.chatelaine.core.sync.Stamp
import com.hazia.chatelaine.data.sync.RecordCodec

/**
 * A version of one field group that a later one replaced in a merge (R54), and where it stood. [lostId] names the
 * entry in the sync tables that holds it. [values] are the group's fields, as the table's row names them.
 */
data class LostValue(
    val lostId: Long,
    val table: String,
    val id: String,
    val group: String,
    val values: Map<String, Any?>,
    val stamp: Stamp,
)

/**
 * An earlier value of one field (R52, R54): one this device's own edit replaced ([Kind.OWN]), or one a later version
 * replaced in a merge ([Kind.OVERWRITTEN]). [entryId] names its entry among those of its kind. The item's tags are
 * the group `tags`, its value the tag ids ([tagIds]).
 */
data class EarlierValue(
    val kind: Kind,
    val table: String,
    val id: String,
    val group: String,
    val values: Map<String, Any?>,
    val stamp: Stamp,
    val entryId: Long,
) {
    enum class Kind { OWN, OVERWRITTEN }

    /** The tag ids of an entry of the item's tags. */
    val tagIds: Set<String> get() = tagIdsOf(values)

    /** What an entry of a field's value held; null for an entry of another group, or one this version cannot read. */
    val fieldInput: FieldInput?
        get() = (values["json"] as? String)?.takeIf { group == VALUE }?.let { runCatching { decodeInput(it) }.getOrNull() }
}

/** The versions the merge replaced and this device's own earlier values, and the way back to one (R52, R54, R55). */
class History internal constructor(private val db: ChatelaineDatabase, private val writes: LocalWrites) {

    private val sync get() = db.syncDao()

    /** What [group] of the row [id] in [table] held before a later version replaced it, oldest entry first. */
    suspend fun overwritten(table: String, id: String, group: String): List<LostValue> =
        sync.lostFor(table, id, group).map {
            val g = RecordCodec.decodeGroup(it.groupJson)
            LostValue(it.id, it.tbl, it.rowId, it.grp, g.values, g.stamp)
        }

    /** The groups of the row [id] in [table] that hold a replaced version, in one query (the Item page's buttons). */
    suspend fun groupsWithOverwritten(table: String, id: String): Set<String> = sync.lostGroups(table, id).toSet()

    /** Both kinds of earlier value of [group], oldest stamp first. */
    suspend fun earlier(table: String, id: String, group: String): List<EarlierValue> {
        val own = sync.ownFor(table, id, group).map {
            val g = RecordCodec.decodeGroup(it.groupJson)
            EarlierValue(EarlierValue.Kind.OWN, it.tbl, it.rowId, it.grp, g.values, g.stamp, it.id)
        }
        val lost = overwritten(table, id, group).map {
            EarlierValue(EarlierValue.Kind.OVERWRITTEN, it.table, it.id, it.group, it.values, it.stamp, it.lostId)
        }
        return (own + lost).sortedWith(compareBy({ it.stamp }, { it.kind }, { it.entryId }))
    }

    /** The groups of the row [id] in [table] with an earlier value of either kind. */
    suspend fun groupsWithEarlier(table: String, id: String): Set<String> =
        sync.ownGroups(table, id).toSet() + sync.lostGroups(table, id)

    /** Both kinds of earlier value of what [ownerId], an item or a place, held in the field [defId], oldest first. */
    suspend fun earlierFieldValues(ownerId: String, defId: String): List<EarlierValue> =
        earlier(FIELD_VALUE, valueId(ownerId, defId), VALUE)

    /** Which of [defIds] hold an earlier value of either kind for [ownerId] (the Item page's buttons). */
    suspend fun fieldsWithEarlier(ownerId: String, defIds: Collection<String>): Set<String> =
        defIds.filterTo(HashSet()) { groupsWithEarlier(FIELD_VALUE, valueId(ownerId, it)).isNotEmpty() }

    /** Makes [earlier] current again as a new local edit, as [restore] of a [LostValue] does for its kind. */
    suspend fun restore(earlier: EarlierValue) = when (earlier.kind) {
        EarlierValue.Kind.OVERWRITTEN ->
            restore(LostValue(earlier.entryId, earlier.table, earlier.id, earlier.group, earlier.values, earlier.stamp))
        EarlierValue.Kind.OWN -> if (earlier.table == ITEM && earlier.group == TAGS) restoreTags(earlier) else restoreOwn(earlier)
    }

    /**
     * Writes [lost] back as a new local edit, so it wins everywhere. The version it replaces is kept in turn, and
     * [lost] stops being listed, in the same transaction. An entry already restored is refused
     * (`IllegalArgumentException`); so is one whose row, or a row its value names, is gone, a place, tag or kind it
     * names being gone once it was deleted (`IllegalStateException`). A restored parent that makes a cycle of tags or places is not refused here: the
     * walks over those trees survive a cycle and a repair step ends it.
     */
    suspend fun restore(lost: LostValue) {
        require(lost.table in writes.tables) { "no table ${lost.table}" }
        writes.write({
            val entry = sync.lostById(lost.lostId)
            require(entry != null && entry.tbl == lost.table && entry.rowId == lost.id && entry.grp == lost.group) {
                "the earlier version is not in history any more: it was restored already"
            }
            checkRestorable(lost.table, lost.id, lost.group, lost.stamp, lost.values)
            sync.clearLost(listOf(lost.lostId))
            mapOf(lost.table to listOf(lost.id))
        }) { store, _ ->
            val row = requireNotNull(store.row(lost.id)) { "no ${lost.table} row ${lost.id}" }
            val current = row.groups[lost.group]
            if (current != null && current.values != lost.values) store.lost(row, lost.group, current)
            store.put(row.set(lost.group, writes.clock.tick(), lost.values))
        }
    }

    /** One of this device's own earlier values, written back as a new edit; the value it replaces is kept in turn. */
    private suspend fun restoreOwn(earlier: EarlierValue) {
        require(earlier.table in writes.tables) { "no table ${earlier.table}" }
        writes.write({
            requireOwnEntry(earlier)
            checkRestorable(earlier.table, earlier.id, earlier.group, earlier.stamp, earlier.values)
            sync.clearOwn(earlier.entryId)
            mapOf(earlier.table to listOf(earlier.id))
        }) { store, _ ->
            val row = requireNotNull(store.row(earlier.id)) { "no ${earlier.table} row ${earlier.id}" }
            store.put(row.set(earlier.group, writes.clock.tick(), earlier.values))
        }
    }

    /** Gives the item the tags it had: in one write, so it is one edit and one entry of its own history. */
    private suspend fun restoreTags(earlier: EarlierValue) {
        val wanted = earlier.tagIds
        val fresh = mutableListOf<String>()
        val accepted = mutableListOf<String>()
        val doomed = mutableListOf<String>()
        writes.write({
            requireOwnEntry(earlier)
            if (db.itemDao().item(earlier.id) == null) throw IllegalStateException("cannot restore: the item ${earlier.id} is gone")
            val known = db.tagDao().tags(wanted.toList()).map { it.id }.toSet()
            wanted.firstOrNull { it !in known }?.let { throw IllegalStateException("cannot restore: the tag $it is gone") }
            val links = db.itemTagDao().linksOfItem(earlier.id)
            val have = links.associateBy { it.tagId }
            fresh += wanted.filter { it !in have }
            accepted += links.filter { it.suggested && it.tagId in wanted }.map { it.id }
            doomed += links.filter { !it.suggested && it.tagId !in wanted }.map { it.id }
            sync.clearOwn(earlier.entryId)
            mapOf(ITEM_TAG to fresh.map { linkId(earlier.id, it) } + accepted + doomed)
        }) { store, _ ->
            val s = writes.clock.tick()
            fresh.forEach { writes.createDerived(store, linkRow(s, earlier.id, it)) }
            accepted.forEach { store.put(requireNotNull(store.row(it)).edit(SUGGESTED, s, mapOf("suggested" to false))) }
            doomed.forEach { writes.merger.purge(store, it) }
        }
    }

    private suspend fun requireOwnEntry(earlier: EarlierValue) {
        val entry = sync.ownById(earlier.entryId)
        require(entry != null && entry.tbl == earlier.table && entry.rowId == earlier.id && entry.grp == earlier.group) {
            "the earlier value is not in history any more: it was restored already"
        }
    }

    /** Refuses a restore whose row, or a row or place, tag or kind its value names, is gone. */
    private suspend fun checkRestorable(tableName: String, id: String, group: String, stamp: Stamp, values: Map<String, Any?>) {
        val table = writes.tables.getValue(tableName)
        val row: Row = table.load(listOf(id)).singleOrNull()
            ?: throw IllegalStateException("cannot restore: the $tableName row $id is gone")
        val restored = row.set(group, stamp, values)
        for ((parentTable, parentId) in table.parents(restored)) {
            if (writes.tables.getValue(parentTable).load(listOf(parentId)).isEmpty()) {
                throw IllegalStateException("cannot restore: it names the $parentTable row $parentId, which is gone")
            }
        }
        // A place, parent tag, home or kind deleted since: the delete moved the row off it (R152).
        val named = table.refs(restored) - table.refs(row).toSet()
        val deleted = if (named.isEmpty()) null else sync.purges(named).firstOrNull()
        if (deleted != null) throw IllegalStateException("cannot restore: it names ${deleted.id}, which was deleted")
    }
}
