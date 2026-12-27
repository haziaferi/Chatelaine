# Design register

Open questions found while building, each waiting for the stage or design pass that decides it (the owner decides;
reviews only log them). Remove an entry once it is decided, and record the decision where it belongs: in SPEC.md for a
rule, in the code for anything else.

## Stage 3 (places, photos and fields)

- **A field value that does not read as its type (P10, PR 61 gap check).** "lots" typed into a number field, or a
  date that is not one, is put back without a word, on the Item and Place pages alike. Whether it says why (as a
  blank name does) was drawn in neither round B nor round C: for the refinement pass.
- **Placed, its place not here yet (PR 61 gap check).** An item whose place has not arrived from the other device
  reads "Not placed" with "Place it…" until it does. Whether to say "Its place is on its way" instead is for the
  refinement pass.
- **An "outdated" answer that arrives after a newer photo** (stage 3 gate review). Add a photo on one device before
  the other's "It's outdated" has synced, and the line shows although the photo is newer; "Still right" clears it.
  Writing the flag with every photo is not the answer: it would count as an edit of the item and bring back one
  another device has purged (`FolderSyncTest.aPhotoWhoseItemWasPurgedIsDropped`). Comparing the answer's time with the
  newest photo's, on reading, would do it.
- **Photo files with no sync folder are never collected** (stage 3 gate review). `BlobSync` deletes the files nothing
  names, and it runs only with a sync folder: without one, the files of deleted and replaced photos stay on the
  device. A collector that needs no folder, before release.
- **A number's old unit** (stage 3 gate review). After a field's unit changes, values keep the unit they were typed
  with; leaving one unchanged shows the old unit still. Whether a change converts, relabels or asks is open.
- **A Place page whose save fails as it closes** (stage 3 gate review). The Item page keeps such a draft and Search says
  so; a place's goes with its page. The same holding for places, or one shared by both.
- **Failures not said at once** (fresh-eyes 139; owner, 2026-12-27: after stage 3's walks, with the Place page above).
  A change that fails on Tags, the Places list or the trash just as it is left shows only when that screen is opened
  again, and in the Places list and the trash only within ten seconds. When Add in a place's sheet, Move here or Delete
  photo fails, the sheet or the photo stays open and says nothing: the line is behind it, and shows once it is closed.
- **Texts cut at twice the text size** (R154; found 2026-12-27 by measuring every text of the screens in Italian). To
  mend with the accessibility work before stage 3 closes, or for the owner to accept in the screen's record:
  - the hints of Search and of a link field's list ("Cerca oggetti, posti…") and of Quick add ("Nome dell’oggetto"), on a narrow phone and on Windows;
  - a field's page: the hint "Aggiungi scelta" beside its button, on a 360 dp phone already at 1.3 times;
  - moving a place: in the list of places, one that cannot be picked loses its name to the reason beside it;
  - Windows, a field's pane: "Elimina campo…" and ✕ leave the title too little room.
- **What purged items leave behind** (stage 3 gate review). The values a merge replaced (`sync_lost`) stay in the
  database after their item is deleted for good; nothing shows them.
- **Rolling back, before its screen ships** (stage 3 gate review). A restore to an earlier moment can put an item back
  in the trash with its old date, and the next sync then deletes it for good. It should get a new date.

Decided in round C (2026-12-14, the owner's defaults): the camera, a photo opened full size and marking items on a
place's photo (`docs/design/camera.md`). Where "outdated" shows: a line under the photo with "New photo" and "Still
right" (decision 5); a thumbnail opens the photo full size (decision 4). Mark items moved under the photo on the
phone and into the command row on Windows (decision 7).

Decided in round B (2026-12-14, the owner's defaults): the trash (`docs/design/trash.md`: reached from Settings,
restore whole to its place or where its place's items went, empty asks first, no typed word); search over the place
path, every word anywhere in name, tags or path, case and accents ignored (`docs/design/search.md`, S4); fields
(`docs/design/fields.md`). Results stay one flat list: headings by place move to the refinement pass. Look-alikes
recorded, not open: the toolbar's three equal buttons; an open field's name in its row and its Name field (as the
Item page's); a query word matching the open item's path; the unit chip "months" beside "Months after opening".

Decided in round A (2026-12-12): "I moved it" with earlier places (`docs/design/item.md` P15). Two look-alikes are
recorded there, not open: "Add photo" and "Add field" beside "Add tag" (same verb, same meaning, as Tags' "Add items…"
and "Add a kind"), and the delete questions' "Type DELETE to go ahead." beside the Delete button (it has to name the
word). The item path's links and "Earlier values" are both plain text buttons; the checker tells them apart by
section (`data-ctx="path"`), not by look, which is accepted for v1. "A container's code opens it" moves to stage 3b,
with the labels.

Decided by the owner on 2026-12-11 (SPEC R31, R41, R52): own-edit history (what is recorded, one entry per save, 50
per field, not synced); the photo-outdated flag is asked after a saved change, never raised by itself; regions only on
a place's photo, for v1.

## After v1

- **Bringing existing items into a place** (owner, 2026-12-12). "Add items" and "Move items here" on the Place page,
  each opening a search picker. v1 does it from Search: select, then bulk move.

## Stage 4 (recognition and the logging form)

- **Models to try before stage 4 is planned.** On the PC: Qwen3-VL-4B and Qwen3.5-4B (Apache-2.0, about 3 to 3.5 GB
  each), each run over the stage 0 photos once with the unchanged instructions (R73) and once more with the names asked
  for in Italian, noting the time, the memory and whether the graphics card did the work. If one stays near
  Qwen3-VL-8B's marks, R63's Eyes (large) row names it. For the phone: SigLIP 2 Large (Apache-2.0) in place of Base as
  the naming half, first on the PC over the 10 photos of single things, with stage 0's detector. Only if it names 8 of
  10 is it converted with stage 0's 8-bit method and timed on both phones.
- **The guessed name inside the text field (maCat).** A proposal's name already in an editable field, so a correction
  is one tap; a candidate for the correction-first form (O-R79), weighed in its task model.
- **Frames drawn around several things in one photo (boxorg, maCat).** The user draws a frame per thing; each becomes
  a line, the crop kept as a rectangle over the original photo. A hand step, not a cut-out model, so R75 stands; for
  R08 when recognition misses.
- **Shoot first, name afterwards (maCat).** The camera stays open between shots during the first big tidy; the photos
  wait in the unplaced inbox to be named.
- **Session-first tag suggestions (boxorg).** Tags used earlier in this session first, then prefix matches, at most 12;
  a half-typed tag kept when the field loses focus. Weighed against R39 and stage 5's suggestions.
- **A logging draft that survives the app being closed (Onde Guardei).** Item page drafts live in memory for the
  session (`docs/design/item.md`); the photo logging form's draft, with its corrected lines, should survive Android
  closing the app mid-correction. Onde Guardei hit a race on its draft's temp file: write it whole, then rename.

## Stage 3b (clear-box surfaces)

- **Label sheet presets with printer calibration (HomeBox).** Sheet layouts by preset, with an x/y offset the user
  sets once for their printer (R88).
- **One widget kind per entry, each with its own "stale" flag (solyto).** For the home-screen widget (R87).
- **A container's code opens it (Prepper).** Nested containers inherit their parent's place; each place has its own
  code, printed on R88's labels.
- **App icon.** Neither app has its own icon: Android's launcher and the Windows window show the default ones. One
  drawing for both, picked by the owner, with Android's adaptive and single-colour forms; made in this stage.

The HomeBox and solyto entries are ideas only: their projects are AGPL-3.0, and every source is rewritten (R23) whether
or not R24 lists it.

## Stage 10 (modules)

- **Price book details (My Price Log).** When each price was last confirmed, with a one-tap confirm and undo; fresh,
  stale and old bands; a good/bad verdict only when enough stores have recent prices; a loyalty discount per store
  (R132, R134, R135, R141, R144).
- **The count with more weight** (owner, 2026-12-06). Stage 2 shows an item's count in its row's meta line ("≈3",
  "×3"), as a v1 fix. For Pantry and Shopping the count is the point of the row: give it its own column at the row's end
  (Windows) or its own slot (phone), with units ("2 kg", "3 cans"), a "running low" level shown against it, and
  possibly − / + on the row for quick changes. Decide with the modules' data (units, levels), so the row is drawn once.
- **Expiry from shelf life (Prepper).** An expiry worked out from a product's shelf life and its packing or opening
  date, beside R109's label reading.
- **A module's tag after an older delete** (review, 2026-12-26). A device that has not met a tag's delete yet makes the
  tag as never written (`addModuleTag`), so the delete, when it arrives, takes the tag away again with what was tagged
  since. The ready-made fields had the same fault and no longer do. Nothing calls it before this stage. R151 makes the
  tag again after a delete, so the module's design has to make the new tag count as later than that delete (R54, R59).
- **More bought before the old one is finished** (fresh-eyes pass, 2026-12-26). Milk bought while a carton is still open
  only raises the quantity (R117), so the item keeps the old carton's expiry and opened-on dates. No rule says which
  date shows, or whether an item can have two.
- **A receipt open on a phone that is replaced** (fresh-eyes pass, 2026-12-26). A receipt belongs to the device it was
  opened on (R140); a new or recovered phone has a new device id, so nothing closes the old one's.
- **Where stores are managed (R141)** (fresh-eyes pass, 2026-12-26). R141 lets stores be added, renamed and deleted, but
  no record names a screen for it.
- **A tag that already has the module's name (R151).** The user has a top-level tag "consumable" before Pantry is
  turned on: whether Pantry uses it, which makes all its items Pantry items, or makes a second one.

## Sync (design pass)

- **Cycle reset.** A reset that breaks a parent cycle is stamped "now", so it can beat a later deliberate move that has
  not arrived yet. The move can be got back from history.
- **Delete during a move.** A delete and a move made at the same time leave the item unplaced, or the sub-tag at the
  top level, on both devices, instead of under the deleted place's parent.
- **Cycle repairs.** A repair's losing "parent: none" adds a history entry.
- **Local restores.** A local restore that closes a cycle stays until the next import.
- **Photo temp files.** A `blobs/.tmp-<hash>` with no whole file beside it is never cleared: it may be another device's
  write in progress. It can be left by a crash during the first upload of a photo that was deleted before the retry.
- **Stage 1's round trips on Android** (R49; fresh-eyes pass, 2026-12-26). Export and import, a two-device sync with
  conflicts, and a damaged database kept run in full on the desktop JVM; Android's own tests cover the damaged database
  and parts of the other two.
- **Another device's half-done swap.** `SafSyncFolder` finishes any `.tmp-old-<name>` it finds in a directory it
  reads, not only this device's; in a backup folder two devices write at once, it could finish another's swap early.
  The folder object does not know the device's tag, so it cannot tell them apart cheaply.
- **Retired device logs.** A recovered device takes a new id (R59); its old id's log stays in the folder, read as a
  peer's that no longer writes, and nothing clears it yet.

## Backup and restore screen (stage 5)

- **Roll back.** A roll back leaves one history entry per value, with no single undo. Settings leaves roll back to
  this screen (`docs/design/settings.md`).

## Refinement pass (after v1)

Stage 2's open questions, moved here when its gate closes; each screen's own list is in its design record ("For the
refinement pass": `docs/design/item.md`, `quick-add.md`, `settings.md`, `tags.md`).

- **Results under place headings (boxorg).** Search shows one flat list with the place on each row (round B, S5);
  grouping results by place stays an idea for later.
- **Sheet and toolbar rules (v1).** A tap on a sheet's dimmed backdrop closes it; when a toolbar action is destructive,
  it is drawn as secondary and the last non-destructive action is the primary; "›" now marks both "opens" (a row's
  end) and a sub-tag's path ("sewing › red skirt"): a later pass may pick another separator for the path.
- **Tags: a count line with nothing of its own.** A tag no item carries itself, with items through its sub-tags, reads
  "0 carry “sewing”, 2 more through its sub-tags" (`docs/design/tags.md`, `tagCount`). The design pass may want a
  wording without the 0, such as "2 carry “sewing” only through a sub-tag"; the Italian says that since 2026-12-26
  ("2 oggetti hanno «sewing» solo tramite una sub-etichetta").
- **Tags: "moves up too".** Two sub-tags of one name moving up together after a delete ("grey" and "Grey" under
  "wool", brought together by a sync): the question's clause for the one renamed now says "…; “Grey” becomes “Grey
  (wool)” because “grey” moves up too." (IT "…; «Grey» diventa «Grey (wool)», perché si sposta anche un’altra sub-etichetta «grey».";
  `deleteTagSubsRenamed`; the Italian is the owner's, 2026-12-27). The design pass confirms or rewords the English.
- **Tags: the up arrow's name.** On Windows `tags-back` reads "Back to Search"; `tag-up` (to the parent tag) still
  reads "Back" to a screen reader. The design pass may name it "Up to “sewing”".
- **Tags: a question changed by a sync.** A delete or remove-kind question a sync changed while it showed now updates
  in place, and a confirm the sync overtook is refused and shows the new text with no line saying why (owner default,
  2026-12-03, `docs/design/tags.md`, States). The design pass decides whether it should say so with a line, such as
  "This changed while you were looking."
- **Tags: the refused question blinks; Tags reads while the app is in the background** (Task 15's review, left for
  v1).
- **Search reads every item per query** (Task 2's review). Timed at the stage 2 gate (Task 18, on the phone): at
  1,000 items every read is under 50 ms; at 5,000, Search showing every item takes 201 ms and typing a tag name 117 ms,
  accepted by the owner for v1 (2026-12-06). For very large collections: load Search's list in pages (read and sort
  the ids, then each page's rows and tags as it scrolls into view).
- **A failed "Start backups" is silent** (Task 17, v1).
- **Kinds apart from tags** (owner, 2026-12-06). "Edit kinds" sits at the end of the Tags list, which makes one long
  page. Kinds could have a screen of their own, or a bottom sheet opened from the list, so tags and kinds are edited
  apart and neither list runs on.
- **Unsaved picks when the app closes.** "Add items…" asks before back or ✕ drops unsaved picks, but closing the
  Windows window, or the phone ending the app in the background, drops them without a question (v1). A later pass may
  ask on closing the window, or keep the picks as the Item page keeps its drafts.
- **One folder reached two ways.** The same storage through another Android provider (Downloads beside the device's
  storage), or on Windows under another spelling (a mapped drive and its network path, `subst`, a junction), is not
  seen as the sync folder (`docs/design/settings.md`, decision 12).
- **Sheets and side panels for the keyboard on Windows** (code review, 2026-12-07; narrowed 2026-12-25). A question now
  keeps Tab inside, and on the phone TalkBack finds nothing behind a question or a sheet. A Windows panel (Add tag,
  Move…, the kind picker) still lets Tab walk out to the page behind it. It will hold Tab, as a question does (R154),
  before stage 3 closes.
- **What survives Android ending the app** (code review, 2026-12-07). Drafts on the Item, Place and Fields pages are
  saved when the app goes to the background (not on a rotation, where the page stays); the open page, the query and a
  selection are not kept, and Quick add's typed name is not saved. A blank name or count is left unsaved as one being
  retyped, so a count emptied on purpose to mean "not counted" is lost if Android ends the app before the page closes. A
  photo, a folder or a backup picked while Android ended the app is dropped without a word, since nothing waits for the
  answer any more. No record says which of these should come back.
- **A failed or empty undo, said the same way everywhere** (code review, 2026-12-07). Undo of a removed tag deleted
  meanwhile ends quietly on Search and on the Item page; Quick add's Undo says nothing when its delete fails, where
  other screens show the failure line. One wording for "nothing to put back" and "could not undo" across screens.
- **The device's language changed while the app runs** (R18, code review). With Language on "as the device", the
  session keeps the language it started with until Android ends the process.
- **The restore picker's first folder, on the phone.** "Restore a backup…" opens the system picker wherever it was last
  (the backup folder in stage 2's phone restore, only because that folder had just been picked). Starting it in the
  backup folder, when one is set, saves a search after a recovery; the document picker takes an initial location. On
  Windows it does so since 2026-12-25.

- **A thing that becomes a place** (fresh-eyes pass, 2026-12-26). An empty gift box logged as an item (R111) that starts
  to hold things must be deleted and made again as a place. Rare; "Turn into a place" on the Item page would do it.
- **Earlier values of a place (R52, R54).** The app keeps the earlier values of a place's fields, and the name,
  parent and notes a sync replaced, but no page shows them. The Place page could get the Item page's "Earlier
  values".

## Before release

- **The installer and screen readers.** A packaged Windows app needs the `jdk.accessibility` module in its Java runtime,
  or no screen reader can read it (README, Java Access Bridge).
- **Full palettes.** The look is v1 (owner, 2026-11-30): look B with a sage accent, the system font. The owner settles
  full palettes, and any other refinement of the look, once the app is complete.
- **Second sync tool (R57).** Test a second folder-sync tool.
- **Oldest Android (R102).** Check on an API 33 device.
