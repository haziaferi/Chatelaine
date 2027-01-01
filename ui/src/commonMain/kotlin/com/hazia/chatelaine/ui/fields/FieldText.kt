package com.hazia.chatelaine.ui.fields

import com.hazia.chatelaine.data.FieldDef
import com.hazia.chatelaine.data.FieldInput
import com.hazia.chatelaine.data.FieldOption
import com.hazia.chatelaine.data.FieldType
import com.hazia.chatelaine.data.Presets
import com.hazia.chatelaine.data.compareNames
import com.hazia.chatelaine.ui.i18n.AppLanguage
import com.hazia.chatelaine.ui.i18n.Strings
import com.hazia.chatelaine.ui.i18n.stringsFor
import kotlin.math.abs
import kotlin.math.floor

// How a custom field's name and value read, and how what is typed is read back, in the interface's language (R82, R109).

/** A name as a heading or a pick reads it: its first letter up ("Expiry date"). */
internal fun fieldName(name: String): String = name.replaceFirstChar { it.titlecase() }

/**
 * A field's name as every screen reads it, its first letter up. A preset that still has the name the app gave it reads
 * in the interface's language (R82), as the default tag kinds do; one the person renamed reads as they wrote it.
 */
internal fun fieldName(def: FieldDef, s: Strings): String = fieldName(builtInName(def, s) ?: def.name)

/** The name the field's own box holds, to edit: a built-in one as shown, any other as stored. */
internal fun nameToEdit(def: FieldDef, s: Strings): String = builtInName(def, s)?.let(::fieldName) ?: def.name

private fun builtInName(def: FieldDef, s: Strings): String? {
    val preset = Presets.of(def.presetModule, def.presetKey)?.takeIf { it.name == def.name } ?: return null
    return s.presetName(preset.key) ?: preset.name
}

/** What a preset is called: its stored name and its name in every language. */
internal fun presetNames(key: String, stored: String): List<String> =
    AppLanguage.entries.mapNotNull { stringsFor(it).presetName(key) } + stored

/**
 * The field of [defs], other than [exceptId], that is called [name], case and outer spaces aside: as stored or, while
 * it keeps its built-in name, in either language, so that no two fields read the same after a change of language.
 */
internal fun fieldCalled(defs: List<FieldDef>, name: String, exceptId: String? = null): FieldDef? = defs.firstOrNull { def ->
    val key = def.presetKey?.takeIf { Presets.of(def.presetModule, it)?.name == def.name }
    val names = if (key == null) listOf(def.name) else presetNames(key, def.name)
    def.id != exceptId && names.any { it.trim().equals(name.trim(), ignoreCase = true) }
}

/** [rows] by the name each one's field shows in [s]'s language. */
internal fun <T> byFieldName(rows: List<T>, s: Strings, def: (T) -> FieldDef): List<T> =
    rows.sortedWith { a, b -> compareNames(fieldName(def(a), s), fieldName(def(b), s)) }

/**
 * A field's value as its row reads it. A number has the language's decimal mark and its unit's name; a date the
 * language's form, month and year alone where the field asks for that or no day was given; a choice list its picks.
 */
internal fun shown(def: FieldDef, value: FieldInput?, options: List<FieldOption>, s: Strings): String = when (value) {
    null -> ""
    is FieldInput.Text -> value.s
    is FieldInput.Number -> {
        val unit = value.unit ?: def.unit
        val n = plainDigits(value.n).replace('.', s.decimalMark)
        if (unit == null) n else "$n ${s.unitName(unit, one = value.n == 1.0)}"
    }
    is FieldInput.Date -> s.fieldDate(value.day.takeIf { !def.monthYear }, value.month, value.year)
    is FieldInput.Check -> if (value.on) "✓" else ""
    is FieldInput.Web -> value.url
    is FieldInput.Choice -> options.filter { it.id in value.optionIds }.joinToString(", ") { it.name }
    is FieldInput.Link -> value.ids.size.toString()
}

/** [n] in digits with a dot, never with an exponent ("12345678.5", where `toString` gives "1.23456785E7"). */
private fun plainDigits(n: Double): String {
    if (n == floor(n) && abs(n) < 1e15) return n.toLong().toString()
    val text = n.toString()
    val e = text.indexOf('E')
    if (e < 0) return text
    val sign = if (text.startsWith('-')) "-" else ""
    val mantissa = text.substring(sign.length, e)
    val whole = mantissa.substringBefore('.')
    val part = mantissa.substringAfter('.', "").trimEnd('0')
    val digits = whole + part
    val point = whole.length + text.substring(e + 1).toInt()
    return sign + when {
        point <= 0 -> "0." + "0".repeat(-point) + digits
        point >= digits.length -> digits.padEnd(point, '0')
        else -> digits.substring(0, point) + "." + digits.substring(point)
    }
}

/**
 * What a typed field's text saves as; null when it does not read as the field's type. All that [shown] writes reads
 * back. No text, or a number's unit left alone, is [FieldInput.EMPTIED]. [held] is the value there now: its unit is
 * read too, when the field's has changed since.
 */
internal fun parse(def: FieldDef, text: String, s: Strings, held: FieldInput? = null): FieldInput? = when (def.type) {
    FieldType.TEXT -> FieldInput.Text(text)
    FieldType.NUMBER, FieldType.DATE, FieldType.WEB_LINK -> if (text.isBlank()) FieldInput.EMPTIED else read(def, text, s, held)
    else -> null
}

private fun read(def: FieldDef, text: String, s: Strings, held: FieldInput?): FieldInput? = when (def.type) {
    FieldType.NUMBER -> readAmount(text.trim(), def.unit, (held as? FieldInput.Number)?.unit, s)
    FieldType.DATE -> readDate(text)?.let { if (def.monthYear) it.copy(day = null) else it }
    FieldType.WEB_LINK -> FieldInput.Web(text.trim())
    else -> null
}

/** A number, alone (it takes the field's [unit]) or followed by [unit] or [heldUnit], in either language. */
private fun readAmount(text: String, unit: String?, heldUnit: String?, s: Strings): FieldInput? {
    val names = listOfNotNull(unit, heldUnit).distinct().flatMap { u ->
        AppLanguage.entries.flatMap { l -> stringsFor(l).let { listOf(u, it.unitName(u, true), it.unitName(u, false)) } }
            .distinct().map { it to u }
    }.sortedByDescending { it.first.length }
    val named = names.firstOrNull { (name, _) -> text.endsWith(name, ignoreCase = true) }
    val digits = if (named == null) text else text.dropLast(named.first.length)
    if (digits.isBlank()) return FieldInput.EMPTIED
    return readNumber(digits, s.decimalMark)?.let { FieldInput.Number(it, named?.second ?: unit) }
}

private val SPACED_THOUSANDS = Regex("""\d{1,3}([\s\u00A0\u202F]\d{3})+([.,]\d*)?""")
/** How many digits, zeros at the ends aside, a number is sure to keep, as it is stored as a Double. Some keep more. */
private const val EXACT_DIGITS = 15

private val NUMBER_SPACE = Regex("""[\s\u00A0\u202F]""")

/**
 * A number as people of the language with the decimal mark [decimal] write it. The other mark splits thousands where
 * the groups are right ("1.500" is 1500 in Italian, "1,500" in English) and is a decimal mark where they are not
 * ("1.5" in Italian). With both marks, the last one is the decimal mark. One with more digits than a value keeps
 * is not taken: it would be saved as another number.
 */
private fun readNumber(text: String, decimal: Char): Double? {
    val trimmed = text.trim()
    val negative = trimmed.startsWith('-') || trimmed.startsWith('−')
    var t = if (negative) trimmed.drop(1) else trimmed.removePrefix("+")
    if (SPACED_THOUSANDS.matches(t)) t = t.replace(NUMBER_SPACE, "")
    if (t.none { it in '0'..'9' } || t.any { it !in '0'..'9' && it != '.' && it != ',' }) return null
    val marks = t.filter { it == '.' || it == ',' }.toSet()
    val point: Char? = when {
        marks.isEmpty() -> null
        marks.size == 2 -> t.last { it in marks }
        marks.single() == decimal && t.count { it == decimal } == 1 -> decimal
        grouped(t, marks.single()) -> null
        else -> marks.single()
    }
    val whole = if (point == null) t else t.substringBefore(point)
    val part = if (point == null) "" else t.substringAfter(point)
    val group = whole.firstOrNull { it == '.' || it == ',' }
    if (part.any { it !in '0'..'9' } || (group != null && !grouped(whole, group))) return null
    val digits = whole.filter { it in '0'..'9' }
    val n = "${digits.ifEmpty { "0" }}.${part.ifEmpty { "0" }}".toDouble()
    if (!n.isFinite()) return null
    if ((digits + part).trim('0').length > EXACT_DIGITS) {
        val kept = plainDigits(n)
        if (kept.substringBefore('.') != digits.trimStart('0').ifEmpty { "0" }) return null
        if (kept.substringAfter('.', "").trimEnd('0') != part.trimEnd('0')) return null
    }
    return if (negative) -n else n
}

/** Whether [mark] splits [text] into thousands: one to three digits, not a zero first, then groups of three. */
private fun grouped(text: String, mark: Char): Boolean {
    val groups = text.split(mark)
    return groups.size > 1 && groups.all { g -> g.all { it in '0'..'9' } } && !text.startsWith('0') &&
        groups[0].length in 1..3 && groups.drop(1).all { it.length == 3 }
}

/** The month names a date is read with, in both languages: three letters or more of one ("mar", "marzo", "Sept"). */
private val MONTHS = listOf(
    listOf(
        "january", "february", "march", "april", "may", "june",
        "july", "august", "september", "october", "november", "december",
    ),
    listOf(
        "gennaio", "febbraio", "marzo", "aprile", "maggio", "giugno",
        "luglio", "agosto", "settembre", "ottobre", "novembre", "dicembre",
    ),
)

private val DATE_GAPS = Regex("""[\s\u00A0\u202F/.,\-–°º]+""")

/** The first year a date takes: a year is written with its four digits, or with two after a day and a month. */
private const val FIRST_YEAR = 1000

/** The century a year of two digits is of (fields.md decision 11). */
private const val CENTURY = 2000

/** The first year read from digits alone: "20101203", with the year first, would else be the 20th of October 1203. */
private const val FIRST_YEAR_DIGITS = 1900

/**
 * A date as people write it: day first ("31/3/2027", "31.03.27", "31 mar 2027"), a month and year ("3/2027",
 * "Mar 2027"), year first ("2027-03-31"), or digits alone, as a keyboard without a / gives ("31032027", "032027").
 */
private fun readDate(text: String): FieldInput.Date? {
    val t = text.trim().lowercase()
    if (t.length in listOf(6, 8) && t.all { it in '0'..'9' }) {
        // Six are a month and a year. Year first is not read of six: a day, a month and a year of two digits look the same.
        if (t.length == 6) return dateOf(listOf(t.take(2), t.drop(2)), FIRST_YEAR_DIGITS)
        return dateOf(listOf(t.take(2), t.substring(2, 4), t.drop(4)), FIRST_YEAR_DIGITS)
            ?: dateOf(listOf(t.take(4), t.substring(4, 6), t.drop(6)), FIRST_YEAR_DIGITS)
    }
    return dateOf(t.split(DATE_GAPS).filter { it.isNotEmpty() }, FIRST_YEAR)
}

/** Whether [text] is a date whose year has two digits so far: while typing goes on it may be half of one of four. */
internal fun yearMayGoOn(text: String): Boolean =
    text.trim().split(DATE_GAPS).filter { it.isNotEmpty() }.let { it.size == 3 && it[0].length != 4 && it[2].length == 2 }

private fun dateOf(parts: List<String>, firstYear: Int): FieldInput.Date? {
    if (parts.size !in 2..3) return null
    val (year, month, day) = when {
        parts[0].length == 4 && parts[0].all { it in '0'..'9' } -> Triple(parts[0], parts[1], parts.getOrNull(2))
        parts.size == 2 -> Triple(parts[1], parts[0], null)
        monthNamed(parts[0]) != null -> Triple(parts[2], parts[0], parts[1])
        else -> Triple(parts[2], parts[1], parts[0])
    }
    val written = year.takeIf { y -> y.all { it in '0'..'9' } }?.toIntOrNull() ?: return null
    val y = when {
        year.length == 4 && written >= firstYear -> written
        year.length == 2 && day != null -> CENTURY + written
        else -> return null
    }
    val m = monthNamed(month) ?: month.toIntOrNull() ?: return null
    val d = if (day == null) null else day.toIntOrNull() ?: return null
    return runCatching { FieldInput.Date(y, m, d) }.getOrNull()
}

/** The month, from 1, that [word] names in either language; null when it names none. */
private fun monthNamed(word: String): Int? {
    if (word.length < 3) return null
    return MONTHS.firstNotNullOfOrNull { names -> names.indexOfFirst { it.startsWith(word) }.takeIf { it >= 0 } }?.plus(1)
}

private val SCHEME = Regex("""^([A-Za-z][A-Za-z0-9+.\-]*):(?!\d)""")

/**
 * The address a web link field's text opens in the browser (R44): one that starts with http or https as it is, one
 * with no scheme ("example.org/manual") with https before it. Null for anything else: only web pages open from here.
 * What the system refuses in an address and browsers let through is written as they send it ([encoded]).
 */
internal fun webAddress(text: String): String? {
    val t = text.trim()
    if (t.isEmpty() || t.any { it.isWhitespace() }) return null
    val scheme = SCHEME.find(t)?.groupValues?.get(1)?.lowercase()
    val rest = when (scheme) {
        null -> t
        "http", "https" -> t.substringAfter("://", "")
        else -> return null
    }
    val host = rest.substringBefore('/').substringBefore('?').substringBefore('#')
    if (host.isEmpty() || (scheme == null && '.' !in host)) return null
    return "${scheme ?: "https"}://$host${encoded(rest.drop(host.length))}"
}

/** Characters [java.net.URI] takes nowhere in an address; it takes [ and ] only after the path. */
private const val NOT_IN_ADDRESS = "|{}^`\"<>\\"

/** An address's path, query and fragment with what it must not hold as %XX: a % that starts no code, a second #. */
private fun encoded(tail: String): String = buildString {
    var inPath = true
    var inFragment = false
    tail.forEachIndexed { i, c ->
        val code = c == '%' && tail.length > i + 2 && (1..2).all { tail[i + it].digitToIntOrNull(16) != null }
        val refused = c in NOT_IN_ADDRESS || (c == '%' && !code) || (c == '#' && inFragment) || (inPath && (c == '[' || c == ']'))
        if (refused) append('%').append(c.code.toString(16).uppercase()) else append(c)
        if (c == '?' || c == '#') inPath = false
        if (c == '#') inFragment = true
    }
}
