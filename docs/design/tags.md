# Tags (R34, R35, R37, R38, R47, R152)

**Status:** v1, provisional. Every layout decision here is a quick fix to get the app working, refined afterwards
(owner, 2026-12-01). Phone approved 2026-12-02 ("If there are no contradictions and they suit real world case
scenarios, use the defaults for all 8 Tags decisions"), decision 4 changed because its default contradicted the sibling
rule; Windows and the new decision 4 approved 2026-12-02 ("If there are no contradictions, use the defaults"). On the v1
look (`docs/design/look.md`, `design/stage2/tokens.css`); no new token. Gap check before merging (2026-12-03, owner: "Fix
all"): decisions 9 and 10, the zero and singular counts, a delete with several sub-tags and a rename, the Delete key's
target, the path line, and two same-name siblings after a sync; none needs a new page.

**Pages** (`design/stage2/`, sample data only): phone `tags-phone`, `tags-phone-tag`, `tags-phone-move`,
`tags-phone-kind`, `tags-phone-new`, `tags-phone-new-taken`, `tags-phone-delete`, `tags-phone-delete-clash`,
`tags-phone-kind-remove`; Windows `tags-windows` (and `-wide`), `tags-windows-subtag`, `-move`, `-kind`, `-new`,
`-new-taken`, `-delete`, `-delete-clash`, `-kind-remove`.

**Stage 2 functions:** browse the top-level tags, grouped by kind, and open a tag to see its sub-tags; add a tag or a
sub-tag, rename it, move it under another tag (one parent, no loops: R34, R35), set its kind (R37), delete it asking
first (R152); add, rename and remove kinds (R47); a new install starts with Function, Project, Season, Place-like and
Other (R38). "Show its items" opens Search filtered by the tag, its sub-tags included. Reached from Search's "Tags".
Not drawn: kept-together tags and home places (R36, stage 5); a module tag's delete warning (R151, no modules yet).

## Decisions

| # | Decision | Answer |
|---|---|---|
| 1 | How a kind shows | as a group heading over its top-level tags ("Function", "Project", …, then "No kind" last) |
| 2 | Moving a tag | "Move under…" opens a picker of tag paths with "Top level" first. Where the tag is now is marked "now" and not offered; its own sub-tags are not offered (R35); a tag that already has a child of the same name is shown, not offered, with "has a “sewing”" |
| 3 | Where kinds are edited | an "Edit kinds" section at the end of the Tags list, under a strong rule: each kind with Rename (pencil) and Remove (✕), then "Add a kind" |
| 4 | A sub-tag that a delete would put next to one of the same name | it is renamed "red (fabric)" (its name, then the deleted parent's in brackets) and the delete question says so before it acts. A name taken that way too gets a number ("red (fabric) 2", build). Tag names stay unique among siblings (`docs/design/search.md`, "A new tag's name"); the default ("both stay, told apart by where they sit") was dropped because both would sit at the same level (owner, 2026-12-02) |
| 5 | The delete question | "Delete “sewing”?" / "Its 2 sub-tags move up to the top level. 4 items lose this tag; nothing else changes. This can’t be undone." / "Keep it" and "Delete". A sub-tag's sub-tags move up under its parent ("…move up under “crafts”."); with no sub-tags that sentence goes; the item count is the items that carry the tag itself (R152), and with none that sentence goes too. Since 2026-12-25 (build): items in the trash are not counted, places that carry it are ("4 items and 2 places lose this tag; nothing else changes."), and when the tag puts fields on things the question says so instead of "nothing else changes": "4 items lose this tag. The fields “Size” and “Colour” no longer show where only this tag put them." Several sub-tags where one is renamed (decision 4): "Its 2 sub-tags move up to the top level; “red” becomes “red (fabric)” because a top-level “red” is already there." Since 2026-12-12 (owner, stage 3 round A): the question also asks "Type DELETE to go ahead." with a field, and the button reads "Delete tag", disabled until the field holds the word, as the Place page's decision 9 (`docs/design/place.md`: the word follows the app's language; capitals and spaces around it not checked; the disabled button a flat `colour-selected` fill). A tag still goes for good, with no trash; its items stay. Pages `tags-phone-delete-typed`, `tags-windows-delete-typed`. A tag on nothing (no item, place, field or sub-tag) gets the question without the word, Keep it focused |
| 6 | Removing a kind | "Remove the kind “Function”?" / "Its 2 tags move to No kind. The tags and their items stay. This can’t be undone." / "Keep it" and "Remove". A kind no tag carries asks too: "No tag has it. This can’t be undone." (owner, 2026-12-06: no undo follows a removal, so it always asks) |
| 7 | A new tag | "New tag" makes a top-level tag with no kind; "New sub-tag" on a tag's page makes one under that tag, with the parent's kind. A name a sibling has is refused: "A top-level tag called “gifts” exists already." (or "“sewing” has a sub-tag called “…” already."), and Add is disabled |
| 8 | Anything to change | none |
| 9 | Renaming a tag or a kind, adding a kind (gap check, 2026-12-03) | New tag's sheet (phone) or panel (Windows, under the button that opened it), with the field filled with the current name and "Save" as its primary: "Rename “sewing”", "New kind" (Add), "Rename the kind “Function”". Save and Add stay disabled while the field is blank or unchanged. A tag's name follows the sibling rule (decision 7's messages); a kind's name is its own among the kinds, compared the same way (case and outer spaces ignored): "A kind called “Project” exists already." |
| 10 | Moving a tag and its kind (gap check) | a moved tag keeps its kind; moving changes where it sits, not what kind it is. Moved to the top level, it shows under its kind's heading |

### Windows

| # | Decision | Answer | Settled by |
|---|---|---|---|
| W1 | Layout | the list of tags on the left and the open tag's page in a pane beside it (`size-pane`), as Search's results and item pane; a click or Enter on a row opens it there; ✕ or Esc closes the pane | Search's decision 7, the Item page's W1 (approved) |
| W2 | The tag's commands | in the pane's header, under the title: Rename, Move under…, Kind: …, Delete… (last, the phone's order) | the Item page's W1 (commands in the pane's header) |
| W3 | A sub-tag in the pane | a back arrow left of its title returns to its parent (Alt+Left); ✕ still closes the pane | the phone's back; conventions |
| W4 | Panels and questions | Move, Kind and New tag open Search's panels (New tag under its button in the top bar); the two questions are dialogs over the window, Keep it focused; closed, they give the focus back to the button they were opened from with the keyboard. A panel under a button low in the list moves up until it is whole in the window (2026-12-28) | Search's and the Item page's panels and dialog (approved) |
| W5 | Keys | Ctrl+N new tag; F2 rename; Ctrl+M move; Delete asks to delete the tag open in the pane when no text field has the focus (with no pane open, it does nothing); arrows and Enter in the list; Esc closes a panel or dialog first, then the pane, then goes back to Search; Alt+Left to the parent | Windows conventions; WCAG 2.1.1 |
| W6 | One recorded look-alike (R96) | the taken name in New tag's field and the same tag's row in the list; the checker counts the shared word | the checker's rule (an inherent pair, as the Item page's W5) |
| W7 | Anything to change | none | owner |

## Elements

| Test tag | Purpose | Phone token | Windows token |
|---|---|---|---|
| `tags-screen` | the Tags screen | the whole screen | the window's view |
| `tags-back` | nav/back to Search | `size-target` square, bar | same, tooltip Esc |
| `tags-title` | the title "Tags" | type `title` | same |
| `kind-group-N` | a kind's heading over its tags | type `meta-strong`, `colour-sub` | same |
| `tag-row-<name>` (build: `tag-row-N`) | tag/open: icon, name, "4 items · 2 sub-tags", › | row `size-target` min, rule `colour-rule`; type `name` and `meta` | same; the open row marked with a `size-rule-strong` `colour-ink` edge |
| `tag-new` | tag/new | full-width outlined button after the tags | outlined button in the top bar, tooltip Ctrl+N |
| `kinds-heading` | "Edit kinds" | as `kind-group-N`, under a `size-rule-strong` `colour-ink` rule | same |
| `kind-N`, `kind-N-edit`, `kind-N-delete` | a kind; kind/rename (pencil); kind/delete (✕) | row `size-target`; icons `size-target` square | same, tooltips |
| `kind-new` | kind/new, "Add a kind" | ghost button | same |
| `tag-title` | the open tag's name | the page's title | the pane's title |
| `tag-up` | nav/back to the parent tag | — (the bar's back) | `size-target` square, tooltip Alt+Left |
| `tag-close` | nav/close (✕) | — | `size-target` square, tooltip Esc |
| `tag-path` | "Top level" or "Under sewing" (the parent's full path: "Under crafts › sewing") | type `meta`, `colour-sub` | same |
| `tag-items` | tag/show-items, the page's one primary (not drawn when no item carries the tag or its sub-tags; `tag-count` then reads "No items carry it yet.") | Search's primary, height `size-target` | same |
| `rename-title`, `rename-field`, `rename-error`, `rename-save` | Rename a tag or a kind, and New kind (decision 9): title, field, taken-name message, Save (New kind's button: `kind-add`) | New tag's sheet | New tag's panel |
| `tag-count` | "4 carry “sewing”, 2 more through its sub-tags" | type `meta`, `colour-sub` | same |
| `subtags-heading`, `subtags-none` | "Sub-tags"; "None yet." | as `kind-group-N`; type `meta` | same |
| `subtag-row-N` (build) | a sub-tag's row on a tag's page or pane, as `tag-row-N` (the list keeps `tag-row-N`: on Windows both show at once) | as `tag-row-N` | same, never marked open |
| `tag-new-sub` | tag/new-sub | full-width outlined button | same |
| `tag-rename`, `tag-move`, `tag-kind` | the tag's commands | full-width outlined buttons | ghost buttons in the pane's header, tooltips F2, Ctrl+M |
| `tag-delete` | tag/delete | underlined text button with a bin icon, under a rule at the page's end | "Delete…" last in the header's commands, tooltip Delete |
| `move-why`, `move-field`, `move-top`, `move-N` | the move picker: what moves; find; Top level; a target path (`now` / `has a “…”` at the right, disabled) | Search's sheet and pick rows | Search's panel |
| `kind-pick-N` | kind/pick, with a check on the current one | pick rows | same, in a panel |
| `new-tag-label`, `new-tag-field`, `new-tag-error`, `new-tag-where`, `new-tag-add` | New tag: label, field, taken-name message, where it goes, Add | as the Item page's name field and its message; Add is the sheet's primary | same, in a panel |
| `delete-title`, `delete-body`, `delete-type-label`, `delete-type`, `delete-keep`, `delete-confirm` | the delete question and its typed word (decision 5) | the Item page's dialog, the field as the Place page's | the Item page's Windows dialog |
| `kind-remove-title`, `kind-remove-body`, `kind-remove-keep`, `kind-remove-confirm` | the remove-kind question | the same dialog | same |
| `undo-text`, `undo` | the undo bar after a kind changed, a move or a rename (S2) | Search's undo bar, at the screen's foot | same, Undo's tooltip Ctrl+Z |

Test tags the build adds for its tests, not elements of their own: `tag-pane` (Windows' pane), `tags-panel` (Windows'
panel), `delete-dialog` and `kind-remove-dialog` (the questions' dialogs), `tags-failed-text` and `tags-failed-icon`
(the failure line), `new-tag-error-text` and `new-tag-error-icon`, `rename-error-text` and `rename-error-icon` (the
taken-name messages).

## Strings

| Key | English | Italian |
|---|---|---|
| `tagsTitle` | Tags | Etichette |
| `kindNone` | No kind | Nessun tipo |
| `kindName` (defaults, R38; R82: they follow the language until renamed) | Function / Project / Season / Place-like / Other | Funzione / Progetto / Stagione / Luogo d’uso / Altro |
| `tagMeta` | %d items · %d sub-tags (1: "1 item", "1 sub-tag"; no sub-tags: "4 items") | %d oggetti · %d sub-etichette (1: "1 oggetto", "1 sub-etichetta"; senza: "4 oggetti") |
| `newTag` | New tag | Nuova etichetta |
| `editKinds` | Edit kinds | Modifica i tipi |
| `addKind` | Add a kind | Aggiungi un tipo |
| `renameKindNamed`, `removeKindNamed` (a11y) | Rename %s / Remove %s | Rinomina %s / Rimuovi %s |
| `tagTopLevel` | Top level | Primo livello |
| `tagUnder` | Under %s (the parent's path, unquoted) | Sotto %s |
| `showItems` | Show its %d items (1: "Show its item") | Mostra %d oggetti (1: "Mostra l’oggetto") |
| `tagCount` | %d carry “%s”, %d more through its sub-tags (no sub-tag items: "%d carry “%s”"; 1: "1 carries “%s”", "1 more") | %d oggetti hanno «%s», altri %d solo tramite una sub-etichetta (none through a sub-tag: "%d oggetti hanno «%s»"; none of its own: "%d oggetti hanno «%s» solo tramite una sub-etichetta"; 1: "1 oggetto ha «%s»", "un altro") |
| `noItemsYet` | No items carry it yet. | Nessun oggetto ha ancora questa etichetta. |
| `subTags` | Sub-tags | Sub-etichette |
| `noneYet` | None yet. | Ancora nessuna. |
| `newSubTag` | New sub-tag | Nuova sub-etichetta |
| `rename` | Rename | Rinomina |
| `moveUnder` | Move under… | Sposta sotto… |
| `kindIs` | Kind: %s | Tipo: %s (no kind: "Tipo: nessuno") |
| `deleteTag` (phone) | Delete tag | Elimina etichetta |
| `deleteTagWindows` | Delete… | Elimina… |
| `moveTitle` | Move “%s” under… | Sposta «%s» sotto… |
| `moveWhy` | “%s” and its sub-tags go under the tag you pick. Its own sub-tags are not offered. | «%s» e le sue sub-etichette vanno sotto l’etichetta che scegli, quindi non compaiono nell’elenco. |
| `findTag` | Find a tag | Cerca un’etichetta |
| `now` | now | attuale |
| `hasChildNamed` | has a “%s” | ha già «%s» |
| `kindTitle` | Kind of “%s” | Tipo di «%s» |
| `name` | Name | Nome |
| `newTagWhere` | A top-level tag, with no kind. Move it or give it a kind from its page. | Un’etichetta di primo livello, senza tipo. Dalla sua pagina puoi spostarla o darle un tipo. |
| `newSubTagWhere` | Under “%s”, with its kind. | Sotto «%s», con lo stesso tipo. |
| `tagTakenTop` | A top-level tag called “%s” exists already. | Esiste già un’etichetta di primo livello «%s». |
| `tagTakenUnder` | “%s” has a sub-tag called “%s” already. | «%s» ha già una sub-etichetta «%s». |
| `add` | Add | Aggiungi |
| `renameTagTitle` | Rename “%s” | Rinomina «%s» |
| `newKindTitle` | New kind | Nuovo tipo |
| `renameKindTitle` | Rename the kind “%s” | Rinomina il tipo «%s» |
| `save` | Save | Salva |
| `kindTaken` | A kind called “%s” exists already. | Esiste già un tipo «%s». |
| `deleteTagTitle` | Delete “%s”? | Eliminare «%s»? |
| `deleteTagSubsTop` | Its %d sub-tags move up to the top level. (1: "Its sub-tag “%s” moves up to the top level.") | Le sue %d sub-etichette si spostano al primo livello. (1: "La sua sub-etichetta «%s» si sposta al primo livello.") |
| `deleteTagSubsUnder` | Its %d sub-tags move up under “%s”. (1: "Its sub-tag “%s” moves up under “%s”.") | Le sue %d sub-etichette si spostano sotto «%s». (1: "La sua sub-etichetta «%s» si sposta sotto «%s».") |
| `deleteTagRenamed` | Its sub-tag “%s” moves up to the top level, renamed “%s” because a top-level “%s” is already there. (under a parent: "…moves up under “%s”, renamed “%s” because “%s” already has a “%s”.") | La sua sub-etichetta «%s» si sposta al primo livello e diventa «%s», perché al primo livello c’è già «%s». (sotto un’etichetta: "…si sposta sotto «%s» e diventa «%s», perché «%s» ha già «%s».") |
| `deleteTagSubsRenamed` (several sub-tags, one renamed) | Its %d sub-tags move up to the top level; “%s” becomes “%s” because a top-level “%s” is already there. (under a parent: "…move up under “%s”; “%s” becomes “%s” because “%s” already has a “%s”.") Several renamed (build): each clause in the list's order, joined with "; ": "…; “blue” becomes “blue (fabric)” because a top-level “BLUE” is already there; “red” becomes “red (fabric)” because a top-level “Red” is already there." | Le sue %d sub-etichette si spostano al primo livello; «%s» diventa «%s», perché al primo livello c’è già «%s». (sotto un’etichetta: "…si spostano sotto «%s»; «%s» diventa «%s», perché «%s» ha già «%s».") Più d’una (build): ogni frase nell’ordine della lista, unite da "; ". |
| `deleteTagSubsRenamed`, a clause renamed because another sub-tag of its name moves up too ("grey" and "Grey" under "wool"; build; the Italian is the owner's, 2026-12-27; the English is provisional, for the design pass; only the several-sub-tags form can say it) | …; “%s” becomes “%s” because “%s” moves up too. (top level or under a parent alike) | …; «%s» diventa «%s», perché si sposta anche un’altra sub-etichetta «%s». |
| `deleteTagLoses` | %d items and %d places lose this tag; nothing else changes. (one kind only: "%d items lose…"; 1: "1 item loses this tag; …"; after a rename: "%d items lose “%s”."; with fields, below: "%d items lose this tag.") | %d oggetti e %d posti perdono questa etichetta. Non cambia altro. (1: "1 oggetto perde questa etichetta. …"; dopo un cambio di nome: "%d oggetti perdono «%s»."; con campi, sotto: "%d oggetti perdono questa etichetta.") |
| `deleteTagFields` | The fields “%s” and “%s” no longer show where only this tag put them. (1: "The field “%s” no longer shows where only this tag put it."; over 3: "%d fields no longer show…") | I campi «%s» e «%s» non compaiono più dove li metteva solo questa etichetta. (1: "Il campo «%s» non compare più dove lo metteva solo questa etichetta."; più di 3: "%d campi non compaiono più…") |
| `cantUndo` | This can’t be undone. | Non si può annullare. |
| `deleteTagConfirm` (2026-12-12; `typeWord` and `deleteWord` are the Place page's) | Delete tag | Elimina etichetta |
| `removeKindTitle` | Remove the kind “%s”? | Rimuovere il tipo «%s»? |
| `removeKindBody` | Its %d tags move to No kind. The tags and their items stay. This can’t be undone. (1: "Its tag moves to No kind. The tag and its items stay. …"; 0: "No tag has it. This can’t be undone.") | Le sue %d etichette passano a Nessun tipo. Le etichette e i loro oggetti restano. Non si può annullare. (1: "La sua etichetta passa a Nessun tipo. L’etichetta e i suoi oggetti restano. …"; 0: "Nessuna etichetta ha questo tipo. Non si può annullare.") |
| `tagKindSet`, `tagKindCleared` (undo bar) | “%s” now has the kind %s / “%s” now has no kind | «%s» ora è di tipo %s / «%s» ora è senza tipo |
| `tagMovedUnder`, `tagMovedTop` (undo bar) | Moved “%s” under “%s” (the new parent's path) / Moved “%s” to the top level | Etichetta «%s» spostata sotto «%s» / Etichetta «%s» spostata al primo livello |
| `tagRenamed`, `kindRenamed` (undo bar) | Renamed “%s” to “%s” / Renamed the kind “%s” to “%s” | Etichetta «%s» rinominata in «%s» / Tipo «%s» rinominato in «%s» |
| `remove` | Remove | Rimuovi |
| `keyNewTag`, `keyRename`, `keyMove`, `keyUp` (Windows tooltips) | Ctrl+N / F2 / Ctrl+M / Alt+Left | Ctrl+N / F2 / Ctrl+M / Alt+Freccia sinistra |

`keepIt`, `delete`, `close`, `back` and the keys Esc and Delete are the Item page's. "Rimuovi" is kept for a kind:
removing a kind is not taking a tag off an item (Search's "Togli").

## States

The list (tags by kind, Edit kinds); a tag's page with sub-tags, and a sub-tag's page with none ("None yet."); the move
picker; the kind picker; New tag, and its taken-name message; the delete question, with and without a rename
(decision 4); the remove-kind question.

- **No tags yet.** The list shows "New tag" and Edit kinds only (build).
- **A tag deleted or moved on another device while its page is open.** The page closes and the list shows the tree as
  it is now (build; as the Item page's decision 10, without a line).
- **Two sibling tags of one name** (a sync can bring them together, `docs/design/search.md`). Both rows show, told
  apart by their counts; Rename fixes it; Move marks their parent "has a “…”" as for any taken name (build).
- **A tag with no items.** No "Show its items"; the count line reads "No items carry it yet." (`tag-items`).
- **A write that fails.** The Item page's `itemActionFailed` line where the undo bar sits (build).
- **A question changed by a sync while it shows.** The delete or remove-kind question updates while open, so it says
  what its change would do now (decision 4). A confirm the sync overtook (Delete or Remove pressed before the question
  updated) is refused: nothing changes, and the question shows the new text, Keep it focused, with no extra line and no
  failure line (owner default, 2026-12-03). A kind no tag has any more keeps the count it showed; its Remove then goes
  ahead, as the person already agreed to more (build).

## Interactions

- **Phone:** a row opens the tag's page; back returns. Sheets close with ✕, back or a tap on the scrim; with a name typed
  they ask first (`look.md`, "Leaving with something typed"). "Show its
  items" opens Search with only this tag as a filter and an empty field (Task 15: `SearchModel.showTag`).
- **Windows:** as W1–W5; panels close on Esc or ✕, asking first as on the phone.

## Checks

```
Approved Search, Quick add and Item pages plus these, light and dark:
look-alikes: 0 new except W6 (the taken name, 2 pages); 12 elsewhere are the Item page's W5
contrast fails 0, phone targets under 40 dp 0, size outliers 1 (Quick add's recorded exception)
```

Layout: phone at 320 and 412 dp, normal and twice the text size, keyboard up: nothing cut or covered. Windows at 1280
and 1920, normal and twice: nothing cut; panels and dialogs cover the page while open. Kept warnings: one glyph per
meaning across the app (the tag icon on every tag; + for every add; ✕ for "remove from this list" as on the Item page's
tags); rows outweigh the primary (as on Search). Against SPEC: R34, R35, R37, R38, R47 and R152 pass as drawn; R96 with
W6. Two design reviews (design-critique-plus, phone and Windows); their fixes are in.

## Safeguards (owner, 2026-12-06, from the stage 2 phone walk)

The walk found that a kind with no tags went at one tap, and that a kind changed, a move or a rename could only be
put back by hand. The rule now: a question before what cannot be undone, an undo bar after what can.

| # | Decision | Chosen |
|---|---|---|
| S1 | Removing a kind no tag has | asks, as decision 6 |
| S2 | A tag's kind changed, a tag moved, a tag or kind renamed | the undo bar at the screen's foot, as Search's and the Item page's: what changed ("Moved “sewing” under “winter”") and Undo, for 10 s or until the next change. Undo puts back what was stored just before. On Windows Ctrl+Z is Undo while no panel is open (a panel's field keeps its own Ctrl+Z); Undo's tooltip says so |
| S3 | Choosing what the tag already has (its kind, where it is) | nothing changes and no bar shows |
| S4 | A tag taken off items (Search, the Item page) | keeps its undo bar (no change) |
| S5 | Kinds apart from tags | a screen or sheet of their own, so the Tags list is shorter: in the design register for later |

Undo never overwrites another device's change: the bar goes when what it changed is changed again or deleted there,
or when what it would put back (the old kind, the old parent) is gone. An Undo that still cannot be done (the old name
taken meanwhile) shows the failure line; a failure line takes the bar's place, and its Undo with it (build, gap check).

Pages: `tags-phone-undo` (a kind changed), `tags-windows-undo` (a rename), `tags-phone-kind-remove-empty` and
`tags-windows-kind-remove-empty`; Search's results pages show a count ("≈12", "×6", `docs/design/search.md`). Checks
over the whole approved set, light and dark: look-alikes 16 (as recorded, none new), size outliers 1 (as recorded),
contrast fails 0, phone targets under 40 dp 0. The pages and the build (a kind changed and undone, a rename undone, the
question for a kind no tag has, "≈3" on a Search row) were walked on the phone and approved for v1 (owner, 2026-12-06).

## Adding items from a tag (owner, 2026-12-06, from the stage 2 phone walk)

A tag's page could show its items but not take new ones: tagging always started from Search. "Add items…" starts
from the tag.

| # | Decision | Chosen |
|---|---|---|
| A1 | The way in | "Add items…" (outlined, + icon) on every tag page and pane: under "Show its items" when items carry the tag, alone where it would be when none does. "No items carry it yet." stays a line, not a button: a button says what tapping does |
| A2 | The picking screen | Search with selection on from the start: every item, the search field, the matching tags and the filter chips as on Search; the title "Add items to “red skirt”"; a tap anywhere on a row ticks or unticks it, and rows have no › (nothing opens from here). Each row shows its place as in Search (search.md S5; owner, 2027-01-02): under the tags on the phone, in a Place column on Windows, where the list is `size-content` wide, and wider in step with a larger text size |
| A3 | Items that carry the tag | shown ticked; unticking one takes the tag off it on save, and only this tag: a parent the item carries itself stays |
| A4 | Items that carry it only through a sub-tag (a parent's page) | ticked, the box in `colour-sub`, "through “red skirt”" on the row; not changeable here (it would mean removing the sub-tag) |
| A5 | Picks and searches | the picks stay whatever the search shows, so items can be gathered from several searches; the save bar counts all of them: "6 picked, 1 unticked · 3 not shown" |
| A6 | Saving | the primary at the foot names what it does: "Add to 6 items", "Remove from 1 item", "Add 6 · remove 1"; disabled with nothing to save. One write (nothing half done); then back to the tag page. While it saves, ticks wait (a tick then would be lost when the screen leaves) |
| A7 | Back (Esc on Windows) | the keyboard first (Android), then a narrowed list (text, chips, "Not placed") comes back whole, all at once, picks kept; then, with picks not saved, the question; with none, back to the tag. ✕ acts as back on the whole list |
| A8 | The question | "Leave without saving?" / "The 6 items you picked won’t be tagged “red skirt”." (with removals: "Your changes to 7 items won’t be saved: “red skirt” stays as it was."); Keep picking (outlined, focused) and Leave (filled), the Tags delete question's layout |
| A9 | Windows | the same screen in the window, as Search's layout (field at the top, grid rows, the content width); Ctrl+F finds, Ctrl+S saves, Esc as A7; the tag's pane has "Add items…" under "Show its items" |
| A10 | One recorded look-alike (R96) | "Add items…" in the tag's pane and "Add a kind" at the list's foot, both on the wide Windows page: the same + and the verb "Add", by the rule of one glyph per meaning (Checks, kept warnings); an outlined button against a ghost one |

Elements: `tag-add-items` (tag/add-items); `tag-items-title`, `tag-items-close`; rows `row-N` with `row-N-select` and `result-N-place`;
`suggest-tag-N`; `picked-count`, `tag-items-save` (tag/save-items, the screen's one primary); `leave-dialog`,
`leave-title`, `leave-body`, `leave-keep`, `leave-confirm`; `tag-items-failed-text` after a failed save (the Item
page's `itemActionFailed`).

| Key | English | Italiano |
|---|---|---|
| `addItems` | Add items… | Aggiungi oggetti… |
| `addItemsTitle` | Add items to “%s” | Aggiungi oggetti a «%s» |
| `pickedCount` | %d picked, %d unticked · %d not shown (none: "Tick the items to tag") | %d scelti, %d tolti · %d non mostrati (1: "1 scelto", "1 tolto", "1 non mostrato"; nessuno: "Spunta gli oggetti da etichettare") |
| `saveTagging` | Add to %d items · Remove from %d items · Add %d · remove %d (none: "Add items", disabled) | Aggiungi a %d oggetti · Togli da %d oggetti · Aggiungi %d · togli %d (nessuno: "Aggiungi oggetti") |
| `throughSubTag` | through “%s” | tramite «%s» |
| `leaveTitle` | Leave without saving? | Uscire senza salvare? |
| `leaveBody` | The %d items you picked won’t be tagged “%s”. / Your changes to %d items won’t be saved: “%s” stays as it was. | I %d oggetti scelti non avranno «%s». / Le modifiche su %d oggetti non verranno salvate: «%s» resta com’era. |
| `keepPicking`, `leave` | Keep picking · Leave | Resta qui · Esci |

Pages: `tags-phone-tag` and `tags-phone-tag-empty` (with the button), `tags-phone-pick`, `tags-phone-pick-filtered`,
`tags-phone-pick-leave`, and the Windows `tags-windows-pick` (and `-wide`), `tags-windows-pick-leave`; the Tags pages
redrawn with the button. Checks over the whole approved set, light and dark: look-alikes 16 (the 14 recorded, and A10),
size outliers 1 (Quick add's recorded one), contrast fails 0, phone targets under 40 dp 0. The picking screen and the
tag page with "Add items…" were walked on the phone and approved for v1 (owner, 2026-12-06).

## For the refinement pass

- Delete's place in a pane's commands: last here, first on the Item pane.
- The "Edit kinds" heading drawn as a kind heading, set apart only by its rule.
- At 1920 the list's rows run wide, the kind row's icons far from its name (as Search's rows).
- A tree view on Windows (expand a tag in the list) instead of opening sub-tags in the pane.
