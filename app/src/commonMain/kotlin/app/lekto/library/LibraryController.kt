package app.lekto.library

import app.lekto.core.book.Book
import app.lekto.core.book.BookOwner
import app.lekto.core.book.ImportProgress
import app.lekto.core.book.Library
import app.lekto.core.book.LibraryListing
import app.lekto.core.book.LibraryRow
import app.lekto.core.book.ReadingState
import app.lekto.text.AppMessage
import app.lekto.text.TextKey
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * What the library screen shows. The screen renders this and nothing else, so
 * every state — empty, loading, importing, failed, searching — is directly
 * testable.
 *
 * [listing] is the split the **Library** module hands over: the **Sample book**
 * and the recently read books first, then the rest by title (issues #188, #408).
 * Each row carries its owner and its derived facts, so the screen reads one
 * value and never pairs a book with another's progress. [query] is the reader's
 * title search, view state that never reaches the vault (issue #173). [loading]
 * is true while a re-read of the shelf is in flight, so an empty shelf shows
 * skeleton rows rather than the empty message it would claim (issue #208;
 * docs/design.md §8). [selectedStates] is the **Reading state** filter (issue
 * #200): a multi-select view state that opens on Unread and In progress,
 * survives leaving the Library and returning, resets on app restart, and never
 * reaches the vault.
 */
data class LibraryUiState(
    val listing: LibraryListing = LibraryListing(),
    val query: String = "",
    val selectedStates: Set<ReadingState> = DEFAULT_STATES,
    val loading: Boolean = false,
    val importing: Boolean = false,
    val progress: Float = 0f,
    val error: AppMessage? = null,
) {

    /** Every row the **Vault** owns, in the order the listing hands them over. */
    val vaultRows: List<LibraryRow> get() = listing.rows.filter { row -> row.owner == BookOwner.Vault }

    /** The **Sample book**'s row, or `null` when this device holds none (issue #278). */
    val sample: LibraryRow? get() = listing.rows.firstOrNull { row -> row.owner == BookOwner.Sample }

    /**
     * Every book the vault lists, in the order it hands them over. Stays the whole
     * set whatever the query or the filter says: it is what the Languages surface
     * counts, and a filter must not hide the search field (issues #173, #200).
     * The sample is never one of them (issue #278, #408).
     */
    val books: List<Book> get() = vaultRows.map { row -> row.book }

    /**
     * The vault rows the screen shows: the query's matches, then the **Reading
     * state** filter. The two apply together, so a row the filter hides stays
     * hidden by a query that matches it (#173, #200).
     */
    val visibleRows: List<LibraryRow>
        get() = listing.matching(query)
            .filter { row -> row.owner == BookOwner.Vault && row.state in selectedStates }

    /** The recently read group after the filter, so a hidden row takes no heading with it. */
    val visibleLastRead: List<LibraryRow>
        get() = listing.lastRead.filter { row -> row.owner == BookOwner.Vault && row.state in selectedStates }

    /** The title-ordered rest after the filter, finished books included when their chip is on. */
    val visibleOthers: List<LibraryRow>
        get() = listing.others.filter { row -> row.owner == BookOwner.Vault && row.state in selectedStates }

    /**
     * The row the **Resume block** leads with (issue #288): the most recently
     * read unfinished vault book, when the block is shown. The block obeys the
     * same two narrowings as the list under it, so it is absent while a query is
     * non-empty and when the filter excludes **In progress**. `null` is today's
     * shelf: the books keep their rows and their headings.
     */
    val resumeRow: LibraryRow?
        get() = when {
            searching -> null
            ReadingState.IN_PROGRESS !in selectedStates -> null
            else -> visibleLastRead.firstOrNull { row -> row.state == ReadingState.IN_PROGRESS }
        }

    /** Whether a query narrows the list, so the screen drops the grouped shelf. */
    val searching: Boolean get() = query.isNotBlank()

    /** Whether the query matches no vault title at all, whatever the filter would then hide. */
    val queryMatchesNothing: Boolean
        get() = searching && listing.matching(query).none { row -> row.owner == BookOwner.Vault }

    /** Whether every listed vault book is **Finished**, which is why the filter hides them all. */
    val everyBookIsFinished: Boolean
        get() = vaultRows.isNotEmpty() && vaultRows.all { row -> row.state == ReadingState.FINISHED }

    /**
     * Whether the vault holds no book at all — a query cannot have emptied it.
     *
     * It reads the vault's own rows, not a narrowed view: a filter that hides
     * every book must not hide the search field too.
     */
    val vaultEmpty: Boolean get() = vaultRows.isEmpty()

    /**
     * Whether the shelf holds a row at all — a vault book or the **Sample book**
     * (issue #278). It is the value the empty state and the header's `Import`
     * word read: a vault with no book but a sample is a shelf, not an empty one.
     */
    val hasRows: Boolean get() = listing.rows.isNotEmpty()

    companion object {

        /**
         * What the Library opens on: what is still to read, not the books already
         * finished (docs/design.md §7.1; ADR-0038).
         */
        val DEFAULT_STATES: Set<ReadingState> = setOf(ReadingState.UNREAD, ReadingState.IN_PROGRESS)
    }
}

/**
 * The library's state holder: it lists the shelf, runs imports off the main
 * thread (issue #15), and removes a book (issue #131).
 *
 * The **Library** module owns the shelf's write and its sync signal (issue
 * #408), so this holder is a view adapter: it launches the momentary actions on
 * an injected [dispatcher], reports their outcome, and lands a failure in
 * [LibraryUiState.error] rather than throwing. The [dispatcher] is injected
 * because a hard-coded one cannot be driven by virtual time
 * (docs/development.md, "Deterministic seams").
 *
 * Constructing the controller never measures a book: the **Library** repairs a
 * missing rendered length off this dispatcher, so a row moves from `…` to its
 * percentage when the repair lands (issue #196). A derived write is not a sync
 * trigger, so no change signal is raised from here.
 */
@Suppress("TooManyFunctions") // One function per Library action; they share the one state and splitting scatters it.
class LibraryController(
    private val library: Library,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + dispatcher),
) {

    private val _state = MutableStateFlow(LibraryUiState(listing = library.listing()))
    private val refreshMutex = Mutex()

    val state: StateFlow<LibraryUiState> = _state.asStateFlow()

    init {
        // The first listing is cheap; the repair that measures a missing length is
        // the one that must not block the composition.
        scope.launch { landShelf() }
    }

    /** Imports [bytes] as [fileName], reporting progress and catching failure. */
    @Suppress("TooGenericExceptionCaught") // Any import failure becomes a message; the app stays usable.
    fun import(fileName: String, bytes: ByteArray) {
        if (_state.value.importing) return
        _state.update { current -> current.copy(importing = true, progress = 0f, error = null) }
        scope.launch {
            try {
                library.import(fileName, bytes, onProgress = { progress -> report(progress) })
                val listing = library.listing()
                _state.update { current ->
                    current.copy(
                        listing = listing,
                        importing = false,
                        progress = 1f,
                        error = null,
                    )
                }
            } catch (failure: Exception) { // Any import failure must surface as a message, not a crash.
                _state.update { current ->
                    current.copy(importing = false, error = AppMessage.failure(failure, TextKey.MESSAGE_IMPORT_FAILED))
                }
            }
        }
    }

    /** Dismisses the current error, so the app stays usable after a failure. */
    fun dismissError() {
        _state.update { current -> current.copy(error = null) }
    }

    /**
     * Narrows the list to the books whose title matches [query] (issue #173).
     * The query is view state: it never reaches the vault, and the controller
     * clears it when the reader leaves the Library.
     */
    fun search(query: String) {
        _state.update { current -> current.copy(query = query) }
    }

    /** Empties the query, restoring the vault's own listing (issue #173). */
    fun clearSearch() {
        search("")
    }

    /**
     * Adds [state] to the filter or removes it (issue #200). The last selected
     * state cannot be turned off, so the shelf never shows nothing because of a
     * tap that was meant to narrow it: the reader uses **Show all books** to see
     * everything. The filter is view state and never reaches the vault.
     */
    fun toggleState(state: ReadingState) {
        _state.update { current ->
            val next = if (state in current.selectedStates) {
                current.selectedStates - state
            } else {
                current.selectedStates + state
            }
            if (next.isEmpty()) current else current.copy(selectedStates = next)
        }
    }

    /**
     * Clears both narrowings at once (issue #200; docs/design.md §7.1): every
     * **Reading state** is selected and the query is emptied, so the shelf shows
     * the whole vault again. It is what the empty and no-match states offer.
     */
    fun showAllBooks() {
        _state.update { current ->
            current.copy(selectedStates = ReadingState.entries.toSet(), query = "")
        }
    }

    /**
     * Removes the book with [bookId] from the shelf — its record, its original,
     * its cached text and its reading position — off the main thread, refreshes
     * the list and lets the **Library** raise the sync signal so sync pushes the
     * deletion (issue #131, #408). A failure lands in [LibraryUiState.error]
     * rather than throwing, exactly as an import does.
     */
    @Suppress("TooGenericExceptionCaught") // Any delete failure becomes a message; the app stays usable.
    fun delete(bookId: String) {
        scope.launch {
            try {
                library.remove(bookId)
                val listing = library.listing()
                _state.update { current -> current.copy(listing = listing, error = null) }
            } catch (failure: Exception) { // Any delete failure must surface as a message, not a crash.
                _state.update { current ->
                    current.copy(error = AppMessage.failure(failure, TextKey.MESSAGE_BOOK_DELETE_FAILED))
                }
            }
        }
    }

    /**
     * Re-reads the shelf. Called after a vault import replaces the store (issue
     * #20) so the library shows the restored books rather than the ones it
     * listed before, and when the reader returns (issue #188) so the book just
     * read leads the list.
     *
     * The read runs off the caller's thread, so the screen is told a list is
     * coming ([LibraryUiState.loading]) and shows skeleton rows rather than the
     * empty message it would otherwise claim (issue #208).
     *
     * Refreshes are serialised: a read that started earlier must not land after
     * a later one, or a page turn still being written would reorder the list
     * from a stale snapshot (issue #188).
     */
    fun refresh() {
        scope.launch {
            refreshMutex.withLock {
                _state.update { current -> current.copy(loading = true) }
                try {
                    landShelf()
                } finally {
                    _state.update { current -> current.copy(loading = false) }
                }
            }
        }
    }

    /**
     * Repairs the shelf and lands it, off the caller's thread. The blocking store
     * read happens before [MutableStateFlow.update], never inside it: `update`
     * retries its block, and a retry must not read the vault twice (issue #408).
     */
    private fun landShelf() {
        val listing = library.repairProgress()
        _state.update { current -> current.copy(listing = listing) }
    }

    private fun report(progress: ImportProgress) {
        _state.update { current -> current.copy(progress = progress.fraction) }
    }
}
