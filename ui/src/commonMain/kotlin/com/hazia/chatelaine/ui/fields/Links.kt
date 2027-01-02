package com.hazia.chatelaine.ui.fields

import com.hazia.chatelaine.data.FIELD_VALUE
import com.hazia.chatelaine.data.FieldInput
import com.hazia.chatelaine.data.ITEM
import com.hazia.chatelaine.data.ITEM_TAG
import com.hazia.chatelaine.data.Inventory
import com.hazia.chatelaine.data.Item
import com.hazia.chatelaine.data.LinkChange
import com.hazia.chatelaine.data.PLACE_TABLE
import com.hazia.chatelaine.data.Place
import com.hazia.chatelaine.data.SearchQuery
import com.hazia.chatelaine.data.TAG
import com.hazia.chatelaine.data.Tag
import com.hazia.chatelaine.data.app.AppData
import com.hazia.chatelaine.data.compareNames
import com.hazia.chatelaine.ui.components.NO_PLACE
import com.hazia.chatelaine.ui.components.countShown
import com.hazia.chatelaine.ui.i18n.Strings
import com.hazia.chatelaine.ui.item.ItemUndo
import com.hazia.chatelaine.ui.place.FieldRow
import com.hazia.chatelaine.ui.place.MoveKind
import com.hazia.chatelaine.ui.place.placePath
import com.hazia.chatelaine.ui.place.placeTree
import com.hazia.chatelaine.ui.search.tagPath
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * An item or a place that a link points to, or could (fields.md decision 10). [path] is where it is: an item's place
 * with those above it, or the places above a place; empty when there is none. An item has its [tags] and count too.
 */
data class LinkTarget(
    val id: String,
    val name: String,
    val isPlace: Boolean,
    val path: String,
    val isSite: Boolean = false,
    val tags: String = "",
    val count: Long? = null,
    val approx: Boolean = false,
    val away: Boolean = false,
) {
    /**
     * The line under its name: a place's path; an item's tags, count and, [withPlace], where it is ("cleaning · ×6 ·
     * Home › Kitchen", "–" for no place). [spoken] is the line as a screen reader says it ("about 3", "not placed").
     */
    fun detail(s: Strings, withPlace: Boolean = true, spoken: Boolean = false): String {
        if (isPlace) return path
        val where = when {
            !withPlace -> null
            path.isEmpty() -> if (spoken) s.notPlaced else NO_PLACE
            away -> s.takenOut.replaceFirstChar(Char::lowercaseChar)
            else -> path
        }
        val many = count?.let { if (spoken) s.countSpoken(it, approx) else countShown(it, approx) }
        return listOfNotNull(tags.ifEmpty { null }, many, where).joinToString(" · ")
    }
}

/** What the ids of a link point to, in their order; one that is gone, or in the trash, is left out. */
internal suspend fun linkTargets(app: AppData, ids: List<String>): List<LinkTarget> {
    if (ids.isEmpty()) return emptyList()
    val inventory = app.inventory
    val places = inventory.places().associateBy { it.id }
    val items = itemTargets(inventory, inventory.items(ids), places, inventory.tags().associateBy { it.id }).associateBy { it.id }
    return ids.mapNotNull { id -> items[id] ?: places[id]?.let { placeTarget(it, places) } }
}

private suspend fun itemTargets(
    inventory: Inventory, items: List<Item>, places: Map<String, Place>, tree: Map<String, Tag>,
): List<LinkTarget> {
    val tags = inventory.tagsOfItems(items.map { it.id })
    return items.map { item ->
        LinkTarget(
            item.id, item.name, isPlace = false, path = item.placeId?.let { placePath(it, places) }.orEmpty(),
            tags = tags[item.id].orEmpty().map { tagPath(it, tree) }.sortedWith(::compareNames).joinToString(", "),
            count = item.count, approx = item.approx, away = item.away,
        )
    }
}

private fun placeTarget(place: Place, places: Map<String, Place>) = LinkTarget(
    place.id, place.name, isPlace = true, path = place.parentId?.let { placePath(it, places) }.orEmpty(), isSite = place.isSite,
)

/** What the undo bar offers after [change] in the field of [row]: nothing when no link the row showed went. */
internal fun linkUndo(change: LinkChange, row: FieldRow): ItemUndo.LinkRemoved? {
    val gone = change.removed.mapTo(HashSet()) { it.value }
    return row.links.firstOrNull { it.id in gone }?.let { ItemUndo.LinkRemoved(change, row.def, it.name) }
}

/** What a page's write of a link is named for: one pick takes the place of the last, of several each is its own. */
internal fun linkWrite(row: FieldRow, targetId: String) =
    if (row.def.multi) "field ${row.def.id} $targetId" else "field ${row.def.id}"

/** The link picker of the page of [ownerId], open for one field at a time; [scope] is the page's. */
internal class Linking(private val app: AppData, private val ownerId: String, private val scope: CoroutineScope) {
    private val _picker = MutableStateFlow<LinkPicker?>(null)
    val picker: StateFlow<LinkPicker?> = _picker.asStateFlow()
    private var reads: Job? = null

    /** Opens the picker for the field [defId]; null closes it. */
    fun show(defId: String?) {
        reads?.cancel()
        reads = null
        _picker.value = defId?.let {
            val job = SupervisorJob(scope.coroutineContext[Job]).also { j -> reads = j }
            LinkPicker(app, ownerId, it, CoroutineScope(scope.coroutineContext + job))
        }
    }
}

/** How a row of the link picker reads: one to pick, or greyed with the reason. */
enum class LinkKind { Target, Linked, Self }

/** A row of the link picker: [depth] its indent in the tree, [label] its name or, found by typing, a place's path. */
data class LinkRow(val target: LinkTarget, val kind: LinkKind, val depth: Int = 0, val label: String = target.name)

/**
 * What the link picker shows. [text] is what is typed, and [shownFor] what the rows are for: with nothing typed
 * [items] are those in the same place and [places] the tree, else what was found. [pick] is the row picked, if any.
 */
data class LinkPickerState(
    val text: String = "",
    val shownFor: String? = null,
    val items: List<LinkRow> = emptyList(),
    val places: List<LinkRow> = emptyList(),
    val pick: String? = null,
) {
    val searched: Boolean get() = !shownFor.isNullOrBlank()

    /** Something was typed and nothing is called that. */
    val nothingFound: Boolean get() = searched && items.isEmpty() && places.isEmpty()
}

/**
 * The picker of a link (fields.md decision 10) for the field [defId] of [ownerId], an item or a place: items are found
 * as Search finds them, places as the move pickers do. It reads for as long as [scope] lasts.
 */
class LinkPicker(private val app: AppData, val ownerId: String, val defId: String, scope: CoroutineScope) {

    private class Data(
        val places: Map<String, Place>, val tree: Map<String, Tag>, val here: List<Item>, val linked: Set<String>,
    )

    private val _state = MutableStateFlow(LinkPickerState())
    val state: StateFlow<LinkPickerState> = _state.asStateFlow()

    init {
        val data = MutableStateFlow<Data?>(null)
        scope.launch {
            app.changes(PLACE_TABLE, ITEM, TAG, ITEM_TAG, FIELD_VALUE).collectLatest { reading { data.value = load() } }
        }
        scope.launch {
            combine(data.filterNotNull(), _state.map { it.text }.distinctUntilChanged()) { d, text -> d to text }
                .collectLatest { (d, text) -> reading { show(d, text) } }
        }
    }

    fun setText(text: String) = _state.update { it.copy(text = text) }

    /** Picks the row of [id]; Link it then links it. */
    fun pick(id: String) = _state.update { it.copy(pick = id) }

    /** The last good rows stay when a read fails; the next change reads again. */
    private suspend fun reading(block: suspend () -> Unit) {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        }
    }

    private suspend fun load(): Data {
        val inventory = app.inventory
        val places = inventory.places().associateBy { it.id }
        val home = if (ownerId in places) ownerId else inventory.getItem(ownerId)?.placeId
        val here = home?.let { inventory.contents(it).items }.orEmpty().filter { it.id != ownerId }
            .sortedWith { a, b -> compareNames(a.name, b.name) }
        val linked = (app.fields.get(ownerId, defId) as? FieldInput.Link)?.ids.orEmpty().toSet()
        return Data(places, inventory.tags().associateBy { it.id }, here, linked)
    }

    private suspend fun show(d: Data, text: String) {
        val inventory = app.inventory
        val found = if (text.isBlank()) d.here
        else inventory.search(SearchQuery(text), d.tree.values.toList(), d.places.values.toList())
        val items = itemTargets(inventory, found, d.places, d.tree).map { LinkRow(it, kindOf(it.id, d)) }
        val places = placeTree(d.places, text) { MoveKind.Target }
            .map { LinkRow(placeTarget(it.place, d.places), kindOf(it.place.id, d), it.depth, it.label) }
        _state.update { s ->
            // As in the move pickers: a pick that is off the list, or greyed since, is no pick.
            val pick = s.pick?.takeIf { id -> (items + places).any { it.target.id == id && it.kind == LinkKind.Target } }
            s.copy(shownFor = text, items = items, places = places, pick = pick)
        }
    }

    private fun kindOf(id: String, d: Data) = when (id) {
        ownerId -> LinkKind.Self
        in d.linked -> LinkKind.Linked
        else -> LinkKind.Target
    }
}
