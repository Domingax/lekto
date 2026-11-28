---
version: alpha
name: Lekto — Android interaction layer
description: Prototype of Lekto's Android client with a touch-feedback and motion system. Tokens come from docs/design.md; motion tokens and three authorized overrides are recorded below.
colors:
  background: "#FAF7F2"
  surface: "#F3EEE6"
  text: "#1C1A17"
  muted: "#6B6357"
  border: "#D6CCBC"
  danger: "#B3261E"
  levelUnknown: "#09347C"
  levelRecognized: "#8A6D00"
  levelFamiliar: "#941818"
  levelLearned: "#006B3C"
typography:
  screenTitle:
    fontFamily: "Noto Serif, Georgia, serif"
    fontSize: 26px
    fontWeight: 700
    lineHeight: 1.25
  sectionTitle:
    fontFamily: "Noto Serif, Georgia, serif"
    fontSize: 19px
    fontWeight: 700
    lineHeight: 1.3
  vocabularyWord:
    fontFamily: "Noto Serif, Georgia, serif"
    fontSize: 18px
    fontWeight: 700
    lineHeight: 1.3
  readingText:
    fontFamily: "Noto Serif, Georgia, serif"
    fontSize: 18px
    fontWeight: 400
    lineHeight: 1.72
  rowTitle:
    fontFamily: "Roboto, system-ui, sans-serif"
    fontSize: 15px
    fontWeight: 500
    lineHeight: 1.35
  body:
    fontFamily: "Roboto, system-ui, sans-serif"
    fontSize: 14px
    fontWeight: 400
    lineHeight: 1.5
  meta:
    fontFamily: "Roboto, system-ui, sans-serif"
    fontSize: 12px
    fontWeight: 400
    lineHeight: 1.4
  label:
    fontFamily: "Roboto, system-ui, sans-serif"
    fontSize: 11px
    fontWeight: 500
    lineHeight: 1.3
rounded:
  control: 8px
  surface: 12px
  dialog: 16px
  pill: 999px
spacing:
  unit: 4px
  screenEdge: 20px
  rowGap: 12px
components:
  primaryButton:
    backgroundColor: "{colors.text}"
    textColor: "{colors.background}"
    typography: "{typography.rowTitle}"
    rounded: "{rounded.control}"
    padding: 12px
    height: 44px
  bookCard:
    backgroundColor: "{colors.surface}"
    textColor: "{colors.text}"
    typography: "{typography.rowTitle}"
    rounded: "{rounded.surface}"
    padding: 12px
  chip:
    backgroundColor: "{colors.background}"
    textColor: "{colors.text}"
    typography: "{typography.label}"
    rounded: "{rounded.control}"
    height: 32px
  sheet:
    backgroundColor: "{colors.surface}"
    textColor: "{colors.text}"
    typography: "{typography.body}"
    rounded: "{rounded.dialog}"
    padding: 20px
---

## Overview

This is the Android client of Lekto, an immersive reader, reworked so that touch has an
answer. The visual language is unchanged and normative in [`docs/design.md`](docs/design.md):
ink on paper, three themes, mastery colour as the only saturated ink, a reading serif for
headings and a platform sans for interface text. What is new here is a **motion and feedback
layer**, plus a card shelf.

The stage around the phone (theme switches, shelf comparison, motion ledger) is prototype
chrome, not product UI. The phone is 412 × 892 dp, Android scale.

## Colors

Themes come from `docs/design.md` §2.1 and are applied as one set of CSS custom properties
per theme, so every surface recolours from one place:

| Theme | Paper | Surface | Ink | Muted | Rule |
| --- | --- | --- | --- | --- | --- |
| Light | `#FAF7F2` | `#F3EEE6` | `#1C1A17` | `#6B6357` | `#D6CCBC` |
| Dark | `#15130F` | `#1F1C17` | `#E8E2D8` | `#9A9083` | `#3A342B` |
| Sepia | `#F6ECD8` | `#EFE3C9` | `#3B2F1E` | `#6B5B41` | `#D8C7A6` |

Mastery ramps are per theme (§2.2) and are never replaced by an accent colour. There is no
accent: a filled button is ink on paper. The selected word is a wash of the theme ink — **14 %
on Light, 15 % on Sepia, 18 % on Dark** (the last two need more because their ink starts closer
to the paper) — so the level still reads through it.

Touch feedback uses the theme ink as a wash: **10 % peak on Light, 12 % on Sepia, 14 % on Dark**,
because ink-on-night reads weaker. The resting hover is lighter, **5.5 %, 6 % and 7 %**, because
a pointer's hint is not a finger's press.

One surface is deliberately not a `Pressable`: the word in the running text. A ripple inside a
line of prose reads as a defect, so the word takes the Material *state layer* instead — a
140 ms ink wash on `:active` (plus its 2 dp ring, so the tap lands on a word, not a rectangle),
then the selected wash once the sheet is up. It is the most-tapped surface in the app and
the only place where the feedback is ink under the finger rather than a movement.

## Typography

Two voices, never swapped: reading serif for screen titles, section titles, vocabulary words,
the resume snippet and the book's page; platform sans for every other interface string.
Sizes follow §3 exactly — 26 / 19–24 / 18 / 15–16 / 13–15 / 12 / 11. The page honours the
reader's size and face (Aa panel) on top of these.

## Layout

412 × 892 dp, two reader bands (48 dp top, 64 dp bottom), bottom navigation 72 dp, screen
edge 20 dp, bar inset 4 dp, 48 dp minimum touch target. The shelf is a single column of
cards; the reader is full screen and leaves the shell.

## Elevation & Depth

`docs/design.md` §4 forbids shadows, and at rest that still holds: a card is told apart by
surface tone and a hairline, and a sheet by tone and a 1 dp rule. This prototype adds
**transient** depth only, while the finger is on something:

- a pressed card or button carries `0 6px 16px rgba(ink, .10)` and shrinks to `scale(0.972)`;
- a raised sheet carries `0 -10px 30px rgba(ink, .12)` only while dragging.

Nothing keeps a shadow once the touch ends. This is override **O1** below.

## Shapes

8 dp controls, 12 dp cards and panels, 16 dp dialogues, square where a panel joins a screen
edge (lookup sheet, Aa panel), 999 dp for chips and the navigation indicator.

## Components

- **Pressable** — one primitive under every control: ink wash from the touch point, 90 ms
  press-in, spring release, 48 dp target, focus ring, haptic tick.
- **Book card** — surface tone, 12 dp, hairline, 56 × 76 plate (cover or language vignette),
  title in the row-title style, `Author · 46 %` in muted meta, 3 dp progress rule.
- **Resume card** — the only filled control on the shelf; the snippet is set in the reading serif.
- **Chip**, **Search field**, **Text action**, **Bottom nav** — as in §7, now with press states
  and a sliding navigation indicator.
- **Sheet** — raise 380 ms, dismiss 240 ms, scrim fades with the sheet, drag-to-dismiss,
  Escape and backdrop close, focus moves in and is restored.
- **Lookup sheet**, **Level sheet**, **Aa panel**, **Chapter list** — squared at the bottom edge.

### Motion ledger

| Token | Value | Where |
| --- | --- | --- |
| `--press-in` | 90 ms `cubic-bezier(.3,0,0,1)` | any press |
| `--press-out` | 260 ms `cubic-bezier(.34,1.4,.5,1)` | release, slight overshoot |
| `--ripple` | 460 ms, 10 / 12 / 14 % ink | buttons, rows, cards, chips, nav |
| `--push` | 300 ms `cubic-bezier(.2,0,0,1)` | screen push, shelf parallax 8 % |
| `--page` | 300 ms `cubic-bezier(.2,0,0,1)` | page turn, 22 px slide |
| `--sheet-in` | 380 ms `cubic-bezier(.22,1,.36,1)` | lookup, Aa panel, chapter list |
| `--sheet-out` | 240 ms `cubic-bezier(.4,0,.2,1)` | dismiss — matches the unmount timer |
| `--stagger` | 45 ms, 320 ms each | shelf and list entry |
| `--nav` | 320 ms `cubic-bezier(.2,.9,.2,1)` | navigation indicator |
| `--haptic` | 8 ms | primary taps, level write |

Each token is used, not just declared: `--sheet-in` is the `.sheet.is-on` duration and
`--sheet-out` is the closing one, so the panel is never unmounted mid-flight. The ledger is the
decision: the prototype's CSS still runs the shelf entrance at 340/360 ms, which is drift to
ignore; 45 ms of step and 320 ms per item is the value the app implements. The 8 ms vibration is
a browser idiom; the native app uses the platform's haptic tick.

Reduced motion: the catch-all neutralises animation and transitions, drops every transform
(including the 0.972 press-in and the 24 dp sheet lift) and keeps the ink wash as a **still**
tint under the finger, because that is feedback rather than travel. Nothing becomes
unreachable, and every panel still appears. The phone's own setting is honoured through
`REDUCED_BY_OS` and a `prefers-reduced-motion` block; a reviewer who forces `Motion: Full`
on the stage overrides it, which is why the media query is scoped to
`.lk:not([data-motion="full"])`.

## Do's and Don'ts

- Do keep feedback on the *finger*, not on the element: the wash starts where it was touched.
- Do keep the page still while a sheet is open — it lifts by 24 dp, it is not re-laid out.
- Don't animate colour, type or layout at rest; motion only answers an action.
- Don't stack three motions on one tap. Ripple and scale are the pair; a card's lift replaces
  the ripple.
- Don't let the navigation indicator follow hover; it follows the chosen section only.

## Focus, announcements and the scroll edge

Three behaviours belong to the system, not to one screen, and every screen inherits them.

**Push and pop carry the focus.** Opening a pushed screen writes `Reading <title>` (or
`Appearance`, `Vault`) into a polite `role="status"` region and moves focus to the first
control of the new screen — the back button. Closing hands focus back to the row that opened
it: the remembered element when it still exists, otherwise the active section's title, which
is rendered with `tabIndex={-1}` for exactly that case (marking a book finished can remove
the card that opened it). The base layer is `inert` while a screen is pushed, so a stray Tab
cannot walk behind it. On first paint nothing is focused.

The push also remembers the `.pressable` the finger went down on, because touch often leaves
`document.activeElement` on `body` — without that fallback there is nothing to return to.

**The scroll edge.** Headers carry no permanent divider. Once the visible scroller moves past
2 px, a 1 px rule fades in under the app bar and fades out at the top again. One capture
listener on the document covers every `.section-scroll` and `.reader-page`, and the edge is
re-read on every screen change, so a rule never survives a navigation it did not earn.

**Announcements.** Screen changes, level writes, theme changes, page turns and marking a book
finished each write one short sentence to the same live region. Repeated identical text still
re-announces, because the message carries a nonce that remounts the inner node.

## Authorized overrides of `docs/design.md`

The user asked for life and interactivity on Android and explicitly allowed departing from
the design document where it is right to do so.

- **O1 — Transient shadows.** §4 says no shadows. Kept at rest; added while pressed or dragged.
- **O2 — Press is not hover.** §8's pointer-hover idiom does not exist on a phone; every
  surface answers a tap with the wash and scale, and `Delete` stays a swipe, never a tap.
- **O3 — The shelf is cards.** §7.1's rows become a single column of cards; the compact row is
  kept behind the prototype's `Shelf: rows` switch so the two can still be compared.
