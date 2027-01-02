package com.hazia.chatelaine.ui.fields

import com.hazia.chatelaine.data.FieldDef
import com.hazia.chatelaine.data.FieldInput
import com.hazia.chatelaine.data.FieldOption
import com.hazia.chatelaine.data.FieldType
import com.hazia.chatelaine.data.Presets
import com.hazia.chatelaine.ui.i18n.EnStrings
import com.hazia.chatelaine.ui.i18n.ItStrings
import com.hazia.chatelaine.ui.i18n.Strings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** How a field's name and value read and are read back, in each language (R44, R82, R109). */
class FieldTextTest {

    private fun def(type: FieldType, unit: String? = null, monthYear: Boolean = false, name: String = "f") =
        FieldDef("f", name, type, unit, multi = false, presetModule = null, presetKey = null, hidden = false, monthYear = monthYear)

    private fun preset(module: String, key: String, name: String? = null): FieldDef {
        val p = requireNotNull(Presets.of(module, key))
        return FieldDef(key, name ?: p.name, p.type, p.unit, p.multi, p.module, p.key, hidden = false)
    }

    private val both: List<Strings> = listOf(ItStrings, EnStrings)
    private val date = def(FieldType.DATE)
    private val monthYear = def(FieldType.DATE, monthYear = true)
    private val number = def(FieldType.NUMBER)

    @Test
    fun aDateReadsInTheInterfaceLanguage() {
        val day = FieldInput.Date(2027, 3, 31)
        assertEquals("31/03/2027", shown(date, day, emptyList(), ItStrings))
        assertEquals("31 Mar 2027", shown(date, day, emptyList(), EnStrings))
        val month = FieldInput.Date(2027, 3, null)
        assertEquals("03/2027", shown(date, month, emptyList(), ItStrings))
        assertEquals("Mar 2027", shown(date, month, emptyList(), EnStrings))
    }

    /** "Month and year" (fields.md decision 3) shows and keeps no day, also of a date saved with one. */
    @Test
    fun monthAndYearLeavesTheDayOut() {
        assertEquals("03/2027", shown(monthYear, FieldInput.Date(2027, 3, 31), emptyList(), ItStrings))
        assertEquals("Mar 2027", shown(monthYear, FieldInput.Date(2027, 3, 31), emptyList(), EnStrings))
        for (s in both) assertEquals(FieldInput.Date(2027, 3, null), parse(monthYear, "31/03/2027", s))
    }

    @Test
    fun aDateIsReadAsPeopleWriteIt() {
        val day = FieldInput.Date(2027, 3, 31)
        val asDay = listOf(
            "31/03/2027", "31/3/2027", "31.3.2027", "31-3-2027", "31 3 2027", " 31/03/2027 ", "31 mar 2027", "31 marzo 2027",
            "31 March 2027", "March 31, 2027", "31032027", "2027-03-31", "2027/3/31", "20270331",
        )
        val month = FieldInput.Date(2027, 3, null)
        val asMonth = listOf("3/2027", "03/2027", "03.2027", "3 2027", "mar 2027", "Marzo 2027", "032027", "2027-03")
        for (s in both) {
            for (text in asDay) assertEquals(day, parse(date, text, s), text)
            for (text in asMonth) assertEquals(month, parse(date, text, s), text)
        }
    }

    /** fields.md decision 11: a year of two digits, after a day and a month, is of this century; a month alone needs four. */
    @Test
    fun aYearOfTwoDigitsAfterADayAndAMonth() {
        val day = FieldInput.Date(2027, 3, 31)
        val asDay = listOf(
            "31/3/27", "31/03/27", "31.3.27", "31-3-27", "31 3 27", " 31/3/27 ", "31 mar 27", "31 marzo 27", "31 March 27",
            "March 31, 27", "31-mar-27",
        )
        for (s in both) {
            for (text in asDay) {
                assertEquals(day, parse(date, text, s), text)
                assertEquals(day.copy(day = null), parse(monthYear, text, s), text)
            }
            assertEquals(FieldInput.Date(2098, 5, 12), parse(date, "12/5/98", s))
            assertEquals(FieldInput.Date(2000, 5, 12), parse(date, "12/5/00", s))
            for (text in listOf("3/27", "mar 27", "03 27", "310327", "0327", "31/2/27", "31/3/7", "31/3/+7", "31/3/027")) {
                assertNull(parse(date, text, s), text)
            }
        }
    }

    /** No text empties the field, and so does a number's unit left alone; a text field holds what is typed. */
    @Test
    fun noTextIsEmptied() {
        val weight = number.copy(unit = "kg")
        for (s in both) {
            for (text in listOf("", "  ")) for (def in listOf(date, monthYear, weight, weight.copy(type = FieldType.WEB_LINK, unit = null))) {
                assertEquals(FieldInput.EMPTIED, parse(def, text, s), "${def.type} «$text»")
            }
            assertEquals(FieldInput.EMPTIED, parse(weight, " kg", s))
            assertEquals(FieldInput.EMPTIED, parse(weight, "g", s, FieldInput.Number(5.0, "g")))
            assertNull(parse(weight, "- kg", s))
            assertNull(parse(weight, "lb", s))
        }
    }

    /** Nothing is guessed: a day there is not, a day and a month with no year, a time. */
    @Test
    fun whatIsNoDateIsRefused() {
        for (s in both) for (text in listOf("soon", "31/02/2027", "31/13/2027", "31/3", "2027", "12:30", "1/2/3/2027", "250612", "311210", "202703", "1/3/0027")) {
            assertNull(parse(date, text, s), text)
        }
    }

    /** The mark that is not the language's decimal one splits thousands, where the groups are right. */
    @Test
    fun aNumberIsReadAsItsLanguageWritesIt() {
        fun read(text: String, s: Strings) = (parse(number, text, s) as? FieldInput.Number)?.n
        assertEquals(1500.0, read("1.500", ItStrings))
        assertEquals(1500.0, read("1,500", EnStrings))
        assertEquals(1.5, read("1,500", ItStrings))
        assertEquals(1.5, read("1.500", EnStrings))
        for (s in both) {
            assertEquals(1.5, read("1,5", s))
            assertEquals(1.5, read("1.5", s))
            assertEquals(1234567.5, read("1.234.567,5", s))
            assertEquals(1234567.5, read("1,234,567.5", s))
            assertEquals(12500.0, read("12 500", s))
            assertEquals(-3.0, read("-3", s))
            assertEquals(0.125, read("0.125", s))
            assertEquals(0.125, read("0,125", s))
            for (text in listOf("", "lots", "1.2.3", "1,5,", "12a", ".", "1e5", "NaN")) assertNull(read(text, s), text)
        }
    }

    @Test
    fun aUnitReadsInTheInterfaceLanguageAndInTheSingular() {
        val pieces = def(FieldType.NUMBER, unit = "pieces")
        fun read(n: Double, s: Strings, d: FieldDef = pieces) = shown(d, FieldInput.Number(n, d.unit), emptyList(), s)
        assertEquals("1 pezzo", read(1.0, ItStrings))
        assertEquals("2 pezzi", read(2.0, ItStrings))
        assertEquals("1 piece", read(1.0, EnStrings))
        assertEquals("2 pieces", read(2.0, EnStrings))
        assertEquals("12,5 g", read(12.5, ItStrings, def(FieldType.NUMBER, unit = "g")))
        assertEquals("12.5 g", read(12.5, EnStrings, def(FieldType.NUMBER, unit = "g")))
        // Typed in either language, with or without it, in any case.
        for (s in both) for (text in listOf("3", "3 pezzi", "3 pieces", "3pezzi", "3 Pieces")) {
            assertEquals(FieldInput.Number(3.0, "pieces"), parse(pieces, text, s), text)
        }
    }

    /** A number with more digits than a value holds is not taken, where it would be saved as another number. */
    @Test
    fun aNumberTooLongToKeepIsNotTaken() {
        val number = def(FieldType.NUMBER)
        for (s in both) {
            for (text in listOf("8939012345678901234", "-9007199254740993", "0,12345678901234567890")) {
                assertNull(parse(number, text, s), text)
            }
            // Some of 16 digits it does hold.
            assertEquals(FieldInput.Number(1234567890123456.0, null), parse(number, "1234567890123456", s))
            assertEquals(FieldInput.Number(-0.1234567890123456, null), parse(number, "-0,1234567890123456", s))
            assertEquals(FieldInput.Number(0.30000000000000004, null), parse(number, "0,30000000000000004", s))
            assertEquals(FieldInput.Number(0.00012, null), parse(number, "0,000120000000000000000", s))
            assertEquals(FieldInput.Number(5e18, null), parse(number, "0005000000000000000000", s))
        }
    }

    /** What a row shows, edited to the same text, saves the same value: leaving a field never changes it. */
    @Test
    fun allThatIsShownReadsBack() {
        val numbers = listOf(0.0, 1.0, -1.0, 1.5, 0.125, 999.0, 1000.0, 1234.0, 1234.5, 12345678.5, 0.0001, 1234567.0, 1.125, 1e15, 3e20)
        for (s in both) {
            for (unit in listOf(null, "g", "pieces", "packs", "months", "m2")) for (n in numbers) {
                val d = def(FieldType.NUMBER, unit = unit)
                val value = FieldInput.Number(n, unit)
                val text = shown(d, value, emptyList(), s)
                assertEquals(value, parse(d, text, s, value), text)
            }
            for (year in listOf(1850, 2027)) for (month in 1..12) for (day in listOf(null, 1, 28)) {
                val value = FieldInput.Date(year, month, day)
                val text = shown(date, value, emptyList(), s)
                assertEquals(value, parse(date, text, s, value), text)
            }
        }
    }

    /** A value saved before the field's unit changed keeps the unit it has. */
    @Test
    fun aValueKeepsTheUnitItWasSavedWith() {
        val now = def(FieldType.NUMBER, unit = "kg")
        val held = FieldInput.Number(500.0, "g")
        for (s in both) {
            assertEquals("500 g", shown(now, held, emptyList(), s))
            assertEquals(held, parse(now, "500 g", s, held))
            assertEquals(FieldInput.Number(2.0, "kg"), parse(now, "2", s, held))
        }
    }

    /** A choice list reads as its picks, not as how many there are. */
    @Test
    fun aChoiceListReadsAsItsPicks() {
        val d = def(FieldType.CHOICE)
        val options = listOf(FieldOption("a", "Top"), FieldOption("b", "Middle"), FieldOption("c", "Bottom"))
        assertEquals("Top, Bottom", shown(d, FieldInput.Choice(listOf("c", "a")), options, EnStrings))
    }

    @Test
    fun aPresetReadsInTheInterfaceLanguageUntilItIsRenamed() {
        val expiry = preset(Presets.INVENTORY, "expiry_date")
        assertEquals("Data di scadenza", fieldName(expiry, ItStrings))
        assertEquals("Expiry date", fieldName(expiry, EnStrings))
        assertEquals("Marca", fieldName(preset(Presets.READY, "brand"), ItStrings))
        val renamed = preset(Presets.INVENTORY, "expiry_date", name = "best before")
        for (s in both) assertEquals("Best before", fieldName(renamed, s))
        // A field of the person's own is never translated.
        assertEquals("Expiry date", fieldName(def(FieldType.DATE, name = "expiry date"), ItStrings))
    }

    /** A name is taken in both languages, so that two fields never read the same after a change of language. */
    @Test
    fun aPresetsNameIsTakenInBothLanguages() {
        val expiry = preset(Presets.INVENTORY, "expiry_date")
        assertEquals(expiry, fieldCalled(listOf(expiry), " data di SCADENZA "))
        assertEquals(expiry, fieldCalled(listOf(expiry), "expiry date"))
        assertNull(fieldCalled(listOf(expiry), "expiry date", exceptId = expiry.id))
        val renamed = expiry.copy(name = "best before")
        assertNull(fieldCalled(listOf(renamed), "data di scadenza"))
    }

    /** Only web pages open from a web link field (R44). */
    @Test
    fun aWebLinkOpensOnlyAWebPage() {
        assertEquals("https://example.org/a?b=1#c", webAddress("https://example.org/a?b=1#c"))
        assertEquals("http://example.org", webAddress(" HTTP://example.org "))
        assertEquals("https://example.org/manual", webAddress("example.org/manual"))
        assertEquals("https://example.org:8080", webAddress("example.org:8080"))
        for (text in listOf(
            "", "manual", "file:///C:/notes.txt", "javascript:alert(1)", "intent://x#Intent;end", "mailto:a@example.org",
            "tel:123", "https://", "http:/example.org", "two words.org",
        )) assertNull(webAddress(text), text)
    }

    /** The browser is opened through [java.net.URI], which refuses what people paste from an address bar: it is encoded. */
    @Test
    fun aWebLinkIsAnAddressTheSystemTakes() {
        assertEquals("https://example.org/?a=b%7Cc", webAddress("https://example.org/?a=b|c"))
        assertEquals("https://example.org/a%5B1%5D?b[]=1", webAddress("https://example.org/a[1]?b[]=1"))
        assertEquals("https://example.org/100%25", webAddress("https://example.org/100%"))
        assertEquals("https://example.org/caff%C3%A8", webAddress("https://example.org/caff%C3%A8"))
        assertEquals("https://example.org/#a%23b", webAddress("https://example.org/#a#b"))
        for (text in listOf(
            "https://example.org/?q={x}^`y`", "https://example.org/\"a\"<b>", "https://example.org/a\\b", "https://example.org/caffè?q=perché",
            "https://example.org/%zz%2", "example.org/a|b#c|d", "http://[::1]:8080/x",
        )) assertNotNull(java.net.URI(assertNotNull(webAddress(text), text)).host, text)
    }
}
