package com.hazia.chatelaine.data

import kotlin.test.Test
import kotlin.test.assertEquals

/** [sortedByName] keeps exactly the order [byName] gave before keys were made once per row (Task 18). */
class NameOrderTest {

    private data class Row(val name: String, val id: String)

    /** Accents, case, digit runs with and without leading zeros, other scripts' digits, a name whose lower case is longer. */
    private val names = listOf(
        "Box 10", "box 2", "Box 1", "box 02", "Box 2b", "box 002", "box 0", "box 00", "box", "Box ", " box",
        "A10", "a2", "A1", "a01", "Thimble", "thimble", "THIMBLE",
        "Forbici", "Èlica", "elica", "Elica", "ditale", "Àncora", "ancora", "perché", "perchi", "perche", "PERCHÉ", "perchè",
        "pin 100", "pin 9", "pin", "pin 9a", "pin 09", "99999999999999999999 pins", "1 pin", "pin9", "pin 9 9", "pin 99",
        "İzmir", "izmir", "ı", "ß", "ss", "Ñandú", "nandu", "œuf", "oeuf", "Zip", "zip", "", " ", "-", "_", "0", "00",
        "box ٣", "box 3", "box ٠٣", "box ١٠", "x²", "x2", "½", "ﬁle", "file",
    )

    private val rows = names.flatMapIndexed { i, n -> listOf(Row(n, "id%03d".format(i)), Row(n, "id%03d".format(500 - i))) }

    @Test
    fun keyedSortGivesTheOrderOfTheOldComparison() {
        val old = Comparator<Row> { a, b -> oldCompareNames(a.name, b.name).let { if (it != 0) it else a.id.compareTo(b.id) } }
        val expected = rows.sortedWith(old)
        repeat(20) { seed ->
            val shuffled = rows.shuffled(java.util.Random(seed.toLong()))
            assertEquals(expected, shuffled.sortedByName({ it.name }, { it.id }), "keyed sort, shuffle $seed")
            assertEquals(expected, shuffled.sortedWith(byName { it.name to it.id }), "comparator, shuffle $seed")
        }
    }

    @Test
    fun everyPairComparesWithTheOldSign() {
        for (a in names) for (b in names) {
            val want = Integer.signum(oldCompareNames(a, b))
            assertEquals(want, Integer.signum(compareNames(a, b)), "compareNames(\"$a\", \"$b\")")
            assertEquals(want, Integer.signum(NameKey(a).compareTo(NameKey(b))), "NameKey(\"$a\") vs \"$b\"")
        }
    }

    /** compareNames as it was before Task 18's keys, kept verbatim as the reference. */
    private fun oldCompareNames(a: String, b: String): Int {
        val x = a.lowercase()
        val y = b.lowercase()
        var i = 0
        var j = 0
        var accent = 0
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
                val p = oldPlainLetter(x[i])
                val q = oldPlainLetter(y[j])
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

    private fun oldPlainLetter(c: Char): Char =
        "àáâãäåçèéêëìíîïñòóôõöùúûüýÿ".indexOf(c).let { if (it < 0) c else "aaaaaaceeeeiiiinooooouuuuyy"[it] }
}
