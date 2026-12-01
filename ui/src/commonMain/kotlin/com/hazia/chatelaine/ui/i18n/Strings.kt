package com.hazia.chatelaine.ui.i18n

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Every text the app shows. A screen task adds its keys here and to both [EnStrings] and [ItStrings],
 * so a missing translation does not compile.
 */
interface Strings {
    /** A language's name, written in this language. */
    fun languageName(l: AppLanguage): String

    // ---- Search and results, with the selection toolbar (docs/design/search.md) ----

    val searchTitle: String
    val navTags: String
    val navSettings: String
    val searchPlaceholder: String
    val newItem: String
    fun filterNotPlaced(n: Int): String
    /** After a row's tags, for an item with no place. */
    val notPlaced: String
    /** Accessibility: a filter chip's remove action. */
    fun removeFilter(tag: String): String
    fun itemCount(n: Int): String
    fun selectedCount(n: Int): String
    fun selectAll(n: Int): String
    /** Accessibility. */
    val clearSelection: String
    /** Accessibility: a row's check box. */
    fun selectItem(name: String): String
    val tagAdd: String
    val tagRemove: String
    fun addTagTitle(n: Int): String
    fun removeTagTitle(n: Int): String
    val tagsOnSelected: String
    /** Accessibility: the tag picker's field. */
    val tagName: String
    /** How many of the selected items carry a tag. */
    fun onCount(n: Int, of: Int): String
    fun addAsNewTag(text: String): String
    val tagsHeading: String
    val itemsHeading: String
    fun removedTag(tag: String, n: Int): String
    val undo: String
    /** Accessibility. */
    val close: String
    val emptyItemsTitle: String
    val emptyItemsBody: String
    fun emptyResultsTitle(text: String): String
    val emptyResultsBody: String
    val clearSearch: String
    val emptyUnplacedTitle: String
    val emptyUnplacedBody: String
    val recoveryPointer: String
    /** Windows: the results grid's column heads. */
    val colName: String
    val colTags: String
    /** Windows: the item panel's button. */
    val openItemPage: String
    /** Windows: the item panel's notes, beside the tags ([tagsHeading]). */
    val notesHeading: String
    /** Windows tooltips: the keys of Ctrl+F (the field), Ctrl+A (select all) and Esc (clear, close). */
    val keyFind: String
    val keySelectAll: String
    val keyEscape: String

    // ---- Quick add (docs/design/quick-add.md) ----

    /** The title, which also names the field. */
    val quickAddTitle: String
    /** The field's placeholder. */
    val itemName: String
    val add: String
    val quickEmptyTitle: String
    val quickEmptyBody: String
    val quickEmptyBodyWindows: String
    fun addedCount(n: Int): String
    /** On an added item's row, after "not placed". */
    val sameName: String
    /** The undo bar after an add. */
    fun addedItem(name: String): String
    fun saveFailed(name: String): String
    fun saveFailedWindows(name: String): String
    /** Windows tooltips: the keys of Ctrl+N (New item) and Ctrl+Z (Undo). */
    val keyNew: String
    val keyUndo: String

    // ---- Stand-ins until their screens are designed and built (Item page, Tags, Settings) ----

    /** The Item page's stand-in title. */
    val itemTitle: String
    /** The one line a stand-in shows. */
    val comesLater: String

    // ---- Windows: a second start while the app is open ----

    val alreadyOpen: String
    /** Windows: the data [folder] cannot be made or written. */
    fun dataFolderUnusable(folder: String): String
}

fun stringsFor(l: AppLanguage): Strings = when (l) {
    AppLanguage.EN -> EnStrings
    AppLanguage.IT -> ItStrings
}

val LocalStrings = staticCompositionLocalOf<Strings> { EnStrings }
