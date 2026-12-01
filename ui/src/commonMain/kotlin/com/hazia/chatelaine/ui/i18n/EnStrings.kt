package com.hazia.chatelaine.ui.i18n

object EnStrings : Strings {
    override fun languageName(l: AppLanguage): String = when (l) {
        AppLanguage.EN -> "English"
        AppLanguage.IT -> "Italian"
    }

    private fun items(n: Int) = if (n == 1) "1 item" else "$n items"

    override val searchTitle = "Search"
    override val navTags = "Tags"
    override val navSettings = "Settings"
    override val searchPlaceholder = "Find items or tags"
    override val newItem = "New item"
    override fun filterNotPlaced(n: Int) = "Not placed · $n"
    override val notPlaced = "not placed"
    override fun removeFilter(tag: String) = "Remove filter $tag"
    override fun itemCount(n: Int) = items(n)
    override fun selectedCount(n: Int) = "$n selected"
    override fun selectAll(n: Int) = "Select all $n"
    override val clearSelection = "Clear selection"
    override fun selectItem(name: String) = "Select $name"
    override val tagAdd = "Add tag"
    override val tagRemove = "Remove tag"
    override fun addTagTitle(n: Int) = "Add a tag to ${items(n)}"
    override fun removeTagTitle(n: Int) = "Remove a tag from ${items(n)}"
    override val tagsOnSelected = "Tags on the selected items"
    override val tagName = "Tag name"
    override fun onCount(n: Int, of: Int) = "on $n of $of"
    override fun addAsNewTag(text: String) = "Add “$text” as a new tag"
    override val tagsHeading = "Tags"
    override val itemsHeading = "Items"
    override fun removedTag(tag: String, n: Int) = "Removed “$tag” from ${items(n)}"
    override val undo = "Undo"
    override val close = "Close"
    override val emptyItemsTitle = "No items yet"
    override val emptyItemsBody = "Add your first one by name with New item."
    override fun emptyResultsTitle(text: String) = "Nothing matches “$text”"
    override val emptyResultsBody = "Search looks in item names and tag names."
    override val clearSearch = "Clear search"
    override val emptyUnplacedTitle = "Everything has a place"
    override val emptyUnplacedBody = "New items without a place show up here."
    override val recoveryPointer = "Your data was set aside after damage and is being read back. Details are in Settings."
    override val colName = "Name"
    override val colTags = "Tags"
    override val openItemPage = "Open item page"
}
