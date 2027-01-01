package com.hazia.chatelaine.data

import com.hazia.chatelaine.core.sync.Group
import com.hazia.chatelaine.core.sync.Ids
import com.hazia.chatelaine.core.sync.Row
import com.hazia.chatelaine.core.sync.Stamp
import com.hazia.chatelaine.data.sync.StagedStore
import com.hazia.chatelaine.data.sync.readChunked

/**
 * Those of [rows] with something in them: not one emptied, nor one whose links all point to what is gone for good; a
 * link to an item in the trash comes back with it, unless its days there are over at [now].
 */
internal suspend fun ChatelaineDatabase.holding(rows: List<FieldValueEntity>, now: Long): List<FieldValueEntity> {
    // One this version cannot read is a value all the same.
    val held = rows.map { it to runCatching { decodeInput(it.json) }.getOrNull() }.filter { (_, input) -> input?.holdsNothing != true }
    val linked = held.mapNotNull { (_, input) -> input as? FieldInput.Link }.flatMap { it.ids }.distinct()
    val there = readChunked(linked) { itemDao().items(it) }
        .filter { item -> item.trashedAt?.let { trashIsOver(it, now) } != true }.mapTo(HashSet()) { it.id } +
        readChunked(linked) { placeDao().places(it) }.map { it.id }
    return held.filter { (_, input) -> input !is FieldInput.Link || input.ids.any(there::contains) }.map { it.first }
}

/**
 * What the app calls to define custom fields (R43, R44), attach them (R46) and fill them in. Every change is one
 * local write, as for [Inventory].
 */
class Fields internal constructor(private val db: ChatelaineDatabase, private val writes: LocalWrites) {

    private val defs get() = db.fieldDefDao()
    private val fieldOptions get() = db.fieldOptionDao()
    private val attaches get() = db.fieldAttachDao()
    private val values get() = db.fieldValueDao()
    private val items get() = db.itemDao()
    private val places get() = db.placeDao()
    private val tags get() = db.tagDao()
    private val links get() = db.itemTagDao()

    // ---- definitions ----

    /**
     * A new field. [unit] is the number's usual unit, [multi] lets a choice list or a link take several, [monthYear]
     * shows a date as month and year, and [options] are the first choices of a choice list; each gets an id that stays
     * when it is renamed (R44, R122). A name another field has, case and outer spaces aside, throws [FieldNameTaken].
     * It is put on [tagIds] and on [itemId] or [placeId] in the same write (R46): one of them gone, none is made.
     */
    @Suppress("LongParameterList")
    suspend fun define(
        name: String,
        type: FieldType,
        unit: String? = null,
        multi: Boolean = false,
        options: List<String> = emptyList(),
        monthYear: Boolean = false,
        tagIds: List<String> = emptyList(),
        itemId: String? = null,
        placeId: String? = null,
    ): String = create(
        Ids.new(), name, type, unit, multi, options, null, monthYear,
        tagIds.map(::onTag) + listOfNotNull(itemId?.let(::onItem), placeId?.let(::onPlace)),
    )

    /**
     * The field R45's [preset] describes, with its choices, not yet attached anywhere: turning its module on does
     * that. Its id comes from the module and key, and so do its choices' ids, so two devices that make it make the
     * same rows; made again, it is left as it is. A field made from a preset with fixed choices takes no choice
     * added or removed. A ready-made field ([Presets.READY_MADE]) is made the same way, when it is first picked.
     */
    suspend fun definePreset(preset: PresetDef): String =
        create(
            linkId("preset:${preset.module}", preset.key), preset.name, preset.type, preset.unit, preset.multi,
            preset.choices, preset,
        )

    @Suppress("LongParameterList")
    private suspend fun create(
        id: String,
        name: String,
        type: FieldType,
        unit: String?,
        multi: Boolean,
        options: List<String>,
        preset: PresetDef?,
        monthYear: Boolean = false,
        on: List<Aim> = emptyList(),
    ): String {
        val trimmed = name.trim()
        val unitName = unit?.trim()
        val choices = options.map { it.trim() }
        require(trimmed.isNotEmpty()) { "a field needs a name" }
        require(unitName == null || (type == FieldType.NUMBER && unitName.isNotEmpty())) { "only a number has a unit" }
        require(!monthYear || type == FieldType.DATE) { "only a date is shown as month and year" }
        require(!multi || type == FieldType.CHOICE || type == FieldType.LINK) {
            "only a choice list or a link takes several"
        }
        require(choices.isEmpty() || type == FieldType.CHOICE) { "only a choice list has options" }
        require(choices.all { it.isNotEmpty() }) { "a choice needs a name" }
        require(choices.map { it.lowercase() }.toSet().size == choices.size) { "a choice is listed once" }
        val optionIds = choices.map { choiceId(id, it, preset) }
        var fresh = true
        writes.write({
            fresh = preset == null || defs.def(id) == null
            if (preset == null) requireFreeName(trimmed, null)
            on.forEach { it.exists() }
            mapOf(
                FIELD_ATTACH to on.map { attachId(id, it.target) },
                FIELD_DEF to if (fresh) listOf(id) else emptyList(),
                FIELD_OPTION to if (fresh) optionIds else emptyList(),
            )
        }) { store, _ ->
            if (!fresh) return@write
            // A preset is the same on every device and no one has written it yet: any rename or hide outranks it,
            // also one made before this device was started (R45, as the default tag kinds).
            // One that comes back after a delete is written now, or the delete would hold against it elsewhere.
            val s = if (preset != null && store.purge(id) == null) NEVER_WRITTEN else writes.clock.tick()
            // Unlike a module's, a ready-made field can be deleted, maybe on a device not met since. Its preset, the same on
            // every device, says when it was picked here: an older delete does not take it, and a later one does.
            val picked = if (preset?.module == Presets.READY) writes.clock.tick() else s
            val row = Row(FIELD_DEF, id, mapOf(
                NAME to Group(s, mapOf("name" to trimmed)),
                TYPE to Group(s, mapOf("type" to type.name)),
                UNIT to Group(s, unitValues(unitName, monthYear)),
                MULTI to Group(s, mapOf("multi" to multi)),
                PRESET to Group(picked, mapOf("module" to preset?.module, "key" to preset?.key)),
                HIDDEN to Group(s, mapOf("hidden" to false)),
            ))
            if (preset != null) (optionIds + id).forEach(store::removePurge)
            writes.merger.created(store, row)
            choices.forEachIndexed { position, choice ->
                writes.merger.created(store, choiceRow(optionIds[position], id, choice, position.toLong(), s))
            }
            on.forEach { putOn(store, id, it) }
        }
        return id
    }

    private fun choiceId(defId: String, name: String, preset: PresetDef?) =
        if (preset == null) Ids.new() else presetOptionId(defId, name)

    private fun choiceRow(id: String, defId: String, name: String, position: Long, s: Stamp) =
        Row(FIELD_OPTION, id, mapOf(
            NAME to Group(s, mapOf("defId" to defId, "name" to name)),
            ORDER to Group(s, mapOf("position" to position)),
        ))

    suspend fun getDef(defId: String): FieldDef? = defs.def(defId)?.toFieldDef()

    /** Every field, hidden ones included, by name. */
    suspend fun allDefs(): List<FieldDef> =
        defs.allDefs().map { it.toFieldDef() }.sortedWith(byName { it.name to it.id })

    /** The choices of a choice list, in order. */
    suspend fun options(defId: String): List<FieldOption> {
        requireNotNull(defs.def(defId)) { "no field $defId" }
        return fieldOptions.optionsOf(defId).map { it.toOption() }
    }

    /** Renames a field; a name another field has, case and outer spaces aside, throws [FieldNameTaken]. */
    suspend fun rename(defId: String, name: String) {
        val trimmed = name.trim()
        require(trimmed.isNotEmpty()) { "a field needs a name" }
        writes.edit(FIELD_DEF, defId, NAME, {
            requireNotNull(defs.def(defId)) { "no field $defId" }
            requireFreeName(trimmed, defId)
        }) {
            mapOf("name" to trimmed)
        }
    }

    /** The field, other than [exceptId], already called [name], case aside; null when the name is free. */
    suspend fun named(name: String, exceptId: String? = null): FieldDef? =
        defs.allDefs().firstOrNull { it.id != exceptId && it.name.trim().equals(name.trim(), ignoreCase = true) }
            ?.toFieldDef()

    private suspend fun requireFreeName(name: String, exceptId: String?) {
        named(name, exceptId)?.let { throw FieldNameTaken(it.name) }
    }

    /** A number's usual unit, or none (R44). */
    suspend fun setUnit(defId: String, unit: String?) {
        val unitName = unit?.trim()?.takeIf { it.isNotEmpty() }
        setTypeSettings(defId, FieldType.NUMBER) { unitValues(unitName, false) }
    }

    /** A date shown as month and year, or as a full date (fields.md decision 3). */
    suspend fun setMonthYear(defId: String, monthYear: Boolean) =
        setTypeSettings(defId, FieldType.DATE) { unitValues(null, monthYear) }

    private suspend fun setTypeSettings(defId: String, type: FieldType, values: () -> Map<String, Any?>) =
        writes.write({
            val def = requireNotNull(defs.def(defId)) { "no field $defId" }
            require(def.type == type.name) { "${def.name} is not a ${type.name} field" }
            mapOf(FIELD_DEF to listOf(defId))
        }) { store, _ ->
            val row = requireNotNull(store.row(defId)) { "no field $defId" }
            // The group is set whole: "monthYear" comes and goes, which an edit of known keys cannot do.
            store.put(row.copy(groups = row.groups + (UNIT to Group(writes.clock.tick(), values()))))
        }

    /**
     * Whether a choice list or a link takes several picks (R44). A value holding several when it goes back to one
     * stays stored as it is.
     */
    suspend fun setMulti(defId: String, multi: Boolean) =
        writes.edit(FIELD_DEF, defId, MULTI, {
            val def = requireNotNull(defs.def(defId)) { "no field $defId" }
            require(!multi || def.type == FieldType.CHOICE.name || def.type == FieldType.LINK.name) {
                "only a choice list or a link takes several"
            }
        }) {
            mapOf("multi" to multi)
        }

    /**
     * Deletes a field with its choices, where it goes and its values, for good (fields.md decision 8). A module's
     * preset is kept while its module is on (R45): in this version, always.
     */
    suspend fun delete(defId: String) =
        writes.write({
            val def = requireNotNull(defs.def(defId)) { "no field $defId" }
            require(!def.toFieldDef().ofModule) { "${def.name} comes with a module and is kept while it is on" }
            mapOf(
                FIELD_DEF to listOf(defId),
                FIELD_OPTION to fieldOptions.optionsOf(defId).map { it.id },
                FIELD_ATTACH to attaches.attachesOfDef(defId).map { it.id },
                FIELD_VALUE to values.valuesOfDef(defId).map { it.id },
            )
        }) { store, ids ->
            ids.values.flatten().forEach { writes.merger.purge(store, it) }
        }

    /** A hidden field is not offered on items, and keeps its values (R45). */
    suspend fun setHidden(defId: String, hidden: Boolean) =
        writes.edit(FIELD_DEF, defId, HIDDEN, { requireNotNull(defs.def(defId)) { "no field $defId" } }) {
            mapOf("hidden" to hidden)
        }

    /** Renames a choice; its id stays, so every value that names it still does (R44, R122). */
    suspend fun renameOption(defId: String, optionId: String, name: String) {
        val trimmed = name.trim()
        require(trimmed.isNotEmpty()) { "a choice needs a name" }
        writes.edit(FIELD_OPTION, optionId, NAME, {
            choiceOf(defId, optionId, fixedAllowed = true)
            requireNewName(defId, trimmed, optionId)
        }) {
            mapOf("name" to trimmed)
        }
    }

    /** Adds a choice at the end; refused for a field whose choices are fixed (R45). */
    suspend fun addOption(defId: String, name: String): String {
        val trimmed = name.trim()
        require(trimmed.isNotEmpty()) { "a choice needs a name" }
        val id = Ids.new()
        var position = 0L
        writes.write({
            choiceListOf(defId, fixedAllowed = false)
            requireNewName(defId, trimmed, null)
            position = (fieldOptions.optionsOf(defId).maxOfOrNull { it.position } ?: -1L) + 1
            mapOf(FIELD_OPTION to listOf(id))
        }) { store, _ -> writes.merger.created(store, choiceRow(id, defId, trimmed, position, writes.clock.tick())) }
        return id
    }

    /**
     * Removes a choice; refused for a field whose choices are fixed (R45). A value that named it stays stored and
     * reads without it.
     */
    suspend fun removeOption(defId: String, optionId: String) =
        writes.write({
            choiceOf(defId, optionId, fixedAllowed = false)
            mapOf(FIELD_OPTION to listOf(optionId))
        }) { store, _ -> writes.merger.purge(store, optionId) }

    /** A list has each name once, as when it is made; [exceptId] is the choice being renamed. */
    private suspend fun requireNewName(defId: String, name: String, exceptId: String?) =
        require(fieldOptions.optionsOf(defId).none { it.id != exceptId && it.name.equals(name, ignoreCase = true) }) {
            "the list already has a choice named $name"
        }

    private suspend fun choiceListOf(defId: String, fixedAllowed: Boolean) {
        val def = requireNotNull(defs.def(defId)) { "no field $defId" }
        require(def.type == FieldType.CHOICE.name) { "field $defId is not a choice list" }
        require(fixedAllowed || Presets.of(def.presetModule, def.presetKey)?.fixedChoices != true) {
            "the choices of ${def.name} are fixed: they can be renamed, not added to or removed"
        }
    }

    private suspend fun choiceOf(defId: String, optionId: String, fixedAllowed: Boolean) {
        choiceListOf(defId, fixedAllowed)
        require(fieldOptions.options(listOf(optionId)).any { it.defId == defId }) {
            "no choice $optionId in field $defId"
        }
    }

    // ---- where a field attaches (R46) ----

    /** Puts [defId] on every item that carries [tagId] or one of its sub-tags, including items tagged later. */
    suspend fun attachToTag(defId: String, tagId: String) =
        attach(defId, onTag(tagId))

    /** Puts [defId] on this one item. */
    suspend fun attachToItem(defId: String, itemId: String) =
        attach(defId, onItem(itemId))

    /** Puts [defId] on this one place (R46). */
    suspend fun attachToPlace(defId: String, placeId: String) =
        attach(defId, onPlace(placeId))

    /** Takes [defId] off [tagId] (fields.md decision 5); the values its items hold stay stored. */
    suspend fun detachFromTag(defId: String, tagId: String) = detach(attachId(defId, "tag:$tagId"))

    /** Takes [defId] off this one item; its value stays stored. */
    suspend fun detachFromItem(defId: String, itemId: String) = detach(attachId(defId, "item:$itemId"))

    /** Takes [defId] off this one place; its value stays stored. */
    suspend fun detachFromPlace(defId: String, placeId: String) = detach(attachId(defId, "place:$placeId"))

    // The id is the pair's, so attaching again makes the same row and lifts the purge (createDerived).
    private suspend fun detach(id: String) =
        writes.write(mapOf(FIELD_ATTACH to listOf(id))) { store ->
            if (store.row(id) != null) writes.merger.purge(store, id)
        }

    /** Where [defId] goes (R46): the tags, single items (not those in the trash) and single places it is attached to. */
    suspend fun targets(defId: String): FieldTargets {
        val all = attaches.attachesOfDef(defId)
        val itemIds = all.mapNotNull { it.itemId }
        return FieldTargets(
            tagIds = all.mapNotNull { it.tagId },
            itemIds = itemIds - trashed(itemIds),
            placeIds = all.mapNotNull { it.placeId },
            everyItem = all.any { it.everyItem },
        )
    }

    private suspend fun trashed(itemIds: List<String>): Set<String> = readChunked(itemIds) { items.trashedAmong(it) }.toSet()

    /** The values of [defId], without those of items in the trash: no screen shows one, so no count includes it. */
    private suspend fun shownValues(defId: String): List<FieldValueEntity> {
        val all = values.valuesOfDef(defId)
        val hidden = trashed(all.map { it.ownerId })
        return all.filter { it.ownerId !in hidden }
    }

    /**
     * How many items and places hold a value in [defId]: what deleting it takes away (fields.md decision 8). Not one
     * emptied, nor one whose links all point to what is gone for good; a link to an item in the trash comes back with it.
     */
    suspend fun valueCount(defId: String): Int = db.holding(shownValues(defId), writes.clock.now()).size

    /** For each choice of [defId], how many items and places have it picked (fields.md decision 7). */
    suspend fun choiceCounts(defId: String): Map<String, Int> =
        shownValues(defId)
            .mapNotNull { decodeInput(it.json) as? FieldInput.Choice }
            .flatMap { it.optionIds }
            .groupingBy { it }.eachCount()

    /**
     * Whether an item in the trash holds a value in [defId], which [valueCount] leaves out: restored, it would come back
     * without it. Not one whose days are over at [now], which no restore brings back.
     */
    suspend fun trashHoldsValues(defId: String, now: Long): Boolean {
        val waiting = trashedIds { !trashIsOver(it, now) }
        return db.holding(values.valuesOfDef(defId).filter { it.ownerId in waiting }, now).isNotEmpty()
    }

    /** The items in the trash whose time of going there is as [wanted]. */
    private suspend fun trashedIds(wanted: (Long) -> Boolean): Set<String> =
        items.trashed().filter { wanted(requireNotNull(it.trashedAt)) }.mapTo(HashSet()) { it.id }

    /**
     * The choices of [defId] any value names, those of items in the trash included: a restored item has its own back.
     * Not those of one whose days are over at [now].
     */
    suspend fun choicesInUse(defId: String, now: Long): Set<String> {
        val over = trashedIds { trashIsOver(it, now) }
        return values.valuesOfDef(defId).filter { it.ownerId !in over }
            .mapNotNull { decodeInput(it.json) as? FieldInput.Choice }.flatMapTo(HashSet()) { it.optionIds }
    }

    private suspend fun attach(defId: String, aim: Aim) {
        writes.write({
            requireNotNull(defs.def(defId)) { "no field $defId" }
            aim.exists()
            mapOf(FIELD_ATTACH to listOf(attachId(defId, aim.target)))
        }) { store, _ -> putOn(store, defId, aim) }
    }

    private fun putOn(store: StagedStore, defId: String, aim: Aim) {
        val id = attachId(defId, aim.target)
        // Attached already, here or by another device: one row per pair.
        if (store.row(id) != null) return
        val row = FieldAttachEntity(id, defId, aim.tagId, aim.itemId, null, false, 0L, "", placeId = aim.placeId).toRow()
        val s = writes.clock.tick()
        writes.createDerived(store, Row(FIELD_ATTACH, id, row.groups.mapValues { (_, g) -> Group(s, g.values) }))
    }

    /** What a field is put on: [target] names it in the row's id, and [exists] fails when it is not there. */
    private class Aim(
        val target: String, val tagId: String? = null, val itemId: String? = null, val placeId: String? = null,
        val exists: suspend () -> Unit,
    )

    private fun onTag(id: String) = Aim("tag:$id", tagId = id) { requireNotNull(tags.tag(id)) { "no tag $id" } }

    private fun onItem(id: String) = Aim("item:$id", itemId = id) { requireNotNull(items.item(id)) { "no item $id" } }

    private fun onPlace(id: String) = Aim("place:$id", placeId = id) { requireNotNull(places.place(id)) { "no place $id" } }

    /**
     * The fields on an item, each once, by name (R46): those attached to a tag the item carries or to any of that
     * tag's ancestors, to the item itself, or to every item. A suggested tag does not count until it is accepted. A
     * hidden field is left out, and so is a field whose tag the item no longer carries: its values stay stored.
     */
    suspend fun fieldsFor(itemId: String): List<FieldDef> {
        val tagIds = links.linksOfItem(itemId).filter { !it.suggested }.map { it.tagId }
        return shown(underTags(tagIds) + attaches.attachesToItem(itemId) + attaches.attachesToEveryItem())
    }

    /**
     * The fields on a place, each once, by name (R46): those attached to a tag the place carries or to any of that
     * tag's ancestors, or to the place itself. A field on every item is not on places. Hidden fields are left out.
     */
    suspend fun fieldsForPlace(placeId: String): List<FieldDef> {
        val tagIds = db.placeTagDao().linksOfPlace(placeId).map { it.tagId }
        return shown(underTags(tagIds) + attaches.attachesToPlace(placeId))
    }

    /**
     * The fields on [ownerId], an item or a place, only because each was added to it alone (R46): taken off
     * ([detachFromItem], [detachFromPlace]), they go. One that also comes from a tag, or is on every item, would stay.
     */
    suspend fun addedAlone(ownerId: String): Set<String> {
        val alone = attaches.attachesToItem(ownerId) + attaches.attachesToPlace(ownerId)
        if (alone.isEmpty()) return emptySet()
        val tagIds = links.linksOfItem(ownerId).filter { !it.suggested }.map { it.tagId } +
            db.placeTagDao().linksOfPlace(ownerId).map { it.tagId }
        val otherwise = underTags(tagIds) + if (items.item(ownerId) != null) attaches.attachesToEveryItem() else emptyList()
        return alone.mapTo(HashSet()) { it.defId } - otherwise.mapTo(HashSet()) { it.defId }
    }

    /** The attachments to [tagIds] and their ancestors. */
    private suspend fun underTags(tagIds: List<String>): List<FieldAttachEntity> {
        val seen = tagIds.toMutableSet()
        // Tag cycles from two devices are repaired later: the walk stops at a tag it has seen.
        var level = seen.toList()
        while (level.isNotEmpty()) {
            level = readChunked(level) { tags.tags(it) }.mapNotNull { it.parentId }.filter { seen.add(it) }
        }
        return readChunked(seen.toList()) { attaches.attachesToTags(it) }
    }

    private suspend fun shown(attached: List<FieldAttachEntity>): List<FieldDef> =
        readChunked(attached.map { it.defId }.distinct()) { defs.defs(it) }
            .filter { !it.hidden }
            .map { it.toFieldDef() }
            .sortedWith(byName { it.name to it.id })

    /**
     * The fields of the Inventory module (R45: expiry date, opened on, months after opening), made once at app start
     * on each device. Their ids come from the preset, so two devices make the same rows; none is attached anywhere
     * until the person adds it to an item.
     */
    suspend fun ensureInventoryPresets() {
        for (preset in Presets.ALL.filter { it.module == Presets.INVENTORY }) definePreset(preset)
    }

    // ---- values ----

    /**
     * Sets what [ownerId], an item or a place, holds in [defId]. The input must match the field's type; a choice
     * names options of the field, one unless the field takes several; a number, a date or a web link is emptied with
     * [FieldInput.EMPTIED]. The field must be on the owner (R46), and a link
     * must name items (not in the trash) or places that exist. The owner's "photo outdated" flag is left as
     * it is: the person is asked (R31).
     */
    suspend fun set(ownerId: String, defId: String, value: FieldInput) {
        val id = valueId(ownerId, defId)
        val json = encodeInput(value)
        writes.write({
            val def = requireFieldOn(ownerId, defId)
            requireFits(def, fieldOptions.optionsOf(defId).map { it.toOption() }, value)
            if (value is FieldInput.Link) {
                require(liveTargets(value.ids).containsAll(value.ids)) { "a link names an item or place that is not there" }
            }
            mapOf(FIELD_VALUE to listOf(id))
        }) { store, _ -> putValue(store, ownerId, defId, json) }
    }

    /** The field [defId], if it is on [ownerId], an item or a place (R46). */
    private suspend fun requireFieldOn(ownerId: String, defId: String): FieldDef {
        val def = requireNotNull(defs.def(defId)) { "no field $defId" }.toFieldDef()
        val applies = when {
            items.item(ownerId) != null -> fieldsFor(ownerId)
            places.place(ownerId) != null -> fieldsForPlace(ownerId)
            else -> throw IllegalArgumentException("no item or place $ownerId")
        }
        require(applies.any { it.id == defId }) { "${def.name} is not on $ownerId" }
        return def
    }

    /** Those of [ids] that a link can show: items not in the trash, and places. */
    private suspend fun liveTargets(ids: List<String>): Set<String> =
        readChunked(ids) { items.items(it) }.filter { it.trashedAt == null }.mapTo(HashSet()) { it.id } +
            readChunked(ids) { places.places(it) }.map { it.id }

    private fun putValue(store: StagedStore, ownerId: String, defId: String, json: String) {
        val id = valueId(ownerId, defId)
        val row = store.row(id)
        if (row != null && row.groups.getValue(VALUE).values["json"] == json) return
        val s = writes.clock.tick()
        if (row == null) {
            writes.createDerived(store, Row(FIELD_VALUE, id, mapOf(
                VALUE to Group(s, mapOf("ownerId" to ownerId, "defId" to defId, "json" to json)),
            )))
        } else {
            store.put(row.edit(VALUE, s, mapOf("json" to json)))
        }
    }

    /**
     * Links [ownerId]'s field [defId] to [targetId], an item not in the trash or a place: after the links it has, or in
     * their place when the field takes one. Links to items in the trash, which [get] leaves out, stay stored, so one
     * comes back with its item (R152). Returns what changed, for [undoLinks].
     */
    suspend fun addLink(ownerId: String, defId: String, targetId: String): LinkChange =
        changeLinks(ownerId, defId) { def, stored ->
            require(targetId != ownerId) { "nothing links to itself" }
            require(targetId in liveTargets(listOf(targetId))) { "a link names an item or place that is not there" }
            when {
                def.multi && targetId in stored -> stored
                def.multi -> stored + targetId
                else -> listOf(targetId)
            }
        }

    /** Takes [targetId] off the links of [ownerId]'s field [defId]; the others stay. As [addLink] otherwise. */
    suspend fun removeLink(ownerId: String, defId: String, targetId: String): LinkChange =
        changeLinks(ownerId, defId) { _, stored -> stored - targetId }

    /**
     * Takes [change] back: what it took off is again where it was, what it added goes; links made since then stay. In a
     * field that takes one, a link made since then stays alone.
     */
    suspend fun undoLinks(change: LinkChange) {
        changeLinks(change.ownerId, change.defId) { def, stored ->
            val back = (if (change.added == null) stored else stored - change.added).toMutableList()
            if (!def.multi && back.any { it !in change.kept }) return@changeLinks stored
            for ((at, id) in change.removed) if (id !in back) back.add(at.coerceAtMost(back.size), id)
            back
        }
    }

    /** Writes the links [next] makes of the stored ones, trashed targets among them. */
    private suspend fun changeLinks(
        ownerId: String, defId: String, next: suspend (FieldDef, List<String>) -> List<String>,
    ): LinkChange {
        var before = emptyList<String>()
        var after = emptyList<String>()
        writes.write({
            val def = requireFieldOn(ownerId, defId)
            require(def.type == FieldType.LINK) { "${def.name} is a ${def.type} field: it holds no links" }
            val stored = values.value(valueId(ownerId, defId))?.let { decodeInput(it.json) }
            before = (stored as? FieldInput.Link)?.ids.orEmpty()
            after = next(def, before)
            mapOf(FIELD_VALUE to listOf(valueId(ownerId, defId)))
        }) { store, _ ->
            if (after != before) putValue(store, ownerId, defId, encodeInput(FieldInput.Link(after)))
        }
        return LinkChange(
            ownerId, defId, before.withIndex().filter { it.value !in after }, after.firstOrNull { it !in before },
            kept = before.filter { it in after },
        )
    }

    private fun requireFits(def: FieldDef, options: List<FieldOption>, value: FieldInput) {
        val fits = when (value) {
            is FieldInput.Text -> def.type == FieldType.TEXT || value == FieldInput.EMPTIED && def.type in EMPTIED_AS_TEXT
            is FieldInput.Number -> def.type == FieldType.NUMBER
            is FieldInput.Date -> def.type == FieldType.DATE
            is FieldInput.Choice -> def.type == FieldType.CHOICE
            is FieldInput.Check -> def.type == FieldType.CHECKBOX
            is FieldInput.Link -> def.type == FieldType.LINK
            is FieldInput.Web -> def.type == FieldType.WEB_LINK
        }
        require(fits) { "${def.name} is a ${def.type} field: it does not take $value" }
        when (value) {
            is FieldInput.Choice -> {
                val known = options.map { it.id }.toSet()
                require(value.optionIds.all { it in known }) { "${def.name} has no such choice" }
                require(value.optionIds.distinct().size == value.optionIds.size) { "a choice is picked once" }
                require(def.multi || value.optionIds.size <= 1) { "${def.name} takes one pick" }
            }
            is FieldInput.Link -> require(def.multi || value.ids.size <= 1) { "${def.name} takes one link" }
            is FieldInput.Web -> require(value.url.isNotBlank()) { "a web link needs an address" }
            else -> {}
        }
    }

    /**
     * What [ownerId] holds in [defId], or null when nothing is set. A choice that was removed, and a link to an item
     * or place that is gone or an item in the trash, read as not there.
     */
    suspend fun get(ownerId: String, defId: String): FieldInput? {
        val row = values.value(valueId(ownerId, defId)) ?: return null
        return when (val input = decodeInput(row.json)) {
            is FieldInput.Choice -> {
                val known = fieldOptions.optionsOf(defId).map { it.id }.toSet()
                FieldInput.Choice(input.optionIds.filter { it in known })
            }
            is FieldInput.Link -> {
                val here = liveTargets(input.ids)
                FieldInput.Link(input.ids.filter { it in here })
            }
            else -> input
        }
    }
}

/** The types whose value, emptied, is [FieldInput.EMPTIED]; the others have an empty value of their own. */
private val EMPTIED_AS_TEXT = setOf(FieldType.NUMBER, FieldType.DATE, FieldType.WEB_LINK)
