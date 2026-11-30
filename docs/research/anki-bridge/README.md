# Anki bridge — Android component mockup

The Android surfaces of the one-way Anki bridge (ADR-0054, spec #344) on the
visual language of [`docs/design.md`](../../design.md). Sends are simulated in
memory: nothing is written to AnkiDroid or to the **Vault**.

The interactive source (`App.jsx`, `frames/android.jsx`, `DESIGN.md`) is the
branch's working-tree mockup; the plates below are its reviewable rendering.

## What this mockup is — and is not

**It is** a behaviour and hierarchy reference: the states, the actions, the
copy and the edge cases the Android bridge must hold.

**It is not** a pixel spec. The Compose app is the source of truth for layout,
type metrics, touch targets and accessibility; [`docs/design.md`](../../design.md)
is the source of truth for the visual language. Do not copy CSS values from
`App.jsx` into the app — use the existing components, and the app's goldens for
visual review.

## Plates

| Plate | What it shows | Ticket | Image |
| --- | --- | --- | --- |
| C1 | Lookup panel, secondary **Envoyer à Anki** action beside the saved state | 4 | [`c1-lookup-action.png`](c1-lookup-action.png) |
| C2 | Vocabulary row: tap opens the panel, the panel carries the send action | 4 | [`c2-vocabulary-panel.png`](c2-vocabulary-panel.png) |
| C3 | Selection bar: long-press entry, **n sélectionnés**, **Envoyer (n)**, **Tout sélectionner** | 5 | [`c3-selection.png`](c3-selection.png) |
| C4 | Bulk result: added / already there / failures, with the failing word named | 5 | [`c4-result.png`](c4-result.png) |
| C5 | **Réglages ▸ Anki**, available and disabled | 3, 6 | [`c5-settings.png`](c5-settings.png) |
| C6 | The **Lekto** note model: six fields, two templates, raw values and card faces | 2, 3 | [`c6-note-model.png`](c6-note-model.png) |
| C7 | Availability matrix: three bridge states, one rule | 7 | [`c7-availability.png`](c7-availability.png) |

The full board is [`board.png`](board.png).

## Phone flow

| Screen | Image |
| --- | --- |
| Reader, words coloured by mastery | [`phone-reader.png`](phone-reader.png) |
| Lookup panel, saved word and **Envoyer à Anki** | [`phone-lookup-send.png`](phone-lookup-send.png) |
| Feedback after a send | [`phone-lookup-sent.png`](phone-lookup-sent.png) |
| Vocabulary list, with the long-press hint | [`phone-vocabulary.png`](phone-vocabulary.png) |
| Selection mode after a long press | [`phone-selection.png`](phone-selection.png) |
| Bulk result sheet | [`phone-result.png`](phone-result.png) |
| **Réglages ▸ Anki** open | [`phone-settings-anki.png`](phone-settings-anki.png) |
| Settings with the bridge unavailable: the row is inert | [`phone-settings-disabled.png`](phone-settings-disabled.png) |
| Vocabulary with the bridge unavailable: no hint, no send | [`phone-vocabulary-no-anki.png`](phone-vocabulary-no-anki.png) |

## Behaviour the mockup holds

- Send affordances exist only when AnkiDroid is installed **and** its API is
  enabled. Otherwise they are absent: no message, no invitation.
- **Réglages ▸ Anki** stays visible, greyed and non-clickable, without an
  explanation.
- A Vocabulary row has one gesture: tap opens the word's panel. The panel is the
  only per-word send surface. Long-press (420 ms) enters selection; there is no
  “Select” button and no row menu.
- The long-press hint below the filters appears only when the bridge is
  available.
- The duplicate check is scoped to the target deck. A word already there answers
  “Déjà dans ce paquet” and creates nothing. No existing note is updated.
- Without a context sentence, the context card does not exist; the “Contexte”
  setting falls back to recognition and says so.
- No Anki identifier is kept: the simulated deck lives outside the Vault.
- Feedback is transient: in the sheet for one word, in the result sheet for a
  selection. A bulk failure names the word and its reason.
- Sheets trap focus, `Échap` closes, and focus returns to the trigger.

## Regeneration

Rendered from the branch's `App.jsx` with React 18, esbuild and headless
Chromium at 2×; the phone frame is `frames/android.jsx`. The mockup is a design
artifact, not shipped code.
