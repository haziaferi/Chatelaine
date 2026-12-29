# The look, v1 (R94)

**Status:** v1, provisional. The owner picked it on 2026-11-30 "to get to the fully functional app, refinements will
come afterwards"; full palettes are discussed when the app is complete (design register, "Full palettes").

**Picks (owner, 2026-11-30):**
1. Look B, "squared with rules", "with slightly rounder edges, so they're not pointy" (6 dp corners on controls and
   chips, 4 dp on check boxes). Chosen over A (soft rounded) and C (pill).
2. Dark theme: the dark ramp below, following the phone's or PC's setting (plan Decision 4).
3. Font: the system font (Roboto on the phone, Segoe UI on Windows); nothing bundled.
4. Accent: sage, in round 2, from sage, indigo and oak.

**How it was made.** Workshopped on Search and results (phone), first in greyscale, then with one accent (R94). The
design skills shaped each round: visual-craft measured fit, occlusion, hit areas and weight; color-optimization-core
fitted every grey and the accent (lightness only); typography-spacing-core set the type scale and the 4 dp grid;
design-critique-plus ran three independent reviews and a confirmation pass on round 1, and all three reviews picked B.
Round 2 had one quick review.

**Checks on the picked look, light and dark:** layout 0 errors at 320 and 412 dp, at normal and twice the text size,
and with the keyboard up; look-alikes 0, size outliers 0, contrast fails 0, phone targets under 40 dp 0.

## Colours

| Token | Light | Dark | Role |
|---|---|---|---|
| `--colour-bg` | `#fafafa` | `#121212` | the page |
| `--colour-surface` | `#fafafa` | `#121212` | controls drawn on the page (the same as the page in this look: no cards) |
| `--colour-ink` | `#1a1a1a` | `#dedede` | text, filled check boxes, the picked filter's edge |
| `--colour-sub` | `#4d4d4d` | `#b1b1b1` | secondary text (tags under a name, counts, placeholders): 7:1 on every ground, the selected row included |
| `--colour-edge` | `#878787` | `#7a7a7a` | control edges and empty check boxes: 3:1 against the page |
| `--colour-selected` | `#ebebeb` | `#262626` | a selected row, a picked filter |
| `--colour-rule` | `#d4d4d4` | `#333333` | the rules between rows (decoration only) |
| `--colour-accent` | `#3a5845` | `#8aac95` | the one primary action's fill, the search field's underline and the focus ring; nothing else |
| `--colour-on-accent` | `#fafafa` | `#121212` | the label on an accent fill: 7.5:1 |
| `--colour-accent-pressed` | `#2f4a39` | `#a0c2ab` | the primary's fill while pressed (its label on it: 9.3:1 light, 9.6:1 dark) |
| `--colour-scrim` | `#1a1a1a52` | `#00000099` | the layer that dims what a phone sheet covers (ink at 32% in light; black at 60% in dark, since ink would lighten it) |

The accent is sage, a craft material's hue, fitted to 7.5:1 against the page in each theme; only its lightness moved.
Selection, filters and text stay in greyscale.

**Status colours (Task 16, owner 2026-12-03 "Use the defaults for v1").** Conventional red and blue, only their
lightness moved, fitted to 7:1 against the page in each theme. Each is drawn only as an edge and an icon beside words in
`colour-ink`, never as the state's only cue (WCAG 1.4.1). Both are in `tokens.css` and `Tokens.kt` (Task 17).

| Token | Light | Dark | Role |
|---|---|---|---|
| `--colour-error` | `#b00014` | `#ff7268` | a failure: the edge and warning icon of every failure bar and message (Quick add, Item page, Search, Tags, Settings) |
| `--colour-info` | `#0056a2` | `#4ca1ff` | information that waits on the user: the recovery note's edge and its "i" icon |

No warning or success colour in v1 (fitted for later: warning `#804900` / `#ed8b00`, success `#0d6418` / `#62b062`).

**Control states (Task 8, no token of their own):** a secondary, ghost, nav or icon button while pressed has the
`colour-selected` fill. A disabled primary has no fill, a `size-rule` `colour-edge` outline and its label in
`colour-sub`; a disabled secondary or ghost keeps its look with the label in `colour-sub`. The focus ring is drawn on
a control's edge; on a filter chip, whose own ink edge is as strong, just inside it (2026-12-25). On a photo
a line in the page's colour runs inside it, and round the shutter it sits in the gap (2026-12-28).

**A button beside words (R154, 2026-12-28, build):** a count, a reason or a button that ends a row stays beside the words
while their longest word fits; where it would break that word, it goes under them. Beside a text field, the field's hint
decides instead, so nothing moves while one types. So in the pick rows, the bars, an earlier value and a trash row with
Restore, a field's type with Change, and Quick add's field with Add; and so with the ✕, pencil, check or chevron of a
row or of the photo question, which goes under at its own side, the end.
A title gives way the other way round: where the back arrow or the ✕ beside it would break its longest word, the button
goes on a line over it, at its own side, and the title has the whole width. A single word longer than the whole line
still breaks: a long name in a question's title, a file's name. That is a known limit.

**Where the keyboard is on Windows (2026-12-28, build):** a screen or a pane that has the focus itself, for its arrows,
Esc and shortcuts, shows the ring round it, or on the open row of its list, once a key has been pressed; a click takes
it away again. It showed nothing before.

**Long labels (2026-12-27):** a button's label that does not fit goes on to a second line before it is cut. Beside an
icon, or in a full-width button whose label sits at the start, both lines start at the same edge; otherwise they are
centred.

## Type

| Style | Size | Line | Weight | Use |
|---|---|---|---|---|
| `title` | 20 | 26 | 700 | the screen's title |
| `body` | 16 | 24 | 400 | body text, the search field |
| `name` | 16 | 24 | 600 | an item's name in a row |
| `action` | 16 | 24 | 600 | button labels |
| `meta` | 14 | 20 | 400 | tags under a name, counts, chips |
| `meta-strong` | 14 | 20 | 600 | the selection count ("2 selected") |

Sizes in sp (dp at the default text scale), one ratio (a major second's steps: 14, 16, 20).

## Shape, space and size (dp)

| Token | Value | Role |
|---|---|---|
| `--radius-none` | 0 | rows, the field's underline, the toolbar rule |
| `--radius-control` | 6 | buttons and the "+ New item" box |
| `--radius-chip` | 6 | filter chips |
| `--radius-box` | 4 | check boxes |
| `--space-xs` / `s` / `m` / `l` | 4 / 8 / 12 / 16 | gaps and padding, on a 4 dp grid |
| `--space-gutter` | 16 | the screen's side margin |
| `--size-target` | 48 | buttons, fields, row check boxes, the nav |
| `--size-target-min` | 40 | the smallest target (filter chips; the owner's floor) |
| `--size-check` | 24 | the drawn check box |
| `--size-rule` / `rule-strong` | 1 / 2 | row rules / the field's underline, the toolbar's top rule, the open row's mark |
| `--size-icon` / `icon-small` | 20 / 16 | icons / icons inside chips |
| `--size-primary-min` | 180 | the primary action's least width on Windows |
| `--size-panel` / `panel-wide` | 360 / 560 | Windows: a panel under a button / under the search field |
| `--size-pane` | 400 | Windows: the item beside the results |
| `--size-content` | 720 | Windows: the search row's greatest width |

The values live in `design/stage2/tokens.css` and `ui/.../theme/Tokens.kt`; `TokensTest` fails when they differ.

## A failure after its screen has gone (2026-12-26)

A failure shows on the screen it belongs to. One that comes as that screen is left, or after, is not lost with it, on
Quick add, an item's, a place's or a field's page, the camera and the marking screen:

- **Quick add and the Item page come back** with what was typed (`quick-add.md`, `item.md`).
- **The rest is said at the foot of whatever screen is showing**, as the failure bar with a Close button
  (`late-failed-text`, `late-failed-close`): a photo not added from an item's or a place's page or from the camera, a
  place's or a field's change or a mark not saved, a field's name that is taken. The words are ones the app has
  already: its own screen's, or for a place's change and a mark the line that names the place (`itemSaveFailedNamed`).
- The bar sits under the screen, which gives it the room, so it covers nothing; at most `size-content` wide on Windows.
  It stays until closed, as it is not about the screen above it; a taken name's also ends once that field has another
  name or is deleted. More than one: one at a time, the oldest first.
- On Windows Tab reaches Close from the screen's last control, and Esc there closes the line. Pressed with the mouse,
  Close leaves the keys where they are: in a name being typed, or in an open question.
- "Came as it was left" means that the screen had not shown it yet: not drawn, hidden behind another line, a sheet or a
  question, or (a photo's line) not scrolled to. One it has shown is not said twice. Until then another change that is
  saved does not take the line away; the same one does, asked for again and saved, as from a sheet still open
  (for a photo: the same photo replaced).
- Tags, Places' list and the trash are not covered: what fails there after they are left shows only when they are opened
  again, in Places' list and the trash within ten seconds.

The layout questions this workshop left open went to Search's design pass, which decided them
(`docs/design/search.md`).

## Leaving with something typed (2026-12-29)

✕ never adds: that is not what ✕ does anywhere else (owner, 2026-12-27 and 2026-12-29). In every form where something
new is named, leaving with something typed and not saved asks first, whichever way out is taken: ✕, back on the phone,
Esc on Windows (and on a phone's keyboard, where it is back), a tap outside the form, an item or a place opened from the
field's page, and on Windows' Fields also another row, New field, Ctrl+N and the top bar's Back. With nothing typed the form closes at once, as before.

| What is typed | Title | Text |
|---|---|---|
| the name in New item, New place, Place here, Item here, New tag, New sub-tag or New kind, or in a field's "Add choice" | Delete “Thimble”? | This name isn’t saved yet. |
| another name in Rename, for a tag or a kind (blank, the name it has, or the name the field opened with is nothing typed) | Delete the new name? | The name stays “sewing”. |
| New field, once it has a name, a type or a tag | Delete “Weight”? With no name yet: Delete the new field? | This field isn’t saved yet. |

- The buttons are "Keep it" and "Delete". It is the app's one question (`item.md`, "Every question"):
  `unsaved-dialog`, `-title`, `-body`, `-keep`, `-confirm`. Keep it, Esc and back go back to the field, its text as it
  was; Delete closes the form, and nothing is saved. On the phone the keyboard closes while it asks.
- Two steps come before it, as they did: on the phone the first back closes the keyboard, and in New item on Windows the
  first Esc clears the field.
- A name being saved is not asked about. If one fails while New item asks about the next name, its line counts as not
  shown ("A failure after its screen has gone"): after Delete, New item stays or comes back with that name and its line.
- Not asked about: the check box of New place on its own, words typed to find something, a row picked in a list, and what
  the pages save by themselves (an item's, a place's or a field's own name and values).
- "Add items…" keeps its own question, "Leave without saving?" (`tags.md`, A7).
