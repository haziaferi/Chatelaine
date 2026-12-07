# Stage 2 gate: checks, timing and walks

Evidence for `SPEC.md`, not a source of rules. The rules that rely on it are R03, R05, R14, R93, R96 and R100 (stage 2's gate). Run from 2026-12-05 on the owner's Windows 11 PC and the owner's phone (API 34).

## Checks

| Check | Result |
|---|---|
| Approved pages rendered and checked (`tools/render_screens.py`, `tools/check_screens.py`), 156 pages after Task 18's additions, 2026-12-06 | look-alikes 16 (Item W5 12, Tags W6 2 and A10 2), size outliers 1 (Quick add decision 9), contrast fails 0, phone targets under 40 dp 0: the recorded exceptions only (R96) |
| Full suite and both builds | `BUILD SUCCESSFUL`, no failing test |
| Platform source sets (R14) | `ui` platform code: each screen's phone and Windows layout, plus three one-line pieces of glue (tooltip, system back, whether an item opens in a pane); `data` platform code: database drivers and file access; the app modules: entry points, the backup worker, data folders. View state, theme and components are common. |
| Every English and Italian string read for streak, guilt or nagging wording (R03) | none: "yet" appears only in factual empty states ("No items yet", "No backup yet"); no counts of days, no exclamation marks, no reminders |

## Timing on the phone

Debug-only "Seed" and "Time" actions in the phone's harness, on cleared app data with no sync or backup folder (the sample items never left the phone; the data was cleared again afterwards). 80 tags, 2 tags per item; each figure is the median of 10 runs after 3 warm-ups, of the database reads the screen makes.

| Read | 1,000 items, before | 1,000 items, after | 5,000 items, before | 5,000 items, after |
|---|---|---|---|---|
| Tags screen (also after a rename) | 55 ms | 7 ms | 250 ms | 18 ms |
| Search, typing a tag name | 93 ms | 32 ms | 451 ms | 117 ms |
| Search, every item (after an import or sync) | 104 ms | 44 ms | 689 ms | 201 ms |

Before the fixes, the search with every item missed the 100 ms bound at 1,000 items. A breakdown showed the time in the name sort (a comparison that lower-cased and looked up accents on every compare) and in reading every item's tags to count them. Three changes, each measured: one sort key per row; a narrower read of each item's tags (a joined query was measured too and was slower, so it was dropped); tag counts made in the database. The order and the counts are unchanged (tests compare them with the old code). At 5,000 items, what remains is reading every item and its tags for the list itself (about 100 ms each).

The 5,000-item figures were accepted by the owner for v1 on 2026-12-06. Loading Search's list in pages for very large collections is noted in `docs/design-register.md` (Refinement pass).

## Walk on the phone

The branch's debug build on a fresh install (app data cleared), walked by the owner on 2026-12-06, with Syncthing-Fork sharing one new, empty folder with the PC.

| Step | Result |
|---|---|
| Settings → Language: Italiano, then English (R18) | the whole interface changed live both ways, no restart; Settings approved |
| Quick add: six items | quick, the keyboard stayed up between names; Search's "Not placed · 6" listed all six; Quick add and Search approved for v1. Found: the keyboard did not start names with a capital; fixed (Quick add and the item's name now start capitalised), and checked on the phone |
| Tags: "sewing", then "red skirt" under it; four items tagged "sewing" at once from the selection toolbar (R05) | the four rows showed "sewing" at once; nothing hard to find. Found: the Add tag picker listed no tags until a letter was typed (fixed: it now lists every tag at once); asked for adding items from a tag's page (built: "Add items…") |
| Two of the sewing items tagged "sewing › red skirt" from Search; "red skirt" and "SEWING" searched; then Tags → red skirt → Add items…: one more ticked, one unticked, back, Keep picking, save (R05) | everything as expected: the picker listed every tag before typing, "red skirt" showed the two, "SEWING" the four, the bar counted "1 picked, 1 unticked", back asked first, and "Show its N items" matched after saving; the picking screen and the tag page with "Add items…" approved for v1. Found: back on Search after "Show its N items" closed the app; fixed (back now clears a narrowed search first) |
| Settings → Language: Italiano, then English, with tags in use (R18); then "sewing" removed from one item from the selection toolbar (R05) | tag names stayed as typed in both languages, only the interface changed; the removal showed its bar with Undo; both as intended |
| An item's count set to "about 3"; a tag deleted; a kind removed (R26, R47, R152) | the count saved, but Search's row does not show it. Removing a tag asked which tag, then acted with no question; a tag's kind changes with no question; a kind no tag has is removed with no question at all. The owner asked for safeguards; built in Task 18 part 3: rows show the count ("≈3", "×3"), removing a kind always asks, and a kind, move or rename change gets an Undo bar (`docs/design/tags.md`, S1–S5); mockups and build walked on the phone and approved for v1 |
| Settings: the sync folder and a backup folder picked (R60, R61) | Settings showed the last sync; a valid backup zip was in the backup folder the same day |

## Walk on the Windows PC

The main branch's desktop app (`:desktopApp:run`) on scratch data folders (`CHATELAINE_DATA_DIR`), sharing the phone's sync folder through Syncthing, walked on 2026-12-06; the phone steps by adb.

| Step | Result |
|---|---|
| Settings: the sync folder and a backup folder picked (R60, R61) | the phone's six items arrived with their tags and counts ("≈3", "×1"); a backup zip was written at once |
| Esc order in the Item pane, Quick add and Tags (W2) | a panel closes first, then the pane or the field's edit, then the page, as designed |
| "red skirt" removed from one item from the selection toolbar on the PC (R05) | the Undo bar named it; the phone showed the change after about 95 s (Syncthing's interval) |
| History (R54): one item renamed on the phone and, seconds later, on the PC before they synced | both showed the later name ("Zip PC"); the phone's Earlier values listed the replaced name, "replaced by a later change on another device"; Restore brought it back, and the restored name reached the PC, with "Zip PC" now among the earlier names |
| A note typed on the PC, the app closed and started again | the note was there |
| Recovery with a sync folder (R50): the data file overwritten with random bytes, then started | the bad file kept as `chatelaine.db.unopenable`, a new one made, every item back from the sync folder; Settings' note: "Backups go on… the damaged file is still kept"; no pointer on Search, since backups were never held (Settings decision 9) |
| Recovery with no sync folder: one item, a backup, the data file overwritten, then started | Search's pointer "Your data file was replaced after damage. Details are in Settings."; the note named the kept file and offered Restore a backup… and Start backups now…, with backups on hold; the backup restored through the picker brought the item back, and the note changed to "Backups go on" |
| The Item pane's Add tag panel at a window about 790 px high | Found: the panel ran past the pane's bottom edge and was cut off (it fitted with the window maximised); fixed: the panel moves up when fewer than three rows fit below its button (`ItemWindowsTest.theAddTagPanelStaysInsideAShortPane`, which failed before the fix with the panel ending 140 dp below a 560 dp pane) |

Noted for the refinement pass: the restore picker opens in Documents, not in the backup folder (`docs/design-register.md`).

The owner approved the Windows layouts for v1 on 2026-12-07, after the walk above.

## Restore on the phone

The phone's own zip picker for a restore, run once by adb on 2026-12-07 with the owner's go-ahead: the debug build of the `stage2/windows-approval-and-cleanup` branch, the app's data cleared, no sync folder.

| Step | Result |
|---|---|
| One item added; a new, empty folder picked as the backup folder | a backup zip was written at once; Settings: "Last backup today" |
| The app stopped, its data file overwritten with random bytes, then started | Search's pointer "Your data file was replaced after damage. Details are in Settings."; the note named the kept file and offered Restore a backup… and Start backups now…, with "new ones wait" under the backup folder |
| Restore a backup… | the system picker opened in the backup folder (where it had last been: the app sets no starting folder); the zip picked; the note changed to "Backups go on", and Search listed the item again ("Not placed · 1") |
