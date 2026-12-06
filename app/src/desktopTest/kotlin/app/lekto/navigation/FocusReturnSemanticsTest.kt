package app.lekto.navigation

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import app.lekto.App
import app.lekto.environment
import app.lekto.library.LIBRARY_TITLE_TAG
import app.lekto.library.libraryRowTag
import app.lekto.reader.READER_BACK_TAG
import app.lekto.reader.READER_BACK_TO_LIBRARY_TAG
import app.lekto.reader.READER_MARK_FINISHED_TAG
import app.lekto.reader.READER_NEXT_PAGE_TAG
import app.lekto.reader.READER_PAGE_TAG
import app.lekto.testkit.InMemoryLibrary
import kotlin.test.Test

/**
 * The app's focus return through the real screens (issue #336; docs/design.md §6,
 * §9): a Library row opens the reader, the reader's back control takes focus, and
 * closing the book hands focus back to the row — or to the Library's title when
 * marking the book finished has removed its card.
 *
 * `ScreenHostSemanticsTest` proves the host's own contract; this suite proves that
 * the real Library, reader and back stack are wired to it.
 *
 * The Android twin is the same-named file under `androidUnitTest` (the parity
 * rule, issue #73).
 */
@OptIn(ExperimentalTestApi::class)
class FocusReturnSemanticsTest {

    @Test
    fun openingABookTakesFocusToTheBackControlAndClosingItReturnsItToTheRow() = runComposeUiTest {
        val library = InMemoryLibrary().apply { import("lantern.epub", byteArrayOf(1)) }
        setContent { App(environment(library)) }
        awaitShelf()

        onNodeWithText("The Lantern Keeper").performClick()
        awaitReader()

        onNodeWithTag(READER_BACK_TAG).assertIsFocused()

        onNodeWithTag(READER_BACK_TAG).performClick()
        awaitLibrary()

        onNodeWithTag(libraryRowTag("b1")).assertIsFocused()
    }

    @Test
    fun finishingABookFromTheReaderLandsFocusOnTheLibraryTitle() = runComposeUiTest {
        val library = InMemoryLibrary().apply {
            import("lantern.epub", byteArrayOf(1))
            // Open on the last page, so the end state is one tap away.
            readAt("b1", offset = Int.MAX_VALUE)
        }
        setContent { App(environment(library)) }
        awaitShelf()
        onNodeWithText("The Lantern Keeper").performClick()
        awaitReader()

        onNodeWithTag(READER_NEXT_PAGE_TAG).performClick()
        onNodeWithTag(READER_MARK_FINISHED_TAG).performClick()
        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) { library.finished("b1") != null }
        onNodeWithTag(READER_BACK_TO_LIBRARY_TAG).performClick()
        awaitLibrary()

        // The only book is finished, so the default filter has no row to return
        // to: the section title takes focus rather than stranding the keyboard.
        onNodeWithTag(libraryRowTag("b1")).assertDoesNotExist()
        onNodeWithTag(LIBRARY_TITLE_TAG).assertIsFocused()
    }

    private fun ComposeUiTest.awaitShelf() {
        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            onAllNodesWithText("The Lantern Keeper").fetchSemanticsNodes().isNotEmpty()
        }
        waitForIdle()
    }

    private fun ComposeUiTest.awaitReader() {
        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            onAllNodesWithTag(READER_PAGE_TAG).fetchSemanticsNodes().isNotEmpty()
        }
        waitForIdle()
    }

    private fun ComposeUiTest.awaitLibrary() {
        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            onAllNodesWithTag(LIBRARY_TITLE_TAG).fetchSemanticsNodes().isNotEmpty()
        }
        waitForIdle()
    }

    /** The budget for a wait that follows work on the app's injected dispatcher. */
    private companion object {
        const val AWAIT_DISPATCHED_WORK_MILLIS: Long = 10_000
    }
}
