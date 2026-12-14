package com.hazia.chatelaine.data

/**
 * What the search screen asks for. [text] is split into words ([searchWords]); each word must match the item's name, one
 * of its tags (or a tag above it) or a place on its place path, case and accents ignored; blank means no text condition. Every id in [tagIds] must be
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
 * Whether two item names are the same, as Quick add's same-name note reads them: case folded (accented letters too),
 * outer spaces ignored, accents kept. "pins " and "Pins" are; "perché" and "perche" are not, though Search's text
 * match ([foldForSearch]) finds both.
 */
fun sameItemName(a: String, b: String): Boolean = a.trim().equals(b.trim(), ignoreCase = true)

/**
 * The order names are listed in: case ignored, a common accented letter read as its plain letter ("Èlica" among the
 * E's), and a run of digits 0-9 compared by its value, so "box 2" comes before "box 10". Names equal but for accents put
 * the plain letter first ("perche", then "perché"), then those equal but for leading zeros put fewer zeros first
 * ("box 2", then "box 02"); names equal but for case compare as 0, so a caller breaks the tie (by id).
 */
fun compareNames(a: String, b: String): Int = compareLowered(a.lowercase(), b.lowercase())

/**
 * A name made ready for [compareNames]'s order once: a sort of many rows makes one key per row instead of lowering
 * both names' case at every comparison. Compares exactly as [compareNames] compares the names.
 */
class NameKey(name: String) : Comparable<NameKey> {
    private val lowered = name.lowercase()
    override fun compareTo(other: NameKey): Int = compareLowered(lowered, other.lowered)
}

/** [compareNames] of two names already in lower case. */
private fun compareLowered(x: String, y: String): Int {
    var i = 0
    var j = 0
    var accent = 0
    var zeros = 0
    while (i < x.length && j < y.length) {
        if (isDigit(x[i]) && isDigit(y[j])) {
            val si = i
            val sj = j
            while (i < x.length && isDigit(x[i])) i++
            while (j < y.length && isDigit(y[j])) j++
            // The runs' values: lengths without leading zeros, then digit by digit, read in place.
            var p = si
            var q = sj
            while (p < i && x[p] == '0') p++
            while (q < j && y[q] == '0') q++
            if (i - p != j - q) return (i - p) - (j - q)
            while (p < i) {
                if (x[p] != y[q]) return x[p] - y[q]
                p++
                q++
            }
            if (zeros == 0) zeros = (i - si) - (j - sj)
        } else if (x[i] == y[j]) {
            i++
            j++
        } else {
            val p = plainLetter(x[i])
            val q = plainLetter(y[j])
            if (p != q) return p.compareTo(q)
            if (accent == 0 && x[i] != y[j]) accent = x[i].compareTo(y[j])
            i++
            j++
        }
    }
    val rest = (x.length - i) - (y.length - j)
    return when {
        rest != 0 -> rest
        accent != 0 -> accent
        else -> zeros
    }
}

/**
 * Only ASCII '0'..'9' make a digit run. Other scripts' digits ("３", "٣") compare as characters: taken into runs, they
 * made the order cyclic ("３" < "55" < "a" < "３"), and a sort may throw on a comparison that is not transitive.
 */
private fun isDigit(c: Char): Boolean = c in '0'..'9'

private const val ACCENTED = "àáâãäåçèéêëìíîïñòóôõöùúûüýÿ"
private const val PLAIN = "aaaaaaceeeeiiiinooooouuuuyy"

/** A lower-case letter with a common Latin accent as its plain letter ("è" as "e"); any other character as it is. */
private fun plainLetter(c: Char): Char =
    if (c < ACCENTED[0]) c else ACCENTED.indexOf(c).let { if (it < 0) c else PLAIN[it] }

/** [text] as Search matches it: lower case, a common accented letter as its plain letter ("Café" as "cafe"). */
fun foldForSearch(text: String): String {
    val lowered = text.lowercase()
    val out = StringBuilder(lowered.length)
    for (c in lowered) out.append(plainLetter(c))
    return out.toString()
}

/** The words of a search's text, each folded as [foldForSearch] folds it; none for blank text. */
fun searchWords(text: String): List<String> =
    foldForSearch(text).split(' ', '\t', '\n').filter { it.isNotEmpty() }.distinct()

/** [compareNames] as a comparator, for names themselves. */
fun nameOrder(): Comparator<String> = Comparator(::compareNames)

/** Rows by name as [compareNames] orders names, then by id; [key] gives each row's name and id. */
fun <T> byName(key: (T) -> Pair<String, String>): Comparator<T> = Comparator { a, b ->
    val (an, ai) = key(a)
    val (bn, bi) = key(b)
    compareNames(an, bn).let { if (it != 0) it else ai.compareTo(bi) }
}

/**
 * These rows in [byName]'s order, each row's name made a [NameKey] once rather than read again at every comparison:
 * the same order, for a list long enough that the comparisons cost (Search's results).
 */
fun <T> Iterable<T>.sortedByName(name: (T) -> String, id: (T) -> String): List<T> {
    val keyed = map { Keyed(NameKey(name(it)), id(it), it) }.toMutableList()
    keyed.sortWith { a, b -> a.key.compareTo(b.key).let { if (it != 0) it else a.id.compareTo(b.id) } }
    return keyed.map { it.row }
}

private class Keyed<T>(val key: NameKey, val id: String, val row: T)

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
