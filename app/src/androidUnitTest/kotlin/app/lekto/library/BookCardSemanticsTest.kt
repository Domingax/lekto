package app.lekto.library

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertRangeInfoEquals
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import app.lekto.core.book.Book
import app.lekto.core.book.BookFormat
import app.lekto.core.book.BookOwner
import app.lekto.core.book.BookProgress
import app.lekto.core.book.LibraryListing
import app.lekto.core.book.LibraryRow
import app.lekto.core.book.ReadingState
import app.lekto.testkit.listingOf
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The whole percentage the measured-card tests use; [FULL_PERCENT] is its denominator. */
private const val MEASURED_PERCENT = 28
private const val FULL_PERCENT = 100

/**
 * The Library card on a **simulated Android runtime** (issues #196, #200, #287,
 * #337): the same-named twin of `app/desktopTest`'s `BookCardSemanticsTest`. A
 * screen reader reaches the title, the **Author**, the Reading state, the
 * percentage or `Finished`, the **Sample** mark and the delete action exactly as
 * it did on the row, and the format and the file name never reach the shelf.
 */
@RunWith(RobolectricTestRunner::class)
@Suppress("TooManyFunctions") // One test per behaviour; the list is the card's.
@Config(sdk = [36]) // `android-compileSdk`; Robolectric 4.16 supports API 36.
class BookCardSemanticsTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val book = Book(
        id = "b1",
        title = "The Lantern Keeper",
        language = "en",
        format = BookFormat.EPUB,
        fileName = "lantern.epub",
    )

    private val authoredBook = Book(
        id = "b4",
        title = "Le Petit Prince",
        language = "fr",
        format = BookFormat.EPUB,
        fileName = "petit-prince.epub",
        author = "Antoine de Saint-Exupéry",
    )

    @Test
    fun aMeasuredReadingProgressShowsItsWholePercentageAndRule() {
        compose.setContent { Library(stateWith(BookProgress.Measured(MEASURED_PERCENT))) }

        compose.onNodeWithText("$MEASURED_PERCENT %").assertIsDisplayed()
        // The rule fills to the same whole percentage the line says (issue #196).
        // It is read from the unmerged tree: the card's clickable frame merges its
        // children, and the rule is a child with no text of its own.
        compose.onNodeWithTag(libraryProgressTag(book.id), useUnmergedTree = true)
            .assertRangeInfoEquals(
                ProgressBarRangeInfo(current = MEASURED_PERCENT / FULL_PERCENT.toFloat(), range = 0f..1f),
            )
        compose.onNodeWithText(book.fileName).assertDoesNotExist()
        // The format left the card: it names the file's provenance, not the book (issue #287).
        compose.onNodeWithText(BookFormat.EPUB.name).assertDoesNotExist()
    }

    @Test
    fun aBookWithNoReadingPositionSaysNotStartedWithoutARule() {
        compose.setContent { Library(books(book)) }

        compose.onNodeWithText("Not started").assertIsDisplayed()
        compose.onNodeWithTag(libraryProgressTag(book.id), useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithText(book.fileName).assertDoesNotExist()
    }

    @Test
    fun aBookAwaitingMeasurementShowsTheUnknownStateWithoutARule() {
        compose.setContent { Library(stateWith(BookProgress.Unmeasured)) }

        compose.onNodeWithText("…")
            .assertIsDisplayed()
            .assertContentDescriptionEquals("Reading progress is being measured.")
        compose.onNodeWithTag(libraryProgressTag(book.id), useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun aFinishedCardSaysFinishedAloneWhenTheBookNamesNoAuthor() {
        compose.setContent { Library(finishedState(book)) }

        // Exact, not a substring: a leading separator would pass a `contains` check (issue #287).
        compose.onNode(
            hasText("Finished") and hasAnyAncestor(hasTestTag(libraryRowTag(book.id))),
            useUnmergedTree = true,
        ).assertTextEquals("Finished")
        compose.onNodeWithTag(libraryProgressTag(book.id), useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun anAuthoredCardNamesItsAuthorBeforeThePercentage() {
        compose.setContent { Library(authoredStateWith(BookProgress.Measured(MEASURED_PERCENT))) }

        compose.onNodeWithText("Antoine de Saint-Exupéry · $MEASURED_PERCENT %").assertIsDisplayed()
        compose.onNodeWithText(BookFormat.EPUB.name).assertDoesNotExist()
    }

    @Test
    fun anAuthoredUnreadCardNamesItsAuthorBeforeNotStarted() {
        compose.setContent { Library(books(authoredBook)) }

        compose.onNodeWithText("Antoine de Saint-Exupéry · Not started").assertIsDisplayed()
    }

    @Test
    fun anAuthoredUnmeasuredCardNamesItsAuthorBeforeTheEllipsis() {
        compose.setContent { Library(authoredStateWith(BookProgress.Unmeasured)) }

        compose.onNodeWithText("Antoine de Saint-Exupéry · …")
            .assertIsDisplayed()
            .assertContentDescriptionEquals("Reading progress is being measured.")
    }

    @Test
    fun anAuthoredFinishedCardNamesItsAuthorBeforeFinished() {
        compose.setContent {
            Library(
                LibraryUiState(
                    listing = listingOf(
                        others = listOf(authoredBook),
                        readingStateByBook = mapOf(authoredBook.id to ReadingState.FINISHED),
                    ),
                    selectedStates = ReadingState.entries.toSet(),
                ),
            )
        }

        compose.onNodeWithText("Antoine de Saint-Exupéry · Finished").assertIsDisplayed()
        compose.onNodeWithTag(libraryProgressTag(authoredBook.id), useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun aCardIsOneItemThatNamesItsTitleAuthorAndState() {
        compose.setContent { Library(authoredStateWith(BookProgress.Measured(MEASURED_PERCENT))) }

        compose.onNodeWithTag(libraryRowTag(authoredBook.id))
            .assertTextContains(authoredBook.title, substring = true)
            .assertTextContains("Antoine de Saint-Exupéry", substring = true)
            .assertTextContains("$MEASURED_PERCENT %", substring = true)
    }

    @Test
    fun aSampleCardCarriesItsMark() {
        compose.setContent {
            Library(
                LibraryUiState(
                    listing = LibraryListing(lastRead = listOf(sampleBookRow)),
                    selectedStates = ReadingState.entries.toSet(),
                ),
            )
        }

        compose.onNodeWithTag(librarySampleMarkTag(sampleBookRow.book.id), useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithTag(libraryRowTag(sampleBookRow.book.id))
            .assertTextContains(sampleBookRow.book.title, substring = true)
    }

    @Test
    fun aCardOffersDeleteToAScreenReader() {
        compose.setContent { Library(books(book)) }

        val actions = compose.onNodeWithTag(libraryRowTag(book.id))
            .fetchSemanticsNode()
            .config[SemanticsActions.CustomActions]
        compose.runOnIdle { actions.single { action -> action.label == "Delete" }.action() }

        // The accessibility action is the same path as the gesture: it only asks.
        compose.onNodeWithText("Delete « The Lantern Keeper »?").assertIsDisplayed()
    }

    /** A vault row for [book] with [progress] and [state], so a test can render each card case. */
    private fun row(
        book: Book,
        progress: BookProgress = BookProgress.NotStarted,
        state: ReadingState = ReadingState.UNREAD,
    ): LibraryRow = LibraryRow(book = book, owner = BookOwner.Vault, progress = progress, state = state)

    /** A state whose books are all unread, so only the title list shows. */
    private fun books(vararg books: Book): LibraryUiState =
        LibraryUiState(listing = LibraryListing(others = books.map { book -> row(book) }))

    /** A state whose one book carries [progress], so a test can render each card state. */
    private fun stateWith(progress: BookProgress): LibraryUiState =
        LibraryUiState(listing = LibraryListing(others = listOf(row(book, progress))))

    /** A state whose one authored book carries [progress]. */
    private fun authoredStateWith(progress: BookProgress): LibraryUiState =
        LibraryUiState(listing = LibraryListing(others = listOf(row(authoredBook, progress))))

    /** A state whose one book is declared finished, with its own book so the chips stay on. */
    private fun finishedState(book: Book): LibraryUiState = LibraryUiState(
        listing = LibraryListing(others = listOf(row(book, state = ReadingState.FINISHED))),
        selectedStates = ReadingState.entries.toSet(),
    )

    /** The shelf's one **Sample book** card (issue #278). */
    private val sampleBookRow = LibraryRow(
        owner = BookOwner.Sample,
        book = Book(
            id = "sample:en",
            title = "A Test Sample",
            language = "en",
            format = BookFormat.TXT,
            fileName = "sample-en.txt",
            author = "Test Author",
        ),
        progress = BookProgress.NotStarted,
        state = ReadingState.UNREAD,
    )

    @Composable
    private fun Library(state: LibraryUiState) {
        MaterialTheme {
            LibraryScreen(
                state = state,
                actions = LibraryActions(),
                modifier = Modifier.size(width = 360.dp, height = 640.dp),
            )
        }
    }
}
