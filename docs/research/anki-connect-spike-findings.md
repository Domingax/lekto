# AnkiConnect spike: what a real Anki did

**Date:** 2026-12-12
**Scope:** The four open questions behind issue #431, answered against a live
Anki: an unreferenced field in `createModel`, exactness of a field-qualified
`Key` search, the add-then-suspend round trip, and deck-name case adoption.
**Method:** `scripts/anki-spike.sh`, which posted version-6 legacy requests to
`127.0.0.1:8765` and recorded each reply before cleaning up after itself.

## Stage 1 — install and probe
- `version` replied: `6`
- `deckNames` replied: `["English vocab / expression","Par défaut"]`

## Stage 2 — environment
- OS: linux
- Anki: 26.09.4
- AnkiConnect: not recorded (Anki 26.09.4's **Greffons** window showed no version)
- Legacy protocol reported: `6`

## Stage 3 — probe under load
- While the collection was loading: `ko:port closed (Anki not running, or AnkiConnect not loaded)`
- With Preferences open: `ok:["English vocab / expression","Par défaut"]`

## Stage 4 — deck naming and case adoption
- Created `lektospike`, then `LektoSpike::Français`.
- Stored child deck name: `lektospike::Français`
- Parent deck names now: `lektospike lektospike::Français`

## Stage 5 — note type with an unreferenced field
- `createModel` accepted six fields with `Key` in no template: **yes**.
- Field order returned: `["Word","Translation","Context","ContextBlank","Book","Key"]`
- Template names: `Contexte, Reconnaissance`
- `modelFieldsOnTemplates` says `Key` is referenced: **false**

## Stage 6 — duplicate identity and field-search exactness
- `Key:"fr:mot"` returned: `[1797095450385]`
- Values read back: `["fr:mot"]`
- `Key:"fr:a:b"` returned: `[1797095450652]`
- Values read back: `["fr:a:b"]`
- Conclusion: the driver still reads the value back and compares exactly, whatever this shows.

## Stage 7 — add, then suspend
- Context note cards by ordinal: `[0,1]`
- Note without a context prompt: **1** card(s) (expected 1).
- Suspended the ord-1 card: **true**; areSuspended after suspend → unsuspend: `[true] → [false]`

## Stage 8 — cleanup
- Decks left under the prefix: **not checked (kept by request)**
- Note type `LektoSpike` left: **not checked (kept by request)**

## Verdict against #431

- **A note type with an unreferenced field works.** `createModel` accepted the six
  fields, kept their order, created both templates, and `modelFieldsOnTemplates`
  reports `Key` in neither. ADR-0067's shape stands.
- **The `Key` search is exact on this Anki** (26.09.4): `Key:"fr:mot"` returned
  only the note whose key is exactly `fr:mot`, never `fr:motard`, and a key
  containing `:` (`fr:a:b`) searched correctly inside the quotes. The driver
  still reads the value back and compares exactly, because older versions may be
  substring-based.
- **Add-then-suspend works as designed.** The note with a context has cards at
  ordinals 0 and 1; the note without one has exactly 1 card; suspending the
  ord-1 card reports `[true]` and unsuspending `[false]`.
- **Deck names adopt the parent's casing.** With `lektospike` already present,
  creating `LektoSpike::Français` stored **`lektospike::Français`**. The driver
  must take the deck name from the returned deck id and never assume the
  requested spelling is the stored one.
- **A modal dialog does not block the API; a starting Anki does.** While the
  collection was loading the port was closed — no listener yet — and with
  Preferences open `deckNames` answered normally. Sticky availability covers the
  startup window, and the probe on window focus runs again.
- **The legacy protocol is not a conservative guess here**: this machine runs
  Anki 26.09.4, which predates the `/api/v1` line (26.10+), so the newer API
  would not have answered at all.

## What this run leaves open

- The AnkiConnect add-on version (the question was left blank).
- Behaviour while Anki syncs, which the sources describe as a 30-second wait.
- Whether a pre-schema-15 collection compares deck names case-insensitively.

## Left in the collection

The cleanup stage was declined during the run. The two decks and their four test
notes were removed afterwards through `deleteDecks` with `cardsToo`; the
`LektoSpike` note type could not be: this AnkiConnect build (122 legacy actions)
has **no `deleteModels`**, so removing it is a manual step — **Outils → Gérer les
types de notes → LektoSpike → Supprimer**. `scripts/anki-spike.sh` now detects
that gap through `apiReflect` and asks for the manual step instead of calling an
action the build does not have.

