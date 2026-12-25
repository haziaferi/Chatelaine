# Stage 3 gate: checks, review and walks

Evidence for `SPEC.md`, not a source of rules. The rules that rely on it are R03, R09, R11 (its move part), R44, R52 and R100 (stage 3's gate). Checks and review run on 2026-12-19 on the owner's Windows 11 PC. **The walks below are not done yet: stage 3 stays open until they are.**

## Checks

| Check | Result |
|---|---|
| CI on `main` at `3e5a5ef` (Task 18): every suite, both builds, `noGoogleServices`, CodeQL, publish check | passed |
| The gate branch, every desktop and Android suite, on this PC | 964 tests, 0 failures, 0 skipped (`core` 34, `data` 374 and 9 on Android, `ui` 428, `androidApp` 98, `desktopApp` 21) |
| Publish check (`tools/publish_check.py`) | 549 files, 0 findings; with no local deny list on this PC, so names are only caught by pattern |
| Every English and Italian string read for streak, guilt or nagging wording (R03) | none. Found: five Italian strings quoted names with “ ” where the rest use « »; fixed |
| Approved pages rendered and checked (`tools/render_screens.py`, `tools/check_screens.py`) | not run: the tools are local and not on this PC. Each stage 3 round's own results are in its record in `docs/design/` |

The local run used a scratch copy of the branch set to Java 25 and Android platform 36, because this PC has neither Java 21 nor platform 37; the project itself is unchanged. CI on the branch is the run on the real versions.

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
| An app opened after an item's 30th day in the trash deleted it for good before reading the sync folder, so an item restored on the other device was lost on both (R152) | the trash is emptied of old items only after a sync has read the folder, or with no folder when the trash is read (`LocalAppDataTest.aRestoreInTheFolderIsReadBeforeTheTrashIsPurged`, `TrashModelTest.theSessionLeavesThePurgeToTheSync`) |
| A device started later put back the names of Inventory's preset fields renamed elsewhere, and showed hidden ones again (R45) | a preset nobody has changed gives way to any change (`LocalAppDataTest.aNewDeviceKeepsTheRenamedPresets`) |
| What was typed on a Place page was lost when the Windows app closed or Android ended the phone's | saved as on the Item page (`ItemPagesTest.closingTheAppSavesThePlacePage`, `theBackgroundSavesThePlacePage`) |
| A field's new name, or a choice's, was lost when the page was left by Back, Esc or another row | saved on leaving (`FieldsWindowsTest.escSavesTheNameTyped`; the choice's name has no test of its own) |
| Undo of a move, from Search or a mark, lost "Taken out", and failed partway when an old place had gone (R30) | one write puts back both (`SelectionModelTest.undoOfAMovePutsBackTakenOut`, `RegionsModelTest.undoOfAMarkPutsBackTakenOut`) |
| Two quick taps on Add or Mark it could make two | the second does nothing (`PlaceModelTest`, `PlacesModelTest`, `RegionsModelTest`; the same guard on a new field has no test of its own) |
| After the photo view on Windows' Place pane, Esc, Delete and the arrows did nothing until a click | the keys come back (`PlaceWindowsTest.escAfterThePhotoViewClosesThePane`) |
| Replace… in the photo view of one of several photos then showed another photo | the new one shows (`PhotoWindowsTest.replacingInTheViewShowsTheNewPhoto`) |
| Turning the phone right after the shot could drop it; leaving the camera fast could leave it on | fixed by reading; no test reaches the real camera, so the phone walk checks it |

Left open, in `docs/design-register.md`: seven smaller points, under Stage 3.

## Walk on the phone

Not done yet. Have a backup folder set first, with today's backup in it (Settings → Backup folder).

| Step | Expected | Result |
|---|---|---|
| Places → New place: a home (a site), the bathroom in it, "Cabinet under the sink" in that (R111) | each shows inside the one before it, with its path | |
| The cabinet → Item here: three cleaning supplies, scale remover among them. Leave; then Places → home → bathroom → the cabinet (R09) | the three are listed: you can tell the scale remover is there without opening the cabinet | |
| The cabinet → Add photo → Open camera; refuse the permission once, then allow it; take the photo, turning the phone right after the shot (R41) | refused: the screen says so and offers the gallery; allowed: the shot stays through the turn, and the photo is upright | |
| Mark items: a frame on two of the supplies; then a tap on a mark on the place's photo (R41) | the item opens | |
| An item's photo from the gallery; then change its count and answer "It's outdated"; then "Still right" (R31) | the question comes after the change; the line shows, then goes | |
| Search "winter" (or its tag), select several, Move…, Move here, then Undo, then move them again (R11, the move part) | all move at once; Undo puts each back; Italian and English both read well | |
| Take out on one item, then it is moved with others from Search, then Undo (R30) | it reads "Taken out" again | |
| Settings → Fields → New field, once for each type; put them on an item and on the cabinet; fill in each (R44) | every type can be filled in on both, the checkbox and the choice on the place too | |
| A date as month and year; a choice renamed, left with Back (R44) | the date shows as month and year; the new name is kept | |
| An item deleted, then restored from Settings → Trash; a place deleted (R152) | back in its place; the place asks for the word, and its items go to the place that held it | |
| Settings → Language: Italiano, through the new screens (R18) | nothing cut off; the Italian of Places, Fields, Trash and the camera reads right (its review was left to this walk) | |

## Walk on the Windows PC

Not done yet. The phone and the PC share the sync folder.

| Step | Expected | Result |
|---|---|---|
| Places: the cabinet, with its photo and marks | all arrived from the phone; the items listed are the same three (R09) | |
| A photo added to an item from a file; the photo opened and closed with Esc; Esc again | no camera is offered (R21); the second Esc closes the pane | |
| Several items moved from the pane, then Undo (R11) | as on the phone | |
| A note typed on a place, then the window closed and the app started again | the note is there | |
| An item's name changed on the PC; its Earlier values on the PC and on the phone (R52) | the PC lists the old name, "This PC"; the phone lists none for it | |
| The app started on a scratch data folder (`CHATELAINE_DATA_DIR`) with no sync folder; Restore a backup… with the newest backup | every field value and photo that backup holds is there (R44) | |
