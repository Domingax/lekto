---
status: accepted
---

# Each screen module owns its destination

`App.kt` both routed and composed every destination. About a third of it was the
root — `App` and the router `AppScreens` — and the rest was screen-layer code with
no home: destination bodies, the action bundles they built, the helpers they used
and a platform DTO. Reading one screen meant bouncing between `App.kt` and its
package; `VocabularyDestination` alone was 158 lines inside `App.kt` while its
package sat next to it. `AppEnvironment` (31 optional services) was handed to a
screen whole, so nothing said what that screen consumed, and the reader carried the
same 19 inputs through `ReaderDestination` → `ReaderLoaded` → `ReaderSurface`.
Because a destination could not be mounted with its wiring, every integration
scenario rendered the entire app: `AppSemanticsTest` is 3,280 lines on desktop and
3,243 on Android.

`LanguagesDestination` already lived in `language/`, took the controllers it needed
and two navigation lambdas, and `App.kt` only called it. That shape is generalised
here to the other fifteen destinations.

## The decision

**The unit is a package in `app`, not a Gradle module.** No dependency arrow
changes: `app` remains the only module that names an integration and the
composition root, and a `screens/*` module split would move that boundary for no
visible gain.

**Each screen package exposes `<Name>Destination(session, navigation)` and
`remember<Name>Session(...)`.** The root calls the factory above the router, so a
controller's lifetime does not follow the page. A session holds the live
dependencies and the values the root has already read; it writes nothing of its
own. Navigation is the module's own type of callbacks (`onBack`, `onOpen`,
`onSeeWords`…). A screen never learns that a back stack exists.

**The root owns every controller that writes or launches work**; a module owns only
pure derivations (`levelLine`, `ankiLibrary`, `offeredLanguages`,
`vocabularyState`). A controller rebuilt when its destination composed would cancel
or duplicate the work it started: a **Catalogue** download must outlive its page,
and the **Library**'s refresh must survive the reader. So the review's question —
which controllers are session-scoped — answered itself once the criterion became
"does it write or launch work", not "which package is it in".

**A module collects what only it reads; the root collects what several read.**
`LibraryUiState` stays collected in the root because the **Catalogue**'s owned
marks, the Anki section, Settings' **Reading language**s and the **Guide**'s gate
read it too. The **Languages** surface collects its own catalogue, which nobody
else reads.

**`AppEnvironment` is the platform entry points' contract and never descends.**
`AppEnvironment`, `LlmServices` and `OfflineTranslationServices` moved to
`platform/` with `PickedFile`, and `rememberTranslation` and
`rememberSyncController` take their services explicitly.

**The reader's chain collapses.** `ReaderDestination(session, book, opened,
navigation)` opens the book, shows the frame, creates the book's
`ReadingSessionController` and hands the page to `ReaderSurface(session, reader,
navigation)` — which is `ReaderLoaded` and the old `ReaderSurface` merged, because
the page's inputs come from the session rather than from a list passed three times.

## Consequences

- `App.kt` drops from 2,153 lines to 893 (122 of them imports, 88 the
  out-of-scope **Guide**), and holds `App`, the router, the session-scoped
  controllers' construction and the app-wide providers — no destination for the
  fifteen screens it moved. Extracting the **Guide**'s 88 lines is what would take
  it to ~800.
- `AppSemanticsTest` passes on both lanes with only its imports updated for the
  moved platform types: this change moves wiring, not behaviour. No copy and no
  golden moved.
- The **Guide** is the one screen that still names `AppEnvironment`: it is
  composed in `App.kt`, out of this change's scope, and the rule's root exemption
  covers it until it owns a destination.
- A screen package can now be mounted with a hand-built session. No test does yet:
  `app` has no `commonTest`, so a module-mount UI test would cost a desktop test
  plus its Android twin to prove wiring with no logic.
- Rejected: a Gradle module per screen (no gain, an arrow the graph deliberately
  lacks); one `AppSession` for everything (the 31-service bundle under another
  name); a `CompositionLocal` for the session (hides what a screen consumes and
  lets any descendant reach a controller); a module constructing its own controller
  (kills downloads and refreshes that must survive the page); per-destination
  sessions inside one package (ten sessions over one `SettingsUiState`).
