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
 * The order names are listed in: case ignored, and a run of digits compared by its value, so "box 2" comes before
 * "box 10". Names equal but for leading zeros put fewer zeros first ("box 2", then "box 02"); names equal but for case
 * compare as 0, so a caller breaks the tie (by id).
 */
fun compareNames(a: String, b: String): Int {
    val x = a.lowercase()
    val y = b.lowercase()
    var i = 0
    var j = 0
    var zeros = 0
    while (i < x.length && j < y.length) {
        if (x[i].isDigit() && y[j].isDigit()) {
            val si = i
            val sj = j
            while (i < x.length && x[i].isDigit()) i++
            while (j < y.length && y[j].isDigit()) j++
            val p = x.substring(si, i).trimStart('0')
            val q = y.substring(sj, j).trimStart('0')
            if (p.length != q.length) return p.length - q.length
            val c = p.compareTo(q)
            if (c != 0) return c
            if (zeros == 0) zeros = (i - si) - (j - sj)
        } else {
            if (x[i] != y[j]) return x[i].compareTo(y[j])
            i++
            j++
        }
    }
    val rest = (x.length - i) - (y.length - j)
    return if (rest != 0) rest else zeros
}

/** [compareNames] as a comparator, for names themselves. */
fun nameOrder(): Comparator<String> = Comparator(::compareNames)

/** Rows by name as [compareNames] orders names, then by id; [key] gives each row's name and id. */
fun <T> byName(key: (T) -> Pair<String, String>): Comparator<T> = Comparator { a, b ->
    val (an, ai) = key(a)
    val (bn, bi) = key(b)
    compareNames(an, bn).let { if (it != 0) it else ai.compareTo(bi) }
}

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
