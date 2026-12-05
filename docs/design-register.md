# Design register

Open questions found while building, each waiting for the stage or design pass that decides it (the owner decides;
reviews only log them). Remove an entry once it is decided, and record the decision where it belongs: in SPEC.md for a
rule, in the code for anything else.

## Stage 2 (first screens)

- **Italian placeholder at large text.** Search's placeholder "Trova oggetti o etichette" does not fit the phone's
  field at large font sizes (Task 9's device walk). A copy decision: a shorter wording, or a placeholder that may wrap.
- **Window icon.** The Windows app shows the default window icon (Task 9's walk); it needs the app's own.
- **Roll back.** A roll back leaves one history entry per value, with no single undo.
- **Sheet and toolbar rules (v1).** A tap on a sheet's dimmed backdrop closes it; when a toolbar action is destructive,
  it is drawn as secondary and the last non-destructive action is the primary; "›" now marks both "opens" (a row's
  end) and a sub-tag's path ("sewing › red skirt"): a later pass may pick another separator for the path.
- **Tags: a count line with nothing of its own.** A tag no item carries itself, with items through its sub-tags, reads
  "0 carry “sewing”, 2 more through its sub-tags" (`docs/design/tags.md`, `tagCount`). The design pass may want a
  wording without the 0, such as "2 through its sub-tags".
- **Tags: "moves up too".** Two sub-tags of one name moving up together after a delete ("grey" and "Grey" under
  "wool", brought together by a sync): the question's clause for the one renamed now says "…; “Grey” becomes “Grey
  (wool)” because “grey” moves up too." (IT "…; «Grey» diventa «Grey (wool)», perché sale anche «grey».";
  `deleteTagSubsRenamed`, provisional in both languages). The design pass confirms or rewords it.
- **Tags: Windows' two back arrows.** `tags-back` (to Search) and `tag-up` (to the parent tag) both read "Back" to a
  screen reader. The design pass may name them apart, such as "Back to Search" and "Up to “sewing”".
- **Tags: a question changed by a sync.** A delete or remove-kind question a sync changed while it showed now updates
  in place, and a confirm the sync overtook is refused and shows the new text with no line saying why (owner default,
  2026-12-03, `docs/design/tags.md`, States). The design pass decides whether it should say so with a line, such as
  "This changed while you were looking."

## Stage 3 (places, photos and fields)

- **Blocker: photos in memory.** Backup and restore hold every photo in memory (entries map, zip, SAF read-back).
  Stream them to a temp file before the camera arrives.
- **Fields.** `Fields.set` does not check that the field applies to its owner, or that link ids exist. Places have no
  `fieldsFor(place)`.

## Stage 4 (photos and the logging form)

- **Which edits mark a photo outdated (R31).** Rename, notes, quantity, away, split and field values raise the flag
  today; tags do not. Under one reading, any change to the item record counts, so tags should too. Under the other,
  only changes a photo would show count (quantity, split, a place's contents), so rename, notes and fields should not.
- **Regions on item photos.** Whether an item's photo may carry regions, as a place's can.

## Sync (design pass)

- **Cycle reset.** A reset that breaks a parent cycle is stamped "now", so it can beat a later deliberate move that has
  not arrived yet. The move can be got back from history.
- **Delete during a move.** A delete and a move made at the same time leave the item unplaced, or the sub-tag at the
  top level, on both devices, instead of under the deleted place's parent.
- **Cycle repairs.** A repair's losing "parent: none" adds a history entry.
- **Local restores.** A local restore that closes a cycle stays until the next import.
- **Photo temp files.** A `blobs/.tmp-<hash>` with no whole file beside it is never cleared: it may be another device's
  write in progress. It can be left by a crash during the first upload of a photo that was deleted before the retry.
- **History and backups.** History is not in backups.
- **Another device's half-done swap.** `SafSyncFolder` finishes any `.tmp-old-<name>` it finds in a directory it
  reads, not only this device's; in a backup folder two devices write at once, it could finish another's swap early.
  The folder object does not know the device's tag, so it cannot tell them apart cheaply.
- **Retired device logs.** A recovered device takes a new id (R59); its old id's log stays in the folder, read as a
  peer's that no longer writes, and nothing clears it yet.

## Before release

- **Full palettes.** The look is v1 (owner, 2026-11-30): look B with a sage accent, the system font. The owner settles
  full palettes, and any other refinement of the look, once the app is complete.
- **Second sync tool (R57).** Test a second folder-sync tool.
- **Oldest Android (R102).** Check on an API 33 device.
