# Stage 3 gate: checks, review and walks

Evidence for `SPEC.md`, not a source of rules. The rules that rely on it are R03, R09, R11 (its move part), R18, R21, R28, R29, R30, R31, R32, R41, R44, R45, R46, R51, R52, R56, R93, R96, R100 (stage 3's gate), R152, R154 and R156. The page check ran on 2026-12-15, the other checks and the review from 2026-12-19, on the owner's Windows 11 PC. **The walks below are not done yet: stage 3 stays open until they are.**

## Checks

| Check | Result |
|---|---|
| CI on `main` at `3e5a5ef` (Task 18): every suite, both builds, `noGoogleServices`, CodeQL, publish check | passed |
| The gate branch, every desktop and Android suite and both builds, on this PC, 2026-12-25 | 965 tests, 0 failures, 0 skipped (`core` 34, `data` 374 and 9 on Android, `ui` 428, `androidApp` 99, `desktopApp` 21) |
| CI on `main` at `f163bcd`, 2026-12-30, with the owner's answers built since the review: every suite, both builds, lint, CodeQL, publish check | passed |
| Publish check (`tools/publish_check.py`) | 549 files, 0 findings, without the owner's list of private names. Again on 2026-12-27 with that list, over all files and the whole history: 0 findings |
| Every English and Italian string read for streak, guilt or nagging wording (R03); those added or changed since, read on 2027-01-02 | none. Found in the first reading: five Italian strings quoted names with “ ” where the rest use « »; fixed |
| Approved pages of stages 2 and 3 rendered and checked (`tools/render_screens.py`, `tools/check_screens.py`), 179 pages, light and dark, 2026-12-15 (R96); seven Item pages of stage 2 share a file name with their stage 3 version, so one version of each was checked | contrast fails 0; phone targets under 40 dp 0; look-alikes 90, each a pair a design record accepts (Item W5, Tags W6 and A10, the delete questions' typed word, "Add photo" and "Add field" beside "Add tag", the selection toolbar's three buttons, a field's name in its row and the Name field, the unit chip, a query word matching a path, Flash and Gallery, the pane's Delete… behind the photo view); size outliers 54: 41 are mark frames, sized by what they stand for (`docs/design/camera.md`), and 1 is Quick add's recorded pane row (`docs/design/quick-add.md` decision 9). 12 are accepted since 2027-01-02: the taller Search rows that also show the item's place (on 6 pages; `docs/design/search.md` S9), the rows of the marking screen's list (on 4 pages) and "Open" on its selection bar (on 2 pages; both `docs/design/camera.md` decision 12) |
| Spec checker over `SPEC.md`, 2026-12-25 | 0 BLOCK, 0 ASK, 0 REPORT |

The run used the project's own versions, Java 21 and Android platform 37. An earlier one, on 2026-12-19, used a scratch copy set to Java 25 and platform 36, because the PC lacked the real ones then.

## The gate's scenarios in tests

| Rule | Proven by |
|---|---|
| R09, before buying | `PlaceTest.beforeBuyingListsTheCabinet` (data); `beforeBuyingTheCabinetIsLookedUp` on the phone's screens (`PlacePhoneTest`) and on Windows' (`PlacesWindowsTest`): the cabinet opened from Places lists the scale remover logged there |
| R11, the move part | `SearchTest.seasonalSwapMovesTheWinterClothes`, `SearchModelTest.seasonalSwapMovesTheWinterClothes`, `SearchPhoneTest.moveSeveralItemsFromTheToolbar`, `SearchWindowsTest.moveSeveralItemsFromThePane` |
| R44, for items and places | `StageGateTest.everyFieldTypeSurvivesExportAndImport`: a field of each type on an item and on a place, a month-only date and a renamed choice included, the same after a backup is restored on an empty device; `PlaceWindowsTest.aCheckboxAndAChoiceAreFilledIn`; links and emptied values as R44's Evidence says |
| R156, find by name | `SearchPhoneTest.findByName`, `SearchWindowsTest.findByName`: "scale" typed, and the row reads Bathroom › Cabinet under the sink |

## Review of the stage's code

Two reviews of everything stage 3 added (data; screens). Each fault below was confirmed in the code and fixed. Each test named failed before its fix, except `TrashModelTest.theSessionLeavesThePurgeToTheSync`, which needs the fix to compile.

| Found | Fixed, with its test |
|---|---|
| A checkbox or choice field on a place could not be filled in (R44) | both save, as on an item (`PlaceWindowsTest.aCheckboxAndAChoiceAreFilledIn`) |
| An app opened after an item's 30th day in the trash deleted it for good before reading the sync folder, so an item restored on the other device was lost on both (R152) | the trash is emptied of old items only after a sync has read the folder, or with no folder when the trash is read (`LocalAppDataTest.aRestoreInTheFolderIsReadBeforeTheTrashIsPurged`, `TrashModelTest.theSessionLeavesThePurgeToTheSync`, `onlyASyncFolderMakesTheSessionWait`) |
| A device started later put back the names of Inventory's preset fields renamed elsewhere, and showed hidden ones again (R45) | a preset nobody has changed gives way to any change (`LocalAppDataTest.aNewDeviceKeepsTheRenamedPresets`) |
| What was typed on a Place page was lost when the Windows app closed or Android ended the phone's | saved as on the Item page (`ItemPagesTest.closingTheAppSavesThePlacePage`, `theBackgroundSavesThePlacePage`) |
| A field's new name, or a choice's, was lost when the page was left by Back, Esc or another row | saved on leaving by Back, ✕ or another row (`FieldsWindowsTest.theCloseButtonSavesTheNameTyped`; the choice's name has no test of its own); since 2026-12-25 Esc puts the saved name back instead (`FieldsWindowsTest.escPutsTheNameBackThenCloses`, `docs/design/fields.md` decision 9) |
| Undo of a move, from Search or a mark, lost "Taken out", and failed partway when an old place had gone (R30) | one write puts back both (`SelectionModelTest.undoOfAMovePutsBackTakenOut`, `RegionsModelTest.undoOfAMarkPutsBackTakenOut`) |
| Two quick taps on Add or Mark it could make two | the second does nothing (`PlaceModelTest`, `PlacesModelTest`, `RegionsModelTest`; the same guard on a new field has no test of its own) |
| After the photo view on Windows' Place pane, Esc, Delete and the arrows did nothing until a click | the keys come back (`PlaceWindowsTest.escAfterThePhotoViewClosesThePane`) |
| Replace… in the photo view of one of several photos then showed another photo | the new one shows (`PhotoWindowsTest.replacingInTheViewShowsTheNewPhoto`) |
| Turning the phone right after the shot could drop it; leaving the camera fast could leave it on | the first fix covered only a shot already written; since 2026-12-25 a turn no longer starts the screen anew (`CameraPhoneTest.turningThePhoneKeepsTheActivity`). No test reaches the real camera, so the phone walk checks both |

Left open, in `docs/design-register.md`: six smaller points, under Stage 3. A seventh, clearing a number, a date or a web link, was decided on 2026-12-27 (R44).

## Walk on the phone

Not done yet. Install `main`'s build first, on the walk's phone by its serial number, since `installDebug` alone installs on every phone connected (`ANDROID_SERIAL=SERIAL ./gradlew :androidApp:installDebug`). The step that restores a backup clears the app's data, so it has a part of its own, after the Windows walk. Start from a fresh install with no data. Syncthing-Fork shares one new, empty folder with the PC and with no other device. Every adb command names the walk's phone (`adb -s SERIAL …`), and the owner says first which phone that is.

| Step | Expected | Result |
|---|---|---|
| Settings → Sync folder: the new, empty folder picked (R51) | its line reads “Synced …”; what the next steps add arrives in the folder | |
| Places → New place: a home (a site); then, on the page that opens, Place here: the bathroom; in it, "Cabinet under the sink" (R111) | the new place's page opens by itself; each shows inside the one before it, with its path | |
| The cabinet → Item here: three cleaning supplies, one after the other in the same sheet, scale remover the last; Undo on it, then add it again; the sheet closed. Leave; then Places → home → bathroom → the cabinet (R09) | the sheet stays open and the keyboard stays up between names; each name added shows with Undo for 10 seconds; the three are listed: you can tell the scale remover is there without opening the cabinet | |
| Item here again, the phone held sideways | the field, what was added and Undo are in view above the keyboard | |
| Places → Find a place: a word of the bathroom's path and one of the cabinet's name; tap the cabinet; back; clear the field (R32) | the cabinet shows with its path, and a tap opens it; the whole list comes back | |
| "A separate site" ticked on a top-level place's page, then unticked (R32) | Places shows it as a site, then not; what it holds stays | |
| A name typed in New item, New place, Item here, New tag, Rename and New field, then each left by ✕, by back and, but for New item, which fills the screen, by a tap outside | it asks first: Keep it goes back to the text, Delete closes and adds nothing; with nothing typed it closes at once | |
| Twelve winter clothes tagged "winter", in the wardrobe. Search "winter", select them all, Move…, a cellar shelf, Move here; then Undo; then move them again (R11, the move part) | all move at once, and the shelf lists them; Undo puts each back; Italian and English both read well | |
| Another item's Place it…: Recent places; then a place that does not exist typed, New place “…”, and Move here (R29) | the cellar shelf is among the recent ones; the new place is made and picked, and after Move here the item is in it | |
| Several items selected in Search, one of them tagged "winter" already; Add tag "winter"; then Undo (R05) | the bar counts only those that did not have it; Undo takes it off those and leaves it on the one | |
| One item: no place yet, then placed, then taken out, then put back (R30) | its state shows each time | |
| Take out on one item, then it is moved with others from Search, then Undo (R30) | it reads "Taken out" again | |
| The cabinet → Add photo; refuse the permission, then allow it from Open settings (R41) | no sheet comes first; refused: the screen says so and offers the gallery; allowed: the camera opens | |
| A photo of the cabinet, flash on, turning the phone while the shutter is still working (R41) | the shot stays through the turn, and the photo is upright | |
| A photo of an item with the camera held sideways, auto-rotate off; Retake; then Use photo (R41) | Retake goes back to the camera; the photo kept is the second one, upright | |
| Mark items on the cabinet's photo: three frames, one on something already in the cabinet, one on something from another place, one on a new thing, its name typed and then the keyboard's Done; a tap on a frame; then back on the cabinet's page, a tap inside each frame on its photo (R29, R41) | Done makes the new item and marks it; the tapped frame is selected, without handles, with Open and Remove mark below; on the cabinet's page each tap opens its item; the one from another place is now in the cabinet, and one question comes about the photo of the place it left, if that has one | |
| A mark removed, then Undo (R41) | it goes, then comes back | |
| An item's photo from the gallery; leave the item and open it again (a photo added in the same visit is not asked about); then change its count and answer "It's outdated"; then "Still right" (R31) | the question comes after the change; the line shows, then goes | |
| The item left and opened again, its count changed, "It's outdated" again, then New photo (R31) | the new photo clears the line | |
| Two items from the cabinet, which has a photo, moved from Search to another place; wait until Undo is gone; then ✕ (R31) | one question about the cabinet's photo, in words that read well; ✕ closes it, and the cabinet's page shows no line | |
| On a place with a photo: something added with Item here; in another visit, one of its items moved away from the item's own page (R31) | the question comes once in each visit, the first only after the sheet is closed | |
| On an item with a photo: its name, its notes, a tag and Take out changed (R31) | no question comes | |
| An item with a photo, a count of 3, a tag, a note and a filled-in field, left and opened again once it has them all: Split into separate items, then Undo; then split again (R28, R31) | each of the three has the tag, the note, the field and its value; Undo takes the copies back; one question about the photo | |
| Settings → Fields → New field, once for each type, and the link twice: with Several picks ticked, and without; put them on an item and on the cabinet; fill in each (R44) | after Add field the cursor is in the field; every type can be filled in on both, the checkbox and the choice on the place too. The link shows the names of what it points to, and a tap opens one | |
| The link with Several picks: another thing linked, one taken off with ✕, then Undo; the one without, with Change…; the linked item deleted, then restored (R44) | what is linked already is greyed; Undo puts the link back; Change… replaces the one; a deleted item leaves the field and comes back with its restore | |
| The web link opened (R44) | the browser opens on it | |
| A date as month and year, then one typed 31/3/27 (31.3.27 or 31-3-27 if the keyboard has no /); a choice renamed, left with Back (R44) | the first shows as month and year, the second as 31 Mar 2027; the new name is kept | |
| The number, the date and the web link emptied and left; then ✕ beside a field added to this item only, and Undo; a field that comes from a tag (R44, R46) | each stays empty, on the PC too; the field goes and comes back with its value; the tag's field has no ✕ | |
| Add tag: a tag's exact name and the keyboard's Done; then a new name and Done (R46) | the first goes on, the second is made and goes on; the sheet stays open | |
| An item deleted from its page, Undo on the line; deleted again, then restored from Settings → Trash; another deleted, then Empty trash (R152) | the delete acts at once, with no question; Undo brings it back; restored, it is back in its place; emptying asks first, and the other is gone | |
| The same Undo after an item opened from a place's page, and after one just made in New item (R152) | the line shows on the screen one comes back to, and Undo works there | |
| A place that holds things, a tag in use and a site deleted; then an empty place and an unused tag (R152) | the first three ask for the word; the place's items go to the place that held it, the site's are unplaced; the empty ones get a plain question with no word | |
| An item's name changed twice, then the first name restored from Earlier values (R52) | both earlier names are listed, each with “This phone”; the first is back | |
| Settings open, with the walk's photos already in the folder: leave the app and come back, and time the sync folder's line from “Syncing…” to “Synced …” (R51, R56) | nothing hangs; the seconds it takes are written here, since no sync was timed on the phone yet | |
| The camera in the phone's light theme, the shutter pressed twice quickly (R41) | the clock and battery can be read; the shutter shows it is working and takes one photo | |
| Every screen of the Approval table with TalkBack on, then in Italian at the largest text size, the camera's viewfinder included (R154) | TalkBack names each control and its state, and stays inside an open question; **the text already in a field is read out, not only its label** (if it is not, say so: the fix is known and waits for this); nothing is cut off or out of reach | |
| The edges, icons, states and focus marks looked at in both themes, outdoors or by a window (R154) | each can be told from its ground | |
| Android's settings → Accessibility → Time to take action: 30 seconds; a tag removed (R154) | Undo stays that long | |
| Android's settings → Apps → Chatelaine → Language: Italian, back to the app; then English in the app's Settings, back to Android's page (R18) | the app is in Italian at once, on the screen it was on; Android's page then says English | |
| The phone in English, the app in Italian: a finger held on text in a field; then TalkBack on, through Search and an item (R18) | the menu says Copia and Incolla; TalkBack reads the app with an Italian voice (if it does not, what it does is written here) | |
| Settings → Language: Italiano, through the new screens (R18) | nothing cut off; the Italian of Places, Fields, Trash and the camera reads right (its review was left to this walk) | |
| A delete question that asks for the word left open while the language changes in Android (R18, R152) | it asks for the word in the new language | |
| Search "scale" and read the row, without opening it (R156) | the row says Bathroom › Cabinet under the sink | |
| The taps of R09, R156 and the move part of R11 counted, from the screen the app opens on (R91) | the three counts are written here. They have no limit yet: the runs of R09 and R11 (`docs/purpose-map/maps/cand-purpose.json`) use the Homepage, the Place map and Running out and wear, which are not built, and R156 has no run there | |

## Walk on the Windows PC

Not done yet. `./gradlew :desktopApp:run` of `main` on a new scratch data folder (`CHATELAINE_DATA_DIR`), with the PC's copy of the phone's sync folder picked in Settings → Sync folder.

| Step | Expected | Result |
|---|---|---|
| Places: the cabinet, with its photo and marks | all arrived from the phone; the items listed are the same (R09) | |
| The item and the cabinet that have a field of each type, filled in on the phone; Settings → Fields; then one value changed on the PC (R44) | every value arrived, and Fields lists the phone's fields; the changed value reaches the phone | |
| Settings → Trash: an item deleted on the phone, restored on the PC (R152) | it is listed with its days left, and is back in its place on both | |
| A photo whose file has not synced yet (R56) | its placeholder shows, then the photo | |
| A photo added to an item from a file; the photo opened and closed with Esc; Esc again | no camera is offered (R21); the second Esc closes the pane; on the phone the photo arrives upright, without EXIF (R41, R56) | |
| Mark items on Windows: a frame drawn, a click on an item in the list, then Enter; a double-click on the mark; then the mark selected and Delete (R41) | Enter marks it; the double-click opens the item; Delete removes the mark | |
| The photo view of an item with two photos: the arrow buttons beside the title, then ← and → (R41) | both go through the photos; a button is disabled at its end | |
| Several items moved from the pane, then Undo, then moved again (R11) | as on the phone; the move reaches the phone | |
| Search "scale" and read the row, without opening it (R156) | the row says Bathroom › Cabinet under the sink | |
| Places → Find a place with the keyboard alone; New place; "A separate site" ticked and unticked on its pane (R32) | the place opens with Enter; the new one opens in the pane; the list follows the box | |
| Item here on a place with a photo: two names with Enter, Ctrl+Z in the empty field, then ✕ (R31) | the panel stays open; Ctrl+Z takes back the last one; the photo question comes after closing | |
| The place's other pages opened in the pane and this one again, then something else added; then the same after opening Search and coming back (R31) | no second question in the first case, one in the second | |
| A link added with the keyboard: Add link…, a name typed, Tab to its row, Enter, Enter again; Esc in the picker; ✕ on a link and Ctrl+Z (R44) | the first Enter picks the row and the second links it, Esc closes only the picker, Ctrl+Z puts the link back | |
| The web link opened (R44) | the browser opens on it | |
| An item split, then Ctrl+Z; a field taken off with ✕, then Ctrl+Z; an item deleted, then Ctrl+Z (R28, R46, R152) | each comes back whole | |
| An empty place and an unused tag deleted, then a place that holds things (R152) | a plain question with Keep it focused, then one that asks for the word | |
| A name typed in New place and in New tag, then each left by Esc, by ✕ and by a click outside; in New field, by Esc, by ✕ and by a click on another field | it asks first; Keep it goes back to the text; with nothing typed it closes at once | |
| A name typed in New item, then ✕; Keep it; then Esc twice | ✕ asks first, and Keep it goes back to the text; the first Esc only clears the field, the second closes the pane | |
| A note typed on a place, then the window closed and the app started again | the note is there | |
| The window closed at once after a move of many items | the app ends without an error, and nothing is lost at the next start | |
| The name of an item logged on the phone changed twice on the PC; its Earlier values on the PC and on the phone; Restore on the PC; then the name changed on the phone too, and its Earlier values there (R52) | the PC lists the phone's name as "Phone" and the first PC name as "This PC"; the phone lists neither; Restore brings one back; after its own change the phone lists the PC's name as “Windows PC” | |
| Settings → Backup folder: a new, empty folder picked, outside the sync folder | a backup is written at once: “Last backup today”, and the zip is in the folder | |
| The app started once on another new scratch data folder with no sync folder, closed, its `chatelaine.db` overwritten with random bytes, and started again; Restore a backup… with the backup just made | the button shows, since the data file was damaged; every field value and photo that backup holds is there (R44) | |
| The same on one more new scratch data folder, the window closed at once after the backup is picked (R44) | the app ends without an error; at the next start the data is there, or Restore a backup… is still offered and brings it back | |
| Settings → Language: Italiano, through the new stage 3 screens; Pick a folder; a right click in a text field (R18) | nothing cut off and no English left; the folder window and the menu are in Italian | |
| Every screen of the Approval table with the keyboard alone (R154) | every action works without the mouse; the focus always shows, and Tab stays inside an open question, a side panel and the photo view | |
| The edges, icons, states and focus marks of the same screens looked at with Windows in light, then in dark mode (R154) | each can be told from its ground | |

Not walked, since nobody can cause it by hand: the line at the foot of a screen after a save that failed (seen in tests only; its place above the phone's own bar never), and the trash after 30 and 37 days (tests with a set clock).

## Approval

The owner approves each built or changed screen in each layout (R93), and says whether it feels busy (R03: a yes keeps the stage open until the screen is changed) and whether two things on it look alike that should not (R96, for what was built without a drawing). All pending.

| Screen | Phone | Windows | Busy? |
|---|---|---|---|
| Places, New place | | | |
| Place, with Place here and Item here | | | |
| Item, with its fields, Split and Earlier values | | | |
| Search, selecting, and the Move and tag pickers | | | |
| New item | | | |
| Tags | | | |
| Fields, New field | | | |
| Link to… | | | |
| Camera | | not on Windows (R21) | |
| Photo view | | | |
| Mark items | | | |
| Trash | | | |
| Settings | | | |

## Last, on the phone: a backup restored

Not done yet. After both walks, since it clears the app's data.

| Step | Expected | Result |
|---|---|---|
| Settings → Backup folder: a new, empty folder picked | a backup is written at once: “Last backup today”, and the zip is in the folder | |
| The app's data cleared on the walk's phone only, which the owner confirms again first, by adb with its serial number in every command (`adb -s SERIAL …`), as in stage 2 (`docs/evidence/stage2-walk.md`, Restore on the phone): no sync folder, the data file overwritten with random bytes, then Restore a backup… with that backup (R44) | every field value and photo of both walks is back | |
