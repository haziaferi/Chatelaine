package com.hazia.chatelaine.ui.i18n

import androidx.compose.runtime.staticCompositionLocalOf
import com.hazia.chatelaine.ui.settings.ResumedBy

/**
 * Every text the app shows. A screen task adds its keys here and to both [EnStrings] and [ItStrings],
 * so a missing translation does not compile.
 */
interface Strings {
    /** A language's name in its own language, the same in every interface (settings.md decision 8): "Italiano". */
    fun languageName(l: AppLanguage): String

    // ---- Search and results, with the selection toolbar (docs/design/search.md) ----

    val searchTitle: String
    val navTags: String
    val navSettings: String
    val searchPlaceholder: String
    /** What a screen reader calls the field: the placeholder is short, to fit. */
    val searchSpoken: String
    val newItem: String
    fun filterNotPlaced(n: Int): String
    /** Read out after a row's tags, where it shows "–" for an item with no place. */
    val notPlaced: String
    /** A row's count as a screen reader says it: "about 3" for an estimate (shown "≈3"), "3" exact (shown "×3"). */
    fun countSpoken(n: Long, approx: Boolean): String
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
    fun addedTag(tag: String, n: Int): String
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
    /** Windows: the menu of a right click in a text field, which Compose would else name in Windows' language. */
    val menuCut: String
    val menuCopy: String
    val menuPaste: String
    val menuSelectAll: String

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

    /** What a screen reader hears for a row's Restore in the trash. */
    fun restoreNamed(name: String): String
    val deleteItem: String
    val deleteItemWindows: String
    fun deleteTitle(name: String): String
    val keepIt: String

    /** Keep it, for a tag, a photo or a choice (feminine in Italian). */
    val keepTag: String
    val delete: String

    /** Under "Delete “Thimble”?", before a form is left with a name typed and not saved. */
    val nameNotSaved: String

    /** The same before a new name of a tag or a kind goes: [nameStays] says the one it keeps. */
    val deleteNewNameTitle: String
    fun nameStays(name: String): String

    /** The same before the new field's form goes: the title while it has no name. */
    val deleteNewFieldTitle: String
    val fieldNotSaved: String
    val deletedElsewhere: String
    /** On Search, after a delete. */
    fun deletedItem(name: String): String
    /** Windows tooltips: the keys of Split and Delete. */
    val keySplit: String
    val keyDelete: String

    // ---- Tags (docs/design/tags.md) ----

    val tagsTitle: String
    /** The heading over the tags with no kind, and the kind picker's last row. */
    val kindNone: String
    /** A default kind's name in this language (R38, R82), by its id (`kind-function` …); any other id as it is. */
    fun kindName(kindId: String): String
    /** A tag row's meta: "4 items · 2 sub-tags", the sub-tag part left out at 0. */
    fun tagMeta(n: Int, subTags: Int): String
    val newTag: String
    val editKinds: String
    val addKind: String
    /** Accessibility: a kind row's pencil and ✕. */
    fun renameKindNamed(kind: String): String
    fun removeKindNamed(kind: String): String
    val tagTopLevel: String
    /** The path line of a sub-tag: [path] is its parent's path, "crafts › sewing", unquoted. */
    fun tagUnder(path: String): String
    fun showItems(n: Int): String
    /** "4 carry “sewing”, 2 more through its sub-tags"; [more] 0 leaves the second part out. */
    fun tagCount(n: Int, tag: String, more: Int): String
    val noItemsYet: String

    // Adding items from a tag's page (tags.md, "Adding items from a tag"; owner, 2026-12-06).
    /** The tag page's button that opens the picking screen. */
    val addItems: String
    /** The picking screen's title: "Add items to “red skirt”". */
    fun addItemsTitle(tag: String): String
    /** The picks so far: "6 picked, 1 unticked · 3 not shown"; none: an invitation to tick. */
    fun pickedCount(add: Int, remove: Int, hidden: Int): String
    /** The save button, naming what it does: "Add to 6 items", "Remove from 1 item", "Add 6 · remove 1". */
    fun saveTagging(add: Int, remove: Int): String
    /** A row that carries the tag only through a sub-tag, on the parent's picking screen: "through “red skirt”". */
    fun throughSubTag(path: String): String
    val leaveTitle: String
    /** Leaving with picks not saved: what is lost. */
    fun leaveBody(add: Int, remove: Int, tag: String): String
    val keepPicking: String
    val leave: String
    /** Search's undo bar after back cleared a selection. */
    val selectionCleared: String
    val subTags: String
    val noneYet: String
    val newSubTag: String
    val rename: String
    val moveUnder: String
    fun kindIs(kind: String): String
    /** The phone's delete button on a tag's page. */
    val deleteTag: String
    /** Windows' delete command in the pane's header. */
    val deleteTagWindows: String
    fun moveTitle(tag: String): String
    fun moveWhy(tag: String): String
    /** The move picker's field. */
    val findTag: String
    /** A move target where the tag is now. */
    val now: String
    /** A move target that has a child of the tag's name. */
    fun hasChildNamed(tag: String): String
    fun kindTitle(tag: String): String
    /** The name field's label in New tag. */
    val name: String
    val newTagWhere: String
    fun newSubTagWhere(parent: String): String
    fun tagTakenTop(tag: String): String
    fun tagTakenUnder(parent: String, tag: String): String
    fun renameTagTitle(tag: String): String
    val newKindTitle: String
    fun renameKindTitle(kind: String): String
    val save: String
    fun kindTaken(kind: String): String
    fun deleteTagTitle(tag: String): String
    /** [n] sub-tags move to the top level; [first] names the one when [n] is 1. */
    fun deleteTagSubsTop(n: Int, first: String): String
    /** As [deleteTagSubsTop], up under [parent]. */
    fun deleteTagSubsUnder(n: Int, first: String, parent: String): String
    /** The one sub-tag moves up renamed (tags.md decision 4); [parent] null: to the top level. */
    fun deleteTagRenamed(rename: SubTagRenamed, parent: String?): String
    /**
     * [n] sub-tags move up, those in [renames] renamed, each "; “red” becomes …" in turn; one that met another moving up
     * ([SubTagRenamed.alongside]) says "because “grey” moves up too" (provisional wording, for the design pass). [parent]
     * null: to the top level.
     */
    fun deleteTagSubsRenamed(n: Int, renames: List<SubTagRenamed>, parent: String?): String
    /**
     * [items] and [places] (one may be 0) lose the tag; after a rename the sentence names the tag, [renamedFrom].
     * [nothingElse]: says that nothing else changes (never after a rename).
     */
    fun deleteTagLoses(items: Int, places: Int, renamedFrom: String?, nothingElse: Boolean): String
    /** The fields that show on something only through the tag stop showing there: by name, up to three. */
    fun deleteTagFields(names: List<String>): String
    val cantUndo: String
    fun removeKindTitle(kind: String): String
    fun removeKindBody(n: Int): String
    /** The Tags screen's undo bar after a change (owner, 2026-12-06): a tag's kind set or cleared, a move, a rename. */
    fun tagKindSet(tag: String, kind: String): String
    fun tagKindCleared(tag: String): String
    fun tagMovedUnder(tag: String, path: String): String
    fun tagMovedTop(tag: String): String
    fun tagRenamed(before: String, after: String): String
    fun kindRenamed(before: String, after: String): String
    val remove: String
    /** Windows tooltips: the keys of New tag, Rename, Move under… and the parent tag. */
    val keyNewTag: String
    val keyRename: String
    val keyMove: String
    val keyUp: String

    // ---- Settings and the recovery note (docs/design/settings.md) ----

    val settingsTitle: String
    /** Windows: what the back arrow reads ("Back to Search"). */
    val backToSearch: String
    val syncFolder: String
    val syncNone: String
    /** The sync folder's line after a good round: "Synced today, 10:42". */
    fun syncedAt(m: Moment): String
    /** The line while the last round failed: "Last synced yesterday, 18:05"; null: "Not synced yet". */
    fun lastSyncedAt(m: Moment?): String
    val syncing: String
    val syncFailed: String
    val backupFailed: String
    val pickFolderFailed: String
    /** The backup section's refusal: the folder picked is the sync folder. */
    val sameAsSyncFolder: String
    /** The sync section's refusal: the folder picked is the backup folder. */
    val sameAsBackupFolder: String
    /** The backup section's refusals: the folder picked is inside the sync folder, or holds it. */
    val insideSyncFolder: String
    val holdsSyncFolder: String
    /** The sync section's refusals: the folder picked is inside the backup folder, or holds it. */
    val insideBackupFolder: String
    val holdsBackupFolder: String
    val pickFolder: String
    val changeFolder: String
    val stopSyncing: String
    val backupFolder: String
    val backupNone: String
    /** "Last backup today, 03:10"; null: "No backup yet". */
    fun lastBackup(m: Moment?): String
    /** While backups wait for a recovery: "Last backup 1 Dec, 03:10 · new ones wait". */
    fun lastBackupHeld(m: Moment?): String
    val backupWhy: String
    val stopBackups: String
    val language: String
    /** The first language row: the language the device gives, in its own name. */
    fun languageDevice(l: AppLanguage): String
    /** The note's first sentence: the newest kept file named, then how many older ones there are. */
    fun noticeKept(newest: String, older: Int): String
    val noticeSyncTitle: String
    /** What follows [noticeKept] while backups wait with a sync folder set. */
    val noticeSyncBody: String
    val noticeNoSyncTitle: String
    val noticeNoSyncBody: String
    val noticeDoneTitle: String
    /** Once backups go on: how ([by]), and that the damaged file is still kept as [kept]. */
    fun noticeDoneBody(by: ResumedBy, kept: String): String
    val restoreBackup: String
    val startBackupsNow: String
    val hideNote: String
    val restoring: String
    val restoreFailed: String
    fun restoreNotBackup(name: String): String
    /** A backup refused because it is newer than this device's clock. */
    val restoreClockBehind: String
    val startBackupsTitle: String
    /** [day] and [month] (1 to 12) of the last backup; null: none yet, and the first sentence goes. */
    fun startBackupsBody(day: Int?, month: Int?): String
    val keepWaiting: String
    val startBackups: String

    // ---- Windows: a second start while the app is open ----

    val alreadyOpen: String
    /** Windows: the data [folder] cannot be made or written. */
    fun dataFolderUnusable(folder: String): String
    /**
     * Windows: the database file in [folder] would not open for a reason other than damage (a lock, a full disk, a
     * failed set-aside). Nothing was deleted; another program may be holding it.
     */
    fun databaseUnopenable(folder: String): String
    /**
     * The phone: the data would not open for a reason other than damage. No other program can hold the app's own
     * files there, so the likely cause is a full storage; the app tries again when it is opened again.
     */
    val databaseUnopenablePhone: String

    // ---- Places and the Place page (docs/design/places.md, docs/design/place.md) ----

    val navPlaces: String
    val placesTitle: String
    val sitesHeading: String
    /** The heading over the places that are not [sites], if any are shown above it. */
    fun placesHeading(sites: Boolean): String
    /** What a place holds through its tree (places.md decision 3): "14 items · 8 places", a zero part left out, "Empty" for none. */
    fun placeCount(items: Int, places: Int): String
    val newPlace: String
    val newPlaceName: String
    val newPlaceSite: String
    /** Where the new place goes; [site]: the box "A separate site" is ticked. */
    fun newPlaceWhere(site: Boolean): String
    val addPlace: String
    /** The last row of a move picker, while [name] is typed: it makes that place, at the top level. */
    fun newPlaceNamed(name: String): String
    val noPlacesTitle: String
    val noPlacesBody: String
    /** Windows: the pane with no place open. */
    val pickPlace: String
    val placeTitle: String
    val whereItIs: String
    /** Where a place is: "In Home › Bathroom", the path's parts links. */
    val placeInPrefix: String
    val topLevel: String
    val aSite: String
    val movePlace: String
    val addPhoto: String
    val addPhotoTitle: String
    val addFromGallery: String
    val markItems: String
    val placesInside: String
    val itemsInside: String
    /** Under Places inside or Items inside with nothing in it (masculine in Italian, unlike [noneYet]). */
    val noneInside: String
    val placeHere: String
    val itemHere: String
    fun movePlaceTitle(name: String): String
    val findPlace: String
    val thisPlace: String
    val insideThisPlace: String
    val moveHere: String
    val deletePlace: String
    val deletePlaceWindows: String
    fun deletePlaceTitle(name: String): String
    /** A place's delete (place.md decision 8): what moves up to [parent]; a zero part left out. */
    fun deletePlaceBody(items: Int, places: Int, parent: String): String
    /** A site's: its items become unplaced, its places stay, with no site above them. */
    fun deleteSiteBody(items: Int, places: Int): String
    /** A top-level place's (not a site): its items become unplaced, its places move to the top level. */
    fun deleteTopPlaceBody(items: Int, places: Int): String
    /** A place's name left blank: the stored one is kept. */
    fun placeNameNeeded(name: String): String
    /** The typed-word question (place.md decision 9, R152): "Type DELETE to go ahead." */
    fun typeWord(word: String): String
    /** The word to type, in the app's language. */
    val deleteWord: String
    val deletePlaceConfirm: String
    val deleteTagConfirm: String
    /** The photo question (R31) and its two answers: one photo or several. */
    fun photoAsk(name: String, many: Boolean): String
    fun stillRight(many: Boolean): String
    fun itsOutdated(many: Boolean): String
    fun outdatedHint(many: Boolean): String
    val placeDeletedElsewhere: String
    val fieldsLabel: String
    val addField: String
    val fieldGroupDates: String
    val fieldGroupReady: String
    val photoOnItsWay: String
    /** Accessibility: the place's photo. */
    fun photoOf(name: String): String
    /** Accessibility: a place's path part, a link that opens it. */
    fun openPlace(name: String): String
    /** The Item page's Place section (item.md P9). */
    val placeLabel: String
    val move: String
    val takeOut: String
    val putBack: String
    /** Taken out (R30): [path] is its place's path. */
    fun takenOutLine(path: String): String
    val placeIt: String
    /** An earlier value of "away": taken out, or in its place. */
    val takenOut: String
    val inItsPlace: String
    /** The title of the places an item was in before, as earlier values. */
    val earlierPlaces: String
    /** The move picker's groups (P15). */
    val recentPlaces: String
    val allPlaces: String
    /** The earlier values' note (P13). */
    val earlierWhyOwn: String
    val earlierTags: String
    /** Where an earlier value came from (P13). */
    val deviceThisPhone: String
    val deviceThisPc: String
    val devicePhone: String
    val devicePc: String
    val deviceOther: String
    fun valueFromDevice(who: String, date: String): String
    /** A day of another year, and its time ("3 Dec 2025, 14:20"). */
    fun shortDateYear(day: Int, month: Int, year: Int, hour: Int, minute: Int): String

    // ---- Moving several items, from Search (docs/design/search.md S1-S6) ----

    val moveMany: String
    fun moveManyTitle(n: Int): String
    fun movedMany(n: Int, place: String): String
    /** The question about the photos of the places a move left and entered (search.md S3), and its second answer. */
    fun photosStillRight(places: List<String>): String
    fun retakeThem(many: Boolean): String
    val colPlace: String

    // ---- The trash (docs/design/trash.md) ----

    val navTrash: String
    fun trashSummary(n: Int): String
    val trashWhy: String
    fun daysLeft(n: Int): String
    fun restoredIn(name: String, place: String): String
    fun restoredUnplaced(name: String): String
    fun restoredNoPlace(name: String): String
    val emptyTrashAction: String
    val emptyTrashTitle: String
    fun emptyTrashBody(n: Int): String
    val keepThem: String
    val emptyTrash: String
    val trashEmptyTitle: String

    // ---- The Fields screen (docs/design/fields.md) ----

    val navFields: String
    fun fieldsCount(own: Int, presets: Int): String
    val fieldsYours: String
    val fieldsInventory: String
    fun fieldWhere(type: String, tags: List<String>, items: Int, places: Int): String
    fun fieldNameTaken(name: String): String
    /** On the list, after a page left with a name that is [taken]: the field [name] keeps its own. */
    fun fieldNameKept(name: String, taken: String): String
    fun fieldHidden(type: String): String
    val newField: String
    val newFieldMore: String
    val fieldNameLabel: String
    val fieldTypeLabel: String
    /** The seven types of R44, in the data's order: text, number, date, choice list, checkbox, link, web link. */
    val fieldTypes: List<String>
    fun fieldTypeFolded(type: String): String
    val change: String
    // A link field on an item's or a place's page (fields.md decision 10).
    val addLink: String
    val changeLink: String
    val linkTo: String
    /** What the link picker's field is, for a screen reader: it shows [searchPlaceholder]. */
    val linkFindSpoken: String
    val linkIt: String
    val linkedAlready: String
    /** The row of the item, or the [place], whose link it is: nothing links to itself. */
    fun linkSelf(place: Boolean): String
    fun linkNothing(text: String): String
    fun linkRemoved(name: String, field: String): String

    /** The undo bar after a field's ✕ on an item's or a place's page. */
    fun fieldRemovedOne(field: String): String
    fun fieldTypeFixed(type: String): String
    val choicesLabel: String
    val addChoice: String
    val severalPicks: String
    fun choiceCount(n: Int): String
    fun choiceName(n: Int): String
    val unitLabel: String
    val unitNone: String
    val shownAs: String
    val fullDate: String
    val monthYear: String
    val whereItGoes: String
    val notOnTagYet: String
    val addedFromItemPage: String
    /** A preset's name (R45) in this language, by its key; null where the stored name, in English, is the one to show. */
    fun presetName(key: String): String?
    /** A unit's name (R44) beside a number: [one] for the number 1; a unit the app does not know as it is. */
    fun unitName(unit: String, one: Boolean): String
    /** The mark before a number's decimals; the other of '.' and ',' splits thousands. */
    val decimalMark: Char
    /** A date field's value (R109); [day] null: the month and year. [month] is 1 to 12. */
    fun fieldDate(day: Int?, month: Int, year: Int): String
    /** An empty date field's hint: how a date can be typed. */
    fun dateHint(monthYear: Boolean): String
    /** Opens a web link field's address in the browser, and for a screen reader the same with the field's name. */
    val openLink: String
    fun openLinkOf(field: String): String
    fun takeOffTag(name: String): String
    fun onItem(name: String): String
    val shownHeading: String
    val hideField: String
    val hideFieldWhy: String
    /** Where a preset is: on how many single [items] and [places]. */
    fun presetOnSingleItems(items: Int, places: Int): String
    val presetKept: String
    fun removeChoiceTitle(name: String): String
    fun removeChoiceBody(n: Int): String
    val deleteFieldAction: String
    fun deleteFieldTitle(name: String): String
    fun deleteFieldBody(n: Int): String
    val deleteFieldBodyTrash: String
    val deleteField: String
    val pickField: String

    // ---- The camera and a photo opened (docs/design/camera.md) ----

    val flashOff: String
    val flashOn: String
    val gallery: String
    val retake: String
    val usePhoto: String
    /** Accessibility: the camera's ✕ and its shutter. */
    val closeCamera: String
    val takePhoto: String

    /** Over the viewfinder while the camera writes its shot, and over the still while it is stored. */
    val takingPhoto: String
    val savingPhoto: String
    val cameraOffTitle: String
    val cameraOffBody: String
    val openSettings: String
    /** The photo view's title: "Bleach · 1 of 2". */
    fun photoCount(name: String, n: Int, of: Int): String
    /** Windows: the arrow buttons beside that title, read out; their tooltips are the keys that do the same. */
    val previousPhoto: String
    val nextPhoto: String
    val keyLeft: String
    val keyRight: String
    val deletePhotoAction: String
    val deletePhotoTitle: String
    /** What deleting the photo does: from [owner], with its [marks] (none: the clause and the items' line left out). */
    fun deletePhotoBody(owner: String, marks: Int): String
    val deletePhoto: String
    /** The outdated line (decision 5) on the phone: one photo or several. */
    fun photoOutdatedLine(many: Boolean): String
    /** Windows' line where a new photo replaces the one marked (a place, the photo view). */
    val photoOutdatedLineDesk: String
    /** Windows' line where a new photo is added beside the others (an item's page). */
    fun photoOutdatedAddDesk(many: Boolean): String
    val newPhoto: String
    val replacePhoto: String
    val addPhotoFile: String
    /** A photo that could not be added: the file is not a picture, or it failed. */
    val photoNotAPicture: String
    val photoAddFailed: String

    // ---- Marking items on a place's photo (docs/design/camera.md decisions 6–11) ----

    /** Windows' title of the marking screen: "Mark items · Cabinet under the sink". */
    fun markItemsOf(name: String): String
    val markHint: String
    val markHintDesk: String
    fun markedCount(n: Int): String
    /** The place's items with no mark: [names] joined. */
    fun notMarkedYet(names: String): String
    val whichItem: String
    val findAnItem: String
    val inThisPlace: String
    val otherItems: String
    val otherItemsHint: String
    /** How often an item is marked on this photo: "marked once", "marked 2 times". */
    fun markedTimes(n: Int): String
    fun noItemCalled(name: String): String
    fun newItemNamed(name: String): String
    fun madeHere(place: String): String
    val markIt: String
    val makeAndMarkIt: String
    val removeMark: String
    /** Accessibility: a Marked row's ✕. */
    fun removeMarkOn(name: String): String
    fun markRemoved(name: String): String
    fun movedHere(name: String): String
    /** Accessibility: the frame being drawn, and the marking screen's back arrow. */
    val newFrame: String
    val backToPlace: String
    /** Replacing a place's photo that has marks asks first (camera.md "For the build"). */
    val replacePhotoTitle: String
    fun replacePhotoBody(marks: Int): String
    val replacePhotoConfirm: String
}

/**
 * A sub-tag a delete renames: its [name], the [newName] it gets, and the [clash], the name already there, or, when
 * [alongside], the name of another sub-tag moving up with it.
 */
data class SubTagRenamed(val name: String, val newName: String, val clash: String, val alongside: Boolean = false)

/** Which day something happened on, as Settings says it. */
enum class Day { Today, Yesterday, Earlier }

/** When something happened: [day], and the date ([month] 1 to 12) and time on this device's calendar. */
data class Moment(val day: Day, val date: Int, val month: Int, val hour: Int, val minute: Int)

/** "10:42". */
internal fun Moment.clock() = "${hour.toString().padStart(2, '0')}:${minute.toString().padStart(2, '0')}"

fun stringsFor(l: AppLanguage): Strings = when (l) {
    AppLanguage.EN -> EnStrings
    AppLanguage.IT -> ItStrings
}

val LocalStrings = staticCompositionLocalOf<Strings> { EnStrings }
