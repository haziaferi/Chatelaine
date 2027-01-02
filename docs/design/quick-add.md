# Quick add (R93)

**Status:** v1, provisional. Every layout decision here is a quick fix to get the app working, refined afterwards
(owner, 2026-12-01). Approved 2026-12-01 ("If there are no contradictions and it suits real world case scenarios,
it's confirmed"). On the v1 look (`docs/design/look.md`, `design/stage2/tokens.css`); no new token.

**Pages** (`design/stage2/`, sample data only): phone `quick-add-phone-empty`, `quick-add-phone-added`,
`quick-add-phone-failed`; Windows `quick-add-windows-empty`, `quick-add-windows-added` (inside Search's window).

**Stage 2 function:** add items by name only (R25, R29). Each new item has no place, so it is unplaced (R30) and shows
in Search's "Not placed" filter. Reached from Search's "New item". Not drawn: dictation (stage 8), photos (stage 3).

## Decisions

| # | Decision | Answer |
|---|---|---|
| 1 | Several names in a row | Enter or Add adds the name and clears the field; the cursor and the phone keyboard stay. The items added this visit are listed, newest first; each row opens its Item page |
| 2 | A tag filter active on Search | not given to new items |
| 3 | Leaving | ✕, phone back, or Esc on Windows. A typed name is not lost by one press: on the phone the first back closes the keyboard (Android's own order), on Windows the first Esc clears the field; the next one closes. ✕ never adds: with a name typed and not saved, ✕ and the phone's back ask whether to delete it, with Keep it and Delete (owner, 2026-12-27; `look.md`, "Leaving with something typed"); so for a name whose add just failed. Esc with the focus outside the pane does the same (clears, then closes), after Search's own Esc steps (a panel, the type-ahead, the selection) |
| 4 | A name another item already has | added as its own item (identical things may be separate items, R28); its row says "another item has this name". Names compare as Search does: ignoring case and leading or trailing spaces ("pins " matches "Pins"). A later add of the same name marks the earlier row too |
| 5 | Taking back an add | Search's undo bar, "Added “Seam ripper”" with Undo, for 10 s or until the next add (which brings its own); Undo deletes the item and drops its row. Windows: Ctrl+Z does the same while the field is empty; with text in the field, Ctrl+Z undoes typing. Opening that item, from the list (its row) or, on Windows, from Search (a result or the arrows), ends its undo bar (owner default, 2026-12-02): Undo would otherwise delete an item edited since, by its old name. One bar shows where the undo bar sits: a failed save's bar first; else the most recent event wins. The line after a delete ("Deleted “Pins”", decision 9 and item.md decision 10; with its own Undo, which Ctrl+Z takes while it shows: item.md P12, 2026-12-29) is newer than any add before it, so it ends that add's undo bar (add Pins, add Thimble, open and delete Pins: Quick add says "Deleted “Pins”"); an add after it brings its own undo bar |
| 6 | The screen's title | "New item", the same words as Search's button |
| 7 | Back on Search | Search as it was left; the new items are in "Not placed" |
| 8 | Phone layout | the field and Add at the bottom, above the keyboard, as on Search. The keyboard's action key is Go (an arrow), handled as Add, so the keyboard stays up |
| 9 | Windows layout | in Search's item pane (`size-pane`): "New item" or Ctrl+N turns the pane into Quick add, with the phone's content (title and ✕, field and Add, this visit's items, the undo bar at the pane's foot). The results, the search and the filters stay as they are. A click on a result, or the arrow keys in Search, show that item in the pane; "New item" or Ctrl+N brings Quick add back with this visit's list, and so does ✕ or Esc on that item, or its delete, here or on another device, after which Quick add says so where its undo bar sits (owner default, 2026-12-02: the visit is never left open out of sight). The visit ends on Esc or ✕. Size exception (R96): the pane's rows are the pane's width, not the results' |
| 10 | The field's focus | the build's focus ring, as on the buttons; the same on every text field of this kind (Search's, and the tag pickers' fields) |
| 11 | The field's label | the title "New item" names the field (`aria-labelledby`); the placeholder stays. A visible label is for the refinement pass |
| 12 | A failed save | the name stays in the field; "Couldn’t save “Thimble”. Tap Add to try again." (Windows: "Press Enter to try again.") where the undo bar sits, with a warning icon and an edge in `colour-error` (Task 16, `look.md`) so it does not look like the undo bar. Add retries; the bar has no button of its own |

## Elements

| Test tag | Purpose | Phone token | Windows token |
|---|---|---|---|
| `quick-screen` | the phone's screen | the whole screen | — |
| `quick-pane` | Quick add in Search's item pane | — | `size-pane` wide |
| `quick-title` | the title, which also names the field | type `title` | the pane's title, type `title` (as the Item page's `item-title` in the pane) |
| `quick-close` | nav/back (✕, read "Close") | `size-target` square | same, tooltip Esc |
| `quick-add` (Search) | nav/quick-add | as on Search | as on Search, tooltip Ctrl+N; pressed (fill `colour-selected`, edge `colour-ink`) while the pane holds Quick add |
| `quick-field` | item/name, no icon | as `search-field`, with the focus ring; the keyboard's action key is Go, handled as Add, so the keyboard stays up | same; Enter adds |
| `quick-add-item` | item/add, the primary | height `size-target`, type `action`, fill `colour-accent`, at least 120 wide; disabled while the field is empty (no fill, `colour-edge` outline, label `colour-sub`) | same, at least 96 wide (the pane's width) |
| `quick-empty-title`, `quick-empty-body` | the first-visit hint | as `empty-title`, `empty-body` | the body line only |
| `added-count` | the heading over this visit's items | type `meta-strong`, `colour-sub` | same |
| `added-N` | item/open | Search's phone row: name, then "–" for no place, read out "not placed" (and the same-name note) | the same row form, the pane's width |
| `undo-text`, `undo` | the undo bar after an add; edit/undo | as Search's undo bar, above the field | at the pane's foot; tooltip Ctrl+Z |
| `save-failed-text` | a failed save | the undo bar's place; warning icon `size-icon`, edge `colour-error` (Task 16; built in Task 17), padding `space-m` `space-l`, type `meta`, `role="alert"`, announced again on each failed attempt | same, at the pane's foot |
| `save-failed-icon` | the failure bar's warning icon | `size-icon`, `colour-error` (Task 16) | same |

Two widths are not tokens on purpose: the phone's Add at least 120 wide and the pane's at least 96 (Search's toolbar
buttons wrap below 120).

## Strings

| Key | English | Italian |
|---|---|---|
| `quickAddTitle` | New item | Nuovo oggetto |
| `itemName` (placeholder, a11y) | Item name | Nome dell’oggetto |
| `add` | Add | Aggiungi |
| `quickEmptyTitle` | Add items by name | Aggiungi oggetti |
| `quickEmptyBody` (phone) | Tap Add after each name. New items go to Not placed until they have a place. | Tocca Aggiungi dopo ogni nome. I nuovi oggetti sono in Senza posto finché non gliene viene assegnato uno. |
| `quickEmptyBodyWindows` | Press Enter after each name. New items go to Not placed until they have a place. | Premi Invio dopo ogni nome. I nuovi oggetti sono in Senza posto finché non gliene viene assegnato uno. |
| `addedCount` | Added just now · %d | Aggiunti ora · %d |
| `sameName` | another item has this name | un altro oggetto ha questo nome |
| `addedItem` | Added “%s” | Aggiunto «%s» |
| `saveFailed` (phone) | Couldn’t save “%s”. Tap Add to try again. | Non è stato possibile salvare «%s». Tocca Aggiungi per riprovare. |
| `saveFailedWindows` | Couldn’t save “%s”. Press Enter to try again. | Non è stato possibile salvare «%s». Premi Invio per riprovare. |
| `keyNew` (Windows tooltip) | Ctrl+N | Ctrl+N |
| `keyUndo` (Windows tooltip) | Ctrl+Z | Ctrl+Z |

`notPlaced`, `undo` and `close` are Search's. The per-platform texts are separate keys: `quickEmptyBody` and
`saveFailed` on the phone, `quickEmptyBodyWindows` and `saveFailedWindows` on Windows.

## Checks

```
All approved pages (Search and Quick add), light and dark:
look-alikes 0, size outliers 1 (the pane's rows, decision 9), contrast fails 0, phone targets under 40 dp 0
```

Layout: phone at 320 and 412 dp, normal and twice the text size, keyboard up; Windows at 1280 and 1920. No fit errors.
Kept: › repeats on every row (one meaning: opens the item); the drawn keyboard is the phone's; with the field empty,
Add is disabled, so the undo bar and the hint outweigh it; the pane is a quarter filled until more is added.
WCAG 2.2 AA pass done: decisions 10–12 answer its three gaps. Against SPEC: R14, R18, R25, R28, R29, R30, R94, R95 pass;
R96 with the recorded exception. One design review (design-critique-plus); its fixes are in.

## For the refinement pass

- A visible label over the field (decision 11).
- Windows: an editable new row at the top of the results (File Explorer's way), sketched on 2026-12-01; it needs a rule
  for new items under a tag filter they don't carry.
- The same-name note could name the other item's tags, or open it; or a suggestion while typing.
- Windows: Esc or ✕ right after Enter waits for that save before the pane closes. Text typed into the field in that
  short wait is dropped when the save succeeds and the pane closes (a v1 choice; a failed save keeps the pane open,
  the name back in the field).
- Phone: back right after Add leaves at once; if that save then fails, Quick add opens again with the failure bar and
  the name, wherever the user is (a v1 choice, so a failed save is never lost). "New item" tapped while that save is
  still running takes the same visit up again, its list included, instead of starting an empty one. A save that failed
  a moment before back, too late for the bar to be seen, counts as one that failed after (2026-12-26).
