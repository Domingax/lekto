---
status: accepted
---

# The Library module owns the shelf

The **Library**'s rows were assembled inside a screen controller.
`LibraryController` merged `BookLibrary.listing()` with `SampleLibrary.row()` at
four points — initial state, import, delete, refresh — materialised the sample on
the **Guide**'s behalf, and repaired **Reading progress** itself. The first launch
therefore wrote through a screen controller: `App.kt` wired
`materialise = controller::materialiseSample`.

The vault façade was much wider than its callers: `BookLibrary` declared 15
members, of which `position()` and `finished()` had no app caller at all,
`imagePath()` had one, and `books()` duplicated `listing()`. It also carried four
hand-written test doubles (`AppSemanticsTest` on both platforms,
`LibraryControllerTest`, `CatalogueControllerTest`), so every interface change was
felt five times. No test wired the two real owners together: `BookSessionsTest`
faked the vault side, and `AppSemanticsTest` used a fake library with no real
`VaultBookLibrary`, so the ownership seam was proved on each side separately and
never as a whole.

## The decision

### One shelf module, two owners behind it

`app.lekto.core.book.Library` is the one owner of the shelf's read and write:

```kotlin
interface Library {
    fun listing(): LibraryListing
    fun repairProgress(): LibraryListing
    fun import(fileName: String, bytes: ByteArray, onProgress: (ImportProgress) -> Unit = {}, origin: CatalogueOrigin? = null): Book
    fun remove(bookId: String)
    fun materialise(language: String): LibraryRow?
    fun sample(language: String): Sample?
}
```

The factory `bookLibrary(...)` returns a `LibraryServices(library, sessions)`:
one composition root gets the shelf and the reader's seam from the same owners.

It is a router over `VaultBookLibrary` and `SampleLibrary`, both now `internal`.
The vault keeps its import, parse, derived-asset and tombstone logic and its 79
tests; the sample keeps its materialisation, dismissal and reading facts.

The reader's path stays separate. `BookSessions` already has two real adapters —
the vault's and the sample's — and folding `open`, `savePosition` and
`setFinished` into `Library` would rebuild the wide façade this change exists to
remove. `LibraryServices.sessions` hands that seam out; the two contracts remain
distinct.

### Rows carry their owner and their facts

`LibraryListing` is two lists of `LibraryRow`, and a row holds its `book`, its
`BookOwner` (`Vault` or `Sample`), its **Reading progress**, its **Reading
state**, its current **Chapter**, its **Resume snippet** and its **Cover**'s
address. The parallel `progressByBook` / `chapterTitleByBook` /
`readingStateByBook` maps and `SampleBookRow` disappear. A surface that counts or
syncs the reader's books filters `BookOwner.Vault`; the sample is never one of
them by construction rather than by a second rule.

The cover travels as an address (`coverPath`), resolved with
`DerivedAssetStore.size` and never as bytes, so listing a shelf measures a file
per row instead of decoding art. `cover()`, `snippet()` and `imagePath()` leave
any public interface.

### `SampleWriter` owns the sample write

`app.lekto.library.SampleWriter` is the exact counterpart of `VocabularyWriter`
([ADR-0062](0062-one-vocabulary-write-funnel-and-one-reading-session-holder.md)):
the **Guide** names it, not a screen controller, and it owns the dispatcher, the
one failure line and the shelf refresh. `LibraryUiState.sampleFailure` disappears
because the failure belongs to the writer, not to the view state it would have
polluted.

Only `SampleWriter` calls `Library.materialise`; the architecture suite enforces
it (`sample-write-funnel`).

### The module raises the sync signal

`Library` takes the `VaultChangeListener` and raises `contentChanged()` on
`import` and `remove` only. `materialise`, `dismiss` and `repairProgress` stay
silent, because a **Sample book** or **Derived asset** write is not user-authored
data. This matches `VaultChangeListener`'s own contract: the ownership seam
raises it, never the callers.

### The reading session carries its pictures

`ReadingSession` carries a small `BookPictures` (`BookPictures.None` for the
sample) instead of the app resolving images against the library.
`AppEnvironment.bookImages`, `DerivedBookImages` and `BookLibrary.imagePath`
disappear, and the session stops being a value-equal `data class` for the same
reason `ReaderContext` is not one: a function value has no meaningful equality.

## What was rejected

- **Absorbing the vault.** One god object would have kept the wide façade and
  hidden the two ownership rules behind it.
- **Folding `BookSessions` into `Library`.** Nine members over three owners is
  still a wide façade, and the reader's seam has its own tests and adapters.
- **A lazy cover accessor.** Keeping `cover(bookId)` alive would keep the bytes
  in the row's path and re-read the library on every card, so the address is
  resolved once, at listing time.
- **Keeping `books()`.** It duplicated `listing()`; the Catalogue reads the
  listing and filters vault rows.
- **Keeping two row shapes.** `SampleBookRow` and `LibraryRow` would have
  restated the same facts and the four merge points would have survived.
- **One fake per test file.** The four hand-written doubles became one shared
  `testkit` `InMemoryLibrary`, so an interface change is felt once.
