package com.hazia.chatelaine.data

import com.hazia.chatelaine.core.sync.Group
import com.hazia.chatelaine.core.sync.Ids
import com.hazia.chatelaine.core.sync.Row
import com.hazia.chatelaine.core.sync.Stamp
import com.hazia.chatelaine.data.sync.readChunked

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
     * A new field. [unit] is the number's usual unit, [multi] lets a choice list or a link take several, and [options]
     * are the first choices of a choice list; each gets an id that stays when it is renamed (R44, R122).
     */
    suspend fun define(
        name: String,
        type: FieldType,
        unit: String? = null,
        multi: Boolean = false,
        options: List<String> = emptyList(),
    ): String = create(Ids.new(), name, type, unit, multi, options, null)

    /**
     * The field R45's [preset] describes, with its choices, not yet attached anywhere: turning its module on does
     * that. Its id comes from the module and key, and so do its choices' ids, so two devices that make it make the
     * same rows; made again, it is left as it is. A field made from a preset with fixed choices takes no choice
     * added or removed.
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
    ): String {
        val trimmed = name.trim()
        val unitName = unit?.trim()
        val choices = options.map { it.trim() }
        require(trimmed.isNotEmpty()) { "a field needs a name" }
        require(unitName == null || (type == FieldType.NUMBER && unitName.isNotEmpty())) { "only a number has a unit" }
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
            mapOf(
                FIELD_DEF to if (fresh) listOf(id) else emptyList(),
                FIELD_OPTION to if (fresh) optionIds else emptyList(),
            )
        }) { store, _ ->
            if (!fresh) return@write
            val s = writes.clock.tick()
            val row = Row(FIELD_DEF, id, mapOf(
                NAME to Group(s, mapOf("name" to trimmed)),
                TYPE to Group(s, mapOf("type" to type.name)),
                UNIT to Group(s, mapOf("unit" to unitName)),
                MULTI to Group(s, mapOf("multi" to multi)),
                PRESET to Group(s, mapOf("module" to preset?.module, "key" to preset?.key)),
                HIDDEN to Group(s, mapOf("hidden" to false)),
            ))
            if (preset == null) writes.merger.created(store, row) else writes.createDerived(store, row)
            choices.forEachIndexed { position, choice ->
                val option = choiceRow(optionIds[position], id, choice, position.toLong(), s)
                if (preset == null) writes.merger.created(store, option) else writes.createDerived(store, option)
            }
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

    suspend fun rename(defId: String, name: String) {
        val trimmed = name.trim()
        require(trimmed.isNotEmpty()) { "a field needs a name" }
        writes.edit(FIELD_DEF, defId, NAME, { requireNotNull(defs.def(defId)) { "no field $defId" } }) {
            mapOf("name" to trimmed)
        }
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
        attach(defId, "tag:$tagId", { requireNotNull(tags.tag(tagId)) { "no tag $tagId" } }) { it.copy(tagId = tagId) }

    /** Puts [defId] on this one item. */
    suspend fun attachToItem(defId: String, itemId: String) =
        attach(defId, "item:$itemId", { requireNotNull(items.item(itemId)) { "no item $itemId" } }) {
            it.copy(itemId = itemId)
        }

    /** Puts [defId] on this one place (R46). */
    suspend fun attachToPlace(defId: String, placeId: String) =
        attach(defId, "place:$placeId", { requireNotNull(places.place(placeId)) { "no place $placeId" } }) {
            it.copy(placeId = placeId)
        }

    private suspend fun attach(defId: String, target: String, exists: suspend () -> Unit, aim: (Target) -> Target) {
        val id = attachId(defId, target)
        writes.write({
            requireNotNull(defs.def(defId)) { "no field $defId" }
            exists()
            mapOf(FIELD_ATTACH to listOf(id))
        }) { store, _ ->
            // Attached already, here or by another device: one row per pair.
            if (store.row(id) != null) return@write
            val t = aim(Target())
            val row = FieldAttachEntity(
                id, defId, t.tagId, t.itemId, t.wishId, t.everyItem, 0L, "", placeId = t.placeId,
            ).toRow()
            val s = writes.clock.tick()
            writes.createDerived(store, Row(FIELD_ATTACH, id, row.groups.mapValues { (_, g) -> Group(s, g.values) }))
        }
    }

    private data class Target(
        val tagId: String? = null,
        val itemId: String? = null,
        val placeId: String? = null,
        val wishId: String? = null,
        val everyItem: Boolean = false,
    )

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
     * names options of the field, one unless the field takes several. The field must be on the owner (R46), and a link
     * must name items (not in the trash) or places that exist. The owner's "photo outdated" flag is left as
     * it is: the person is asked (R31).
     */
    suspend fun set(ownerId: String, defId: String, value: FieldInput) {
        val id = valueId(ownerId, defId)
        val json = encodeInput(value)
        writes.write({
            val def = requireNotNull(defs.def(defId)) { "no field $defId" }.toFieldDef()
            val applies = when {
                items.item(ownerId) != null -> fieldsFor(ownerId)
                places.place(ownerId) != null -> fieldsForPlace(ownerId)
                else -> throw IllegalArgumentException("no item or place $ownerId")
            }
            require(applies.any { it.id == defId }) { "${def.name} is not on $ownerId" }
            requireFits(def, fieldOptions.optionsOf(defId).map { it.toOption() }, value)
            if (value is FieldInput.Link) {
                val here = readChunked(value.ids) { items.items(it) }.filter { it.trashedAt == null }.map { it.id } +
                    readChunked(value.ids) { places.places(it) }.map { it.id }
                require(value.ids.all { it in here }) { "a link names an item or place that is not there" }
            }
            mapOf(FIELD_VALUE to listOf(id))
        }) { store, _ ->
            val row = store.row(id)
            val s = if (row == null || row.groups.getValue(VALUE).values["json"] != json) writes.clock.tick() else return@write
            if (row == null) {
                writes.createDerived(store, Row(FIELD_VALUE, id, mapOf(
                    VALUE to Group(s, mapOf("ownerId" to ownerId, "defId" to defId, "json" to json)),
                )))
            } else {
                store.put(row.edit(VALUE, s, mapOf("json" to json)))
            }
        }
    }

    private fun requireFits(def: FieldDef, options: List<FieldOption>, value: FieldInput) {
        val fits = when (value) {
            is FieldInput.Text -> def.type == FieldType.TEXT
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
                val here = readChunked(input.ids) { items.items(it) }.filter { it.trashedAt == null }.map { it.id } +
                    readChunked(input.ids) { places.places(it) }.map { it.id }
                FieldInput.Link(input.ids.filter { it in here })
            }
            else -> input
        }
    }
}
