package app.lekto.library

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import app.lekto.core.book.Book
import app.lekto.core.book.BookFormat
import app.lekto.core.book.BookOwner
import app.lekto.core.book.BookProgress
import app.lekto.core.book.LibraryListing
import app.lekto.core.book.LibraryRow
import app.lekto.core.book.ReadingState
import app.lekto.testkit.listingOf
import app.lekto.text.AppMessage
import app.lekto.text.LocalAppTexts
import app.lekto.text.appTextsFor
import app.lekto.ui.CONFIRM_DIALOG_CANCEL_TAG
import app.lekto.ui.CONFIRM_DIALOG_CONFIRM_TAG
import app.lekto.ui.SNACKBAR_CLOSE_TAG
import kotlin.test.Test
import kotlin.test.assertTrue

/** The whole percentage the finished-card test uses. */
private const val MEASURED_PERCENT = 28

/** How far the desktop drag test pulls a card, in pixels: most of a phone-wide card. */
private const val DRAG_DISTANCE = 200f

/** The shelf's width in the grid test: wider than three 300 dp cards, so the grid must grow columns. */
private val WIDE_SHELF_WIDTH = 1052.dp

/**
 * The library screen's behaviour through semantics (issue #15): the empty state,
 * the book list and its open tap, the inline import progress, the failure
 * snackbar with a way to dismiss it, and the delete action behind its
 * confirmation (issue #131; ADR-0059).
 */
@OptIn(ExperimentalTestApi::class)
@Suppress("LargeClass", "TooManyFunctions") // One test per behaviour; the list is the screen's.
class LibraryScreenSemanticsTest {

    private val book = Book(
        id = "b1",
        title = "The Lantern Keeper",
        language = "en",
        format = BookFormat.EPUB,
        fileName = "lantern.epub",
    )

    private val otherBook = Book(
        id = "b2",
        title = "A Smaller Book",
        language = "en",
        format = BookFormat.TXT,
        fileName = "smaller.txt",
    )

    @Test
    fun showsTheEmptyStateUntilABookExists() = runComposeUiTest {
        setContent { Library(LibraryUiState()) }

        onNodeWithText("No books yet").assertIsDisplayed()
        onNodeWithText("An EPUB or a text file", substring = true).assertIsDisplayed()
        onNodeWithTag(LIBRARY_SKELETONS_TAG).assertDoesNotExist()
    }

    @Test
    fun theEmptyStateCarriesTheImportAction() = runComposeUiTest {
        // The filled button is the empty state's, and the header keeps its word
        // to itself so the action is not offered twice (issue #208).
        var imported = false
        setContent { Library(LibraryUiState(), onImport = { imported = true }) }

        onNodeWithTag(LIBRARY_EMPTY_IMPORT_TAG).assertIsDisplayed().performClick()

        assertTrue(imported, "the empty state's one action imports")
    }

    @Test
    fun aShelfBeingReadShowsSkeletonCardsAndNotTheEmptyMessage() = runComposeUiTest {
        setContent { Library(LibraryUiState(loading = true)) }

        onNodeWithTag(LIBRARY_SKELETONS_TAG)
            .assertIsDisplayed()
            .assertContentDescriptionEquals("Loading your books")
        onNodeWithText("No books yet").assertDoesNotExist()
    }

    @Test
    fun listsBooksAndOpensTheTappedOne() = runComposeUiTest {
        var opened: Book? = null
        setContent { Library(books(book), onOpen = { opened = it }) }

        onNodeWithText("The Lantern Keeper").assertIsDisplayed()
        onNodeWithText("The Lantern Keeper").performClick()

        kotlin.test.assertEquals(book, opened)
    }

    @Test
    fun showsProgressWhileImporting() = runComposeUiTest {
        setContent { Library(LibraryUiState(importing = true, progress = 0.4f)) }

        onNodeWithText("Importing", substring = true).assertIsDisplayed()
        // A first import is not an empty shelf, and not a list being read: its
        // progress is the state, so neither the empty words nor a second action
        // stands under it (issue #208).
        onNodeWithText("No books yet").assertDoesNotExist()
        onNodeWithTag(LIBRARY_EMPTY_IMPORT_TAG).assertDoesNotExist()
        onNodeWithTag(LIBRARY_SKELETONS_TAG).assertDoesNotExist()
    }

    @Test
    fun reportsAFailureAndDismissesIt() = runComposeUiTest {
        var dismissed = false
        setContent {
            Library(
                LibraryUiState(error = AppMessage.external("Could not read 'broken.epub'.")),
                onDismissError = { dismissed = true },
            )
        }

        onNodeWithText("Could not read 'broken.epub'.", substring = true).assertIsDisplayed()
        onNodeWithTag(SNACKBAR_CLOSE_TAG).performClick()

        kotlin.test.assertTrue(dismissed)
    }

    @Test
    fun theHeaderImportIsDisabledWhileImporting() = runComposeUiTest {
        setContent {
            Library(LibraryUiState(listing = listingOf(others = listOf(book)), importing = true))
        }

        onNodeWithText("Import").assertIsNotEnabled()
    }

    @Test
    fun theDeleteActionAsksForConfirmationBeforeDeleting() = runComposeUiTest {
        // The mouse idiom on desktop: the trash is not on the shelf until the
        // reader points at the card, and it only ever asks — the vault is
        // untouched until the dialog is confirmed (issue #208).
        var deleted: Book? = null
        setContent { Library(books(book), onDelete = { deleted = it }) }

        onNodeWithTag(libraryDeleteTag(book.id)).assertDoesNotExist()
        onNodeWithTag(libraryRowTag(book.id)).performMouseInput { moveTo(center) }
        onNodeWithTag(libraryDeleteTag(book.id)).assertIsDisplayed().performClick()

        onNodeWithText("Delete « The Lantern Keeper »?").assertIsDisplayed()
        // The file name left the card (issue #196), so the confirmation is where it
        // still identifies the imported file.
        onNodeWithText("lantern.epub", substring = true).assertIsDisplayed()
        onNodeWithText("This cannot be undone.", substring = true).assertIsDisplayed()
        kotlin.test.assertNull(deleted, "the vault must be untouched until the user confirms")
    }

    @Test
    fun aDragDoesNotDeleteOnDesktop() = runComposeUiTest {
        // The swipe is the touch idiom and only that: on a pointer platform a
        // dragged card must not open the confirmation (issue #208 review).
        var deleted: Book? = null
        setContent { Library(books(book), onDelete = { deleted = it }) }

        onNodeWithTag(libraryRowTag(book.id)).performMouseInput {
            press()
            moveBy(Offset(x = -DRAG_DISTANCE, y = 0f))
            release()
        }

        onNodeWithText("Delete « The Lantern Keeper »?").assertDoesNotExist()
        kotlin.test.assertNull(deleted)
    }

    @Test
    fun confirmingTheDialogDeletesTheBook() = runComposeUiTest {
        var deleted: Book? = null
        setContent { Library(books(book), onDelete = { deleted = it }) }

        onNodeWithTag(libraryRowTag(book.id)).performMouseInput { moveTo(center) }
        onNodeWithTag(libraryDeleteTag(book.id)).performClick()
        onNodeWithTag(CONFIRM_DIALOG_CONFIRM_TAG).performClick()

        kotlin.test.assertEquals(book, deleted)
    }

    @Test
    fun cancellingTheDialogLeavesTheBook() = runComposeUiTest {
        var deleted: Book? = null
        setContent { Library(books(book), onDelete = { deleted = it }) }

        onNodeWithTag(libraryRowTag(book.id)).performMouseInput { moveTo(center) }
        onNodeWithTag(libraryDeleteTag(book.id)).performClick()
        onNodeWithTag(CONFIRM_DIALOG_CANCEL_TAG).performClick()

        onNodeWithText("Delete « The Lantern Keeper »?").assertDoesNotExist()
        kotlin.test.assertNull(deleted)
    }

    @Test
    fun theSearchFieldIsHiddenUntilTheVaultHoldsABook() = runComposeUiTest {
        setContent { Library(LibraryUiState()) }

        onNodeWithTag(LIBRARY_SEARCH_TAG).assertDoesNotExist()
    }

    @Test
    fun typingInTheFieldRaisesTheQuery() = runComposeUiTest {
        var query: String? = null
        setContent { Library(books(book), onSearch = { typed -> query = typed }) }

        // The label names the field for a screen reader, and the field waits to be
        // asked rather than taking focus on arrival.
        onNodeWithText("Search").assertIsDisplayed()
        onNodeWithTag(LIBRARY_SEARCH_TAG).assertIsNotFocused()

        onNodeWithTag(LIBRARY_SEARCH_TAG).performTextInput("lant")

        kotlin.test.assertEquals("lant", query)
    }

    @Test
    fun noMatchNamesTheQueryBackAndOffersToClearIt() = runComposeUiTest {
        var cleared = false
        setContent {
            Library(
                LibraryUiState(listing = listingOf(others = listOf(book)), query = "zzz"),
                onClearSearch = { cleared = true },
            )
        }

        onNodeWithText("No books match \"zzz\".").assertIsDisplayed()
        onNodeWithText("Clear search").assertHasClickAction().performClick()

        kotlin.test.assertTrue(cleared)
    }

    @Test
    fun theImportActionSitsBesideTheTitleAndTheSectionsDoNot() = runComposeUiTest {
        // Import is the Library's action and never a section (issue #185): once
        // there is a shelf it is a word beside the title, and the way to another
        // section is the shell's bar, not this header.
        var imported = false
        setContent { Library(books(book), onImport = { imported = true }) }

        onNodeWithText("Import").assertIsDisplayed().assertHasClickAction().performClick()

        assertTrue(imported, "the word beside the title imports")
        onNodeWithText("Settings").assertDoesNotExist()
        onNodeWithText("Vocabulary").assertDoesNotExist()
    }

    @Test
    fun theHeaderKeepsItsTitleAndActionReadableInFrench() = runComposeUiTest {
        // The French title is wider than the English one, so on a phone the action
        // wraps below it rather than being squeezed into a one-character column
        // (ADR-0034).
        setContent {
            CompositionLocalProvider(LocalAppTexts provides appTextsFor("fr")) {
                Library(books(book))
            }
        }

        onNodeWithText("Bibliothèque").assertIsDisplayed()
        val importer = onNodeWithText("Importer").assertIsDisplayed().getBoundsInRoot()
        assertTrue(importer.bottom - importer.top < 80.dp, "the action must stay on one line: $importer")
        onNodeWithText("Langues").assertDoesNotExist()
        onNodeWithText("Réglages").assertDoesNotExist()
    }

    @Test
    fun aCardShowsItsLanguageVignetteAndItsTitle() = runComposeUiTest {
        // The vignette's hue is decoration; its two letters are the signal, and
        // there are no covers because a Book carries none (issue #208).
        val french = Book(
            id = "b3",
            title = "Le Petit Prince",
            language = "fr",
            format = BookFormat.EPUB,
            fileName = "petit-prince.epub",
        )
        setContent { Library(books(french)) }

        onNodeWithText("FR").assertIsDisplayed()
        onNodeWithText(french.title).assertIsDisplayed()
    }

    @Test
    fun aCardIsAtLeastTheMinimumTouchTargetTall() = runComposeUiTest {
        setContent { Library(books(book)) }

        val card = onNodeWithTag(libraryRowTag(book.id)).getBoundsInRoot()

        assertTrue(card.bottom - card.top >= 48.dp, "a card is never shorter than 48 dp: $card")
    }

    @Test
    fun aPhoneShelfIsOneColumnOfCards() = runComposeUiTest {
        setContent { Library(books(book, otherBook)) }

        val first = onNodeWithTag(libraryRowTag(book.id)).getBoundsInRoot()
        val second = onNodeWithTag(libraryRowTag(otherBook.id)).getBoundsInRoot()

        assertTrue(kotlin.math.abs((first.left - second.left).value) < 1f, "one column shares a left: $first / $second")
        assertTrue(second.top >= first.bottom, "the second card stands under the first: $first / $second")
    }

    @Test
    fun aWideShelfIsAGridWhoseCardsKeepTheirMinimumWidth() = runComposeUiTest {
        setContent { WideLibrary(books(book, otherBook)) }

        onNodeWithTag(libraryRowTag(book.id)).assertWidthIsAtLeast(LIBRARY_CARD_MIN_WIDTH)
        val first = onNodeWithTag(libraryRowTag(book.id)).getBoundsInRoot()
        val second = onNodeWithTag(libraryRowTag(otherBook.id)).getBoundsInRoot()

        assertTrue(kotlin.math.abs((first.top - second.top).value) < 1f, "a grid shares a line: $first / $second")
        assertTrue(second.left > first.left, "the second card stands beside the first: $first / $second")
    }

    /** A state whose books are all unread, so only the title list shows. */
    private fun books(vararg books: Book): LibraryUiState = LibraryUiState(listing = listingOf(others = books.toList()))

    /**
     * The screen at a desktop's width: the lazy grid needs a real wide measure, so
     * a horizontally scrollable row hands it [WIDE_SHELF_WIDTH] instead of the
     * test window's phone width.
     */
    @Composable
    private fun WideLibrary(state: LibraryUiState) {
        MaterialTheme {
            Row(Modifier.horizontalScroll(rememberScrollState())) {
                LibraryScreen(
                    state = state,
                    actions = LibraryActions(),
                    modifier = Modifier.width(WIDE_SHELF_WIDTH).fillMaxHeight(),
                )
            }
        }
    }

    @Test
    fun theReadingStateChipsOpenOnUnreadAndInProgress() = runComposeUiTest {
        setContent { Library(books(book)) }

        onNodeWithTag(libraryStateTag(ReadingState.UNREAD)).assertIsOn()
        onNodeWithTag(libraryStateTag(ReadingState.IN_PROGRESS)).assertIsOn()
        onNodeWithTag(libraryStateTag(ReadingState.FINISHED)).assertIsOff()
    }

    @Test
    fun tappingAChipRaisesTheToggle() = runComposeUiTest {
        var toggled: ReadingState? = null
        setContent { Library(books(book), onToggleState = { state -> toggled = state }) }

        onNodeWithTag(libraryStateTag(ReadingState.FINISHED)).performClick()

        kotlin.test.assertEquals(ReadingState.FINISHED, toggled)
    }

    @Test
    fun aFinishedCardIsHiddenUntilTheFinishedChipIsSelected() = runComposeUiTest {
        val state = LibraryUiState(
            listing = listingOf(
                others = listOf(book, otherBook),
                readingStateByBook = mapOf(
                    book.id to ReadingState.FINISHED,
                    otherBook.id to ReadingState.UNREAD,
                ),
            ),
        )
        setContent { Library(state) }

        onNodeWithText(book.title).assertDoesNotExist()
        onNodeWithText(otherBook.title).assertIsDisplayed()
    }

    @Test
    fun aFinishedCardSaysFinishedWithACheckAndNoProgressRule() = runComposeUiTest {
        setContent {
            Library(
                LibraryUiState(
                    listing = listingOf(
                        others = listOf(book),
                        progressByBook = mapOf(book.id to BookProgress.Measured(MEASURED_PERCENT)),
                        readingStateByBook = mapOf(book.id to ReadingState.FINISHED),
                    ),
                    selectedStates = ReadingState.entries.toSet(),
                ),
            )
        }

        onNodeWithTag(libraryRowTag(book.id)).assertTextContains("Finished", substring = true)
        onNodeWithTag(libraryProgressTag(book.id), useUnmergedTree = true).assertDoesNotExist()
        onNodeWithText("$MEASURED_PERCENT %").assertDoesNotExist()
    }

    @Test
    fun aShelfWhoseBooksAreAllFinishedSaysSoAndOffersShowAll() = runComposeUiTest {
        var shownAll = false
        setContent {
            Library(
                LibraryUiState(
                    listing = listingOf(
                        others = listOf(book),
                        readingStateByBook = mapOf(book.id to ReadingState.FINISHED),
                    ),
                ),
                onShowAllBooks = { shownAll = true },
            )
        }

        onNodeWithText("All your books are finished.").assertIsDisplayed()
        onNodeWithTag(LIBRARY_SHOW_ALL_TAG).assertIsDisplayed().assertHasClickAction().performClick()

        assertTrue(shownAll)
    }

    @Test
    fun aFilterThatMatchesNothingSaysSoAndOffersShowAll() = runComposeUiTest {
        setContent {
            Library(
                LibraryUiState(
                    listing = listingOf(
                        others = listOf(book),
                        readingStateByBook = mapOf(book.id to ReadingState.UNREAD),
                    ),
                    selectedStates = setOf(ReadingState.FINISHED),
                ),
            )
        }

        onNodeWithText("No books in this state.").assertIsDisplayed()
        onNodeWithTag(LIBRARY_SHOW_ALL_TAG).assertIsDisplayed()
    }

    @Test
    fun aSearchWithNoMatchOffersClearSearchAndShowAll() = runComposeUiTest {
        setContent {
            Library(
                LibraryUiState(listing = listingOf(others = listOf(book)), query = "zzz"),
            )
        }

        onNodeWithText("No books match \"zzz\".").assertIsDisplayed()
        onNodeWithText("Clear search").assertIsDisplayed()
        onNodeWithTag(LIBRARY_SHOW_ALL_TAG).assertIsDisplayed()
    }

    @Test
    fun theSampleCardLeadsTheShelfWithItsMark() = runComposeUiTest {
        setContent {
            Library(
                LibraryUiState(
                    listing = listingOf(others = listOf(book)).copy(lastRead = listOf(sampleBookRow)),
                ),
            )
        }

        val sample = onNodeWithTag(libraryRowTag(sampleBookRow.book.id)).assertIsDisplayed().getBoundsInRoot()
        val vault = onNodeWithTag(libraryRowTag(book.id)).assertIsDisplayed().getBoundsInRoot()
        onNodeWithTag(librarySampleMarkTag(sampleBookRow.book.id), useUnmergedTree = true).assertIsDisplayed()
        onNodeWithText("A Test Sample").assertIsDisplayed()
        assertTrue(sample.top < vault.top, "the sample leads the vault's books: $sample then $vault")
    }

    @Test
    fun aVaultWithNoBookAndASampleReadsAsOneSentenceAndOneCard() = runComposeUiTest {
        // One sentence and the sample as the first card, not the empty state's two
        // more sets of words (issue #278; docs/design.md §7.1).
        setContent { Library(LibraryUiState(listing = LibraryListing(lastRead = listOf(sampleBookRow)))) }

        onNodeWithTag(LIBRARY_FIRST_RUN_TAG).assertIsDisplayed()
        onNodeWithTag(libraryRowTag(sampleBookRow.book.id)).assertIsDisplayed()
        onNodeWithText("No books yet").assertDoesNotExist()
        onNodeWithTag(LIBRARY_EMPTY_IMPORT_TAG).assertDoesNotExist()
        // The header keeps the shelf's one action: Import, the word.
        onNodeWithText("Import").assertIsDisplayed()
    }

    @Test
    fun aVaultWithNoBookAndNoSampleReadsAsTheEmptyState() = runComposeUiTest {
        setContent { Library(LibraryUiState()) }

        onNodeWithText("No books yet").assertIsDisplayed()
        onNodeWithTag(LIBRARY_EMPTY_IMPORT_TAG).assertIsDisplayed()
        onNodeWithTag(LIBRARY_FIRST_RUN_TAG).assertDoesNotExist()
    }

    @Test
    fun removingTheSampleAsksOnceAndRemovesOnlyOnConfirm() = runComposeUiTest {
        var removed = 0
        setContent {
            Library(LibraryUiState(listing = LibraryListing(lastRead = listOf(sampleBookRow))), onDismissSample = {
                removed++
            })
        }

        onNodeWithTag(libraryDeleteTag(sampleBookRow.book.id)).assertDoesNotExist()
        onNodeWithTag(libraryRowTag(sampleBookRow.book.id)).performMouseInput { moveTo(center) }
        onNodeWithTag(libraryDeleteTag(sampleBookRow.book.id)).assertIsDisplayed().performClick()

        onNodeWithText("Remove the sample?").assertIsDisplayed()
        onNodeWithText("Your own books and words stay.", substring = true).assertIsDisplayed()
        kotlin.test.assertEquals(0, removed, "the sample must stay until the reader confirms")
        onNodeWithTag(CONFIRM_DIALOG_CONFIRM_TAG).performClick()

        kotlin.test.assertEquals(1, removed)
    }

    @Test
    fun aFailedMaterialisationLeavesOneLineAndTheEmptyState() = runComposeUiTest {
        setContent {
            Library(
                LibraryUiState(),
                sampleFailure = AppMessage.of(app.lekto.text.TextKey.LIBRARY_SAMPLE_FAILED),
            )
        }

        onNodeWithTag(LIBRARY_SAMPLE_FAILED_TAG).assertIsDisplayed()
        onNodeWithText("The sample could not be written.").assertIsDisplayed()
        // Never a card pointing at missing files: the shelf is §7.1's empty state.
        onNodeWithText("No books yet").assertIsDisplayed()
        onNodeWithTag(LIBRARY_EMPTY_IMPORT_TAG).assertIsDisplayed()
    }

    /** The shelf's one **Sample book** card, for the cases above (issue #278). */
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
    @Suppress("LongParameterList") // The screen's actions, one per behaviour the tests drive.
    private fun Library(
        state: LibraryUiState,
        onImport: () -> Unit = {},
        onOpen: (Book) -> Unit = {},
        onDelete: (Book) -> Unit = {},
        onDismissError: () -> Unit = {},
        onSearch: (String) -> Unit = {},
        onClearSearch: () -> Unit = {},
        onToggleState: (ReadingState) -> Unit = {},
        onShowAllBooks: () -> Unit = {},
        onDismissSample: () -> Unit = {},
        sampleFailure: AppMessage? = null,
    ) {
        MaterialTheme {
            LibraryScreen(
                state = state,
                sampleFailure = sampleFailure,
                actions = app.lekto.library.LibraryActions(
                    onImport = onImport,
                    onOpen = onOpen,
                    onDelete = onDelete,
                    onDismissError = onDismissError,
                    onSearch = onSearch,
                    onClearSearch = onClearSearch,
                    onToggleState = onToggleState,
                    onShowAllBooks = onShowAllBooks,
                    onDismissSample = onDismissSample,
                ),
                modifier = Modifier.size(width = 360.dp, height = 640.dp),
            )
        }
    }
}
