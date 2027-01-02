# The camera, a photo opened, and marking items on a photo (R41)

**Status:** v1, provisional (owner, 2026-12-01: layout picks are quick fixes, refined afterwards). Round C of stage 3,
approved 2026-12-14 ("use the defaults for v1"): the camera on the phone only (R21: Windows adds photos from files,
never takes them); the photo view and marking on the phone and on Windows. Critiqued before review
(design-critique-plus, three independent passes), then checked for colour, type and layout. On the v1 look
(`docs/design/look.md`, `design/stage2/tokens.css`); no new token.

**Pages** (`design/stage3/`, sample data only): phone `camera-phone`, `camera-phone-review`, `camera-phone-denied`,
`photo-phone`, `photo-phone-delete`, `place-phone-marks`, `regions-phone`, `regions-phone-pick`, `regions-phone-new`,
`regions-phone-selected`; Windows `photo-windows`, `place-windows-marks`, `regions-windows` (and `-wide`),
`regions-windows-pick`, `regions-windows-selected`.

**Functions:** take a photo of an item or a place with the app's own camera (decisions of 2026-12-11: one camera,
CameraX); open a photo full size, delete it, see and clear its outdated mark (R31); mark items on a place's photo of a
settled area and open an item from its mark (R41, R29's settled-area path). The data layer is built: photos (Task 8),
the shrink (Task 9), regions (`Inventory.addRegion`, `itemAt`: the smallest frame under a tap wins).

## Decisions

| # | Decision | Answer |
|---|---|---|
| 1 | The camera | full screen, dark in both themes. ✕ and "Photo of Bleach" at the top; the shutter centred at the bottom; "Flash off" on its left (off each time it opens; a tap turns it on); "Gallery" on its right (Android's own picker). No zoom, no front camera in v1 |
| 2 | After the shot | the still with "Retake" (left) and "Use photo" (where the shutter was). Use photo shrinks it (upright, at most 2048 px, no EXIF), saves it and goes back to the item or place, which shows it; an outdated mark clears (R31). Turning the phone keeps the shot not yet used. The camera does not stay open for another shot (stage 4) |
| 3 | The camera not allowed | Android asks first; once refused, the camera opens on "The camera is off for Chatelaine" / "To take photos here, allow the camera in the phone’s settings. You can still add a photo from the gallery." with "Open settings" (the app's page in Android's settings) and "Add from gallery", at the bottom near the thumb. Never a crash |
| 4 | Opening a photo | a thumbnail (item) or the place's photo, tapped outside its frames, opens it full size, dark in both themes. An item's photos swipe (phone) or go with ← → (Windows), titled "Bleach · 1 of 2". On Windows two arrow buttons beside the title do the same, shown when there is more than one photo, each disabled at its end, with its key as the tooltip. "Delete photo…" asks "Delete this photo?" / "It goes from Cabinet under the sink for good, with its 3 marks. The items stay. This can’t be undone." Keep it (focused) / Delete photo; no typed word. Windows: over the window, as large as fits; Esc closes, Delete asks |
| 5 | How "outdated" shows | a line under the photo(s), on the page and in the full view, with an info edge and icon (`colour-info`, never alone): "Photo marked outdated. Take a new one when you can." with "New photo" and "Still right" (takes the mark off without a new photo; the photo question's own answer). Windows: "Replace it from a file when you can." with "Replace…". On a place (one photo) New photo and Replace… replace its photo; on an item (several) they add one (Windows: "Add a photo…", the file picker), and in the full view they replace the photo shown. Either way the flag clears (R31) |
| 6 | Marks on the Place page | thin frames without names over the 16:9 photo (the 4:3 photo cropped through its middle); a tap inside one opens its item, anywhere else the photo full size (which names them) |
| 7 | Where Mark items sits | phone: an outlined button under the photo (over its corner, as round A had it, it hides a mark); Windows: in the pane's command row, before Delete…, in view without scrolling. Replaces `place.md` decision 5's place for it |
| 8 | The marking screen | "Mark items": a one-line hint, the whole photo (not cropped), its frames with names, then "Marked (3)": each row opens its item, ✕ removes the mark with Undo ("Mark on Bleach removed · Undo"); "Not marked yet: Rubber gloves." names the place's items with no mark. A tap on a frame selects it (4 dp edge, a light fill, no handles until a frame can be resized; its row lit) with a bar: the name, Open, Remove mark. A mark saves when its item is picked; Back leaves |
| 9 | Picking the item | opens when the finger or mouse lets go of a new frame. Phone: a half sheet under the photo (no scrim over it), so the frame stays in view; Windows: in the side panel, holding Tab while it is open (2026-12-28). "Which item is this?": "Find an item", then "In this place", unmarked first, a marked one reading "marked once" (an item can have several marks); "Other items" from the search: marking one moves it here, with Undo; back on the place's page, the photo question asks about the place it left (`docs/design/search.md` S3), or at Search's foot when an item opened from the marks led there (Windows), never about the photo just marked on (R31; 2026-12-28, build). A name no item has offers "New item “Drain cleaner”" / "Made here, in Cabinet under the sink"; "Make and mark it" makes it in this place and marks it (R29's settled-area path). "Mark it" at the foot. When no item matches the typed name, "New item “…”" is picked by itself, and dropped again as soon as an item matches. The keyboard's Done (Enter on Windows, in the field or on the row picked) does what the button at the foot says |
| 10 | Marking on Windows | in the window's main area: the photo as large as fits, a `size-panel` side panel (hint, Marked list, the selected bar at its foot). Drag with the mouse; click selects, double-click opens; Delete removes the selected mark; Esc drops a frame being drawn, then closes the picker, then leaves |
| 11 | Words | as the Strings table |
| 12 | Two sizes of the marking screen (R96) | the Marked list's rows are 64 dp, as Places' rows are drawn (on 4 drawn pages; in the app Places' rows are a few dp lower); "Open" on the selected bar is `size-target` high, as every button, where the rows and frames that open an item too have their own heights (on 2 drawn pages) |

## Elements

| Test tag | Purpose | Phone token | Windows token |
|---|---|---|---|
| `camera-close`, `camera-title` | camera/close; whose photo | `size-target` square; type `title` | — |
| `camera-view` | the viewfinder | fills the space between bar and foot, dark | — |
| `camera-flash`, `camera-gallery` | camera/flash; photo/gallery | plain text buttons with icon, `size-target` high, type `action` | — |
| `camera-shutter` | camera/shoot (primary) | 72 dp ring, `colour-ink` | — |
| `camera-status` (2026-12-25) | what the camera is doing, over the foot of the picture, announced | type `body` on `colour-bg`, `radius-control` | — |
| `camera-still`, `camera-retake`, `camera-use` | the shot; camera/retake; camera/use ("Use photo", primary) | Retake as Flash; Use photo filled, `size-primary-min` wide, `size-target` high | — |
| `camera-denied-title`, `-body`, `-settings`, `-gallery` | the refused camera | type `title`/`body`; Open settings filled, Add from gallery outlined, full width | — |
| `photo-title`, `photo-back` / `photo-close`, `photo-view` | the photo full size | type `title`; back arrow | ✕ with Esc; the viewer inset `space-gutter` × 2 |
| `photo-previous`, `photo-next` (2026-12-30) | the photo before and the one after (decision 4) | — (a swipe) | icon buttons beside the title, off at their end; tooltips ← and → |
| `photo-region-N` | item/open on a named frame | frame: 2 dp white edge, 1 dp black inside and out, `radius-box`; name dark on white, type `meta-strong` | same |
| `photo-delete`, `photo-delete-*` | photo/delete and its question | the delete text button; the Item page's question | same |
| `photo-flag` (the full view), `item-flag`, `place-flag` (`-text`, `-new`, `-clear`) | the outdated line; photo/camera or photo/file; photo/clear-outdated | `size-rule-strong` left edge in `colour-info`, info icon, type `meta`; two outlined buttons | same, "Replace…" |
| `place-region-N` | item/open on the Place page's photo | frame as above, no name | same |
| `place-photo-mark` | place/photo-mark | outlined wide button under the photo | in the pane's command row |
| `regions-title`, `regions-back`, `regions-hint`, `regions-photo` | the marking screen | type `title`; hint type `meta` `colour-sub` | same, title "Mark items · Cabinet under the sink" |
| `region-N` (`-name`), new frame | region/select | as `photo-region-N`; selected 4 dp edge; a new frame dashed; no handles until a frame can be resized | same |
| `marked`, `marked-N`, `marked-N-remove`, `marked-unmarked` | the Marked list; item/open; region/remove | Places' rows; ✕ `size-target` square | same |
| `region-selected` (`-name`), `region-open`, `region-remove` | the selected bar | `colour-surface` bar at the screen's foot; Open outlined, Remove mark plain; the whole name shows; a button goes under it when it would leave the name less than 120 dp, more at a larger text size (2026-12-28) | at the side panel's foot |
| `region-removed-text`, `region-undo` | the undo bar | Search's undo bar | same, tooltip Ctrl+Z (2026-12-25) |
| `sheet-title`, `region-find`, `region-item-N`, `region-new`, `region-confirm` | the picker | a half sheet (52 % of the screen); Search's pick rows; Mark it filled at the foot | in the side panel |

## Strings

The Italian of every line here is in `docs/design/sentences.md`, which a test holds to the app.

| Key | English |
|---|---|
| `photoOf` | Photo of %s |
| `flashOff`, `flashOn` | Flash off · Flash on |
| `gallery` | Gallery |
| `retake`, `usePhoto` | Retake · Use photo |
| `takingPhoto`, `savingPhoto` (2026-12-25) | Taking the photo… · Saving the photo… |
| `cameraOffTitle`, `cameraOffBody` | The camera is off for Chatelaine · To take photos here, allow the camera in the phone’s settings. You can still add a photo from the gallery. |
| `openSettings` | Open settings |
| `photoCount` | %1$s · %2$d of %3$d |
| `previousPhoto`, `nextPhoto`, `keyLeft`, `keyRight` (2026-12-30) | Previous photo · Next photo · ← · → |
| `deletePhotoAction`, `deletePhotoTitle`, `deletePhotoBody`, `deletePhoto` | Delete photo… · Delete this photo? · It goes from %1$s for good, with its %2$d marks. The items stay. This can’t be undone. (no marks: the clause left out) · Delete photo |
| `photoOutdatedLine`, `photosOutdatedLine` | Photo marked outdated. Take a new one when you can. · Photos marked outdated. Take a new one when you can. |
| `photoOutdatedLineDesk` | Photo marked outdated. Replace it from a file when you can. |
| `photoOutdatedAddDesk` | Photo(s) marked outdated. Add a new one from a file when you can. (the Windows Item page, whose button adds) |
| `newPhoto`, `replacePhoto`, `addPhotoFile` | New photo · Replace… · Add a photo… |
| `keepIt` | Keep it (the Item page's key, in the delete question) |
| `stillRight` | Still right (the Place page's key) |
| `markItems`, `markItemsOf` | Mark items · Mark items · %s |
| `markHint`, `markHintDesk` | Drag a frame around a thing, then pick its item. Tap a frame to select it. · Drag a frame around a thing, then pick its item. Click a frame to select it, double-click to open its item; Delete removes the selected mark. |
| `markedCount`, `notMarkedYet` | Marked (%d) · Not marked yet: %s. |
| `whichItem`, `findAnItem` | Which item is this? · Find an item |
| `inThisPlace`, `otherItems`, `otherItemsHint` | In this place · Other items · Type to find one from another place. Marking it here moves it here, with Undo. |
| `markedOnce`, `markedTimes` | marked once · marked %d times |
| `noItemCalled`, `newItemNamed`, `madeHere` | No item called “%s” · New item “%s” · Made here, in %s |
| `markIt`, `makeAndMarkIt` | Mark it · Make and mark it |
| `removeMark`, `markRemoved` | Remove mark · Mark on %s removed |
| `movedHere` | Moved %s here |

## Checks

```
Round C pages (design/stage3/camera-*, photo-*, place-*-marks, regions-*), light and dark:
contrast fails 0, phone targets under 40 dp 0
look-alikes: camera/flash beside photo/gallery (a camera's usual pair either side of the shutter);
the pane's Delete… behind the photo viewer's backdrop
size outliers: the frames (sized by what they stand for) and the shutter
```

Frames and their names are the same in both themes (white edge with black inside and out; names #1a1a1a on #fafafa,
16.9:1), readable on any photo. Names on a photo keep their size at large text (`data-text-scale="fixed"`: pinned to
the thing they name); the Marked list carries them at full size. Heading levels follow the approved pages (h1 title,
h3 section labels). Fixed after the critique: frames under the picture (a tap missed them); names broken mid-word in
the Windows list; the phone picker hiding the frame being named; a selected frame drawn like the others; the selected
bar breaking at large text; "Keep" (save) beside the delete question's "Keep it" (cancel), and its 100 dp jump from
the shutter; no gallery from the live camera; the viewfinder cutting the scene; "Clear" read as clearing the photo;
Mark items at the window's bottom edge on Windows; the item to mark sorted among marked ones.

Against SPEC: R21 (no camera on Windows; Replace… opens the file picker), R31 (a new photo clears the mark; asked,
never raised by itself), R41 (camera, gallery and file, one shrink; regions on a place's photo open their item) and
R29's settled-area path ("Make and mark it") pass as drawn.

## For the refinement pass

- The camera kept open between shots, and frames drawn on the live view (stage 4's register entries).
- Pinch to zoom the photo while marking, for small things on a deep shelf.
- Moving or resizing an existing frame (v1: remove the mark and draw it again).
- Drawing a frame, or picking one on the photo, from the keyboard on Windows (v1: the mouse draws and selects; Tab
  reaches the Marked list, where a row opens its item and ✕ removes its mark).

## As built

- Removing a mark is `Inventory.removeRegion(regionId)`; its undo adds the region again with the same box. Deleting a
  photo takes its regions with it (`removePhoto`).
- "Marked once" counts an item's regions on this photo; marking an item from another place moves it (`moveItem`)
  and its Undo moves it back; "Make and mark it" makes the item in this place, then adds the region, as one step.
- Android's own photo picker only, never the Play services backport (R16).
- Replacing a place's photo that has marks asks first, as deleting it does: "Replace this photo? Its 3 marks go with
  it; mark the items again on the new one." Replace photo / Keep it (Task 18, when marks can be made). Until then a
  replaced photo has none to lose.
- The camera's shot follows how the phone is held (an orientation listener sets the capture's rotation), so a photo
  taken sideways with auto-rotate off is stored the right way up.

## As built (Task 18)

- Undo after marking an item from another place moves it back and removes the new mark too.
- The replace question is asked before the camera or the file picker opens, not at Use photo.
- On Windows, marking is a full-window screen (back arrow and Esc return to Places with the place open), not drawn
  inside Places' main area.
- Picker rows show the name only; "New item “…”" is offered whenever no item has exactly the typed name.
- Mark items uses the box icon (the set has no frame icon); on the phone the marking photo is held to 420 dp at most,
  so it stays above the half sheet.
- A mark counts while its item is in the photo's place (or a place inside it) and not in the trash. An item moved
  elsewhere keeps its mark, unseen: no frame, no tap, not in Marked or the delete question's count; it shows again
  if the item comes back. A trashed item's smaller frame no longer hides the larger frame around it.

## As built (2026-12-25, accessibility and layout)

- **The foot** never lets a label run under the shutter: a label wraps between its words, and where a word still does
  not fit (double-size text) Flash and Gallery go on a row of their own under it. A long "Retake" moves Use photo over.
- **Pressed:** Flash, Gallery and Retake take the `colour-selected` fill; the shutter's disc shrinks on that fill, and
  stays so, taking no second tap, until its picture is there ("Taking the photo…"). While a photo is stored the still
  stays on screen with "Saving the photo…". A shot that cannot be written (the phone is full) says it failed.
- **Closed while it saves** (2026-12-26), the camera goes at once and the photo is still added; one that cannot be is
  said at the foot of the screen showing then (`look.md`, "A failure after its screen has gone"). Its shot is gone.
- **A mark that could not be saved** (2026-12-26) is said in the phone's picker, over Mark it, as in Windows' side panel:
  the picker covers the screen's foot. With the marking screen left meanwhile, it is said at the foot of the next one.
- **The clock and battery** are light over the camera and the photo view, whatever the phone's theme.
- **Turning the phone** lays the screen out again without starting it anew, which used to close the camera under a shot
  still being taken.
