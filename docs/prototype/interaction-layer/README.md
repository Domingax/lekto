# Prototype — the interaction layer

These files are the OpenDesign prototype that gave Lekto's Android client a touch-feedback and
motion layer: an ink wash from the finger, press-in and spring release, sheets that rise and
dismiss, pushed screens with parallax, a card shelf, a state layer for the reader's word,
announcements and a scroll edge.

**They are throwaway.** The prototype answers questions; it does not ship. What comes out of it
is the decision, and the decision lives on `main` in `docs/adr/0053-touch-answers-a-finger.md`
and `docs/design.md`, with the implementation tracked by epic
[#331](https://github.com/Domingax/lekto/issues/331) and its tickets.

They live on the throwaway branch `prototype/interaction-layer`, out of `main`, the same way
`prototype/visual-identity` holds the visual-identity planches. The pointer and the verdict are
on issue #331.

## What each file answers

| File | The question it answers |
| ---- | ----------------------- |
| `App.jsx` | What does the whole interaction layer feel like — every surface, every panel, every push, every state? |
| `frames/android.jsx` | What does the prototype look like inside an Android phone frame? This is stage chrome, not product UI. |
| `DESIGN.md` | What are the prototype's tokens, washes, motion ledger and the three overrides of `docs/design.md`? |
| `MEMORY.md` | What did the OpenDesign workshop learn, and what did the user ask for? Provenance, not specification. |
| `cr_proposition.md` | What changed, what was verified, and what remained to arbitrate? A review, not a decision. |

## How to open it

`App.jsx` is an OpenDesign artifact, not a Vite application: there is no `package.json`, no
`index.html` and no build step in this directory. Open the workspace in OpenDesign, or serve
`App.jsx` through the same React + JSX harness the OpenDesign preview uses. `frames/android.jsx`
is imported by `App.jsx` as the phone shell.

Do not add a bundler to this branch just to run it. If a local harness is ever wanted, it has to
be pinned and licensed like any other dependency; until then, the artifact is the source.

## What is not ported

- The stage around the phone: the theme switcher, the `Shelf: rows` toggle, the motion ledger and
  the phone frame itself.
- The web-only mechanics: `inert`, `prefers-reduced-motion`, `document.activeElement` and
  `navigator.vibrate`. The app expresses the same contract with `FocusRequester`,
  `LocalReduceMotion`, a live region and a native haptic tick.
- CSS custom properties: the app's themes are `ColorScheme` values, and its washes are calculated
  from the theme ink.
- The prototype's fixed 24 dp sheet lift: the reader lifts by just enough to clear the touched
  word, and does not repaginate.

For the prototype, `App.jsx` is the source of truth. For the product, it is the ADR,
`docs/design.md` and the Compose code. Read `App.jsx` for values and edge cases; never copy it
into `app/`.

## Regenerate

There is no generator. The prototype was produced in OpenDesign and is preserved as it stood on
2026-11-28. A new question gets a new prototype branch, not an edit to this one.
