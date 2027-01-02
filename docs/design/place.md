# The Place page (R09, R29, R31, R41, R43–R46, R152, R21)

**Status:** v1, provisional (owner, 2026-12-01). Round A of stage 3, phone and Windows, approved 2026-12-12: decision 5
"default"; the photo source, the typed delete and the bring-in actions changed by the owner (decisions 12, 9, 15
below); "The rest are accepted". Critiqued before review (design-critique-plus, three passes; 8 fixes in). On the v1
look (`docs/design/look.md`); no new token.

**Pages** (`design/stage3/`, sample data only): phone `place-phone`, `place-phone-end`, `place-phone-nophoto`,
`place-phone-photo-add`, `place-phone-move`, `place-phone-delete`, `place-phone-delete-typed`,
`place-phone-delete-site`, `place-phone-outdated`; Windows `place-windows` (and `-wide`), `-nophoto`, `-move`,
`-delete`, `-delete-typed`, `-outdated` (in Places' pane).

**Functions:** rename a place; see where it sits and open any place above it; move it (R29); see and open the places and
items inside; add a place or an item inside it; give it a photo, optional (R41), and mark items on it (R41; the marking screen is round C's);
tags, notes and fields (R43–R46); delete it (R152). Reached from Places, from a place row, or from an item's path.

## Decisions

| # | Decision | Answer |
|---|---|---|
| 1 | The title | "Place"; the name is the first field, edited where it is read (the Item page's decision 9) |
| 2 | Order | Name; "Where it is"; the photo (16:9) or Add photo; Places inside; Items inside; Tags; Notes; Fields; on the phone "Delete place…" at the end under a rule |
| 3 | Where it is | "In Home › Bathroom", each part a link that opens that place, with "Move place…" under it (the Item page's Place and Move…). A top-level place: "Top level" with Move place…. A site: "A site" and no Move (sites stay at the top). Both show New place's check box "A separate site", which can be ticked and unticked at any time; what is inside stays as it is (build: the box sits over Move place…, so it stays put when that goes). Made a site on one device and moved into a place on the other meanwhile, it stays a site, at the top (build, 2027-01-01) |
| 4 | The photo | 16:9, so the places and items inside show on the first screen. With none: "Add photo" (decision 12) |
| 5 | Mark items | changed in round C (2026-12-14, `docs/design/camera.md` decision 7): phone, an outlined "Mark items" under the photo (over its lower-left corner it hid a mark); Windows, in the pane's command row before Delete…. Marks show on the photo as thin frames, a tap inside one opening its item (camera.md decision 6) |
| 6 | Places inside, Items inside | rows as Places' (name, count) and as Search's results (name, tags, count); "None yet." when empty; "Place here" and "Item here" under each list, adding inside this place. Both sheets stay open after Add, as Quick add does: the field empties and keeps the cursor, the sheet shows what was just added with Undo (10 s), and ✕, back or a tap on the scrim closes it. The photo question (decision 10) waits until the sheet is closed. Closed with a name typed, it asks first (`look.md`, "Leaving with something typed") |
| 7 | Moving | "Move place…" opens the picker: a search field "Find a place", "Top level", then the tree, sites first, indented. The place itself reads "This place" and what it holds "It’s inside this place", greyed with the reason, not hidden; its current parent reads "now". "Move here" at the foot, in view however many places there are (2026-12-25; the pages draw it so). While something is typed, the rows are the places found, each by its path ("Home › Bathroom › Box"): every word is somewhere in the path, case and accents ignored, and at least one in the place's own name. A row picked and then typed off the list is picked no more. The three pickers (this one, the Item page's, Search's) share the rows and the button. The last row, "New place “…”", shows while text is typed: it makes a top-level place of that name and picks it. With no place at all, the picker says "No places yet" |
| 8 | Deleting a place | "Delete “Cabinet under the sink”?" / "Its 4 items and 1 place, with what they hold, move up to Bathroom. Its photo, tags, notes and fields go. This can’t be undone." A site: "Its 3 items become unplaced; its 1 place stays, with no site above it. …". A part at zero is left out (build) |
| 9 | Typing the word (owner, 2026-12-12) | the question asks "Type DELETE to go ahead." with a field; "Delete place" stays disabled (a flat `colour-selected` fill, `colour-sub` label, so it does not read as a second Keep it) until the field holds the word. The word follows the app's language (DELETE, ELIMINA); capitals and spaces around it are not checked. Keep it / Delete place. The field has the focus when the question opens (the phone's keyboard comes up with it); Enter confirms only once the word is typed, and Esc or Keep it keeps (gap check, 2026-12-12: the word, not the focus on Keep it, is what stops an accidental delete). No trash for places: deleting one never deletes items (R152). An empty place or site (no items, places, photo, notes, tags or field values) gets the question without the word, saying only "This can’t be undone.", Keep it focused |
| 10 | The photo question | after something is added to a place with a photo, or moved into or out of it (R31): a card right under the photo, "Does the photo of Cabinet under the sink still show it?" Still right / It’s outdated, and under them "“It’s outdated” marks it to retake." Blue edge and "i" icon (`colour-info`, never alone). Gone when answered, when a new photo is added or when you leave (R31); a sheet, the photo view or the delete question opened over the page leaves it (2026-12-25, build). A ✕ at the question's end closes it without an answer: no flag changes, and it is not asked again in this visit: on the phone, until the page is left; on Windows, until another screen than Places opens, also when places are opened in turn (kept as built, 2026-12-28). When this place itself is moved, the question is about the places it left and entered, in the words of `docs/design/search.md` S3, in the same spot. Deleting a place asks nothing about the place above, to which its contents go (decision 8): the record moves them one level up, the things themselves have not moved. Nor does an item back from the trash, which only takes back its delete (2026-12-28, kept as built) |
| 11 | Deleted on the other device while open | the page closes and Places says "This place was deleted on another device." for 10 s (the Item page's decision 10; build) |
| 12 | Add photo (owner, 2026-12-12) | phone: the camera opens at once, with "Gallery" beside the shutter (`docs/design/camera.md` decision 1); Windows: the system's file picker (Windows adds photos, never takes them, R21). Both go through the same shrink (upright, at most 2048 px, no EXIF) |
| 13 | Windows | the pane beside Places' list; header: the title and ✕, then "Delete…" (the Item pane's W1). Move place… sits in Where it is, as on the phone. Mark items sits in the command row (decision 5) |
| 14 | Keys (Windows) | Delete opens the delete question when no text field has the focus; Esc closes a panel or dialog first, then the pane (the Item page's W2); Ctrl+Z takes back what the undo bar shows when no text field has the focus (2026-12-25), and in Place here and Item here the last one added while the field is empty, as in Quick add (2026-12-30); in Notes Tab moves on and Enter makes a new line, as on the Item page; a panel, a question or the photo opened with the keyboard gives the focus back to its button (2026-12-28); a field just added takes the cursor instead (`docs/design/item.md` P10) |
| 15 | Bringing in an existing item | not in v1: select items in Search and move them together (bulk move, `docs/design/search.md` S2). "Add items" and "Move items here" on this page are for after v1 (design register) |

## Elements

| Test tag | Purpose | Phone token | Windows token |
|---|---|---|---|
| `place-back` | nav/back | `size-target` square | — (`place-close`, ✕, tooltip Esc) |
| `place-title` | "Place" | type `title` | the pane's title |
| `name-label`, `place-label`, `children-label`, `items-label`, `tags-label`, `notes-label`, `fields-label` | section labels | type `meta-strong`, `colour-sub` | same |
| `place-name` | place/name | as `item-name` | same |
| `place-children`, `place-items`, `field-N-row` | the lists' and a field's containers | — | same |
| `place-where`, `place-path`, `place-path-N` | where it is; a part of the path (place/up) | path type `meta`, links underlined, height `size-target-min` | same |
| `place-site` | place/site, on a top-level place's and a site's page (decision 3) | New place's check row (`new-place-site`), height `size-target` | same |
| `place-move` | place/move | outlined button with the arrow-right icon, height `size-target` | same |
| `place-photo` | the photo | 16:9, `radius-control`, full width less the gutters | same, in the pane |
| `place-photo-mark` | place/photo-mark | outlined button under the photo, height `size-target` (decision 5) | in the pane's command row, before Delete… |
| `place-photo-add` | place/photo-add | outlined button with the add-image icon | same; opens the file picker |
| `place-child-<name>`, `place-child-add` | place/open; place/new-place | Places' row; outlined button with plus | same |
| `place-item-N`, `place-item-add` | item/open; place/new-item | Search's result row; outlined button with plus | same |
| `new-here-field`, `new-here-add` | the name in Place here or Item here; its Add | as `quick-field`, the keyboard's action key Go too; the primary, disabled while the field is empty | same, in Search's panel; Enter adds |
| `added-text`, `added-undo` | what Add just made, in that sheet (decision 6) | Search's undo bar under the sheet's title, or in its place where the sheet has little height | same, tooltip Ctrl+Z |
| `sheet-failed-text`, `sheet-failed-icon` | a name or a tag not saved while its sheet is open | Quick add's failure bar, in the same place | same |
| `place-children-none`, `place-items-none` | "None yet." | type `meta`, `colour-sub` | same |
| `tag-N`, `tag-add`, `place-notes` | as the Item page's | as the Item page | same |
| `fields`, `field-N`, `field-N-label`, `field-N-remove`, `field-add` | Fields (R43–R46) | as the Item page's Fields (`docs/design/item.md`) | same |
| `outdated`, `outdated-text`, `outdated-close`, `outdated-keep`, `outdated-raise`, `outdated-hint` | the photo question | card: no fill, edge `size-rule-strong` `colour-info`, info icon `colour-info`; ✕ `size-target` at the question's end; buttons outlined, height `size-target` | same |
| `move-field`, `move-top`, `move-N`, `move-confirm` | the picker | Search's sheet, tall (`size-target` from the top); rows indented `space-l` per level; Move here the primary | Search's panel, tall |
| `move-new`, `move-none` | place/add-new, the picker's last row while something is typed; "No places yet" | a picker row with the plus icon; type `meta`, `colour-sub` | same |
| `place-delete` | place/delete | underlined text button with a bin icon, under a rule at the page's end | "Delete…" in the header's second row, which wraps when its commands do not fit (2026-12-27), tooltip Delete |
| `delete-title`, `delete-body`, `delete-type-label`, `delete-type`, `delete-keep`, `delete-confirm` | the delete question and its typed word | the Item page's dialog; the field as `search-field`, height `size-target`, no autocorrect, capitals on | the Item page's Windows dialog |

## Strings

| Key | English | Italian |
|---|---|---|
| `placeTitle` | Place | Posto |
| `newPlaceNamed` | New place “%s” | Nuovo posto «%s» |
| `whereItIs` | Where it is | Dove si trova |
| `placeInPrefix` | In (before the path's parts, each a link) | In |
| `topLevel` | Top level | Primo livello |
| `aSite` | A site | Luogo indipendente |
| `movePlace` | Move place… | Sposta posto… |
| `addPhoto` | Add photo | Aggiungi foto |
| `addPhotoTitle` | Add a photo | Aggiungi una foto |
| `addFromGallery` | Add from gallery | Aggiungi dalla galleria |
| `markItems` | Mark items | Evidenzia oggetti |
| `placesInside` | Places inside | Posti che contiene |
| `itemsInside` | Items inside | Oggetti che contiene |
| `noneYet` | None yet. | Ancora nessuno. |
| `placeHere` | Place here | Aggiungi posto qui |
| `itemHere` | Item here | Aggiungi oggetto qui |
| `moveTitle` | Move “%s” to… | Sposta «%s» in… |
| `findPlace` | Find a place | Cerca un posto |
| `thisPlace` | This place | Questo posto |
| `insideThisPlace` | It’s inside this place | È dentro questo posto |
| `now` | now | attuale |
| `moveHere` | Move here | Sposta qui |
| `deletePlace` (phone) | Delete place… | Elimina posto… |
| `deletePlaceWindows` | Delete… | Elimina… |
| `deletePlaceTitle` | Delete “%s”? | Eliminare «%s»? |
| `deletePlaceBody` | Its %d items and %d places, with what they hold, move up to %s. Its photo, tags, notes and fields go. This can’t be undone. | Il suo contenuto (%d oggetti e %d posti) passa in %s. Insieme al posto eliminato si perdono anche foto, note e valori dei campi. Le etichette restano nell’app. Non si può annullare. |
| `deleteSiteBody` | Its %d items become unplaced; its %d places stay, with no site above them. Its photo, tags, notes and fields go. This can’t be undone. | %d oggetti restano senza posto; %d posti passano al primo livello (1: "1 oggetto resta senza posto", "1 posto passa al primo livello"). Insieme al posto eliminato si perdono anche foto, note e valori dei campi. Le etichette restano nell’app. Non si può annullare. |
| `deleteTopPlaceBody` | Its %d items become unplaced; its %d places move to the top level. Its photo, tags, notes and fields go. This can’t be undone. | %d oggetti restano senza posto; %d posti passano al primo livello (1: as `deleteSiteBody`). Insieme al posto eliminato si perdono anche foto, note e valori dei campi. Le etichette restano nell’app. Non si può annullare. |
| `placeNameNeeded` | A place needs a name. “%s” is kept. | Il posto deve avere un nome. Resta «%s». |
| `typeWord` | Type %s to go ahead. | Scrivi %s per procedere. |
| `deleteWord` | DELETE | ELIMINA |
| `deletePlaceConfirm` | Delete place | Elimina posto |
| `photoAskOne` | Does the photo of %s still show it? | La foto di %s è ancora giusta? |
| `photoAskMany` | Do the photos of %s still show it? | Le foto di %s sono ancora giuste? |
| `stillRight` | Still right | È ancora giusta (several: Sono ancora giuste) |
| `itsOutdated` | It’s outdated | Obsoleta (several: Obsolete) |
| `outdatedHintOne` | “It’s outdated” marks it to retake. | Con «Obsoleta» indichi che la foto è da aggiornare. |
| `outdatedHintMany` | “It’s outdated” marks them to retake. | Con «Obsolete» indichi che le foto sono da aggiornare. |
| `placeDeletedElsewhere` | This place was deleted on another device. | Questo posto è stato eliminato su un altro dispositivo. |

Singular and plural parts of the delete bodies follow `placeCount` (`docs/design/places.md`); a part at zero is left out.
`deleteTopPlaceBody` is for a top-level place that is not a site (decision 8 words only the other two cases).
A tag taken off has the Item page's undo bar ("Removed “damp” · Undo", 10 s or until the next tag or field is added; 2026-12-25,
build): the same button does the same on both pages (R96). "Add field" stays when every field is on the place already,
since its sheet offers "New field…" too; so on the Item page.
Place here and Item here for the next one (decision 6; 2026-12-30, build): Add takes the name out of the field at once, so
the next can be typed while the first is saved. What was added shows under the sheet's title, not at its foot: there
Undo would come up where Add just was, under the second press of a double one. Undo deletes a new item or place for
good, as Quick add's does, and the photo is not asked about for it; it ends as the sheet closes. A name that could not be
saved goes back into the field, if nothing was typed there since, and the sheet says so in Quick add's words; the
page's foot says it only once the sheet is closed. An Undo
that failed is said there too, with Undo to try again. On Windows the panel stays on the side of its button where it
opened, though what is added moves the button down and that line makes the panel taller. On a phone held sideways, with
less than 240 dp for the sheet at the usual text size, the line takes the title's place beside ✕, so the field stays in
view.

A field added to this place alone has the Item page's ✕, with Undo, and a value is emptied as there (`item.md` P10; 2026-12-29).
The value before is kept, but this page has no "Earlier values" to show it (`docs/design-register.md`, "Earlier values of a
place").
"Add photo" (decision 12) is built with its sources: the camera and the gallery on the phone, the system's file window
on Windows.

A page left while a photo is being added or a change saved closes at once. What then fails is said at the foot of the
screen showing (`look.md`, "A failure after its screen has gone"; 2026-12-26): the photo, or `itemSaveFailedNamed` with
the place's name. Unlike an item's page, a place's does not come back, so what was typed is lost.

## Checks

```
Round A pages with the approved stage 2 set, light and dark:
look-alikes 106 in all, the new ones expected: "Add photo" beside "Add tag" (same verb, same meaning, as "Add field");
  the typed prompt naming DELETE beside the Delete button (it has to name the word)
contrast fails 0, phone targets under 40 dp 0, size outliers 5 (all from stage 2)
```

Layout: phone at 320 and 412 dp, normal and twice the text size; Windows at 1280 and 1920: nothing cut, overlapping or
covered; the photo question sits under the photo and covers nothing. One Windows reading-order flag (the photo question
after Search's filter chip) is a false pairing: the question is about the photo. Against SPEC: R09, R29, R31, R41, R152
(as changed 2026-12-12), R21 (as changed: Windows adds photos from files) pass as drawn.

## For the refinement pass

- "Add items" and "Move items here" on this page (decision 15).
