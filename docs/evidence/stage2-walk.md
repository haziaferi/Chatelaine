# Stage 2 gate: checks, timing and walks

Evidence for `SPEC.md`, not a source of rules. The rules that rely on it are R03, R05, R14, R93, R96 and R100 (stage 2's gate). Run from 2026-12-05 on the owner's Windows 11 PC and the owner's phone (API 34).

## Checks

| Check | Result |
|---|---|
| Approved pages rendered and checked (`tools/render_screens.py`, `tools/check_screens.py`), 134 pages | look-alikes 14 (Item W5 12, Tags W6 2), size outliers 1 (Quick add decision 9), contrast fails 0, phone targets under 40 dp 0: the recorded exceptions only (R96) |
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
| An item's count set to "about 3"; a tag deleted; a kind removed (R26, R47, R152) | the count saved, but Search's row does not show it. Removing a tag asked which tag, then acted with no question; a tag's kind changes with no question; a kind no tag has is removed with no question at all. The owner asked for safeguards: to be settled (below the Windows walk, once decided) |

## Walk on the Windows PC

To be recorded.
