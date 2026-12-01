package app.lekto.catalogue

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.lekto.LocalChanges
import app.lekto.core.book.Book
import app.lekto.core.book.BookLibrary
import app.lekto.core.catalogue.BookDownloader
import app.lekto.core.catalogue.CatalogueEntry
import app.lekto.core.catalogue.CatalogueListing
import app.lekto.core.catalogue.CatalogueOrigin
import app.lekto.core.catalogue.DownloadProgress
import app.lekto.core.catalogue.origin
import app.lekto.text.AppMessage
import app.lekto.text.TextKey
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
 * the row and the bar print. [Failed] carries the block's one sentence and leaves
 * the entry retryable. [InLibrary] means the vault holds a **Book** whose
 * **Catalogue origin** names this entry.
 */
sealed interface CatalogueEntryState {

    /** The entry is offered and nothing is in flight; the action is a filled `Download`. */
    data object NotDownloaded : CatalogueEntryState

    /** The transfer is running: [fraction] is 0–1, from the source's declared length. */
    data class Downloading(val fraction: Float) : CatalogueEntryState

    /** The transfer or the import failed; [message] is the dismissible block's sentence. */
    data class Failed(val message: AppMessage) : CatalogueEntryState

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
 * entry's stable identity ([catalogueRowKey]); [stateOf] falls back to the
 * listing's own ownership when a caller built the state without the map.
 */
data class CatalogueUiState(
    val listing: CatalogueListing,
    val query: String = "",
    val selectedLanguages: Set<String> = emptySet(),
    val entryStates: Map<String, CatalogueEntryState> = emptyMap(),
) {
    /** The rows to draw, already ordered by title by the core rule. */
    val rows get() = listing.rows

    /** The languages the asset holds, and therefore the only chips it may offer. */
    val offeredLanguages get() = listing.offeredLanguages

    /** Whether the query or the chips are narrowing the list; the count shows only then. */
    val narrowed: Boolean
        get() = query.isNotBlank() ||
            (selectedLanguages.isNotEmpty() && selectedLanguages != offeredLanguages.toSet())

    /** Whether the search field holds a query, so a no-match state names it back. */
    val searching get() = query.isNotBlank()

    /** A query that leaves no row: the one empty state the Catalogue can show. */
    val noMatch get() = rows.isEmpty() && searching

    /** The one state [entry] is in on the row and on its page. */
    fun stateOf(entry: CatalogueEntry): CatalogueEntryState {
        val key = catalogueRowKey(entry)
        entryStates[key]?.let { state -> return state }
        val owned = rows.any { row -> catalogueRowKey(row.entry) == key && row.owned }
        return if (owned) CatalogueEntryState.InLibrary else CatalogueEntryState.NotDownloaded
    }
}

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
 * Cancelling stops the read and leaves nothing written. On success the bytes go
 * through the ordinary [BookLibrary.import] with the entry's [CatalogueOrigin],
 * the local-change signal tells **Sync** and export, the library is re-read, and
 * the entry becomes [CatalogueEntryState.InLibrary]. A failure becomes the
 * dismissible block and leaves the entry retryable.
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

    /** The text in the search field. */
    var query by mutableStateOf("")
        private set

    /** The languages the chips keep; never empty while the asset holds one. */
    var selectedLanguages by mutableStateOf(initialSelection(offeredLanguages, readingLanguages))
        private set

    /** The books a download imported, merged with the Library's own list so ownership survives a stale caller. */
    private var imported by mutableStateOf<List<Book>>(emptyList())

    /**
     * Every entry's download state, keyed by [catalogueRowKey]; an absent key is
     * [CatalogueEntryState.NotDownloaded].
     */
    private var downloads by mutableStateOf<Map<String, CatalogueEntryState>>(emptyMap())

    /** The live job per entry, so one entry never runs two transfers. */
    private val jobs = mutableMapOf<String, Job>()

    /** The attempt each entry's job belongs to, so a cancelled attempt cannot overwrite the next one's state. */
    private val attempts = mutableMapOf<String, Any>()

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
        val key = catalogueRowKey(entry)
        if (jobs[key]?.isActive == true) return
        val source = downloader
        val books = library
        if (source == null || books == null) {
            downloads = downloads + (key to failedState())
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
        key: String,
        token: Any,
        source: BookDownloader,
        books: BookLibrary,
    ) {
        val job = currentCoroutineContext()[Job]
        try {
            val bytes = source.download(entry.fileUrl) { progress -> report(key, token, progress) }
            val book = books.import(entry.fileName, bytes, origin = entry.origin())
            changes.contentChanged()
            imported = reload(books, book)
            settle(key, token, null)
        } catch (cancel: CancellationException) {
            settle(key, token, null)
            throw cancel
        } catch (_: Exception) { // The block says one honest sentence; the entry stays retryable.
            settle(key, token, failedState())
        } finally {
            if (jobs[key] === job) jobs.remove(key)
        }
    }

    /** Clears this attempt's entry, or leaves it in [failure] when the transfer or import failed. */
    private fun settle(key: String, token: Any, failure: CatalogueEntryState.Failed?) {
        if (attempts[key] !== token) return
        downloads = if (failure == null) downloads - key else downloads + (key to failure)
    }

    /**
     * Stops [entry]'s transfer and leaves the entry `Not downloaded`: the read is
     * cancelled, no bytes are imported, and the row and page return to idle.
     */
    fun cancel(entry: CatalogueEntry) {
        val key = catalogueRowKey(entry)
        attempts.remove(key)
        jobs.remove(key)?.cancel()
        downloads = downloads - key
    }

    /** Starts [entry]'s transfer again after a failure; a running or owned entry is left alone. */
    fun retry(entry: CatalogueEntry) {
        val key = catalogueRowKey(entry)
        if (downloads[key] is CatalogueEntryState.Failed) download(entry)
    }

    /** Dismisses [entry]'s failure block and returns the action to `Download`. */
    fun dismissFailure(entry: CatalogueEntry) {
        val key = catalogueRowKey(entry)
        if (downloads[key] is CatalogueEntryState.Failed) downloads = downloads - key
    }

    /** The screen's state for [books], the **Library**'s books whose origins mark entries owned. */
    fun state(books: List<Book> = emptyList()): CatalogueUiState {
        val all = (books + imported).distinctBy(Book::id)
        val owned = all.mapNotNull(Book::catalogue).mapTo(mutableSetOf()) { origin ->
            origin.source to origin.sourceId
        }
        val states = entries.associate { entry ->
            val key = catalogueRowKey(entry)
            key to when {
                (entry.source to entry.sourceId) in owned -> CatalogueEntryState.InLibrary
                else -> downloads[key] ?: CatalogueEntryState.NotDownloaded
            }
        }
        return CatalogueUiState(
            listing = CatalogueListing.of(entries, all, query, selectedLanguages),
            query = query,
            selectedLanguages = selectedLanguages,
            entryStates = states,
        )
    }

    /** Reports one chunk's progress to the attempt that owns it; a cancelled or replaced attempt is ignored. */
    private fun report(key: String, token: Any, progress: DownloadProgress) {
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
        /** The one sentence a failed transfer or import shows, from the language table. */
        fun failedState(): CatalogueEntryState.Failed =
            CatalogueEntryState.Failed(AppMessage.of(TextKey.CATALOGUE_DOWNLOAD_FAILED))

        /** The declared languages the asset offers, or every offered language when none is. */
        fun initialSelection(offered: List<String>, readingLanguages: List<String>): Set<String> {
            val declared = readingLanguages.toSet().intersect(offered.toSet())
            return declared.ifEmpty { offered.toSet() }
        }
    }
}
