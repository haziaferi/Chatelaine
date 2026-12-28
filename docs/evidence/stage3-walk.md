# Stage 3 gate: checks, review and walks

Evidence for `SPEC.md`, not a source of rules. The rules that rely on it are R03, R09, R11 (its move part), R21, R29, R30, R31, R41, R44, R52, R93, R96, R100 (stage 3's gate) and R152. The page check ran on 2026-12-15, the other checks and the review from 2026-12-19, on the owner's Windows 11 PC. **The walks below are not done yet: stage 3 stays open until they are.**

## Checks

| Check | Result |
|---|---|
| CI on `main` at `3e5a5ef` (Task 18): every suite, both builds, `noGoogleServices`, CodeQL, publish check | passed |
| The gate branch, every desktop and Android suite and both builds, on this PC, 2026-12-25 | 965 tests, 0 failures, 0 skipped (`core` 34, `data` 374 and 9 on Android, `ui` 428, `androidApp` 99, `desktopApp` 21) |
| Publish check (`tools/publish_check.py`) | 549 files, 0 findings, without the owner's list of private names. Again on 2026-12-27 with that list, over all files and the whole history: 0 findings |
| Every English and Italian string read for streak, guilt or nagging wording (R03) | none. Found: five Italian strings quoted names with “ ” where the rest use « »; fixed |
| Approved pages of stages 2 and 3 rendered and checked (`tools/render_screens.py`, `tools/check_screens.py`), 179 pages, light and dark, 2026-12-15 (R96); seven Item pages of stage 2 share a file name with their stage 3 version, so one version of each was checked | contrast fails 0; phone targets under 40 dp 0; look-alikes 90, each a pair a design record accepts (Item W5, Tags W6 and A10, the delete questions' typed word, "Add photo" and "Add field" beside "Add tag", the selection toolbar's three buttons, a field's name in its row and the Name field, the unit chip, a query word matching a path, Flash and Gallery, the pane's Delete… behind the photo view); size outliers 54: 41 are mark frames, sized by what they stand for (`docs/design/camera.md`), and 1 is Quick add's recorded pane row (`docs/design/quick-add.md` decision 9). **Not yet accepted in a design record: 12**, the taller Search rows that also show the item's place (6), the rows of the marking screen's list (4) and "Open" on its selection bar (2) |
| Spec checker over `SPEC.md`, 2026-12-25 | 0 BLOCK, 0 ASK, 0 REPORT |

The run used the project's own versions, Java 21 and Android platform 37. An earlier one, on 2026-12-19, used a scratch copy set to Java 25 and platform 36, because the PC lacked the real ones then.

## The gate's scenarios in tests

| Rule | Proven by |
|---|---|
| R09, before buying | `PlaceTest.beforeBuyingListsTheCabinet` (data); `beforeBuyingTheCabinetIsLookedUp` on the phone's screens (`PlacePhoneTest`) and on Windows' (`PlacesWindowsTest`): the cabinet opened from Places lists the scale remover logged there |
| R11, the move part | `SearchTest.seasonalSwapMovesTheWinterClothes`, `SearchModelTest.seasonalSwapMovesTheWinterClothes`, `SearchPhoneTest.moveSeveralItemsFromTheToolbar`, `SearchWindowsTest.moveSeveralItemsFromThePane` |
| R44, for items and places | `StageGateTest.everyFieldTypeSurvivesExportAndImport`: a field of each type on an item and on a place, a month-only date and a renamed choice included, the same after a backup is restored on an empty device; `PlaceWindowsTest.aCheckboxAndAChoiceAreFilledIn` |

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

Not done yet. The stage 3 debug build has been on the phone since 2026-12-15, over the stage 2 one; install this branch's build first (`./gradlew :androidApp:installDebug`). Syncthing-Fork shares the sync folder with the PC. Have a backup folder set, with today's backup in it (Settings → Backup folder).

| Step | Expected | Result |
|---|---|---|
| Places → New place: a home (a site), the bathroom in it, "Cabinet under the sink" in that (R111) | each shows inside the one before it, with its path | |
| The cabinet → Item here: three cleaning supplies, scale remover among them. Leave; then Places → home → bathroom → the cabinet (R09) | the three are listed: you can tell the scale remover is there without opening the cabinet | |
| Twelve winter clothes tagged "winter", in the wardrobe. Search "winter", select them all, Move…, a cellar shelf, Move here; then Undo; then move them again (R11, the move part) | all move at once, and the shelf lists them; Undo puts each back; Italian and English both read well | |
| One item: no place yet, then placed, then taken out, then put back (R30) | its state shows each time | |
| Take out on one item, then it is moved with others from Search, then Undo (R30) | it reads "Taken out" again | |
| The cabinet → Add photo → Open camera; refuse the permission, then allow it from Open settings (R41) | refused: the screen says so and offers the gallery; allowed: the camera opens | |
| A photo of the cabinet, flash on, turning the phone while the shutter is still working (R41) | the shot stays through the turn, and the photo is upright | |
| A photo of an item with the camera held sideways, auto-rotate off; Retake; then Use photo (R41) | Retake goes back to the camera; the photo kept is the second one, upright | |
| Mark items on the cabinet's photo: three frames, one on something already in the cabinet, one on something from another place, one with Make and mark it; then a tap inside each (R29, R41) | each tap opens its item; the one from another place is now in the cabinet | |
| A mark removed, then Undo (R41) | it goes, then comes back | |
| An item's photo from the gallery; leave the item and open it again (a photo added in the same visit is not asked about); then change its count and answer "It's outdated"; then "Still right" (R31) | the question comes after the change; the line shows, then goes | |
| The item left and opened again, its count changed, "It's outdated" again, then New photo (R31) | the new photo clears the line | |
| Two items from the cabinet, which has a photo, moved from Search to another place; wait until Undo is gone; then ✕ (R31) | one question about the cabinet's photo, in words that read well; ✕ closes it, and the cabinet's page shows no line | |
| Settings → Fields → New field, once for each type; put them on an item and on the cabinet; fill in each (R44) | every type can be filled in on both, the checkbox and the choice on the place too. The link shows the names of what it points to, and a tap opens one | |
| A date as month and year; a choice renamed, left with Back (R44) | the date shows as month and year; the new name is kept | |
| A backup restored on cleared app data, by adb as in stage 2 (`docs/evidence/stage2-walk.md`, Restore on the phone): no sync folder, the data file overwritten with random bytes, then Restore a backup… with the newest one (R44) | every field value and photo it holds is back | |
| An item deleted, then restored from Settings → Trash; another deleted, then Empty trash; a place deleted (R152) | the first is back in its place; the second is gone; the place asks for the word, and its items go to the place that held it | |
| An item's name changed twice, then the first name restored from Earlier values (R52) | both earlier names are listed; the first is back | |
| Settings → Sync now, with the walk's photos already in the folder (R51) | nothing hangs; the seconds it takes are written here, since no sync was timed on the phone yet | |
| The camera in the phone's light theme, the shutter pressed twice quickly (R41) | the clock and battery can be read; the shutter shows it is working and takes one photo | |
| Every new stage 3 screen with TalkBack on, then in Italian at the largest text size (R154) | TalkBack names each control and its state, and stays inside an open question; **the text already in a field is read out, not only its label** (if it is not, say so: the fix is known and waits for this); nothing is cut off or out of reach | |
| Android's settings → Apps → Chatelaine → Language: Italian, back to the app; then English in the app's Settings, back to Android's page (R18) | the app is in Italian at once, on the screen it was on; Android's page then says English | |
| The phone in English, the app in Italian: a finger held on text in a field; then TalkBack on, through Search and an item (R18) | the menu says Copia and Incolla; TalkBack reads the app with an Italian voice (if it does not, what it does is written here) | |
| Settings → Language: Italiano, through the new screens (R18) | nothing cut off; the Italian of Places, Fields, Trash and the camera reads right (its review was left to this walk) | |
| Search "scale" and read the row, without opening it (R156) | the row says Bathroom › Cabinet under the sink | |

## Walk on the Windows PC

Not done yet. `./gradlew :desktopApp:run` on scratch data (`CHATELAINE_DATA_DIR`), joined to the phone's sync folder.

| Step | Expected | Result |
|---|---|---|
| Places: the cabinet, with its photo and marks | all arrived from the phone; the items listed are the same (R09) | |
| The item and the cabinet that have a field of each type, filled in on the phone; Settings → Fields; then one value changed on the PC (R44) | every value arrived, and Fields lists the phone's fields; the changed value reaches the phone | |
| Settings → Trash: an item deleted on the phone, restored on the PC (R152) | it is listed with its days left, and is back in its place on both | |
| A photo whose file has not synced yet | its placeholder shows, then the photo | |
| A photo added to an item from a file; the photo opened and closed with Esc; Esc again | no camera is offered (R21); the second Esc closes the pane; on the phone the photo arrives upright, without EXIF (R41) | |
| Mark items on Windows: a frame drawn and an item picked; a double-click on it; then the mark selected and Delete (R41) | the double-click opens the item; Delete removes the mark | |
| Several items moved from the pane, then Undo, then moved again (R11) | as on the phone; the move reaches the phone | |
| A note typed on a place, then the window closed and the app started again | the note is there | |
| The name of an item logged on the phone changed twice on the PC; its Earlier values on the PC and on the phone; Restore on the PC (R52) | the PC lists the phone's name as "Phone" and the first PC name as "This PC"; the phone lists neither; Restore brings one back | |
| The app started once on a new scratch data folder with no sync folder, closed, its `chatelaine.db` overwritten with random bytes, and started again; Restore a backup… with the newest backup | the button shows, since the data file was damaged; every field value and photo that backup holds is there (R44) | |
| Settings → Language: Italiano, through the new stage 3 screens; Pick a folder; a right click in a text field (R18) | nothing cut off and no English left; the folder window and the menu are in Italian | |
| Every new stage 3 screen with the keyboard alone (R154) | every action works without the mouse; the focus always shows and stays inside an open question | |

## Approval

The owner's approval of the built screens for v1 (R93), phone and Windows: pending.
