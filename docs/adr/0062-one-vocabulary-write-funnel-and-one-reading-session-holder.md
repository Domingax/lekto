---
status: accepted
---

# One vocabulary write funnel and one reading-session holder

Saving a word, raising its level, declaring a book **Finished** and writing a
reading position were domain actions written inside composables in `App.kt`.
`VocabularyEntry.saved(...)` was built in three places — `App.saveWord`,
`GuideController.save`, and `GuideScreen.savedEntry` (the last only to render a
footer) — and the same write had two thread rules: the reader dispatched it on
the environment's dispatcher, while the Guide called the blocking vault write on
the calling thread. The reader's live lookup state and the panel switch lived in
the same file, so the only test that crossed them rendered the whole application,
twice: 3,312 lines on desktop and 3,243 on Android.

The code had also already separated two owners the extraction has to respect:
`ReadingProgressWriter` coalesces position writes, and `BookSessions` (issue
#387) routes a book's position and **Finished** fact to the **Vault** or a
**Sample book** by identity.

## The decision

### `VocabularyWriter`: one funnel for every Vocabulary entry write

`VocabularyWriter` in `app.lekto.vocabulary` owns the one write path:

- `save(key, surface, translation, contextSentence, level, bookId?)` builds
  `VocabularyEntry.saved(...)` exactly once, runs the blocking write inside
  `withContext(dispatcher)`, and returns the written entry or `null`;
- `raise(key, level)` starts from the **stored** entry, so a row's derived
  translation never reaches the **Vault** ([ADR-0032](0032-vocabulary-shows-a-pack-derived-translation.md)), and returns the written
  entry or `null`;
- `delete(key)` runs the removal on the same dispatcher.

A `null` mastery means this build wires no **Vocabulary** store: every write
reports that honestly instead of silently doing nothing. A **Vault** refusal is
the same `null`, so a screen states one failure, not two.

The writer depends on the concrete `MasteryController`, as `GuideController`
already did, and its tests build one over `testkit`'s in-memory vocabulary. A
narrower port would move the same dependency behind one more type.

### `ReadingSessionController`: one holder per open book

`ReadingSessionController` in `app.lekto.reader` owns the reader's live lookup —
the selected word, the selected phrase and whether the last save was refused —
and the two writes that belong to the book:

- `save(level)` delegates to the writer and remembers the book ([ADR-0050](0050-a-vocabulary-entry-remembers-the-books-it-was-saved-from.md));
- `positionChanged(offset)` wraps `ReadingProgressWriter.record`, keeping its
  coalescing rule and the **Resume snippet**'s blocks;
- `setFinished(finished)` wraps `BookSessions.setFinished` off the caller's
  thread and tells the **Library** to refresh once it landed ([ADR-0038](0038-finished-is-declared-in-its-own-record.md)).

It does not own speech, phrase translation, the Anki send or the dictionary tap
resolution: each already has a holder and its own asynchronous state, and
absorbing them would turn the session into a UI state dump.

### The Guide uses the writer, not a session

The Guide has no reading session. `GuideController.save` becomes `suspend` and
calls the writer; its state keeps the written `VocabularyEntry` instead of a key
and a level, so `GuideScreen.savedEntry` — the third construction — disappears.
The live region's announcement moves after the returned outcome.

### The panels stay presentation

`LookupPanels`, `LookupOverlays`, `Lookup` and `WordSelection` move next to the
reader in `app.lekto.reader`. They are the 240 ms unmount timer and the sheet's
placement ([ADR-0053](0053-touch-answers-a-finger.md)), not domain behaviour, and they do not enter the session.

### Scope: Vocabulary writes only

In scope: saving a word, raising its level, deleting it, and the open book's
position and **Finished** writes.

Out of scope: the **Reader level** writes from the Guide and the **Languages**
surface, which still call `MasteryController.setLevel` and `clearLevel` on the
calling thread. Decoupling them means splitting the in-memory update from the
vault write; they have their own follow-up issue.

## Tests

`VocabularyWriterTest` proves the entry's facts and book history, no store, a
refused Vault, `raise` starting from the stored entry, an unknown key, `delete`,
the injected dispatcher (nothing is written before it runs) and one change signal
per save. `ReadingSessionControllerTest` proves the lookup cycle, a delegated save
and its refusal, the position with its blocks, **Finished** through the ownership
seam with the Library refresh, and a swallowed failed declaration. `GuideControllerTest`
moves its save cases to `runTest` and asserts the written entry.

The one UI test that was a rule rather than wiring — a level change keeping the
stored translation — is deleted from the desktop suite; the rule now lives in
`VocabularyWriterTest`. The UI wiring tests stay, paired with their Android twins.

## Consequences

- One construction of a saved entry, one dispatcher rule for every **Vocabulary**
  write, and one failure rule shared by the reader, the Guide and the list.
- The reader's composable renders state instead of deciding writes; `App.kt` loses
  the save, raise, finished and panel wiring and the panel code moves beside the
  reader.
- A future vocabulary rule costs one `desktopTest` test, not one UI test on each
  lane. The UI suite does not halve: what leaves it is the rules, not the wiring.
- The Guide's save is asynchronous: the immediate post-condition on its state is
  gone, and the caller announces after the returned outcome.
- An architecture rule fails `check` when any production file outside
  `VocabularyWriter` calls `VocabularyEntry.saved`.

## Rejected

- **One global holder for lookup, saves, levels, **Finished** and position.** A
  per-book holder cannot serve the Guide, and a global one would own the lookup
  state of a book that is not open. The funnel and the session have different
  lifetimes because their data does.
- **Only extracting the funnel.** It fixes the duplication but leaves the reader's
  live lookup and its two book writes in the composable, so `ReaderLoaded` still
  cannot be tested without Compose.
- **A narrow `VocabularyWrites` port over `MasteryController`.** It repeats the
  dependency the Guide already takes and buys nothing the in-memory fake does not.
- **Absorbing `ReadingProgressWriter`.** Its coalescing rule is a tested seam of
  its own; the session is its per-book facade.
- **Moving `LookupPanels` into the module.** It is presentation governed by
  [ADR-0053](0053-touch-answers-a-finger.md), and its tests are UI tests by nature.
- **Including the **Reader level** writes.** They are a different fact, a different
  surface and a different write shape; #401 carries them.
- **Testing the holders in a new `app/src/commonTest`.** The twin rule covers only
  `*SemanticsTest`; a non-UI holder already escapes the doubling in `desktopTest`,
  and `commonTest` would still run in both lanes.
