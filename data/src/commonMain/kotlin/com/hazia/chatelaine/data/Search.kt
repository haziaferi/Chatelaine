package com.hazia.chatelaine.data

/**
 * What the search screen asks for. [text] is trimmed; blank means no text condition. Every id in [tagIds] must be
 * matched, by the tag itself or by one of its sub-tags. [unplacedOnly] keeps the items that have no place and are not away.
 */
data class SearchQuery(
    val text: String = "",
    val tagIds: Set<String> = emptySet(),
    val unplacedOnly: Boolean = false,
)

/** A tag with how many of some items carry it. */
data class TagCount(val tag: Tag, val items: Int)

/**
 * Whether two item names are the same as Search reads them: the same case folding as its text match (accented
 * letters too), outer spaces ignored. "pins " and "Pins" are; "perché" and "perche" are not.
 */
fun sameItemName(a: String, b: String): Boolean = a.trim().equals(b.trim(), ignoreCase = true)

/**
 * Those of [itemIds] whose name another of [items] also has, as [sameItemName] compares names; an id not among
 * [items] is left out. Pure: the caller reads [items] once (Quick add's rows come from the same read).
 */
fun withSharedName(items: List<Item>, itemIds: Collection<String>): Set<String> {
    if (itemIds.isEmpty()) return emptySet()
    val asked = itemIds.toSet()
    return items.filter { mine ->
        mine.id in asked && items.any { other -> other.id != mine.id && sameItemName(other.name, mine.name) }
    }.mapTo(HashSet()) { it.id }
}
