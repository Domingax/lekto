---
status: accepted
---

# The reader may replace the mastery palette

The **Mastery palette** is the only saturated colour the product means something
by (ADR-0036, `docs/design.md` §2.2), and its four hues are measured per paper:
4.5:1 against the paper and 1.25:1 between any two levels. Those measurements make
the default trustworthy; they also made the palette the one part of the app a
reader cannot make theirs. The only colour choice on offer is which of three
papers to paint. This record lets the reader replace any coloured level, paper by
paper, on this device, and deliberately gives up the measurement for those
choices.

## The decision

### Four levels, per paper, per level

Only the highlighted levels can be replaced: unknown, recognized, familiar and
learned. **Known** keeps no colour — the absence is the reward, and it becomes the
one part of the page the reader cannot recolour. Each **App theme** keeps its own
palette, because a colour is read against the paper it sits on, and the editor
always names the paper it is editing.

A choice is a **per-level override**, not a copy of the four: touching one level
leaves the other three on their **Default ramp**, so a later retune of a shipped
hue still reaches levels the reader never changed. Reset clears one level, or
every override on the paper. "Copy this paper's colours to the others" copies the
overrides, not the effective colours, so a paper with no choices of its own stays
on its defaults.

The palette is one app-private document beside `app-theme.json` (ADR-0061),
device-local and never in the **Vault**: like the theme, it is a choice about
where the reader is rather than a fact about the reader (ADR-0036). A second
device starts from its defaults.

### No guardrail on the reader's colours

The picker takes any opaque colour, by eye or by hex. Lekto blocks nothing, warns
about nothing, shows no contrast ratio, and does not adjust the lightness behind
the reader's back.

### One palette, every surface that shows a level

The colours are read from one place: the reader's words, the lookup panel's chips,
the vocabulary list's dot and its filter chips, the level sheet, and the guide's
notes and embedded page. The launcher icon, the splash and the desktop window icon
keep the canonical mark: they are built assets, and the mark belongs to the
product rather than to the device.

### The defaults stay measured

The shipped **Default ramp**s keep their bars and their tests:
`MasteryPaletteContrastTest` and the mastery, vocabulary, lookup and guide goldens
still pin them. A reader who changes nothing sees exactly what shipped. A reader
who changes something sees what they chose, and the single underline remains the
one non-colour indicator that survives every choice.

## Why not a guardrail

**Refusing an inaccessible colour, or offering the nearest passing variant.** The
reader would be told their taste is a defect, and the app would answer a question
they did not ask. The measurement exists to make the defaults trustworthy, not to
police a choice.

**Warning without blocking.** It keeps the rule as a suggestion, adds a nag to the
one screen that should be a pleasure, and leaves the page unreadable anyway.

**Correcting the lightness silently.** The worst of both: the reader cannot get
the colour they picked and is not told why.

**Curated swatches only.** Every choice would stay measurable, and the app would
be theirs only within a range the app already chose — a menu, not their colours.

## Why not one palette for all papers, or one in the Vault

A single palette applied to three papers produces the "my colours disappeared"
moment at the first theme change: the same hue cannot read on warm white and on
near-black. Storing it in the **Vault** would sync it, at the price ADR-0036
already rejected for the theme — a second source of truth for a choice that
follows the device. Export and import stay available if sharing is ever asked for.

## Consequences

`docs/design.md` §2.2 says the measured bars bind the **Default ramp** and not the
reader's palette, and §7.6 describes the **Mastery colours** screen. ADR-0036
gains an update. The guide's mastery-colouring page tells the reader the colours
can be changed. A new app-private document joins `app-theme.json` under
`settings/`, and `MasteryPalette.of(theme, choices)` resolves the reader's
overrides on top of the shipped ramp while `MasteryPalette.of(theme)` remains the
**Default ramp** itself.

Should an unreadable page ever be reported as a defect, the answer is reset, not a
warning: the shipped ramp is one tap away from every level.
