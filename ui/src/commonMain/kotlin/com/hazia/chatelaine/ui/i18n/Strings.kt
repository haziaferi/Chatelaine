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
    /** The Item page's line for an item with no place, on its own: [notPlaced] as a label. */
    val notPlacedLabel: String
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

    // ---- The Item page (docs/design/item.md) ----

    /** The page's title (and the stand-in's, before it). */
    val itemTitle: String
    /** Accessibility: the phone page's back arrow (`item-back`, "Back" in the approved page). */
    val back: String
    val nameLabel: String
    val quantityLabel: String
    val tagsLabel: String
    val notesLabel: String
    val earlierValues: String
    /** A blank name refused; [name] is the stored name, which stays. */
    fun nameNeeded(name: String): String
    /** Accessibility: How many's − and +. */
    val oneLess: String
    val oneMore: String
    val about: String
    /** Accessibility: a tag row's ✕. */
    fun removeTagNamed(tag: String): String
    /** The undo bar after a tag row's ✕. */
    fun tagRemovedOne(tag: String): String
    val splitItem: String
    val splitItemWindows: String
    fun splitTitle(name: String): String
    fun splitWhy(name: String): String
    fun splitMakesCounted(n: Int): String
    fun splitMakes(n: Int): String
    /** Accessibility: the split picker's − and + and its field. */
    val splitFewer: String
    val splitMore: String
    val splitCountLabel: String
    fun splitConfirm(n: Int): String
    /** The undo bar after a split. */
    fun splitDone(name: String, n: Int): String
    val earlierNames: String
    val earlierNotes: String
    val earlierCounts: String
    fun earlierNow(value: String): String
    val earlierWhy: String
    /** The date of a replaced value: when it was written ("from 1 Dec, 18:40"); [date] from [shortDate]. */
    fun valueFrom(date: String): String
    /** A write of the Item page failed; the change stays on the page, to try again. */
    val itemSaveFailed: String
    /** A one-off action of the Item page failed (a tag, a split, an undo, About, a delete): nothing is kept. */
    val itemActionFailed: String
    /** On Search: a closed Item page whose changes could not be saved; [openItem] takes it up again. */
    fun itemSaveFailedNamed(name: String): String
    /** As [itemSaveFailedNamed], with [more] other pages held unsaved besides the one named. */
    fun itemSaveFailedMore(name: String, more: Int): String
    val openItem: String
    /** A day and time as this language writes it short: "1 Dec, 18:40". [month] is 1 to 12. */
    fun shortDate(day: Int, month: Int, hour: Int, minute: Int): String
    val restore: String
    val deleteItem: String
    val deleteItemWindows: String
    fun deleteTitle(name: String): String
    val deleteBody: String
    val keepIt: String
    val delete: String
    val deletedElsewhere: String
    /** On Search, after a delete. */
    fun deletedItem(name: String): String
    /** Windows tooltips: the keys of Split and Delete. */
    val keySplit: String
    val keyDelete: String

    // ---- Stand-ins until their screens are designed and built (Tags, Settings) ----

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
