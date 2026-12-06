package app.lekto.library

import app.lekto.core.book.Book
import app.lekto.core.book.BookFormat
import app.lekto.core.book.BookProgress
import app.lekto.core.book.ImportException
import app.lekto.core.book.ReadingState
import app.lekto.testkit.InMemoryLibrary
import app.lekto.text.AppMessage
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The library controller as a view adapter (issue #408): imports and removals
 * run off the main thread, progress reaches the state, a failure lands as a
 * message instead of an exception, and the app stays usable afterwards (issue
 * #15).
 *
 * The shelf's own facts — the rows' owners, the `sample:` routing and the sync
 * signal — are the **Library** module's and are proved in `core`'s
 * `LibraryTest`; this suite keeps the view state and the async behaviour over
 * the one shared testkit fake.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@Suppress("TooManyFunctions") // One test per behaviour; the list is the controller's.
class LibraryControllerTest {

    private fun controller(library: InMemoryLibrary, scope: kotlinx.coroutines.test.TestScope): LibraryController =
        LibraryController(library, StandardTestDispatcher(scope.testScheduler), scope)

    @Test
    fun aBookImportedThroughTheControllerAppearsInTheList() = runTest {
        val library = InMemoryLibrary()
        val controller = controller(library, this)

        controller.import("book.epub", byteArrayOf(1))
        advanceUntilIdle()

        assertEquals(library.books(), controller.state.value.books)
        assertEquals(false, controller.state.value.importing)
        assertNull(controller.state.value.error)
    }

    @Test
    fun aFinishedImportLeavesProgressAtOne() = runTest {
        val library = InMemoryLibrary()
        val controller = controller(library, this)

        controller.import("book.epub", byteArrayOf(1))
        advanceUntilIdle()

        assertEquals(1f, controller.state.value.progress)
    }

    @Test
    fun aFailedImportIsCapturedAsAnErrorAndStopsImporting() = runTest {
        val library = InMemoryLibrary(failure = ImportException("Could not read 'broken.epub'."))
        val controller = controller(library, this)

        controller.import("broken.epub", byteArrayOf(1))
        advanceUntilIdle()

        assertEquals(false, controller.state.value.importing)
        assertEquals(AppMessage.external("Could not read 'broken.epub'."), controller.state.value.error)
    }

    @Test
    fun dismissingAnErrorClearsItAndLeavesTheLibraryUsable() = runTest {
        val library = InMemoryLibrary(failure = ImportException("nope"))
        val controller = controller(library, this)
        controller.import("broken.epub", byteArrayOf(1))
        advanceUntilIdle()

        controller.dismissError()

        assertNull(controller.state.value.error)
    }

    @Test
    fun progressReportedByTheImportReachesTheState() = runTest {
        val library = InMemoryLibrary(progress = REPORTED_PROGRESS)
        val controller = controller(library, this)

        controller.import("book.epub", byteArrayOf(1))
        advanceUntilIdle()

        assertTrue(controller.state.value.progress >= REPORTED_PROGRESS)
    }

    @Test
    fun aRefreshReportsALoadingShelfWhileItReadsTheVault() = runTest {
        // The vault read runs off the caller's thread, so an empty shelf shows
        // skeleton rows rather than claiming it holds no book (issue #208). The
        // state is observed from inside the read: that is the moment a real
        // dispatcher leaves it visible.
        val library = InMemoryLibrary()
        val controller = controller(library, this)
        library.isLoading = { controller.state.value.loading }

        controller.refresh()
        advanceUntilIdle()

        assertTrue(library.readWhileLoading, "the shelf must say it is loading while it reads")
        assertFalse(controller.state.value.loading, "the list landed")
    }

    @Test
    fun aRefreshPicksUpBooksStoredOutsideTheController() = runTest {
        val library = InMemoryLibrary()
        val controller = controller(library, this)

        // A vault import replaces the store under the controller; it only sees
        // the restored book after a refresh (issue #20).
        library.recognize(Book("b1", "Restored", "en", BookFormat.TXT, "restored.txt"))
        controller.refresh()
        advanceUntilIdle()

        assertEquals(listOf("b1"), controller.state.value.books.map { book -> book.id })
    }

    @Test
    fun aRefreshPicksUpTheReadingOrderFromTheVault() = runTest {
        val library = InMemoryLibrary().apply {
            recognize(book("b1"))
            recognize(book("b2"))
            markRead("b2")
        }
        val controller = controller(library, this)

        // Reading b1 later, outside the controller, moves it to the front on the
        // next refresh — what the app does when the reader hands back (issue #188).
        library.markRead("b1")
        controller.refresh()
        advanceUntilIdle()

        assertEquals(listOf("b1", "b2"), controller.state.value.listing.lastRead.map { row -> row.book.id })
        assertEquals(emptyList(), controller.state.value.listing.others)
    }

    @Test
    fun aQueryNarrowsTheListedBooksAndFlagsTheSearch() = runTest {
        val library = InMemoryLibrary().apply {
            recognize(book("b1", "The Lantern Keeper"))
            recognize(book("b2", "A Smaller Book"))
        }
        val controller = controller(library, this)

        controller.search("small")

        assertEquals(listOf("b2"), controller.state.value.visibleRows.map { row -> row.book.id })
        assertTrue(controller.state.value.searching)
    }

    @Test
    fun clearingTheSearchRestoresTheWholeList() = runTest {
        val library = InMemoryLibrary().apply {
            recognize(book("b1", "The Lantern Keeper"))
            recognize(book("b2", "A Smaller Book"))
        }
        val controller = controller(library, this)
        controller.search("small")

        controller.clearSearch()

        assertEquals(listOf("b2", "b1"), controller.state.value.visibleRows.map { row -> row.book.id })
        assertFalse(controller.state.value.searching)
    }

    @Test
    fun aRefreshKeepsTheQueryTheReaderTyped() = runTest {
        val library = InMemoryLibrary().apply {
            recognize(book("b1", "The Lantern Keeper"))
            recognize(book("b2", "A Smaller Book"))
        }
        val controller = controller(library, this)
        controller.search("small")

        controller.refresh()
        advanceUntilIdle()

        assertEquals("small", controller.state.value.query)
        assertEquals(listOf("b2"), controller.state.value.visibleRows.map { row -> row.book.id })
    }

    @Test
    fun deletingABookRemovesItFromTheList() = runTest {
        val library = InMemoryLibrary().apply { recognize(book("b1")) }
        val controller = controller(library, this)

        controller.delete("b1")
        advanceUntilIdle()

        assertEquals(emptyList(), controller.state.value.books)
        assertNull(controller.state.value.error)
    }

    @Test
    fun aDeleteRunsOffTheCallersThread() = runTest {
        val library = InMemoryLibrary().apply { recognize(book("b1")) }
        val controller = controller(library, this)

        controller.delete("b1")

        // The blocking vault write is launched on the injected dispatcher, not
        // run on the caller's thread (docs/development.md, "Deterministic seams").
        assertEquals(listOf("b1"), library.books().map { book -> book.id })
        advanceUntilIdle()
        assertEquals(emptyList(), library.books())
    }

    @Test
    fun aFailedDeleteIsCapturedAsAnErrorAndLeavesTheBookListed() = runTest {
        val library = InMemoryLibrary(deleteFailure = RuntimeException("Could not delete 'Lantern'."))
            .apply { recognize(book("b1")) }
        val controller = controller(library, this)

        controller.delete("b1")
        advanceUntilIdle()

        assertEquals(AppMessage.external("Could not delete 'Lantern'."), controller.state.value.error)
        assertEquals(listOf("b1"), controller.state.value.books.map { book -> book.id })
    }

    @Test
    fun aKnownLengthIsListedAsAPercentageWithoutMeasuring() = runTest {
        val library = InMemoryLibrary().apply {
            recognize(book("b1"))
            readAt("b1", offset = KNOWN_OFFSET, length = MEASURED_LENGTH)
        }

        val controller = controller(library, this)
        advanceUntilIdle()

        assertEquals(BookProgress.Measured(KNOWN_PERCENT), controller.state.value.listing.rowOf("b1")?.progress)
        assertEquals(emptyList(), library.measured, "a known length needs no measurement")
    }

    @Test
    fun aMissingLengthIsMeasuredOffTheCallersThread() = runTest {
        val library = InMemoryLibrary().apply {
            recognize(book("b1"))
            readAt("b1", offset = MEASURED_OFFSET)
        }

        val controller = controller(library, this)

        // Construction listed the shelf and scheduled the repair in the
        // background; it did not measure anything on the calling thread (issue
        // #196).
        assertEquals(BookProgress.Unmeasured, controller.state.value.listing.rowOf("b1")?.progress)
        assertEquals(emptyList(), library.measured)

        advanceUntilIdle()

        assertEquals(BookProgress.Measured(MEASURED_PERCENT), controller.state.value.listing.rowOf("b1")?.progress)
        assertEquals(listOf("b1"), library.measured)
    }

    @Test
    fun aFailedMeasurementLeavesTheRowUnmeasured() = runTest {
        val library = InMemoryLibrary(measureFailure = true).apply {
            recognize(book("b1"))
            readAt("b1", offset = MEASURED_OFFSET)
        }

        val controller = controller(library, this)
        advanceUntilIdle()

        assertEquals(BookProgress.Unmeasured, controller.state.value.listing.rowOf("b1")?.progress)
    }

    @Test
    fun aFailedMeasurementIsNotRetriedOnEveryRefresh() = runTest {
        // A parse that fails will not heal by itself, so a return to the Library
        // must not re-parse the whole book every time (issue #196).
        val library = InMemoryLibrary(measureFailure = true).apply {
            recognize(book("b1"))
            readAt("b1", offset = MEASURED_OFFSET)
        }
        val controller = controller(library, this)
        advanceUntilIdle()

        controller.refresh()
        advanceUntilIdle()

        assertEquals(listOf("b1"), library.measured)
    }

    @Test
    fun theLibraryOpensOnUnreadAndInProgress() = runTest {
        val controller = controller(InMemoryLibrary(), this)

        // What is still to read leads; finished books appear when the reader adds
        // the state (issue #200; docs/design.md §7.1).
        assertEquals(setOf(ReadingState.UNREAD, ReadingState.IN_PROGRESS), controller.state.value.selectedStates)
    }

    @Test
    fun aFinishedBookIsHiddenByDefaultAndShownWhenFinishedIsSelected() = runTest {
        val library = InMemoryLibrary().apply {
            recognize(book("b1", "Lantern"))
            recognize(book("b2", "Smaller"))
            recognize(book("b3", "Read"))
            setFinished("b3", finished = true)
        }
        val controller = controller(library, this)

        assertEquals(listOf("b1", "b2"), controller.state.value.visibleRows.map { row -> row.book.id })

        controller.toggleState(ReadingState.FINISHED)

        assertEquals(listOf("b1", "b3", "b2"), controller.state.value.visibleRows.map { row -> row.book.id })
    }

    @Test
    fun aStateCanBeTurnedOffButTheLastSelectedOneCannot() = runTest {
        val controller = controller(InMemoryLibrary(), this)

        controller.toggleState(ReadingState.IN_PROGRESS)
        assertEquals(setOf(ReadingState.UNREAD), controller.state.value.selectedStates)

        controller.toggleState(ReadingState.UNREAD)

        // The shelf never shows nothing because a narrowing tap went one too far;
        // Show all books is the way back to everything (issue #200).
        assertEquals(setOf(ReadingState.UNREAD), controller.state.value.selectedStates)
    }

    @Test
    fun showAllBooksSelectsEveryStateAndClearsTheQuery() = runTest {
        val library = InMemoryLibrary().apply { recognize(book("b1", "Lantern")) }
        val controller = controller(library, this)
        controller.search("lant")
        controller.toggleState(ReadingState.UNREAD)

        controller.showAllBooks()

        assertEquals(ReadingState.entries.toSet(), controller.state.value.selectedStates)
        assertEquals("", controller.state.value.query)
    }

    @Test
    fun theFilterAndTheQueryApplyTogether() = runTest {
        val library = InMemoryLibrary().apply {
            recognize(book("b1", "The Lantern Keeper"))
            recognize(book("b2", "A Smaller Book"))
        }
        val controller = controller(library, this)

        controller.toggleState(ReadingState.UNREAD)
        controller.search("smaller")

        assertEquals(emptyList(), controller.state.value.visibleRows)
        assertFalse(controller.state.value.everyBookIsFinished)
    }

    @Test
    fun aShelfWhoseBooksAreAllFinishedSaysSoWhenTheFilterHidesThem() = runTest {
        val library = InMemoryLibrary().apply {
            recognize(book("b1", "Lantern"))
            setFinished("b1", finished = true)
        }
        val controller = controller(library, this)

        assertEquals(emptyList(), controller.state.value.visibleRows)
        assertTrue(controller.state.value.everyBookIsFinished)
    }

    @Test
    fun aMaterialisedSampleIsAShelfRowBesideTheVaultsBooks() = runTest {
        val library = InMemoryLibrary(
            samples = app.lekto.core.sample.SampleCatalogContent(
                listOf(app.lekto.testkit.testSample(language = "fr")),
            ),
        )
        val controller = controller(library, this)
        library.materialise("fr")
        controller.refresh()
        advanceUntilIdle()

        assertEquals("sample:fr", controller.state.value.sample?.book?.id)
        // It is beside the vault's books, not one of them: the Languages counts
        // and the export read `books`, and neither can see the sample (issue #278).
        assertEquals(emptyList(), controller.state.value.books)
        assertTrue(controller.state.value.vaultEmpty)
        assertTrue(controller.state.value.hasRows)
    }
}

/** A book with [id] and [title], so a controller test has something to list and delete. */
private fun book(id: String, title: String = "Lantern"): Book =
    Book(id, title, "en", BookFormat.TXT, "${title.lowercase().replace(' ', '-')}.txt")

/** The progress the fake import reports mid-way, below the final 1.0. */
private const val REPORTED_PROGRESS = 0.4f

/** The rendered length the fake measures. */
private const val MEASURED_LENGTH = 1000

/** A position in the fake's 1000-character book, and the percentage it should read. */
private const val KNOWN_OFFSET = 250
private const val KNOWN_PERCENT = 25
private const val MEASURED_OFFSET = 280
private const val MEASURED_PERCENT = 28
