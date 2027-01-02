# Chatelaine spec

Scope: Chatelaine, a home inventory for one user on an Android phone and a Windows PC, which keeps stored things in view.

History: `SPEC-history.md`, one line per change. It is never a source of current rules.

Kinds: O owner rule · D decided · I inherited · A assumed · Q open.

## Rule index

| ID | Name | Section |
|---|---|---|
| O-R01 | Users and devices | 1. Purpose and jobs |
| D-R02 | Goals | 1. Purpose and jobs |
| D-R03 | Anti-goals | 1. Purpose and jobs |
| D-R04 | Jobs and how often | 1. Purpose and jobs |
| D-R05 | Project from a tag | 2. Acceptance scenarios |
| D-R06 | Photo with suggestions | 2. Acceptance scenarios |
| D-R07 | Bulk clear | 2. Acceptance scenarios |
| D-R08 | Box split into items | 2. Acceptance scenarios |
| D-R09 | Before buying | 2. Acceptance scenarios |
| D-R10 | Visual place map and filtered search | 2. Acceptance scenarios |
| D-R11 | Seasonal swap | 2. Acceptance scenarios |
| D-R156 | Find by name | 2. Acceptance scenarios |
| D-R157 | Reminded without searching | 2. Acceptance scenarios |
| D-R114 | Cheapest pack under a tag | 2. Acceptance scenarios |
| D-R115 | Cheaper than the saved price | 2. Acceptance scenarios |
| D-R12 | Name, package, licence and repository | 3. Platforms and build |
| O-R13 | Framework and targets | 3. Platforms and build |
| D-R14 | Shared code | 3. Platforms and build |
| D-R15 | Offline first | 3. Platforms and build |
| Q-R108 | Household network | 3. Platforms and build |
| D-R16 | No Google services | 3. Platforms and build |
| D-R17 | F-Droid build | 3. Platforms and build |
| D-R18 | Languages | 3. Platforms and build |
| D-R19 | Phone download size | 3. Platforms and build |
| I-R20 | Owner's PC | 3. Platforms and build |
| O-R21 | Desk companion | 3. Platforms and build |
| D-R155 | Installed apps | 3. Platforms and build |
| O-R22 | Publishing rules | 3. Platforms and build |
| D-R23 | Borrowing code | 3. Platforms and build |
| D-R24 | Sources to borrow from | 3. Platforms and build |
| D-R25 | Item | 4. Items, places and tags |
| O-R26 | Quantity and counts | 4. Items, places and tags |
| D-R27 | Consumables and low stock | 4. Items, places and tags |
| D-R28 | Identical things | 4. Items, places and tags |
| D-R29 | Order of an item's facts | 4. Items, places and tags |
| D-R30 | Item states | 4. Items, places and tags |
| D-R31 | Photo outdated flag | 4. Items, places and tags |
| D-R32 | Place tree | 4. Items, places and tags |
| D-R111 | Items and places | 4. Items, places and tags |
| D-R33 | Place details | 4. Items, places and tags |
| D-R34 | Tags | 4. Items, places and tags |
| D-R35 | Tag tree | 4. Items, places and tags |
| D-R36 | Kept together | 4. Items, places and tags |
| D-R37 | Tag kinds | 4. Items, places and tags |
| D-R38 | Default tag kinds | 4. Items, places and tags |
| D-R39 | Suggested tags | 4. Items, places and tags |
| O-R40 | Editing suggestions | 4. Items, places and tags |
| D-R41 | Photos | 4. Items, places and tags |
| D-R42 | Proposals from a photo | 4. Items, places and tags |
| D-R43 | Custom fields | 4. Items, places and tags |
| D-R44 | Field types | 4. Items, places and tags |
| D-R45 | Field presets | 4. Items, places and tags |
| D-R46 | Where a field attaches | 4. Items, places and tags |
| D-R47 | User-editable lists | 4. Items, places and tags |
| D-R152 | Deleting items, places and tags | 4. Items, places and tags |
| D-R48 | Local database | 5. Storage, sync and backup |
| D-R49 | Database library | 5. Storage, sync and backup |
| D-R50 | A database that fails to open | 5. Storage, sync and backup |
| O-R51 | Folder sync | 5. Storage, sync and backup |
| D-R52 | Record ids and history | 5. Storage, sync and backup |
| D-R53 | No shared database file | 5. Storage, sync and backup |
| D-R54 | Conflicting edits | 5. Storage, sync and backup |
| D-R55 | Sync groups | 5. Storage, sync and backup |
| D-R56 | Photos in the sync folder | 5. Storage, sync and backup |
| D-R57 | Any folder-sync tool | 5. Storage, sync and backup |
| D-R58 | Sync code from the earlier app | 5. Storage, sync and backup |
| D-R59 | Sync lessons from the earlier app | 5. Storage, sync and backup |
| D-R60 | Backup and export | 5. Storage, sync and backup |
| D-R61 | Restoring a backup | 5. Storage, sync and backup |
| D-R158 | Error log | 5. Storage, sync and backup |
| O-R62 | Image recognition | 6. Models and recognition |
| D-R63 | Model roles | 6. Models and recognition |
| D-R64 | Models on device | 6. Models and recognition |
| D-R67 | Optional language model | 6. Models and recognition |
| D-R68 | Open-vocabulary recogniser | 6. Models and recognition |
| D-R69 | Recognition as a hint | 6. Models and recognition |
| D-R70 | Model cooperation | 6. Models and recognition |
| D-R71 | Personal learning | 6. Models and recognition |
| D-R72 | Model licences | 6. Models and recognition |
| O-R73 | Recognition instructions | 6. Models and recognition |
| D-R74 | Repeated lines | 6. Models and recognition |
| D-R75 | Segmentation stage | 6. Models and recognition |
| Q-R76 | Smaller recogniser model | 6. Models and recognition |
| D-R78 | AI-service key | 6. Models and recognition |
| O-R79 | Correction-first logging form | 7. Logging and search |
| O-R80 | Lump, then refine | 7. Logging and search |
| D-R81 | What search matches | 7. Logging and search |
| D-R82 | Search across languages | 7. Logging and search |
| D-R83 | Visual place map | 8. Place map, homepage and clear-box surfaces |
| Q-R84 | Homepage layout | 8. Place map, homepage and clear-box surfaces |
| D-R85 | Tag card | 8. Place map, homepage and clear-box surfaces |
| O-R86 | No push by default | 8. Place map, homepage and clear-box surfaces |
| D-R87 | Clear-box surfaces | 8. Place map, homepage and clear-box surfaces |
| D-R88 | Labels | 8. Place map, homepage and clear-box surfaces |
| D-R89 | Windows widget | 8. Place map, homepage and clear-box surfaces |
| O-R90 | Purpose map | 9. Purpose map and look |
| D-R91 | Scoring axes | 9. Purpose map and look |
| D-R92 | Homepage shortcuts in scoring | 9. Purpose map and look |
| O-R93 | Screens before building | 9. Purpose map and look |
| O-R94 | Look and feel | 9. Purpose map and look |
| D-R95 | Reach and density | 9. Purpose map and look |
| D-R96 | Consistent elements | 9. Purpose map and look |
| D-R154 | Accessibility | 9. Purpose map and look |
| O-R97 | Modules | 10. Modules and the shopping list |
| D-R151 | Module tags | 10. Modules and the shopping list |
| D-R112 | Shopping module | 10. Modules and the shopping list |
| D-R113 | Export per receipt | 10. Modules and the shopping list |
| D-R122 | Savings categories | 10. Modules and the shopping list |
| D-R123 | Receipt file | 10. Modules and the shopping list |
| D-R124 | What makes a receipt | 10. Modules and the shopping list |
| D-R125 | Item category | 10. Modules and the shopping list |
| D-R126 | No category, no shopping list | 10. Modules and the shopping list |
| D-R128 | Savings export prompt | 10. Modules and the shopping list |
| D-R127 | Store lists | 10. Modules and the shopping list |
| D-R129 | Carried by a store | 10. Modules and the shopping list |
| D-R130 | One product on several store lists | 10. Modules and the shopping list |
| D-R131 | Pinned store lists | 10. Modules and the shopping list |
| D-R132 | Quick comparison from a list entry | 10. Modules and the shopping list |
| D-R134 | Products and packs | 10. Modules and the shopping list |
| D-R144 | Price per unit | 10. Modules and the shopping list |
| D-R145 | Products sold by weight | 10. Modules and the shopping list |
| D-R146 | Bag at the tick | 10. Modules and the shopping list |
| D-R135 | Discounts when ticking | 10. Modules and the shopping list |
| D-R136 | Discount on a whole receipt | 10. Modules and the shopping list |
| D-R137 | Shopping list and store lists | 10. Modules and the shopping list |
| D-R138 | Unticking | 10. Modules and the shopping list |
| D-R139 | Receipt delivery | 10. Modules and the shopping list |
| D-R140 | Receipts across devices | 10. Modules and the shopping list |
| D-R141 | Stores | 10. Modules and the shopping list |
| D-R142 | Turning Shopping off | 10. Modules and the shopping list |
| D-R117 | Wishes | 10. Modules and the shopping list |
| D-R143 | Finished consumables | 10. Modules and the shopping list |
| D-R147 | Pantry counting unit | 10. Modules and the shopping list |
| D-R148 | Estimated run-out | 10. Modules and the shopping list |
| D-R149 | Run-out notification per item | 10. Modules and the shopping list |
| D-R150 | Run-out notification lead time | 10. Modules and the shopping list |
| D-R118 | Shopping records in sync and backup | 10. Modules and the shopping list |
| D-R119 | Price-comparison library | 10. Modules and the shopping list |
| O-R116 | Price paid in the savings export | 10. Modules and the shopping list |
| D-R121 | Showing the difference | 10. Modules and the shopping list |
| D-R109 | Expiry dates | 10. Modules and the shopping list |
| D-R153 | Expiration timeline | 10. Modules and the shopping list |
| D-R110 | Usage rate | 10. Modules and the shopping list |
| O-R98 | Savings app and the shopping list | 10. Modules and the shopping list |
| D-R99 | Reminders | 10. Modules and the shopping list |
| D-R100 | Stage plan | 11. Stages |
| D-R101 | Order of stages 3b to 7 | 11. Stages |
| O-R102 | Stage 0 spikes | 11. Stages |
| O-R65 | Recognition pass bar | 12. Test plan |
| O-R66 | Scoring crowded answers | 12. Test plan |
| O-R103 | Insurance records | Out of scope |
| O-R104 | App lock | Out of scope |
| O-R105 | Lending | Out of scope |
| O-R106 | Inventory import | Out of scope |
| D-R107 | Low stock outside Pantry | Out of scope |
| O-R120 | Shopping notifications | Out of scope |
| D-R133 | Aisles in store lists | Out of scope |

## Glossary

| Term | Meaning |
|---|---|
| Clear-box effect | What a clear plastic box does for its contents: every glance is a reminder, with no effort. |
| Landscape effect | Things always in view become part of the landscape and stop being noticed; the widget's rotating contents and the object of the day (R87) work against it. |
| Earlier app | The owner's earlier app (unpublished): the owner's own Kotlin Multiplatform code, whose folder sync is the starting point for Chatelaine's sync. |
| Item | A thing the user owns, as recorded in the app. An item is never a place: a box is an item only when nothing is stored in it, such as an empty gift box (R111). |
| Place | A storage location in the place tree, also called a container: a drawer, a storage box, a shelf, a room, a house. A place is never an item (R111). |
| Site | A separate property at the top of a place tree, such as a house, a garden or an allotment. |
| Tag | A label that says what kind of thing something is. Items, wishes and places carry tags. |
| Parent tag | A tag that other tags sit inside; those are its sub-tags. A top-level tag has no parent. |
| Kept together | A mark on a tag: its things share a home place. |
| Field | A value that differs from item to item, such as size M or expires March 2027. A custom field is one the user defines. |
| Module | A preset set of custom fields on its tags or records of its own (the Shopping module's price book), plus a few views of its own and its own purpose-map entries. |
| Replica | A module a user builds with the same tools as the built-in modules. |
| Inventory module | The app's foundation: always on and cannot be turned off; the other modules build on it. |
| Pantry module | The module for consumables of every kind, from face creams to metal screws, not only food. |
| Pantry item | An item carrying the tag "consumable" or one of its sub-tags (R151). |
| Wardrobe module | The module for everything worn: clothes, shoes, bags and accessories. |
| Wardrobe item | An item carrying the tag "wearable" or one of its sub-tags (R151). |
| Shopping module | The module for what to buy, where and at what price: the shopping list, store lists, the wish list, the price book and the price comparison. |
| Store list | A shopping list for one store, made from the products that store carries; it produces that store's receipts (R127). |
| Product | An item or a wish, as something to buy; its packs, its price per kg or l when it is sold by weight or volume, or its price each when it is sold singly, are in the price book (R134). |
| Pack | One unit of a product with a given size, as sold, whatever amount it holds: a 500 g bag of cookies, a 6 × 330 ml multipack; a purchase of a product sold by weight is one pack of the amount bought (R145). |
| Price book | Shop prices as the shop states them, by pack, per kg or l, or each, by store and date, with the promotions marked at a tick (R134, R135). |
| Price per unit | A price divided by the amount it buys, per kg, l or piece; it ranks a comparison (R144). |
| Wish | An entry on the wish list or the shopping list for something not in Inventory, including a finished Pantry consumable (R143); it becomes an item only when ticked as bought (R117). |
| Wish list | The Shopping module's list of wishes kept for later; a wish moves from it to the shopping list when it is to be bought (R117). |
| Savings export | The Shopping setting, off by default, that sends each receipt to the savings app and shows the category field (R113, R125). |
| Receipt | The items bought at one store in one payment (R124); while the savings export is on, one row in it. |
| Category | A label on an item or wish, shown while the savings export is on, that the savings app matches to one of its own categories (R125). |
| Settled area | An area whose things are where they belong, photographed as a whole. |
| Place photo | A photo that belongs to a place. |
| Suggestion | Information a model proposes, such as a name, a count or a tag. |
| Proposal | An item a recogniser proposes from a photo. |
| Line | One entry in a recogniser's answer, in the form "N x name" or "about N x name". |
| Right, close, wrong | The owner's marks for an answer line in a blind review, given without knowing which recogniser wrote it. |
| Tightened instructions | The instructions sent with each photo that ask for the most specific label name, counts one by one ("about N" when things overlap), and nothing that cannot be seen. |
| Object of the day | A stored thing shown on the homepage each day, picked as R87 says. |
| Purpose map | The companion document `docs/purpose-map.md`, generated from `docs/purpose-map.json`. |
| Function | One thing a person does or reads in an app: a row of the purpose map, from a reference app or from this spec. |
| Facet | A label for what a function is about; a function has one or more, the first being its main facet. A purpose is a set of facets. |
| Home | The one screen where a thing lives; a shortcut to it on the homepage is not a repeat (R92). |
| Reference app | Another app scored beside Chatelaine's plans, as a baseline to improve upon or as a control, expected to score lower (R91). |
| Stage | One step of the stage plan. |
| Done-when | The check that ends a stage. |
| v1 | The app as stages 0 to 10 build it (R100). A screen "approved for v1" changes before the refinement pass of stage 10b only where the owner agrees to the change. |
| Trash | Where a deleted item waits for 30 days, hidden everywhere else and restorable whole, before it is deleted for good (R152). |

## 1. Purpose and jobs

A clear plastic box keeps its contents in view with no effort: every glance is a reminder of what's inside. A cardboard box, even labelled, needs a deliberate action: reading, opening and a mental link from label to object. That costs effort at the very moment a task starts and puts load on working memory. The out-of-sight, out-of-mind effect and the "landscape" effect can influence people's daily life.

Chatelaine is a home inventory app that turns all types of storage into a clear box. It records what is stored and where, and it gives the user the chance to find something without searching through the house. Optionally, it offers to show an item picked at random each day, and photos of places, to help the user remember something exists and where to find it without looking it up. The app can also be used as an aid for the first big tidy: it can log items before they're in their proper place, group them by purpose, gather different groups by similarity and suggest order of storage, then keep photographs linked to items and their containers once they are where they belong.

The name: a chatelaine was the mistress of a château, in charge of the household's internal affairs, holding the keys to the estate's valuables on her belt. In fashion history the name became associated with this last characteristic, becoming the noun for a clasp worn at the waist with suspended chains, holding items like keys, scissors, watches, and thimbles, serving as a functional and status-symbol accessory for women in the 18th and 19th centuries.

### O-R01 · Users and devices

**Rule:** Chatelaine has one user, with two devices: an Android phone and a Windows PC. Several users or shared households are not in v1.

**Why:** v1 needs no identities or permissions. The folder sync (R51) could later carry a household's devices, since each device writes its own changes and the merge works field by field (R55).

**Acceptance:** none: a scope boundary.

**Not:** One user for good: the sync does not rule out a household later.

**Since:** 2026-11-22 · owner · agreed rewording

### D-R02 · Goals

**Rule:** The app pursues the goals below.

**Values:**

| Goal | Detail |
|---|---|
| Help remind of the existence and placement of stored items without the user's active search | through passive surfaces (R86, R87) |
| Logging costs at most a word, a dictated phrase or a photo | everything else can come later |
| Finding a thing takes one search or one walk through the place map | — |
| The first big tidy is supported end to end | log, group, gather, place, photograph |
| The user can shape the app to their own logic | tags, fields, place structure, what the homepage shows |

**Acceptance:** none: a statement of aims; the scenarios R05 to R11, R156 and R157 carry the checks, and the first big tidy is checked by the owner doing it.

**Since:** 2026-12-27 · owner · approved default

### D-R03 · Anti-goals

**Rule:** Each outcome below is a failure, even if the app technically works.

**Values:**

| Anti-goal |
|---|
| Streaks, guilt or nagging wording, or reminders the user did not ask for |
| A busy, everything-at-once interface |
| A stock Material look |
| Any model guess that cannot be corrected, or that overrides a user correction |
| Data loss from sync, backup or a corrupted database |

**Evidence:** Stage 2 gate, 2026-12-05: every English and Italian string read; "yet" appears only in factual empty states, with no counts of days, no exclamation marks and no reminders (`docs/evidence/stage2-walk.md`). Stage 3 gate, 2026-12-19: every string read again, none found (`docs/evidence/stage3-walk.md`); those added or changed since, 2027-01-02: none. No Material component in any module's Kotlin, Gradle or version catalogue file: `tools/material_check.py`, in CI beside the publish check, 2026-12-30.

**Acceptance:** Reading every screen's text and every notification finds no streak, guilt or nagging wording. A fresh install sends no reminder the user did not turn on. A later model run never overwrites a correction. Stage 1's round-trip tests pass. No source file uses a Material component, and CI checks it. On each stage's walk the owner says of every new or changed screen whether it feels busy; a yes keeps the stage open until the screen is changed.

**Since:** 2026-12-27 · owner · approved default

### D-R04 · Jobs and how often

**Rule:** The app serves the jobs below, as often as each row says. The frequencies are the owner's first estimate.

**Values:**

| Job | Scenario | How often |
|---|---|---|
| Find where a thing is | R156, R10 | several times a week |
| Log new things by photo | R06, R07, R08 | daily during the first big tidy, otherwise about monthly |
| Check before buying | R09 | weekly |
| Gather things for a project | R05 | monthly |
| Seasonal swap | R11 | twice a year |
| Shop from the list, comparing prices | R114, R115 | every time the user shops |
| The first big tidy | — | once, over some weeks |

**Acceptance:** none: the frequencies guide the stage order (R101); there is nothing in the app to check.

**Since:** 2026-12-27 · owner · approved default

## 2. Acceptance scenarios

The app is working when all the scenarios below succeed. The stage plan (R100) names the stage that unlocks each.

### D-R05 · Project from a tag

**Rule:** Search the tag "sewing" and get the items with that tag; select the ones needed for a new project and add the tag "red skirt" to them in one action. Later, find them quickly by "red skirt".

**Evidence:** Stage 2 gate, 2026-12-06: passed on the owner's phone (four items tagged "sewing" at once, two given "red skirt" in one action, both searches as expected) and on the Windows PC, where a bulk removal reached the phone by sync (`docs/evidence/stage2-walk.md`); `SearchPhoneTest` and `SearchWindowsTest` run the same steps. A tag put on several items has Undo, which takes it off exactly those that did not have it: `ItemTagTest.taggingSaysWhichItemsGotTheTag`, `SelectionModelTest.undoAdditionTakesTheTagOffExactlyThoseItems` and `undoAdditionLeavesWhatChangedMeanwhile`, `SearchWindowsTest.undoBarAfterAddingATagAndItsUndo`, `SearchPhoneTest.addingATagShowsTheUndoBar`, 2026-12-30.

**Acceptance:** The steps succeed end to end, as stage 2's gate requires (R100).

**Since:** 2026-12-06 · owner · own words

### D-R06 · Photo with suggestions

**Rule:** Photograph three headphones. The app recognises headphones and the count of three, and suggests tags such as "technology", "music", "phone", "PC". The user deletes "PC" and keeps the rest, which are saved with the item.

**Acceptance:** The steps succeed end to end, as stage 4's gate requires (R100).

**Since:** 2026-11-22 · owner · own words

### D-R07 · Bulk clear

**Rule:** Photograph a full drawer of mixed objects; the app recognises some or all and suggests tags. The user clears all suggested tags in one action and adds their own, "junk", "to be sorted". The container can be called "junk drawer", not the items contained.

**Acceptance:** The steps succeed end to end, as stage 4's gate requires (R100).

**Since:** 2026-11-22 · owner · own words

### D-R08 · Box split into items

**Rule:** Photograph a box of many items, some overlapping or partly hidden; the app recognises some and gets others wrong. The user corrects the wrong ones and saves each kind of thing as its own item, with its count, inside the box, which is a place (R111), not an item. Each can then be repositioned and rephotographed later.

**Acceptance:** The steps succeed end to end, as stage 4's gate requires (R100).

**Since:** 2026-11-22 · owner · agreed rewording

### D-R09 · Before buying

**Rule:** Open the bathroom cabinet under the sink in the app and see which cleaning supplies were logged there, so the scale remover is not bought twice. It is an Inventory scenario: it relies only on what was logged, never on a new photo.

**Evidence:** `PlaceTest.beforeBuyingListsTheCabinet`, and the same steps on the screens in `PlacePhoneTest` and `PlacesWindowsTest`, 2026-12-19; the cabinet found by typing in Places: `PlacesModelTest.whatIsTypedFindsPlacesByTheirPath`, and `aPlaceIsFoundByItsPath` in `PlacePhoneTest` and `PlacesWindowsTest`, 2026-12-30. Not checked yet: the walks of stage 3's gate (`docs/evidence/stage3-walk.md`).

**Acceptance:** The steps succeed end to end, as stage 3's gate requires (R100).

**Not:** A Pantry scenario: keeping consumables current by photo would mean photographing them more than weekly, which is not the low-effort setup the app aims for.

**Since:** 2026-11-22 · owner · agreed rewording

### D-R10 · Visual place map and filtered search

**Rule:** Build a small visual map from drawer partitions up through dresser, shelf, closet, cabinet, room, floor and house, with several houses. Select a house or floor and search "shoes" to filter results by place. If there is no result there, a short list follows with the same search's results from other places.

**Acceptance:** The steps succeed end to end, as stage 6's gate requires (R100).

**Since:** 2026-11-22 · owner · own words

### D-R11 · Seasonal swap

**Rule:** Having grouped the winter clothes with the app, swap the closet at the change of season, then group and organise the summer clothes being put away in the same way.

**Evidence:** The move part, in tests: `SearchTest` and `SearchModelTest` (`seasonalSwapMovesTheWinterClothes`), and the bulk move on the screens in `SearchPhoneTest` and `SearchWindowsTest`. Not checked yet: the walks of stage 3's gate (`docs/evidence/stage3-walk.md`), and the rest of the scenario (stage 5).

**Acceptance:** The move part succeeds at stage 3 and the whole scenario at stage 5, as those stages' gates require (R100).

**Since:** 2026-11-22 · owner · own words

### D-R156 · Find by name

**Rule:** Type "scale" in Search and read on the result's row that the scale remover is in "Bathroom › Cabinet under the sink", without opening it.

**Evidence:** The same steps on the screens: `SearchPhoneTest.findByName`, `SearchWindowsTest.findByName`, 2026-12-30. Not done yet: the walks (`docs/evidence/stage3-walk.md`).

**Acceptance:** The steps succeed end to end, as stage 3's gate requires (R100).

**Since:** 2026-12-27 · owner · approved default

### D-R157 · Reminded without searching

**Rule:** In a normal week, the widget, the photos or a label bring to mind a stored thing the user was not looking for, and show where it is, without a search.

**Acceptance:** At the end of the week that stage 3b's gate asks for (R100), the owner names at least one such thing.

**Since:** 2026-12-27 · owner · approved default

### D-R114 · Cheapest pack under a tag

**Rule:** Select the tag "cookies", which three packs carry: brand S 1 kg at 2,99 €, brand S 500 g at 1,99 € and brand Q 600 g at 1,59 €. The list compares them per 1 kg and ranks them cheapest first: Q 600 g at 2,65 €/kg, S 1 kg at 2,99 €/kg, S 500 g at 3,98 €/kg.

**Acceptance:** The three packs appear in that order with those prices per kg, as stage 10's gate requires (R100).

**Since:** 2026-11-23 · owner · agreed rewording

### D-R115 · Cheaper than the saved price

**Rule:** Cookies Q 600 g are on the list with a saved price of 1,59 € at Supermarket A, and on the shelf there they cost 1,29 €. The user ticks them as bought and types 1,29 € over the pre-filled 1,59 €. The price book records 1,29 € at Supermarket A on that date as the current price, and the receipt's savings export counts 1,29 €, the price paid.

**Acceptance:** After the purchase the cookies rank by 1,29 € (2,15 €/kg), 1,59 € stays in the price history, and the receipt's savings export counts 1,29 €, as stage 10's gate requires (R100).

**Since:** 2026-11-23 · owner · agreed rewording

## 3. Platforms and build

### D-R12 · Name, package, licence and repository

**Rule:** The app's name, package, licence and repository are those below.

**Values:**

| Subject | Value |
|---|---|
| Name | Chatelaine |
| Package | `com.hazia.chatelaine` |
| Licence | GPL-3.0 |
| Repository | `github.com/haziaferi/Chatelaine`, public |

**Acceptance:** none: a naming and licensing choice.

**Since:** 2026-11-22 · owner · own words

### O-R13 · Framework and targets

**Rule:** The app is built with Kotlin Multiplatform and Compose Multiplatform. It targets Android, with minSdk 33 (Android 13), and Windows desktop on the JVM.

**Why:** The owner's phone runs a version above Android 13, and the older test phone, on Android 11, is no longer a target (R65), so supporting older versions would add code and tests that help nobody. Whether the app would run on Android 11 was never tried.

**Evidence:** Not checked: the Android version of the Snapdragon 695 phone (R65).

**Acceptance:** A Compose Multiplatform window runs on Android and on Windows, as stage 0 holds (R100, R102).

**Not:** minSdk 30 (Android 11), the first choice: no phone the app is made for needs it.

**Since:** 2026-12-27 · owner · approved default

### D-R14 · Shared code

**Rule:** Code is shared by default: data, view state, theme, components and navigation are common code. Platform code is written only for the camera, file access, database drivers and their errors, reading and shrinking pictures, widgets, speech, model runtimes, printing, the two apps' entry points and background work, small pieces where the platforms differ (system back, tooltips, the colour of the phone's clock and battery, whether an item opens beside the list, which device this is), and screen layouts: each screen has a phone layout and a Windows layout, each designed and approved on its own (R93). A screen whose two approved layouts differ only in width may be one shared layout, as the trash is.

**Why:** The phone is held in one hand and the PC is a desk companion with a keyboard and a large window (R21); one shared layout would serve one of them badly.

**Evidence:** Stage 2 gate, 2026-12-05: `ui`'s platform code is each screen's phone and Windows layout plus three one-line pieces of glue (tooltip, system back, whether an item opens in a pane); `data`'s is database drivers and file access; the app modules hold entry points, the backup worker and data folders (`docs/evidence/stage2-walk.md`).

**Acceptance:** Platform source sets (for example `androidMain` and `desktopMain`, but not `jvmCommon`, which both platforms share) hold code only for the kinds the Rule names. Everything else, view state, theme and components included, is in common code.

**Not:** One layout shared by phone and PC for every screen: the first plan, dropped by the owner on 2026-11-26. Two approved layouts that differ only in width are the one exception.

**Since:** 2026-12-27 · owner · approved default

### D-R15 · Offline first

**Rule:** The app works offline first: every job works with no network. The network serves only the optional uses below. There are no cloud accounts and no server.

**Values:**

| Network use | Status |
|---|---|
| Model downloads | opt-in |
| AI-service key | optional, off by default (R78) |
| Household network | optional, being worked out (R108) |

**Acceptance:** Until the first optional use above ships, the phone app asks Android for no internet permission, and CI checks its release manifest on every build. From then on, with the optional network uses off, a network capture over a full run of the scenarios built by then, on the phone and on Windows, shows no request at all.

**Not:** Fully offline, with model downloads as the only network use: the owner widened it to the optional uses above.

**Since:** 2026-12-27 · owner · approved default

### Q-R108 · Household network

**Rule:** What does the optional household network do (R15), and how does it fit one user in v1 (R01)?

**Default:** Later than v1, an optional household-structured sync, building on R51's change files. The owner is working out the rest.

**Why:** R15 lists it among the optional network uses; R01 keeps one user in v1 but leaves a household's devices open for later. R52's device record (id and kind) gains the person a device belongs to, so history can say "Your phone" or another person's phone by their name; a device's own name is needed only when one person has two of a kind (owner, 2026-12-12).

**Since:** 2026-12-12 · owner · own words (the device record); agreed rewording 2026-11-22

### D-R16 · No Google services

**Rule:** The core uses no Google Play services, and the app's data stays off Google's servers as far as the platform allows: Android's backup to the Google account is off, and the APK carries no dependency list sealed with Google's key. A device-to-device transfer, which goes from phone to phone, keeps working. The one exception is a photo the user has recognised by a Google AI service with their own key (R78).

**Evidence:** CI runs `:androidApp:noGoogleServices` on every build (debug and release classpaths); `BackupRulesTest`
checks the manifest, the cloud-backup rules and `dependenciesInfo`.

**Acceptance:** On every build, the core module's resolved dependencies hold no `com.google.android.gms` or `com.google.firebase` artifact, and the Android manifest sets `allowBackup="false"` with cloud-backup rules that exclude every domain, and the Android build turns `dependenciesInfo` off.

**Since:** 2026-12-27 · owner · approved default

### D-R17 · F-Droid build

**Rule:** An F-Droid-compatible build is optional. The stage plan lists it for stage 11 (R100).

**Acceptance:** none: optional; stage 11 gives it its own decision first.

**Since:** 2026-11-22 · owner · own words

### D-R18 · Languages

**Rule:** The interface is in Italian and English from the start; dictation, in both languages, arrives in stage 8 (R100). The user can switch the app's language independently of the phone's, and the app tells the system which one it uses: on the phone through Android's own language setting for the app, where it can be changed too, and on Windows for the folder window it opens. The windows for picking a photo or a backup are Windows' own and stay in Windows' language.

**Evidence:** The switch: `AppLanguageTest`, `SearchPhoneTest.languageSwitchesWithoutRestart`, `SearchWindowsTest.languageSwitchesWithoutRestart`, `ItemWindowsTest.languageSwitchesTheItemPageAtOnce`, and the phone's walk of 2026-12-06 (`docs/evidence/stage2-walk.md`). What the system is told: `LanguagePhoneTest` (Android's setting, both ways), `DesktopFilesTest` (the folder window, and the messages before the data opens), `SearchWindowsTest.theFieldsMenuIsInTheAppsLanguage` (the menu of a right click). Not checked yet: Android's setting on a phone and which voice TalkBack uses, and the Italian of stage 3's screens (`docs/evidence/stage3-walk.md`).

**Acceptance:** Switching the language in Settings changes every open screen at once, whatever the phone's language, and a change made in Android's own language setting for the app does the same. Each stage's walk goes through its new and changed screens once in Italian, with nothing cut off and no English left. A dictated list of ten things becomes ten items, in Italian and in English, as stage 8's gate requires (R100).

**Since:** 2026-12-27 · owner · approved default

### D-R19 · Phone download size

**Rule:** The phone app's download has no size limit. The small recogniser, once one meets R65's phone rows, and the text-similarity model ship with the app; the speech model is downloaded on first use of dictation, and a larger recogniser only when the user asks for it (R64). The text reader (R63) ships with the app too.

**Evidence:** Stage 0's best offline recogniser pair came to 138 MB compressed on its own (`docs/evidence/stage0-recognition.md`).

**Acceptance:** none: there is no limit to check.

**Not:** A limit of about 150 MB, measured compressed: dropped by the owner.

**Since:** 2026-12-27 · owner · approved default

### I-R20 · Owner's PC

**Rule:** The owner's PC has the parts below.

**Values:**

| Part | Value |
|---|---|
| Processor | a 6-core desktop processor |
| Memory | 16 GB |
| Graphics | a 4 GB graphics card |

**Since:** 2026-11-22 · owner · agreed rewording

### O-R21 · Desk companion

**Rule:** The Windows PC is a desk companion: it does everything except taking photos, dictation and ticking items as bought (R140). It adds photos from files (R41) and shows the photos synced from the phone, runs recognition on photos, and handles bulk editing, the place map, label printing and backup.

**Why:** The PC has no camera at hand, no reason to dictate, and stays at home while the shopping is done; bulk editing, the map and printing are easier with a keyboard and a big screen.

**Acceptance:** The Windows build has no camera capture, no dictation entry and no tick on a shopping list or a store list, and adds a photo from a file to an item or a place. Recognition on photos, bulk editing, the place map, label printing and backup all work there.

**Since:** 2026-12-27 · owner · approved default

### D-R155 · Installed apps

**Rule:** For the release (stage 10b), both apps are installed like any other app: on Windows from an installer, with an entry in the Start menu, and on the phone from a signed release build. A new version installs over the old one and keeps its data. Every phone release is signed with the same key, kept outside the repository with a second copy in a safe place, and every release has a higher version number than the one before.

**Why:** Android updates an app only with a build signed by the same key. A debug build is signed with one PC's own key, so the first signed release needs an uninstall, which deletes the app's data on the phone; a backup, restored in the new build (R61), brings it back. On 2026-12-27 the app held only test data, so the owner left the packaging for the release.

**Acceptance:** The installer puts Chatelaine in the Windows Start menu, and it opens from there with its own copy of Java and no developer command. On both devices, a build with a higher version number installs over the first, and every item, photo and setting is still there. A backup of the phone's test build, restored in the signed one, brings back every item and photo. CI builds the phone's release app without the key.

**Not:** Packaging both apps before the owner's real data goes in: the owner chose the release instead. A paid signing certificate for Windows: the installer is for the owner's own PC, so the warning Windows may show at each install is accepted.

**Since:** 2026-12-27 · owner · agreed rewording

### O-R22 · Publishing rules

**Rule:** The repository holds no personal data, including the kinds below. The publish check (`tools/publish_check.py`) runs before each commit and push, and in CI.

**Why:** The repository is public.

**Values:**

| Never in the repository | Instead |
|---|---|
| health remarks that read as about the owner | general wording |
| the owner's other projects by name | "the owner's earlier app", "the owner's other apps" |
| device models | the chip or class only |
| private folder names | "a private folder outside the repository" |
| the owner's own belongings as examples | neutral examples |

**Evidence:** Without the word list the check fails outside GitHub Actions; a step of `.github/workflows/publish-check.yml` runs it that way. The hooks and the list are in place on the PC that commits, checked 2026-12-28; `README.md` says how to set up another.

**Acceptance:** On every PC that commits, the check's hooks are installed and the private word list is in place; without the list the check fails there instead of passing. It reports no finding before each commit and push, and in CI, which has no list and checks patterns only. A read of the new text finds none of the kinds above.

**Since:** 2026-12-27 · owner · approved default

### D-R23 · Borrowing code

**Rule:** Chatelaine is a new codebase, not a copy of an existing app. Other projects' code is read for its ideas and rewritten in Chatelaine's own code, not copied or translated line by line. Only code from the owner's earlier app (R24) is taken in as it is, and each such file is listed in `THIRD_PARTY.md`.

**Why:** The licence stays GPL-3.0 with every option the owner holds over it, and the reference apps' code is mostly Android-only, so it would be rewritten for Chatelaine's shared code anyway.

**Evidence:** Every listed file exists: `tools/third_party_check.py`, in CI beside the publish check, 2026-12-26. Not built: the check for another project's licence notice. Not checked: that the list is complete; it was written from the pull requests' descriptions on 2026-12-05 (`THIRD_PARTY.md`).

**Acceptance:** A script, run in CI beside the publish check, finds that every file `THIRD_PARTY.md` lists exists and that no source file holds another project's copyright or licence notice, except Gradle's own start scripts (`gradlew`, `gradlew.bat`). Code taken from the earlier app gets its row in the same pull request, and the owner confirms before release that the list is complete.

**Not:** Forking one reference app as the base: its structure and look would fight the purpose map (R90) and the look (R94).

**Since:** 2026-12-27 · owner · approved default

### D-R24 · Sources to borrow from

**Rule:** The projects below are read and borrowed from for the use each row gives, rewritten as R23 says; the Copy column marks the one source whose code is taken in as it is. Spot It (marked spots on a photo), Nestmer (visual map of rooms) and Store & Forget (photo-first entry) are design references, not open source.

**Values:**

| Project | Licence | Language | Copy | Use |
|---|---|---|---|---|
| `rh-id/a-personal-stuff` | GPL-3.0 | Java | no | feature ideas (reminders) |
| `stovocor/whohasmystuff` | GPL-3.0 | Kotlin | no | lending (R105) |
| `escapedcanadian/prepper` (GitLab) | GPL-3.0-only | Kotlin | no | moving a box with its contents, breadcrumb path, type-ahead picker, expiry badge, zip backup and restore, photo resize and rotation (`docs/reference-apps.md`) |
| `PamCatten/hot-stuff` | Apache-2.0 | Kotlin | no | starter room names and categories as place names and tags; archived |
| `asmw/flindex` | MIT | Dart | no | NFC and QR container flows, rewritten (R23) |
| `anderslum/boxorg` (Codeberg) | MIT | TypeScript | no | photo-first box interface; frames drawn around several things in one photo; session-first tag suggestions; results under place headings; as a reference |
| `ItsAhadun/maCat` | GPL-3.0-only | Kotlin | no | correction-first name field; shoot first, name afterwards; crop kept as a rectangle over the photo; trash before deletion |
| `alunoadsnoite/onde-guardei` | MIT | Dart | no | search over the place path; "I moved it" with a move history; a logging draft that survives the app being closed; as a reference |
| `ZornsLemma/my-price-log` | MIT | Kotlin | no | price book: when a price was confirmed, stale bands, a verdict only with enough stores, store loyalty discounts |
| `sysadminsmedia/homebox` | AGPL-3.0 | Go | no | data model and QR labels, as a reference |
| `lcukerd/StuffList` | none | Java | no | look only |
| The owner's earlier app (unpublished) | the owner's own, no licence file; code taken into Chatelaine is relicensed GPL-3.0 by the owner and recorded in `THIRD_PARTY.md` | Kotlin (KMP) | yes | sync engine and folder layer, version catalog, `:core`/`:data` split, typed units, app lock |

**Acceptance:** none: a list of sources; R23 says how their code is taken in.

**Since:** 2026-12-05 · owner · agreed rewording

## 4. Items, places and tags

### D-R25 · Item

**Rule:** An item carries the fields below and exists as soon as it has a name.

**Values:**

| Field | Note |
|---|---|
| name | an item exists as soon as it has one |
| tags | R34 |
| notes | — |
| quantity | optional (R26) |
| custom fields | R43 |
| photos | optional (R41) |
| place | optional (R32) |
| state | R30 |

**Acceptance:** An item saved with only a name is stored and found by search. Each field in its Values can be set and survives export and import.

**Since:** 2026-11-22 · owner · own words

### O-R26 · Quantity and counts

**Rule:** An item can carry an optional quantity, exact or approximate ("about 5"). A suggested count is taken as the recogniser gives it: exact when it counted the things one by one, approximate when they overlap or are partly hidden. Every count can be edited.

**Why:** Exact counts matter mainly where items link to shopping; elsewhere an estimate keeps logging quick. A count made one by one has no "about" to remove (R80).

**Acceptance:** A line the recogniser gives with a plain number is suggested with that number, and a line it gives as "about N" is suggested as "about N"; both can be edited.

**Not:** An "Accuracy" setting that asks for exact counts: the recognition instructions already ask for things to be counted one by one (R73), so a switch could only stop the user at each line.

**Since:** 2026-12-27 · owner · approved default

### D-R27 · Consumables and low stock

**Rule:** Consumables of every kind live in the Pantry module (R97), with minimum stock, low-stock notifications (R99) and usage rate (R110). The details are explored further with the Pantry module.

**Acceptance:** none: the Pantry module's own scenarios carry the checks (R97).

**Since:** 2026-11-22 · owner · agreed rewording

### D-R28 · Identical things

**Rule:** A set of identical things can be one item with a quantity ("headphones ×3"), and it can be split into separate items later, each with the same name, place, notes, tags and custom fields with their values; its photos stay with the first.

**Evidence:** The split and its Undo: `ItemTagTest.splitThreeHeadphonesIntoThree`, `undoSplitDeletesTheCopiesAndRestoresTheCount`; the fields: `FieldsTest.everyItemOfASplitKeepsTheFieldsAndTheirValues`, `aSplitCopiesWhatTheItemKeepsStored`; what is typed right before: `ItemModelTest.aSplitSavesWhatIsTypedFirst`, `ItemPhoneTest.whatIsTypedBeforeASplitIsOnEveryItem`, `ItemWindowsTest.splitTakesTheCountJustTyped`; on two devices: `FolderSyncTest.aSplitsFieldsReachTheOtherDeviceAndGoWithItsUndo`, 2026-12-30. Not checked yet: R06 at stage 4.

**Acceptance:** "Headphones ×3" is one item with a count of 3; splitting it makes three items of 1 with the same name, place, notes and tags, and Undo makes it one item of 3 again. At stage 4, R06 passes with the three headphones saved as one item with a count of three. Each item of a split keeps the custom fields and their values.

**Since:** 2026-12-27 · owner · approved default

### D-R29 · Order of an item's facts

**Rule:** An item's tags, place and photo are independent facts that can come in any order, including the paths below.

**Values:**

| Path | What happens |
|---|---|
| Name only | logged by name, with no place or photo yet: unplaced (R30) |
| Photo first | photographed first, then named; it comes with stage 4's logging from a photo (R79) |
| Settled area | placed in a settled area that was photographed as a whole (R41) |

**Evidence:** Name only: `ItemTagTest.itemExistsWithNameOnlyAndIsUnplaced`, `QuickAddModelTest.addByNameOnlyIsUnplaced`. Settled area: `RegionTest.makeAndMarkSavesTheItemHereWithItsMark`, and on the screens `RegionsPhoneTest.makeAndMarkIt` and `RegionsWindowsTest.makeAndMarkIt`, 2026-12-15; the new item picked by itself, and made and marked with the keyboard: `RegionsModelTest.theNewItemIsPickedByItselfWhileNothingMatches`, `aPickMadeByHandIsKept`, `RegionsPhoneTest.doneMakesAndMarksTheNewItem`, `RegionsWindowsTest.enterDoesWhatTheButtonSays`, 2026-12-30. A place given later, from the recent ones or made in the picker: `PlaceTest.recentPlacesAreThisDevicesNewestFirst`, `ItemSecondPassTest.recentPlacesAreTheItemsOwnThenTheDevices` and `aNewPlaceFromThePicker`, `ItemPhoneTest.recentAndNewPlacesInThePicker`, `ItemWindowsTest.recentPlacesHeadThePicker` and `theFirstPlaceIsMadeInThePicker`, for several items `recentAndNewPlacesInTheBulkMove` in `SearchPhoneTest` and `SearchWindowsTest`, 2026-12-30. Not built: photo first; the camera opens only from an item or place already saved. Not checked yet: the walks of stage 3's gate (`docs/evidence/stage3-walk.md`).

**Acceptance:** Each of the three paths (name only; photo first, then name; placed in a settled area) ends in a saved item: name only from stage 2, a settled area from stage 3, photo first from stage 4 (R100).

**Since:** 2026-12-27 · owner · approved default

### D-R30 · Item states

**Rule:** An item is in one of the states below.

**Values:**

| State | Meaning |
|---|---|
| unplaced | no place yet |
| placed | has a place |
| in use / away | taken out of its place and not yet put back |
| lent | lent to someone; comes with lending (R105) |

**Evidence:** `PlaceTest.unplacedAndAwayItemsCountAsAwayFromHome`, `ItemWindowsTest.placeTakeOutAndPutBack`, and "Taken out" kept by an undone move (`SelectionModelTest.undoOfAMovePutsBackTakenOut`), 2026-12-19. Not checked yet: the walks of stage 3's gate (`docs/evidence/stage3-walk.md`); lent (stage 11).

**Acceptance:** An item can go unplaced, then placed, then in use / away, then placed again, and its state shows on its screen.

**Since:** 2026-11-22 · owner · own words

### D-R31 · Photo outdated flag

**Rule:** A "photo outdated" flag, separate from an item's state, marks a photo that does not show its item or its place's contents as they are. Only the user raises it: after a saved change that can make a photo wrong, the app asks whether the photo still shows it, and an answer that it is outdated raises the flag. For an item's photo that change is a new count or a split; for a place's photo it is an item or a place added to it, or moved into or out of it, on any screen. No other change asks: not taking an item out for a while (R30), not deleting a place, not bringing an item back from the trash, and not a count whose page is left before the question shows. The app asks at most once per photo in a visit to a page, which on Windows lasts until another screen opens, whatever the pane shows meanwhile, and never about a photo added in that visit, a photo already marked outdated, or the photo an item was just marked on (R41). A new photo clears it, and so does the user's “Still right” on the flag's line, without a new photo.

**Why:** A later edit may only be catching the record up with what the photo already shows ("ask the user after saved changes, they might just be adjusting what's in the photo in a later edit").

**Evidence:** The question after a new count or a split, once in a visit, and what does not ask: `ItemSecondPassTest.photoQuestionAfterANewCount`, `stepsAskOnceTheyStop`, `aSplitAsksAndItsUndoTakesTheQuestionBack`, `thePhotoQuestionIsAskedOnceInAVisit`, `otherChangesDoNotAskAboutThePhoto`, `aPhotoAddedInTheVisitIsNotAskedAbout`, `ItemModelTest.noPhotoQuestionWhileThePhotoIsOutdated`; after something is added to a place: `PlaceModelTest.thePhotoQuestionAfterAddingSomething`, and from a sheet that stays open for the next one, once it is closed and not for what was taken back: `thePhotoQuestionWaitsForTheSheet`, `PlacePhoneTest.itemHereStaysOpenForTheNextOne`, 2026-12-30; after a move, about the places left and entered: `ItemSecondPassTest.aMoveAsksAboutThePlacesPhotos`, `PlaceModelTest.movingAPlaceAsksAboutThePlacesItLeftAndEntered`, `SelectionModelTest.thePhotoQuestionAfterABulkMove`, and by a mark `PhotoAskSessionTest.aMarkAsksAboutThePlaceTheItemLeft`, once between Search and its Windows pane (`searchAndItsPaneAskOnceBetweenThem`, `anItemReopenedInThePaneIsInTheSameVisit`, `anItemLeftInThePaneIsInTheNewVisit`), as in Places and its pane (`aPlaceReopenedInPlacesIsInTheSameVisit`), and not about a place's photo added meanwhile (`aPhotoTakenWhileUndoShowsIsNotAskedAbout`, `ItemSecondPassTest.aPlacesPhotoAddedInTheVisitIsNotAskedAbout`); “Still right” on the flag's line: `PhotoWindowsTest.stillRightClearsTheFlag`; a new photo clears the flag: `PhotoTest.newPhotoClearsOutdatedFlag`; an answer syncs: `FolderSyncTest.photoOutdatedAnswerSyncs`. Tried in the Windows app itself, 2026-12-28. The three changes that do not ask, and what a visit is on Windows, were put to the owner with the pull request that built the question, and merged as built (2026-12-28). Not checked yet: the walks of stage 3's gate (`docs/evidence/stage3-walk.md`).

**Acceptance:** On an item with a photo, changing its count asks once; changing its name, notes, tags, fields or place does not. Adding an item to a place with a photo, or moving one into or out of it, from the item's page or in bulk from Search, asks about that place's photo. A second change in the same visit, a photo added in that visit and a photo already marked outdated bring no question. Answering that it is outdated raises the flag; a new photo, or “Still right” on the flag's line, clears it.

**Since:** 2026-12-28 · owner · approved default

### D-R32 · Place tree

**Rule:** Places nest freely in a tree of any depth, such as house › floor › bedroom › chest of drawers › drawer › partition, and the user can skip or add levels. Several sites are allowed.

**Evidence:** Any depth, and no place inside itself or what it holds: `PlaceTest.placesNestToAnyDepth`, `placeCannotMoveIntoItsDescendant`, `placeCannotMoveIntoItsOwnTree`; sites: `PlaceTest.sitesStayTopLevel`, `sitesAndTopLevelAreApart`; a top-level place made a site and back at any time, what it holds staying: `PlaceTest.aTopLevelPlaceIsMadeASiteAndBack`, `FolderSyncTest.aPlaceMadeASiteReachesTheOtherDevice`, `PlaceModelTest.theBoxMakesASiteAndBack`, and `aSiteIsMadeATopLevelPlaceAndBack` in `PlacePhoneTest` and `PlaceWindowsTest`, 2026-12-30; a site moved into a place on the other device meanwhile stays a site: `FolderSyncTest.aSiteTheOtherDeviceMovedStaysAtTheTop`, 2027-01-01; a new place made in the move picker: `PlaceModelTest.aNewPlaceInThePickerIsMadeOnceAndPicked`, `aNewPlaceFromThePickerIsPicked` in `PlacePhoneTest` and `PlaceWindowsTest`, 2026-12-30; a new place opens once added, on both platforms: `PlacePhoneTest.listNewPlaceAndItsPage`, `PlacesWindowsTest.newPlaceOpensInThePane`, 2026-12-30. Not built: the map (stage 6). Not checked yet: the walks of stage 3's gate (`docs/evidence/stage3-walk.md`).

**Acceptance:** The tree house › floor › bedroom › chest of drawers › drawer › partition can be made, a drawer can sit directly in a room, two sites can exist, and a place cannot be moved inside itself or inside a place it holds. At stage 6, R10 passes with its map running from drawer partitions up to several houses.

**Since:** 2026-12-27 · owner · approved default

### D-R111 · Items and places

**Rule:** Items and places are different things. A place, also called a container, holds items and other places and is never an item; an item is never a place. An item inside a place is saved as its type of item and its quantity, noted as being in that place.

**Values:**

| Thing | Is | Why |
|---|---|---|
| A drawer | a place | it stores things |
| A storage box | a place | it stores things |
| An empty, unused gift box | an item | nothing is stored in it |
| A shelf in a shelving unit, in a garage, in a house | places, one inside the next | shelf < shelving unit < garage < house |

**Acceptance:** No screen lets an item hold another item or a place, an item is never offered as a place to move things to, and an item saved inside a box is listed under that box, which is a place.

**Since:** 2026-12-27 · owner · approved default

### D-R33 · Place details

**Rule:** A place can carry tags, notes, custom fields (R44), a photo and a position in the visual map (R83). A place is called what it is (house, bedroom, dresser, chest of drawers, drawer, shelving unit, shelf, box); places differ only in size, which sets how they are drawn, and in whether they are a site (R32).

**Acceptance:** A place takes tags, notes, a photo and a map position, and its size sets how it is drawn on the map.

**Since:** 2026-12-27 · owner · approved default

### D-R34 · Tags

**Rule:** Tags are the one organising concept. Items, wishes (R117) and places can carry any number of tags, and a tag can sit inside a parent tag ("red skirt" inside "sewing").

**Acceptance:** An item and a place can each carry two tags, and "red skirt" can sit inside "sewing". R05 passes.

**Since:** 2026-12-27 · owner · approved default

### D-R35 · Tag tree

**Rule:** A tag has at most one parent tag, so tags form a tree; otherwise tags are flat.

**Acceptance:** A second parent cannot be given to a tag, and no tag can sit inside its own sub-tag.

**Since:** 2026-11-22 · owner · agreed rewording

### D-R36 · Kept together

**Rule:** A tag can be marked kept together. It can then have a home place, and the app can say which of its items are away from that home.

**Acceptance:** R11 passes fully, with the home and away views that stage 5 holds, as stage 5's gate requires (R100).

**Since:** 2026-11-22 · owner · own words

### D-R37 · Tag kinds

**Rule:** A tag can carry a kind for display: function, project, season, place-like or other. Tag kinds are user-editable (R47).

**Acceptance:** Each of the five kinds can be set on a tag and shows on it as an icon or a group heading. The user can rename, add and remove kinds.

**Since:** 2026-11-22 · owner · own words

### D-R38 · Default tag kinds

**Rule:** A new install starts with the tag kinds R37 lists: function, project, season, place-like and other.

**Acceptance:** A fresh install offers exactly these five tag kinds.

**Since:** 2026-11-22 · owner · agreed rewording

### D-R39 · Suggested tags

**Rule:** Tags a model suggests are stored as suggestions until the user accepts them. Once accepted, they look the same as tags the user made. In stage 4 they are rough: the tags the user already gave to items of the same name, and a few general ones from a built-in list of common things, in Italian and English. Stage 5 adds those of similar items (R71).

**Acceptance:** R06 passes: the suggested tags the user keeps are saved with the item, and the deleted one is not.

**Since:** 2026-12-27 · owner · approved default

### O-R40 · Editing suggestions

**Rule:** Item, place and tag information that a model suggests is always fully editable, one at a time or in bulk.

**Why:** The user's corrections come first: R03 rules out a later model run overwriting a correction.

**Acceptance:** R07 and R08 pass: suggested tags are cleared in one action, and wrong items are corrected one at a time.

**Since:** 2026-11-22 · owner · own words

### D-R41 · Photos

**Rule:** A photo belongs to an item or to a place; one whose proposals are still open may belong to neither yet (R42). The wish of a finished consumable keeps its item's photos (R143). A place photo of a settled area can have regions that point to the items they show, like the marked spots of Spot It. On the phone a photo is taken with the app's own camera, one camera for items and places, or added from the gallery, on Windows it is added from a file (R21), and every photo, whatever its source, is stored as below; a place's photo is optional.

**Why:** Photos travel through the sync folder (R56), so smaller files sync sooner, and a location in a photo of a home is its address.

**Values:**

| Photo file | Is |
|---|---|
| format | JPEG, quality 85 |
| size | at most 2048 px on the longest side; a smaller photo is not enlarged |
| rotation | applied to the pixels, so the file is stored upright |
| metadata | none: no EXIF block, so no location |
| regions | on a place's photo only, for v1 |

**Evidence:** The file as stored, from a camera shot, the gallery and a Windows file: `JpegShrinkTest`, `DesktopJpegShrinkTest`, `PhotoIntakeTest`, `CameraModelTest`. One camera for items and places, opened at once with the gallery beside its shutter, and refused still with the gallery: `CameraPhoneTest.addPhotoOpensTheCamera`, `newPhotoOfAnItemOpensTheCamera`, `aPlacesPhotoOpensTheCamera`; the question about the marks before it: `RegionsPhoneTest.replacingAMarkedPhotoAsksFirst`, 2026-12-30. Marks: `PhotoTest.regionOpensItsItem`, `RegionsPhoneTest`, `RegionsWindowsTest`, 2026-12-15; the item picked marked with Enter, and a frame without handles: `RegionsWindowsTest.enterMarksTheItemPicked`, `aFrameHasNoHandles`, 2026-12-30. Several photos on Windows, with the arrows beside the title or the keys: `PhotoWindowsTest.theArrowsTurnThePhotos`, `anArrowAtItsEndHandsOverTheFocus`, `onePhotoHasNoArrows`, 2026-12-30. Not checked yet: the real camera, and the rest of the walks of stage 3's gate (`docs/evidence/stage3-walk.md`).

**Acceptance:** A photo taken with the camera, one added from the phone's gallery and one added from a file on Windows each save on an item or on a place, as an upright JPEG at most 2048 px on its longest side with no EXIF block. A region marked on a place photo opens the item it points to.

**Since:** 2026-12-27 · owner · approved default

### D-R42 · Proposals from a photo

**Rule:** Recognition can propose items from a photo (R06 to R08). Each proposal is accepted, corrected or discarded, and a photo can be split into several separate items (R08). Open proposals are kept with their photo and sync like any other record (R51). One that is accepted, corrected or discarded on one device is settled on both; accepted on both before a sync, it makes one item. Only a photo taken or chosen to log things from is read, never one that is just kept, such as a settled area; it is read once, unless the user asks again.

**Acceptance:** From one photo, one proposal is accepted, one is corrected and one is discarded, and only the first two become items. R06, R07 and R08 pass, as stage 4's gate requires (R100). A drawer photographed on the phone and read on the PC shows its proposals on the phone after a sync, and one discarded on either device does not come back on the other. A photo added to a place only to keep it gets no proposals.

**Since:** 2026-12-27 · owner · approved default

### D-R43 · Custom fields

**Rule:** Users define their own custom fields. Full or near-full customisation is a main focus of the app.

**Acceptance:** none: a direction; how far customisation reaches is workshopped per screen.

**Since:** 2026-11-22 · owner · own words

### D-R44 · Field types

**Rule:** Fields can go on items, places and wishes (R117), with the types below, sized for every module (R97). A wish's fields carry over to the item it becomes, except the dates R143 clears.

**Values:**

| Type | Holds |
|---|---|
| text | free text |
| number | a number with an optional unit, picked from g, kg, ml, l, pieces, packs, cm and months; a unit typed by the user comes after v1 |
| date | a full date, or a month and year only, as labels print it (R109) |
| choice list | one pick or several, set per field; each option keeps its id (R52) when renamed, so its matches hold (R122) |
| checkbox | on or off |
| link to an item or place | one or several, set per field; each shows by name and opens when tapped |
| web link | an address that opens in the browser when tapped |

**Evidence:** The Fields screen (`docs/design/fields.md`, from Settings) makes a field of each type on a tag, from an item's page and from a place's page, with its choices, unit and date form, and renames a choice in place: `FieldsTest`, `FieldsModelTest`, `FieldsWindowsTest`, `FieldsPhoneTest`, 2026-12-14. A field of each type, filled in on an item and on a place, comes back the same from a backup: `StageGateTest.everyFieldTypeSurvivesExportAndImport`, 2026-12-19. The month and year on an item's and a place's page, and a web link that opens: `FieldTextTest`, `PlaceWindowsTest.aWebLinkOpensInTheBrowser`, 2026-12-25. A link field filled in, opened and taken off on an item's and a place's page: `LinksTest`, `LinksWindowsTest`, `ItemPhoneTest.linkAnItem`, 2026-12-27. A number, a date and a web link emptied on an item's and a place's page: `FieldsTest.aValueIsEmptied`, `ItemModelTest.aValueIsEmptied`, `PlaceModelTest.aValueIsEmptied`, `ItemPhoneTest.aFieldIsEmptiedAndTakenOff`, 2026-12-29. A year typed with two digits after a day and a month: `FieldTextTest.aYearOfTwoDigitsAfterADayAndAMonth`, 2026-12-30. Not built: a unit typed by the user. Not checked yet: wishes (stage 10).

**Acceptance:** A field of each type can be created on an item, a place and a wish, filled in, and survives export and import. A date saved as a month and year shows as a month and year. A renamed choice keeps its id. Ticking a wish as bought keeps its fields on the new item. A value of any type can be cleared. A web link opens in the browser, on the phone and on Windows. A date and a number show as the app's language writes them (31/03/2027 and 1,5 in Italian) and can be typed the same way.

**Since:** 2026-12-27 · owner · approved default

### D-R45 · Field presets

**Rule:** Each module comes with the preset fields below, attached as each row says (R46). Presets can be renamed and hidden and their choices edited, except that the choices of the counting unit and of laundry can only be renamed, since R110, R147 and R148 read them; a preset that a view of its module needs, such as expiry date for "expiring soon", cannot be deleted while that module is on. The new-field picker also offers brand, model and purchase date as ready-made fields, none of them on until the user adds them.

**Why:** Pantry covers consumables of every kind, soap and face cream as well as food, and Wardrobe covers everything worn, shoes and bags as well as clothes, so their fields attach to the tags "consumable" and "wearable" (R151). Only some fruit and vegetables need a bag at the till, so the user adds the bag mark where it applies.

**Values:**

| Module | Field | Type | Attaches to |
|---|---|---|---|
| Inventory | expiry date | date | single items |
| Inventory | opened on | date | single items |
| Inventory | months after opening | number in months | single items |
| Wardrobe | size | text | the tag "wearable" |
| Wardrobe | colour | choice list, several picks | the tag "wearable" |
| Wardrobe | material | choice list, several picks | the tag "wearable" |
| Wardrobe | season | choice list, several picks: spring, summer, autumn, winter | the tag "wearable" |
| Wardrobe | occasion | choice list, several picks | the tag "wearable" |
| Wardrobe | last worn | date | the tag "wearable" |
| Wardrobe | laundry | choice list, one pick: clean, worn, in the wash | the tag "wearable" |
| Pantry | counting unit | choice list, one pick: grams, millilitres, pieces, packs (R147) | the tag "consumable" |
| Pantry | minimum stock | number in the counting unit | the tag "consumable" |
| Shopping | category | choice list, one pick, from the user's category list; shown only while the savings export is on (R125) | every item and wish while Shopping is on |
| Shopping | may need a bag | checkbox (R146) | single items and wishes, added when one is created, edited or bulk-edited |

**Evidence:** Inventory's three presets are listed under "Inventory" on the Fields screen, renamed and hidden there, and offer no delete: `FieldsModelTest`, `FieldsWindowsTest`, `FieldsPhoneTest`, 2026-12-14. The ready-made brand, model and purchase date, offered and not on anything until picked: `ItemSecondPassTest.aReadyMadeFieldIsMadeWhenPicked`, `PlaceWindowsTest.aReadyMadeFieldGoesOnAPlace`, 2026-12-25. The other modules' presets come with their modules.

**Acceptance:** With each module on, its presets appear on the items carrying the tag in their row or one of its sub-tags, on every item and wish, or can be added to single items and wishes, as the row says. The bag mark can be added to several wishes in one bulk edit and appears only on those. A renamed counting unit choice still counts stock as before, and the counting unit and laundry offer no choice to add or remove. A preset that a view of its module needs offers no delete while the module is on. The new-field picker offers brand, model and purchase date, and none is on an item until the user adds it.

**Not:** Pantry's fields on a "food" tag: soap, cleaning products and other consumables that are not food run out too. Wardrobe's fields on a "clothes" tag: shoes, bags and accessories are worn too. The bag mark on every item and wish: no one takes a produce bag for soap. Serial number and warranty presets: insurance records are out of scope in v1 (R103).

**Since:** 2026-11-25 · owner · agreed rewording

### D-R46 · Where a field attaches

**Rule:** A field can be attached to a tag, so every item, place or wish carrying that tag or one of its sub-tags gets the field ("wearable" → size), or added to a single item, place or wish. A module preset can also go on every item and wish, but not on every place, while its module is on (R45). A field added to a single item, place or wish can be taken off it again; its value is kept out of sight and shows again if the field is added back.

**Evidence:** The Fields screen puts a field on tags and takes it off them, and "New field…" on an item's or a place's Add field makes one on that item or place only: `FieldsTest`, `FieldsModelTest`, `FieldsWindowsTest`, `FieldsPhoneTest`, 2026-12-14. A field added to one item or place comes off with the button beside its name and back with Undo: `FieldsTest.aFieldAddedAloneComesOffWithItsValueKept`, `LinksWindowsTest.aFieldIsTakenOff`, `ItemPhoneTest.aFieldIsEmptiedAndTakenOff`, 2026-12-29. The field just added has the cursor, and Enter in Add tag puts the tag of that name on, or a new one: `ItemWindowsTest.theFieldJustAddedHasTheCursor`, `ItemPhoneTest.theFieldJustAddedHasTheCursor`, `ItemWindowsTest.enterInAddTagPutsItOn`, `TagEnteredTest`, 2026-12-30.

**Acceptance:** A field attached to a tag appears on every item and place that carries the tag or one of its sub-tags, including those tagged later. A field added to one item or place appears only there. A preset for every item and wish appears on each while its module is on, and on none while it is off. A field taken off the one item or place it was added to no longer shows there, and Undo puts it back with its value.

**Since:** 2026-12-27 · owner · approved default

### D-R47 · User-editable lists

**Rule:** Tag kinds, homepage cards and the widget's content are user-editable.

**Acceptance:** The user can add, rename and remove tag kinds, homepage cards and widget content, and the change shows at once.

**Since:** 2026-11-22 · owner · agreed rewording

### D-R152 · Deleting items, places and tags

**Rule:** Items, places and tags can be deleted, every delete except an item's or a wish's asks first, and what a deletion leaves behind goes as the table below says; deleting a place or a tag never deletes an item. An item or a wish (R117) goes to the trash at once, and the line that says so offers Undo; a place, a site or a tag is deleted for good. If it holds or is used by anything (a place or a site: an item or a place inside it, a photo, notes, a tag or a field value; a tag: an item, a place, a field or a sub-tag), its question asks the user to type the word for delete (DELETE, or ELIMINA in Italian; capitals and spaces around it not checked) before the delete can be confirmed; an empty or unused one gets the plain question.

**Why:** Putting back what a place or a tag held means finding and selecting every item again, so the question is made hard to confirm by accident instead of adding a trash for them (owner, 2026-12-12). An item's delete needs no question, since the trash brings it back whole.

**Values:**

| Deleted | What happens to what it held |
|---|---|
| an item | it goes to the trash for 30 days: hidden from search, lists and surfaces, and restorable whole (photos, tags, place, list entries). Emptying the trash in that time, which asks first, deletes it for good at once. After 30 days it can no longer be restored and is deleted for good by itself (with a sync folder 7 days later, so that a restore made in time on the other device arrives first). Its photos go with it, and so do its shopping-list and store-list entries; its prices and its lines on receipts, open or past, stay |
| a wish (R117) | as an item: to the trash for 30 days, then deleted for good with its list entries; restored, it goes to the wish list |
| a place | the items and places inside move to its parent place; inside a site, to the site |
| a top-level place that is not a site | the items directly inside become unplaced (R30); its places move to the top level |
| a site | the items directly inside become unplaced (R30); its places stay, with no site above them |
| a tag | its sub-tags move to its parent tag, or become top-level; its items lose only that tag |
| a module's tag (R151) | the delete warns that its items leave the module; their preset values are hidden, not deleted, as when the module is turned off |

**Evidence:** The item delete moves an item to the trash at once, what was typed on its page saved first, and the line that says so has Undo, on every screen that shows it: `ItemModelTest.deleteActsAtOnce`, `ItemWindowsTest.deleteActsAtOnceWithUndo`, `ItemPhoneTest.deleteActsAtOnceWithUndo` and `undoOnThePageADeletedItemWasOpenedFrom`, `QuickAddWindowsTest.ctrlZTakesBackTheDeleteQuickAddShows`, 2026-12-29 (a wish's comes with wishes). The trash screen (`docs/design/trash.md`, reached from Settings) lists it with its days left, restores it whole (to its place, where that place's items went, or unplaced) and empties the trash after asking: `TrashTest`, `TrashModelTest`, `TrashWindowsTest`, 2026-12-14. Not checked yet: the 30-day purge on a phone over real days, and the photos and list entries going with it (stage 10's lists). Deleted for good means the permanent purge registry (R59). A place's and a tag's typed word: `PlacePhoneTest.theDeleteWaitsForTheWord`, `PlaceWindowsTest.theDeleteWaitsForTheWord`, `TagsModelTest.deleteWaitsForTheTypedWord`. An empty place or site, and a tag on nothing, asked about without the word, and with it once a sync has put something there: `PlaceTest.aPlaceIsEmptyOnlyWithNothingInIt`, `ItemTagTest.aTagIsOnNothingOnlyWithNothingThatUsesIt`, `PlaceModelTest.aStaleQuestionAsksAgain`, `TagsModelTest.aTagPutOnAnItemMeanwhileAsksForTheWord`, and on the screens `anEmptyPlaceIsDeletedWithoutTheWord` (`PlacePhoneTest`, `PlaceWindowsTest`) and `aTagOnNothingIsDeletedWithoutTheWord` (`TagsPhoneTest`, `TagsWindowsTest`), 2026-12-30. The trash is emptied of old items only after a sync has read the folder: `LocalAppDataTest.aRestoreInTheFolderIsReadBeforeTheTrashIsPurged`, 2026-12-19; and with a sync folder 7 days after their 30: `LocalAppDataTest.aRestoreOfDay29ReachesADeviceThatSyncsOnDay31` and `anItemNobodyRestoredIsGoneFromDay37`, 2026-12-30. Deleting a field says when only items in the trash have a value: `FieldsTest.aValueOfAnItemInTheTrashIsKnown`, `deleteSaysWhenOnlyTheTrashHoldsAValue` (`FieldsPhoneTest`, `FieldsWindowsTest`), 2026-12-30.

**Acceptance:** An item's or a wish's delete acts at once and offers Undo; every other delete asks before it acts, and that of a place, a site or a tag that holds or is used by anything cannot be confirmed until the word is typed; that of an empty or unused one asks for no word. Deleting a drawer moves its items and partitions into the chest of drawers that held it; deleting the tag "sewing" leaves "red skirt" under the parent of "sewing", or top-level, and its items keep their other tags; deleting an item moves it to the trash, from where it comes back whole for 30 days, and after that it is gone with its photos and list entries while its prices and receipts stay; a wish deleted from the wish list goes to the trash and comes back to the wish list; deleting a site leaves the items directly in it unplaced, and its places at the top level with what they hold; deleting "consumable" warns first, and its items' minimum stock is hidden, not deleted. With a sync folder, an item restored on one device on day 29 is still there on both when the other device first syncs on day 31; one that nobody restored shows nowhere after day 30, and goes with its photos and list entries from day 37.

**Since:** 2026-12-27 · owner · approved default

## 5. Storage, sync and backup

### D-R48 · Local database

**Rule:** Each device keeps a local database.

**Acceptance:** Each device opens its own database with the network off.

**Since:** 2026-11-22 · owner · own words

### D-R49 · Database library

**Rule:** The app's database uses Room KMP 2.8, on Android and on the Windows desktop JVM.

**Why:** The earlier app's sync code (R58) runs on Room KMP for both targets, so it is taken over with no change of library, and its driver that keeps a database that fails to open serves R50.

**Evidence:** The earlier app, checked 2026-11-24: Room 2.8.4 with KSP for its Android and desktop JVM targets, and a driver that keeps a corrupt database file instead of letting the framework delete it.

**Acceptance:** The shared data module builds with Room KMP for Android and for the desktop JVM, and stage 1's round-trip tests pass on both (R100).

**Not:** SQLDelight: the earlier app's database layer would have to be rewritten before its sync code could be reused.

**Since:** 2026-11-24 · owner · agreed rewording

### D-R50 · A database that fails to open

**Rule:** A database that fails to open is kept, never deleted automatically.

**Evidence:** Built: `StageGateTest.corruptedDatabaseIsKept`, `DatabaseRecoveryTest`, and on Android `KeepFileOnCorruptionDriverTest`, 2026-12-26.

**Acceptance:** In stage 1's round-trip tests, a corrupted database is kept, not deleted (R100).

**Since:** 2026-11-22 · owner · own words

### O-R51 · Folder sync

**Rule:** The phone and the PC share one inventory through two-way sync over a folder, kept in step by a file-sync tool such as Syncthing. Each device appends its changes as small files in the folder, and reads and merges the other device's. A sync that has failed for more than a day is said on Search too, in the same line as a failed backup (R60).

**Why:** There is no server (R15), the earlier app's proven sync engine is reused (R58), and a file-sync tool works on the home network without an account.

**Evidence:** Two devices in one folder: `StageGateTest.twoDeviceSyncWithConflicts`, `LocalAppDataTest.twoDevicesSyncThroughAFolder`; on the real phone and PC, 2026-11-26 (`docs/evidence/stage1-sync.md`).

**Acceptance:** Two-device sync with conflicts passes stage 1's round-trip tests (R100).

**Since:** 2026-12-27 · owner · approved default

### D-R52 · Record ids and history

**Rule:** Every record has a globally unique id and a modification history. The history holds the values a merge replaced (R54) and this device's own edits of the fields below.

**Values:**

| Own-edit history | Is |
|---|---|
| recorded | an item's name, notes, quantity, place, away and tags; field values on items and places |
| one entry | per saved change: retyping a field before it is saved makes one entry; a field's first fill keeps none, since a blank value (no notes, no count, no place, no tags) has nothing to restore |
| kept | the last 50 entries per field, with no time limit, for as long as the record exists (an item emptied from the trash takes its history with it, R152) and this device's database lasts: a backup does not carry history (R60) |
| synced | no: each device keeps its own; the sync carries the values themselves |
| where from | each entry names the device it came from by its kind ("This phone", "Windows PC"), read from a small synced record per device: its id and its kind, with room for the person it belongs to when households come (R108) |

**Evidence:** Built in stage 3: one entry per save, 50 per field, nothing for a first fill, gone with the item (`OwnHistoryTest`); not synced (`FolderSyncTest`); the device named beside each value (`ItemPhoneTest`, `ItemWindowsTest`). Not checked yet: on the two real devices (`docs/evidence/stage3-walk.md`).

**Acceptance:** Every record has a unique id. A saved change to a field the table names adds one entry to this device's own history, the last 50 per field are kept, and none reaches the other device; a value a merge replaced is in history (R54). Each entry says which device it came from: on the phone "This phone" or "Windows PC", on Windows "This PC" or "Phone".

**Since:** 2026-12-27 · owner · approved default

### D-R53 · No shared database file

**Rule:** No database file is ever shared directly through the folder.

**Why:** File sync corrupts live databases.

**Evidence:** `FolderSyncTest.noDatabaseFileIsEverInTheFolder`, 2026-12-26.

**Acceptance:** After any stage 1 sync test, the sync folder holds no database file.

**Since:** 2026-11-22 · owner · own words

### D-R54 · Conflicting edits

**Rule:** When both devices edited the same field, the later edit wins. The overwritten value stays in history. An item's, and those of its fields, can be restored from the Item page; in v1 no page offers those of a place, a tag or a field's definition. A change stamped more than a day ahead of this device's clock is not applied while that is so, and Settings says that changes are waiting.

**Evidence:** `StageGateTest.twoDeviceSyncWithConflicts`, `FolderSyncTest.sameFieldEditedOnBothLaterWinsLoserKept`; on the real phone and PC, 2026-11-26 (`docs/evidence/stage1-sync.md`).

**Acceptance:** In stage 1's two-device sync test with conflicts (R100), the later edit wins and the overwritten value can be restored from history. A change stamped two days ahead of this device's clock is not applied and Settings says so; once the clock is right, the next sync applies it.

**Since:** 2026-12-27 · owner · approved default

### D-R55 · Sync groups

**Rule:** Each user-visible field is its own sync group, and every user-visible group keeps the losing value, so that the history of R54 holds.

**Evidence:** Stage 1 sync run, 2026-11-26 (`docs/evidence/stage1-sync.md`): a change writes the whole row, about 640 bytes per changed item at six groups; 20 items with 5 conflicting renames on two devices came to 40 KB of logs.

**Acceptance:** When the two devices edit different fields of one item at the same time, both edits survive. The losing value of a same-field conflict is in history.

**Not:** One group per row, and discarding the losing value except in a few groups, as the earlier app does by default: the history of R54 would not hold.

**Since:** 2026-11-26 · owner · own words

### D-R56 · Photos in the sync folder

**Rule:** Photos travel as files in the same folder, named by a SHA-256 hash of their content, under `blobs/` (R58); each photo record points to its hash.

**Evidence:** `BlobSyncTest`, 2026-12-26. Not checked yet: a photo between the real phone and PC (`docs/evidence/stage3-walk.md`).

**Acceptance:** After a sync, each photo is in the folder as a file named by its content hash, and the other device shows it.

**Since:** 2026-11-22 · owner · agreed rewording

### D-R57 · Any folder-sync tool

**Rule:** Sync works with any folder-sync tool. The app does not talk to Syncthing itself; its only tool-specific code is the list of conflict-copy file-name patterns (R58).

**Evidence:** Stage 1 sync run, 2026-11-26 (`docs/evidence/stage1-sync.md`): two-device sync with conflicts passed with Syncthing on the PC and Syncthing-Fork on the phone. Not checked: the official Syncthing Android app was discontinued in late 2024, and Syncthing-Fork is the maintained one; a second folder-sync tool.

**Acceptance:** Stage 1's sync test passes with Syncthing (Syncthing-Fork on the phone), and the app has no code specific to one sync tool beyond the conflict-copy patterns. Before release, the test passes once with a second folder-sync tool.

**Since:** 2026-11-26 · owner · own words

### D-R58 · Sync code from the earlier app

**Rule:** The folder sync of the earlier app, the owner's own code, is the starting point. Its parts are taken over as the rows below say. The code is copied once and stays Chatelaine's own; a fix that matters to both apps is copied by hand.

**Values:**

| Part | Holds | Taken over |
|---|---|---|
| `:core` engine | random UUID ids, hybrid logical clock stamps, field groups, merge with a permanent purge registry | almost unchanged |
| Folder layer | 16 KiB per-device log segments, snapshots every 64, atomic writes, conflict copies merged, found by known file-name patterns (Syncthing's first), waiting rows for missing parents, outbox, photos stored by SHA-256 under `blobs/` | adapted: database and group sets passed in, sync tables moved into Chatelaine's schema, new row adapters for items, places, tags and photos |
| Line and database encryption | the sync folder's lines and the database, sealed with a passphrase key | not taken over in v1; a seam is kept so it can be added later |

**Evidence:** Review of the earlier app, 2026-10-28.

**Acceptance:** none: a choice of starting code; R51, R54 and R55 say what the result must do.

**Not:** A library shared with the earlier app: it would tie the releases of two apps together, with no difference the user can see.

**Since:** 2026-12-27 · owner · approved default

### D-R59 · Sync lessons from the earlier app

**Rule:** The sync follows the lessons below, adopted from the earlier app, except the recovered database's, which the owner changed on 2026-11-26.

**Values:**

| Subject | Lesson |
|---|---|
| Replayed versions | ignore a replayed version no newer than the base |
| Device-id file | keep it out of Android's device-to-device transfer, so that a new phone makes an id of its own; the cloud backup is off (R16) |
| Export | through an outbox, not a stamp cursor |
| Purge registry | permanent: purged rows are recorded for good, since time-limited tombstones let deleted rows come back. An older copy never brings a purged row back; only an edit made after the purge, on a device that did not know of it yet, does (R54), and without what was purged with it, such as its photos, tags and field values |
| Recovered database | takes a new device id and reads its old id's folder files as a peer's |

**Evidence:** Adopted after a review of the earlier app, 2026-10-28. Built, one test per lesson: `LessonsTest.replayedVersionNoNewerThanBaseIsIgnored` and `LessonsTest.purgedRowNeverComesBack`, `BackupRulesTest.deviceTransferLeavesOutTheDeviceIdAndLocalSettings`, `FolderSyncTest.exportReadsTheOutbox`, `LocalAppDataTest.recoveredDeviceGetsBackItsOldItems`, 2026-12-26.

**Acceptance:** One test per lesson: a replayed old version is ignored; the device-id file is excluded from Android's device-to-device transfer; export reads the outbox; an older copy of a purged row never brings it back, while an edit made after the purge does; a recovered database takes a new device id and gets its old items back from its old id's files.

**Not:** A recovered database keeping its device id and re-reading its own files, the earlier app's lesson: a log it starts again under the same id clashes with the old one when that arrives.

**Since:** 2026-12-27 · owner · approved default

### D-R60 · Backup and export

**Rule:** The app backs up automatically to a folder the user picks, and offers a manual export of JSON and photos, in the format below.

**Values:**

| Subject | Value |
|---|---|
| File | one zip per backup, `chatelaine-backup-YYYY-MM-DD-<tag>.zip`, `<tag>` this install's 6 lowercase base-36 characters, made once and kept through a database recovery; untagged `chatelaine-backup-YYYY-MM-DD.zip` from earlier builds still restore |
| Shared folder | devices may share one backup folder: each keeps only its own (and untagged) backups among its 7, never another device's; the backup folder is never the sync folder, nor inside it or holding it |
| Failed backup | said in Settings at once, and on Search too, in one line that opens Settings, once backups have failed for more than two days; tried again after 15, 30 and 60 minutes; Windows then retries at each hourly check, the phone at its next daily run |
| Contents | every record as JSON lines with its sync stamps (R61), the purge registry, and the photos named by their hash (R56); not the history, which stays in each device's own database (R52) |
| Automatic backup | once a day, when something changed since the last one; the last 7 are kept |
| Manual export | the same format, to a folder the user picks |

**Evidence:** The backup and its restore: `BackupTest`, among them `exportThenImportGivesTheSameInventory`, `sevenBackupsAreKept` and `twoDevicesInOneFolderEachKeepTheirOwnSeven`; once a day and again after a failure: `BackupWorkerTest`, `DesktopBackupLoopTest`, 2026-12-26. Not built: the manual export.

**Acceptance:** Export → import passes stage 1's round-trip tests (R100); an eighth daily backup leaves seven; a day on which nothing changed makes no backup. On the phone and on Windows, the user can export to a folder they pick at any time.

**Since:** 2026-12-27 · owner · approved default

### D-R61 · Restoring a backup

**Rule:** A backup carries each value's sync stamps, and restoring it merges like any other device's changes. Restoring and rolling back work as the rows below say.

**Why:** The earlier app taught that a stamp-less backup overwrites every device.

**Values:**

| Action | Effect |
|---|---|
| Restore | offered from Settings at any time, on a new install too; merges by stamps: edits newer than the backup survive on both devices |
| Roll back to a backup | a separate, deliberate action, recorded as a change; the state it replaced stays in history |
| Added since the backup | stays, after a restore and after a roll back |
| Deleted for good since the backup | an item emptied from the trash, a place, a site or a tag (R152), a photo with its marks, a field with its values, and a tag taken off an item or a place stay gone, after a restore and after a roll back (R59); the roll back screen says so before it starts. Only a device that starts from an empty database with no sync folder (a new install, or a data file made anew after damage, R50) gets it back, since it does not know of the deletion |

**Evidence:** `BackupTest.restoreKeepsEditsNewerThanTheBackup`, `BackupTest.rollBackIsAChangeAndCanBeUndone`, 2026-12-26; a restore on the real phone, 2026-12-07 (`docs/evidence/stage2-walk.md`). Not built: any screen for a roll back, and a restore while the data file is sound (Settings offers it only after a damaged one).

**Acceptance:** Restoring a backup on one device keeps every edit made after the backup, on both devices. Rolling back is a separate action that adds a history entry, and the values it replaced stay in history, from where an item's can be restored (R54). On a new install with no sync folder, a backup picked in Settings brings back its items, places, tags, fields and photos. A place deleted after the backup stays deleted after a restore and after a roll back on the same device.

**Since:** 2026-12-27 · owner · approved default

### D-R158 · Error log

**Rule:** On Windows the app keeps a small log of what failed and why, `local/chatelaine.log` in its data folder: a start that did not finish, a crash, a failed sync, a failed backup. It holds times, kinds of error and their messages, never an item's name, notes or photo. Its size is limited, with one older file kept, and it stays on the PC: it is never synced, backed up or sent.

**Why:** An installed app has nowhere to show an error, so without a log a failed backup or a crash leaves no reason behind.

**Acceptance:** A sync folder that is gone, a backup that cannot be written and a crash each leave a line that names the cause. A search of the log for the names of the items on the device finds none. Neither the sync folder nor a backup holds the log.

**Since:** 2026-12-27 · owner · approved default

## 6. Models and recognition

### O-R62 · Image recognition

**Rule:** Image recognition is core: a small model ships with the app and names single things, and a larger, more accurate one, which reads crowded photos, is an optional download, on the PC first. Recognition runs on both devices: the phone names a single thing on the spot, and the PC reads the crowded photos, its own and those synced from the phone. Logging never waits for it: the user can type the lines by hand in the same form at any time (R79). Until a small model meets R65's phone rows, none ships with the phone app.

**Why:** The PC can run larger recognisers than the phone: in stage 0 the best pair that fits the phone got 60% of a crowded drawer's lines wrong, while Qwen3-VL-8B on a desktop PC, at about 48 s a photo, got 5% wrong on the lines that were compared (`docs/evidence/stage0-recognition.md`).

**Acceptance:** As stage 4's gate requires (R100), R65's phone rows are met on both target phones and its PC rows on the owner's PC, and R06, R07 and R08 pass. With no answer from a recogniser, the same photo is logged by typing its lines.

**Since:** 2026-12-27 · owner · approved default

### D-R63 · Model roles

**Rule:** The app's models fill the roles below.

**Values:**

| Role | Model kind | Ships | Used for |
|---|---|---|---|
| Ears | speech-to-text, whisper.cpp class; the phone's own recogniser only as a fallback where it works without Google Play services (R16) | base set, downloaded on first use of dictation (R19) | dictated logging (stage 8) |
| Similarity | small multilingual text embedding model | base | tag suggestions, grouping, search by meaning |
| Eyes (small) | small on-device recognition model | base | single things (R06): name, count, rough tags |
| Eyes (large) | larger recogniser or multimodal model, Qwen3-VL class | optional download, on the PC from stage 4; on the phone only if one meets R65's phone rows and, within the same time, its crowded-boxes row (R76) | crowded photos (R07, R08) |
| Reader | a small open-source text reader (OCR), chosen in stage 4; the multimodal recogniser where it reads better | base | label text, such as expiry dates (R109) |
| Labeller | small LLM, chosen in stage 9 (R67) | optional download | function tags for an item (only if better than the Similarity model's), names for a new parent tag |
| Your logic | nearest neighbour over the user's examples (R71) | base, no model | personal tag and place suggestions |

**Acceptance:** The recognisers meet R65, as stage 4's gate requires, and each other optional model measurably improves a scenario, as stage 9's gate requires (R100).

**Since:** 2026-12-27 · owner · approved default

### D-R64 · Models on device

**Rule:** Every model the app ships or downloads runs on the device; only an AI service the user turns on with their own key runs elsewhere (R78). Models larger than the base set are downloaded on request, never bundled.

**Acceptance:** With the network off, every installed model runs. No model above the base set is in the app's download.

**Since:** 2026-12-27 · owner · approved default

### D-R67 · Optional language model

**Rule:** An optional on-device language model names a new parent tag, and suggests function tags only if it does so better than the Similarity model (R63). It is chosen in stage 9. Its target phones are those of R65.

**Evidence:** Tried in stage 0 on the Snapdragon 845 phone only: Qwen3-0.6B broke the asked format or, held to it, took 6 to 27 s and picked the first tags in the list (`docs/evidence/stage0-recognition.md`). Not checked: any language model on the target phones, which stage 0 was to time (R100).

**Acceptance:** The model measurably improves a scenario, as stage 9's gate requires (R100).

**Since:** 2026-12-27 · owner · approved default

### D-R68 · Open-vocabulary recogniser

**Rule:** The recogniser is open-vocabulary: its list of names can grow, with an app update, without training it again. It is image–text matching or a small multimodal model, not a fixed-class detector. Names come in the interface language (R82): a recogniser with a fixed list carries every name in Italian and English, and one that follows instructions is told the language.

**Why:** Homes hold far more kinds of things than a detector's fixed classes, and the names have to grow with the app and come in both languages (R18).

**Evidence:** Stage 0 measured open-vocabulary detectors, image–text naming and small multimodal models (`docs/evidence/stage0-recognition.md`).

**Acceptance:** R06 passes: the recogniser names the headphones. A name it did not have, such as "seam ripper", is proposed for a photo of that thing once an update adds it, with no new training.

**Not:** A fixed-class detector: it has no name for things outside its classes.

**Since:** 2026-12-27 · owner · approved default

### D-R69 · Recognition as a hint

**Rule:** Recognition is a hint, never the record: nothing it proposes becomes an item until the user saves it. Crowded or overlapping photos are expected to be partly wrong, so R08 needs easy correction (R79) as well as the accuracy of R65.

**Acceptance:** R08 passes. A proposal not yet accepted shows in no search and no count, and as an item nowhere. A later run on the same photo changes nothing the user saved or corrected.

**Since:** 2026-12-27 · owner · approved default

### D-R70 · Model cooperation

**Rule:** The models cooperate as the rows below say.

**Values:**

| Case | Behaviour |
|---|---|
| Order | cheap models run first; the LLM runs only when they disagree or are not confident |
| Sources agree | the suggestion takes one tap |
| Sources disagree | the user sees the candidates |
| The user chooses | the user's choice always wins and becomes an example (R71) |
| Heavy jobs | run in a queue, one model in memory at a time, preferably while charging |

**Acceptance:** Suggestions are accepted or corrected in one tap, as stage 5's gate requires (R100). When two sources disagree, both candidates show.

**Since:** 2026-12-27 · owner · approved default

### D-R71 · Personal learning

**Rule:** The user's sorted items act as labelled examples: a new item's nearest neighbours carry the user's own logic. Corrections always outrank model output. Nothing is trained or uploaded.

**Acceptance:** As stage 5's gate requires (R100), suggestions are accepted or corrected in one tap, and R11 passes fully. After three kinds of thread are tagged "sewing", a fourth is offered "sewing".

**Since:** 2026-12-27 · owner · approved default

### D-R72 · Model licences

**Rule:** Each model's licence is checked before it is adopted, in the stage that adopts it. The weights' licence is a free one, such as Apache-2.0, MIT, GPL-3.0 or AGPL-3.0: it allows redistribution with a GPL app, inside its package or from its download screen, and sets no limit on who may use the model or for what.

**Acceptance:** Every adopted model is listed in `THIRD_PARTY.md` with its source, version and licence, and each licence is a free one that allows redistribution with a GPL app.

**Since:** 2026-12-27 · owner · approved default

### O-R73 · Recognition instructions

**Rule:** The recognition instructions, kept in `docs/recognition-instructions.md`, are not tuned further. They change only where another rule needs it, such as no split by colour (R80) or names in the interface language (R82), and a small recogniser on the phone may have instructions of its own, chosen once before stage 4 is built. Each change is scored first, on photos not used for R65's bar.

**Why:** Both changes tried on Qwen3-VL-8B lost accuracy somewhere, and the owner judged that more rules confuse the model and lengthen the user's work. A small model is another case: with these instructions Gemma 4 E2B copied their examples and named fewer things.

**Evidence:** Of the Qwen runs in `docs/evidence/stage0-recognition.md`, the plain round 3 tightened instructions, shared with the cloud models, are the most accurate.

**Acceptance:** The instructions the app sends to each recogniser are its current text in `docs/recognition-instructions.md`, which also keeps the text used in stage 0.

**Not:** Instructions tuned to a large recogniser's faults, or anti-repeat rules added to them: each lost accuracy on the stage 0 photos.

**Since:** 2026-12-27 · owner · approved default

### D-R74 · Repeated lines

**Rule:** The app cuts repeated lines from a recogniser's answer and caps the answer at 15 lines.

**Why:** A loop is better handled by the app than by more instructions (R73).

**Evidence:** Qwen3-VL-8B looped on 1 drawer of 10 with the tightened instructions (`docs/evidence/stage0-recognition.md`).

**Acceptance:** An answer that repeats a line shows it once. An answer longer than 15 lines shows 15.

**Since:** 2026-12-27 · owner · approved default

### D-R75 · Segmentation stage

**Rule:** Recognition has no cut-out (segmentation) stage.

**Why:** On the stage 0 photos the background caused few errors, mostly things that blend in; a crop step would have removed about one line, and low-contrast things are hard for cut-out models too. Whether more light helps is not tested; the camera's flash lets the user try.

**Evidence:** Errors sorted by cause on 2026-11-03 (`docs/evidence/stage0-recognition.md`). Not checked: dim light, since all 20 photos were well lit; misses are judged against an answer sheet the owner has not checked; 6 of the detector's tags are likely, not seen.

**Acceptance:** none: it rules a stage out, so nothing is built.

**Since:** 2026-12-27 · owner · approved default

### Q-R76 · Smaller recogniser model

**Rule:** Does a small multimodal model, 2B or 4B, such as those of the Qwen3-VL family, meet R65's phone rows and, within the same time, its crowded-boxes row on both target phones? It is needed by stage 4.

**Default:** No, until one is measured to meet it on both phones. A 4B model is tried on the PC first (R62).

**Why:** Offline on a PC, Qwen3-VL-8B names nearly as well as the cloud models, but it takes about 48 s per photo there and is a 5.75 GB download. Gemma 4 E2B, the closest in size tried on a phone, took 15 s or more per photo (`docs/evidence/stage0-recognition.md`), and in an example Arm published a 2B model took about 25 s on a newer phone. No Qwen3-VL model below 8B has been measured on the target phones.

**Since:** 2026-12-27 · owner · approved default

### D-R78 · AI-service key

**Rule:** The user can supply an optional AI-service key (Gemini, Claude, self-hosted, any provider). It is off by default. With it on, only a photo the user asks to have recognised is sent, never one that is just added, with the tightened instructions (R73), not a bare question. The key stays on the device it was typed on: never in the sync folder, a backup or an export. When a call fails, the form opens for typing and says why in one line. The screen that takes the key says that photos go to that provider under its own terms, and that the provider may ask for a paid key.

**Why:** In stage 0, with the tightened instructions, both Gemini and Claude named things far better than any recogniser that fits the phone, on 16 of the 20 photos (`docs/evidence/stage0-recognition.md`). Their time per photo was not recorded. R15 lists the key among its optional network uses.

**Acceptance:** With the key off, no photo is sent to any service. With it on, adding a photo sends nothing; asking for recognition sends that photo once, with the tightened instructions, and the answer comes back as proposals. The key is in no sync file, backup or export. With no network, the same photo is logged by typing, and one line says why.

**Not:** Offline recognition only: no recogniser that fits the phone reads a crowded drawer well enough yet (R65).

**Since:** 2026-12-27 · owner · approved default

## 7. Logging and search

### O-R79 · Correction-first logging form

**Rule:** The form for logging objects and clusters from a photo is designed around quickly editing the recogniser's answer: a list of "N x name" or "about N x name" lines, some right, some close, some wrong. Turning a close line into the right one, fixing a count, dropping a wrong line and typing a missing one are each quick, and one action clears a bad answer, leaving the empty form for typing. The screen is designed with the owner, through the purpose map (R90), before it is built.

**Why:** When recognition is approximate, the logging form carries the load. In stage 0 the large recognisers' misses were mostly close names rather than wrong ones, while the best pair on the phone got most lines wrong (`docs/evidence/stage0-recognition.md`), so a bad answer has to be quick to clear as well.

**Acceptance:** On the built form, on the owner's phone, logging a drawer by correcting the recogniser's answer, missing lines included, takes less time and fewer taps than typing every line by hand. It is checked on a typical drawer (10 lines: 8 right, 1.5 close, 0.5 wrong) and on one of R65's crowded photos as the adopted recogniser answers it, and the owner's tap check confirms both.

**Since:** 2026-12-27 · owner · approved default

### O-R80 · Lump, then refine

**Rule:** A good generic name with an approximate count beats a split list. Each line is editable in a few taps: change the number, drop or add a word, remove "about". When a split is worth making, it follows what matters for the things' use, not colour.

**Why:** Adjusting a line is quicker than deleting wrong ones, and a line such as "about 20 x notebook" is easy to judge true at a glance.

**Values:**

| Case | Lines | Note |
|---|---|---|
| Refining a line | "about 3 x wool scarf" → +1, +1, drop "about", drop "wool" → "5 x scarf", save | the owner's example |
| A split by use | "about 9 x small notebook", "about 10 x notebook" | size matters for note-taking |

**Acceptance:** On an open line, the owner's example takes four edits and a save, each one action. R79 counts the taps.

**Not:** A split list by colour, such as "2 x umbrella" plus "1 x purple umbrella" in place of "3 x umbrella": adjusting a line is quicker than deleting wrong ones.

**Since:** 2026-11-22 · owner · own words

### D-R81 · What search matches

**Rule:** Every word typed must match somewhere in an item's name, in its tags or their parent tags, or in its place path, so searching a parent tag also finds the items that carry any of its sub-tags. Case and accents are ignored, here and in every picker searched by typing. Words also match an item's notes and its text and choice fields. Items found by name, tag or place come first; one found only through a note or a field says which. A tag on a place matches for every item inside it. When nothing matches as typed, search tries once more with the last vowel off every word of four letters or more, matched at the start of a word.

**Acceptance:** With "red skirt" inside "sewing", a search for "sewing" finds the items tagged only "red skirt". "Café cups" in the kitchen is found by "cafe kitchen" and not by "cafe bathroom". Typing "cafe" in a tag or place picker lists a name written "Café". An item with "Acme" only in its Brand field is found by "acme", below the items with "Acme" in their name, and its row says Brand. With "christmas" on a box, a search for "christmas" finds the items in the box. With nothing named "scarpa", a search for "scarpa" finds "Scarpe invernali", and "cavo" finds "Cavi".

**Since:** 2026-12-27 · owner · approved default

### D-R82 · Search across languages

**Rule:** Search matches across languages: "cucito" finds "sewing". Tags are stored once, as written; model suggestions are offered in the interface language, and built-in names such as tag kinds, starter place names, units, and preset and ready-made fields (R45) switch with the language, until the user renames one.

**Acceptance:** With the interface in English, "cucito" finds items tagged "sewing", and the reverse works in Italian, as stage 5's gate requires (R100). Switching the language changes the built-in kind names but not the user's tags.

**Since:** 2026-12-27 · owner · approved default

## 8. Place map, homepage and clear-box surfaces

### D-R83 · Visual place map

**Rule:** The app draws a visual map of storage automatically from the place tree: stylised places, as blocks the user can rearrange. A free-drawing editor may come later, in stage 11 (R100).

**Acceptance:** R10 passes, as stage 6's gate requires (R100). A new place appears on the map with no drawing step, and a moved block stays where it was put after a restart.

**Since:** 2026-12-27 · owner · approved default

### Q-R84 · Homepage layout

**Rule:** What does the homepage hold, and how is it laid out? A small one, for the Inventory module, is designed and built in stage 7, after the map (stage 6), and each module adds its shortcut when it is designed (R97, stage 10). Until stage 7 the app opens on Search and results; the owner's sketch below is an input, not a decided layout.

**Default:** The owner's sketch, as the rows below give it, with reach and density following R95, with room for a shortcut to each module's main screen, added when that module is designed.

**Why:** The homepage gathers shortcuts to the other screens (R92). After the map the Inventory module's screens are known, and the other modules are off by default (R97), so the first homepage needs only Inventory's.

**Values:**

| Position | Element | Opens |
|---|---|---|
| Top | search bar | — |
| Below the search bar | Places card | the house map; a list of floor cards if more than one floor exists; a grid of houses if more than one house exists |
| Below the search bar | Tags card | a grid of top-level (parent) tags |
| Below the cards | object of the day | — |

**Since:** 2026-12-27 · owner · approved default

### D-R85 · Tag card

**Rule:** The homepage's tag card shows top-level tags only.

**Evidence:** Not checked: the homepage layout is open (R84); this rule assumes the sketch's tag card.

**Acceptance:** With "red skirt" inside "sewing", the tag card shows "sewing" and not "red skirt".

**Since:** 2026-11-22 · owner · own words

### O-R86 · No push by default

**Rule:** The app never pushes by default. Proactive prompts, such as notifications, are opt-in, except a one-time offer shown in context and never repeated (R128); the clear-box effect comes from passive surfaces (R87).

**Why:** Notifications nag, and R03 rules out nagging, streaks and guilt.

**Acceptance:** A fresh install with default settings sends no notification during a week of use, shows no offer, and asks only about something the user has just done.

**Since:** 2026-12-27 · owner · approved default

### D-R87 · Clear-box surfaces

**Rule:** The surfaces below keep stored things in view. The owner ranked them from 3, most helpful, down to 1.

**Values:**

| Surface | Rank | Notes |
|---|---|---|
| Home-screen widget | 3 | rotating contents of a place or tag; Android only in v1 (R89) |
| In-app photo browsing | 3 | places shown by their photos; open a place, see what is in it |
| Printed photo labels | 2 | R88 |
| Object of the day | not ranked | on the homepage (R84): one item a day that is in its place (R30), picked at random from the quarter of such items changed longest ago; an item shown is left out for 30 days while others remain. Each device picks its own, and what it showed is not synced |
| Lock screen or wallpaper | 1 | later, stage 11 |
| "Rediscover" prompt | 1 | opt-in only; later, stage 11 |

**Evidence:** Not checked: the object of the day's place on the homepage follows the proposed default of R84.

**Acceptance:** For a week the owner uses the widget, the labels and photo browsing, and says for each whether it stays, changes or goes, as stage 3b's gate requires; the object of the day is judged the same way at stage 7 (R100).

**Since:** 2026-12-27 · owner · approved default

### D-R88 · Labels

**Rule:** Labels are printable A4 sticker sheets (PDF) with the place's name, a photo collage of the contents when they have photos, the date of printing and a QR code that opens the place. The code holds only the place's id, so it still works after the place is renamed or moved. The app reads it with its own camera (R41), offline and with no Google library (R16). NFC tags come later, in stage 11 (R100).

**Acceptance:** A printed label scanned on the phone in flight mode opens its place, also after the place was renamed or moved; a place with no photos prints its name, the date and its code. The owner uses the labels for a week, as stage 3b's gate requires (R100).

**Since:** 2026-12-27 · owner · approved default

### D-R89 · Windows widget

**Rule:** The home-screen widget has no Windows equivalent in v1.

**Why:** The PC is a desk companion (R21), opened for a task, and the app's photo browsing keeps things in view there (R87).

**Acceptance:** The Windows build has no widget, tray icon or startup window.

**Since:** 2026-12-27 · owner · approved default

## 9. Purpose map and look

### O-R90 · Purpose map

**Rule:** The purpose map decides which purpose each screen serves before any screen is built. It aims to minimise the number of screens and maximise their quality, with other apps scored beside it as reference apps.

**Why:** Layout and navigation are decided once instead of corrected later.

**Evidence:** The owner approved the Inventory screens on 2026-11-25 (`docs/purpose-map.md`); the Wardrobe, Pantry and Shopping screens there are provisional.

**Acceptance:** The owner approves the spec and the purpose map's Inventory screens, as stage 0's gate requires (R100); each other module's screens are confirmed when that module is designed (R97, stage 10).

**Since:** 2026-11-25 · owner · agreed rewording

### D-R91 · Scoring axes

**Rule:** The purpose map is scored on the axes below, agreed with the owner before scoring: each axis from 0 to 1, with equal weights, raw values shown beside the scores and ties shown as ties. The functions of the seven reference apps (four walked, three read from source), each tagged with facets, feed the purpose-set axes, and their own screen structures are scored as controls on the screens-and-homes axes beside three candidate maps: by module, by purpose and a hybrid. A plateau test re-scores with each constant below moved up and down by a third and reports how often each map comes first; layout axes are set per screen from stage 2.

**Values:**

| Axis | Measures | Chooses |
|---|---|---|
| Coverage | the share of functions whose main facet falls in a purpose, per reference app and then the mean; every step of R05 to R11, R114 and R115 counts as a function | the purpose set |
| Exclusivity | the share of functions whose facets all fall in one purpose | the purpose set |
| Balance | the entropy of main-facet counts over the purposes, divided by its maximum (1 = an even spread) | the purpose set |
| Fit | the mean of coverage and exclusivity over Chatelaine's own functions | the purpose set |
| Potential | the share of reference functions Chatelaine lacks or only partly has whose main facet lands in a named purpose | the purpose set |
| Screen count | functions served per screen: 0 at 2 or fewer, 1 at 8 or more, linear between | screens and homes |
| One home per thing | r = repeats outside a thing's home, not counting homepage shortcuts (R92), over things placed; score = max(0, 1 − 4r) | screens and homes |
| Steps per scenario | taps from the homepage through R05 to R11, R114 and R115: per scenario, the fewest taps any scored map needs over this map's taps, 0 when the map cannot do it; the mean over the scenarios | screens and homes |
| Recall load | 1 − the share of scenario steps that need a rule or gesture the screen does not draw, or a value carried from an earlier screen; a scenario the map cannot do counts as one more such step | screens and homes |

**Evidence:** First scoring, 2026-11-25: with screen count as the number of screens and steps on fixed ranges of 1 to 5 taps, five of the seven reference apps outscored every candidate, by having few screens and by being unable to do most scenarios; with the measures above, every candidate scores above every reference app.

**Acceptance:** Scored as controls, every reference app's total is below the chosen map's. The axes and their constants are fixed before a map is scored: when a control reaches the chosen map's total, the map is changed, or the owner approves it with that result written beside it, and the axes change only before the next scoring. Once every screen a scenario's run uses is built, the scenario takes no more taps on the stage's walk than its run has steps, a repeated action counted once (`docs/purpose-map/maps/cand-purpose.json`), or the screen or the map is changed; until then the walk only notes the count.

**Not:** Screen count as the number of screens, absolute or relative to the fewest: an app that does little has few screens and wins. Steps on fixed ranges of 1 to 5 taps: Chatelaine's scenarios take four to six taps, which then score almost the same as a scenario that cannot be done. Fit and potential as ratings: both can be counted from the functions.

**Since:** 2026-12-27 · owner · approved default

### D-R92 · Homepage shortcuts in scoring

**Rule:** The homepage is a master board: its shortcuts, the two cards and the object of the day, do not count as repeats under one home per thing (R91).

**Evidence:** Not checked: the homepage layout is open (R84); the shortcuts named are those of its sketch.

**Acceptance:** none: a scoring practice.

**Since:** 2026-11-22 · owner · own words

### O-R93 · Screens before building

**Rule:** No screens are built at stage 0. Screens start at stage 2 or later, each discussed with the owner before it is built. A screen with a new layout or a new kind of control is drawn, and the drawing approved, before it is built. A screen made only of layouts and controls already approved is built from a short written brief with numbered decisions that the owner agrees to, and is approved on the stage's walk.

**Why:** Layout and navigation are decided once instead of corrected later (R90). A new layout is cheaper to change as a drawing; for the rest, the device shows faults a drawing hides (`docs/evidence/stage2-walk.md`).

**Evidence:** Stage 2's screens approved for v1: the phone layouts on the walk of 2026-12-06, the Windows layouts on 2026-12-07 (`docs/evidence/stage2-walk.md`). Stage 3's screens were each approved as drawings before they were built (`docs/design/`, rounds A to C, 2026-12-12 to 2026-12-14; filling in a link field, 2026-12-27); the built screens wait for the walks of stage 3's gate (`docs/evidence/stage3-walk.md`).

**Acceptance:** Every screen built is approved by the owner, in its phone layout and its Windows layout, before the stage that built it closes (R100).

**Since:** 2026-12-27 · owner · approved default

### O-R94 · Look and feel

**Rule:** The look is specific to the app's purpose, not framework defaults, and follows the direction below. It is workshopped per screen.

**Why:** Framework defaults look generic and busy; the app is opened often and should be calm.

**Values:**

| Aspect | Direction |
|---|---|
| Mood | calm, friendly, low visual noise |
| Colour | relaxing to look at in greyscale, before colour |
| Shapes | shapes guide the user |
| Leading axes | density and the hierarchy of visual function |
| Framework | not stock Material: the framework is plumbing, the look has its own identity |

**Evidence:** The look was workshopped on Search and results and picked by the owner on 2026-11-30, as v1 until the app is complete; its tokens are in `design/stage2/tokens.css` (`docs/design/look.md`).

**Acceptance:** none: a direction, workshopped per screen.

**Since:** 2026-11-30 · owner · own words

### D-R95 · Reach and density

**Rule:** Only the controls for the task at hand are on screen; the rest are one or two taps away, not counting steps down the place tree or opening one entry of a list.

**Acceptance:** none: a direction, workshopped per screen.

**Not:** Everything visible at once.

**Since:** 2026-12-27 · owner · approved default

### D-R96 · Consistent elements

**Rule:** The same element reads and acts the same on every screen, on the phone and on Windows; controls at the same level keep the same size and place among the screens of one platform (R14).

**Evidence:** Every bar with Undo and every notice stays 10 s, or longer when Android's "Time to take action" asks for it (`UndoTimeTest`, 2026-12-28). Stage 2's accepted exceptions: 16 look-alike pairs (Item W5, 12; Tags W6, 2, and A10, 2) and 1 size outlier (Quick add decision 9). The checks run on the approved mockups (`design/stage2`); the built sizes are held to them by `TokensTest` and the size tests. Not checked in CI: the render and check tools are local (`tools/render_screens.py`, `tools/check_screens.py`). Stages 2 and 3 checked together on 2026-12-15, 179 pages: look-alikes 90, each a pair a design record accepts, and size outliers 54: 41 mark frames, sized by what they stand for (`docs/design/camera.md`), Quick add's row, and 12 accepted on 2027-01-02 (`docs/design/search.md` S9, `docs/design/camera.md` decision 12); the list is in `docs/evidence/stage3-walk.md`. The stage 3 screens: `SizesPhoneTest`, `SizesWindowsTest`, 2026-12-26; the marking screen's list and bar as drawn: the same two and `RegionsWindowsTest.theListAndTheBarAreAsDrawn`, 2026-12-30.

**Acceptance:** Run on every screen's render, the look-alike check finds no two elements with different purposes that look alike, except pairs a screen's design record accepts as inherent, and the size check finds same-purpose elements the same size across phases and across the screens of one platform, except outliers a design record accepts. A screen built from a brief (R93) has no render: its sizes are held by the size tests, and look-alikes are looked for on the stage's walk.

**Since:** 2026-12-27 · owner · approved default

### D-R154 · Accessibility

**Rule:** Every screen can be used in Italian and in English, at twice the normal text size, with the keyboard alone on Windows and with TalkBack on the phone, as the rows below say. This holds from stage 3 on for every screen a stage builds or changes; it does not wait for the refinement pass.

**Why:** Accessibility and Italian are among the app's first priorities (owner, 2026-12-25), and these faults do not show in a normal walk: the drawings were checked for them, the built screens mostly were not.

**Values:**

| Subject | On every screen |
|---|---|
| Languages | in Italian and in English nothing is cut off, and no text is left in the other language |
| Text size | at twice the normal size nothing is cut off, covered or out of reach, though a page may scroll; checked 320 dp and 412 dp wide on the phone and 1280 dp wide on Windows. Names drawn on a photo keep their size (`docs/design/camera.md`). The phone follows Android's text size, and the Windows app has its own "Text size" setting (`docs/design/settings.md`) |
| Contrast | in both themes, text at least 4.5:1 against what is behind it; control edges, icons, states and the focus mark at least 3:1. The faint outline of a quiet button (Select all, Clear search) and the fill of a button while it is pressed are decoration and are left out: the label says what the button is |
| Keyboard, on Windows | every action can be reached and done, and the focus always shows; drawing a new frame on a photo is the one exception (`docs/design/camera.md`) |
| TalkBack, on the phone | it names every control and says its state, such as ticked or not |
| Questions and sheets | while one is open, the keyboard and TalkBack reach only what is in it |
| Touch targets, on the phone | at least 40 dp (the owner's floor) |

**Evidence:** The approved drawings were checked for contrast, 40 dp targets and twice the text size (`docs/design/`). On the built screens, 2026-12-28: `AccessibilityWindowsTest` goes through every Windows screen, panel, picker and question at 1280 dp: every text whole in Italian and in English at twice the text size, text at least 4.5:1 against what is drawn behind it in both themes, every control named, and Tab and Shift+Tab reaching every control, and only what is in a panel, a picker, a question or the photo view while one is open. Two things are reached another way: a tag suggested while typing with ↓, and an item's frame on a photo from the list or the page. `KeyboardWindowsTest` checks where the keyboard is as things open, close and change. `TokensTest` checks the palette in both themes: words at least 4.5:1, edges, icons and marks at least 3:1, on the page and, for words and edges, on a pressed or selected fill. `AccessibilityPhoneTest` goes through the phone's screens and sheets in Italian at twice the text size, 320 and 412 dp wide, with the keyboard up where one types: every text whole, every control named, at least 40 dp and in view, and a result in view while typing; and it reads Restore, a path, a web link's Open and the search fields as a screen reader finds them, once each. Other tests hold the focus inside a question, keep what is behind a question, a sheet, the photo view or the marking picker out of TalkBack's reach, and check the 40 dp targets at the normal size (`SizesPhoneTest`, `SizesWindowsTest`). A single word longer than the whole line still breaks (`docs/design/look.md`). Not checked yet: the 3:1 of edges, icons, states and the focus mark as drawn on the built screens, and any contrast as drawn on the phone; TalkBack itself and the camera's viewfinder at twice the text size, both on a real phone; the Windows app's own "Text size" setting is not built.

**Acceptance:** Tests check the contrast of the colours the screens use together, that the focus stays inside an open question or sheet, that the phone's targets are at least 40 dp, and each screen in Italian at twice the text size. From stage 3 on, each stage's walk goes through its new and changed screens in Italian at twice the text size and with TalkBack on the phone, and with the keyboard alone on Windows. A fault found is fixed before the stage closes, or the owner accepts it in the screen's design record.

**Not:** 48 dp as the floor for touch targets: approved screens use 40 dp for filter chips (`docs/design/look.md`) and path links (`docs/design/place.md`).

**Since:** 2026-12-27 · owner · approved default

## 10. Modules and the shopping list

### O-R97 · Modules

**Rule:** Chatelaine is one app built on the Inventory module, which is always on and cannot be turned off. Wardrobe, Pantry and Shopping are optional modules on top of it, off by default, each designed with the owner first; users can build their own replicas with the same tools. Expiry belongs to the Inventory module, since it covers medication and cosmetics as well as food.

**Why:** The core stays calm and small; modules add fields and screens only for those who want them.

**Values:**

| Module | Fields | Views |
|---|---|---|
| Inventory | expiry date, opened on, months after opening | expiring soon, expiration timeline (R153) |
| Wardrobe | size, colour, material, season, occasion, last worn, laundry | outfits, seasonal swap, not worn in a year, usage rate |
| Pantry | counting unit (R147), minimum stock | usage rate |
| Shopping | category, shown while the savings export is on (R125); may need a bag (R146); prices live in the price book (R112) | shopping list, store lists, wish list, "already have it" check, price comparison |

**Acceptance:** Each module passes its own scenarios, written with the owner, as stage 10's gate requires (R100).

**Since:** 2026-11-25 · owner · agreed rewording

### D-R151 · Module tags

**Rule:** Turning Pantry or Wardrobe on creates its tag, "consumable" or "wearable", when there is none, named in the interface language (R18); renaming it keeps its fields and its module. An item carrying the tag or one of its sub-tags is a Pantry item or a Wardrobe item. Turning either module off hides its presets and keeps their values, which show again when it is turned on.

**Acceptance:** Turning Pantry on for the first time, with the interface in English, creates the tag "consumable"; an item tagged only "soap", inside "consumable", is a Pantry item with Pantry's presets. After the tag is renamed, the item keeps them. Turning Pantry off hides its counting unit and minimum stock, and turning it on again shows their earlier values. Wardrobe behaves the same with "wearable". After the tag is deleted (R152), turning its module off and on makes it again, with no item on it; an item given the tag shows its earlier values.

**Since:** 2026-12-27 · owner · approved default

### D-R112 · Shopping module

**Rule:** The Shopping module holds the shopping list, store lists (R127), the wish list (R117), the price book and the price comparison, and builds on the Inventory module rather than on Pantry, so anything can go on the list. With Pantry on too, low stock appears on the list as a suggestion the user accepts with one tap (flagged instead when the savings export is on and it has no category, R126), and the list shows Pantry stock. The price comparison comes from a standalone library the owner's other apps can also use (R119).

**Why:** Pantry is about what the user has and how fast it is used; Shopping is about what to buy, where and at what price. Not everything bought is a consumable, and the money bridge (R98) sits where money is spent, so Chatelaine touches money in one module only.

**Acceptance:** With Shopping on and Pantry off, a non-consumable thing can be put on the list as a wish (R117) and ticked as bought. With Pantry on, a low-stock item shows as a suggestion and joins the list only after one tap. With Shopping off, no list, price book, comparison or savings export appears.

**Not:** The shopping list inside the Pantry module: non-consumables could not go on the list, and a list would require stock tracking.

**Since:** 2026-11-24 · owner · agreed rewording

### D-R113 · Export per receipt

**Rule:** While the savings export is on (R125), bought items go to the savings app as one row per receipt (R124): store, date and total paid, with the receipt's lines as detail in the receipt file (R123). No line is an expense of its own; the savings app splits a receipt across its categories (R122). Receipts closed while the savings export is off are never sent, also after it is turned on.

**Why:** The savings app records each expense against a category with a place and a date, and imports bank statements, where one card payment is one row.

**Acceptance:** A receipt of five items exports one row with the store, the date, the total paid and five lines, and no line is exported as an expense of its own. With the savings export off, ticking items as bought exports nothing, and turning it on later sends none of those receipts.

**Not:** One row per item: once the bank statement is imported, the savings app would count the card payment twice. One row per category from Chatelaine: no row would match the bank's single row, so the savings app's duplicate check would miss the payment. Sending earlier receipts when the export is turned on: they were never categorised, and the savings app may already hold those payments from a statement.

**Since:** 2026-11-24 · owner · agreed rewording

### D-R122 · Savings categories

**Rule:** The savings app splits each receipt across its own categories by the category each line carries (R125). The user matches each Chatelaine category to one of the savings app's once, the first time it appears, and the savings app remembers the match; Chatelaine never reads the savings app's categories.

**Why:** Chatelaine stays free of money logic (R98) and the flow stays one way; the user sets up categories in each app and links them once.

**Acceptance:** Every line carries its category's id and name in the receipt file (R123, R126); after a category is renamed in Chatelaine, the next receipt file carries the same category id with the new name; Chatelaine reads nothing from the savings app.

**Not:** Categories worked out from tags: an item carries tags of several kinds (R37), such as a season or a place, so no tag says which category a line belongs to. Chatelaine reading the savings app's category list: a flow back against R98.

**Since:** 2026-11-24 · owner · agreed rewording

### D-R123 · Receipt file

**Rule:** The receipt file Chatelaine writes for the savings app is one JSON file per receipt, encoded in UTF-8, named `chatelaine-receipt-<receiptId>.json` and holding the keys below; the savings app's spec cites this rule, and a change to a key's meaning raises `format`. Chatelaine writes the file under a temporary name that does not end in `.json` and renames it once it is complete, so a file under its final name is always whole.

**Why:** A receipt's lines nest inside it, and JSON keeps them in one file; amounts in whole cents avoid the decimal comma, the file stays readable when debugging, and both apps can read it with the same serialization library. The savings app or a folder-sync tool (R57) may read the folder while a file is being written.

**Values:**

| Key | In | Holds |
|---|---|---|
| `format` | receipt | the format version: a whole number, starting at 1 |
| `receiptId` | receipt | the receipt's unique id (R52), so a second import of the same receipt is recognised; the file name carries it too |
| `store` | receipt | the store's name |
| `date` | receipt | the day of the payment, as `YYYY-MM-DD` |
| `currency` | receipt | an ISO 4217 code, `EUR` in v1 |
| `totalPaid` | receipt | in whole cents: the sum of the lines' `pricePaid` |
| `lines` | receipt | an array with one object per line, holding the keys below |
| `name` | line | the item's name (a wish ticked as bought is an item by then, R117) |
| `pack` | line | the pack's size as text, such as `600 g` (R134), or for a product sold by weight or volume the amount bought, such as `865 g` (R145); absent when the line has no pack |
| `quantity` | line | the number of packs bought, or of single things when the line has no pack, a whole number; a purchase by weight or volume is one pack (R145) |
| `pricePaid` | line | in whole cents: the price of the whole line with every discount applied (R116, R135, R136) and any bag added (R146), not a price per pack |
| `categoryId` | line | the category's unique id (R52), so a renamed category keeps its match in the savings app (R122) |
| `categoryName` | line | the category's name (R125, R126) |

Example, with made-up data: three packs of cookies Q 600 g under "3 x 2" (R135), two batteries with no pack, and 0,865 kg of bananas at 2,09 €/kg with a 0,02 € bag (R145, R146), at Supermarket A, written as `chatelaine-receipt-3f6c2a9e-8b41-4d27-9c55-0e7a1b2d4f68.json`:

```json
{
  "format": 1,
  "receiptId": "3f6c2a9e-8b41-4d27-9c55-0e7a1b2d4f68",
  "store": "Supermarket A",
  "date": "2026-11-24",
  "currency": "EUR",
  "totalPaid": 1099,
  "lines": [
    {
      "name": "cookies Q",
      "pack": "600 g",
      "quantity": 3,
      "pricePaid": 318,
      "categoryId": "b7d1e4f0-2c9a-4e63-8f15-6a0d3c7b9e21",
      "categoryName": "Food"
    },
    {
      "name": "batteries",
      "quantity": 2,
      "pricePaid": 598,
      "categoryId": "5e9a0c3d-7f24-4b18-a6e2-1d8c4f0b7a93",
      "categoryName": "Household"
    },
    {
      "name": "bananas",
      "pack": "865 g",
      "quantity": 1,
      "pricePaid": 183,
      "categoryId": "b7d1e4f0-2c9a-4e63-8f15-6a0d3c7b9e21",
      "categoryName": "Food"
    }
  ]
}
```

**Evidence:** Not checked: that every folder the user can choose lets Chatelaine rename a file (on Android, renaming a document is optional for the app that provides the folder). The ids are random UUIDs (R58), safe in a file name; the example's ids are for illustration.

**Acceptance:** An exported receipt file is named `chatelaine-receipt-<receiptId>.json`, parses as UTF-8 JSON holding every key above and no tags, its `totalPaid` equals the sum of its lines' `pricePaid`, a line with no pack has no `pack` key, and the receipt's `receiptId` is the one in the file's name. While a file is being written, the folder holds no file of it under a name ending in `.json`. The example file above meets every check in this paragraph.

**Not:** Tags on each line: they no longer decide the category (R122), and they would send labels such as projects and places that the savings app has no use for. CSV: lines would repeat the receipt's fields or need a second file, and quoting and the decimal comma make it fragile. XML: heavier, with nothing gained. A binary format: it cannot be read when debugging. Amounts as decimal numbers: the decimal comma and rounding; whole cents have neither. A decimal `quantity` with a unit key for purchases by weight: every purchase is a pack of its own size (R145), and the savings app never needs the weight to file a line (R122).

**Since:** 2026-12-27 · owner · approved default

### D-R124 · What makes a receipt

**Rule:** A receipt is one payment: the items ticked as bought at one store (R127) until the user closes the receipt at the till. Without a close, the receipt ends at the end of the day or when an item is ticked as bought at another store; a closed receipt never changes, except that a line with no category can be given one (R126). Ticking an item or a wish as bought takes its price paid, pre-filled from the price book for that pack and store (R115) and asked for when there is none; a product sold by weight or volume is ticked as R145 says.

**Why:** One receipt matches one row of the bank statement. The user knows at the till when they pay twice, while the savings app sees payments only days later, in a statement.

**Values:**

| Case | Receipts |
|---|---|
| Items ticked at store A, receipt closed at the till | one; items ticked at A afterwards start a new receipt |
| Items ticked at store A, never closed | one, ending at the end of the day |
| Items ticked at store A, then at store B | two, one per store |

**Acceptance:** Two closes at one store on one day give two receipts with different ids; with no close and no tick at another store in between, the items ticked at one store on one day make one receipt; ticking an item at a second store starts a new receipt; a closed receipt takes no further tick and offers no untick (R138); ticking a pack with no price at that store asks for the price paid before it is ticked.

**Not:** Splitting in the savings app: it sees payments only when a statement is imported, when no one remembers which items went with which payment. One receipt per store per day with no close: two payments at one store on one day would not match the bank's rows.

**Since:** 2026-12-27 · owner · approved default

### D-R125 · Item category

**Rule:** An item or a wish can carry one category, a label kept apart from its tags and chosen from a list the user edits. The category field appears only while the savings export is on: a Shopping setting, off by default, and with it off nothing is exported (R113).

**Why:** The savings app files each receipt line under a category (R122), and tags cannot say which one: an item carries tags of several kinds (R37). Someone who uses Shopping without a savings app is never asked for categories.

**Acceptance:** With Shopping on and the savings export off, no category field appears, anything can go on the shopping list, and nothing is exported. With it on, an item or a wish can be given one category, and ticking a wish as bought keeps its category on the new item.

**Not:** Category as a tag kind: an item could then carry several, and tag kinds are for display (R37). A category that comes with the Shopping module itself: everyone using Shopping would have to categorise, even with no savings app. A category setting of its own: with it off, nothing could go on the shopping list (R126).

**Since:** 2026-11-24 · owner · agreed rewording

### D-R126 · No category, no shopping list

**Rule:** While the savings export is on (R125), an item or a wish with no category cannot be added to the shopping list or ticked as bought. A low-stock item with no category (R112), a finished consumable with none, which still goes straight onto the shopping list (R143), or a list entry left without one (the export turned on later, or its category deleted), shows in Shopping flagged as having none until it is given one, which the flag lets the user do. Closing a receipt with lines ticked before the export was turned on asks for their categories first. A receipt that closes by itself, such as at the end of the day (R124) or when Shopping is turned off (R142), asks nothing: if a line has no category, also when its category was deleted after the tick, Shopping shows the receipt flagged (while the module is off, only once it is on again), and its file is written only once every line has one.

**Why:** Every receipt line then carries a category, so the savings app never meets a line it cannot file (R122).

**Acceptance:** With the savings export on, adding a wish with no category to the shopping list asks for a category first; a low-stock item with no category shows flagged and joins the list only after it is given one from the flag; a finished consumable with no category is on the list, flagged, and cannot be ticked as bought until it has one; turning the export on with uncategorised entries already on the list flags them, and they cannot be ticked as bought until each has a category; a receipt that closes at the end of the day with an uncategorised line shows flagged, and is written once that line is given a category; every exported line carries a category.

**Not:** Picking a category for an uncategorised line in the savings app's import review: it would repeat for the same item on every receipt.

**Since:** 2026-12-27 · owner · approved default

### D-R128 · Savings export prompt

**Rule:** The first time the user puts something on the shopping list or the wish list, a one-time prompt offers to turn on the savings export and add categories (R125). Dismissed, it does not return, and receipts are not sent while the export is off (R113); the export stays in the Shopping settings. It is not shown when the export is already on.

**Why:** The user learns of the export when it first matters, once, without a reminder (R03).

**Acceptance:** The first entry on either list shows the prompt once; accepting it turns the savings export on and opens the category list; on the phone it asks for the receipt folder first (R139), and with no folder chosen the export stays off; on the PC, which writes no receipts (R140), it asks for no folder; after it is dismissed, later entries show no prompt and no receipt is sent; the export can be turned on from the Shopping settings at any time.

**Since:** 2026-12-27 · owner · approved default

### D-R127 · Store lists

**Rule:** The user makes shopping lists for one store each, choosing among the products that store carries (R129) in a multi-select edit mode, where entries already on the shopping list come pre-selected and any entries can be selected or unselected in bulk before confirming; anything picked joins the shopping list too. Every tick on a store list is at that store; a tick on the shopping list itself asks for the store, pre-filled with the store of the open receipt when there is one. A store list goes through the stages below.

**Why:** A store list knows its store, so receipts (R124) and the price book (R112, R115) get one with no extra step, and the user collects what one store sells in one go.

**Values:**

| Stage | What happens |
|---|---|
| made | the user picks products and confirms; the list stays editable, and with no receipt it is never archived, so lists can be made ahead of time |
| receipt | closing a receipt (R124) leaves the list open until the end of that day, for a second payment |
| archived | at the end of the day of its last receipt, only once it has produced one, and never when pinned (R131); entries not ticked stay on the shopping list |
| deleted | 30 days after archiving; its receipts and the prices it recorded stay |

**Acceptance:** Making a store list for store A opens the multi-select edit mode with the shopping-list entries that store carries pre-selected; selecting or unselecting several entries at once and confirming gives a list of exactly those. It offers only the products R129 allows, and its ticks record store A; a tick on the shopping list asks for the store. A store list made a day ahead and not used is still there, not archived. After a receipt the list takes a second receipt the same day, is archived at the end of that day with its unticked entries still on the shopping list, and is deleted 30 days later while its receipts and prices remain.

**Not:** A current store on the shopping list: it can be left on the wrong store.

**Since:** 2026-12-27 · owner · approved default

### D-R129 · Carried by a store

**Rule:** A product counts as carried by a store when the price book has a price for it there or the user has marked it so, and making a store list offers only the products that store carries. A product not offered can still be found by searching in the store list, and adding it marks it as carried there.

**Why:** Shop catalogues are incomplete, so availability is known only from the user's own prices and marks. Offering products with no information would list the whole of Inventory; search keeps a new product reachable.

**Acceptance:** Making a store list for store A offers only the products with a price at A or marked as carried there. Searching the list for a product with no information for A and adding it marks it as carried at A, and the next store list for A offers it.

**Not:** Products with no information for the store shown greyed: the whole of Inventory would be listed among the relevant entries.

**Since:** 2026-11-24 · owner · agreed rewording

### D-R130 · One product on several store lists

**Rule:** Ticking a product as bought on one store list removes it from the shopping list and from every other store list that holds it except pinned ones (R131), after a warning the user can dismiss to go on or cancel to leave the product unticked. The warning is flagged when the product costs less per unit at one of those other stores, and names that store without an amount (R121). A tick on the shopping list itself (R127) works the same way: the same warning comes first, the product leaves the lists for other stores except pinned ones, and any list for this store that holds it shows it ticked, as if ticked there. The entry stays on the shopping list, shown as ticked, until the receipt closes, so it can be unticked (R138). A store list has produced a receipt (R127) once an entry ticked on it, or shown there as ticked, is in that receipt.

**Why:** The product is bought, so it is not bought twice; the flag catches a purchase at the dearer store while it can still be put back.

**Acceptance:** With cookies on the lists of stores A and B, ticking them on A's list warns first, and once the warning is dismissed they leave the shopping list and B's list, but stay on a pinned list that holds them. With a lower price per unit at B, the warning is flagged and names B, with no amount. Cookies ticked on the shopping list at store A show as ticked on A's list too, and unticking them before the receipt closes puts everything back.

**Not:** Showing by how much the other store is cheaper: Chatelaine shows no price differences as amounts (R121).

**Since:** 2026-12-27 · owner · approved default

### D-R131 · Pinned store lists

**Rule:** A pinned store list is never archived, and its entries leave it only when the user removes them or what they stand for is deleted for good (R152). From the day after its last receipt until it is confirmed again, it opens with its entries pre-selected in the same multi-select edit mode (R127); the rest of the time it opens ready for ticking, like any list (R137). In edit mode the user adds and removes entries to fit the run, then confirms. An entry the user unselects is left out of this run only and is pre-selected again at the next; removing it takes it off the list for good. Producing a receipt unticks the entries bought on it, and nothing else moves.

**Why:** A repeated run, such as the weekly groceries, is compiled once and adjusted each time instead of built again.

**Acceptance:** After a pinned weekly list produces a receipt, its bought entries are unticked and still on it, nothing else changes, and it is not archived at the end of the day. Opened on a later day, it shows its entries pre-selected in edit mode until they are confirmed; opened again after that, or later on the day of the receipt, it is ready to tick; an entry added and confirmed stays for the next run, one unselected for a run is back, pre-selected, at the next, and a removed one is gone.

**Not:** Clearing a pinned list's selection after each receipt: the run would be compiled again every week.

**Since:** 2026-12-27 · owner · approved default

### D-R132 · Quick comparison from a list entry

**Rule:** Opening an entry on a store list shows a quick comparison of that product's price per unit at every store with a price in the price book, cheapest first, as in R114, using the library of R119.

**Acceptance:** Opening cookies Q 600 g on store A's list shows their price per kg at every store with a price, cheapest first.

**Since:** 2026-11-24 · owner · agreed rewording

### D-R134 · Products and packs

**Rule:** A product is an item or a wish. The price book (R112) records its prices by store and date as the shop states them: a pack's price for its size and unit (cookies Q 600 g at 1,59 €), for a product sold by weight or volume its price per kg or l (bananas at 2,09 €/kg, R145), or for a thing sold singly, with no pack, its price each (batteries at 2,99 €), which a comparison reads as the price of one piece (R144). Comparisons group products by their tags (R114) or show one product's prices across stores (R130, R132), ranked by price per unit (R144).

**Why:** No new kind of record is needed beside the price book, and pack sizes work with Pantry off. Shops label prices both ways, and the price book keeps what the label says.

**Acceptance:** With Pantry off, the items "cookies Q" and "cookies S", both tagged "cookies", hold the three packs of R114 in the price book, and selecting the tag ranks them as R114 states. Bananas recorded at 2,09 €/kg at Supermarket A are held as that price per kg, with no pack; batteries sold singly at 2,99 € are held as that price each, with no pack.

**Since:** 2026-12-27 · owner · approved default

### D-R144 · Price per unit

**Rule:** A comparison shows each row's price as the price book holds it and, aligned to its right, its price per unit, which sets the order, cheapest first. Every row under one tag uses the same unit, from the table below: the one most of the tag's rows have an amount in and, on a tie, weight before volume before pieces. A row whose amount is not known in that unit is listed below the ranked rows with its price only, and joins the ranking once its amount is added.

**Why:** The user records products as the shop sells them but chooses between them by what a kilogram, a litre or a piece costs; one unit per tag keeps the figures in line.

**Values:**

| Amount measured in | Price per | Example |
|---|---|---|
| weight | kg | cookies Q 600 g at 1,59 € shows 2,65 €/kg |
| volume | l | a 6 × 330 ml multipack at 2,97 € shows 1,50 €/l |
| pieces | piece | a packet of 30 AA batteries at 3,99 € shows 0,13 €/piece |

**Acceptance:** Under "cookies", cookies Q 600 g at 1,59 €, cookies S 1 kg at 2,99 € and a box of 20 cookies with no weight at 1,80 € show those prices, with 2,65 €/kg and 2,99 €/kg on the right, ranked in that order, and the box below them with no price per unit; once the box's weight is added as 250 g, it ranks third at 7,20 €/kg. The unit is €/kg because most of the rows have a weight; with one row by weight and one by pieces, it is €/kg too.

**Not:** A unit chosen per row, such as €/kg beside €/100 g: the figures would not line up.

**Since:** 2026-12-27 · owner · approved default

### D-R145 · Products sold by weight

**Rule:** A product sold by weight or volume, such as bananas at 2,09 €/kg, has no pack in the price book, only its price per kg or l at each store; each purchase of it is one pack of the amount bought (R123). Ticking it as bought goes as the table below says, and the price paid (R116) is the price the tick confirms, which the user can always set to the price on the scale's label.

**Why:** The shop states only the price per kg, and the scale measures each purchase anew. The label is what the till charges, and a weight times the price per kg can round differently from the scale.

**Values:**

| At the tick | What happens |
|---|---|
| price per kg or l | pre-filled from the price book for that store and editable; a changed value becomes the current price (R115), unless it is marked as discounted (R135); asked for when the store has none |
| price on the label | typed by the user; it is the price paid, and the amount bought is worked out from it and the price per kg or l, less any discount marked (R135), to the gram or millilitre |
| weight or volume, typed instead of the price | the price worked out from it, less any discount marked (R135) and to the nearest cent, is shown and can be corrected before the tick is confirmed |

**Acceptance:** With bananas at 2,09 €/kg at Supermarket A, typing 0,865 kg shows 1,81 €, which can be changed before the tick is confirmed; typing 1,81 € from the label instead gives a line of 1,81 € and 866 g. With 30% off marked, typing 1,27 € from the label gives 868 g, not 608 g. Typing 2,19 €/kg over the pre-filled price makes it the current price. Afterwards the price book holds no banana pack.

**Not:** A price-book pack per purchase (bananas 865 g, 792 g and so on): comparisons would fill with one-off sizes.

**Since:** 2026-12-27 · owner · approved default

### D-R146 · Bag at the tick

**Rule:** A product the user marks as possibly needing a bag offers an optional bag when ticked as bought, at that store's bag price: pre-filled with the last one paid there, editable, and asked for the first time. A bag taken adds its price to the line's price paid (R116, R123) and is never recorded in the price book.

**Why:** The till charges the bag; without it the receipt total falls short of the bank's row (R113), and in the price book it would raise the price per kg.

**Acceptance:** Marked bananas ticked at 1,81 € with a 0,02 € bag give a line of 1,83 €, and the price book still holds 2,09 €/kg; an unmarked product offers no bag.

**Not:** The bag as a receipt line of its own: every receipt would ask for its category (R126).

**Since:** 2026-11-24 · owner · agreed rewording

### D-R135 · Discounts when ticking

**Rule:** When ticking an item or a wish as bought, the user can mark the price paid as discounted, as "% off", "2 x 1" or "3 x 2". A marked discount is recorded in the price book as a promotion and the pack's current price stays; an unmarked price becomes the current price (R115). The price is entered per pack and the line total is worked out: "3 x 2" charges two packs for every full three, "2 x 1" one for every full two, and the packs left over cost the full price; a percentage is taken off the line's total, which is then rounded once, to the nearest cent. For a product sold by weight or volume, the price on the label is the line's price (R145).

**Why:** A promotion would otherwise overwrite the normal price, and every later comparison would rank the pack too low.

**Acceptance:** Three packs at 1,59 € ticked under "3 x 2" give a line of 3,18 €, record a "3 x 2" promotion, and leave 1,59 € as the current price; four packs under "3 x 2" give a line of 4,77 €; three packs at 1,99 € with 25% off give a line of 4,48 €; typing 1,29 € unmarked makes 1,29 € the current price.

**Since:** 2026-12-27 · owner · approved default

### D-R136 · Discount on a whole receipt

**Rule:** When closing a receipt, the user can add a discount on its total, as a percentage or an amount off. The discount is spread over the lines in proportion to their totals, rounded to the cent with any remainder on the largest line, so the lines still add up to the total paid (R116, R123); the price book is unchanged.

**Why:** The money-out stays true, and each category in the savings app (R122) carries its share of the discount.

**Values:**

| Lines before | Discount | Lines after | Total paid |
|---|---|---|---|
| 10,00 € · 20,00 € · 30,00 € | 5% off | 9,50 € · 19,00 € · 28,50 € | 57,00 € |
| 10,00 € · 20,00 € · 30,00 € | 10 € off | 8,33 € · 16,67 € · 25,00 € | 50,00 € |

**Acceptance:** Each row's receipt, closed with its discount, exports the lines and total in its last two columns, and no pack's current price changes.

**Not:** The discount as a line of its own: it would carry no category, and a negative line would show as a saving (R116).

**Since:** 2026-11-24 · owner · agreed rewording

### D-R137 · Shopping list and store lists

**Rule:** The shopping list holds everything to buy, and store lists draw on it with the effects below. A list opens ready for ticking; editing it is a mode of its own. Only a pinned list starting a new run opens in edit mode (R131).

**Values:**

| Action | Effect |
|---|---|
| unselect an entry in a store list | it leaves that store list only; on a pinned list it stays, left out of this run (R131) |
| remove an entry from the shopping list | it leaves every store list except pinned ones (R131); a wish goes to the wish list (R117) |
| confirm a pinned list | its selected entries join the shopping list |
| tick an entry as bought | as R130 says |

**Acceptance:** Each row's action has its effect and no other; opening a store list shows its entries ready to tick, and editing starts only from the edit action or when a pinned list starts a new run (R131).

**Since:** 2026-12-27 · owner · approved default

### D-R138 · Unticking

**Rule:** Unticking before the receipt closes reverses everything the tick did: the price recorded, the quantity raised or the item created from a wish, and the removal from other lists. It does not open again a receipt that the tick ended at another store (R124). What was bought and paid on a closed receipt is not changed in Chatelaine; with the savings export on, what was spent is corrected in the savings app's import review.

**Acceptance:** Ticking a wish and unticking it before the receipt closes leaves no item, no new price and the wish back on every list it was on; a closed receipt offers no untick; unticking the first item at store B leaves the receipt it ended at store A closed.

**Since:** 2026-12-27 · owner · approved default

### D-R139 · Receipt delivery

**Rule:** While the savings export is on, each closed receipt is written as a receipt file (R123) to a folder the user chooses; one with a line that has no category waits for it (R126). A receipt that closes at the end of the day while the app is not running is written the next time the app opens. On the phone, turning the export on asks for that folder, and without one the export stays off. A receipt that cannot be written, also because no folder is chosen yet, is kept, said in Shopping at once, and tried again at the next close and the next time the app opens.

**Acceptance:** Closing a receipt writes one file to the chosen folder; a receipt left open with the app closed overnight is written at the next start, dated the day of its ticks; with the folder missing, the closed receipt is kept, Shopping says so, and it is written at the next start once the folder is back.

**Since:** 2026-12-27 · owner · approved default

### D-R140 · Receipts across devices

**Rule:** A receipt belongs to the device it was opened on: only that device closes it and writes its file (R139), and ticks on the other device start a receipt of their own. The Windows companion edits lists but does not tick (R21); a quantity changed on both devices at once keeps the later change (R54).

**Acceptance:** Ticks on the phone never join a receipt opened on another device, the Windows companion offers no tick, and a receipt left open on the phone overnight is closed and written by the phone, not by the PC.

**Since:** 2026-12-27 · owner · approved default

### D-R141 · Stores

**Rule:** Stores can be added, renamed and deleted. Deleting a store asks first, then removes its prices, carried marks (R129) and store lists, while past receipts keep its name. An open receipt at that store closes too, on the device it belongs to (R140), as when Shopping is turned off (R142).

**Acceptance:** Renaming a store shows the new name on its lists and prices; deleting it after confirming removes its prices, marks and lists, and its earlier receipts, and one that was open there until the delete closed it, still show its name.

**Since:** 2026-12-27 · owner · approved default

### D-R142 · Turning Shopping off

**Rule:** Turning the Shopping module off hides its records without deleting them and closes any open receipt (R124); turning it on again shows them as they were. While it is off, the wishes made from finished consumables show in Inventory as items at zero (R143).

**Acceptance:** With a list, a price and an open receipt, turning Shopping off closes the receipt and hides all three; turning it on shows the list and the price unchanged and the receipt closed. Rice that had run out and was on the shopping list shows in Inventory at zero while Shopping is off, and is a wish on that list again once it is on.

**Since:** 2026-12-27 · owner · approved default

### D-R117 · Wishes

**Rule:** A shopping-list entry for something already in Inventory links to that item. Anything else is a wish, a record of its own kept on the wish list or put straight on the shopping list, which becomes an Inventory item only when it is ticked as bought, as the table below says. Ticking an item already in Inventory raises its quantity by the quantity bought, when the item carries one (R26), and a Pantry item's by the amount bought in its counting unit (R147).

**Values:**

| Wish | Ticked as bought |
|---|---|
| a new wish | becomes an item, unplaced (R30) |
| a finished Pantry consumable (R143) | becomes the same item again, with the amount bought (R147), placed in its last place or, if that place was deleted meanwhile, where that place's items went (R152); unplaced if they became unplaced |

**Acceptance:** Putting a kettle that is not in Inventory on the wish list creates a wish and no item; search and the object of the day do not show it; moving it to the shopping list and ticking it as bought creates the item, unplaced. Putting batteries that are in Inventory on the shopping list links to that item, and ticking 2 of them as bought raises its quantity by 2. R143's acceptance covers a finished consumable; one whose shelf was deleted meanwhile comes back in the place that held the shelf.

**Not:** A "to buy" item state: things not owned would show in search and as the object of the day.

**Since:** 2026-12-27 · owner · approved default

### D-R143 · Finished consumables

**Rule:** When a Pantry consumable's quantity reaches zero, the item becomes a wish (R117) and goes straight onto the shopping list. The wish keeps everything the item had, and ticking it as bought brings the same item back (R117), without the dates of the finished pack. Only Pantry consumables do this: any other item whose count reaches zero stays an item.

**Why:** A finished consumable is no longer owned, so it leaves search and the object of the day like any wish; keeping its facts means rice bought again goes back on its shelf with its minimum stock and price history.

**Values:**

| Case | What happens |
|---|---|
| kept by the wish | its id (R52), name, tags, photo, last place, category (R125), Pantry's unit and minimum stock, usage-rate history (R110), packs and their prices (R134) |
| cleared when bought again | expiry date and opened on, which belong to the finished pack; months after opening stays (R97) |
| savings export on, no category | the wish shows on the shopping list flagged as having none, as R126 says |
| Shopping module off | the item stays in Inventory at zero; it becomes a wish when the Shopping module is turned on. One that was already a wish shows in Inventory at zero again (R142) and, if it is still at zero when the module is turned on, goes back to the list it was on |
| an item outside Pantry at zero, such as "headphones ×3" (R28) all given away | stays an item at zero; the user deletes it if it is gone |

**Acceptance:** With Pantry and Shopping on, lowering rice, counted in grams, in its kitchen-shelf place from 250 g to 0 removes it from search and puts a wish for it on the shopping list; ticking 2 boxes of 1 kg as bought brings the rice back on the kitchen shelf with 2000 g (R147), its minimum stock and its usage-rate history, and with no expiry date or opened-on date from the finished pack. Lowering "headphones ×3" outside Pantry to 0 leaves an item at zero.

**Not:** A Pantry item kept at zero in Inventory: it would show in search as something the user has.

**Since:** 2026-12-27 · owner · approved default

### D-R147 · Pantry counting unit

**Rule:** A Pantry item counts its stock in grams, millilitres, pieces or packs, chosen per item (R97), and using it lowers stock in that unit: 200 g of pasta, 1 banana, 1 bag of cookies when it is finished. Ticking it as bought adds the amount bought in that unit, as the table below says. A count of pieces or packs, at the tick or in stock, is a box the user can type in with − and + on either side; grams and millilitres are typed only.

**Why:** Use changes stock in the unit it is used in: pasta is cooked by the gram, a banana is eaten whole, and a piece of cheese could be logged by weight only by weighing it every day. A user who does not log each plate or handful counts packs and removes one when it is finished.

**Values:**

| Bought | Counted in | Adds |
|---|---|---|
| 2 boxes of rice, 1 kg each | grams | 2000 g |
| 3 bags of cookies Q 600 g | packs | 3 |
| 1 packet of 30 AA batteries | pieces | 30 |
| 2 batteries, no pack | pieces | 2 |
| a pack whose amount is not in the counting unit, such as bananas, 0,865 kg (R145), counted in pieces | pieces | the count asked at the tick, pre-filled with the last purchase's count |
| a piece of cheese, 1,230 kg | pieces | 1, asked as in the row above |

**Acceptance:** Each row's purchase, ticked as bought, adds the amount in its last column. Bananas bought as 4 last time show 4 at the tick, in a box that − and + change by one and that can be typed in. Cookies counted in packs at 3 drop to 2 with one − when a bag is finished. Stock in grams or millilitres shows no − or +.

**Not:** Pantry stock by weight for everything bought by weight: the user eats 1 banana, not 0,312 kg of banana. Removing a whole pack from stock counted in grams: without each use logged, the gram count is wrong anyway, so such an item is counted in packs. − and + on grams and millilitres: a step of one is too small to be of use.

**Since:** 2026-11-24 · owner · agreed rewording

### D-R148 · Estimated run-out

**Rule:** A Pantry item shows an estimated run-out day beside its usage rate (R110) once enough is recorded, worked out as the table below says. The estimate never notifies by itself; its notification is chosen per item (R149).

**Why:** Its stock, its purchases and the day each ran out are already recorded, so the estimate asks nothing more of the user (R110). Products such as a piece of cheese, used a little at a time and counted as one piece, can be estimated only from how long a kilogram lasted.

**Values:**

| Item | Estimated run-out |
|---|---|
| counted in grams, millilitres, pieces or packs (R147), except as the next row says | its stock divided by its usage rate (R110) |
| with Shopping on, whose tick records the day and the weight: bought by weight, each purchase counted as one piece (R147), such as a piece of cheese | the days a kilogram of the last purchase lasted, from its tick until the stock reached zero (R143), times the new purchase's weight, counted from its tick |

**Acceptance:** Rice at 1000 g, used at 100 g a day, shows an estimated run-out in 10 days. A 1,200 kg piece of cheese ticked on 1 November and finished on 7 December lasted 30 days per kg; the next piece, 0,800 kg, ticked on 10 December, shows an estimated run-out around 3 January. An item with no usage rate yet, or a first piece with none finished before it, shows no estimate. With Shopping off, a piece of cheese follows the first row. Bananas bought by weight and counted in pieces follow the first row: 6 left, eaten at 2 a day, show 3 days.

**Not:** A switch for the estimate itself: it is information, and the notification is what can be unwanted.

**Since:** 2026-12-27 · owner · approved default

### D-R149 · Run-out notification per item

**Rule:** The run-out notification (R99) arrives only for the Pantry items switched on for it: each item has its own switch, off by default, and a multi-select edit, like that of store lists (R127), switches many on or off at once, for example all those under one tag. It arrives ahead of the item's estimated run-out day (R148) by the lead time of R150.

**Why:** An estimate exists for every consumable, but a notification for each would be noise; the user picks the few worth one.

**Acceptance:** With the run-out notification turned on in the settings and no item switched on, none arrives. Selecting every item under "cleaning" and switching them on makes those items, and only those, notify.

**Not:** A switch per tag: an item carries several tags (R34), which could disagree. A switch for the estimate itself: R148 says why.

**Since:** 2026-12-27 · owner · approved default

### D-R150 · Run-out notification lead time

**Rule:** The run-out notification (R149) arrives 3 days before an item's estimated run-out day (R148) by default. The number of days is a setting the user can change, beside the notification's own switch, and applies to every item switched on.

**Why:** Three days leave time for one shopping trip before the item runs out; a user who shops more or less often sets their own.

**Acceptance:** With the setting untouched, an item estimated to run out on 20 December notifies on 17 December; with the setting changed to 5, it notifies on 15 December.

**Since:** 2026-11-24 · owner · agreed rewording

### D-R118 · Shopping records in sync and backup

**Rule:** Wishes, list entries, store lists, stores, carried marks (R129), categories, receipts and the price book sync (R51) and back up (R60) like every other record. So do the module switches (R97), the savings export switch (R125), the answer to its one-time offer (R128), the items switched on for the run-out notification and its lead time (R149, R150), and each store's last bag price (R146), so both devices run the same modules. The receipt folder (R139) is each device's own. A price and a receipt's line outlive the item they name (R152), on both devices and in a restored backup.

**Why:** They hold shop prices and what was bought, not accounts or balances, so the security bar R98 guards against does not rise.

**Acceptance:** One record of each kind named in the rule, added on one device, appears on the other after a sync, and survives export and import. Turning Pantry on on one device turns it on on the other after a sync. After an item with a price and a past receipt is deleted for good, both are still on both devices and in a restored backup.

**Since:** 2026-12-27 · owner · approved default

### D-R119 · Price-comparison library

**Rule:** In v1 the price comparison (R112) comes from a GPL-3.0 library of the owner's own, used as a dependency rather than copied in file by file (R23). It never fetches prices online, so the network uses of R15 are unchanged.

**Acceptance:** The library's licence is GPL-3.0, and with the network off every price comparison works.

**Since:** 2026-11-23 · owner · agreed rewording

### O-R116 · Price paid in the savings export

**Rule:** The savings export (R98, R113) counts the price actually paid, with every discount applied, never the saved price. A difference from the saved price is not sent as an amount of its own.

**Why:** Otherwise the money-out recorded in the savings app would not be true.

**Values:**

| Purchase | Saved price | Counted in the receipt total |
|---|---|---|
| Cookies Q 600 g, bought below the saved price (R115) | 1,59 € | 1,29 € |
| 3 packs at 1,59 € under "3 x 2" | 1,59 € each | 3,18 € |
| 1 pack at 2,00 € with 25% off | 2,00 € | 1,50 € |
| A 60,00 € receipt with 10 € off its total (R136) | as each pack's | 50,00 €, spread over its lines |

**Acceptance:** Each row's purchase, ticked as bought, adds the amount in its last column to the receipt's exported total, and no export carries a difference or a saving as a separate amount.

**Since:** 2026-11-24 · owner · agreed rewording

### D-R121 · Showing the difference

**Rule:** Chatelaine does not show the difference between the price paid and the saved price (R115), nor how much two stores' prices differ (R130). Ticking an item as bought shows only the price paid.

**Acceptance:** Ticking an item as bought below or above its saved price shows no difference or saving at the tick step, and reading every Shopping screen's text finds none elsewhere.

**Not:** Showing the difference once at the tick step ("0,30 € less than saved").

**Since:** 2026-12-27 · owner · approved default

### D-R109 · Expiry dates

**Rule:** Expiry dates are read from labels in photos, in the formats below, and fill the item's expiry date or months-after-opening field (R97); the user can also log or edit them by hand. Dates show in the interface language's format.

**Values:**

| Label | Language | Format | Fills |
|---|---|---|---|
| "Best before:" | English | dd/mm/yyyy or mm/yyyy | expiry date |
| "BBD:" | English | dd/mm/yyyy or mm/yyyy | expiry date |
| "SCAD." | Italian | dd/mm/yyyy or mm/yyyy | expiry date |
| "12M" (a number of months) | any | N months | months after opening, counted from "opened on" |

**Evidence:** Not checked: no text reader has been chosen or measured yet (R63).

**Acceptance:** A photo of a label in each format fills the right field, and each field can be typed or edited by hand. In the Italian interface a date shows as dd/mm/yyyy.

**Since:** 2026-11-22 · owner · agreed rewording

### D-R153 · Expiration timeline

**Rule:** The expiration timeline lists every item with a date to be used by, closest first, with the expired ones at the top, marked as expired. An item's date is its expiry date or, once it is opened, its opened-on date plus its months after opening (R109), whichever comes first, or the only one of the two it has; a date given as a month and year sorts as that month's last day.

**Acceptance:** Items expiring on 3 March 2027, in April 2027 (no day given) and 10 April 2027 list as 3 March, 10 April 2027, then April 2027; an item opened on 1 January with "12M" and an expiry date in 2028 lists at 1 January of the next year; an item past its date shows at the top, marked as expired; an item opened on 1 March with "12M" and no expiry date lists at 1 March of the next year; an item with no expiry date that is not opened, or has no months after opening, is not listed.

**Since:** 2026-12-27 · owner · approved default

### D-R110 · Usage rate

**Rule:** Usage rate is worked out from what the app records by itself, with nothing extra to log: in Pantry from quantity changes over time, in Wardrobe from "last worn" and laundry (R97). Each of these changes is kept as a small dated record, apart from the device's own-edit history (R52), and these records sync (R51) and back up (R60). A rise in stock, or an untick that takes it back (R138), does not count as use.

**Acceptance:** An item's usage rate appears once its quantity (Pantry) has gone down or its last-worn date (Wardrobe) has changed, with no extra entry asked of the user. After a sync both devices show the same rate, and a restored backup brings it back.

**Since:** 2026-12-27 · owner · approved default

### O-R98 · Savings app and the shopping list

**Rule:** Personal savings is a separate app, not a Chatelaine module. The two meet only through the Shopping module's list (R112), so the bridge exists only when Shopping is on: when something goes on the list, Chatelaine shows what is already owned and where ("you already have 3 of these"), with Pantry on the list also shows Pantry stock (R112), so that what is at home is used first, and each receipt goes one way to the savings app as store, date and total paid (R113), as a file in a folder the user chooses (R139). Shop prices used for comparison stay in Chatelaine's price book (R112), while what was spent, budgets and goals stay in the savings app.

**Why:** Money is a different job (amounts, accounts, budgets) with its own rhythm and tone, and would raise the security bar for app lock, backups and folder sync. Shop prices are not personal finances: no account, balance or budget is involved. Chatelaine owns the shopping list because it knows the stock.

**Acceptance:** With Shopping on, putting an item on the shopping list shows how many are owned and where, and with the savings export on (R125) each receipt exports as store, date and total paid. With Shopping off, no shopping list or export appears. Chatelaine holds no budget or goal.

**Not:** Savings as a module inside Chatelaine: money is a different job, as Why says. The shopping list as a core feature: odd for someone who only wants to find where things are, such as important documents or rarely used small appliances.

**Since:** 2026-12-27 · owner · approved default

### D-R99 · Reminders

**Rule:** Chatelaine owns every reminder about its things. Each notification belongs to one or more modules and can be turned on only while all of them are on; the Inventory module's are always available (R97). Every notification is opt-in (R86): all are off until the user turns them on, also when their modules are switched on.

**Values:**

| Notification | Module |
|---|---|
| expiry: best-before dates (medication, food), months after opening (cosmetics) | Inventory |
| low stock | Pantry |
| add to the shopping list | Pantry and Shopping |
| usage rate rising or falling | Pantry |
| estimated run-out day approaching, for the items switched on (R148, R149) | Pantry |
| time to do the laundry | Wardrobe |
| running out of clean items of a kind, the rest being in the laundry | Wardrobe |
| usage rate: none, low, medium or high; rising or falling | Wardrobe |
| seasonal swap | Wardrobe |

**Acceptance:** With any of its modules off, a notification can neither be turned on nor arrive. The Inventory module's notifications can be turned on at any time.

**Not:** Leaving reminders to the owner's earlier app: every reminder about Chatelaine's things belongs to Chatelaine. Reminders that are not about a thing, such as paying a bill: not Chatelaine's.

**Since:** 2026-11-24 · owner · agreed rewording

## 11. Stages

### D-R100 · Stage plan

**Rule:** The work runs in the stages below, in the order of the table; for stages 3b to 7, R101 says why. Each stage ends with its done-when check and, from stage 2 on, a walk on a real device: the phone, and the Windows PC when the stage changes a Windows screen.

**Values:**

| Stage | Holds | Done when | Unlocks |
|---|---|---|---|
| 0 Foundations | the spec; purpose map scored on the axes of R91; screen-by-purpose decisions; seven reference apps, four walked on the Snapdragon 845 phone and three read from source; throwaway spike: open-vocabulary recognition timed against R65 on the target phones; Compose Multiplatform window running on Android and Windows (R102) | owner approves the spec and the purpose map's Inventory screens (R90); spike timings recorded (`docs/evidence/stage0-recognition.md`); KMP spike run recorded (`docs/evidence/stage0-kmp.md`) | — |
| 1 Data and safety | data model (items, places, tags with parents and kept-together, photos, states, custom fields, history); database; backup and export; change-file sync | round-trip tests: export → import, two-device sync with conflicts, a corrupted database is kept, not deleted | — |
| 2 Logging and tags | quick add by name; unplaced inbox; item editor; tags with parents; bulk tag add and remove through one selection toolbar; search including sub-tags, matching item and tag names as written, ignoring case; the look as theme tokens (R94); a minimal Settings: the sync folder, the backup folder with the daily backup, the app's language (R18) and the recovery note; each screen in a phone layout and a Windows layout (R14) | owner-approved screens built, each layout approved on its own; R05 passes; walked on the owner's phone and on the Windows PC | R05 |
| 3 Places and photos | place tree; camera (phone only, R21); item and place photos, also from the phone's gallery and from files on Windows (R41); typed-word deletes for places and tags (R152); devices named in history (R52); settled-area path; place contents view; in use / away (R30); the question whether a photo still shows its things (R31); move and bulk move; search matching every word in an item's name, tags or place path, ignoring case and accents, with the place on each result; the custom fields screen, fields on the Item and place pages (R43–R46), and the Inventory module's fields: expiry date, opened on, months after opening (R97); the trash for deleted items (R152) | R09 and R156 pass; the move part of R11 passes; R44 passes for items and places | R09, R156 |
| 3b Clear-box surfaces | "Restore a backup…" always shown in Settings (R61), before the owner's real data goes in; photo browsing; the home-screen widget on the phone (R87); label PDF with a QR code, read by the app's own camera (R88); the PC's error log (R158) | R158, R88 and R157 pass; for a week the owner uses the widget, the labels and photo browsing, and says for each whether it stays, changes or goes | R157 |
| 4 Recognition | small open-vocabulary recognition model on phone and PC, for single things; a larger recogniser on the PC for crowded photos, its own and those synced from the phone, and its download screen; typing the same lines by hand (R79); logging that starts from a photo, named afterwards (R29); suggestions from photos; count; split a photo into items; bulk clear of suggestions; expiry dates read from labels (R109); proposals that sync between the devices (R42); the optional AI-service key (R78); recognised names in Italian and English | the phone rows of R65 are met on both target phones and its PC rows on the owner's PC; R06 passes on the phone, and R07 and R08 with the PC's answers; if no recogniser meets the phone rows, the stage closes as R65 says; R78 passes; R109 passes | R06, R07, R08 |
| 5 Suggestions and grouping | embedding model; personal nearest-neighbour layer; tag suggestions for new items; kept-together tags with home and away views; search across languages (R82); the Backup and restore screen, opened from Settings: export to a folder the user picks, roll back to a backup, and the restore that Settings already offers (R60, R61) | suggestions accepted or corrected in one tap; R11 passes fully; R82 passes | R11 |
| 6 Visual map | automatic stylised place map with rearrangeable blocks; filter search by house or floor; fallback results from other places | R10 passes | R10 |
| 7 Homepage | a small homepage for the Inventory module: the search bar, the Places and Tags cards and the object of the day (R84, R85, R87), with cards the user can change (R47) | the homepage is approved in its phone layout and its Windows layout, and the app opens on it; for a week the owner sees the object of the day and says whether it stays, changes or goes | — |
| 8 Voice | dictated logging in Italian and English on the phone (R21); speech model downloaded on first use (R19); splitting a list into items at pauses, commas and the words "and" and "e", with no language model | a dictated list of ten things becomes ten items | — |
| 9 Optional models | a larger recogniser for the phone, if one meets R65's phone rows and, within the same time, its crowded-boxes row (R76); labeller LLM, on the download screen of stage 4 | each optional model measurably improves a scenario, by a measure and a comparison agreed with the owner before it is tried | — |
| 10 Modules | the modules of R97, each designed with the owner first, and their screens confirmed in the purpose map (R90); each module's shortcut on the homepage (R84); the expiry views, expiring soon and the expiration timeline (R153); notifications by module, expiry included (R99); the price-comparison library (R119) and the savings export (R98) | each module passes its own scenarios, to be written with the owner; R114 and R115 pass | R114, R115 |
| 10b Refinement and release | both apps as installed builds (R155); everything still open in `docs/design-register.md`: the lists "After v1", "Sync (design pass)", "Refinement pass (after v1)" and "Before release", and what earlier stages left there; a second folder-sync tool (R57); a run on an Android 13 device (R13, R102); the full palettes (R94) | every entry in the register is done, or dropped by the owner; R155 passes; the release builds of both apps are walked on the phone and on the Windows PC | — |
| 11 Later | lending; app lock; NFC; lock-screen surface; rediscover prompt; free-drawing map editor; F-Droid build | each gets its own decision first | — |

**Evidence:** Stage 0 closed 2026-11-25, when the owner approved the purpose map's Inventory screens; the small language model was not timed on the target phones, which moves to stage 9. Stage 1 closed 2026-11-26: `StageGateTest` passes its three round trips (export → import, two-device sync with conflicts, a corrupted database kept), and the two-device run on real devices converged (`docs/evidence/stage1-sync.md`). Open design questions from it are in `docs/design-register.md`. Stage 2 closed 2026-12-07: R05 passes, the phone and Windows walks are done, a restore was run through the phone's own picker, and every built screen is approved for v1 (`docs/evidence/stage2-walk.md`). Stage 3 is open: R09, R156, the move part of R11, and R44 for items and places pass in tests, and its walks and the approval of its screens are not done (`docs/evidence/stage3-walk.md`).

**Acceptance:** Each stage closes only when all of these hold. Its done-when holds. Every rule its Holds cell names passes its Acceptance for the part built, or the owner accepts, one by one, what its Evidence says is not met or not checked. Every screen the stage built or changed is approved by the owner in its phone layout and its Windows layout (R93). From stage 2 on, a walk on a real device is done: the phone, and the Windows PC when the stage changes a Windows screen.

**Since:** 2026-12-27 · owner · approved default

### D-R101 · Order of stages 3b to 7

**Rule:** After stage 3 come the clear-box surfaces (stage 3b), recognition (stage 4), suggestions (stage 5), the visual map (stage 6) and the homepage (stage 7). The owner may reorder stages 3b to 6: none of them depends on the others. The homepage stays after the map (R84).

**Why:** Reminding without a search is the first goal (R02), and the widget, the photos and the labels need only the places and photos of stage 3. Recognition comes next: R06, R07 and R08 are daily during the first big tidy (R04), the app's first heavy use, while the map is reached through places that already exist from stage 3. The homepage comes after the map, which its Places card opens (R84).

**Acceptance:** none: an ordering choice.

**Since:** 2026-12-27 · owner · approved default

### O-R102 · Stage 0 spikes

**Rule:** Stage 0 reviews the sync of the earlier app in place of a change-file-sync spike; the review was done on 2026-10-28 (R58). The KMP spike stays and proves a Compose Multiplatform window running on Android, at minSdk 33 (R13), and on Windows. The model spike also stays, on the target phones of R65.

**Why:** The review found the earlier app has no Compose and no runnable Windows app.

**Evidence:** Stage 0 KMP spike, 2026-11-23 (`docs/evidence/stage0-kmp.md`): one shared screen ran on Windows and on Android at API 36 and API 34, from a build with minSdk 33. Not checked: an API 33 device.

**Acceptance:** A Compose Multiplatform window runs on Android and on Windows, and the spike timings are recorded, as stage 0 requires (R100).

**Not:** Replacing the KMP spike with the review as well, as first planned: the earlier app has no Compose and no runnable Windows app.

**Since:** 2026-11-23 · owner · own words

## 12. Test plan

### O-R65 · Recognition pass bar

**Rule:** Recognition passes when, with no online AI service (R78), the phone rows below hold on both target phones, a Snapdragon 888 flagship and a Snapdragon 695 budget phone, and the PC rows hold on the owner's PC (R20). Of the two phones, the slower one sets the bar. It is measured on photos taken for the purpose and kept out of the repository, on which no setting or instruction was adjusted: at least 10 of single things and 5 of crowded boxes, some in dim light. The 20 photos of stage 0 serve for choosing and adjusting. If no recogniser meets the phone rows in stage 4's timed round, the stage closes on the PC rows, with R06 passing on the PC's answers. Until one meets them, the phone app ships without a small recogniser (R19, R62) and suggests no names of its own. The owner marks the answers with the interface in Italian; for a recogniser with a fixed list of names, the English side is checked as a list.

**Why:** About 10 s is the longest wait the owner accepts standing at a drawer; a PC working through synced photos keeps nobody waiting. A third of the things found is where correcting starts to beat typing, as long as few lines are wrong: in stage 0 a pair on the phone found 26% with 60% of its lines wrong, and correcting that would cost more than it saves. The owner may revise the numbers.

**Values:**

| Measure | Device | Bar |
|---|---|---|
| Time | phone | at most about 10 s per photo |
| Stability | phone and PC | no crash or overheating across the set |
| Single objects (R06) | phone | the right name among the first three suggestions in at least 4 of 5 photos |
| Crowded boxes (R08) | PC | over the crowded photos taken together, at least a third of the things found and at most 1 line in 10 wrong, scored as R66 says; no time limit, since the photos wait in a queue (R70) |

**Evidence:** Stage 0 spike, 2026-10-28 to 2026-10-30 (`docs/evidence/stage0-recognition.md`): by the owner's blind marks no offline recogniser met the bar as it was then, asked of the phones alone. The best pair that fits them named 6 of 10 single things and got 60% of a drawer's lines wrong. Qwen3-VL-8B on a PC named 9 of 10 and got 5% wrong on the lines that were compared; it failed on 1 drawer of 10 (a repeat loop, which R74 cuts), and its extra lines, about 2 a drawer, and the share of the things it found were not scored, so whether it passes the PC row is not known yet. The cloud models with the tightened instructions cleared its two naming rows widely on the 16 photos they were given; their time per photo and their stability were not recorded.

**Acceptance:** The phone rows are met on both target phones and the PC rows on the owner's PC, as stage 4's gate requires (R100).

**Not:** The Snapdragon 845 phone, the first target: too old for this project. Crowded boxes asked of the phones, the first bar: in stage 0 the best pair that fits them found 26% of the things, with 60% of its lines wrong. An online AI service counted towards the bar: every job works with no network (R15).

**Since:** 2026-12-27 · owner · approved default

### O-R66 · Scoring crowded answers

**Rule:** Against R65's bar, every line of an answer counts, once R74 has cut its repeated lines and capped it: the share of the photo's things it names right, and the share of its lines that are wrong. The photo's things are those on its answer sheet, which the owner has checked. Only when recognisers are compared with each other is each answer scored on as many lines as the shortest answer for that photo, and that score is never used for the bar.

**Why:** The bar must give a recogniser the same score whatever it is compared with. In a comparison, extra lines are extra reading.

**Evidence:** The comparison was used for the shares of right lines in `docs/evidence/stage0-recognition.md`. Not checked: no recogniser has been scored against the bar as it reads since 2026-12-27.

**Acceptance:** none: a scoring practice; R65 carries the check.

**Since:** 2026-12-27 · owner · approved default

## Acceptance list

- R03 · Anti-goals: Reading every screen's text and every notification finds no streak, guilt or nagging wording. A fresh install sends no reminder the user did not turn on. A later model run never overwrites a correction. Stage 1's round-trip tests pass. No source file uses a Material component, and CI checks it. On each stage's walk the owner says of every new or changed screen whether it feels busy; a yes keeps the stage open until the screen is changed.
- R05 · Project from a tag: The steps succeed end to end, as stage 2's gate requires (R100).
- R06 · Photo with suggestions: The steps succeed end to end, as stage 4's gate requires (R100).
- R07 · Bulk clear: The steps succeed end to end, as stage 4's gate requires (R100).
- R08 · Box split into items: The steps succeed end to end, as stage 4's gate requires (R100).
- R09 · Before buying: The steps succeed end to end, as stage 3's gate requires (R100).
- R10 · Visual place map and filtered search: The steps succeed end to end, as stage 6's gate requires (R100).
- R11 · Seasonal swap: The move part succeeds at stage 3 and the whole scenario at stage 5, as those stages' gates require (R100).
- R156 · Find by name: The steps succeed end to end, as stage 3's gate requires (R100).
- R157 · Reminded without searching: At the end of the week that stage 3b's gate asks for (R100), the owner names at least one such thing.
- R114 · Cheapest pack under a tag: The three packs appear in that order with those prices per kg, as stage 10's gate requires (R100).
- R115 · Cheaper than the saved price: After the purchase the cookies rank by 1,29 € (2,15 €/kg), 1,59 € stays in the price history, and the receipt's savings export counts 1,29 €, as stage 10's gate requires (R100).
- R13 · Framework and targets: A Compose Multiplatform window runs on Android and on Windows, as stage 0 holds (R100, R102).
- R14 · Shared code: Platform source sets (for example `androidMain` and `desktopMain`, but not `jvmCommon`, which both platforms share) hold code only for the kinds the Rule names. Everything else, view state, theme and components included, is in common code.
- R15 · Offline first: Until the first optional use above ships, the phone app asks Android for no internet permission, and CI checks its release manifest on every build. From then on, with the optional network uses off, a network capture over a full run of the scenarios built by then, on the phone and on Windows, shows no request at all.
- R16 · No Google services: On every build, the core module's resolved dependencies hold no `com.google.android.gms` or `com.google.firebase` artifact, and the Android manifest sets `allowBackup="false"` with cloud-backup rules that exclude every domain, and the Android build turns `dependenciesInfo` off.
- R18 · Languages: Switching the language in Settings changes every open screen at once, whatever the phone's language, and a change made in Android's own language setting for the app does the same. Each stage's walk goes through its new and changed screens once in Italian, with nothing cut off and no English left. A dictated list of ten things becomes ten items, in Italian and in English, as stage 8's gate requires (R100).
- R21 · Desk companion: The Windows build has no camera capture, no dictation entry and no tick on a shopping list or a store list, and adds a photo from a file to an item or a place. Recognition on photos, bulk editing, the place map, label printing and backup all work there.
- R155 · Installed apps: The installer puts Chatelaine in the Windows Start menu, and it opens from there with its own copy of Java and no developer command. On both devices, a build with a higher version number installs over the first, and every item, photo and setting is still there. A backup of the phone's test build, restored in the signed one, brings back every item and photo. CI builds the phone's release app without the key.
- R22 · Publishing rules: On every PC that commits, the check's hooks are installed and the private word list is in place; without the list the check fails there instead of passing. It reports no finding before each commit and push, and in CI, which has no list and checks patterns only. A read of the new text finds none of the kinds above.
- R23 · Borrowing code: A script, run in CI beside the publish check, finds that every file `THIRD_PARTY.md` lists exists and that no source file holds another project's copyright or licence notice, except Gradle's own start scripts (`gradlew`, `gradlew.bat`). Code taken from the earlier app gets its row in the same pull request, and the owner confirms before release that the list is complete.
- R25 · Item: An item saved with only a name is stored and found by search. Each field in its Values can be set and survives export and import.
- R26 · Quantity and counts: A line the recogniser gives with a plain number is suggested with that number, and a line it gives as "about N" is suggested as "about N"; both can be edited.
- R28 · Identical things: "Headphones ×3" is one item with a count of 3; splitting it makes three items of 1 with the same name, place, notes and tags, and Undo makes it one item of 3 again. At stage 4, R06 passes with the three headphones saved as one item with a count of three. Each item of a split keeps the custom fields and their values.
- R29 · Order of an item's facts: Each of the three paths (name only; photo first, then name; placed in a settled area) ends in a saved item: name only from stage 2, a settled area from stage 3, photo first from stage 4 (R100).
- R30 · Item states: An item can go unplaced, then placed, then in use / away, then placed again, and its state shows on its screen.
- R31 · Photo outdated flag: On an item with a photo, changing its count asks once; changing its name, notes, tags, fields or place does not. Adding an item to a place with a photo, or moving one into or out of it, from the item's page or in bulk from Search, asks about that place's photo. A second change in the same visit, a photo added in that visit and a photo already marked outdated bring no question. Answering that it is outdated raises the flag; a new photo, or “Still right” on the flag's line, clears it.
- R32 · Place tree: The tree house › floor › bedroom › chest of drawers › drawer › partition can be made, a drawer can sit directly in a room, two sites can exist, and a place cannot be moved inside itself or inside a place it holds. At stage 6, R10 passes with its map running from drawer partitions up to several houses.
- R111 · Items and places: No screen lets an item hold another item or a place, an item is never offered as a place to move things to, and an item saved inside a box is listed under that box, which is a place.
- R33 · Place details: A place takes tags, notes, a photo and a map position, and its size sets how it is drawn on the map.
- R34 · Tags: An item and a place can each carry two tags, and "red skirt" can sit inside "sewing". R05 passes.
- R35 · Tag tree: A second parent cannot be given to a tag, and no tag can sit inside its own sub-tag.
- R36 · Kept together: R11 passes fully, with the home and away views that stage 5 holds, as stage 5's gate requires (R100).
- R37 · Tag kinds: Each of the five kinds can be set on a tag and shows on it as an icon or a group heading. The user can rename, add and remove kinds.
- R38 · Default tag kinds: A fresh install offers exactly these five tag kinds.
- R39 · Suggested tags: R06 passes: the suggested tags the user keeps are saved with the item, and the deleted one is not.
- R40 · Editing suggestions: R07 and R08 pass: suggested tags are cleared in one action, and wrong items are corrected one at a time.
- R41 · Photos: A photo taken with the camera, one added from the phone's gallery and one added from a file on Windows each save on an item or on a place, as an upright JPEG at most 2048 px on its longest side with no EXIF block. A region marked on a place photo opens the item it points to.
- R42 · Proposals from a photo: From one photo, one proposal is accepted, one is corrected and one is discarded, and only the first two become items. R06, R07 and R08 pass, as stage 4's gate requires (R100). A drawer photographed on the phone and read on the PC shows its proposals on the phone after a sync, and one discarded on either device does not come back on the other. A photo added to a place only to keep it gets no proposals.
- R44 · Field types: A field of each type can be created on an item, a place and a wish, filled in, and survives export and import. A date saved as a month and year shows as a month and year. A renamed choice keeps its id. Ticking a wish as bought keeps its fields on the new item. A value of any type can be cleared. A web link opens in the browser, on the phone and on Windows. A date and a number show as the app's language writes them (31/03/2027 and 1,5 in Italian) and can be typed the same way.
- R45 · Field presets: With each module on, its presets appear on the items carrying the tag in their row or one of its sub-tags, on every item and wish, or can be added to single items and wishes, as the row says. The bag mark can be added to several wishes in one bulk edit and appears only on those. A renamed counting unit choice still counts stock as before, and the counting unit and laundry offer no choice to add or remove. A preset that a view of its module needs offers no delete while the module is on. The new-field picker offers brand, model and purchase date, and none is on an item until the user adds it.
- R46 · Where a field attaches: A field attached to a tag appears on every item and place that carries the tag or one of its sub-tags, including those tagged later. A field added to one item or place appears only there. A preset for every item and wish appears on each while its module is on, and on none while it is off. A field taken off the one item or place it was added to no longer shows there, and Undo puts it back with its value.
- R47 · User-editable lists: The user can add, rename and remove tag kinds, homepage cards and widget content, and the change shows at once.
- R152 · Deleting items, places and tags: An item's or a wish's delete acts at once and offers Undo; every other delete asks before it acts, and that of a place, a site or a tag that holds or is used by anything cannot be confirmed until the word is typed; that of an empty or unused one asks for no word. Deleting a drawer moves its items and partitions into the chest of drawers that held it; deleting the tag "sewing" leaves "red skirt" under the parent of "sewing", or top-level, and its items keep their other tags; deleting an item moves it to the trash, from where it comes back whole for 30 days, and after that it is gone with its photos and list entries while its prices and receipts stay; a wish deleted from the wish list goes to the trash and comes back to the wish list; deleting a site leaves the items directly in it unplaced, and its places at the top level with what they hold; deleting "consumable" warns first, and its items' minimum stock is hidden, not deleted. With a sync folder, an item restored on one device on day 29 is still there on both when the other device first syncs on day 31; one that nobody restored shows nowhere after day 30, and goes with its photos and list entries from day 37.
- R48 · Local database: Each device opens its own database with the network off.
- R49 · Database library: The shared data module builds with Room KMP for Android and for the desktop JVM, and stage 1's round-trip tests pass on both (R100).
- R50 · A database that fails to open: In stage 1's round-trip tests, a corrupted database is kept, not deleted (R100).
- R51 · Folder sync: Two-device sync with conflicts passes stage 1's round-trip tests (R100).
- R52 · Record ids and history: Every record has a unique id. A saved change to a field the table names adds one entry to this device's own history, the last 50 per field are kept, and none reaches the other device; a value a merge replaced is in history (R54). Each entry says which device it came from: on the phone "This phone" or "Windows PC", on Windows "This PC" or "Phone".
- R53 · No shared database file: After any stage 1 sync test, the sync folder holds no database file.
- R54 · Conflicting edits: In stage 1's two-device sync test with conflicts (R100), the later edit wins and the overwritten value can be restored from history. A change stamped two days ahead of this device's clock is not applied and Settings says so; once the clock is right, the next sync applies it.
- R55 · Sync groups: When the two devices edit different fields of one item at the same time, both edits survive. The losing value of a same-field conflict is in history.
- R56 · Photos in the sync folder: After a sync, each photo is in the folder as a file named by its content hash, and the other device shows it.
- R57 · Any folder-sync tool: Stage 1's sync test passes with Syncthing (Syncthing-Fork on the phone), and the app has no code specific to one sync tool beyond the conflict-copy patterns. Before release, the test passes once with a second folder-sync tool.
- R59 · Sync lessons from the earlier app: One test per lesson: a replayed old version is ignored; the device-id file is excluded from Android's device-to-device transfer; export reads the outbox; an older copy of a purged row never brings it back, while an edit made after the purge does; a recovered database takes a new device id and gets its old items back from its old id's files.
- R60 · Backup and export: Export → import passes stage 1's round-trip tests (R100); an eighth daily backup leaves seven; a day on which nothing changed makes no backup. On the phone and on Windows, the user can export to a folder they pick at any time.
- R61 · Restoring a backup: Restoring a backup on one device keeps every edit made after the backup, on both devices. Rolling back is a separate action that adds a history entry, and the values it replaced stay in history, from where an item's can be restored (R54). On a new install with no sync folder, a backup picked in Settings brings back its items, places, tags, fields and photos. A place deleted after the backup stays deleted after a restore and after a roll back on the same device.
- R158 · Error log: A sync folder that is gone, a backup that cannot be written and a crash each leave a line that names the cause. A search of the log for the names of the items on the device finds none. Neither the sync folder nor a backup holds the log.
- R62 · Image recognition: As stage 4's gate requires (R100), R65's phone rows are met on both target phones and its PC rows on the owner's PC, and R06, R07 and R08 pass. With no answer from a recogniser, the same photo is logged by typing its lines.
- R63 · Model roles: The recognisers meet R65, as stage 4's gate requires, and each other optional model measurably improves a scenario, as stage 9's gate requires (R100).
- R64 · Models on device: With the network off, every installed model runs. No model above the base set is in the app's download.
- R67 · Optional language model: The model measurably improves a scenario, as stage 9's gate requires (R100).
- R68 · Open-vocabulary recogniser: R06 passes: the recogniser names the headphones. A name it did not have, such as "seam ripper", is proposed for a photo of that thing once an update adds it, with no new training.
- R69 · Recognition as a hint: R08 passes. A proposal not yet accepted shows in no search and no count, and as an item nowhere. A later run on the same photo changes nothing the user saved or corrected.
- R70 · Model cooperation: Suggestions are accepted or corrected in one tap, as stage 5's gate requires (R100). When two sources disagree, both candidates show.
- R71 · Personal learning: As stage 5's gate requires (R100), suggestions are accepted or corrected in one tap, and R11 passes fully. After three kinds of thread are tagged "sewing", a fourth is offered "sewing".
- R72 · Model licences: Every adopted model is listed in `THIRD_PARTY.md` with its source, version and licence, and each licence is a free one that allows redistribution with a GPL app.
- R73 · Recognition instructions: The instructions the app sends to each recogniser are its current text in `docs/recognition-instructions.md`, which also keeps the text used in stage 0.
- R74 · Repeated lines: An answer that repeats a line shows it once. An answer longer than 15 lines shows 15.
- R78 · AI-service key: With the key off, no photo is sent to any service. With it on, adding a photo sends nothing; asking for recognition sends that photo once, with the tightened instructions, and the answer comes back as proposals. The key is in no sync file, backup or export. With no network, the same photo is logged by typing, and one line says why.
- R79 · Correction-first logging form: On the built form, on the owner's phone, logging a drawer by correcting the recogniser's answer, missing lines included, takes less time and fewer taps than typing every line by hand. It is checked on a typical drawer (10 lines: 8 right, 1.5 close, 0.5 wrong) and on one of R65's crowded photos as the adopted recogniser answers it, and the owner's tap check confirms both.
- R80 · Lump, then refine: On an open line, the owner's example takes four edits and a save, each one action. R79 counts the taps.
- R81 · What search matches: With "red skirt" inside "sewing", a search for "sewing" finds the items tagged only "red skirt". "Café cups" in the kitchen is found by "cafe kitchen" and not by "cafe bathroom". Typing "cafe" in a tag or place picker lists a name written "Café". An item with "Acme" only in its Brand field is found by "acme", below the items with "Acme" in their name, and its row says Brand. With "christmas" on a box, a search for "christmas" finds the items in the box. With nothing named "scarpa", a search for "scarpa" finds "Scarpe invernali", and "cavo" finds "Cavi".
- R82 · Search across languages: With the interface in English, "cucito" finds items tagged "sewing", and the reverse works in Italian, as stage 5's gate requires (R100). Switching the language changes the built-in kind names but not the user's tags.
- R83 · Visual place map: R10 passes, as stage 6's gate requires (R100). A new place appears on the map with no drawing step, and a moved block stays where it was put after a restart.
- R85 · Tag card: With "red skirt" inside "sewing", the tag card shows "sewing" and not "red skirt".
- R86 · No push by default: A fresh install with default settings sends no notification during a week of use, shows no offer, and asks only about something the user has just done.
- R87 · Clear-box surfaces: For a week the owner uses the widget, the labels and photo browsing, and says for each whether it stays, changes or goes, as stage 3b's gate requires; the object of the day is judged the same way at stage 7 (R100).
- R88 · Labels: A printed label scanned on the phone in flight mode opens its place, also after the place was renamed or moved; a place with no photos prints its name, the date and its code. The owner uses the labels for a week, as stage 3b's gate requires (R100).
- R89 · Windows widget: The Windows build has no widget, tray icon or startup window.
- R90 · Purpose map: The owner approves the spec and the purpose map's Inventory screens, as stage 0's gate requires (R100); each other module's screens are confirmed when that module is designed (R97, stage 10).
- R91 · Scoring axes: Scored as controls, every reference app's total is below the chosen map's. The axes and their constants are fixed before a map is scored: when a control reaches the chosen map's total, the map is changed, or the owner approves it with that result written beside it, and the axes change only before the next scoring. Once every screen a scenario's run uses is built, the scenario takes no more taps on the stage's walk than its run has steps, a repeated action counted once (`docs/purpose-map/maps/cand-purpose.json`), or the screen or the map is changed; until then the walk only notes the count.
- R93 · Screens before building: Every screen built is approved by the owner, in its phone layout and its Windows layout, before the stage that built it closes (R100).
- R96 · Consistent elements: Run on every screen's render, the look-alike check finds no two elements with different purposes that look alike, except pairs a screen's design record accepts as inherent, and the size check finds same-purpose elements the same size across phases and across the screens of one platform, except outliers a design record accepts. A screen built from a brief (R93) has no render: its sizes are held by the size tests, and look-alikes are looked for on the stage's walk.
- R154 · Accessibility: Tests check the contrast of the colours the screens use together, that the focus stays inside an open question or sheet, that the phone's targets are at least 40 dp, and each screen in Italian at twice the text size. From stage 3 on, each stage's walk goes through its new and changed screens in Italian at twice the text size and with TalkBack on the phone, and with the keyboard alone on Windows. A fault found is fixed before the stage closes, or the owner accepts it in the screen's design record.
- R97 · Modules: Each module passes its own scenarios, written with the owner, as stage 10's gate requires (R100).
- R151 · Module tags: Turning Pantry on for the first time, with the interface in English, creates the tag "consumable"; an item tagged only "soap", inside "consumable", is a Pantry item with Pantry's presets. After the tag is renamed, the item keeps them. Turning Pantry off hides its counting unit and minimum stock, and turning it on again shows their earlier values. Wardrobe behaves the same with "wearable". After the tag is deleted (R152), turning its module off and on makes it again, with no item on it; an item given the tag shows its earlier values.
- R112 · Shopping module: With Shopping on and Pantry off, a non-consumable thing can be put on the list as a wish (R117) and ticked as bought. With Pantry on, a low-stock item shows as a suggestion and joins the list only after one tap. With Shopping off, no list, price book, comparison or savings export appears.
- R113 · Export per receipt: A receipt of five items exports one row with the store, the date, the total paid and five lines, and no line is exported as an expense of its own. With the savings export off, ticking items as bought exports nothing, and turning it on later sends none of those receipts.
- R122 · Savings categories: Every line carries its category's id and name in the receipt file (R123, R126); after a category is renamed in Chatelaine, the next receipt file carries the same category id with the new name; Chatelaine reads nothing from the savings app.
- R123 · Receipt file: An exported receipt file is named `chatelaine-receipt-<receiptId>.json`, parses as UTF-8 JSON holding every key above and no tags, its `totalPaid` equals the sum of its lines' `pricePaid`, a line with no pack has no `pack` key, and the receipt's `receiptId` is the one in the file's name. While a file is being written, the folder holds no file of it under a name ending in `.json`. The example file above meets every check in this paragraph.
- R124 · What makes a receipt: Two closes at one store on one day give two receipts with different ids; with no close and no tick at another store in between, the items ticked at one store on one day make one receipt; ticking an item at a second store starts a new receipt; a closed receipt takes no further tick and offers no untick (R138); ticking a pack with no price at that store asks for the price paid before it is ticked.
- R125 · Item category: With Shopping on and the savings export off, no category field appears, anything can go on the shopping list, and nothing is exported. With it on, an item or a wish can be given one category, and ticking a wish as bought keeps its category on the new item.
- R126 · No category, no shopping list: With the savings export on, adding a wish with no category to the shopping list asks for a category first; a low-stock item with no category shows flagged and joins the list only after it is given one from the flag; a finished consumable with no category is on the list, flagged, and cannot be ticked as bought until it has one; turning the export on with uncategorised entries already on the list flags them, and they cannot be ticked as bought until each has a category; a receipt that closes at the end of the day with an uncategorised line shows flagged, and is written once that line is given a category; every exported line carries a category.
- R128 · Savings export prompt: The first entry on either list shows the prompt once; accepting it turns the savings export on and opens the category list; on the phone it asks for the receipt folder first (R139), and with no folder chosen the export stays off; on the PC, which writes no receipts (R140), it asks for no folder; after it is dismissed, later entries show no prompt and no receipt is sent; the export can be turned on from the Shopping settings at any time.
- R127 · Store lists: Making a store list for store A opens the multi-select edit mode with the shopping-list entries that store carries pre-selected; selecting or unselecting several entries at once and confirming gives a list of exactly those. It offers only the products R129 allows, and its ticks record store A; a tick on the shopping list asks for the store. A store list made a day ahead and not used is still there, not archived. After a receipt the list takes a second receipt the same day, is archived at the end of that day with its unticked entries still on the shopping list, and is deleted 30 days later while its receipts and prices remain.
- R129 · Carried by a store: Making a store list for store A offers only the products with a price at A or marked as carried there. Searching the list for a product with no information for A and adding it marks it as carried at A, and the next store list for A offers it.
- R130 · One product on several store lists: With cookies on the lists of stores A and B, ticking them on A's list warns first, and once the warning is dismissed they leave the shopping list and B's list, but stay on a pinned list that holds them. With a lower price per unit at B, the warning is flagged and names B, with no amount. Cookies ticked on the shopping list at store A show as ticked on A's list too, and unticking them before the receipt closes puts everything back.
- R131 · Pinned store lists: After a pinned weekly list produces a receipt, its bought entries are unticked and still on it, nothing else changes, and it is not archived at the end of the day. Opened on a later day, it shows its entries pre-selected in edit mode until they are confirmed; opened again after that, or later on the day of the receipt, it is ready to tick; an entry added and confirmed stays for the next run, one unselected for a run is back, pre-selected, at the next, and a removed one is gone.
- R132 · Quick comparison from a list entry: Opening cookies Q 600 g on store A's list shows their price per kg at every store with a price, cheapest first.
- R134 · Products and packs: With Pantry off, the items "cookies Q" and "cookies S", both tagged "cookies", hold the three packs of R114 in the price book, and selecting the tag ranks them as R114 states. Bananas recorded at 2,09 €/kg at Supermarket A are held as that price per kg, with no pack; batteries sold singly at 2,99 € are held as that price each, with no pack.
- R144 · Price per unit: Under "cookies", cookies Q 600 g at 1,59 €, cookies S 1 kg at 2,99 € and a box of 20 cookies with no weight at 1,80 € show those prices, with 2,65 €/kg and 2,99 €/kg on the right, ranked in that order, and the box below them with no price per unit; once the box's weight is added as 250 g, it ranks third at 7,20 €/kg. The unit is €/kg because most of the rows have a weight; with one row by weight and one by pieces, it is €/kg too.
- R145 · Products sold by weight: With bananas at 2,09 €/kg at Supermarket A, typing 0,865 kg shows 1,81 €, which can be changed before the tick is confirmed; typing 1,81 € from the label instead gives a line of 1,81 € and 866 g. With 30% off marked, typing 1,27 € from the label gives 868 g, not 608 g. Typing 2,19 €/kg over the pre-filled price makes it the current price. Afterwards the price book holds no banana pack.
- R146 · Bag at the tick: Marked bananas ticked at 1,81 € with a 0,02 € bag give a line of 1,83 €, and the price book still holds 2,09 €/kg; an unmarked product offers no bag.
- R135 · Discounts when ticking: Three packs at 1,59 € ticked under "3 x 2" give a line of 3,18 €, record a "3 x 2" promotion, and leave 1,59 € as the current price; four packs under "3 x 2" give a line of 4,77 €; three packs at 1,99 € with 25% off give a line of 4,48 €; typing 1,29 € unmarked makes 1,29 € the current price.
- R136 · Discount on a whole receipt: Each row's receipt, closed with its discount, exports the lines and total in its last two columns, and no pack's current price changes.
- R137 · Shopping list and store lists: Each row's action has its effect and no other; opening a store list shows its entries ready to tick, and editing starts only from the edit action or when a pinned list starts a new run (R131).
- R138 · Unticking: Ticking a wish and unticking it before the receipt closes leaves no item, no new price and the wish back on every list it was on; a closed receipt offers no untick; unticking the first item at store B leaves the receipt it ended at store A closed.
- R139 · Receipt delivery: Closing a receipt writes one file to the chosen folder; a receipt left open with the app closed overnight is written at the next start, dated the day of its ticks; with the folder missing, the closed receipt is kept, Shopping says so, and it is written at the next start once the folder is back.
- R140 · Receipts across devices: Ticks on the phone never join a receipt opened on another device, the Windows companion offers no tick, and a receipt left open on the phone overnight is closed and written by the phone, not by the PC.
- R141 · Stores: Renaming a store shows the new name on its lists and prices; deleting it after confirming removes its prices, marks and lists, and its earlier receipts, and one that was open there until the delete closed it, still show its name.
- R142 · Turning Shopping off: With a list, a price and an open receipt, turning Shopping off closes the receipt and hides all three; turning it on shows the list and the price unchanged and the receipt closed. Rice that had run out and was on the shopping list shows in Inventory at zero while Shopping is off, and is a wish on that list again once it is on.
- R117 · Wishes: Putting a kettle that is not in Inventory on the wish list creates a wish and no item; search and the object of the day do not show it; moving it to the shopping list and ticking it as bought creates the item, unplaced. Putting batteries that are in Inventory on the shopping list links to that item, and ticking 2 of them as bought raises its quantity by 2. R143's acceptance covers a finished consumable; one whose shelf was deleted meanwhile comes back in the place that held the shelf.
- R143 · Finished consumables: With Pantry and Shopping on, lowering rice, counted in grams, in its kitchen-shelf place from 250 g to 0 removes it from search and puts a wish for it on the shopping list; ticking 2 boxes of 1 kg as bought brings the rice back on the kitchen shelf with 2000 g (R147), its minimum stock and its usage-rate history, and with no expiry date or opened-on date from the finished pack. Lowering "headphones ×3" outside Pantry to 0 leaves an item at zero.
- R147 · Pantry counting unit: Each row's purchase, ticked as bought, adds the amount in its last column. Bananas bought as 4 last time show 4 at the tick, in a box that − and + change by one and that can be typed in. Cookies counted in packs at 3 drop to 2 with one − when a bag is finished. Stock in grams or millilitres shows no − or +.
- R148 · Estimated run-out: Rice at 1000 g, used at 100 g a day, shows an estimated run-out in 10 days. A 1,200 kg piece of cheese ticked on 1 November and finished on 7 December lasted 30 days per kg; the next piece, 0,800 kg, ticked on 10 December, shows an estimated run-out around 3 January. An item with no usage rate yet, or a first piece with none finished before it, shows no estimate. With Shopping off, a piece of cheese follows the first row. Bananas bought by weight and counted in pieces follow the first row: 6 left, eaten at 2 a day, show 3 days.
- R149 · Run-out notification per item: With the run-out notification turned on in the settings and no item switched on, none arrives. Selecting every item under "cleaning" and switching them on makes those items, and only those, notify.
- R150 · Run-out notification lead time: With the setting untouched, an item estimated to run out on 20 December notifies on 17 December; with the setting changed to 5, it notifies on 15 December.
- R118 · Shopping records in sync and backup: One record of each kind named in the rule, added on one device, appears on the other after a sync, and survives export and import. Turning Pantry on on one device turns it on on the other after a sync. After an item with a price and a past receipt is deleted for good, both are still on both devices and in a restored backup.
- R119 · Price-comparison library: The library's licence is GPL-3.0, and with the network off every price comparison works.
- R116 · Price paid in the savings export: Each row's purchase, ticked as bought, adds the amount in its last column to the receipt's exported total, and no export carries a difference or a saving as a separate amount.
- R121 · Showing the difference: Ticking an item as bought below or above its saved price shows no difference or saving at the tick step, and reading every Shopping screen's text finds none elsewhere.
- R109 · Expiry dates: A photo of a label in each format fills the right field, and each field can be typed or edited by hand. In the Italian interface a date shows as dd/mm/yyyy.
- R153 · Expiration timeline: Items expiring on 3 March 2027, in April 2027 (no day given) and 10 April 2027 list as 3 March, 10 April 2027, then April 2027; an item opened on 1 January with "12M" and an expiry date in 2028 lists at 1 January of the next year; an item past its date shows at the top, marked as expired; an item opened on 1 March with "12M" and no expiry date lists at 1 March of the next year; an item with no expiry date that is not opened, or has no months after opening, is not listed.
- R110 · Usage rate: An item's usage rate appears once its quantity (Pantry) has gone down or its last-worn date (Wardrobe) has changed, with no extra entry asked of the user. After a sync both devices show the same rate, and a restored backup brings it back.
- R98 · Savings app and the shopping list: With Shopping on, putting an item on the shopping list shows how many are owned and where, and with the savings export on (R125) each receipt exports as store, date and total paid. With Shopping off, no shopping list or export appears. Chatelaine holds no budget or goal.
- R99 · Reminders: With any of its modules off, a notification can neither be turned on nor arrive. The Inventory module's notifications can be turned on at any time.
- R100 · Stage plan: Each stage closes only when all of these hold. Its done-when holds. Every rule its Holds cell names passes its Acceptance for the part built, or the owner accepts, one by one, what its Evidence says is not met or not checked. Every screen the stage built or changed is approved by the owner in its phone layout and its Windows layout (R93). From stage 2 on, a walk on a real device is done: the phone, and the Windows PC when the stage changes a Windows screen.
- R102 · Stage 0 spikes: A Compose Multiplatform window runs on Android and on Windows, and the spike timings are recorded, as stage 0 requires (R100).
- R65 · Recognition pass bar: The phone rows are met on both target phones and the PC rows on the owner's PC, as stage 4's gate requires (R100).

## Out of scope

### O-R103 · Insurance records

**Rule:** Value, proof of purchase and serial numbers for insurance use are out of scope for v1. The prices kept are shop prices in the price book (R112) and the prices paid on receipts (R124), for comparing and for the savings-app bridge (R98).

**Why:** Value tracking is a different job.

**Acceptance:** none: a scope boundary.

**Since:** 2026-11-24 · owner · agreed rewording

### O-R104 · App lock

**Rule:** An app lock (biometric, PIN or password) is not in v1. The stage plan lists it for stage 11 (R100).

**Why:** One user, offline first, on a personal phone and PC: each device's own lock protects what is on it. The files in the sync folder (R58) and in the backup folder (R60) are not encrypted in v1, so they are only as safe as the devices that hold them and the tool that carries them.

**Acceptance:** none: a scope boundary; stage 11 gives it its own decision first.

**Since:** 2026-12-27 · owner · approved default

### O-R105 · Lending

**Rule:** Lending, recording who has a thing, comes in a later stage. The stage plan lists it for stage 11 (R100).

**Why:** Lending is not a daily job.

**Acceptance:** none: a scope boundary; stage 11 gives it its own decision first.

**Since:** 2026-11-22 · owner · own words

### O-R106 · Inventory import

**Rule:** v1 has no importer for inventory data kept elsewhere, such as in another app or a spreadsheet.

**Why:** There is no existing inventory data to import.

**Acceptance:** none: a scope boundary.

**Since:** 2026-12-27 · owner · approved default

### D-R107 · Low stock outside Pantry

**Rule:** Low-stock alerts outside the Pantry module (R97) are not in v1. Shopping lists live in the Shopping module (R112).

**Acceptance:** none: a scope boundary.

**Since:** 2026-11-23 · owner · agreed rewording

### O-R120 · Shopping notifications

**Rule:** The Shopping module has no notifications of its own in v1, such as a promotion ending or a shop's price dropping.

**Why:** Following shop prices would need crawling or scraping shop sites, and nothing records when a promotion ends (R135).

**Acceptance:** none: a scope boundary.

**Since:** 2026-12-27 · owner · approved default

### D-R133 · Aisles in store lists

**Rule:** Grouping a store list (R127) by aisle, like a place map of the store, is not in v1.

**Why:** A store map is a design job of its own, like the place map (R10), and pays off only once store lists are in regular use.

**Acceptance:** none: a scope boundary.

**Since:** 2026-11-24 · owner · agreed rewording
