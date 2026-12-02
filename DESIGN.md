---
version: alpha
name: Lekto offline translator mockups
---

## Overview

Component mockups for the Lekto **Offline translator** feature (on-device translation
with Hy-MT3-1.8B, Android first). This file records the choices this mockup resolved
so later work stays consistent.

**Source of truth.** `docs/design.md` in this repository is normative for the product
design language: paper and ink, no accent colour, serif for screen and panel titles,
sans for interface, hairline separators, no shadow at rest, Lucide-geometry icons.
This file never overrides it; it only adds what the offline feature needed.

**Deliverable.** `App.jsx` is a component sheet: device mockups of the settings entry,
the model card and its seven download states, the phrase panel and its failures, the
memory floor, the engine dispatch rules, attribution, deletion and the token inventory.
UI copy inside the mockups is English (the app's language); annotations are French.

## Tokens

Values are read from `docs/design.md` §2, §3 and reused unchanged.

### Colour — light paper

| Token | Value | Use |
| --- | --- | --- |
| paper | `#FAF7F2` | reader page, settings background |
| surface | `#F3EEE6` | cards, sheets, dialogs |
| ink | `#1C1A17` | text, text actions, progress fill |
| muted | `#6B6357` | meta lines, states, hints |
| hairline | `#D6CCBC` | 1 dp separators, card borders |
| red | `#B3261E` | failure copy, delete |

Sepia (`#F6ECD8` / `#EFE3C9` / `#3B2F1E`) and dark (`#15130F` / `#1F1C17` / `#E8E2D8`)
papers follow the same ramps; mastery colours shift with the paper and are never used
outside the reader page.

### Colour — mastery (reader page only)

`L0` unknown `#09347C`, `L1` recognised `#8A6D00`, `L2` familiar `#941818`,
`L3` learned `#006B3C`, `L4` known = ink with no underline. Levels 0–3 are underlined;
the selection is a 14 % ink wash plus a 2 dp ring.

### Type

| Role | Spec |
| --- | --- |
| Screen title | serif 26 / 700 |
| Panel phrase | serif 19 / 700 |
| Model name | serif 18 / 700 |
| Reader body | serif 17 / 1.72 |
| Answer body | serif 16 / 1.55 |
| Row title | sans 15 / 500 |
| Body, dialogue | sans 13 / 1.55 |
| Meta, state | sans 12 |
| Group label | sans 11, `.07em`, uppercase |

### Shape and spacing

Radius 8 controls, 12 cards, 16 sheet top and dialogs, 0 sheet bottom edge.
Progress is a 3 dp rule (determinate; indeterminate while verifying).
Spacing 20 dp screen edges, 16 dp card padding, 24–48 dp between blocks, 48 dp targets.
No elevation at rest; only the open sheet carries a shadow.

## Components introduced

`TranslationEngineRow`, `ModelCard`, `DownloadProgress`, `PhrasePanel`,
`EngineAttributionLine`, `FailureNote`, `DeleteModelDialog`, `AttributionModelRow`,
`MemoryFloorNote`.

## Behaviour this mockup commits to

- One engine answers at a time; the panel names it by name only — `Offline translator`
  or `<provider>` — in every state, failures included. There is no privacy sentence
  under the answer: the reader did not ask to see what was prompted.
- The offline answer is **the sentence**, labelled `The sentence, translated`; the
  provider keeps its phrase answer.
- Installing the model preselects the offline engine once; afterwards the reader's
  choice is respected and never overridden silently.
- Offline selected without a model: the panel says so, offers settings, the provider
  when one is configured, and the **Translation shortcut** — the one action that needs
  nothing configured.
- Deleting the model while the offline engine is active switches to the provider **only
  when one is configured**; otherwise the panel reports the missing model.
- Below the memory floor the option stays visible, disabled, saying the phone needs
  6 GB of memory.
- Every failure is a panel state with a next step; the reading position is never lost.

## Tweak bindings

`showNotes` — annotation column visibility. `specimenWidth` — device width in dp
(CSS variable `--phone-w`). `showMastery` — mastery colouring on the reader page behind
the panel. Paper (light / sepia / dark) is a live control inside the artifact, not a
tweak; it only swaps the palette, never layout.
