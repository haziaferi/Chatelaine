package com.hazia.chatelaine.data

import com.hazia.chatelaine.core.sync.Group
import com.hazia.chatelaine.core.sync.Ids
import com.hazia.chatelaine.core.sync.Row
import com.hazia.chatelaine.core.sync.Stamp
import com.hazia.chatelaine.data.sync.StagedStore
import com.hazia.chatelaine.data.sync.readChunked

/**
 * What the app calls to read and change items, tags and tag kinds. Every change is one local write
 * (one transaction, one clock tick per edit); a deletion purges the row, so it never comes back from
 * a peer that still holds it.
 */
class Inventory internal constructor(private val db: ChatelaineDatabase, private val writes: LocalWrites) {

    private val items get() = db.itemDao()
    private val tags get() = db.tagDao()
    private val kinds get() = db.tagKindDao()
    private val links get() = db.itemTagDao()
    private val places get() = db.placeDao()
    private val placeLinks get() = db.placeTagDao()
    private val photos get() = db.photoDao()
    private val regions get() = db.photoRegionDao()
    private val fieldValues get() = db.fieldValueDao()
    private val fieldAttaches get() = db.fieldAttachDao()
    private val fieldDefs get() = db.fieldDefDao()

    // ---- items ----

    /** A new item with only a name (R25, R29); with no place it is unplaced (R30). */
    suspend fun addItem(name: String): String {
        require(name.isNotBlank()) { "an item needs a name" }
        val id = Ids.new()
        create(ITEM to listOf(id)) { s -> listOf(itemRow(id, s, name)) }
        return id
    }

    /** A new item named [name] in [placeId] (the Place page's "Item here"), in one write: never left unplaced. */
    suspend fun addItem(name: String, placeId: String): String {
        require(name.isNotBlank()) { "an item needs a name" }
        val id = Ids.new()
        writes.write({
            requireNotNull(places.place(placeId)) { "no place $placeId" }
            mapOf(ITEM to listOf(id))
        }) { store, _ ->
            val s = writes.clock.tick()
            val row = itemRow(id, s, name)
            writes.merger.created(store, row.copy(groups = row.groups + (PLACE to Group(s, mapOf("placeId" to placeId)))))
        }
        return id
    }

    /**
     * Gives the item the name [name]. [seen] is the name the person was editing from, when known: if another device's
     * edit replaced it meanwhile (a sync while typing), that replaced value is kept in history (R54), as a merge keeps
     * the version it replaces.
     */
    suspend fun rename(itemId: String, name: String, seen: String? = null) {
        require(name.isNotBlank()) { "an item needs a name" }
        editItem(itemId, NAME, mapOf("name" to name), seen?.let { mapOf("name" to it) })
    }

    /** The item's notes; [seen] as for [rename]. */
    suspend fun setNotes(itemId: String, notes: String, seen: String? = null) =
        editItem(itemId, NOTES, mapOf("notes" to notes), seen?.let { mapOf("notes" to it) })

    /**
     * How many; [approx] makes it "about N" (R26). A null [count] is not counted. [seen] is the count and About the
     * person was editing from, as for [rename].
     */
    suspend fun setQuantity(itemId: String, count: Long?, approx: Boolean, seen: Pair<Long?, Boolean>? = null) {
        require(count == null || count >= 0) { "a quantity is not negative" }
        require(count != null || !approx) { "\"about\" needs a number" }
        editItem(
            itemId, QUANTITY, mapOf("count" to count, "approx" to approx),
            seen?.let { mapOf("count" to it.first, "approx" to it.second) },
        )
    }

    /**
     * Changes [group] of the item. With [seen] (what the edit was made from), a stored version that differs from it and
     * from the edit is kept in history: another device's edit the person had not seen. The "photo outdated" flag is
     * left as it is: the person is asked (R31, [setPhotoOutdated]).
     */
    private suspend fun editItem(itemId: String, group: String, changes: Map<String, Any?>, seen: Map<String, Any?>? = null) {
        writes.write({
            requireNotNull(items.item(itemId)) { "no item $itemId" }
            mapOf(ITEM to listOf(itemId))
        }) { store, _ ->
            val s = writes.clock.tick()
            val row = requireNotNull(store.row(itemId)) { "no $ITEM row $itemId" }
            val edited = row.edit(group, s, changes)
            val before = row.groups.getValue(group)
            val after = edited.groups.getValue(group)
            val changed = after.values != before.values
            if (seen != null && changed && before.values != before.values + seen) store.lost(row, group, before)
            store.put(edited)
        }
    }

    /**
     * Turns one item that stands for [parts] identical things into [parts] items of one each (R28): the item
     * itself is the first, the others copy its name, notes, place, state, tags, and fields with their values, those
     * stored for a field that is off it now included. The quantity must be [parts], not counted, or an "about" count
     * (any number of parts then: the count was a guess).
     */
    suspend fun splitItem(itemId: String, parts: Int): List<String> {
        require(parts >= 2) { "splitting makes at least two items" }
        val copies = mutableListOf<String>()
        val linkCopies = mutableListOf<LinkCopy>()
        val attachCopies = mutableListOf<Row>()
        val valueCopies = mutableListOf<Row>()
        writes.write({
            val item = requireNotNull(items.item(itemId)) { "no item $itemId" }
            require(item.quantityCount == null || item.quantityApprox || item.quantityCount == parts.toLong()) {
                "the quantity ${item.quantityCount} does not split into $parts"
            }
            repeat(parts - 1) { copies += Ids.new() }
            val own = links.linksOfItem(itemId)
            val attached = fieldAttaches.attachesToItem(itemId)
            val values = fieldValues.valuesOfOwner(itemId)
            for (copy in copies) {
                own.forEach { linkCopies += LinkCopy(copy, it.tagId, it.suggested) }
                attached.forEach { attachCopies += it.copy(id = attachId(it.defId, "item:$copy"), itemId = copy).toRow() }
                values.forEach { valueCopies += it.copy(id = valueId(copy, it.defId), ownerId = copy).toRow() }
            }
            mapOf(
                ITEM to listOf(itemId) + copies, ITEM_TAG to linkCopies.map { linkId(it.item, it.tag) },
                FIELD_ATTACH to attachCopies.map { it.id }, FIELD_VALUE to valueCopies.map { it.id },
            )
        }) { store, _ ->
            val s = writes.clock.tick()
            val original = requireNotNull(store.row(itemId))
            // The person is asked about the item's photo (R31). The copies have none, so nothing of theirs is outdated:
            // a raised flag copied over could never be lowered.
            store.put(original.edit(QUANTITY, s, mapOf("count" to 1L, "approx" to false)))
            val one = Group(s, mapOf("count" to 1L, "approx" to false))
            val noPhoto = Group(s, mapOf("outdated" to false))
            for (copy in copies) {
                val groups = original.groups.mapValues { (_, g) -> Group(s, g.values) } + (QUANTITY to one) + (PHOTO_OUTDATED to noPhoto)
                writes.merger.created(store, Row(ITEM, copy, groups))
            }
            for (c in linkCopies) writes.createDerived(store, linkRow(s, c.item, c.tag, c.suggested))
            for (c in attachCopies + valueCopies) {
                writes.createDerived(store, c.copy(groups = c.groups.mapValues { (_, g) -> Group(s, g.values) }))
            }
        }
        return listOf(itemId) + copies
    }

    suspend fun state(itemId: String): ItemState {
        val item = requireNotNull(getItem(itemId)) { "no item $itemId" }
        return when {
            item.away -> ItemState.AWAY
            item.placeId != null -> ItemState.PLACED
            else -> ItemState.UNPLACED
        }
    }

    suspend fun setAway(itemId: String, away: Boolean) = editItem(itemId, AWAY, mapOf("away" to away))

    /** Removes the item, its tag links, its photos with their regions, and the regions that point to it, for good (R152). */
    suspend fun deleteItem(itemId: String) {
        val doomed = ItemPurge()
        writes.write({
            requireNotNull(items.item(itemId)) { "no item $itemId" }
            doomed.collect(listOf(itemId))
        }) { store, _ -> doomed.purge(store) }
    }

    /**
     * Takes back a [splitItem] of [itemId] (Task 13's undo): in one write, deletes the [copies] it made that are still
     * here (as [deleteItem] does) and gives the item back its quantity, [count] and [approx], as before the split.
     * Copies are deleted even if edited since: the undo lasts 10 s, and a copy has to reach another device by sync and
     * come back edited before one could be (a sync takes about a minute and a half each way).
     */
    suspend fun undoSplit(itemId: String, copies: List<String>, count: Long?, approx: Boolean) {
        require(count == null || count >= 0) { "a quantity is not negative" }
        require(count != null || !approx) { "\"about\" needs a number" }
        val doomed = ItemPurge()
        writes.write({
            requireNotNull(items.item(itemId)) { "no item $itemId" }
            val here = readChunked(copies.distinct().filter { it != itemId }) { items.items(it) }.map { it.id }
            doomed.collect(here) + mapOf(ITEM to here + itemId)
        }) { store, _ ->
            doomed.purge(store)
            val s = writes.clock.tick()
            val row = requireNotNull(store.row(itemId)) { "no $ITEM row $itemId" }
            store.put(row.edit(QUANTITY, s, mapOf("count" to count, "approx" to approx)))
        }
    }

    /** What deleting some items purges: the items, their links, values, attaches, photos and regions. */
    private inner class ItemPurge {
        val itemIds = mutableListOf<String>()
        val linkIds = mutableListOf<String>()
        val photoIds = mutableListOf<String>()
        val regionIds = mutableSetOf<String>()
        val valueIds = mutableListOf<String>()
        val attachIds = mutableListOf<String>()

        /** Finds what deleting [ids] purges (inside the write's transaction); the rows the write touches. */
        suspend fun collect(ids: List<String>): Map<String, List<String>> {
            for (itemId in ids) {
                itemIds += itemId
                valueIds += fieldValues.valuesOfOwner(itemId).map { it.id }
                attachIds += fieldAttaches.attachesToItem(itemId).map { it.id }
                linkIds += links.linksOfItem(itemId).map { it.id }
                val own = photos.photosOfItem(itemId).map { it.id }
                photoIds += own
                own.forEach { p -> regionIds += regions.regionsOfPhoto(p).map { it.id } }
                regionIds += regions.regionsOfItem(itemId).map { it.id }
            }
            return mapOf(
                ITEM to itemIds.toList(), ITEM_TAG to linkIds.toList(), PHOTO to photoIds.toList(),
                PHOTO_REGION to regionIds.toList(),
                FIELD_VALUE to valueIds.toList(), FIELD_ATTACH to attachIds.toList(),
            )
        }

        fun purge(store: StagedStore) {
            valueIds.forEach { writes.merger.purge(store, it) }
            attachIds.forEach { writes.merger.purge(store, it) }
            regionIds.forEach { writes.merger.purge(store, it) }
            photoIds.forEach { writes.merger.purge(store, it) }
            linkIds.forEach { writes.merger.purge(store, it) }
            itemIds.forEach { writes.merger.purge(store, it) }
        }
    }

    /** The item, or null when there is none or it is in the trash. */
    suspend fun getItem(itemId: String): Item? =
        items.item(itemId)?.takeIf { it.trashedAt == null }?.let { listOf(it).toItems().single() }

    /** Every item not in the trash. */
    suspend fun items(): List<Item> = items.allItems().live().toItems()

    /** Those of [itemIds] that are still items, one gone or in the trash left out, in no set order. */
    suspend fun items(itemIds: Collection<String>): List<Item> = readChunked(itemIds.distinct()) { items.items(it) }.live().toItems()

    /** Which of [itemIds] are still items ([items]), without reading them. */
    suspend fun liveIds(itemIds: Collection<String>): Set<String> = readChunked(itemIds.distinct()) { items.liveAmong(it) }.toSet()

    // ---- the trash (R152) ----

    /**
     * Moves the item to the trash: hidden from every read for the screens, kept whole (tags, photos, place, fields)
     * for [TRASH_DAYS] days. Its own group, stamped now, so it syncs and merges as any edit does.
     */
    suspend fun trashItem(itemId: String) = setTrashed(itemId, trashed = true)

    /**
     * Brings the item back from the trash as it was; a place that went meanwhile reads as none (unplaced). Refused with
     * [TrashExpired] once its [TRASH_DAYS] days are over, though not yet purged here: a restore stamped after another
     * device's purge would take the purge back and bring the item back without the tags and photos purged with it.
     */
    suspend fun restoreFromTrash(itemId: String) = setTrashed(itemId, trashed = false)

    private suspend fun setTrashed(itemId: String, trashed: Boolean) {
        var trashedAt: Long? = null
        writes.write({
            val item = requireNotNull(items.item(itemId)) { "no item $itemId" }
            require((item.trashedAt == null) == trashed) { if (trashed) "already in the trash" else "not in the trash" }
            trashedAt = item.trashedAt
            mapOf(ITEM to listOf(itemId))
        }) { store, _ ->
            val s = writes.clock.tick()
            trashedAt?.let { if (trashIsOver(it, s.hlc)) throw TrashExpired() }
            val row = requireNotNull(store.row(itemId)) { "no $ITEM row $itemId" }
            store.put(row.edit(TRASH, s, mapOf("trashedAt" to if (trashed) s.hlc else null)))
        }
    }

    /** What the trash holds, the most recently trashed first. */
    suspend fun trash(): List<TrashedItem> {
        val trashed = items.trashed()
        if (trashed.isEmpty()) return emptyList()
        val listed = trashed.toItems()
        val all = places().associateBy { it.id }
        return trashed.zip(listed) { e, item ->
            val at = requireNotNull(e.trashedAt)
            // Its place changed while it waited, to none: only a place deleted meanwhile does that.
            TrashedItem(item, at, item.placeId?.let { pathOf(it, all) }, placeLost = item.placeId == null && e.placeHlc > at)
        }.sortedWith(compareByDescending<TrashedItem> { it.trashedAt }.thenBy { it.item.id })
    }

    /** The names of those of [itemIds] still kept, by id: one in the trash is named too, until its days there are over. */
    suspend fun itemNames(itemIds: Collection<String>): Map<String, String> {
        val now = writes.clock.now()
        return readChunked(itemIds.distinct()) { items.items(it) }
            .filter { item -> item.trashedAt?.let { trashIsOver(it, now) } != true }.associate { it.id to it.name }
    }

    /**
     * How many items the trash lists at [now], without reading them: one past its [TRASH_DAYS] days
     * ([TrashedItem.isOver]) only waits to be purged and is not counted.
     */
    suspend fun trashCount(now: Long): Int = items.trashedSince(now - TRASH_DAYS * DAY_MILLIS)

    /**
     * Deletes for good every item in the trash, with its photos (R152), as [deleteItem] does. [expectedIds] is what the
     * person saw when they confirmed: an item trashed or restored meanwhile (on another device, by a sync) refuses the
     * whole of it with [TrashChanged], so nothing goes that was not shown. An item whose [TRASH_DAYS] days are over at
     * [now] was not shown ([TrashedItem.isOver]): it stays for [purgeExpiredTrash], and refuses nothing.
     */
    suspend fun emptyTrash(expectedIds: Set<String>, now: Long) {
        val doomed = ItemPurge()
        writes.write({
            val held = items.trashed().filter { it.id in expectedIds || !trashIsOver(requireNotNull(it.trashedAt), now) }
                .map { it.id }.toSet()
            if (held != expectedIds) throw TrashChanged(held)
            doomed.collect(held.sorted())
        }) { store, _ -> doomed.purge(store) }
    }

    /**
     * Deletes for good the items that went to the trash [TRASH_DAYS] days or more before [now] (wall-clock
     * milliseconds); the number deleted. With no sync folder it runs as the trash is read. [withFolder], each device
     * runs it after each sync, never before one, and only [SYNC_GRACE_DAYS] days later: a restore made in time on
     * another device may still be on its way. Whichever purges first, the purge registry keeps the item from coming
     * back (R59).
     */
    suspend fun purgeExpiredTrash(now: Long, withFolder: Boolean = false): Int {
        val days = if (withFolder) TRASH_DAYS + SYNC_GRACE_DAYS else TRASH_DAYS
        val doomed = ItemPurge()
        writes.write({
            val due = items.trashed().filter { trashIsOver(requireNotNull(it.trashedAt), now, days) }
            doomed.collect(due.map { it.id })
        }) { store, _ -> doomed.purge(store) }
        return doomed.itemIds.size
    }

    private fun List<ItemEntity>.live() = filter { it.trashedAt == null }

    // ---- tags ----

    /**
     * A new tag, top-level or under [parentId] (R34, R35). A name a sibling has already (a tag with the same parent, or
     * another top-level tag), as [sameItemName] compares names (case and outer spaces ignored), is refused with an
     * [IllegalArgumentException]. Under another parent the same name is a tag of its own ("fabric › red", "paint › red").
     * [kindId] gives it a kind in the same write (a new sub-tag takes its parent's, tags.md decision 7).
     */
    suspend fun addTag(name: String, parentId: String? = null, kindId: String? = null): String {
        val trimmed = name.trim()
        require(trimmed.isNotEmpty()) { "a tag needs a name" }
        val id = Ids.new()
        writes.write({
            if (parentId != null) requireNotNull(tags.tag(parentId)) { "no tag $parentId" }
            if (kindId != null) require(kinds.kinds(listOf(kindId)).isNotEmpty()) { "no kind $kindId" }
            require(tags.allTags().none { it.parentId == parentId && sameItemName(it.name, trimmed) }) {
                "a sibling named “$trimmed” exists"
            }
            mapOf(TAG to listOf(id))
        }) { store, _ -> writes.merger.created(store, tagRow(id, writes.clock.tick(), trimmed, parentId, kindId = kindId)) }
        return id
    }

    /**
     * A module's tag (R151), carrying the module's [moduleKey]. Its id comes from the key, as a preset field's does, so
     * two devices that turn the module on make one tag; made again, it is left as it is. [name] is the module's own,
     * the same on every device, and no one has written it yet: a rename outranks it, also one made before this device
     * turned the module on (as a preset field's, [Fields.definePreset]). One that comes back after a delete is written
     * now, or the delete would hold against it elsewhere.
     */
    internal suspend fun addModuleTag(name: String, moduleKey: String, parentId: String? = null): String {
        val trimmed = name.trim()
        require(trimmed.isNotEmpty()) { "a tag needs a name" }
        val id = moduleTagId(moduleKey)
        var fresh = false
        writes.write({
            if (parentId != null) requireNotNull(tags.tag(parentId)) { "no tag $parentId" }
            fresh = tags.tag(id) == null
            mapOf(TAG to if (fresh) listOf(id) else emptyList())
        }) { store, _ ->
            if (!fresh) return@write
            val s = if (store.purge(id) == null) NEVER_WRITTEN else writes.clock.tick()
            store.removePurge(id)
            writes.merger.created(store, tagRow(id, s, trimmed, parentId, moduleKey))
        }
        return id
    }

    /**
     * Moves [tagId] under [parentId], or to the top for null. A tag has one parent and never its own descendant (R35),
     * and is not moved next to a sibling of its name (as [addTag] refuses one, tags.md decision 2).
     */
    suspend fun setParent(tagId: String, parentId: String?) {
        writes.edit(TAG, tagId, PARENT, {
            val tag = requireNotNull(tags.tag(tagId)) { "no tag $tagId" }
            require(tags.allTags().none { it.id != tagId && it.parentId == parentId && sameItemName(it.name, tag.name) }) {
                "a sibling named “${tag.name}” exists there"
            }
            if (parentId != null) {
                requireNotNull(tags.tag(parentId)) { "no tag $parentId" }
                val seen = mutableSetOf<String>()
                var up: String? = parentId
                while (up != null && seen.add(up)) {
                    require(up != tagId) { "tag $tagId cannot sit under its own sub-tag" }
                    up = tags.tag(up)?.parentId
                }
            }
        }) { mapOf("parentId" to parentId) }
    }

    /** Sets the tag's kind (R37), or none for null. */
    suspend fun setKind(tagId: String, kindId: String?) {
        writes.edit(TAG, tagId, KIND, {
            if (kindId != null) require(kinds.kinds(listOf(kindId)).isNotEmpty()) { "no kind $kindId" }
        }) { mapOf("kind" to kindId) }
    }

    /**
     * Puts [tagId] on every item in [itemIds] at once (R05). An item that has it already is left alone, except
     * that a suggestion of it is accepted: the person tagged it. Returns the items that did not have it, the ones
     * with a suggestion included, for an Undo.
     */
    suspend fun tag(itemIds: List<String>, tagId: String): List<String> {
        var got = emptyList<String>()
        val fresh = mutableListOf<String>() // item ids with no link yet
        val accepted = mutableListOf<String>() // link ids of suggestions the person has now made their own
        writes.write({
            requireNotNull(tags.tag(tagId)) { "no tag $tagId" }
            val ids = itemIds.distinct()
            val found = readChunked(ids) { items.items(it) }.map { it.id }.toSet()
            require(found.size == ids.size) { "no item ${ids.first { it !in found }}" }
            val have = links.linksOfTag(tagId).associateBy { it.itemId }
            ids.filter { it !in have }.forEach { fresh += it }
            ids.mapNotNull { have[it] }.filter { it.suggested }.forEach { accepted += it.id }
            got = ids.filter { have[it]?.suggested != false }
            mapOf(ITEM_TAG to fresh.map { linkId(it, tagId) } + accepted)
        }) { store, _ ->
            val s = writes.clock.tick()
            for (item in fresh) {
                // The pair may have been untagged before: its purge ends with the new link.
                writes.createDerived(store, linkRow(s, item, tagId))
            }
            for (id in accepted) store.put(requireNotNull(store.row(id)).edit(SUGGESTED, s, mapOf("suggested" to false)))
        }
        return got
    }

    /**
     * Puts [tagId] on the items in [add] and takes it off those in [remove], in one write: a tag page's picks, saved
     * together, so nothing is half done. On [add] it acts as [tag] (a suggestion is accepted), on [remove] as [untag].
     */
    suspend fun retag(tagId: String, add: List<String>, remove: List<String>) {
        val fresh = mutableListOf<String>()
        val accepted = mutableListOf<String>()
        val doomed = mutableListOf<String>()
        writes.write({
            requireNotNull(tags.tag(tagId)) { "no tag $tagId" }
            val ids = add.distinct()
            val found = readChunked(ids) { items.items(it) }.map { it.id }.toSet()
            require(found.size == ids.size) { "no item ${ids.first { it !in found }}" }
            val have = links.linksOfTag(tagId)
            val byItem = have.associateBy { it.itemId }
            ids.filter { it !in byItem }.forEach { fresh += it }
            ids.mapNotNull { byItem[it] }.filter { it.suggested }.forEach { accepted += it.id }
            val off = remove.toSet() - ids.toSet()
            doomed += have.filter { it.itemId in off }.map { it.id }
            mapOf(ITEM_TAG to fresh.map { linkId(it, tagId) } + accepted + doomed)
        }) { store, _ ->
            val s = writes.clock.tick()
            for (item in fresh) writes.createDerived(store, linkRow(s, item, tagId))
            for (id in accepted) store.put(requireNotNull(store.row(id)).edit(SUGGESTED, s, mapOf("suggested" to false)))
            doomed.forEach { writes.merger.purge(store, it) }
        }
    }

    /** Takes [tagId] off every item in [itemIds] at once; the links are purged. */
    suspend fun untag(itemIds: List<String>, tagId: String) {
        val doomed = mutableListOf<String>()
        writes.write({
            val ids = itemIds.toSet()
            doomed += links.linksOfTag(tagId).filter { it.itemId in ids }.map { it.id }
            mapOf(ITEM_TAG to doomed.toList())
        }) { store, _ -> doomed.forEach { writes.merger.purge(store, it) } }
    }

    /**
     * Offers a tag named [name] for [itemId] (R39): the tag is made if no tag has that name, and this item's link
     * to it is marked suggested until the person accepts it. An item that carries the tag already is left as it is.
     */
    suspend fun suggestTag(itemId: String, name: String): String {
        val trimmed = name.trim()
        require(trimmed.isNotEmpty()) { "a tag needs a name" }
        var tagId = ""
        var newTag = false
        var newLink = false
        writes.write({
            requireNotNull(items.item(itemId)) { "no item $itemId" }
            val known = tags.named(trimmed).firstOrNull()
            newTag = known == null
            tagId = known?.id ?: Ids.new()
            newLink = known == null || links.linksOfItem(itemId).none { it.tagId == tagId }
            mapOf(TAG to if (newTag) listOf(tagId) else emptyList(), ITEM_TAG to if (newLink) listOf(linkId(itemId, tagId)) else emptyList())
        }) { store, _ ->
            val s = writes.clock.tick()
            if (newTag) writes.merger.created(store, tagRow(tagId, s, trimmed))
            if (newLink) {
                writes.createDerived(store, linkRow(s, itemId, tagId, suggested = true))
            }
        }
        return tagId
    }

    /** The person keeps the suggestion for [itemId]: its link stops being a suggestion, here only (R39). */
    suspend fun acceptSuggestion(itemId: String, tagId: String) {
        writes.edit(ITEM_TAG, linkId(itemId, tagId), SUGGESTED, {
            require(links.linksOfItem(itemId).any { it.tagId == tagId }) { "item $itemId does not carry tag $tagId" }
        }) { mapOf("suggested" to false) }
    }

    /** Whether [tagId] is on [itemId] only as a suggestion. */
    suspend fun isSuggested(itemId: String, tagId: String): Boolean =
        links.linksOfItem(itemId).firstOrNull { it.tagId == tagId }?.suggested ?: false

    /**
     * Deletes the tag and its links (R152). Its sub-tags move to its parent, or become top-level; its items
     * keep their other tags. A module's tag is deleted the same way: its preset field values are not touched
     * here (they arrive with the modules and stay, hidden).
     *
     * A sub-tag that would sit next to a sibling of its name at its new level (other sub-tags moving up with it
     * included) is renamed in the same write, "red (fabric)", or "red (fabric) 2" when that is taken too (tags.md
     * decision 4); [deletePreview] reads the same renames before the person is asked.
     *
     * Given the preview the person was asked with ([expected]), the delete goes ahead only when it still moves the same
     * sub-tags to the same parent under the same names: else it changes nothing and throws [DeletePreviewChanged] with
     * the preview as it is now (a sync came in between; "the delete question says so before it acts"). The item count
     * is not compared, but a tag that was on nothing ([TagDeletePreview.empty]) must still be: its question asked for no
     * word (R152).
     */
    suspend fun deleteTag(tagId: String, expected: TagDeletePreview? = null) {
        val childIds = mutableListOf<String>()
        val linkIds = mutableListOf<String>()
        val placeLinkIds = mutableListOf<String>()
        val attachIds = mutableListOf<String>()
        val renames = mutableMapOf<String, SubTagRename>()
        writes.write({
            val all = tags.allTags()
            val tag = requireNotNull(all.firstOrNull { it.id == tagId }) { "no tag $tagId" }
            if (expected != null) {
                val now = previewOf(all, tag)
                if (!now.movesAs(expected) || expected.empty && !now.empty) throw DeletePreviewChanged(now)
            }
            attachIds += fieldAttaches.attachesToTags(listOf(tagId)).map { it.id }
            childIds += tags.childrenOf(tagId).map { it.id }
            renames += subTagRenames(all, tag)
            linkIds += links.linksOfTag(tagId).map { it.id }
            placeLinkIds += placeLinks.linksOfTag(tagId).map { it.id }
            mapOf(
                TAG to listOf(tagId) + childIds, ITEM_TAG to linkIds.toList(), PLACE_TAG to placeLinkIds.toList(),
                FIELD_ATTACH to attachIds.toList(),
            )
        }) { store, _ ->
            attachIds.forEach { writes.merger.purge(store, it) }
            placeLinkIds.forEach { writes.merger.purge(store, it) }
            val up = requireNotNull(store.row(tagId)).groups.getValue(PARENT).values["parentId"] as String?
            val s = writes.clock.tick()
            for (child in childIds) {
                var row = requireNotNull(store.row(child)).edit(PARENT, s, mapOf("parentId" to up))
                renames[child]?.let { row = row.edit(NAME, s, mapOf("name" to it.newName)) }
                store.put(row)
            }
            linkIds.forEach { writes.merger.purge(store, it) }
            writes.merger.purge(store, tagId)
        }
    }

    /**
     * What [deleteTag] of [tagId] would do, read before asking (tags.md decisions 4 and 5, R152): where its sub-tags
     * go (its parent, or the top level for none), each sub-tag by name with the new name a clash gives it, how many
     * items (outside the trash) and places carry the tag itself (accepted; a sub-tag's items keep theirs), and the
     * fields they had through it, those of the tags above it included (R46). Writes nothing.
     */
    suspend fun deletePreview(tagId: String): TagDeletePreview {
        val all = tags.allTags()
        return previewOf(all, requireNotNull(all.firstOrNull { it.id == tagId }) { "no tag $tagId" })
    }

    /** [deletePreview] of [tag] over [all], the tags as read now (also inside [deleteTag]'s transaction). */
    private suspend fun previewOf(all: List<TagEntity>, tag: TagEntity): TagDeletePreview {
        val tagId = tag.id
        val byId = all.associateBy { it.id }
        val renames = subTagRenames(all, tag)
        val parent = tag.parentId?.let(byId::get)?.takeIf { it.id != tagId }
        val children = all.filter { it.parentId == tagId && it.id != tagId }.sortedWith(byName { it.name to it.id })
        val read = (listOf(tag) + listOfNotNull(parent) + children).toTags().associateBy { it.id }
        val tagged = links.linksOfTag(tagId).filter { !it.suggested }.map { it.itemId }.distinct()
        val itemCount = tagged.size - readChunked(tagged) { items.trashedAmong(it) }.size
        val placeCount = placeLinks.linksOfTag(tagId).map { it.placeId }.distinct().size
        // With nothing carrying the tag itself, the fields of the tags above stay: its sub-tags move up under them.
        val giving = linkedSetOf(tagId)
        if (itemCount + placeCount > 0) {
            var above = tag.parentId?.let(byId::get)
            while (above != null && giving.add(above.id)) above = above.parentId?.let(byId::get)
        }
        val fieldIds = fieldAttaches.attachesToTags(giving.toList()).map { it.defId }.distinct()
        return TagDeletePreview(
            tag = read.getValue(tagId),
            parent = parent?.let { read.getValue(it.id) },
            moving = children.map { c ->
                val r = renames[c.id]
                MovingSubTag(read.getValue(c.id), r?.newName, r?.clash, r?.alongside ?: false)
            },
            items = itemCount,
            places = placeCount,
            fields = fieldDefs.defs(fieldIds).filter { !it.hidden }.sortedWith(byName { it.name to it.id }).map { it.toFieldDef() },
            onFields = fieldAttaches.attachesToTags(listOf(tagId)).isNotEmpty(),
        )
    }

    /**
     * The sub-tags of [tag] that its delete renames, by id: those that would meet a sibling of their name where they
     * move to, its parent's other children or, at the top level, the other top-level tags. Sub-tags that meet no one
     * keep their names first; the others, by name, take "name (tag)", then "name (tag) 2", "… 3", the first name that
     * no one there has. A clash with a tag already there is named first; one with another sub-tag moving up is marked
     * [SubTagRename.alongside]. [all] is every tag; pure, so the preview and the delete agree.
     */
    private fun subTagRenames(all: List<TagEntity>, tag: TagEntity): Map<String, SubTagRename> {
        val children = all.filter { it.parentId == tag.id && it.id != tag.id }.sortedWith(byName { it.name to it.id })
        val childIds = children.map { it.id }.toSet()
        val there = all.filter { it.parentId == tag.parentId && it.id != tag.id && it.id !in childIds }.map { it.name }
        val taken = there.toMutableList()
        val clashing = mutableListOf<Pair<TagEntity, String>>()
        for (c in children) {
            val clash = taken.firstOrNull { sameItemName(it, c.name) }
            if (clash == null) taken += c.name else clashing += c to clash
        }
        val renames = linkedMapOf<String, SubTagRename>()
        for ((c, clash) in clashing) {
            val base = "${c.name} (${tag.name})"
            var name = base
            var n = 2
            while (taken.any { sameItemName(it, name) }) name = "$base ${n++}"
            taken += name
            renames[c.id] = SubTagRename(name, clash, alongside = there.none { sameItemName(it, c.name) })
        }
        return renames
    }

    private class SubTagRename(val newName: String, val clash: String, val alongside: Boolean)

    suspend fun getTag(tagId: String): Tag? = tags.tag(tagId)?.let { listOf(it).toTags().single() }

    suspend fun tags(): List<Tag> = tags.allTags().toTags()

    suspend fun childrenOf(tagId: String): List<Tag> = tags.childrenOf(tagId).toTags()

    /** The tags on an item, by name. */
    suspend fun tagsOf(itemId: String): List<Tag> {
        val ids = links.linksOfItem(itemId).map { it.tagId }
        return readChunked(ids) { tags.tags(it) }.toTags().sortedWith(byName { it.name to it.id })
    }

    /**
     * The accepted tags on each of [itemIds] (a suggestion does not count), by name; every asked id is a key, with no
     * tags for an item that has none or is not here. Reads links and tags in a fixed number of queries, so a list of
     * results takes one read, not one per row. A tag's [Tag.parentId] gives its place in the tree ([tags] reads it all).
     */
    suspend fun tagsOfItems(itemIds: List<String>): Map<String, List<Tag>> {
        val ids = itemIds.distinct()
        val accepted = readChunked(ids) { links.acceptedPairsOfItems(it) }
        val byId = readChunked(accepted.map { it.tagId }.distinct()) { tags.tags(it) }.toTags().associateBy { it.id }
        val byItem = accepted.groupBy({ it.itemId }, { it.tagId })
        return ids.associateWith { id ->
            byItem[id].orEmpty().mapNotNull { byId[it] }.sortedWith(byName { it.name to it.id })
        }
    }

    /** The items carrying a tag. */
    suspend fun itemsWith(tagId: String): List<Item> {
        val ids = links.linksOfTag(tagId).map { it.itemId }
        return readChunked(ids) { items.items(it) }.live().toItems().sortedBy { it.id }
    }

    // ---- search and tag edits ----

    /**
     * The items [query] matches (R81; stage 3, `docs/design/search.md` S4), by name. Each word of the text must match
     * the item's name, a tag it carries or one above it, or a place on its place path (an away item's home), case and
     * accents ignored ([foldForSearch]). A suggested tag does not count, for the text or for a filter. Reads items,
     * tags, places and links in a fixed number of queries; a caller that has just read every tag or every place gives
     * them ([knownTags], [knownPlaces]), and they are not read again.
     */
    suspend fun search(query: SearchQuery, knownTags: List<Tag>? = null, knownPlaces: List<Place>? = null): List<Item> {
        val words = searchWords(query.text)
        val allTags = knownTags ?: tags()
        val tagChildren = allTags.filter { it.parentId != null }.groupBy({ it.parentId!! }, { it.id })
        val foldedTags = allTags.map { it.id to foldForSearch(it.name) }
        val tagHits = words.associateWith { w ->
            foldedTags.filter { w in it.second }.flatMapTo(mutableSetOf()) { subTree(it.first, tagChildren) }
        }
        val allPlaces = if (words.isEmpty()) emptyList() else knownPlaces ?: places()
        val placeChildren = allPlaces.filter { it.parentId != null }.groupBy({ it.parentId!! }, { it.id })
        val placeHits = words.associateWith { w ->
            allPlaces.filter { w in foldForSearch(it.name) }.flatMapTo(mutableSetOf()) { subTree(it.id, placeChildren) }
        }
        val byFilter = query.tagIds.associateWith { subTree(it, tagChildren) }
        val wanted = (tagHits.values.flatten() + byFilter.values.flatten()).distinct()
        val tagsOfItem = readChunked(wanted) { links.linksOfTags(it) }.filter { !it.suggested }
            .groupBy({ it.itemId }, { it.tagId }).mapValues { it.value.toSet() }
        return items.allItems().live().toItems().filter { item ->
            val carried = tagsOfItem[item.id].orEmpty()
            val name = if (words.isEmpty()) "" else foldForSearch(item.name)
            words.all { w ->
                w in name || carried.any { it in tagHits.getValue(w) } || item.placeId in placeHits.getValue(w)
            } &&
                byFilter.values.all { tree -> carried.any { it in tree } } &&
                (!query.unplacedOnly || (item.placeId == null && !item.away))
        }.sortedByName({ it.name }, { it.id })
    }

    /**
     * Those of [itemIds] whose name another item also has, compared as [search] compares names: case ignored, accented
     * letters included, outer spaces ignored ("pins " matches "Pins"). An id that is no item is left out. One read;
     * a caller that has read [items] already uses the pure [com.hazia.chatelaine.data.withSharedName] instead.
     */
    suspend fun withSharedName(itemIds: Collection<String>): Set<String> =
        if (itemIds.isEmpty()) emptySet() else withSharedName(items(), itemIds)

    /**
     * Tags whose name contains [text], case and accents ignored as [search] ignores them ([foldForSearch]); those
     * starting with it first, then by name. Nothing for blank [text]. [knownTags] as [search] takes them.
     */
    suspend fun matchingTags(text: String, limit: Int = 8, knownTags: List<Tag>? = null): List<Tag> {
        val needle = foldForSearch(text.trim())
        if (needle.isEmpty()) return emptyList()
        return (knownTags ?: tags()).filter { needle in foldForSearch(it.name) }
            .sortedWith(compareBy<Tag> { !foldForSearch(it.name).startsWith(needle) }.then(byName { it.name to it.id }))
            .take(limit)
    }

    /** [tagId] and every tag below it. */
    suspend fun subTagIds(tagId: String): Set<String> =
        subTree(tagId, tags.allTags().filter { it.parentId != null }.groupBy({ it.parentId!! }, { it.id }))

    private fun subTree(rootId: String, children: Map<String, List<String>>): Set<String> {
        val seen = mutableSetOf<String>()
        val todo = ArrayDeque(listOf(rootId))
        while (todo.isNotEmpty()) {
            val id = todo.removeLast()
            if (seen.add(id)) todo += children[id].orEmpty()
        }
        return seen
    }

    /** The accepted tags on [itemIds], each with how many of those items carry it: most first, then by name. */
    suspend fun tagCounts(itemIds: List<String>): List<TagCount> {
        val trashed = readChunked(itemIds.distinct()) { items.trashedAmong(it) }.toSet()
        val counts = readChunked(itemIds.distinct().filter { it !in trashed }) { links.linksOfItems(it) }.filter { !it.suggested }
            .groupingBy { it.tagId }.eachCount()
        return readChunked(counts.keys.toList()) { tags.tags(it) }.toTags()
            .map { TagCount(it, counts.getValue(it.id)) }
            .sortedWith(compareBy<TagCount> { -it.items }.then(byName { it.tag.name to it.tag.id }))
    }

    /**
     * For each tag that any item carries, how many items carry the tag itself (accepted; a suggestion does not count,
     * nor a sub-tag's items): counted in one query, without reading the items or their links.
     */
    suspend fun tagItemCounts(): Map<String, Int> = links.ownItemCounts().associate { it.tagId to it.items }

    /**
     * For each of [tagIds], how many items carry it or one of its sub-tags at any depth (accepted), each item once, as
     * Search's filter by that tag would show them; a tag with none (or no such tag) is left out. Counted in the
     * database, a fixed number of queries.
     */
    suspend fun subTreeItemCounts(tagIds: Collection<String>): Map<String, Int> =
        readChunked(tagIds.distinct()) { links.subTreeItemCounts(it) }.associate { it.tagId to it.items }

    /**
     * Gives the tag a new name (R151): one edit of its name, so its parent, kind, links and module stay. A name a
     * sibling has is refused, as for [addTag].
     */
    suspend fun renameTag(tagId: String, name: String) {
        val trimmed = name.trim()
        require(trimmed.isNotEmpty()) { "a tag needs a name" }
        writes.edit(TAG, tagId, NAME, {
            val tag = requireNotNull(tags.tag(tagId)) { "no tag $tagId" }
            require(tags.allTags().none { it.id != tagId && it.parentId == tag.parentId && sameItemName(it.name, trimmed) }) {
                "a sibling named “$trimmed” exists"
            }
        }) { mapOf("name" to trimmed) }
    }

    // ---- tag kinds ----

    /**
     * A new kind after the others (R47). Its name is trimmed, and refused ([IllegalArgumentException]) when blank or when
     * another kind has it, as [sameItemName] compares names (tags.md decision 9).
     */
    suspend fun addKind(name: String): String {
        val trimmed = name.trim()
        require(trimmed.isNotEmpty()) { "a kind needs a name" }
        val id = Ids.new()
        var position = 0L
        writes.write({
            val all = kinds.allKinds()
            require(all.none { sameItemName(it.name, trimmed) }) { "a kind named “$trimmed” exists" }
            position = (all.maxOfOrNull { it.position } ?: -1L) + 1
            mapOf(TAG_KIND to listOf(id))
        }) { store, _ ->
            val s = writes.clock.tick()
            writes.merger.created(store, Row(TAG_KIND, id, mapOf(
                NAME to Group(s, mapOf("name" to trimmed)),
                ORDER to Group(s, mapOf("position" to position)),
            )))
        }
        return id
    }

    /** Gives the kind a new name, trimmed; refused when blank or another kind's, as for [addKind]. */
    suspend fun renameKind(kindId: String, name: String) {
        val trimmed = name.trim()
        require(trimmed.isNotEmpty()) { "a kind needs a name" }
        writes.edit(TAG_KIND, kindId, NAME, {
            val all = kinds.allKinds()
            require(all.any { it.id == kindId }) { "no kind $kindId" }
            require(all.none { it.id != kindId && sameItemName(it.name, trimmed) }) { "a kind named “$trimmed” exists" }
        }) { mapOf("name" to trimmed) }
    }

    /** How many tags have the kind [kindId], for the question before removing it (tags.md decision 6). */
    suspend fun kindTagCount(kindId: String): Int = tags.tagsOfKind(kindId).size

    /**
     * Removes the kind; its tags keep no kind (R47). Given the count the person saw in the question ([expectedTags],
     * tags.md decision 6), it is removed only while that many tags have it: else nothing changes
     * and [KindTagCountChanged] says how many have it now.
     */
    suspend fun deleteKind(kindId: String, expectedTags: Int? = null) {
        val tagIds = mutableListOf<String>()
        writes.write({
            require(kinds.kinds(listOf(kindId)).isNotEmpty()) { "no kind $kindId" }
            tagIds += tags.tagsOfKind(kindId).map { it.id }
            if (expectedTags != null && tagIds.size != expectedTags) throw KindTagCountChanged(tagIds.size)
            mapOf(TAG_KIND to listOf(kindId), TAG to tagIds.toList())
        }) { store, _ ->
            val s = writes.clock.tick()
            for (id in tagIds) store.put(requireNotNull(store.row(id)).edit(KIND, s, mapOf("kind" to null)))
            writes.merger.purge(store, kindId)
        }
    }

    /** The kinds in order. */
    suspend fun kinds(): List<TagKind> = kinds.allKinds().map { it.toKind() }

    // ---- places ----

    /** A new place under [parentId], or at the top (R32); a site is a top-level place of its own. A place is never an item (R111). */
    suspend fun addPlace(name: String, parentId: String? = null, isSite: Boolean = false): String {
        val trimmed = name.trim()
        require(trimmed.isNotEmpty()) { "a place needs a name" }
        require(!isSite || parentId == null) { "a site is at the top of a place tree" }
        val id = Ids.new()
        writes.write({
            if (parentId != null) requireNotNull(places.place(parentId)) { "no place $parentId" }
            mapOf(PLACE_TABLE to listOf(id))
        }) { store, _ -> writes.merger.created(store, placeRow(id, writes.clock.tick(), trimmed, parentId, isSite)) }
        return id
    }

    /** Moves [placeId] under [parentId], or to the top for null; never into itself or one of its places (R32). */
    suspend fun movePlace(placeId: String, parentId: String?) = movePlaces(listOf(placeId), parentId)

    /**
     * Moves every place in [placeIds] under [parentId], or to the top for null, in one write. A site stays at the top;
     * a move that would put one of them inside its own tree is refused with [PlaceCycle], and then none moves.
     */
    suspend fun movePlaces(placeIds: List<String>, parentId: String?) {
        val ids = placeIds.distinct()
        val moving = mutableListOf<String>()
        writes.write({
            val found = readChunked(ids) { places.places(it) }
            require(found.size == ids.size) { "no place ${ids.first { id -> found.none { it.id == id } }}" }
            require(parentId == null || found.none { it.isSite }) { "a site is at the top of a place tree" }
            if (parentId != null) {
                requireNotNull(places.place(parentId)) { "no place $parentId" }
                // The new parent and every place above it: none may be one that moves. A cycle two devices made
                // stops the walk at a place it has seen.
                val seen = mutableSetOf<String>()
                var up: String? = parentId
                while (up != null && seen.add(up)) {
                    if (up in ids) throw PlaceCycle(up)
                    up = places.place(up)?.parentId
                }
            }
            moving += found.filter { it.parentId != parentId }.map { it.id }
            mapOf(PLACE_TABLE to moving.toList())
        }) { store, _ ->
            if (moving.isEmpty()) return@write
            val s = writes.clock.tick()
            for (id in moving) store.put(requireNotNull(store.row(id)).edit(PARENT, s, mapOf("parentId" to parentId)))
        }
    }

    /**
     * The places items were last put in on this device, newest first, each once, at most [limit]: read from the items'
     * own place stamps (item.md P15). A place that is gone is left out.
     */
    suspend fun recentPlaces(limit: Int): List<Place> = places.recentlyUsed(writes.clock.device, limit).toPlaces()

    /** The sites (decision 5), by name. */
    suspend fun sites(): List<Place> =
        places.allPlaces().filter { it.isSite }.toPlaces().sortedWith(byName { it.name to it.id })

    /** The places at the top of the tree that are not sites (decision 5), by name. A parent that is gone reads as none. */
    suspend fun topLevelPlaces(): List<Place> {
        val all = places.allPlaces()
        val ids = all.map { it.id }.toSet()
        return all.filter { !it.isSite && (it.parentId == null || it.parentId !in ids) }
            .toPlaces().sortedWith(byName { it.name to it.id })
    }

    /** The places directly inside [placeId], by name. */
    suspend fun childrenOfPlace(placeId: String): List<Place> {
        requireNotNull(places.place(placeId)) { "no place $placeId" }
        return places.childrenOf(placeId).toPlaces().sortedWith(byName { it.name to it.id })
    }

    /**
     * For each of [placeIds], what it holds at any depth (R32): the items in it or in a place under it, not those in
     * the trash, and the places under it. One read of the tree; a cycle two devices made is walked once.
     */
    suspend fun placeCounts(placeIds: List<String>): Map<String, PlaceCount> {
        val children = places.allPlaces().filter { it.parentId != null }.groupBy({ it.parentId!! }, { it.id })
        val own = places.ownItemCounts().associate { it.placeId to it.items }
        return placeIds.distinct().associateWith { root ->
            val seen = mutableSetOf(root)
            val toVisit = ArrayDeque(children[root].orEmpty())
            var items = own[root] ?: 0
            while (toVisit.isNotEmpty()) {
                val at = toVisit.removeFirst()
                if (!seen.add(at)) continue
                items += own[at] ?: 0
                toVisit.addAll(children[at].orEmpty())
            }
            PlaceCount(items, seen.size - 1)
        }
    }

    /** Puts [itemId] in [placeId], or takes it out of any place for null (R30, R111). */
    suspend fun placeItem(itemId: String, placeId: String?) = moveItems(listOf(itemId), placeId)

    /**
     * Puts every item in [itemIds] in [placeId] at once, or takes them out of their places for null. No "photo
     * outdated" flag changes: the person is asked about the photos of the places left and entered (R31, [setPhotoOutdated]).
     *
     * Placing an item that is in use / away puts it back (R30), in its own place or another: it is placed again.
     */
    suspend fun moveItems(itemIds: List<String>, placeId: String?) {
        val ids = itemIds.distinct()
        val moving = mutableListOf<String>()
        val back = mutableSetOf<String>() // the items that were away and are placed again
        writes.write({
            if (placeId != null) requireNotNull(places.place(placeId)) { "no place $placeId" }
            val found = readChunked(ids) { items.items(it) }
            require(found.size == ids.size) { "no item ${ids.first { id -> found.none { it.id == id } }}" }
            moving += found.filter { it.placeId != placeId }.map { it.id }
            if (placeId != null) back += found.filter { it.away }.map { it.id }
            mapOf(ITEM to (moving + back).distinct())
        }) { store, targets ->
            val s = writes.clock.tick()
            for (id in targets.getValue(ITEM)) {
                var row = requireNotNull(store.row(id))
                if (id in moving) row = row.edit(PLACE, s, mapOf("placeId" to placeId))
                if (id in back) row = row.edit(AWAY, s, mapOf("away" to false))
                store.put(row)
            }
        }
    }

    /**
     * Takes a [moveItems] back, in one write: each item of [from] still here goes to the place it was in, and is in use /
     * away again when it was (R30). One whose old place was deleted meanwhile stays where it is.
     */
    suspend fun moveBack(from: Map<String, ItemSpot>) {
        val spots = HashMap<String, ItemSpot>()
        writes.write({
            val here = readChunked(from.keys.toList()) { items.items(it) }.live()
            val standing = from.values.mapNotNull { it.placeId }.distinct().filterTo(HashSet()) { places.place(it) != null }
            for (item in here) {
                val spot = from.getValue(item.id)
                if (spot.placeId == null || spot.placeId in standing) spots[item.id] = spot
            }
            mapOf(ITEM to here.filter { spots[it.id]?.let { s -> s.placeId != it.placeId || s.away != it.away } == true }.map { it.id })
        }) { store, targets ->
            val s = writes.clock.tick()
            for (id in targets.getValue(ITEM)) {
                val spot = spots.getValue(id)
                var row = requireNotNull(store.row(id))
                if (row.groups.getValue(PLACE).values["placeId"] != spot.placeId) row = row.edit(PLACE, s, mapOf("placeId" to spot.placeId))
                if (row.groups.getValue(AWAY).values["away"] != spot.away) row = row.edit(AWAY, s, mapOf("away" to spot.away))
                store.put(row)
            }
        }
    }

    /** The ones among [ids], items or places, that have a photo: what the photo-outdated question asks about (R31). */
    suspend fun photographed(ids: Collection<String>): Set<String> {
        val list = ids.distinct()
        return (readChunked(list) { photos.itemIdsWithPhotos(it) } + readChunked(list) { photos.placeIdsWithPhotos(it) }).toSet()
    }

    /**
     * The person's answer to the photo-outdated question (R31): [outdated] raises the flag of the item or place
     * [ownerId], false lowers it; a new photo lowers it too. One with no photo has nothing to be out of date: refused.
     */
    suspend fun setPhotoOutdated(ownerId: String, outdated: Boolean) {
        writes.write({
            val table = when {
                items.item(ownerId) != null -> ITEM
                places.place(ownerId) != null -> PLACE_TABLE
                else -> throw IllegalArgumentException("no item or place $ownerId")
            }
            require(photographed(listOf(ownerId)).isNotEmpty()) { "$ownerId has no photo" }
            mapOf(table to listOf(ownerId))
        }) { store, _ ->
            val row = requireNotNull(store.row(ownerId)) { "no row $ownerId" }
            if (row.groups.getValue(PHOTO_OUTDATED).values["outdated"] != outdated) {
                store.put(row.edit(PHOTO_OUTDATED, writes.clock.tick(), mapOf("outdated" to outdated)))
            }
        }
    }

    /** What [placeId] holds directly: its items (not those in the trash) and its places (R32, R111). */
    suspend fun contents(placeId: String): PlaceContents {
        requireNotNull(places.place(placeId)) { "no place $placeId" }
        return PlaceContents(places.itemsIn(placeId).live().toItems(), places.childrenOf(placeId).toPlaces())
    }

    /** As [path], among [all] the places, by id. */
    private fun pathOf(placeId: String, all: Map<String, Place>): List<String> {
        val names = ArrayDeque<String>()
        val seen = mutableSetOf<String>()
        var at = all[placeId]
        while (at != null && seen.add(at.id)) {
            names.addFirst(at.name)
            at = at.parentId?.let(all::get)
        }
        return names.toList()
    }

    /** The names from the top of the tree down to [placeId] (R32). The walk stops at a place it has met, so a cycle cannot loop it. */
    suspend fun path(placeId: String): List<String> {
        val names = ArrayDeque<String>()
        val seen = mutableSetOf<String>()
        var at: PlaceEntity? = requireNotNull(places.place(placeId)) { "no place $placeId" }
        while (at != null && seen.add(at.id)) {
            names.addFirst(at.name)
            at = at.parentId?.let { places.place(it) }
        }
        return names.toList()
    }

    /**
     * Deletes the place, its tag links, its photos with their regions, and its fields' values and attachments (R152).
     * Its items and places move to its parent (a site in it goes to the top); tags that had it as home lose the home;
     * for a site, or a place with no parent, the items become unplaced (one taken out too: it has no place to be back
     * in) and the places lose their parent. This is one write, however many items it holds. No "photo outdated" flag
     * changes: the person is asked (R31).
     *
     * Given what the person was asked about ([expected]), the delete goes ahead only when it still moves as many items
     * and places to the same parent, and one asked about as empty still is; otherwise [PlaceDeleteChanged] and nothing
     * changes (a sync came in between). An item in the trash moves with the others, but the person is not told of it: it
     * is not counted.
     */
    suspend fun deletePlace(placeId: String, expected: PlaceDeleteShape? = null) {
        val childIds = mutableListOf<String>()
        val itemIds = mutableListOf<String>()
        val linkIds = mutableListOf<String>()
        val siteIds = mutableSetOf<String>()
        val homeTagIds = mutableListOf<String>()
        val photoIds = mutableListOf<String>()
        val regionIds = mutableListOf<String>()
        val valueIds = mutableListOf<String>()
        val attachIds = mutableListOf<String>()
        val awayIds = mutableSetOf<String>()
        var up: String? = null
        writes.write({
            val now = shapeOf(requireNotNull(places.place(placeId)) { "no place $placeId" })
            if (expected != null && (now.copy(empty = expected.empty) != expected || expected.empty && !now.empty)) {
                throw PlaceDeleteChanged(now)
            }
            up = now.parentId
            places.childrenOf(placeId).forEach { childIds += it.id; if (it.isSite) siteIds += it.id }
            homeTagIds += tags.tagsWithHome(placeId).map { it.id }
            val inside = places.itemsIn(placeId)
            itemIds += inside.map { it.id }
            awayIds += inside.filter { it.away }.map { it.id }
            linkIds += placeLinks.linksOfPlace(placeId).map { it.id }
            photoIds += photos.photosOfPlace(placeId).map { it.id }
            valueIds += fieldValues.valuesOfOwner(placeId).map { it.id }
            attachIds += fieldAttaches.attachesToPlace(placeId).map { it.id }
            photoIds.forEach { p -> regionIds += regions.regionsOfPhoto(p).map { it.id } }
            mapOf(
                PLACE_TABLE to (listOf(placeId) + childIds).distinct(),
                ITEM to itemIds.toList(),
                TAG to homeTagIds.toList(),
                PLACE_TAG to linkIds.toList(),
                PHOTO to photoIds.toList(),
                PHOTO_REGION to regionIds.toList(),
                FIELD_VALUE to valueIds.toList(),
                FIELD_ATTACH to attachIds.toList(),
            )
        }) { store, _ ->
            val s = writes.clock.tick()
            valueIds.forEach { writes.merger.purge(store, it) }
            attachIds.forEach { writes.merger.purge(store, it) }
            val parent = up
            regionIds.forEach { writes.merger.purge(store, it) }
            photoIds.forEach { writes.merger.purge(store, it) }
            for (id in itemIds) {
                var row = requireNotNull(store.row(id)).edit(PLACE, s, mapOf("placeId" to parent))
                if (parent == null && id in awayIds) row = row.edit(AWAY, s, mapOf("away" to false))
                store.put(row)
            }
            for (id in childIds) {
                store.put(requireNotNull(store.row(id)).edit(PARENT, s, mapOf("parentId" to parent.takeIf { it != id && id !in siteIds })))
            }
            for (id in homeTagIds) store.put(requireNotNull(store.row(id)).edit(HOME, s, mapOf("homePlaceId" to null)))
            linkIds.forEach { writes.merger.purge(store, it) }
            writes.merger.purge(store, placeId)
        }
    }

    /** What [deletePlace] of [placeId] would do, read before asking (place.md decisions 8 and 9, R152). Writes nothing. */
    suspend fun placeDeleteShape(placeId: String): PlaceDeleteShape =
        shapeOf(requireNotNull(places.place(placeId)) { "no place $placeId" })

    private suspend fun shapeOf(place: PlaceEntity): PlaceDeleteShape {
        val id = place.id
        val itemCount = places.itemsIn(id).live().size
        val placeCount = places.childrenOf(id).size
        return PlaceDeleteShape(
            itemCount,
            placeCount,
            parentId = place.parentId?.takeIf { !place.isSite && it != id && places.place(it) != null },
            empty = itemCount + placeCount == 0 && place.notes.isBlank() && photos.photosOfPlace(id).isEmpty() &&
                placeLinks.linksOfPlace(id).isEmpty() && db.holding(fieldValues.valuesOfOwner(id), writes.clock.now()).isEmpty(),
        )
    }

    suspend fun getPlace(placeId: String): Place? = places.place(placeId)?.let { listOf(it).toPlaces().single() }

    suspend fun places(): List<Place> = places.allPlaces().toPlaces()

    /** Gives the place the name [name], trimmed; [seen] as for [rename]. */
    suspend fun renamePlace(placeId: String, name: String, seen: String? = null) {
        val trimmed = name.trim()
        require(trimmed.isNotEmpty()) { "a place needs a name" }
        editPlace(placeId, NAME, mapOf("name" to trimmed), seen?.let { mapOf("name" to it) })
    }

    /** The place's notes; [seen] as for [rename]. */
    suspend fun setPlaceNotes(placeId: String, notes: String, seen: String? = null) =
        editPlace(placeId, NOTES, mapOf("notes" to notes), seen?.let { mapOf("notes" to it) })

    /** Makes a top-level place a site, or a site a top-level place (place.md decision 3); what it holds stays as it is. */
    suspend fun setPlaceSite(placeId: String, isSite: Boolean) =
        editPlace(placeId, SITE, mapOf("isSite" to isSite), null) {
            require(!isSite || it.parentId == null || places.place(it.parentId) == null) { "a site is at the top of a place tree" }
        }

    private suspend fun editPlace(
        placeId: String, group: String, changes: Map<String, Any?>, seen: Map<String, Any?>?, check: suspend (PlaceEntity) -> Unit = {},
    ) {
        writes.write({
            check(requireNotNull(places.place(placeId)) { "no place $placeId" })
            mapOf(PLACE_TABLE to listOf(placeId))
        }) { store, _ ->
            val row = requireNotNull(store.row(placeId)) { "no $PLACE_TABLE row $placeId" }
            val before = row.groups.getValue(group)
            if (before.values == before.values + changes) return@write
            if (seen != null && before.values != before.values + seen) store.lost(row, group, before)
            store.put(row.edit(group, writes.clock.tick(), changes))
        }
    }

    /** Takes [tagId] off [placeId]; a place without it is left alone. */
    suspend fun untagPlace(placeId: String, tagId: String) {
        val id = placeLinkId(placeId, tagId)
        var there = false
        writes.write({
            there = placeLinks.links(listOf(id)).isNotEmpty()
            mapOf(PLACE_TAG to if (there) listOf(id) else emptyList())
        }) { store, _ -> if (there) writes.merger.purge(store, id) }
    }

    /** Puts [tagId] on [placeId] (R33, R34); a place that carries it already is left alone. */
    suspend fun tagPlace(placeId: String, tagId: String) {
        val id = placeLinkId(placeId, tagId)
        var fresh = false
        writes.write({
            requireNotNull(places.place(placeId)) { "no place $placeId" }
            requireNotNull(tags.tag(tagId)) { "no tag $tagId" }
            fresh = placeLinks.links(listOf(id)).isEmpty()
            mapOf(PLACE_TAG to if (fresh) listOf(id) else emptyList())
        }) { store, _ ->
            if (fresh) {
                // The pair may have been untagged before: its purge ends with the new link.
                writes.createDerived(store, Row(PLACE_TAG, id, mapOf(
                    LINK to Group(writes.clock.tick(), mapOf("placeId" to placeId, "tagId" to tagId)),
                )))
            }
        }
    }

    /** The tags on a place, by name. */
    suspend fun tagsOfPlace(placeId: String): List<Tag> {
        val ids = placeLinks.linksOfPlace(placeId).map { it.tagId }
        return readChunked(ids) { tags.tags(it) }.toTags().sortedWith(byName { it.name to it.id })
    }

    /**
     * Marks [tagId] kept together or not, with its home place (R36). Only a kept-together tag has a home, and the
     * home is a place. The two are groups of their own, so a peer's change to one never overwrites the other.
     */
    suspend fun setKeptTogether(tagId: String, kept: Boolean, homePlaceId: String?) {
        require(kept || homePlaceId == null) { "only a kept-together tag has a home" }
        var keptChanged = false
        var homeChanged = false
        writes.write({
            val tag = requireNotNull(tags.tag(tagId)) { "no tag $tagId" }
            if (homePlaceId != null) requireNotNull(places.place(homePlaceId)) { "no place $homePlaceId" }
            keptChanged = tag.kept != kept
            homeChanged = tag.homePlaceId != homePlaceId
            mapOf(TAG to if (keptChanged || homeChanged) listOf(tagId) else emptyList())
        }) { store, _ ->
            if (keptChanged || homeChanged) {
                val s = writes.clock.tick()
                var row = requireNotNull(store.row(tagId))
                if (keptChanged) row = row.edit(KEPT_TOGETHER, s, mapOf("kept" to kept))
                if (homeChanged) row = row.edit(HOME, s, mapOf("homePlaceId" to homePlaceId))
                store.put(row)
            }
        }
    }

    /**
     * The ids of the items that carry [tagId] or one of its sub-tags and are not in its home place or inside one of
     * the home's places (R36): items that are unplaced or taken out count as away. Empty when the tag is not kept
     * together or its home is not here. The walks down the place and tag trees carry a seen-set.
     */
    suspend fun awayFromHome(tagId: String): List<String> {
        val tag = requireNotNull(tags.tag(tagId)) { "no tag $tagId" }
        val home = tag.homePlaceId
        if (!tag.kept || home == null || places.place(home) == null) return emptyList()
        val inHome = mutableSetOf<String>()
        val placesToVisit = ArrayDeque(listOf(home))
        while (placesToVisit.isNotEmpty()) {
            val at = placesToVisit.removeFirst()
            if (inHome.add(at)) places.childrenOf(at).forEach { placesToVisit.addLast(it.id) }
        }
        val tagIds = mutableSetOf<String>()
        val tagsToVisit = ArrayDeque(listOf(tagId))
        while (tagsToVisit.isNotEmpty()) {
            val at = tagsToVisit.removeFirst()
            if (tagIds.add(at)) tags.childrenOf(at).forEach { tagsToVisit.addLast(it.id) }
        }
        val itemIds = tagIds.flatMap { t -> links.linksOfTag(t).map { it.itemId } }.distinct()
        return readChunked(itemIds) { items.items(it) }.live()
            .filter { item -> val at = item.placeId; item.away || at == null || at !in inHome }
            .map { it.id }
            .sorted()
    }

    // ---- photos ----

    /**
     * Saves a photo on an item or on a place, exactly one of them (R41), naming its picture by [hash], 64 lower-case
     * hex digits (R56). The owner's "photo outdated" flag is cleared (R31).
     */
    suspend fun addPhoto(ownerItemId: String?, ownerPlaceId: String?, hash: String): String {
        require((ownerItemId == null) != (ownerPlaceId == null)) { "a photo is on an item or on a place, not both and not neither" }
        require(PHOTO_HASH.matches(hash)) { "a photo hash is 64 lower-case hex digits" }
        val id = Ids.new()
        val table = if (ownerItemId != null) ITEM else PLACE_TABLE
        val ownerId = ownerItemId ?: requireNotNull(ownerPlaceId)
        writes.write({
            if (ownerItemId != null) requireNotNull(items.item(ownerId)) { "no item $ownerId" }
            else requireNotNull(places.place(ownerId)) { "no place $ownerId" }
            mapOf(table to listOf(ownerId), PHOTO to listOf(id))
        }) { store, _ ->
            val s = writes.clock.tick()
            writes.merger.created(store, Row(PHOTO, id, mapOf(
                OWNER to Group(s, mapOf("itemId" to ownerItemId, "placeId" to ownerPlaceId)),
                BLOB to Group(s, mapOf("hash" to hash)),
                TAKEN to Group(s, mapOf("takenAt" to s.hlc)),
            )))
            // Only a flag that is up: writing the owner otherwise would bring back one another device has purged.
            val owner = requireNotNull(store.row(ownerId))
            if (owner.groups.getValue(PHOTO_OUTDATED).values["outdated"] == true) {
                store.put(owner.edit(PHOTO_OUTDATED, s, mapOf("outdated" to false)))
            }
        }
        return id
    }

    /**
     * Removes [photoId] and its regions (R41). Its file is left for the sweep, which collects a file nothing names
     * (R56). When it was its owner's last photo, the owner's "photo outdated" flag goes down: nothing is left to be out
     * of date, and [setPhotoOutdated] refuses an owner with no photo (R31).
     */
    suspend fun removePhoto(photoId: String) {
        val regionIds = mutableListOf<String>()
        var lastOf: String? = null // the owner, when this is its last photo and the owner is here
        writes.write({
            val photo = requireNotNull(photos.photo(photoId)) { "no photo $photoId" }
            regionIds += regions.regionsOfPhoto(photoId).map { it.id }
            val (table, others) = when {
                photo.itemId != null && items.item(photo.itemId) != null -> ITEM to photos.photosOfItem(photo.itemId)
                photo.placeId != null && places.place(photo.placeId) != null -> PLACE_TABLE to photos.photosOfPlace(photo.placeId)
                else -> null to emptyList()
            }
            if (table != null && others.all { it.id == photoId }) lastOf = photo.itemId ?: photo.placeId
            mapOf(PHOTO to listOf(photoId), PHOTO_REGION to regionIds.toList()) +
                (table?.let { mapOf(it to listOfNotNull(lastOf)) } ?: emptyMap())
        }) { store, _ ->
            regionIds.forEach { writes.merger.purge(store, it) }
            writes.merger.purge(store, photoId)
            val owner = lastOf?.let { store.row(it) } ?: return@write
            if (owner.groups.getValue(PHOTO_OUTDATED).values["outdated"] == true) {
                store.put(owner.edit(PHOTO_OUTDATED, writes.clock.tick(), mapOf("outdated" to false)))
            }
        }
    }

    /**
     * Marks an area of [photoId] that points to [itemId] (R41). [x] and [y] are the area's left and top edge, [w] and
     * [h] its size, all as fractions of the photo, so the area lies inside it and has a size.
     */
    suspend fun addRegion(photoId: String, x: Double, y: Double, w: Double, h: Double, itemId: String): String {
        require(regionFits(x, y, w, h)) {
            "a region lies inside the photo: x=$x y=$y w=$w h=$h"
        }
        val id = Ids.new()
        writes.write({
            requireNotNull(photos.photo(photoId)) { "no photo $photoId" }
            requireNotNull(items.item(itemId)) { "no item $itemId" }
            mapOf(PHOTO_REGION to listOf(id))
        }) { store, _ ->
            val s = writes.clock.tick()
            writes.merger.created(store, Row(PHOTO_REGION, id, mapOf(
                AREA to Group(s, mapOf("photoId" to photoId, "x" to x, "y" to y, "w" to w, "h" to h)),
                TARGET to Group(s, mapOf("itemId" to itemId)),
            )))
        }
        return id
    }

    /**
     * Makes the item [name] in [placeId] and marks it on [photoId] in one write (camera.md decision 9, "Make and mark
     * it": R29's settled-area path), so the item is never left without its mark or the mark without its item. The new
     * item's id and the region's.
     */
    suspend fun addItemWithRegion(
        name: String,
        placeId: String,
        photoId: String,
        x: Double,
        y: Double,
        w: Double,
        h: Double,
    ): Pair<String, String> {
        require(name.isNotBlank()) { "an item needs a name" }
        require(regionFits(x, y, w, h)) { "a region lies inside the photo: x=$x y=$y w=$w h=$h" }
        val itemId = Ids.new()
        val regionId = Ids.new()
        writes.write({
            requireNotNull(places.place(placeId)) { "no place $placeId" }
            requireNotNull(photos.photo(photoId)) { "no photo $photoId" }
            mapOf(ITEM to listOf(itemId), PHOTO_REGION to listOf(regionId))
        }) { store, _ ->
            val s = writes.clock.tick()
            val row = itemRow(itemId, s, name)
            writes.merger.created(store, row.copy(groups = row.groups + (PLACE to Group(s, mapOf("placeId" to placeId)))))
            writes.merger.created(store, Row(PHOTO_REGION, regionId, mapOf(
                AREA to Group(s, mapOf("photoId" to photoId, "x" to x, "y" to y, "w" to w, "h" to h)),
                TARGET to Group(s, mapOf("itemId" to itemId)),
            )))
        }
        return itemId to regionId
    }

    /**
     * Removes the mark [regionId] (camera.md decision 8): purged, so a device that still holds it drops it too. Its
     * Undo marks the same area again with [addRegion] (a new id: a purged one never comes back).
     */
    suspend fun removeRegion(regionId: String) {
        writes.write({
            requireNotNull(regions.regions(listOf(regionId)).singleOrNull()) { "no region $regionId" }
            mapOf(PHOTO_REGION to listOf(regionId))
        }) { store, _ -> writes.merger.purge(store, regionId) }
    }

    /** The marks on [photoId] that count ([liveRegions]), as [itemAt] reads them (R41). */
    suspend fun regions(photoId: String): List<Region> =
        liveRegions(photoId).map { Region(it.id, it.photoId, it.x, it.y, it.w, it.h, it.itemId) }

    /** The item of the smallest mark of [photoId] that counts and holds the point, or null (marks may overlap, R41). */
    suspend fun itemAt(photoId: String, x: Double, y: Double): String? =
        liveRegions(photoId)
            .filter { x >= it.x && x <= it.x + it.w && y >= it.y && y <= it.y + it.h }
            .minWithOrNull(compareBy({ it.w * it.h }, { it.id }))
            ?.itemId

    /** How many marks [photoId] shows: the ones its delete question names (camera.md decision 4). */
    suspend fun regionCount(photoId: String): Int = liveRegions(photoId).size

    /**
     * The marks of [photoId] that count: their item is not in the trash and, on a place's photo, is still in that place
     * or a place inside it. A mark of an item moved elsewhere is kept, unseen, and counts again when the item comes
     * back: a move deletes nothing.
     */
    private suspend fun liveRegions(photoId: String): List<PhotoRegionEntity> {
        val all = regions.regionsOfPhoto(photoId)
        if (all.isEmpty()) return all
        val home = photos.photo(photoId)?.placeId
        val inside = HashMap<String?, Boolean>()
        suspend fun isInside(placeId: String?): Boolean = inside.getOrPut(placeId) {
            val seen = HashSet<String>()
            var at = placeId
            while (at != null && seen.add(at)) {
                if (at == home) return@getOrPut true
                at = places.place(at)?.parentId
            }
            false
        }
        val live = HashSet<String>()
        readChunked(all.map { it.itemId }.distinct()) { items.items(it) }.forEach { item ->
            if (item.trashedAt == null && (home == null || isInside(item.placeId))) live += item.id
        }
        return all.filter { it.itemId in live }
    }

    // ---- helpers ----

    private class LinkCopy(val item: String, val tag: String, val suggested: Boolean)

    /** The link of a place and a tag: its id never equals an item-tag link's, whatever the ids. */
    private fun placeLinkId(placeId: String, tagId: String) = linkId("place:$placeId", tagId)

    private fun placeRow(id: String, s: Stamp, name: String, parentId: String?, isSite: Boolean) = Row(PLACE_TABLE, id, mapOf(
        NAME to Group(s, mapOf("name" to name)),
        PARENT to Group(s, mapOf("parentId" to parentId)),
        SITE to Group(s, mapOf("isSite" to isSite)),
        NOTES to Group(s, mapOf("notes" to "")),
        SIZE to Group(s, mapOf("size" to null)),
        MAP_POSITION to Group(s, mapOf("x" to null, "y" to null)),
        PHOTO_OUTDATED to Group(s, mapOf("outdated" to false)),
    ))

    /** Tags as the app reads them: a parent, kind or home place that is not here reads as none. */
    private suspend fun List<TagEntity>.toTags(): List<Tag> {
        val parents = readChunked(mapNotNull { it.parentId }.distinct()) { tags.tags(it) }.map { it.id }.toSet()
        val kindIds = kinds.allKinds().map { it.id }.toSet()
        val homes = existingPlaces(map { it.homePlaceId })
        return map { it.toTag(it.parentId in parents, it.kind in kindIds, it.homePlaceId in homes) }
    }

    private suspend fun existingPlaces(ids: List<String?>): Set<String> =
        readChunked(ids.filterNotNull().distinct()) { places.places(it) }.map { it.id }.toSet()

    /**
     * Items as the app reads them: a place that is not here reads as none, and an item without a place is not taken out
     * of one (R30), as when one device takes it out after the other deleted its place.
     */
    private suspend fun List<ItemEntity>.toItems(): List<Item> {
        val here = existingPlaces(map { it.placeId })
        return map {
            val item = it.toItem()
            val place = item.placeId?.takeIf { p -> p in here }
            item.copy(placeId = place, away = item.away && place != null)
        }
    }

    /** Places as the app reads them: a parent that is not here reads as none, so the place lists as top-level. */
    private suspend fun List<PlaceEntity>.toPlaces(): List<Place> {
        val here = existingPlaces(map { it.parentId })
        return map { it.toPlace().let { p -> p.copy(parentId = p.parentId?.takeIf { x -> x in here }) } }
    }

    /** Writes rows made with one stamp; [make] gets that stamp. */
    private suspend fun create(target: Pair<String, List<String>>, make: (Stamp) -> List<Row>) =
        writes.write(mapOf(target)) { store: StagedStore ->
            make(writes.clock.tick()).forEach { writes.merger.created(store, it) }
        }

    private fun itemRow(id: String, s: Stamp, name: String) = Row(ITEM, id, mapOf(
        NAME to Group(s, mapOf("name" to name)),
        NOTES to Group(s, mapOf("notes" to "")),
        QUANTITY to Group(s, mapOf("count" to null, "approx" to false)),
        PLACE to Group(s, mapOf("placeId" to null)),
        AWAY to Group(s, mapOf("away" to false)),
        PHOTO_OUTDATED to Group(s, mapOf("outdated" to false)),
        TRASH to Group(s, mapOf("trashedAt" to null)),
    ))

    private fun tagRow(
        id: String, s: Stamp, name: String, parentId: String? = null, moduleKey: String? = null, kindId: String? = null,
    ) =
        Row(TAG, id, mapOf(
            NAME to Group(s, mapOf("name" to name)),
            PARENT to Group(s, mapOf("parentId" to parentId)),
            KIND to Group(s, mapOf("kind" to kindId)),
            KEPT_TOGETHER to Group(s, mapOf("kept" to false)),
            HOME to Group(s, mapOf("homePlaceId" to null)),
            MODULE to Group(s, mapOf("moduleKey" to moduleKey)),
        ))
}

/**
 * What deleting [tag] would do ([Inventory.deletePreview]): its sub-tags move up under [parent] (null: to the top
 * level); [moving] are those sub-tags by name; [items] the items outside the trash, and [places] the places, that carry
 * [tag] itself and lose it; [fields] the fields it gives them, by name (R46), which stop showing where only it did.
 * [onFields] when a field, a hidden one included, is on the tag itself.
 */
data class TagDeletePreview(
    val tag: Tag,
    val parent: Tag?,
    val moving: List<MovingSubTag>,
    val items: Int,
    val places: Int = 0,
    val fields: List<FieldDef> = emptyList(),
    val onFields: Boolean = false,
) {
    /** The tag is on nothing: it is asked about without the typed word (tags.md decision 5, R152). */
    val empty: Boolean get() = items + places == 0 && moving.isEmpty() && !onFields
}

/**
 * A sub-tag a delete moves up: [newName] when it is renamed (tags.md decision 4), [clash] the name it met there;
 * [alongside] when that name is another sub-tag's moving up with it, not a tag already there.
 */
data class MovingSubTag(val tag: Tag, val newName: String?, val clash: String?, val alongside: Boolean = false)

/**
 * Whether this preview moves the same sub-tags to the same parent as [other], each ending with the same name (its new
 * one, or its own when not renamed: a sub-tag renamed by a sync is a change too); items, places and fields aside.
 */
internal fun TagDeletePreview.movesAs(other: TagDeletePreview): Boolean {
    fun TagDeletePreview.ends() = moving.associate { it.tag.id to (it.newName ?: it.tag.name) }
    return parent?.id == other.parent?.id && ends() == other.ends()
}

/**
 * [Inventory.deleteTag] refused: the delete would no longer do what the person was asked about. [now] is what it
 * would do now, to ask again with.
 */
class DeletePreviewChanged(val now: TagDeletePreview) : IllegalStateException("what deleting “${now.tag.name}” does has changed")

/**
 * What deleting a place does: its own [items] and [places] move to [parentId] (null: they become unplaced or
 * top-level). [empty] when it holds nothing at all, no photo, notes, tag or field value either: it is then asked about
 * without the typed word (R152).
 */
data class PlaceDeleteShape(val items: Int, val places: Int, val parentId: String?, val empty: Boolean = false)

/** [Inventory.deletePlace] refused: it would now move [now], not what the person was asked about. */
class PlaceDeleteChanged(val now: PlaceDeleteShape) : IllegalStateException("what deleting the place does has changed")

/** [Inventory.deleteKind] refused: [now] tags have the kind, not the count the person saw. */
class KindTagCountChanged(val now: Int) : IllegalStateException("$now tags have the kind now")
