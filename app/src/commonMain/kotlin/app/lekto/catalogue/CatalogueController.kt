package app.lekto.catalogue

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.lekto.LocalChanges
import app.lekto.core.book.Book
import app.lekto.core.book.BookLibrary
import app.lekto.core.catalogue.BookDownloader
import app.lekto.core.catalogue.CatalogueEntry
import app.lekto.core.catalogue.CatalogueIdentity
import app.lekto.core.catalogue.CatalogueListing
import app.lekto.core.catalogue.CatalogueOrigin
import app.lekto.core.catalogue.DownloadProgress
import app.lekto.core.catalogue.identity
import app.lekto.core.catalogue.origin
import app.lekto.core.catalogue.ownedIdentities
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.launch

/**
 * What one **Catalogue Entry**'s row and fourth cover say (issue #363;
 * docs/design.md §7.9): the one-word state the two surfaces share, so the page
 * can never say `Downloaded` while the row says `In your library`.
 *
 * [NotDownloaded] is the entry's resting state. [Downloading] carries the
 * determinate share the transfer has arrived at, floored to the whole percentage
 * the row and the bar print. [Failed] leaves the entry retryable, and the screen
 * prints the one sentence a failure has. [InLibrary] means the vault holds a
 * **Book** whose **Catalogue origin** names this entry.
 */
sealed interface CatalogueEntryState {

    /** The entry is offered and nothing is in flight; the action is a filled `Download`. */
    data object NotDownloaded : CatalogueEntryState

    /**
     * The transfer is running: [fraction] is 0–1, from the source's declared
     * length. [completing] is true once the body is whole and the import is under
     * way; from that instant the action bar drops `Cancel`, because a cancel can
     * no longer prevent the write.
     */
    data class Downloading(val fraction: Float, val completing: Boolean = false) : CatalogueEntryState

    /** The transfer or the import failed; the action bar prints the one failure sentence. */
    data object Failed : CatalogueEntryState

    /** The vault holds the book; the action is `Back to the catalogue`. */
    data object InLibrary : CatalogueEntryState
}

/**
 * The **Catalogue**'s view state (issues #362 and #363): the query the reader
 * typed, the **Reading language** chips they have selected, the rows the two
 * narrow the asset to, and every entry's one-word download state.
 *
 * It is view state only — nothing here reaches the **Vault** — so it lives no
 * longer than the app's Catalogue controller. [entryStates] is keyed by the
 * entry's [CatalogueIdentity]; [stateOf] falls back to the listing's own
 * ownership when a caller built the state without the map.
 */
data class CatalogueUiState(
    val listing: CatalogueListing,
    /** What the shipped asset says about its sources, for the list's one quiet line. */
    val sources: List<CatalogueSourceFacts> = emptyList(),
    val query: String = "",
    val selectedLanguages: Set<String> = emptySet(),
    val entryStates: Map<CatalogueIdentity, CatalogueEntryState> = emptyMap(),
) {
    /** The rows to draw, already ordered by title by the core rule. */
    val rows get() = listing.rows

    /** The languages the asset holds, and therefore the only chips it may offer. */
    val offeredLanguages get() = listing.offeredLanguages

    /** Whether the search field holds a query, so a no-match state names it back. */
    val searching get() = query.isNotBlank()

    /** A query that leaves no row: the one empty state the Catalogue can show. */
    val noMatch get() = rows.isEmpty() && searching

    /** The one state [entry] is in on the row and on its page. */
    fun stateOf(entry: CatalogueEntry): CatalogueEntryState = entryStates[entry.identity] ?: listing.ownedState(entry)
}

/** The state an entry the session has not touched is in: owned by the vault, or idle. */
private fun CatalogueListing.ownedState(entry: CatalogueEntry): CatalogueEntryState =
    if (owns(entry)) CatalogueEntryState.InLibrary else CatalogueEntryState.NotDownloaded

/**
 * The **Catalogue**'s state holder (issues #362, #363): the list's query and
 * language chips, and the download lifecycle the list and the book's page read
 * as one state.
 *
 * The chips open on the reader's declared **Reading languages** that the asset
 * offers, or on every offered language when none of the declared ones is offered,
 * so the shelf always shows what it has. [openOn] applies that answer once the
 * Library's books arrive; a reader's own chip tap wins from then on. The last
 * selected chip cannot be turned off: the design has no "no languages" state.
 *
 * A download is one job per entry on the injected [dispatcher]. The controller's
 * [scope] outlives the book's page, so going back leaves the transfer running and
 * its row counting; reopening the row shows the same progress and `Cancel`.
 * Cancelling stops waiting at once and leaves nothing written. Once the body is
 * whole the entry is completing: the import follows, `Cancel` is gone, and a
 * cancel that arrives then cannot lose the book. On success the bytes go through
 * the ordinary [BookLibrary.import] with the entry's [CatalogueOrigin], the
 * local-change signal tells **Sync** and export, the library is re-read, and the
 * entry becomes [CatalogueEntryState.InLibrary]. A failure is the dismissible
 * block and leaves the entry retryable.
 *
 * Ownership is read from the vault on every [state] and [stateOf] call, not kept
 * for the session: a book deleted through the **Library** stops marking its entry
 * owned, so it becomes downloadable again (US28). What the session imported is
 * kept only while the vault still holds it, so a caller whose list predates an
 * import still sees the book it just wrote.
 *
 * A build with no [downloader] keeps the action as `Download` and fails honestly
 * when it is pressed rather than crashing.
 */
// The list, its chips, one function per download action, and the seams they share.
@Suppress("TooManyFunctions", "LongParameterList")
class CatalogueController(
    private val entries: List<CatalogueEntry>,
    readingLanguages: List<String> = emptyList(),
    private val library: BookLibrary? = null,
    private val changes: LocalChanges = LocalChanges(),
    private val downloader: BookDownloader? = null,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + dispatcher),
) {
    /** The languages the asset holds, each once, in the **Languages** surface's name order. */
    val offeredLanguages: List<String> = CatalogueListing.of(entries).offeredLanguages

    /** What the shipped entries say about their sources; a new source appears without an app edit. */
    private val sources: List<CatalogueSourceFacts> = catalogueSources(entries)

    /** The text in the search field. */
    var query by mutableStateOf("")
        private set

    /** The languages the chips keep; never empty while the asset holds one. */
    var selectedLanguages by mutableStateOf(initialSelection(offeredLanguages, readingLanguages))
        private set

    /**
     * The books a download imported in this session. It is a plain field, not
     * observable: a download's own state change recomposes the surfaces, and a
     * read of [state] reconciles this list with the vault.
     */
    private var imported: List<Book> = emptyList()

    /**
     * Every entry's download state, keyed by [CatalogueIdentity]; an absent key
     * means the entry is not downloading or failed.
     */
    private var downloads by mutableStateOf<Map<CatalogueIdentity, CatalogueEntryState>>(emptyMap())

    /** The live job per entry, so one entry never runs two transfers. */
    private val jobs = mutableMapOf<CatalogueIdentity, Job>()

    /** The attempt each entry's job belongs to, so a cancelled attempt cannot overwrite the next one's state. */
    private val attempts = mutableMapOf<CatalogueIdentity, Any>()

    /** Whether the chips already opened on the reader's declared languages. */
    private var opened = readingLanguages.isNotEmpty()

    /** Whether the reader has tapped a chip, which makes the opening answer final. */
    private var chipTouched = false

    /**
     * Opens the chips on [readingLanguages] the first time the Library has books,
     * and never again: a reader's own selection is not moved by a later import.
     */
    fun openOn(readingLanguages: List<String>) {
        if (opened || chipTouched || readingLanguages.isEmpty()) return
        selectedLanguages = initialSelection(offeredLanguages, readingLanguages)
        opened = true
    }

    /** Replaces the search text; every keystroke is the reader's. */
    fun search(text: String) {
        query = text
    }

    /** Empties the search field, leaving the chips as they were. */
    fun clearSearch() {
        query = ""
    }

    /**
     * Turns [language] on, or off when another chip remains selected. Tapping the
     * only selected chip is a no-op, so the list never empties on a language.
     */
    fun toggleLanguage(language: String) {
        if (language !in offeredLanguages) return
        chipTouched = true
        selectedLanguages = if (language in selectedLanguages) {
            if (selectedLanguages.size == 1) selectedLanguages else selectedLanguages - language
        } else {
            selectedLanguages + language
        }
    }

    /**
     * Downloads [entry] and imports it as a **Book**. Pressing `Download` twice
     * cannot start a second transfer: the entry already has a job.
     */
    fun download(entry: CatalogueEntry) {
        val key = entry.identity
        if (jobs[key]?.isActive == true) return
        val source = downloader
        val books = library
        if (source == null || books == null) {
            downloads = downloads + (key to CatalogueEntryState.Failed)
            return
        }
        val token = Any()
        attempts[key] = token
        downloads = downloads + (key to CatalogueEntryState.Downloading(0f))
        jobs[key] = scope.launch { runDownload(entry, key, token, source, books) }
    }

    /** The transfer itself: download, import, signal the change, reload, and settle the entry's state. */
    private suspend fun runDownload(
        entry: CatalogueEntry,
        key: CatalogueIdentity,
        token: Any,
        source: BookDownloader,
        books: BookLibrary,
    ) {
        val job = currentCoroutineContext()[Job]
        try {
            val bytes = source.download(entry.fileUrl) { progress -> report(key, token, progress) }
            // The body is whole, so the import follows and `Cancel` is gone; a
            // cancel that landed first has already ended this attempt.
            if (!markCompleting(key, token)) return
            val book = books.import(entry.fileName, bytes, origin = entry.origin())
            changes.contentChanged()
            imported = reload(books, book)
            settle(key, token, null)
        } catch (cancel: CancellationException) {
            settle(key, token, null)
            throw cancel
        } catch (_: Exception) { // The block says one honest sentence; the entry stays retryable.
            settle(key, token, CatalogueEntryState.Failed)
        } finally {
            if (jobs[key] === job) jobs.remove(key)
        }
    }

    /**
     * Marks this attempt as completing, once the body is whole and the write
     * follows. Returns false when the attempt was cancelled or replaced before
     * it got here, which is how a cancel that lands before the import prevents it.
     */
    private fun markCompleting(key: CatalogueIdentity, token: Any): Boolean {
        if (attempts[key] !== token) return false
        downloads = downloads + (key to CatalogueEntryState.Downloading(1f, completing = true))
        return true
    }

    /** Clears this attempt's entry, or leaves it in [failure] when the transfer or import failed. */
    private fun settle(key: CatalogueIdentity, token: Any, failure: CatalogueEntryState.Failed?) {
        if (attempts[key] !== token) return
        downloads = if (failure == null) downloads - key else downloads + (key to failure)
    }

    /**
     * Stops [entry]'s transfer and leaves the entry `Not downloaded`: the read is
     * cancelled, no bytes are imported, and the row and page return to idle.
     *
     * Once the body is whole the entry is completing, so this is a no-op: the
     * import is under way and the bar no longer offers `Cancel`.
     */
    fun cancel(entry: CatalogueEntry) {
        val key = entry.identity
        if (downloads[key].isCompleting) return
        attempts.remove(key)
        jobs.remove(key)?.cancel()
        downloads = downloads - key
    }

    /** Starts [entry]'s transfer again after a failure; a running or owned entry is left alone. */
    fun retry(entry: CatalogueEntry) {
        val key = entry.identity
        if (downloads[key] == CatalogueEntryState.Failed) download(entry)
    }

    /** Dismisses [entry]'s failure block and returns the action to `Download`. */
    fun dismissFailure(entry: CatalogueEntry) {
        val key = entry.identity
        if (downloads[key] == CatalogueEntryState.Failed) downloads = downloads - key
    }

    /** The screen's state for [books], the **Library**'s books whose origins mark entries owned. */
    fun state(books: List<Book> = emptyList()): CatalogueUiState {
        val listing = CatalogueListing.of(entries, booksHeldByTheVault(books), query, selectedLanguages)
        val states = entries.associate { entry ->
            val key = entry.identity
            key to when {
                listing.owns(entry) -> CatalogueEntryState.InLibrary
                else -> downloads[key] ?: CatalogueEntryState.NotDownloaded
            }
        }
        return CatalogueUiState(
            listing = listing,
            sources = sources,
            query = query,
            selectedLanguages = selectedLanguages,
            entryStates = states,
        )
    }

    /**
     * One entry's state for [books], without building the whole list: the book
     * page reads this rather than filtering and ordering every entry to find one.
     */
    fun stateOf(entry: CatalogueEntry, books: List<Book> = emptyList()): CatalogueEntryState {
        val held = booksHeldByTheVault(books)
        if (entry.identity in held.ownedIdentities()) return CatalogueEntryState.InLibrary
        return downloads[entry.identity] ?: CatalogueEntryState.NotDownloaded
    }

    /**
     * The **Book** the vault holds for [entry], matched by its **Catalogue
     * origin**, or `null` when it holds none. It reads the caller's [books] plus
     * whatever this session imported, so `Read` works both for a book just
     * downloaded and for an owned entry opened in a later run; it never trusts
     * the in-memory import alone.
     */
    fun bookFor(entry: CatalogueEntry, books: List<Book> = emptyList()): Book? = booksHeldByTheVault(books)
        .firstOrNull { book -> book.catalogueOrigin?.identity == entry.identity }

    /**
     * The caller's [books] merged with the ones this session imported, pruned to
     * what the vault still holds. The merge keeps a just-imported book visible
     * while the caller's list is still the one composed before the import; the
     * prune is what lets a book deleted through the **Library** make its entry
     * downloadable again (US28). The vault is read only when a book the session
     * imported is missing from the caller's list, so a stale list costs one read
     * and an ordinary refresh costs none.
     */
    private fun booksHeldByTheVault(books: List<Book>): List<Book> {
        if (imported.isEmpty()) return books
        val listed = books.mapTo(mutableSetOf(), Book::id)
        val missing = imported.filterNot { book -> book.id in listed }
        if (missing.isNotEmpty()) {
            val held = missing.filter { book -> stillInVault(book.id) }.mapTo(mutableSetOf(), Book::id)
            imported = imported.filter { book -> book.id in listed || book.id in held }
        }
        return (books + imported).distinctBy(Book::id)
    }

    /** Whether the vault still holds [id]; a build with no vault cannot prove it gone, so it is kept. */
    private fun stillInVault(id: String): Boolean = library
        ?.let { books -> runCatching { books.books() }.getOrNull() }
        ?.any { book -> book.id == id }
        ?: true

    /** Reports one chunk's progress to the attempt that owns it; a cancelled or replaced attempt is ignored. */
    private fun report(key: CatalogueIdentity, token: Any, progress: DownloadProgress) {
        if (attempts[key] !== token) return
        val fraction = progress.bytesRead.toFloat() / progress.totalBytes.toFloat()
        val current = downloads[key]
        if (current is CatalogueEntryState.Downloading && current.fraction > fraction) return
        downloads = downloads + (key to CatalogueEntryState.Downloading(fraction))
    }

    /** The Library's books after the import, with the imported book kept even when the re-read fails. */
    private fun reload(library: BookLibrary, importedBook: Book): List<Book> {
        val listed = runCatching { library.books() }.getOrDefault(emptyList())
        return (listed + importedBook).distinctBy(Book::id)
    }

    private companion object {
        /** The declared languages the asset offers, or every offered language when none is. */
        fun initialSelection(offered: List<String>, readingLanguages: List<String>): Set<String> {
            val declared = readingLanguages.toSet().intersect(offered.toSet())
            return declared.ifEmpty { offered.toSet() }
        }
    }
}

/** Whether this state's body is whole, so the import is under way and `Cancel` must not be offered. */
private val CatalogueEntryState?.isCompleting: Boolean
    get() = this is CatalogueEntryState.Downloading && completing
