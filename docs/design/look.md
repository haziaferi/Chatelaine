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
`colour-sub`; a disabled secondary or ghost keeps its look with the label in `colour-sub`.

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

## Left for the Search design pass (layout, not look)

Tags and Settings as plain words at the top, far from the thumb; "Remove tag" beside "Add tag" with no undo; "Select
all" and "Deselect" as small links; what a row tap does; "Unplaced" on the filter and "not placed" on the rows.
