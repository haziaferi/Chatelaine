# Search and results, with the selection toolbar (R93)

**Status:** v1, provisional (owner: picks are temporary until the app is complete). Phone layout approved 2026-11-30;
Windows layout approved 2026-11-30. Both on the v1 look (`docs/design/look.md`, `design/stage2/tokens.css`).

**Approved pages** (`design/stage2/`, sample data only):
- Phone: `search-phone-results`, `-selected`, `-typing`, `-add-tag`, `-remove-tag`, `-undo`, `-empty-items`,
  `-empty-results`, `-empty-unplaced`.
- Windows: `search-windows-results`, `-selected`, `-typing`, `-add-tag`.

**Stage 2 functions** (purpose map, R100): search items by name or tag, with sub-tags (R81); see items not yet placed
(the unplaced inbox); add or remove tags on several items at once (R05). Also: the way to Quick add, Tags and Settings;
each row opens its Item page; the empty states; a one-line pointer to Settings while backups wait for a recovery (`docs/design/settings.md`, decision 9).
Not drawn: house or floor filter, bulk field edits, expiring soon. Moving several items, matching the place path and
the place on each result came in stage 3 (below, "Stage 3 additions").

## Decisions (owner, 2026-11-30: "If there are no contradictions and it suits real world case scenarios, use default")

| # | Decision | Answer |
|---|---|---|
| 1 | Where the search field sits on the phone | at the bottom, with the filters and New item: all in thumb reach, typed text right above the keyboard |
| 2 | How selecting starts on the phone | a long press on a row; the check boxes appear then. A box on every row was the round's default, but it breaks R95 (search is daily, bulk tagging monthly) |
| 3 | The selection when the search changes | kept; the toolbar and the sheet titles count every selected item, shown or not |
| 4 | Where Quick add starts | "New item" beside the search field |
| 5 | The word for unplaced | "Not placed" on the filter (the SPEC's state stays "unplaced"; the Item page uses the same words); a row in a list shows "–" and reads out "Not placed": a result (S5), and since 2027-01-02 (owner) a tag's picking screen, with its places as here, Quick add's rows, links and the trash |
| 6 | Removing a tag | pick it from the selected items' tags, then an Undo bar for 10 s (longer when Android's "Time to take action" setting asks for it; the same holds for every undo bar and notice) or until the next action |
| 7 | Windows: results alone or with the item | with the item beside them (the Item page's Windows layout, Task 12, fills the panel) |
| 8 | Windows: selecting | the box shows under the pointer and on every row while selecting; Ctrl- and Shift-click; Ctrl+A selects all results; Esc clears; on a touch screen, a long press starts selecting, as on the phone |
| 9 | Windows: keyboard | Ctrl+F puts the cursor in the field; arrow keys move between rows, Enter opens the item, Space selects; a result reached with Tab takes the same keys (2026-12-28); after a delete the arrows go on from where the item was (2026-12-29) |
| 10 | Windows: adding a tag | a panel under "Add tag", with the same type-ahead as the phone. In Add tag, Enter (Done on the phone) puts on the tag with exactly the name typed, or adds it as a new tag when no tag has it. |
| 11 | Windows: a click while selecting (build, owner kept the default) | a plain click shows the row in the item pane; Ctrl-click toggles it; Shift-click selects the range from the last row clicked (File Explorer's way) |
| 12 | Windows: what the item pane shows (build) | the Item page itself, editable (`docs/design/item.md` W1) |
| 13 | The search field's focus (Quick add's WCAG pass, owner 2026-12-01) | the build's focus ring, as on the buttons (the always-on underline shows no change on focus) |
| 14 | Windows: the pane while adding (`docs/design/quick-add.md` decision 9) | "New item" or Ctrl+N puts Quick add in the pane; a click on a result shows that item there; "New item" or Ctrl+N brings Quick add back with its list, and so does ✕ or Esc on that item |
| 15 | The order of results and tags (owner 2026-12-02, after the Quick add walk) | by name: case ignored, a common accented letter with its plain letter ("Èlica" among the E's), numbers by value ("box 2" before "box 10"); equal but for an accent, the plain one first; then by id. The same order everywhere a list is by name |
| 16 | Windows: the window (owner, 2026-12-27) | opens with the size and place it had, maximised if it was; kept on this PC only. If that screen is no longer there, it opens in the middle, no larger than the screen. Never smaller than 900 × 600, or than the screen's free area when that is smaller |
| 17 | Windows: starting the app while it is open (owner, 2026-12-27) | the open window comes to the front, also when it was minimised, and the second start ends without a word. If the first is closing, the second waits for it, up to about 8 seconds, then opens. `alreadyOpen` ("Chatelaine is already open.") shows only when neither works |

## Elements

| Test tag | Purpose | Phone token | Windows token |
|---|---|---|---|
| `search-screen` | Windows: the screen itself, which takes its keys | — | the whole window |
| `top-title` | the screen's title | type `title` | type `title` |
| `nav-tags`, `nav-settings` | nav/tags, nav/settings (icon and word) | height `size-target`, type `body`, icon `size-icon` | same |
| `find-row` | Windows: the search row (the field and New item) | — | at most `size-content` wide, padding `space-gutter` `space-s` |
| `search-field` | search/text (underline in `colour-accent`) | height `size-target`, type `body`, rule `size-rule-strong` | same |
| `quick-add` | nav/quick-add | height `size-target`, type `action`, radius `radius-control`, edge `colour-edge` | same |
| `filter-tag` | filter/remove (a picked tag) | height `size-target-min`, type `meta`, fill `colour-selected`, edge `size-rule-strong` `colour-ink`, radius `radius-chip` | same |
| `filter-not-placed` | filter/not-placed (toggle, pin icon `size-icon-small`) | height `size-target-min`, type `meta`, edge `colour-edge`; on: fill `colour-selected`, edge `colour-ink` | same |
| `result-count` | the number of results | type `meta`, `colour-sub` | same |
| `row-N` | item/open (the › at its end) | name type `name`, tags type `meta` `colour-sub` (then the count, "≈3" for an estimate or "×3" exact, read out "about 3" / "3", owner 2026-12-06; then "–" for no place, read out "not placed"), padding `space-m`, rule `colour-rule` | a grid row: Name, Tags (with the count and "–"), ›; the open row marked by a `size-rule-strong` bar in `colour-ink` |
| `row-N-select` | select/toggle (only while selecting) | box `size-target`, drawn `size-check`, radius `radius-box`; on: filled `colour-ink` | also under the pointer |
| `sel-count` | the selection count | type `meta-strong` | same |
| `select-all` | select/all | height `size-target`, type `meta`, edge `colour-rule` | same, tooltip Ctrl+A |
| `select-clear` | select/none (✕) | `size-target` square | same, tooltip Esc |
| `tag-remove` | tag/remove (opens the list) | height `size-target`, type `action`, edge `colour-edge` | same |
| `tag-add` | tag/add (stage 3: outlined, the toolbar's three buttons equal; Stage 3 additions, decision S1) | height `size-target`, type `action`, edge `colour-edge` | same |
| `suggest-tag-N` | search/pick-tag | height `size-target`, type `body`, count `meta` | in a panel under the field, `size-panel-wide` |
| `suggest-panel` | Windows: the type-ahead's panel under the field | — | `size-panel-wide`, edge `colour-edge`, radius `radius-control` |
| `sheet-title`, `sheet-close` | the sheet's title, sheet/close | type `title`; ✕ `size-target` | a panel under "Add tag", `size-panel` (`pop-title`, `pop-close`) |
| `tag-panel` | Windows: the "Add tag" or "Remove tag" panel | — | `size-panel`, under the toolbar's buttons, down to the window's bottom gutter at most |
| `sheet-field` | tag/text | as `search-field` | `pop-field` |
| `pick-N`, `pick-new` | tag/pick (a sub-tag by its path, "sewing › buttons"), tag/new | height `size-target`, "on 1 of 2" type `meta` | same |
| `remove-N` | tag/unassign | height `size-target`, "on 2 of 2" type `meta` | Windows: the same list in a panel |
| `undo-text`, `undo` | the undo bar, edit/undo | fill `colour-selected`, edge `colour-edge`, type `meta`; Undo type `action` | same |
| `search-failed-text`, `search-failed-icon` | a tag write that failed | the undo bar's place: Quick add's failure bar (warning icon `size-icon`, edge `colour-error` (Task 16), padding `space-m` `space-l`, type `meta`, `role="alert"`, announced again on each failure) | same |
| `unsaved-text`, `unsaved-icon`, `unsaved-open` | an Item page closed unsaved; item/open | the undo bar's place: the failure bar (as above) with Open, the undo bar's button (type `action`, height `size-target`) | same |
| `empty-title`, `empty-body` | the empty states | type `name`; body type `meta` `colour-sub` | same |
| `clear-search` | search/clear | as `select-all` | same |
| `recovery-note`, `recovery-settings` | the recovery pointer; nav/settings | edge `colour-edge`, type `meta`; the button as `nav-settings` | same |
| `item-pane` | Windows: the item beside the results | — | `size-pane`, a `size-rule` bar in `colour-rule` at its start; holds the Item page (`docs/design/item.md` W1) or Quick add (`docs/design/quick-add.md` decision 9); empty, with the line after a delete at its foot |

On Windows the search row is at most `size-content` wide. Three numbers in the pages are not tokens on purpose: the widths below which the field (176 dp) and the toolbar's buttons (120 dp) wrap onto their own line, and the drawn phone keyboard (280 dp), which is the phone's, not the app's. Built so on the phone on 2026-12-25
(`ButtonFlow`; `FIELD_MIN`): until then the toolbar cut "Aggiungi etichetta" short, and the field could shrink under 176. Since 2026-12-27 the field
also goes onto its own line when its hint would not fit beside "New item": "Cerca oggetti, posti…" needs about 187 dp. At a larger
text size the hint takes as many lines as it needs, and the field grows with it.

**Another search starts at its top (2026-12-28).** When the words, the tag filters or "Not placed" change, the list goes to
its first result; without that it stays at the item it showed, with the results before it out of view. Back from another
screen the list is where it was, and on Windows the open item's row still comes into view. The same holds in "Add items…".

**A crowded phone (R154, 2026-12-28).** From 1.3 times the text size, when a screen is less than 360 dp high for each
time (at twice the text, with the keyboard up), the field, the buttons under it and at least part of the list keep their
place, and the rest scrolls with the list: the title, the count, the notices, an empty list's words. What is typed takes
the list to its first result, with the title a scroll above it; the suggested tags take at most half of the height over
the field, and the selection toolbar at most half of the screen's. The same holds in "Add items…". In Quick add the
title and ✕ stay, and the count or the empty text scrolls; in the trash the title stays, and the line under it and
"Empty trash…" scroll with the list. At any text size, after "Add tag" or "Remove tag", which keep the selection, the undo bar has its room before the toolbar.

The phone's tag sheets sit over the results, which stay dimmed and inert while a sheet is open; the approved pages draw the dimmed backdrop alone, so the checks measure the sheet. The selection toolbar sits under the list on the phone (below the filters and the field); on Windows it takes the
filters' place above the list, so the list does not move. The sheet's dimming layer needs a token (Task 8): drawn in
`colour-ink` at 32%, it lightens the screen in the dark theme.

## The selection toolbar, one component

Hidden when nothing is selected. With N selected: the count, "Select all M" (all results), clear, and an action slot.
In stage 2 the slot holds "Remove tag" and "Add tag"; stage 3 puts "Move…" first (decision S1). "Add tag" opens a tag picker: type-ahead over `matchingTags`,
each tag with how many of the selected items carry it, and "Add «text» as a new tag". "Remove tag" lists `tagCounts`
of the selected items as "on 2 of 3". One pick applies to all selected items in one action (R05). The slot's
contract, for stage 4's photo proposals (accept, delete):

```kotlin
data class ToolbarAction(val testTag: String, val label: String, val destructive: Boolean, val onClick: () -> Unit)
```

## States

Results (no selection); selecting (boxes on every row, the toolbar); typing (matching tags above the field on the
phone, under it on Windows; matching items in the list); the add-tag picker; the remove-tag list; the undo bar after a
tag put on or taken off; no items yet (with the recovery pointer while backups wait for a recovery); no results; nothing unplaced (the filter on,
count 0).

- **A tag write that failed** (Add tag, a new tag, Remove tag, Undo; build): the sheet or panel closes as after any
  pick (an item's or a place's own Add tag stays open and says it itself: `docs/design/item.md`, "States"), nothing is half done, and the Item page's `itemActionFailed` shows where the undo bar sits, on Quick add's
  failure bar (warning icon and edge in `colour-error` (Task 16), read out at once, a new bar for each failure). It stays for 10 s at most, as the
  undo bar, and ends sooner with the next tag write or a change of the selection. Where the undo bar sits, one thing
  shows at a time: the undo bar after a tag is put on or taken off, then the line after a delete (phone; a delete here ends an older undo
  bar, so its own Undo shows at once: 2026-12-29, `docs/design/item.md` P12), then an Item page closed
  unsaved, then this bar, so it never hides the other two; the photo question after a move (S3) comes last, since it
  waits for its answer however long and would hide them all. A new place not saved from Move's picker ("New place “…”",
  build) leaves the picker open, to be tried again: on the phone this bar shows in the sheet, under its title, and not at
  the foot; on Windows at the foot, as the picker is a panel beside it.
- **An Item page closed unsaved** (`docs/design/item.md`, "A save that fails"): the failure bar, not the undo bar, with
  `itemSaveFailedNamed` and Open, where the undo bar sits.
- **A new tag's name** (owner, 2026-12-02). A tag's name is its own among its siblings (the tags with the same parent,
  or the top-level tags): "fabric › red" and "paint › red" may both exist. The data layer refuses a new tag, or a
  rename, that would match a sibling's name (compared as names are everywhere: case and outer spaces ignored); a sync
  can still bring two siblings of one name together (two devices). The picker makes a top-level tag, so "Add «text»
  as a new tag" shows only for a name no top-level tag has, checked against every top-level tag, not the matches
  listed (they follow the typing 150 ms late), and not before those names are read (a failed read is tried again
  shortly). Typing "buttons" when only "sewing › buttons" exists lists that sub-tag and offers a new "buttons" too. If a
  top-level tag of the name exists when the new tag is asked for, it is put on instead (one written exactly so first).
- **Paths in the pickers.** A sub-tag shows its path, as on a row ("sewing › buttons"), in the Add and Remove pickers,
  in the type-ahead's matching tags and on a filter chip, so two sub-tags of the same name ("fabric › red", "paint › red")
  tell apart. A top-level tag shows its name alone.
- **Enter in Add tag** (decision 10; build, 2026-12-30): the name typed is compared as everywhere, case and outer spaces
  ignored, with every tag, not only those listed so far. A top-level tag of that name goes before a sub-tag, and a
  sub-tag counts when it is the only one of that name. Enter does nothing, and Done only hides the phone's keyboard,
  when several sub-tags have the name and no top-level tag does (the list tells them apart by their paths), when the
  item, the place or the field has the tag already, and with nothing typed. The same on an item's, a place's and a
  field's Add tag.
- **The Add picker before typing** (phone walk, 2026-12-06): every tag, by path, each with how many of the selected
  items carry it; typing narrows the list.
- **Back clears a selection with Undo** (owner, 2026-12-06): back (Esc on Windows) clears the selection and leaves the
  undo bar, "Selection cleared · Undo", for 10 s or until the next action; Undo brings the selection back. No question
  first: Search is daily, and a slip of back costs one tap to undo. ✕ on the toolbar clears without it (a deliberate
  clear). Where the undo bar sits, it comes after a tag's undo and before the line after a delete, which ends it
  when it comes later.
- **Back clears a narrowed search before leaving** (phone walk, 2026-12-06): with text, a tag filter or "Not placed"
  on and nothing selected, back drops them all, as "Clear search" does; the next back leaves the app. Tags' "Show its
  items" lands here with a filter, and back used to close the app from it.

## Interactions

**Phone:** tap a row to open its Item page; long-press a row to start selecting (it becomes selected); while selecting,
tap a row or its box to toggle it; ✕ clears; back clears the selection first, then a narrowed search, then leaves. Type in the field: matching
tags show above it, two and a half rows of them at most and the rest by scrolling, so the field and the results stay in
view over a keyboard (2026-12-25); tap one to make it a filter chip; tap a chip's ✕ to drop it. "Not placed" toggles the
inbox filter. Back from an item, a place or any other page finds the list where it was left (2026-12-25; every screen).
**Windows:** as above with the mouse, plus the box under the pointer, Ctrl- and Shift-click, Ctrl+A, Esc, Ctrl+F,
arrows, Enter, Space; a long press on a touch screen. Esc or a click outside closes a panel. Ctrl+Z takes back what the
undo bar shows, a bulk move, a tag added or removed, or a selection cleared, when no text field has the focus (2026-12-25).

## Strings

| Key | English | Italian |
|---|---|---|
| `searchTitle` | Search | Cerca |
| `navTags` | Tags | Etichette |
| `navSettings` | Settings | Impostazioni |
| `searchPlaceholder` (stage 3; until then "Find items or tags" / "Trova oggetti o etichette"; shorter since 2026-12-27, to fit the field) | Find items, places… | Cerca oggetti, posti… |
| `searchSpoken` (a11y: the field's name) | Find items, tags or places | Cerca oggetti, etichette o posti |
| `newItem` | New item | Nuovo oggetto |
| `filterNotPlaced` | Not placed · %d | Senza posto · %d |
| `notPlaced` | not placed | senza posto |
| `filterTakenOut` | Taken out · %d | In uso · %d |
| `putBackMany` | Put back %d items (1: "Put back 1 item") | Riposti %d oggetti (1: "Riposto 1 oggetto") |
| `countSpoken` (a11y: a row's count read out; shown "≈3" / "×3" in every language) | about %d / %d | circa %d / %d |
| `removeFilter` (a11y) | Remove filter %s | Togli il filtro %s |
| `itemCount` | %d items / 1 item | %d oggetti / 1 oggetto |
| `selectedCount` | %d selected | %d selezionati / 1 selezionato |
| `selectAll` | Select all %d | Seleziona tutti (%d) |
| `clearSelection` (a11y) | Clear selection | Deseleziona tutto |
| `selectItem` (a11y) | Select %s | Seleziona %s |
| `tagAdd` | Add tag | Aggiungi etichetta |
| `tagRemove` | Remove tag | Togli etichetta |
| `addTagTitle` | Add a tag to %d items | Aggiungi un’etichetta a %d oggetti |
| `removeTagTitle` | Remove a tag from %d items | Togli un’etichetta da %d oggetti |
| `tagsOnSelected` | Tags on the selected items | Etichette degli oggetti selezionati |
| `tagName` (a11y) | Tag name | Nome dell’etichetta |
| `onCount` | on %1$d of %2$d | su %1$d di %2$d |
| `addAsNewTag` | Add “%s” as a new tag | Aggiungi «%s» come nuova etichetta |
| `tagsHeading` | Tags | Etichette |
| `itemsHeading` | Items | Oggetti |
| `removedTag` | Removed “%1$s” from %2$d items | Tolta l’etichetta «%1$s» da %2$d oggetti |
| `addedTag` | Added “%1$s” to %2$d items (1: "to 1 item") | Aggiunta l’etichetta «%1$s» a %2$d oggetti (1: "a 1 oggetto") |
| `selectionCleared` | Selection cleared | Selezione azzerata |
| `undo` | Undo | Annulla |
| `close` (a11y) | Close | Chiudi |
| `emptyItemsTitle` | No items yet | Ancora nessun oggetto |
| `emptyItemsBody` | Add your first one by name with New item. | Aggiungine uno con Nuovo oggetto. |
| `emptyResultsTitle` | Nothing matches “%s” | Nessun risultato per «%s» |
| `emptyResultsBody` (stage 3: "Search looks in names, tags, places, notes and fields."; once entry 51 of `docs/fresh-eyes-2026-12-25.md` is built) | Search looks in item names, tags and places. | La ricerca comprende i nomi degli oggetti, le etichette e i posti. |
| `clearSearch` | Clear search | Cancella la ricerca |
| `emptyUnplacedTitle` | Everything has a place | Ogni cosa ha il suo posto |
| `emptyUnplacedBody` | New items without a place show up here. | Qui compaiono i nuovi oggetti senza posto. |
| `recoveryPointer` (reworded in Task 16; it shows until backups go on) | Your data file was replaced after damage. Details are in Settings. | Il file dei dati era danneggiato ed è stato sostituito. I dettagli sono nelle Impostazioni. |
| `searchSyncStopped` | Sync has stopped working. See Settings. | La sincronizzazione non funziona più. Vedi Impostazioni. |
| `searchBackupStopped` | Backups have stopped working. See Settings. | I backup non funzionano più. Vedi Impostazioni. |
| `colName`, `colTags` (Windows) | Name, Tags | Nome, Etichette |
| `keyFind` (Windows tooltip) | Ctrl+F | Ctrl+F |
| `keySelectAll` (Windows tooltip) | Ctrl+A | Ctrl+A |
| `keyEscape` (Windows tooltip) | Esc | Esc |
| `menuCut`, `menuCopy`, `menuPaste`, `menuSelectAll` (Windows: the menu of a right click in a text field) | Cut, Copy, Paste, Select all | Taglia, Copia, Incolla, Seleziona tutto |
| `alreadyOpen` (Windows) | Chatelaine is already open. | Chatelaine è già aperta. |
| `dataFolderUnusable` (Windows) | Chatelaine cannot use its data folder: %s | Chatelaine non può usare la sua cartella dei dati: %s |

## Stage 3 additions (round B, approved 2026-12-14)

Phone and Windows, approved with the defaults ("use the defaults for v1"); critiqued before review (three independent
passes) and checked for colour, type and layout. Pages (`design/stage3/`, sample data only): phone `search3-phone`,
`-selected`, `-move`, `-moved`, `-outdated`, `-place-match`, `-place-match-full`, `-no-match`; Windows
`search3-windows` (and `-wide`), `-selected`, `-move`, `-moved`, `-outdated`, `-place-match`, `-no-match`.

| # | Decision | Answer |
|---|---|---|
| S1 | The selection toolbar | Move…, Add tag and Remove tag, three equal outlined buttons in that order (stage 2 had Add tag filled). The slot's actions are `ToolbarAction`s as before |
| S2 | Moving several items | Move… opens the place picker (the Item page's, with the last places used on this device under "Recent places", then "All places"), titled "Move 3 items to…", "Move here" at its foot; then the undo bar "Moved 3 items to Cabinet under the sink · Undo" (10 s, as a tag removal). On Windows the open item's pane closes while items are selected, and the picker opens in its place, holding Tab while it is open (2026-12-28), so the Place column stays in view and one Move… shows |
| S3 | The photo question after a bulk move | one question for the whole move, shown once Undo's time is over, about the photos of the places the items left and entered: "Do the photos of Chest of drawers and Closet still show what’s in them?" (names up to 3, else "of 4 places") / Still right · Retake them. "Retake them" raises the outdated flag on each (R31). Not asked about the moved items' own photos, and not at all when none of the places has a photo. A single Move… on the Item page asks the same, where that page's photo question sits. A ✕ closes the question without an answer: no flag changes, and it is not asked again for that move. A photo is asked about once in a visit to Search, which ends when another screen opens (R31); on Windows the items open in its pane are in the same visit, for their own photos too (P14), also when one is opened again (kept as built, 2026-12-28). A photo added since the visit began, or while Undo showed, is not asked about. The question takes at most half of the height left and scrolls in it, so the field and New item keep their room at large text (R154); a question still open takes in the next move's places, and drops a place that gets a new photo or its flag meanwhile (2026-12-28, build) |
| S4 | How search matches | every word typed must match somewhere in the item's name, its tags (with their parents, as stage 2) or its place path; case and accents are ignored ("cafe" finds "Café"). The matched words are bold in the name, the tags and the place. The field reads "Find items, places…". Words also match an item's notes and its text and choice fields (R81); a row found only there says which. A tag on a place matches for every item inside it (R81) |
| S5 | The place on each result | under the name on the phone, in a Place column on Windows: the last two parts of the path ("Bathroom › Cabinet under the sink"); the full path when a word matched a part above those two ("**Home** › Bathroom › Cabinet under the sink"); "Taken out"; "–" for an item with no place, read out "Not placed" (owner, 2026-12-30). On the phone it is in `colour-ink`, darker than the tags above it (owner, 2026-12-30). One flat list in stage 2's order, with the items found only through a note or a field after the others, no headings by place |
| S6 | Nothing found | "Nothing matches “zipper”" / "Search looks in names, tags, places, notes and fields." with Clear search |
| S7 | Adding a tag to several items | the undo bar "Added “red” to 34 items · Undo" (10 s, as a tag removal). It counts the items that did not have the tag, and Undo takes it off exactly those |
| S8 | What is still out | a filter "Taken out · 12" beside "Not placed", shown only while something is taken out (R30). With it on, the toolbar's first button is "Put back" in place of Move…: it puts every selected item back in its own place in one action, with the undo bar "Put back 12 items · Undo" (10 s) |
| S9 | A taller row with a place (R96) | on the phone every result has the place line (S5), so its row is one line of text taller than stage 2's rows and those of lists that show no place, such as a tag's items (on 6 drawn pages): the height follows the lines, so a row with no tags is no taller than it needs |

| Test tag | Purpose | Phone token | Windows token |
|---|---|---|---|
| `search-move` | item/move-many, "Move…" | the toolbar's outlined button, height `size-target`, type `action` | same |
| `result-N-place` | the place on a row | type `meta`, `colour-ink`, under the tags line | the Place column, type `meta`, `colour-sub` |
| `move-title`, `move-close`, `move-field`, `move-earlier-heading`, `move-earlier-N`, `move-all-heading`, `move-N`, `move-new`, `move-none`, `move-confirm` | the picker: title, close, find a place, "Recent places" and their rows, "All places", place rows, a new place of the name typed, "No places yet", item/move-here (the primary) | the Item page's move sheet | the Item pane's move picker, in the pane's place |
| `undo-text`, `undo` | "Moved 3 items to …", edit/undo | stage 2's undo bar | same |
| `outdated-text`, `outdated-close`, `outdated-keep`, `outdated-raise` | the photo question; its ✕; photo/keep, photo/outdated | the Item page's photo question (outlined buttons) | same |

| Key | English (Italian with Task 14) |
|---|---|
| `moveMany` | Move… |
| `moveManyTitle` | Move %d items to… |
| `movedMany` | Moved %1$d items to %2$s |
| `photosStillRight` | Do the photos of %s still show what’s in them? (1: "Does the photo of A still show what’s in it?"; 2: "A and B"; 3: "A, B and C"; more: "of %d places"). Italian: Le foto di %s sono ancora giuste? (1: "La foto di A è ancora giusta?"; more: "di %d posti"); for one place the answer is singular too: "È ancora giusta" |
| `stillRight`, `retakeThem` | Still right · Retake them (one place: "Retake it") |
| `colPlace` (Windows) | Place |

Build (Task 14): on Windows, selecting closes the item that was open; a click, Enter or the arrows on a row while
selecting still show that row's item (decision 11), as an explicit open. Italian with the build: Sposta… · Sposta %d
oggetti in… · Spostati %d oggetti in %s · Da aggiornare · Posto (the photo
question's Italian is in the table).

The bars after a failed tag write and for an Item page closed unsaved use the Item page's keys (`itemActionFailed`,
`itemSaveFailedNamed`, `itemSaveFailedMore`, `openItem`; `docs/design/item.md`), as does the line after a delete
(`deletedItem`, `deletedElsewhere`; its Undo failed: `itemActionFailed`). On Windows that line stays at the empty
pane's foot while selecting (2026-12-29).

## Checks

```
Approved pages (design/stage2/search-*), light and dark:
look-alikes 0, size outliers 0, contrast fails 0, phone targets under 40 dp 0
```

Layout (`ck layout`): phone at 320 and 412 dp, normal and twice the text size, keyboard up; Windows at 1280 and 1920.
No fit errors. Kept: rows (two lines) are taller than the 48 dp buttons; one glyph keeps one meaning (› opens, ✕ clears
or closes); open panels and sheets cover what is under them while open; the Windows item pane holds the Item page
(`docs/design/item.md`), or Quick add, and is empty after ✕, Esc or a delete. Made with visual-craft's measures and the
v1 tokens; this screen's critique was one quick pass (v1, short rounds).
