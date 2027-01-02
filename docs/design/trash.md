# The trash (R152)

**Status:** v1, provisional (owner, 2026-12-01: layout picks are quick fixes, refined afterwards). Round B of stage 3,
phone and Windows, approved 2026-12-14 ("use the defaults for v1"). Critiqued before review (design-critique-plus,
three independent passes), then checked for colour, type and layout. On the v1 look (`docs/design/look.md`,
`design/stage2/tokens.css`); no new token.

**Pages** (`design/stage3/`, sample data only): phone `trash-phone`, `trash-phone-empty-question`,
`trash-phone-restored`, `trash-phone-empty`; Windows `trash-windows` (and `-wide`), `trash-windows-empty-question`,
`trash-windows-restored`, `trash-windows-empty`.

**Functions:** see the deleted items and how long each has left; restore one, whole; empty the trash. Reached from
Settings ("Items" › "Trash", `docs/design/fields.md` decision 1). The data layer is built (stage 3, Task 3): the
30 days are stamped so every device counts the same days, and a restore past day 30 is refused. With a sync folder the purge comes 7 days later (R152); until then the item is neither shown nor counted, and emptying the trash leaves it to that purge.

## Decisions

| # | Decision | Answer |
|---|---|---|
| 1 | Where it is reached | "Trash" in Settings' section "Items", under "Fields": "4 items · deleted for good after 30 days" |
| 2 | The list | newest deleted first. Each row: the name, then "23 days left · Chest of drawers › Drawer 2" (the last two parts of its place path, or "–", read out "Not placed"), and "Restore". Three days left or fewer adds the warning icon before the days, in `colour-error`; the words stay in ink (look.md's status colours). A row opens nothing else in v1 |
| 3 | Restoring | the item comes back whole (photos, tags, fields, place). Its place, or where that place's items went when it was deleted meanwhile (R152), or unplaced when there is none. The notice where the undo bar sits: "Bleach is back in Cabinet under the sink" or "Bleach is back, not placed (its place was deleted)", with "Open" (opens the item). No Undo: deleting it again is one step from its page. Right after a delete, the line's own Undo restores it without a visit here, and that line ends this notice (`docs/design/item.md` P12) |
| 4 | Emptying | "Empty trash…" under the list (phone and Windows) asks "Empty the trash?" / "4 items and their photos are deleted for good. This can't be undone." (once prices are recorded, stage 10, it adds "What you paid for them stays in your prices.") Keep them (focused) / Empty trash. No typed word |
| 5 | Nothing in the trash | "The trash is empty" / "Deleted items stay here for 30 days, then go for good." "Empty trash…" is not shown |
| 6 | Windows | one list held to a reading width under the title (no pane: a row opens nothing in v1), Empty trash… under it as on the phone. Keys (build): Tab and arrows move between the rows' Restore buttons, and after a restore the next row's has the focus (2026-12-25); Esc closes the question first, then goes back to Settings |

## Elements

| Test tag | Purpose | Phone token | Windows token |
|---|---|---|---|
| `trash-title`, `trash-back` | the title "Trash"; nav/back | type `title`; `size-target` square | same, back to Settings |
| `trash-why` | what the trash is | type `meta`, `colour-sub` | same |
| `trash-list`, `trash-row-N` (`-meta`, `-soon`) | the rows; the days left and place; the warning icon | name type `name`, meta type `meta` `colour-sub`, icon `size-icon-small` in `colour-error` | same, the list `size-content` wide at most |
| `trash-restore-N` | trash/restore; read out with its item ("Restore Bleach") | the secondary button (outlined), height `size-target`, type `action` | same |
| `trash-empty` | trash/empty | the outlined wide button, as "+ Add tag", under the list | same |
| `empty-trash-*` | the question: title, body, Keep them, Empty trash | the Item page's question; Empty trash filled, Keep them focused | same |
| `restored-text`, `restored-open` | the notice; item/open | Search's undo bar, with Open as its button | same |
| `empty-title`, `empty-body` | nothing in the trash | type `title` / `body` | same |

## Strings

The Italian of every line here is in `docs/design/sentences.md`, which a test holds to the app.

| Key | English |
|---|---|
| `navTrash`, `trashTitle` | Trash |
| `trashSummary` (Settings) | %d items · deleted for good after 30 days (1: "1 item"; none, build: "Empty") |
| `trashWhy` | Deleted items stay here for 30 days, then go for good. |
| `daysLeft` | %d days left / 1 day left |
| `restore` | Restore |
| `restoredIn` | %1$s is back in %2$s |
| `restoredUnplaced` | %s is back, not placed (its place was deleted) |
| `openItem` | Open (the Item page's key) |
| `emptyTrashAction` | Empty trash… |
| `emptyTrashTitle`, `emptyTrashBody` | Empty the trash? · %d items and their photos are deleted for good. This can't be undone. (1: "1 item and its photos are deleted for good.") |
| `keepThem`, `emptyTrash` | Keep them · Empty trash |
| `trashEmptyTitle` | The trash is empty |
| `restoredNoPlace` (build) | %s is back, not placed (an item that never had a place) |

With a sync folder, an item past its 30 days leaves the list at once, and is deleted for good by the first sync 7 days
later (R152): by then an undo or a restore made in time on the other device has arrived. With no sync folder, it leaves the list at once
too, and is deleted for good when the app next starts or the trash is next opened (build).

## Checks

```
Round B pages (design/stage3/trash-*), light and dark:
contrast fails 0, phone targets under 40 dp 0
```

Every text colour reaches 7:1 in both themes; the warning icon clears 3:1. Kept from the layout check: Empty trash
and Restore are two different controls, one under the list and one on each row; the Windows list at a reading width
leaves space beside it (a note, not a defect). Against SPEC: R152's trash (30 days, restore whole, empty asks first,
prices stay) passes as drawn.

## For the refinement pass

- A row that opens the item read-only, to check it before restoring.
