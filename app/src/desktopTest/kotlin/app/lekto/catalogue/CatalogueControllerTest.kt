package app.lekto.catalogue

import app.lekto.LocalChanges
import app.lekto.core.book.Book
import app.lekto.core.book.BookFormat
import app.lekto.core.book.BookLibrary
import app.lekto.core.book.FinishedBook
import app.lekto.core.book.ImportException
import app.lekto.core.book.ImportProgress
import app.lekto.core.book.LibraryListing
import app.lekto.core.book.ReadingPosition
import app.lekto.core.book.ReadingProgress
import app.lekto.core.book.ReadingSession
import app.lekto.core.catalogue.CatalogueEntry
import app.lekto.core.catalogue.CatalogueOrigin
import app.lekto.core.catalogue.origin
import app.lekto.core.text.TextBlock
import app.lekto.testkit.BookDownloadResponse
import app.lekto.testkit.InMemoryBookDownloader
import app.lekto.testkit.TEST_EPUB_BYTES
import app.lekto.text.AppMessage
import app.lekto.text.TextKey
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * The Catalogue's download lifecycle (issue #363): the view state the list and the
 * book's page share, proven on the in-memory downloader and an in-memory
 * [BookLibrary]. A success imports the entry's own file name and **Catalogue
 * origin**, notifies the local-change signal and marks the entry owned; cancelling
 * returns it to idle with nothing written; a failure is a dismissible, retryable
 * block; and progress reaches the shared state.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@Suppress("TooManyFunctions") // One case per state transition; the list is the controller's whole surface.
class CatalogueControllerTest {

    private val entry = CatalogueEntry(
        source = "standard_ebooks",
        sourceId = "the-moonstone",
        title = "The Moonstone",
        author = "Wilkie Collins",
        language = "en",
        description = "A diamond, a household and a long night.",
        fileUrl = "https://standardebooks.test/the-moonstone.epub",
        pageUrl = "https://standardebooks.test/the-moonstone",
        fileName = "the-moonstone.epub",
        licence = "CC0-1.0",
    )

    @Test
    fun aDownloadImportsTheBytesWithTheEntrysNameAndOriginAndMarksItOwned() = runTest {
        val library = RecordingLibrary()
        val changes = LocalChanges()
        val events = mutableListOf<Unit>()
        val collect = launch(UnconfinedTestDispatcher(testScheduler)) {
            changes.content.collect { events += it }
        }
        val controller =
            controller(library, changes, InMemoryBookDownloader(BookDownloadResponse.Complete(TEST_EPUB_BYTES)))

        controller.download(entry)
        advanceUntilIdle()

        val imported = library.imports.single()
        assertEquals(entry.fileName, imported.fileName)
        assertContentEquals(TEST_EPUB_BYTES, imported.bytes)
        assertEquals(entry.origin(), imported.origin)
        assertEquals(CatalogueEntryState.InLibrary, controller.state(library.books()).stateOf(entry))
        assertTrue(events.isNotEmpty(), "sync and export hear the imported book")
        collect.cancel()
    }

    @Test
    fun cancellingReturnsTheEntryToIdleAndWritesNothing() = runTest {
        val library = RecordingLibrary()
        val downloader = InMemoryBookDownloader(
            BookDownloadResponse.Slow(firstChunk = TEST_EPUB_BYTES, rest = TEST_EPUB_BYTES),
        )
        val controller = controller(library, LocalChanges(), downloader)

        controller.download(entry)
        runCurrent()
        downloader.awaitStarted()
        assertIs<CatalogueEntryState.Downloading>(controller.state().stateOf(entry))

        controller.cancel(entry)
        runCurrent()
        downloader.awaitStopped()

        assertEquals(CatalogueEntryState.NotDownloaded, controller.state().stateOf(entry))
        assertTrue(library.imports.isEmpty(), "a cancelled transfer leaves no book behind")
    }

    @Test
    fun aFailureIsDismissibleAndRetryable() = runTest {
        val library = RecordingLibrary()
        val downloader = InMemoryBookDownloader(BookDownloadResponse.Status(404))
        val controller = controller(library, LocalChanges(), downloader)

        controller.download(entry)
        advanceUntilIdle()

        val failed = assertIs<CatalogueEntryState.Failed>(controller.state().stateOf(entry))
        assertEquals(AppMessage.of(TextKey.CATALOGUE_DOWNLOAD_FAILED), failed.message)

        controller.retry(entry)
        advanceUntilIdle()
        assertEquals(2, downloader.requests.size, "Retry asks the source again")
        assertIs<CatalogueEntryState.Failed>(controller.state().stateOf(entry))

        controller.dismissFailure(entry)
        assertEquals(CatalogueEntryState.NotDownloaded, controller.state().stateOf(entry))
    }

    @Test
    fun pressingDownloadTwiceStartsOnlyOneTransfer() = runTest {
        val downloader = InMemoryBookDownloader(
            BookDownloadResponse.Slow(firstChunk = TEST_EPUB_BYTES, rest = TEST_EPUB_BYTES),
        )
        val controller = controller(RecordingLibrary(), LocalChanges(), downloader)

        controller.download(entry)
        runCurrent()
        downloader.awaitStarted()
        controller.download(entry)
        runCurrent()

        assertEquals(1, downloader.requests.size, "one entry has one job")
        controller.cancel(entry)
        runCurrent()
    }

    @Test
    fun progressReachesTheSharedStateAsADeterminateFraction() = runTest {
        val downloader = InMemoryBookDownloader(
            BookDownloadResponse.Slow(firstChunk = TEST_EPUB_BYTES, rest = TEST_EPUB_BYTES),
        )
        val controller = controller(RecordingLibrary(), LocalChanges(), downloader)

        controller.download(entry)
        runCurrent()
        downloader.awaitStarted()

        val downloading = assertIs<CatalogueEntryState.Downloading>(controller.state().stateOf(entry))
        assertEquals(HALF_SHARE, downloading.fraction, SHARE_TOLERANCE)
        assertEquals(HALF_PERCENT, cataloguePercent(downloading.fraction))

        controller.cancel(entry)
        runCurrent()
    }

    @Test
    fun aFailedImportLeavesTheEntryFailedRatherThanOwned() = runTest {
        val library = RecordingLibrary(failure = ImportException("the vault refused it"))
        val controller =
            controller(library, LocalChanges(), InMemoryBookDownloader(BookDownloadResponse.Complete(TEST_EPUB_BYTES)))

        controller.download(entry)
        advanceUntilIdle()

        assertIs<CatalogueEntryState.Failed>(controller.state().stateOf(entry))
        assertTrue(library.books().isEmpty())
    }

    @Test
    fun aBuildWithNoDownloaderKeepsTheActionAndFailsHonestly() {
        val controller = CatalogueController(listOf(entry))

        assertEquals(CatalogueEntryState.NotDownloaded, controller.state().stateOf(entry))

        controller.download(entry)

        assertIs<CatalogueEntryState.Failed>(controller.state().stateOf(entry))
    }

    private fun TestScope.controller(
        library: BookLibrary,
        changes: LocalChanges,
        downloader: app.lekto.core.catalogue.BookDownloader?,
    ): CatalogueController = CatalogueController(
        entries = listOf(entry),
        library = library,
        changes = changes,
        downloader = downloader,
        dispatcher = StandardTestDispatcher(testScheduler),
        scope = this,
    )
}

/** A [BookLibrary] held in memory that records exactly what a Catalogue import handed it. */
@Suppress("TooManyFunctions") // It stands in for the whole BookLibrary seam; one function per member.
private class RecordingLibrary(private val failure: Exception? = null) : BookLibrary {

    data class Imported(val fileName: String, val bytes: ByteArray, val origin: CatalogueOrigin?)

    val imports: MutableList<Imported> = mutableListOf()
    private val stored: MutableList<Book> = mutableListOf()

    override fun books(): List<Book> = stored.toList()

    override fun listing(): LibraryListing = LibraryListing.of(books = books(), lastReadByBook = emptyMap())

    override fun import(
        fileName: String,
        bytes: ByteArray,
        onProgress: (ImportProgress) -> Unit,
        origin: CatalogueOrigin?,
    ): Book {
        failure?.let { throw it }
        val book = Book(
            id = "b${stored.size + 1}",
            title = fileName.substringBeforeLast('.'),
            language = "en",
            format = BookFormat.ofFileName(fileName) ?: BookFormat.EPUB,
            fileName = fileName,
            author = null,
            catalogue = origin,
        )
        imports += Imported(fileName, bytes.copyOf(), origin)
        stored += book
        return book
    }

    override fun delete(id: String) {
        stored.removeAll { book -> book.id == id }
    }

    override fun open(id: String): ReadingSession? = null

    override fun cover(bookId: String): ByteArray? = null

    override fun position(bookId: String): ReadingPosition? = null

    override fun snippet(bookId: String): String? = null

    override fun finished(bookId: String): FinishedBook? = null

    override fun markFinished(bookId: String) = Unit

    override fun markUnfinished(bookId: String) = Unit

    override fun measure(bookId: String): ReadingProgress? = null

    override fun savePosition(position: ReadingPosition, blocks: List<TextBlock>) = Unit
}

/** The slow fake's first chunk is half its body, so the determinate share is exactly one half. */
private const val HALF_SHARE = 0.5f
private const val HALF_PERCENT = 50

/** A float comparison's slack, well below the whole percentage. */
private const val SHARE_TOLERANCE = 0.001f
