package com.hazia.chatelaine.ui.i18n

import com.hazia.chatelaine.ui.settings.ResumedBy

object EnStrings : Strings {
    override fun languageName(l: AppLanguage): String = when (l) {
        AppLanguage.EN -> "English"
        AppLanguage.IT -> "Italiano"
    }

    private fun items(n: Int) = if (n == 1) "1 item" else "$n items"

    override val searchTitle = "Search"
    override val navTags = "Tags"
    override val navSettings = "Settings"
    override val searchPlaceholder = "Find items, places…"
    override val searchSpoken = "Find items, tags or places"
    override val newItem = "New item"
    override fun filterNotPlaced(n: Int) = "Not placed · $n"
    override val notPlaced = "not placed"
    override fun countSpoken(n: Long, approx: Boolean) = if (approx) "about $n" else "$n"
    override val notPlacedLabel = "Not placed"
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
    override fun addedTag(tag: String, n: Int) = "Added “$tag” to ${items(n)}"
    override val undo = "Undo"
    override val close = "Close"
    override val emptyItemsTitle = "No items yet"
    override val emptyItemsBody = "Add your first one by name with New item."
    override fun emptyResultsTitle(text: String) = "Nothing matches “$text”"
    override val emptyResultsBody = "Search looks in item names, tags and places."
    override val clearSearch = "Clear search"
    override val emptyUnplacedTitle = "Everything has a place"
    override val emptyUnplacedBody = "New items without a place show up here."
    override val recoveryPointer = "Your data file was replaced after damage. Details are in Settings."
    override val colName = "Name"
    override val colTags = "Tags"
    override val keyFind = "Ctrl+F"
    override val keySelectAll = "Ctrl+A"
    override val keyEscape = "Esc"
    override val menuCut = "Cut"
    override val menuCopy = "Copy"
    override val menuPaste = "Paste"
    override val menuSelectAll = "Select all"
    override val quickAddTitle = "New item"
    override val itemName = "Item name"
    override val add = "Add"
    override val quickEmptyTitle = "Add items by name"
    override val quickEmptyBody = "Tap Add after each name. New items go to Not placed until they have a place."
    override val quickEmptyBodyWindows = "Press Enter after each name. New items go to Not placed until they have a place."
    override fun addedCount(n: Int) = "Added just now · $n"
    override val sameName = "another item has this name"
    override fun addedItem(name: String) = "Added “$name”"
    override fun saveFailed(name: String) = "Couldn’t save “$name”. Tap Add to try again."
    override fun saveFailedWindows(name: String) = "Couldn’t save “$name”. Press Enter to try again."
    override val keyNew = "Ctrl+N"
    override val keyUndo = "Ctrl+Z"
    override val itemTitle = "Item"
    override val back = "Back"
    override val nameLabel = "Name"
    override val quantityLabel = "How many"
    override val tagsLabel = "Tags"
    override val notesLabel = "Notes"
    override val earlierValues = "Earlier values"
    override fun nameNeeded(name: String) = "An item needs a name. “$name” is kept."
    override val oneLess = "One less"
    override val oneMore = "One more"
    override val about = "About"
    override fun removeTagNamed(tag: String) = "Remove $tag"
    override fun tagRemovedOne(tag: String) = "Removed “$tag”"
    override val splitItem = "Split into separate items"
    override val splitItemWindows = "Split into items…"
    override fun splitTitle(name: String) = "Split “$name”"
    override fun splitWhy(name: String) =
        "“$name” becomes separate items of 1, each with its name, place, notes, tags and fields. Undo is offered afterwards."
    override fun splitMakesCounted(n: Int) = "Makes $n items of 1 (How many is $n)."
    override fun splitMakes(n: Int) = "$n items of 1"
    override val splitFewer = "One item fewer"
    override val splitMore = "One item more"
    override val splitCountLabel = "How many items"
    override fun splitConfirm(n: Int) = "Make $n items"
    override fun splitDone(name: String, n: Int) = "Split “$name” into $n items"
    override val earlierNames = "Earlier names"
    override val earlierNotes = "Earlier notes"
    override val earlierCounts = "Earlier counts"
    override fun earlierNow(value: String) = "Now: “$value”"
    override val itemSaveFailed = "Couldn’t save this change. It’s not lost. Try again."
    override val itemActionFailed = "Couldn’t save this change. Try again."
    override fun itemSaveFailedNamed(name: String) = "Couldn’t save changes to “$name”."
    override fun itemSaveFailedMore(name: String, more: Int) = "Couldn’t save changes to “$name” and $more more."
    override val openItem = "Open"
    private val months = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
    override fun shortDate(day: Int, month: Int, hour: Int, minute: Int) =
        "$day ${months[month - 1]}, ${hour.toString().padStart(2, '0')}:${minute.toString().padStart(2, '0')}"
    override val restore = "Restore"
    override fun restoreNamed(name: String) = "Restore $name"
    override val deleteItem = "Delete item"
    override val deleteItemWindows = "Delete…"
    override fun deleteTitle(name: String) = "Delete “$name”?"
    override val keepIt = "Keep it"
    override val keepTag = "Keep it"
    override val delete = "Delete"
    override val nameNotSaved = "This name isn’t saved yet."
    override val deleteNewNameTitle = "Delete the new name?"
    override fun nameStays(name: String) = "The name stays “$name”."
    override val deleteNewFieldTitle = "Delete the new field?"
    override val fieldNotSaved = "This field isn’t saved yet."
    override val deletedElsewhere = "This item was deleted on another device."
    override fun deletedItem(name: String) = "Deleted “$name”"
    override val keySplit = "Ctrl+Shift+S"
    override val keyDelete = "Delete"
    override val tagsTitle = "Tags"
    override val kindNone = "No kind"
    override fun kindName(kindId: String) = when (kindId) {
        "kind-function" -> "Function"
        "kind-project" -> "Project"
        "kind-season" -> "Season"
        "kind-place-like" -> "Place-like"
        "kind-other" -> "Other"
        else -> kindId
    }
    override fun tagMeta(n: Int, subTags: Int) = when (subTags) {
        0 -> items(n)
        1 -> "${items(n)} · 1 sub-tag"
        else -> "${items(n)} · $subTags sub-tags"
    }
    override val newTag = "New tag"
    override val editKinds = "Edit kinds"
    override val addKind = "Add a kind"
    override fun renameKindNamed(kind: String) = "Rename $kind"
    override fun removeKindNamed(kind: String) = "Remove $kind"
    override val tagTopLevel = "Top level"
    override fun tagUnder(path: String) = "Under $path"
    override fun showItems(n: Int) = if (n == 1) "Show its item" else "Show its $n items"
    override fun tagCount(n: Int, tag: String, more: Int): String {
        val own = if (n == 1) "1 carries “$tag”" else "$n carry “$tag”"
        return when (more) {
            0 -> own
            else -> "$own, $more more through its sub-tags"
        }
    }
    override val noItemsYet = "No items carry it yet."
    override val addItems = "Add items…"
    override fun addItemsTitle(tag: String) = "Add items to “$tag”"
    override fun pickedCount(add: Int, remove: Int, hidden: Int): String {
        if (add == 0 && remove == 0) return "Tick the items to tag"
        val parts = listOfNotNull("$add picked".takeIf { add > 0 }, "$remove unticked".takeIf { remove > 0 }).joinToString(", ")
        return if (hidden > 0) "$parts · $hidden not shown" else parts
    }
    override fun saveTagging(add: Int, remove: Int) = when {
        remove == 0 && add == 0 -> "Add items"
        remove == 0 -> "Add to ${items(add)}"
        add == 0 -> "Remove from ${items(remove)}"
        else -> "Add $add · remove $remove"
    }
    override fun throughSubTag(path: String) = "through “$path”"
    override val leaveTitle = "Leave without saving?"
    override fun leaveBody(add: Int, remove: Int, tag: String) =
        if (remove == 0) "The ${if (add == 1) "item" else "$add items"} you picked won’t be tagged “$tag”."
        else "Your changes to ${items(add + remove)} won’t be saved: “$tag” stays as it was."
    override val keepPicking = "Keep picking"
    override val leave = "Leave"
    override val selectionCleared = "Selection cleared"
    override val subTags = "Sub-tags"
    override val noneYet = "None yet."
    override val newSubTag = "New sub-tag"
    override val rename = "Rename"
    override val moveUnder = "Move under…"
    override fun kindIs(kind: String) = "Kind: $kind"
    override val deleteTag = "Delete tag"
    override val deleteTagWindows = "Delete…"
    override fun moveTitle(tag: String) = "Move “$tag” under…"
    override fun moveWhy(tag: String) =
        "“$tag” and its sub-tags go under the tag you pick. Its own sub-tags are not offered."
    override val findTag = "Find a tag"
    override val now = "now"
    override fun hasChildNamed(tag: String) = "has a “$tag”"
    override fun kindTitle(tag: String) = "Kind of “$tag”"
    override val name = "Name"
    override val newTagWhere = "A top-level tag, with no kind. Move it or give it a kind from its page."
    override fun newSubTagWhere(parent: String) = "Under “$parent”, with its kind."
    override fun tagTakenTop(tag: String) = "A top-level tag called “$tag” exists already."
    override fun tagTakenUnder(parent: String, tag: String) = "“$parent” has a sub-tag called “$tag” already."
    override fun renameTagTitle(tag: String) = "Rename “$tag”"
    override val newKindTitle = "New kind"
    override fun renameKindTitle(kind: String) = "Rename the kind “$kind”"
    override val save = "Save"
    override fun kindTaken(kind: String) = "A kind called “$kind” exists already."
    override fun deleteTagTitle(tag: String) = "Delete “$tag”?"
    override fun deleteTagSubsTop(n: Int, first: String) =
        if (n == 1) "Its sub-tag “$first” moves up to the top level." else "Its $n sub-tags move up to the top level."
    override fun deleteTagSubsUnder(n: Int, first: String, parent: String) =
        if (n == 1) "Its sub-tag “$first” moves up under “$parent”." else "Its $n sub-tags move up under “$parent”."
    private fun because(r: SubTagRenamed, parent: String?) = when {
        r.alongside -> "because “${r.clash}” moves up too"
        parent == null -> "because a top-level “${r.clash}” is already there"
        else -> "because “$parent” already has a “${r.clash}”"
    }
    override fun deleteTagRenamed(rename: SubTagRenamed, parent: String?) =
        "Its sub-tag “${rename.name}” moves up " + (if (parent == null) "to the top level" else "under “$parent”") +
            ", renamed “${rename.newName}” ${because(rename, parent)}."
    override fun deleteTagSubsRenamed(n: Int, renames: List<SubTagRenamed>, parent: String?) =
        "Its $n sub-tags move up " + (if (parent == null) "to the top level" else "under “$parent”") + "; " +
            renames.joinToString("; ") { "“${it.name}” becomes “${it.newName}” ${because(it, parent)}" } + "."
    override fun deleteTagLoses(items: Int, places: Int, renamedFrom: String?, nothingElse: Boolean): String {
        val who = listOfNotNull(
            if (items == 0) null else if (items == 1) "1 item" else "$items items",
            if (places == 0) null else if (places == 1) "1 place" else "$places places",
        ).joinToString(" and ")
        val lose = if (items + places == 1) "loses" else "lose"
        val end = if (nothingElse && renamedFrom == null) "; nothing else changes." else "."
        return "$who $lose ${renamedFrom?.let { "“$it”" } ?: "this tag"}$end"
    }
    override fun deleteTagFields(names: List<String>) = when (names.size) {
        1 -> "The field “${names[0]}” no longer shows where only this tag put it."
        2, 3 -> "The fields ${names.dropLast(1).joinToString(", ") { "“$it”" }} and “${names.last()}” no longer show where only this tag put them."
        else -> "${names.size} fields no longer show where only this tag put them."
    }
    override val cantUndo = "This can’t be undone."
    override fun removeKindTitle(kind: String) = "Remove the kind “$kind”?"
    override fun removeKindBody(n: Int) = when (n) {
        0 -> "No tag has it. This can’t be undone."
        1 -> "Its tag moves to No kind. The tag and its items stay. This can’t be undone."
        else -> "Its $n tags move to No kind. The tags and their items stay. This can’t be undone."
    }
    override fun tagKindSet(tag: String, kind: String) = "“$tag” now has the kind $kind"
    override fun tagKindCleared(tag: String) = "“$tag” now has no kind"
    override fun tagMovedUnder(tag: String, path: String) = "Moved “$tag” under “$path”"
    override fun tagMovedTop(tag: String) = "Moved “$tag” to the top level"
    override fun tagRenamed(before: String, after: String) = "Renamed “$before” to “$after”"
    override fun kindRenamed(before: String, after: String) = "Renamed the kind “$before” to “$after”"
    override val remove = "Remove"
    override val keyNewTag = "Ctrl+N"
    override val keyRename = "F2"
    override val keyMove = "Ctrl+M"
    override val keyUp = "Alt+Left"
    override val settingsTitle = "Settings"
    override val backToSearch = "Back to Search"
    override val syncFolder = "Sync folder"
    override val syncNone =
        "No folder yet. Pick the folder a file-sync tool such as Syncthing keeps in step, and your devices share their items through it."
    private fun relative(m: Moment) = when (m.day) {
        Day.Today -> "today, ${m.clock()}"
        Day.Yesterday -> "yesterday, ${m.clock()}"
        Day.Earlier -> "on ${shortDate(m.date, m.month, m.hour, m.minute)}"
    }
    override fun syncedAt(m: Moment) = "Synced ${relative(m)}"
    override fun lastSyncedAt(m: Moment?) = if (m == null) "Not synced yet" else "Last synced ${relative(m)}"
    override val syncing = "Syncing…"
    override val syncFailed =
        "The last sync couldn’t finish. Check that the folder is still there, or pick it again with Change folder."
    override val backupFailed =
        "The last backup couldn’t be written to the folder. Check that it’s still there, or pick it again with Change folder."
    override val pickFolderFailed = "That folder can’t be opened. Pick another one, or check that the app may use it."
    override val sameAsSyncFolder = "This is the sync folder. Pick another folder for backups."
    override val sameAsBackupFolder = "This is the backup folder. Pick another folder for syncing."
    override val insideSyncFolder = "This folder is inside the sync folder. Pick one outside it for backups."
    override val holdsSyncFolder = "The sync folder and the backup folder need to be separate. The sync folder is on this path. Pick a different one for backups."
    override val insideBackupFolder = "This folder is inside the backup folder. Pick one outside it for syncing."
    override val holdsBackupFolder = "The sync folder and the backup folder need to be separate. The backup folder is on this path. Pick a different one for syncing."
    override val pickFolder = "Pick a folder"
    override val changeFolder = "Change folder"
    override val stopSyncing = "Stop syncing"
    override val backupFolder = "Backup folder"
    override val backupNone = "No folder yet. Pick one, and a backup is made there each day; the last 7 are kept."
    override fun lastBackup(m: Moment?) = if (m == null) "No backup yet" else "Last backup ${relative(m)}"
    override fun lastBackupHeld(m: Moment?) = if (m == null) {
        "No backup yet · backups wait"
    } else {
        val at = when (m.day) {
            Day.Today -> "today, ${m.clock()}"
            Day.Yesterday -> "yesterday, ${m.clock()}"
            Day.Earlier -> shortDate(m.date, m.month, m.hour, m.minute)
        }
        "Last backup $at · new ones wait"
    }
    override val backupWhy = "One backup a day; the last 7 are kept."
    override val stopBackups = "Stop backups"
    override val language = "Language"
    override fun languageDevice(l: AppLanguage) = "Same as the device (${languageName(l)})"
    override fun noticeKept(newest: String, older: Int) =
        "The app’s data file was damaged, so a new one was made; the old one is kept as “$newest”" +
            (if (older > 0) " (and $older older ${if (older == 1) "one" else "ones"})." else ".")
    override val noticeSyncTitle = "Your items are being read back"
    override val noticeSyncBody =
        "Your items come back as they’re read from the sync folder. Until then, backups wait, so they don’t replace good ones."
    override val noticeNoSyncTitle = "A backup brings your items back"
    override val noticeNoSyncBody =
        "Restore a backup, or pick the sync folder your other devices use. Until then, backups wait, so they don’t replace good ones."
    override val noticeDoneTitle = "Backups go on"
    override fun noticeDoneBody(by: ResumedBy, kept: String) = when (by) {
        ResumedBy.Restore -> "A backup was restored, so your earlier items are back."
        ResumedBy.OwnLog -> "Your earlier items are back from the sync folder."
        ResumedBy.StartBackups ->
            "Backups start from what this device has now; earlier changes that arrive later are still read back."
    } + " The damaged file is still kept as “$kept”."
    override val restoreBackup = "Restore a backup…"
    override val startBackupsNow = "Start backups now…"
    override val hideNote = "Hide this note"
    override val restoring = "Restoring…"
    override val restoreFailed = "The backup couldn’t be read. Try the same file again, or another one."
    override fun restoreNotBackup(name: String) =
        "“$name” isn’t a Chatelaine backup. Pick a file named like “chatelaine-backup-2026-11-30.zip”."
    override val restoreClockBehind = "This backup is newer than the device’s clock. Check the date and time, then try again."
    override val startBackupsTitle = "Start backups now?"
    override fun startBackupsBody(day: Int?, month: Int?) =
        (if (day != null && month != null) "Your last backup is from $day ${months[month - 1]}. " else "") +
        "Backups start again from what this device has now. With one a day and the last 7 kept, the backups from " +
        "before the damage are replaced within a week. If your earlier changes arrive later, they’re still read back."
    override val keepWaiting = "Keep waiting"
    override val startBackups = "Start backups"
    override val alreadyOpen = "Chatelaine is already open."
    override fun dataFolderUnusable(folder: String) = "Chatelaine cannot use its data folder: $folder"
    override fun databaseUnopenable(folder: String) =
        "Chatelaine couldn’t open its data file in $folder. Nothing was deleted. " +
            "Close any other program that may be using it, then start Chatelaine again."
    override val databaseUnopenablePhone =
        "Chatelaine couldn’t open its data. Nothing was deleted. Free some storage space, then open Chatelaine again."
    override val navPlaces = "Places"
    override val placesTitle = "Places"
    override val sitesHeading = "Sites"
    override fun placesHeading(sites: Boolean) = "Places"
    override fun placeCount(items: Int, places: Int): String {
        val parts = listOfNotNull(
            items.takeIf { it > 0 }?.let { if (it == 1) "1 item" else "$it items" },
            places.takeIf { it > 0 }?.let { if (it == 1) "1 place" else "$it places" },
        )
        return if (parts.isEmpty()) "Empty" else parts.joinToString(" · ")
    }
    override val newPlace = "New place"
    override val newPlaceName = "Name"
    override val newPlaceSite = "A separate site (another house, a garden, an allotment)"
    override fun newPlaceWhere(site: Boolean) =
        if (site) "A separate site: it is not inside any other."
        else "A top-level place. Move it into another from its page."
    override val addPlace = "Add place"
    override fun newPlaceNamed(name: String) = "New place “$name”"
    override val noPlacesTitle = "No places yet"
    override val noPlacesBody = "Add a room, a cupboard or your home to start."
    override val pickPlace = "Pick a place to see what it holds."
    override val placeTitle = "Place"
    override val whereItIs = "Where it is"
    override val placeInPrefix = "In"
    override val topLevel = "Top level"
    override val aSite = "A site"
    override val movePlace = "Move place…"
    override val addPhoto = "Add photo"
    override val addPhotoTitle = "Add a photo"
    override val addFromGallery = "Add from gallery"
    override val markItems = "Mark items"
    override val placesInside = "Places inside"
    override val itemsInside = "Items inside"
    override val noneInside = "None yet."
    override val placeHere = "Place here"
    override val itemHere = "Item here"
    override fun movePlaceTitle(name: String) = "Move “$name” to…"
    override val findPlace = "Find a place"
    override val thisPlace = "This place"
    override val insideThisPlace = "It’s inside this place"
    override val moveHere = "Move here"
    override val deletePlace = "Delete place…"
    override val deletePlaceWindows = "Delete…"
    override fun deletePlaceTitle(name: String) = "Delete “$name”?"
    override fun deletePlaceBody(items: Int, places: Int, parent: String): String {
        val what = listOfNotNull(
            items.takeIf { it > 0 }?.let { if (it == 1) "1 item" else "$it items" },
            places.takeIf { it > 0 }?.let { if (it == 1) "1 place" else "$it places" },
        )
        val first = when {
            what.isEmpty() -> ""
            items + places == 1 -> "Its ${what.single()}, with what it holds, moves up to $parent. "
            else -> "Its ${what.joinToString(" and ")}, with what they hold, move up to $parent. "
        }
        return first + "Its photo, tags, notes and fields go. This can’t be undone."
    }
    override fun deleteTopPlaceBody(items: Int, places: Int): String {
        val parts = listOfNotNull(
            items.takeIf { it > 0 }?.let { if (it == 1) "Its 1 item becomes unplaced" else "Its $it items become unplaced" },
            places.takeIf { it > 0 }?.let {
                val its = if (items > 0) "its" else "Its"
                if (it == 1) "$its 1 place moves to the top level" else "$its $it places move to the top level"
            },
        )
        val first = if (parts.isEmpty()) "" else parts.joinToString("; ") + ". "
        return first + "Its photo, tags, notes and fields go. This can’t be undone."
    }
    override fun placeNameNeeded(name: String) = "A place needs a name. “$name” is kept."
    override fun deleteSiteBody(items: Int, places: Int): String {
        val parts = listOfNotNull(
            items.takeIf { it > 0 }?.let { if (it == 1) "Its 1 item becomes unplaced" else "Its $it items become unplaced" },
            places.takeIf { it > 0 }?.let {
                val its = if (items > 0) "its" else "Its"
                if (it == 1) "$its 1 place stays, with no site above it" else "$its $it places stay, with no site above them"
            },
        )
        val first = if (parts.isEmpty()) "" else parts.joinToString("; ") + ". "
        return first + "Its photo, tags, notes and fields go. This can’t be undone."
    }
    override fun typeWord(word: String) = "Type $word to go ahead."
    override val deleteWord = "DELETE"
    override val deletePlaceConfirm = "Delete place"
    override val deleteTagConfirm = "Delete tag"
    override fun photoAsk(name: String, many: Boolean) =
        if (many) "Do the photos of $name still show it?" else "Does the photo of $name still show it?"
    override fun stillRight(many: Boolean) = "Still right"
    override fun itsOutdated(many: Boolean) = "It’s outdated"
    override fun outdatedHint(many: Boolean) =
        if (many) "“It’s outdated” marks them to retake." else "“It’s outdated” marks it to retake."
    override val placeDeletedElsewhere = "This place was deleted on another device."
    override val fieldsLabel = "Fields"
    override val addField = "Add field"
    override val fieldGroupDates = "Dates"
    override val fieldGroupReady = "Ready-made"
    override val photoOnItsWay = "On its way"
    override fun photoOf(name: String) = "Photo of $name"
    override fun openPlace(name: String) = "Open $name"
    override val placeLabel = "Place"
    override val move = "Move…"
    override val takeOut = "Take out"
    override val putBack = "Put back"
    override fun takenOutLine(path: String) = "Taken out · its place: $path"
    override val placeIt = "Place it…"
    override val takenOut = "Taken out"
    override val inItsPlace = "In its place"
    override val earlierPlaces = "Earlier places"
    override val recentPlaces = "Recent places"
    override val allPlaces = "All places"
    override val earlierWhyOwn = "Your own earlier values, and those another device’s later edit replaced. Restoring one makes it current again, everywhere."
    override val earlierTags = "Earlier tags"
    override val deviceThisPhone = "This phone"
    override val deviceThisPc = "This PC"
    override val devicePhone = "Phone"
    override val devicePc = "Windows PC"
    override val deviceOther = "Another device"
    override fun valueFromDevice(who: String, date: String) = "$who, $date"
    override fun shortDateYear(day: Int, month: Int, year: Int, hour: Int, minute: Int) =
        "$day ${months[month - 1]} $year, ${hour.toString().padStart(2, '0')}:${minute.toString().padStart(2, '0')}"

    override val moveMany = "Move…"
    override fun moveManyTitle(n: Int) = if (n == 1) "Move 1 item to…" else "Move $n items to…"
    override fun movedMany(n: Int, place: String) = if (n == 1) "Moved 1 item to $place" else "Moved $n items to $place"
    override fun photosStillRight(places: List<String>): String = when (places.size) {
        1 -> "Does the photo of ${places[0]} still show what’s in it?"
        2, 3 -> "Do the photos of ${places.dropLast(1).joinToString(", ")} and ${places.last()} still show what’s in them?"
        else -> "Do the photos of ${places.size} places still show what’s in them?"
    }
    override fun retakeThem(many: Boolean) = if (many) "Retake them" else "Retake it"
    override val colPlace = "Place"
    override val navTrash = "Trash"
    override fun trashSummary(n: Int) = when (n) {
        0 -> "Empty"
        1 -> "1 item · deleted for good after 30 days"
        else -> "$n items · deleted for good after 30 days"
    }
    override val trashWhy = "Deleted items stay here for 30 days, then go for good."
    override fun daysLeft(n: Int) = if (n == 1) "1 day left" else "$n days left"
    override fun restoredIn(name: String, place: String) = "$name is back in $place"
    override fun restoredUnplaced(name: String) = "$name is back, not placed (its place was deleted)"
    override fun restoredNoPlace(name: String) = "$name is back, not placed"
    override val emptyTrashAction = "Empty trash…"
    override val emptyTrashTitle = "Empty the trash?"
    override fun emptyTrashBody(n: Int) = (if (n == 1) "1 item and its photos are" else "$n items and their photos are") +
        " deleted for good. This can’t be undone."
    override val keepThem = "Keep them"
    override val emptyTrash = "Empty trash"
    override val trashEmptyTitle = "The trash is empty"

    override val navFields = "Fields"
    override fun fieldsCount(own: Int, presets: Int) = listOfNotNull(
        if (own > 0) "$own of your own" else null,
        if (presets > 0) "$presets from Inventory" else null,
    ).joinToString(" · ").ifEmpty { "None yet" }
    override val fieldsYours = "Your fields"
    override val fieldsInventory = "Inventory"
    override fun fieldWhere(type: String, tags: List<String>, items: Int, places: Int): String {
        val parts = buildList {
            if (tags.size == 1) add("the tag ${tags[0]}") else if (tags.isNotEmpty()) add("the tags ${tags.joinToString(", ")}")
            if (items > 0) add(if (items == 1) "1 item" else "$items items")
            if (places > 0) add(if (places == 1) "1 place" else "$places places")
        }
        if (parts.isEmpty()) return "$type · Not on anything yet"
        val joined = if (parts.size == 1) parts[0] else parts.dropLast(1).joinToString(", ") + " and " + parts.last()
        return "$type · on $joined"
    }
    override fun fieldNameTaken(name: String) = "There’s already a field called “$name”."
    override fun fieldNameKept(name: String, taken: String) = "“$name” keeps its name. ${fieldNameTaken(taken)}"
    override fun fieldHidden(type: String) = "$type · Hidden"
    override val newField = "New field"
    override val newFieldMore = "New field…"
    override val fieldNameLabel = "Name"
    override val fieldTypeLabel = "Type"
    override val fieldTypes = listOf("Text", "Number", "Date", "Choice list", "Checkbox", "Link to an item or place", "Web link")
    override fun fieldTypeFolded(type: String) = "Type · $type"
    override val change = "Change"
    override val addLink = "Add link…"
    override val changeLink = "Change…"
    override val linkTo = "Link to…"
    override val linkFindSpoken = "Find an item or a place"
    override val linkIt = "Link it"
    override val linkedAlready = "linked already"
    override fun linkSelf(place: Boolean) = if (place) "this place" else "this item"
    override fun linkNothing(text: String) = "Nothing is called “$text”."
    override fun linkRemoved(name: String, field: String) = "Removed “$name” from “$field”"
    override fun fieldRemovedOne(field: String) = "Removed “$field”"
    override fun fieldTypeFixed(type: String) = "$type · the type can’t be changed"
    override val choicesLabel = "Choices"
    override val addChoice = "Add choice"
    override val severalPicks = "Several picks"
    override fun choiceCount(n: Int) = if (n == 1) "used once" else "used $n times"
    override fun choiceName(n: Int) = "Choice $n"
    override val unitLabel = "Unit"
    override val unitNone = "none"
    override val shownAs = "Shown as"
    override val fullDate = "Full date"
    override val monthYear = "Month and year"
    override val whereItGoes = "Where it goes"
    override val notOnTagYet = "Not on any tag yet."
    override val addedFromItemPage = "Added to single items or places, from their page."
    override fun takeOffTag(name: String) = "Take it off $name"
    override fun onItem(name: String) = "On $name"
    override val shownHeading = "Shown"
    override val hideField = "Hide this field"
    override val hideFieldWhy = "Hidden fields keep their values but are not shown on item pages."
    override fun presetOnSingleItems(items: Int, places: Int): String {
        val on = listOfNotNull(
            items.takeIf { it > 0 }?.let { items(it) },
            places.takeIf { it > 0 }?.let { if (it == 1) "1 place" else "$it places" },
        )
        return "Added to single items or places, from their page. " +
            if (on.isEmpty()) "Not on any now." else "On ${on.joinToString(" and ")} now."
    }
    override fun presetName(key: String): String? = null
    override fun unitName(unit: String, one: Boolean) = when (unit) {
        "pieces" -> if (one) "piece" else unit
        "packs" -> if (one) "pack" else unit
        "months" -> if (one) "month" else unit
        else -> unit
    }
    override val decimalMark = '.'
    override fun fieldDate(day: Int?, month: Int, year: Int) = listOfNotNull(day, months[month - 1], year).joinToString(" ")
    override fun dateHint(monthYear: Boolean) = if (monthYear) "mm/yyyy" else "dd/mm/yyyy"
    override val openLink = "Open"
    override fun openLinkOf(field: String) = "Open $field"
    override val presetKept = "It comes with Inventory: you can hide it, not delete it."
    override fun removeChoiceTitle(name: String) = "Remove “$name”?"
    override fun removeChoiceBody(n: Int) =
        when (n) {
            0 -> "Only items in the trash use it. Restored, they come back without it."
            1 -> "It is used once, and goes from there."
            else -> "It is used $n times, and goes from everywhere."
        }
    override val deleteFieldAction = "Delete field…"
    override fun deleteFieldTitle(name: String) = "Delete the field “$name”?"
    override fun deleteFieldBody(n: Int) =
        when (n) {
            0 -> "It holds no values."
            1 -> "Its one value is deleted."
            else -> "Its $n values are deleted."
        } + " This can’t be undone."
    override val deleteFieldBodyTrash = "Only items in the trash have a value. This can’t be undone."
    override val deleteField = "Delete field"
    override val pickField = "Pick a field to see it here."

    override val flashOff = "Flash off"
    override val flashOn = "Flash on"
    override val gallery = "Gallery"
    override val retake = "Retake"
    override val usePhoto = "Use photo"
    override val closeCamera = "Close the camera"
    override val takePhoto = "Take the photo"
    override val takingPhoto = "Taking the photo…"
    override val savingPhoto = "Saving the photo…"
    override val cameraOffTitle = "The camera is off for Chatelaine"
    override val cameraOffBody =
        "To take photos here, allow the camera in the phone’s settings. You can still add a photo from the gallery."
    override val openSettings = "Open settings"
    override fun photoCount(name: String, n: Int, of: Int) = "$name · $n of $of"
    override val previousPhoto = "Previous photo"
    override val nextPhoto = "Next photo"
    override val keyLeft = "←"
    override val keyRight = "→"
    override val deletePhotoAction = "Delete photo…"
    override val deletePhotoTitle = "Delete this photo?"
    override fun deletePhotoBody(owner: String, marks: Int) = when (marks) {
        0 -> "It goes from $owner for good. This can’t be undone."
        1 -> "It goes from $owner for good, with its mark. The item stays. This can’t be undone."
        else -> "It goes from $owner for good, with its $marks marks. The items stay. This can’t be undone."
    }
    override val deletePhoto = "Delete photo"
    override fun photoOutdatedLine(many: Boolean) =
        if (many) "Photos marked outdated. Take a new one when you can." else "Photo marked outdated. Take a new one when you can."
    override val photoOutdatedLineDesk = "Photo marked outdated. Replace it from a file when you can."
    override fun photoOutdatedAddDesk(many: Boolean) =
        (if (many) "Photos marked outdated." else "Photo marked outdated.") + " Add a new one from a file when you can."
    override val newPhoto = "New photo"
    override val replacePhoto = "Replace…"
    override val addPhotoFile = "Add a photo…"
    override val photoNotAPicture = "That file isn’t a picture, so nothing was added."
    override val photoAddFailed = "Couldn’t add the photo. Try again."

    override fun markItemsOf(name: String) = "Mark items · $name"
    override val markHint = "Drag a frame around a thing, then pick its item. Tap a frame to select it."
    override val markHintDesk = "Drag a frame around a thing, then pick its item. Click a frame to select it, " +
        "double-click to open its item; Delete removes the selected mark."
    override fun markedCount(n: Int) = "Marked ($n)"
    override fun notMarkedYet(names: String) = "Not marked yet: $names."
    override val whichItem = "Which item is this?"
    override val findAnItem = "Find an item"
    override val inThisPlace = "In this place"
    override val otherItems = "Other items"
    override val otherItemsHint = "Type to find one from another place. Marking it here moves it here, with Undo."
    override fun markedTimes(n: Int) = if (n == 1) "marked once" else "marked $n times"
    override fun noItemCalled(name: String) = "No item called “$name”"
    override fun newItemNamed(name: String) = "New item “$name”"
    override fun madeHere(place: String) = "Made here, in $place"
    override val markIt = "Mark it"
    override val makeAndMarkIt = "Make and mark it"
    override val removeMark = "Remove mark"
    override fun removeMarkOn(name: String) = "Remove the mark on $name"
    override fun markRemoved(name: String) = "Mark on $name removed"
    override fun movedHere(name: String) = "Moved $name here"
    override val newFrame = "New frame"
    override val backToPlace = "Back to the place"
    override val replacePhotoTitle = "Replace this photo?"
    override fun replacePhotoBody(marks: Int) =
        if (marks == 1) "Its mark goes with it; mark the item again on the new one."
        else "Its $marks marks go with it; mark the items again on the new one."
    override val replacePhotoConfirm = "Replace photo"
}
