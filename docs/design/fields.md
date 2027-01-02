# Fields (R43–R46, R97)

**Status:** v1, provisional (owner, 2026-12-01: layout picks are quick fixes, refined afterwards). Round B of stage 3,
phone and Windows, approved 2026-12-14 ("use the defaults for v1"). Critiqued before review (design-critique-plus,
three independent passes), then checked for colour, type and layout (visual-craft, color-optimization-core,
typography-spacing-core). On the v1 look (`docs/design/look.md`, `design/stage2/tokens.css`); no new token.

**Pages** (`design/stage3/`, sample data only): phone `fields-phone-settings`, `fields-phone`, `fields-phone-new-type`,
`fields-phone-new`, `fields-phone-new-number`, `fields-phone-new-date`, `fields-phone-new-item`, `fields-phone-field`,
`fields-phone-choice-remove`, `fields-phone-preset`, `fields-phone-delete`; Windows `fields-windows-settings`,
`fields-windows` (and `-wide`), `fields-windows-new-type`, `fields-windows-new`, `fields-windows-new-number`,
`fields-windows-preset`, `fields-windows-delete`. Filling in a link field (decision 10), approved 2026-12-27: phone
`link-phone`, `link-phone-pick`, `link-phone-pick-typed`, `link-phone-removed`; Windows `link-windows`,
`link-windows-pick`, `link-windows-pick-typed`.

**Functions:** see every field, the user's own and the Inventory presets, with its type and where it goes; make a field
of each R44 type and put it on a tag or a single item (or a place, from its page); rename a field, edit its choices,
put it on more tags or take it off; hide a preset; delete a field. Reached from Settings. Not drawn: wishes (R117,
stage 10), the other modules' presets (stage 10).

## Decisions

| # | Decision | Answer |
|---|---|---|
| 1 | Where Fields and the trash are reached | two rows in Settings, in a section "Items" after Language: "Fields" ("4 of your own · 3 from Inventory") and "Trash" ("4 items · deleted for good after 30 days"), each opening its own screen (`docs/design/settings.md`, decision 16) |
| 2 | The list | "Your fields", then "Inventory" (the module's presets). Each row: the name, and under it the type and where it goes ("Choice list · on the tag clothes and 2 items", "Text · on 4 items"); a hidden preset reads "Hidden". One outlined "New field", as New place and New item |
| 3 | Making a field | one sheet (phone) or the pane (Windows): Name; Type, seven rows, which fold once one is picked into "Type · Choice list" with Change; the type's own settings (choices and "Several picks"; a unit; "Full date" or "Month and year"; "Several picks" for a link, which takes items and places alike, R44); then "Where it goes" with "+ Add tag"; and "Add field", the primary. Opened from an item's or a place's page ("Add field", then New field…), it reads "On Bleach" (or the place's name) and goes on that item or place (R46). Build: an empty name keeps "Add field" from acting (as Places' Add place); a name another field already has (compared as tag names are: case and outer spaces ignored) is refused with "There's already a field called “Colour”.", so the list and "Add field" never show two alike |
| 4 | The Inventory dates go on single items | expiry date, opened on and months after opening are added to an item from its page ("Add field"), not to every item, as R45 says ("single items"). The list reads "Date · on 12 items" |
| 5 | A field's page | Name; "Choice list · the type can't be changed"; "Where it goes": its tags, each with ✕ (take it off) and "+ Add tag", then "Added to single items or places, from their page." with each item it was added to and its place, each opening that item; the type's settings; then "Delete field…" at the end (phone). On Windows Delete… sits in the pane's header, as on the approved Item pane |
| 6 | A preset's page | renamed like any field; a section "Shown" with "Hide this field" ("Hidden fields keep their values but are not shown on item pages."); where Delete would be: "It comes with Inventory: you can hide it, not delete it." (R45; the text names the expiring-soon view once that view exists, stage 10). On a date preset "Shown" sits right under the date's "Shown as": kept for v1 (the critique's wording note) |
| 7 | Removing a choice in use | each choice shows its count ("used 3 times"; 2026-12-25: it was "on 3 items", which was untrue once a place held it); its ✕ asks "Remove “red”?" / "It is used 3 times, and goes from everywhere." Keep it / Remove. An unused choice goes at once; one only items in the trash use asks too, saying so (2026-12-25). Build: a choice whose name the field already has (case and outer spaces ignored) is refused, as a new tag's is. The choices R45 lets only be renamed (counting unit, laundry: stage 10) show no ✕ and no "Add choice" |
| 8 | Deleting a field | the plain question, no typed word: "Delete the field “Brand”?" / "Its 4 values are deleted. This can't be undone." (2026-12-25: it counted places as items) Keep it (focused) / Delete field |
| 9 | Windows | the list on the left, as Places; the open field, or a new one, in the pane beside it (`size-pane`). Keys: Ctrl+N a new field (as Search's New item); as the Place pane (`docs/design/place.md` decision 14), Delete opens the delete question when no text field has the focus (a preset: none); Esc closes a panel or question first, then puts back a name or a choice being typed (as the Item pane's Esc, `docs/design/item.md` W2; 2026-12-25), then closes the pane, then goes back to Settings; Back, ✕ and another row save what is typed; a new field's form, or a name in "Add choice", is asked about first (2026-12-29; `look.md`, "Leaving with something typed"). The pane's title and ✕ are on one row and Delete field… on the next, so a long name has room (2026-12-28) |
| 10 | Filling in a link field | the same on an item's and a place's page (owner, 2026-12-27). A row for each thing it points to: an item's name over its tags, count and place ("–" for none, read out "not placed"), a place's name over its path, with its icon. A tap opens it; ✕ takes it off, with Undo for 10 seconds. Then "Add link…"; a field with one pick that has its link reads "Change…", and the new link takes the old one's place, with Undo. Either opens one list, "Link to…", for items and places. Before anything is typed: "In this place" (the other items there), then "All places", the tree; for an item with no place, the places alone. Typed: "Items", found as Search finds them, then "Places", each by its path (as `docs/design/place.md` decision 7); nothing found: "Nothing is called “…”.". What can't be picked is greyed with the reason: "linked already", and "this item" or "this place" for the page's own. "Link it" at the foot, greyed until a row is picked, saves and closes. One link at a time, only things that exist (the list makes nothing new), and a link shows on its own page only, not on what it points to. A linked item in the trash goes from the field and is back once restored. The phone's sheet takes all the room it has, whatever it lists. Windows: Enter in the field or on the row picked does what "Link it" does, Esc closes the list. Build: the page's own item is left out of "In this place", as drawn, and listed greyed once found by typing; earlier values name what the links pointed to |
| 11 | Years of two digits | a year typed with two digits, after a day and a month, is of this century: 31/3/27 is 31/03/2027 |

## Elements

| Test tag | Purpose | Phone token | Windows token |
|---|---|---|---|
| `settings-fields`, `settings-trash` (`-name`, `-meta`) | nav/fields, nav/trash: Settings rows | row height `size-target`, name type `name`, meta type `meta` `colour-sub`, chevron | same |
| `items-heading` | Settings' section "Items" | as `language-heading` | same |
| `fields-title`, `fields-back` | the title "Fields"; nav/back | type `title`; `size-target` square | same, back to Settings |
| `fields-yours-heading`, `fields-inventory-heading` | the two sections | type `meta-strong`, `colour-sub` | same |
| `field-row-N` (`-meta`) | fields/open | Places' row: name type `name`, meta type `meta` `colour-sub`, chevron | same; the open row marked as Search's open result |
| `field-new` | fields/new | outlined button, height `size-target`, plus icon | same, in the top bar's right end |
| `field-new-title`, `field-new-close`, `field-on-item` | the new field's sheet, its close, "On Bleach" | Search's sheet; `field-on-item` type `meta` `colour-sub` | the pane, its header |
| `field-name` (`-label`) | field/name | as `search-field` | same |
| `field-type-N`, `field-type`, `field-type-change` | field/type: the seven rows, then the folded line with Change | pick rows height `size-target`; the folded line type `body`, Change a text button | same |
| `field-choice-N` (`-row`, `-count`, `-remove`), `field-choice-add` | field/choice, field/choice-remove, field/choice-add | a text field per choice, its count type `meta` `colour-sub`, ✕ `size-target` square in `colour-sub` | same |
| `field-multi` | field/multi: "Several picks" (off: one pick) | a check row, height `size-target` | same |
| `field-single` | the single items a field was added to: "Added to single items or places, from their page." (a field), the same and "On 12 items and 1 place now." (a preset) | type `meta` `colour-sub`, as a section's caption | same |
| `field-unit-N` (`-label`) | field/unit | chips, at least `size-target` high and wide, wrapping; the picked one pressed | same |
| `field-date-0`, `field-date-1` (`-label`) | field/date-form: Full date, Month and year | pick rows | same |
| `field-tags`, `field-tag-N` (`-remove`), `field-tag-add`, `field-tags-none` | field/tag-add, field/tag-remove | the Item page's tag chips with ✕; "+ Add tag" its outlined add button, as the Item page's; "Not on any tag yet." type `meta` `colour-sub` | same |
| `field-item-N` | field/open-item | row: name type `name`, place type `meta` `colour-sub` | same |
| `field-hide`, `field-hide-why`, `field-shown-label` | field/hide | a check row, height `size-target`; the line type `meta` `colour-sub` | same |
| `field-keep-why` | why a preset can't be deleted | type `meta` `colour-sub` | same |
| `field-add-confirm` | field/add-new, the primary | Search's primary (fill `colour-accent`) | same |
| `field-delete` | field/delete | the Item page's delete button, at the page's end | in the pane's header, as the Item pane's Delete… |
| `link-I-N` (`-meta`) | link/open: a link on an item's or a place's page (`field-I`, its Nth link) | row at least `size-target`, name type `name`, the line under it type `meta` `colour-sub`, a place's icon in `colour-sub`, chevron | same |
| `link-I-N-remove` | link/remove | ✕, `size-target` square in `colour-sub` | same |
| `link-add-I`, `link-change-I` | link/pick: Add link…, or Change… | outlined button, height `size-target`; Add link… with the plus icon | same |
| `link-find` | link/find | as `move-field`; the keyboard stays down until it is tapped | takes the focus as the panel opens |
| `link-here`, `link-items`, `link-places` | the list's headings | type `meta-strong`, `colour-sub` | same |
| `link-pick-N` (`-sub`, `-check`) | link/choose: a row, items and places in one count | as the move picker's rows; an item without an icon, its line type `meta` `colour-sub` under the name; the words typed in bold | same |
| `link-none` | nothing is called what was typed | type `body` | same |
| `link-confirm` | link/confirm, the primary | Search's primary, in the sheet's foot | in the panel's foot |
| `choice-remove-*`, `delete-*` | the two questions | the Item page's question; the confirm filled, Keep it focused | same |

## Strings

The Italian of every line here is in `docs/design/sentences.md`, which a test holds to the app. The keys are the code's.

| Key | English |
|---|---|
| `itemsHeading` (Settings) | Items |
| `navFields` | Fields |
| `fieldsCount` | %1$d of your own · %2$d from Inventory (a zero part left out) |
| `fieldsYours` | Your fields |
| `fieldsInventory` | Inventory |
| `fieldWhere` | %1$s · on %2$s ("Text · on 4 items"; "Choice list · on the tag clothes and 2 items"; "1 item"; places as "2 places"; nowhere yet: "Not on anything yet") |
| `fieldNameTaken` (build) | There's already a field called “%s”. |
| `fieldHidden` | %s · Hidden |
| `newField` | New field |
| `fieldNameLabel` | Name |
| `fieldTypeLabel` | Type |
| `fieldTypes` | Text · Number · Date · Choice list · Checkbox · Link to an item or place · Web link |
| `fieldTypeFolded` | Type · %s |
| `change` | Change |
| `fieldTypeFixed` | %s · the type can't be changed |
| `choicesLabel`, `addChoice`, `severalPicks` | Choices · Add choice · Several picks |
| `choiceCount` | used %d times / used once |
| `unitLabel`, `unitNone` | Unit · none (units as R44: g, kg, ml, l, pieces, packs, cm, months) |
| `shownAs`, `fullDate`, `monthYear` | Shown as · Full date · Month and year |
| `whereItGoes`, `tagAdd`, `notOnTagYet` | Where it goes · Add tag · Not on any tag yet. |
| `addedFromItemPage` | Added to single items or places, from their page. |
| `takeOffTag` (a11y) | Take it off %s |
| `onItem` | On %s |
| `addField` | Add field |
| `shownHeading`, `hideField`, `hideFieldWhy` | Shown · Hide this field · Hidden fields keep their values but are not shown on item pages. |
| `presetOnSingleItems` | Added to single items or places, from their page. On %d items and %d places now. (a zero part left out; none: "Not on any now.") |
| `presetKept` | It comes with Inventory: you can hide it, not delete it. |
| `removeChoiceTitle`, `removeChoiceBody` | Remove “%s”? · It is used %d times, and goes from everywhere. (1: "It is used once, and goes from there."; only in the trash: "Only items in the trash use it. Restored, they come back without it.") |
| `remove`, `keepIt` | Remove · Keep it |
| `deleteFieldAction` | Delete field… |
| `deleteFieldTitle`, `deleteFieldBody`, `deleteField` | Delete the field “%s”? · Its %d values are deleted. This can't be undone. (1: "Its one value is deleted."; 0: "It holds no values.") · Delete field |
| `deleteFieldBodyTrash` | Only items in the trash have a value. This can't be undone. (Italian: "Contiene valori solo per oggetti nel cestino. Non si può annullare.") |
| `newFieldMore` (build) | New field… (the last row of an item's or a place's Add field) |
| `addLink`, `changeLink` | Add link… · Change… |
| `linkTo`, `linkIt` | Link to… · Link it |
| `linkFindSpoken` (a11y) | Find an item or a place (it shows Search's "Find items, places…") |
| `linkedAlready`, `linkSelf` | linked already · this item, this place |
| `linkNothing` | Nothing is called “%s”. |
| `linkRemoved` | Removed “%1$s” from “%2$s” |
| `pickField` (build, Windows) | Pick a field to see it here. (the pane while no field is open) |

Names and values in the interface's language (2026-12-25, build; R82):
- **Presets and ready-made fields** read in it ("Data di scadenza", "Marca") until the person renames them; a name is
  taken in both languages, so no two fields read the same after a change of language. One given its built-in name back
  follows the language again.
- **Units:** pieces, packs and months are words ("1 pezzo", "2 pezzi"); g, kg, ml, l and cm are written the same in both.
- **Dates:** "31/03/2027" and "03/2027" in Italian, "31 Mar 2027" and "Mar 2027" in English. An empty date says how one is
  typed (`dateHint`: "gg/mm/aaaa", "dd/mm/yyyy"); it is read day first, with `/`, `.`, `-` or a space, with the month's name,
  as digits alone, or as `YYYY-MM-DD`. A year of two digits is read as this century's after a day and a month (31/3/27), not after a month alone nor in digits alone, which take a year from 1900. Switching to another app with one still in the field does not save it: it may be half of a year of four; leaving the field, Enter, or closing the window on Windows does. "Month and year" shows and keeps no day.
- **Numbers:** the decimal mark is the language's; the other mark splits thousands where the groups are right ("1.500" is
  1500 in Italian). Both marks work as a decimal one everywhere else.
- **A web link** has "Open" beside it (`field-N-open`; a11y "Open Manual") once saved. Only http and https open; an address
  typed without either gets https.

Build notes (Task 15):
- Units are picked from the eight of R44 as chips; "Other…" (a typed unit) is left to the refinement pass, since no
  field of v1 needs one.
- The two questions and the trash's Empty share one component (`QuestionDialog`), so they look and behave alike.
- A field's name is unique, case ignored: a new field or a rename to a name another field has is refused and said
  under the name; on a page already left, on the list, where a failed write shows ("“Size” keeps its name. There’s
  already a field called “Brand”." / "«Taglia» mantiene il suo nome. C’è già un campo chiamato «Marca».").
  Under the name it has the warning icon, as Tags' taken name, and is announced (2026-12-25).
  Either line goes once the field has another name (2026-12-26). With Fields left too, it is said at the foot of the
  screen showing then, as is a change that could not be saved (`look.md`, "A failure after its screen has gone").
- A new field begun on an item's or a place's page goes back to it once, also when the form is closed while the field
  is still being added; it is added then too, and a form opened since stays open (2026-12-26). If its name turns out to be
  taken, that is said at the foot of the screen showing then, as is a field that could not be saved.
- On the phone, a new field that could not be saved is said in its sheet, over Add field (`field-new-failed-text`): the
  sheet covers the screen's foot, where the line is otherwise (2026-12-26). It is only ever about this form: the next one
  starts without it.
- The list's line, a failed write's or a refused name's, goes after its ten seconds on the screen: hidden by a sheet or a
  question, it waits (2026-12-26).
- A new field is made and put on its tags and on the item or place it was begun on in one write (2026-12-26): with one of
  them gone for good meanwhile, no field is made, and Add field says that it could not be saved each time. On an item
  moved to the trash meanwhile it is made, and is there if the item is restored.
- A check row ("Hide this field") is one control with its state, and every row shows the focus ring (2026-12-25).
- The counts (the list's rows, a choice's, the two questions') leave out items in the trash.
- On Windows the screen takes the keys again whenever the pane's own field goes, so Esc and Ctrl+N keep working after
  the new field closes or is added.

- On the phone too, the new field's sheet and a page with a name in "Add choice" ask before they close (`look.md`,
  "Leaving with something typed").

## Checks

```
Round B pages (design/stage3/fields-*), light and dark:
contrast fails 0, phone targets under 40 dp 0, size outliers 0; look-alikes 10 (the checker's "name" rule pairing
the Name field with row titles: a false alarm, tools/borrowed_axes.py)
```

The link field's pages (design/stage3/link-*), 2026-12-27, light and dark: contrast fails 0, phone targets under 40 dp 0;
size outliers 11, all rows made taller by a second or third line of text; look-alikes 16, the page's own "Add…" buttons
and search fields paired with each other, alike because they do alike things.

Layout (`ck layout`, phone and Windows): its one real finding, the "Type" heading as near the Name field as the list
it heads, is fixed; the warnings left are known patterns (the keyboard lifting Add field, ✕ for clear or close, chips
as wide as their word, the 48 dp Change). Every text colour reaches 7:1 in both themes; type on the three sizes, spacing on the 4 dp
grid. Against SPEC: R44 (each type and its settings), R45 (single items, rename, hide, the kept preset), R46 (a tag
or an item) pass as drawn.

## For the refinement pass

- "Shown" right under a date's "Shown as" (decision 6): the other wording was "On item pages".
- A field value that does not read as its type (`docs/design-register.md`, Stage 3).
