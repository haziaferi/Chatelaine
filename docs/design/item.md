# The Item page (R93)

**Status:** v1, provisional. Every layout decision here is a quick fix to get the app working, refined afterwards
(owner, 2026-12-01). Phone approved 2026-12-02 ("If there are no contradictions and it suits real world case scenarios,
use default"); Windows approved 2026-12-02, its decisions settled by the design skills ("Yes, settle them that way and go
ahead"). On the v1 look (`docs/design/look.md`, `design/stage2/tokens.css`); no new token.

**Pages** (`design/stage2/`, sample data only): phone `item-phone`, `item-phone-about`, `item-phone-name-blank`,
`item-phone-undo`, `item-phone-split`, `item-phone-split-pick`, `item-phone-split-done`, `item-phone-earlier`,
`item-phone-delete`; Windows `item-windows` (and `-wide`), `item-windows-undo`, `-name-blank`, `-split`, `-earlier`,
`-delete` (inside Search's window).

**Stage 2 functions:** edit the name and the notes; record how many, exact or "about" (R26); tag and untag; split a set
of identical things into separate items (R28); restore a value another device's later edit replaced (R54); delete
(R152; at once, with Undo, since P12). Not drawn (R95): place, move, away, photos (stage 3), custom fields (stage 3), expiry and wardrobe
dates (later). Reached from a Search result (phone: its own screen; Windows: Search's item pane).

## Decisions

| # | Decision | Answer |
|---|---|---|
| 1 | Saving | each field saves on its own: on Enter (Name, How many), on leaving the field, or on leaving the page. No Save button. In Notes, Enter makes a new line |
| 2 | A blank name | refused: "An item needs a name. “Pins” is kept." under the field (`role="alert"`, warning icon and edge in `colour-error` (Task 16), as Quick add's failure bar); the stored name stays |
| 3 | How many | − and + around the number, and an About switch (Search's chip, a check mark and `colour-selected` when on). An empty number is "not counted"; About needs a number: it is not shown with no number or at 0, and − is disabled at 0 or with no number (build) |
| 4 | Earlier values | an "Earlier values" text button (clock icon) beside the label of a field that has any. Its sheet shows "Now: …" and each value another device's later edit replaced, with its date and Restore (outlined: there may be several). Only those values are kept (R54); this device's own earlier edits are not |
| 5 | Tags | one row per tag (Search's tag icon, the tag's path) with ✕; removing one drops its row and shows Search's undo bar for 10 s. Add tag opens Search's tag sheet (Windows: Search's panel) for this one item; it does not offer the tags the item already has. As on Search (its "A new tag's name"), a name is refused only among siblings and the new tag is a top-level one: a name a top-level tag has offers no new tag (so a top-level tag the item carries offers nothing), while a name only a sub-tag has offers a new top-level tag (build; owner, 2026-12-02). After a pick or a new tag the sheet stays open, its field emptied, for the next one; ✕, back or a tap on the scrim closes it. The picker for several selected items in Search still closes after one pick |
| 6 | Split | shown while there is something to split: a count of 2 or more, or no count. A counted item splits into its count ("Makes 3 items of 1 (How many is 3)."); one with no count gets a picker from 2, and so does an "about" count, the picker starting at its number, up to 999 (an "about 2000" starts at 999; build) (the copies are exact counts of 1; the data layer accepts any number of parts for an "about" count, Task 13). "Make N items" confirms; the undo bar follows ("Split “Pins” into 3 items"), and Undo deletes the copies and gives the item back its count and About as they were. Every item has the name, place, notes, tags and fields with their values (R28); what is typed on the page is saved before the sheet opens, so the sheet offers the count as typed and every item has the typed values; when a save fails the sheet stays shut and the failure bar shows. A blank name, or a value that does not read as its type, is put back as on leaving the field, and the sheet opens |
| 7 | After a delete | (it asked first until 2026-12-29: P12) After a delete the page closes back to the screen it was opened from: Search, or on the phone the page it was opened from (Quick add's list, a place, a link on another item). It says "Deleted “Pins”" for 10 s where its undo bar sits, with Undo (P12) (Windows: the pane empties and the same line shows at the pane's foot; an item shown over a Quick add visit gives the pane back to Quick add, which shows the line where its undo bar sits) |
| 8 | Where delete sits | phone: at the page's end, under a rule, an underlined text button with a bin icon. Windows: in the pane's header, "Delete…" |
| 9 | The title | "Item"; the name is the first field, edited where it is read |
| 10 | Deleted on the other device while open | the page closes at once, and the screen it was opened from says "This item was deleted on another device." for 10 s where its undo bar sits: Search, or on the phone the page it was opened from, as in decision 7; Windows: as after a delete, the pane empties and the line shows at its foot, or Quick add comes back and shows it (not drawn; build). If another device deletes the item in the same moment as this page's own delete, the page says "Deleted": the item is gone either way |
| 11 | Anything to change | none |

### Windows

| # | Decision | Answer | Settled by |
|---|---|---|---|
| W1 | Where the page goes | in Search's item pane (`size-pane`), replacing the read-only preview (Search's decision 12); a click on a result, or the arrow keys, show that item there. The pane's header has two rows (the Windows walk, so Italian fits at 1× and 2× text): the title and ✕; then "Delete…" and "Split into items…" (while split is possible), wrapping if needed. ✕ or Esc closes the item and leaves the pane empty; an item shown over an open Quick add visit gives the pane back to Quick add, with its list (`docs/design/quick-add.md` decision 9; owner default, 2026-12-02). Windows has no Item screen of its own: every way to an item (Enter on a result, a row of Quick add's list) shows it in this pane; the phone's Item screen is the phone's alone | Search's decision 7 (approved) |
| W2 | Keys | Enter saves Name and How many and stays there; in Notes Enter is a new line and Tab moves on (and saves). Esc closes an open panel or dialog first, then puts back the field being edited, then closes the item. Ctrl+Z undoes typing inside a field and takes the undo bar's Undo outside one, that of the line after a delete too. Delete deletes the item (P12) when no text field has the focus; Ctrl+Shift+S opens Split | Windows conventions; WCAG 2.1.1 |
| W3 | Focus | an item opened by a click or Enter puts the cursor in Name, its text not selected; moving through the results with the arrow keys leaves the focus in the list. A panel, a question or the photo opened with the keyboard gives the focus back to the button it was opened from; opened with the mouse, a panel gives it to the pane, a question or the photo to the list; a field just added takes the cursor instead (P10, 2026-12-30). After a delete the list has it, and the arrows go on from the deleted item's place, not from the top (2026-12-29). Take out and Put back are one button, which keeps it (2026-12-28) | WCAG 2.4.3; conventions |
| W4 | The delete question | none since 2026-12-29 (P12). The app's other questions keep its rule where no word is typed: Keep it has the focus, so Enter keeps (with a typed word its field has it, `docs/design/place.md` decision 9) | conventions for irreversible actions |
| W5 | One recorded look-alike (R96) | the open item's name shows in its result row and in its Name field; the checker counts the shared word | the checker's rule (an inherent pair) |
| W6 | Left for the refinement pass | the open row's 2 dp marker and the 400 dp pane at 1920 wide, as Search has them | the v1 rule (owner, 2026-12-01) |
| W7 | Anything to change | none | owner |

## Elements

| Test tag | Purpose | Phone token | Windows token |
|---|---|---|---|
| `item-screen` | the phone's Item screen | the whole screen | — (Windows has no Item screen, W1) |
| `item-pane` | the page in Search's item pane (W1) | — | `size-pane` wide (Search's element) |
| `item-back` | nav/back | `size-target` square, bar | — (the pane's ✕ is `item-close`) |
| `item-close` | nav/back (✕, read "Close") | — | `size-target` square, tooltip Esc |
| `item-title` | the title "Item" | type `title` | the pane's title, type `title` |
| `name-label`, `quantity-label`, `tags-label`, `notes-label` | field labels (headings below the title) | type `meta-strong`, `colour-sub`, row height `size-target` | same |
| `name-earlier` (and per field) | history/open | text button, clock icon `size-icon-small`, type `meta`, height `size-target-min` | same |
| `item-name` | item/name | as `search-field` (underline `colour-accent`, the focus ring), labelled by `name-label` | same |
| `name-error`, `name-error-text`, `name-error-icon` | a blank name refused; its text; its warning icon | warning icon `size-icon`, edge and icon `colour-error` (Task 16), padding `space-s` `space-m`, type `meta` | same |
| `item-state` | "Not placed" | pin icon `size-icon-small`, type `meta`, `colour-sub` | same |
| `qty-less`, `qty-more` | quantity/less, quantity/more | `size-target` square, edge `colour-edge` | same |
| `item-quantity` | quantity/count | as `item-name`, 96 wide, numeric keyboard | same |
| `qty-about` | quantity/about | Search's chip, height `size-target`, `space-m` before it; on: check icon, fill `colour-selected`, edge `colour-ink` | same |
| `tag-N`, `tag-N-remove` | a tag row; tag/unassign (✕, `colour-sub`) | row height `size-target`, rule `colour-rule`; ✕ `size-target` | same |
| `item-tag-add` | tag/add (its own tag: Search's toolbar has `tag-add`, and on Windows both show while selecting with an item open) | full-width outlined button, height `size-target`, type `action` | same |
| `item-notes` | item/notes | multi-line, three lines high, underline `colour-accent` | same |
| `item-split` | item/split | full-width outlined button with the split icon | ghost button in the header's second row, "Split into items…", tooltip Ctrl+Shift+S |
| `item-delete` | item/delete | underlined text button with a bin icon, under a rule at the page's end | "Delete…" first in the header's second row, tooltip Delete |
| `sheet-title`, `sheet-close` | Search's bottom sheet | as Search | — (Search's panel: `pop-title`, `pop-close`) |
| `item-panel` | Windows: the panel Split, Earlier values, Add tag, Move… and Add field open in the pane | — | Search's panel, `size-panel`, under what opened it, down to the pane's bottom gutter at most; with less room there than a title, a heading and three rows take, it opens higher, that much above the gutter (2026-12-26: Add field, the pane's last button, showed one row and a half). Link to… (`docs/design/fields.md` decision 10) takes 12 rows' height at least, and goes down to the gutter whatever it lists, as drawn |
| `split-why`, `split-makes` | what a split does | type `meta` / `body` | same, in Search's panel |
| `split-less`, `split-count`, `split-more` | the picker for an item with no count | − field + as How many (the field 72 wide) | same |
| `split-confirm` | split/confirm, the sheet's primary | Search's primary (fill `colour-accent`) | same |
| `earlier-now`, `earlier-why`, `earlier-N`, `earlier-N-restore` | the value now; the replaced values; history/restore | type `body` / `meta`; rows with name and date; Restore outlined | same, in Search's panel |
| `delete-dialog`, `delete-title`, `delete-body`, `delete-keep`, `delete-confirm` | the delete question, of a place, a tag and a field (an item has none, P12): the dialog, its title and text, its buttons | dialog over a scrim, edge `size-rule-strong` `colour-ink`; Keep it outlined, Delete filled | the dialog `size-panel-wide` wide, buttons at the right |
| `undo-text`, `undo` | Search's undo bar, and the line after a delete | as Search, at the screen's foot | at the pane's foot, tooltip Ctrl+Z |
| `gone-text`, `gone-undo` | phone: the line after a delete on a page an item was opened from (a place, another item) | the undo bar, at the app's foot | — |
| `undo-failed-icon` | that line's Undo failed (P12) | Quick add's failure bar with Undo, in the line's place | same |
| `sheet-failed-text`, `sheet-failed-icon` | a tag not saved while Add tag is open (decision 5), a new place not saved while Move is | Quick add's failure bar under the sheet's title, or in its place where the sheet has little height | same, in the panel |
| `save-failed-text`, `save-failed-icon` | a save that failed (build) | Quick add's failure bar, where the undo bar sits | same, at the pane's foot |

**Every question** (2026-12-25; `components/Question.kt`, the one frame for all of them): on the phone the two buttons are
halves, or one under the other where a label would not fit; the text scrolls above them, so they stay in view with the
keyboard up or the text at double size; the card sits 30 % down, or higher when it needs the room. On Windows Tab goes
round inside it and the arrows stay in it; on the phone TalkBack finds nothing behind it, nor behind a sheet. The keys go
back to the page when it closes, whichever way it is answered. A side panel and the photo view hold Tab the same way
(R154, 2026-12-28).

**A list picked from before a button acts** (Move…; 2026-12-25): the picked row is filled with `colour-selected`, has a
check at its end and is read as selected. With several photos, each thumbnail says which one it is ("Photo of Bleach · 1
of 2").

Three widths are not tokens on purpose: the How many field (96) and the split picker's field (72), each sized to a short
number, and the Windows delete dialog's buttons (at least 120, `BUTTON_MIN`).

## Strings

| Key | English | Italian |
|---|---|---|
| `itemTitle` | Item | Oggetto |
| `recentPlaces` | Recent places | Posti recenti |
| `nameLabel` | Name | Nome |
| `quantityLabel` | How many | Quantità |
| `tagsLabel` | Tags | Etichette |
| `notesLabel` | Notes | Note |
| `earlierValues` | Earlier values | Valori precedenti |
| `nameNeeded` | An item needs a name. “%s” is kept. | L’oggetto deve avere un nome. Resta «%s». |
| `oneLess` (a11y) | One less | Uno in meno |
| `oneMore` (a11y) | One more | Uno in più |
| `about` | About | Circa |
| `removeTagNamed` (a11y) | Remove %s | Togli %s |
| `tagRemovedOne` | Removed “%s” | Tolta l’etichetta «%s» |
| `fieldRemovedOne` | Removed “%s” | Tolto il campo «%s» |
| `notPlacedLabel` (`item-state`) | Not placed | Senza posto |
| `splitItem` (phone) | Split into separate items | Dividi in oggetti separati |
| `splitItemWindows` | Split into items… | Dividi in oggetti… |
| `splitTitle` | Split “%s” | Dividi «%s» |
| `splitWhy` | “%s” becomes separate items of 1, each with its name, place, notes, tags and fields. Undo is offered afterwards. | «%s» si divide in oggetti separati, uno per pezzo, tutti con nome, posto, note, etichette e campi uguali. Dopo si può annullare. |
| `splitMakesCounted` | Makes %d items of 1 (How many is %d). | Quantità: %d oggetti |
| `splitMakes` | %d items of 1 | %d oggetti |
| `splitFewer`, `splitMore` (a11y) | One item fewer / One item more | Un oggetto in meno / Un oggetto in più |
| `splitCountLabel` (a11y) | How many items | Quanti oggetti |
| `splitConfirm` | Make %d items | Crea %d oggetti |
| `splitDone` | Split “%s” into %d items | Diviso «%s» in %d oggetti |
| `earlierNames`, `earlierNotes`, `earlierCounts` | Earlier names / Earlier notes / Earlier counts | Nomi precedenti / Note precedenti / Quantità precedenti |
| `earlierNow` | Now: “%s” | Ora: «%s» |
| `earlierWhy` | Values another device’s later edit replaced. Restoring one makes it current again, everywhere. | Valori sostituiti da una modifica successiva su un altro dispositivo. Se ne ripristini uno, torna a essere quello attuale su tutti i dispositivi. |
| `valueFrom` (owner, 2026-12-02: the value's own time, not when it was replaced) | from %s | del %s |
| `restore` | Restore | Ripristina |
| `deleteItem` (phone) | Delete item | Elimina oggetto |
| `deleteItemWindows` | Delete… | Elimina… |
| `deleteTitle` (since P12, only of what was typed and not saved: `look.md`) | Delete “%s”? | Eliminare «%s»? |
| `keepIt` (the app's questions) | Keep it | Tienilo |
| `delete` (the app's questions) | Delete | Elimina |
| `deletedElsewhere` | This item was deleted on another device. | Questo oggetto è stato eliminato su un altro dispositivo. |
| `deletedItem` (on Search) | Deleted “%s” | Eliminato «%s» |
| `back` (a11y, `item-back`) | Back | Indietro |
| `itemSaveFailed` (owner, 2026-12-02) | Couldn’t save this change. It’s not lost. Try again. | Non è stato possibile salvare questa modifica. Non è andata perduta. Riprova. |
| `itemActionFailed` (owner, 2026-12-02) | Couldn’t save this change. Try again. | Non è stato possibile salvare questa modifica. Riprova. |
| `itemSaveFailedNamed` (owner, 2026-12-02; on Search) | Couldn’t save changes to “%s”. | Non è stato possibile salvare le modifiche a «%s». |
| `itemSaveFailedMore` (owner, 2026-12-02; on Search) | Couldn’t save changes to “%s” and %d more. | Non è stato possibile salvare le modifiche a «%s» e ad altri %d. |
| `openItem` (owner, 2026-12-02; on Search) | Open | Apri |
| `keySplit` (Windows tooltip) | Ctrl+Shift+S | Ctrl+Maiusc+S |
| `keyDelete` (Windows tooltip) | Delete | Canc |

`tagAdd`, `undo`, `close` and the keys Ctrl+Z and Esc are Search's and Quick add's; `notPlacedLabel` is Search's
`notPlaced` written as a label, capitalised (Search's decision 5: the same words). Italian takes Search's verb for a tag
taken off: "Togli", "Tolta". A date in `valueFrom`
follows the app's language ("1 Dec, 18:40" / "1 dic, 18:40"). The mockup's "makes it the name again" became the
field-neutral `earlierWhy`, so one string serves the three fields.

## States

The page (counted, "about", not counted); a blank name refused; a tag removed (undo bar); the split sheet, counted and
not counted, and after a split (count 1, no Split, undo bar); the earlier values sheet; after a delete,
"Deleted “Pins”" on Search with Undo (P12; decision 7); deleted on the other device (decision 10).

- **A sync while typing.** When another device's edit of the field being typed in arrives, the typed text stays; saving
  makes it the newest edit, and the replaced value goes to history (R54). The other fields take the synced values at
  once (plan, case to watch `typingIsNotReplacedByASyncedName`).
- **Split undone.** Undo deletes the copies the split made, with their fields' values, and puts back the item's count and About as they were
  before (one write); after the undo bar has gone, the copies are ordinary items.
- **A save that fails (build, Task 13).** The typed change stays in its field and `itemSaveFailed` shows where the
  undo bar sits (Quick add's failure bar); a one-off action that failed (tags, split, undo, About, −/+, delete) shows
  `itemActionFailed`. Leaving the page waits for its saves. If one fails, the page comes back once, when nothing else
  is open there (phone: its screen; Windows: the pane). Otherwise, or on a second failure, Search shows
  `itemSaveFailedNamed` (or `itemSaveFailedMore`) with Open where its undo bar sits, drawn as the failure bar (warning
  icon and edge in `colour-error`, read out at once), not as the undo bar, with Open as the undo bar's button; Open takes the page up
  again with its drafts. Unsaved pages are kept until saved or the item is deleted; nothing is dropped.
  A one-off action that failed a moment before the page was left, its bar not yet seen, brings the page back too; one
  whose bar was seen does not. A photo that could not be added after the page was left is said at the foot of the
  screen showing then (`look.md`, "A failure after its screen has gone"; 2026-12-26).
- **Add tag for the next one** (decision 5; build, 2026-12-30). The tag put on leaves the list and shows on the page behind;
  the cursor is back in the empty field. The second press of a double one on a tag does nothing: by then another tag is
  under it. A tag that was not saved is said in the sheet (`itemActionFailed`), and at the page's foot only once the
  sheet is closed. On Windows the panel stays where it opened, though the tags move its button down (a place's: on the side of its
  button where it opened).
- **How many while typing.** − and + step from the number in the field (typed 7, + saves 8).

## Interactions

- **Phone:** tap a field to edit; the keyboard's action key saves Name and How many; back saves the field and leaves.
  − and + change the count by one (− stops at 0; at 0 or empty, About goes off). Sheets close with ✕, back or a tap on
  the scrim. Delete item acts at once (P12).
- **Windows:** as W2 and W3; the pane's buttons have tooltips with their keys; the panels close on Esc or ✕.

## Checks

```
Approved Search and Quick add pages plus these, light and dark:
phone:   look-alikes 0, contrast fails 0, phone targets under 40 dp 0
Windows: look-alikes 12 (W5: the open item's name in its row and its field), contrast fails 0
size outliers 1 (Quick add's recorded pane exception)
```

Layout: phone at 320 and 412 dp, normal and twice the text size, keyboard up: no fit or cover errors. Windows at 1280 and
1920, normal and twice: no fit errors; panels and the dialog cover the page while open (Esc closes them). Kept: the undo
bar follows the control it takes back (as on Search); the blank-name message pushes the page down while it shows; the
split picker's count moves between the two split sheets. WCAG 2.2 AA pass: labels named in markup (`aria-labelledby`),
field labels as headings under the title, Keep it focused. Against SPEC: R14, R18, R26, R28, R54, R94, R95 pass as
drawn, and R152 as it stood before the trash (2026-12-05; the trash comes in stage 3); R96 with W5. Two design reviews (design-critique-plus, phone and Windows); their fixes are in.

## Stage 3: the second pass

**Status:** round A of stage 3, phone and Windows, approved 2026-12-12 (photo source and device names changed by the
owner, below; "The rest are accepted"). Critiqued before review (design-critique-plus, three passes). Pages
(`design/stage3/`): phone `item-phone`, `-end`, `-away`, `-unplaced`, `-photo-add`, `-photo-missing`, `-move`,
`-earlier`, `-fields-add`, `-delete`, `-outdated`; Windows `item-windows` (and `-wide`), `-away`, `-unplaced`,
`-photo-missing`, `-move`, `-earlier`, `-fields-add`, `-delete`, `-outdated`. They replace the stage 2 pages where both
exist; everything above stands unless a row here changes it.

| # | Decision | Answer |
|---|---|---|
| P9 | Place | a section "Place" under Name: the path, each part a link that opens that place, the last part bold, with "Move…" and "Take out" under it. Taken out (R30): "Taken out · its place: Home › Bathroom › …" as one wrapping line, with Move… and "Put back". Unplaced: "Not placed" and "Place it…". Move uses an arrow right, Take out an arrow leaving, Put back an arrow entering. Replaces `item-state` |
| P10 | Fields | a "Fields" section after Notes; "Add field" lists only the fields the item does not have yet: "Dates" (Expiry date, Opened on, Months after opening: R97's Inventory presets), then "Your fields" (2026-12-25, build: they stood under Ready-made), then "Ready-made" (Brand, Model, Purchase date: R45; each is made when it is first picked, and is one of your fields from then on), then "New field…" (`docs/design/fields.md` decision 3: it goes on this item). A field added to this item alone has ✕ in its row, which takes it off with Undo (10 s); a field that comes from a tag has none (2026-12-29, build: nor one added here that a tag brings too, as it would stay). Its value is kept, and shows again when the field is added back. Emptying a number, a date or a web link clears its value (2026-12-29, build: so does taking out a number's digits and leaving its unit); the value before is among its earlier values; the field just added has the cursor (2026-12-30, build: also one made with New field…; a checkbox, a choice list and a link field, which are not typed into, get the focus on Windows; the cursor stays put when the person writes in another field before the new one shows) |
| P11 | Photos | 64 dp thumbnails under the title, oldest first, then "Add photo". Phone: the camera opens at once, with "Gallery" beside the shutter (`docs/design/camera.md` decision 1); Windows: the system's file picker, since Windows adds photos and never takes them (R21, changed 2026-12-12); it is Windows' own window, with its thumbnails, and opens where the last photo came from (2026-12-25: it was Java's own, in Documents every time). A photo not yet arrived from the other device: a dashed tile, a cloud and "On its way". The old two-verb clash ("Take out" beside "Take a photo") is gone with it |
| P12 | Delete, to the trash | the button keeps its words (`deleteItem`, `deleteItemWindows`); no question: the item goes to the trash, the page closes as in decision 7, and "Deleted “Bleach”" shows for 10 s, now with Undo, which brings it back whole. The Delete key on Windows does the same (W2). Replaces decision 7's question and W4; places and tags keep theirs (`docs/design/place.md` decision 9). Build, 2026-12-29: what was typed on the page is saved first, so Undo brings that back too; what cannot be saved keeps the item, and the page says so. The line ends an older undo bar of Search's (a selection cleared, a tag taken off, a move) or of Quick add's, which would hide its Undo, and the trash's "… is back". Undo brings the item back to the lists; its page does not open again. An Undo that fails says "Couldn’t save this change. Try again." with Undo on it (`itemActionFailed`); an item no longer in the trash (restored, or the trash emptied) leaves nothing to undo, and the line just goes. "Deleted on another device" has no Undo |
| P13 | Earlier values | every recorded group gets the sheet (R52: name, notes, quantity, place, away, tags, field values), with this device's own edits and the values another device's edit replaced. Each names the device it came from by its kind: "This phone, 3 Dec, 14:20", "Windows PC, 2 Dec, 18:40" (on Windows "This PC", "Phone"): the kind, then the day and the time of the edit, the year added when it is not this year; "Another device" while that device's record has not arrived. With Restore. The note: "Your own earlier values, and those another device’s later edit replaced. Restoring one makes it current again, everywhere." Replaces decision 4. The kind comes from a small synced device record (id, kind; a person when households come, R108), owner 2026-12-12 |
| P14 | The photo question | after a new count, or a split, of an item with photos (R31): a card right under the thumbnails, "Do the photos of Bleach still show it?" (one photo: "Does the photo of … still show it?") Still right / It’s outdated, and "“It’s outdated” marks them to retake." As the Place page's decision 10 (R31), with its ✕. A new count is another number than before: About on or off, or a count taken away, does not ask. Undo of a split takes the question back. After − or +, or once the count's field is left, it waits 2 s for another step, since it moves the buttons down; when it opens out of sight, as after a split, the page scrolls to it once no field has the focus; a screen reader reads it out. It scrolls there once: the page keeps its place when it comes back with the question open. A count typed and saved only by leaving the page, or changed less than 2 s before leaving it, asks nothing: the page is gone (kept as built, 2026-12-28). After a move the question about the places left and entered (`docs/design/search.md` S3) sits here too, after the item's own when both wait (2026-12-28, build) |
| P15 | Moving | "Move…" opens the place picker (the Place page's decision 7) with up to 3 places under "Recent places", above "All places": this item's own earlier places first, then the places where items were last put on this device, newest first, each once (build: read from the items' own place stamps, so nothing new is stored) |

| Test tag | Purpose | Phone token | Windows token |
|---|---|---|---|
| `item-photos`, `item-photo-N`, `item-photo-N-wait`, `item-photo-N-text` | the thumbnails; item/photo-open; a photo on its way and its words | 64 dp squares, `radius-control`, gap `space-s`; waiting: dashed `colour-edge`, cloud icon, "On its way" type `meta` | same |
| `item-photo-add` | item/photo-add | outlined, 64 dp high, add-image icon | same; opens the file picker |
| `item-place`, `item-place-path`, `item-place-path-N`, `item-place-none`, `place-label`, `place-earlier` | the place line; the path; a path part (place/up); "Not placed"; the section label; its Earlier values (history/open) | as the Place page's path; Earlier values as decision 4's | same |
| `item-move`, `item-takeout`, `item-putback` | item/move, item/take-out, item/put-back | outlined buttons, height `size-target`, own icons | same |
| `fields`, `fields-label`, `field-N`, `field-N-row`, `field-N-label`, `field-N-earlier`, `field-N-remove`, `field-add`, `field-add-dates`, `field-add-own`, `field-add-ready`, `field-pick-N`, `field-new` | Fields and the Add field sheet | rows as the tag rows, the ✕ (`field-N-remove`) `size-target` square in `colour-sub` at the end of the name's line, after Earlier values; the sheet's groups headed type `meta-strong` | same, in Search's panel |
| `earlier-N-who` | where an earlier value came from | type `meta`, `colour-sub` | same |
| `outdated`, … | the photo question | the Place page's | same |
| `move-earlier-heading`, `move-earlier-N`, `move-all-heading` | the picker's recent places (P15) and the heading "All places" | as the picker's rows | same |
| `move-new`, `move-none` | a new place of the name typed; no place yet | the Place page's picker (`docs/design/place.md`) | same |

| Key | English | Italian |
|---|---|---|
| `placeLabel` | Place | Posto |
| `move` | Move… | Sposta… |
| `takeOut` | Take out | Prendi |
| `putBack` | Put back | Riponi |
| `takenOutLine` | Taken out · its place: %s | In uso · il suo posto: %s |
| `placeIt` | Place it… | Mettilo in un posto… |
| `fieldsLabel` | Fields | Campi |
| `addField` | Add field | Aggiungi campo |
| `fieldGroupDates` | Dates | Date |
| `fieldGroupReady` | Ready-made | Già pronti |
| `newField` | New field… | Nuovo campo… |
| `photoOnItsWay` | On its way | In arrivo |
| `earlierPlaces` | Earlier places | Posti precedenti |
| `allPlaces` | All places | Tutti i posti |
| `earlierWhyOwn` | Your own earlier values, and those another device’s later edit replaced. Restoring one makes it current again, everywhere. | I tuoi valori precedenti e quelli sostituiti da una modifica successiva su un altro dispositivo. Se ne ripristini uno, torna a essere quello attuale su tutti i dispositivi. |
| `deviceThisPhone`, `deviceThisPc` | This phone / This PC | Questo telefono / Questo PC |
| `devicePhone`, `devicePc` | Phone / Windows PC | Telefono / PC Windows |
| `deviceOther` | Another device (its record has not arrived yet) | Un altro dispositivo |
| `valueFromDevice` | %s, %s | %s, %s |
| `earlierTags` (build) | Earlier tags | Etichette precedenti |
| `takenOut`, `inItsPlace` (build: an earlier away value) | Taken out / In its place | In uso / Al suo posto |
| `shortDateYear` (build: P13's year) | 4 Mar 2020, 09:05 | 4 mar 2020, 09:05 |

`addPhoto`, `addPhotoTitle`, `addFromGallery`, the photo question's strings and the picker's are the Place
page's (`docs/design/place.md`); the picker's title is its `movePlaceTitle` ("Move “Bleach” to…"), and the Place
section's Earlier values sheet is titled `earlierPlaces`, its away values among the places. `earlierWhy`
gives way to `earlierWhyOwn`, and the delete question's text goes with it (P12): the trash says the 30 days
(`trashWhy`, `trashSummary`); `notPlacedLabel` stays, now in the Place section.

Keys (W2, build): a typed field of Fields counts as a text field. Delete there deletes text and Ctrl+Z is the field's
own; Esc puts its typed value back, then closes the item.

Checks: as `docs/design/place.md` (the same run). R30's four states, R31, R52, R97 and R152 (items to the trash) pass as
drawn.

## For the refinement pass

- The open row's marker and the pane's width at 1920 (W6).
- Whether the title should be the item's name.
- A way to discard an unsaved page from Search's notice (today it stays until a save works or the item is deleted).
- The unsaved notice's names refresh on the next page change, not on a sync of the name.
