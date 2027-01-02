# Places (R09, R29, R30, R152)

**Status:** v1, provisional (owner, 2026-12-01: layout picks are quick fixes, refined afterwards). Round A of stage 3,
phone and Windows, approved 2026-12-12 ("The rest are accepted"; decision 1 "Accepted for v1"). Critiqued before
review (design-critique-plus, three passes). On the v1 look (`docs/design/look.md`, `design/stage2/tokens.css`); no new
token.

**Pages** (`design/stage3/`, sample data only): phone `places-phone`, `places-phone-entry`, `places-phone-new`,
`places-phone-empty`; Windows `places-windows` (and `-wide`), `places-windows-entry`, `places-windows-new`,
`places-windows-empty`. The place pane beside the list is the Place page's (`docs/design/place.md`).

**Functions:** see every site and top-level place with what it holds; open one; add a place or a site. Reached from
the top bar of Search. Not drawn: the place map (R21, later), a container's code (register).

## Decisions

| # | Decision | Answer |
|---|---|---|
| 1 | The entry | "Places" in Search's top bar, beside Tags and Settings, in the order Places · Tags · Settings (stage 2 has no bottom bar). Accepted for v1 |
| 2 | The list | "Sites" first (Home, Allotment), then "Places" for the top-level places outside a site. A section with nothing in it is left out (build) |
| 3 | A row's count | through the whole tree under it: "14 items · 8 places"; a part at zero is left out ("3 items"); "Empty" when both are zero. Singular "1 item", "1 place" |
| 4 | Adding | one "New place" button (outlined, as Search's New item). Its sheet (phone) or panel (Windows): Name, a check box "A separate site (another house, a garden, an allotment)" and "Add place". Under the field: "A top-level place. Move it into another from its page."; with the box ticked, "A separate site: it is not inside any other." (2026-12-25, build) An empty name keeps "Add place" from acting (build, as Search's New tag). Once added, the new place opens: its page on the phone, its pane on Windows. Closed with a name typed, it asks first (`look.md`, "Leaving with something typed") |
| 5 | No places yet | "No places yet" / "Add a room, a cupboard or your home to start." with New place under it |
| 6 | Windows | the list on the left as Search's results; the place opens in the pane beside it (`size-pane`), as the Item pane beside Search. With nothing open the pane says "Pick a place to see what it holds." The arrows bring the open place's row into view (2026-12-28) |
| 7 | Finding a place | a field "Find a place", where Search has its own (phone: at the bottom; Windows: at the top). While text is typed, the list shows the matching places, each with its path: every word is somewhere in the path, case and accents ignored, and at least one in the place's own name, as in the pickers (`docs/design/place.md` decision 7). A tap opens the place; clearing the field, or back, brings the whole list back |

## Elements

| Test tag | Purpose | Phone token | Windows token |
|---|---|---|---|
| `nav-places` | nav/places, in Search's top bar | text button, height `size-target`, type `action` | same |
| `places-title`, `places-back` | the title "Places"; nav/back | type `title`; `size-target` square | same (back to Search) |
| `place-new` | place/new | outlined button, height `size-target`, plus icon | same, in the top bar's right end |
| `places-find` | find a place (decision 7) | the move picker's field, in the dock at the foot beside New place, which goes under it where it would be narrower than Search's | the same field, over the list; tooltip Ctrl+F, the arrows and Enter act from it as in Search's |
| `sites-heading`, `places-heading` | the two sections; neither shows while something is typed in the field | type `meta-strong`, `colour-sub` (Tags' group heading) | same |
| `place-row-<name>` | place/open | row height `size-target`, house icon (site) or pin icon (place), name type `name` (a place found: its path), count type `meta`, chevron | same; the open row is marked as Search's open result |
| `sheet-title`, `new-place-field`, `new-place-label` | the new place's sheet, its Name | Search's sheet; the field as `search-field` | Search's panel (`pop-title`), `size-panel` |
| `new-place-site` | place/site | check row, height `size-target`, check `size-check` | same |
| `new-place-where` | what the new place is | type `meta`, `colour-sub` | same |
| `new-place-add` | place/add-new, the primary | Search's primary (fill `colour-accent`) | same |
| `empty-title`, `empty-body` | no places yet; nothing found, the title alone ("Nothing matches “…”", as Search's) | type `title` / `body` | same, in the list area |
| `place-pane-empty` | the pane with nothing open | — | type `meta`, `colour-sub`, at the top left (as built) |

## Strings

| Key | English | Italian |
|---|---|---|
| `placesTitle`, `navPlaces` | Places | Posti |
| `sitesHeading` | Sites | Luoghi indipendenti |
| `placesHeading` | Places | Altri posti (with no sites above it: Posti) |
| `placeCount` | %d items · %d places (1: "1 item", "1 place"; a zero part left out) | %d oggetti · %d posti (1: "1 oggetto", "1 posto") |
| `placeEmpty` | Empty | Vuoto |
| `newPlace` | New place | Nuovo posto |
| `newPlaceName` | Name | Nome |
| `newPlaceSite` | A separate site (another house, a garden, an allotment) | Un luogo indipendente (un’altra casa, un giardino, un orto) |
| `newPlaceWhere` | A top-level place. Move it into another from its page. (a site: "A separate site: it is not inside any other.") | Un posto di primo livello. Dalla sua pagina puoi spostarlo dentro un altro. (a site: "Un luogo indipendente: non sta dentro nessun altro.") |
| `addPlace` | Add place | Aggiungi posto |
| `noPlacesTitle` | No places yet | Ancora nessun posto |
| `noPlacesBody` | Add a room, a cupboard or your home to start. | Per iniziare aggiungi una stanza, un armadio o la tua casa. |
| `findPlace` | Find a place | Cerca un posto |
| `pickPlace` (Windows) | Pick a place to see what it holds. | Scegli un posto per vedere cosa contiene. |

## Checks

```
Round A pages with the approved stage 2 set, light and dark:
contrast fails 0, phone targets under 40 dp 0, size outliers 5 (all from stage 2, none new)
```

Layout: phone at 320 and 412 dp, normal and twice the text size; Windows at 1280 and 1920: nothing cut, overlapping or
covered. Against SPEC: R09 (a place tree with sites), R29, R30 ("Not placed" stays Search's filter) pass as drawn.

## In later stages

- A container's code that opens its place: stage 3b, with the labels (R88, R100; design register, Prepper).
- The place map, on Windows too: stage 6 (R21, R100).
