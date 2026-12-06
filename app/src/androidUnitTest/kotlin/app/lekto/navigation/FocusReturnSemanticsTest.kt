package app.lekto.navigation

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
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
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The same-named twin of `app/desktopTest`'s `FocusReturnSemanticsTest` (the
 * parity rule, issue #73): a Library row opens the reader, the back control takes
 * focus, and closing the book returns it to the row — or to the Library's title
 * once the finished book's card is gone — on the runtime Android enforces.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h640dp")
class FocusReturnSemanticsTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun openingABookTakesFocusToTheBackControlAndClosingItReturnsItToTheRow() {
        val library = InMemoryLibrary().apply { import("lantern.epub", byteArrayOf(1)) }
        compose.setContent { App(environment(library)) }
        awaitShelf()

        compose.onNodeWithText("The Lantern Keeper").performClick()
        awaitReader()

        compose.onNodeWithTag(READER_BACK_TAG).assertIsFocused()

        compose.onNodeWithTag(READER_BACK_TAG).performClick()
        awaitLibrary()

        compose.onNodeWithTag(libraryRowTag("b1")).assertIsFocused()
    }

    @Test
    fun finishingABookFromTheReaderLandsFocusOnTheLibraryTitle() {
        val library = InMemoryLibrary().apply {
            import("lantern.epub", byteArrayOf(1))
            readAt("b1", offset = Int.MAX_VALUE)
        }
        compose.setContent { App(environment(library)) }
        awaitShelf()
        compose.onNodeWithText("The Lantern Keeper").performClick()
        awaitReader()

        compose.onNodeWithTag(READER_NEXT_PAGE_TAG).performClick()
        compose.onNodeWithTag(READER_MARK_FINISHED_TAG).performClick()
        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) { library.finished("b1") != null }
        compose.onNodeWithTag(READER_BACK_TO_LIBRARY_TAG).performClick()
        awaitLibrary()

        compose.onNodeWithTag(libraryRowTag("b1")).assertDoesNotExist()
        compose.onNodeWithTag(LIBRARY_TITLE_TAG).assertIsFocused()
    }

    private fun awaitShelf() {
        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            compose.onAllNodesWithText("The Lantern Keeper").fetchSemanticsNodes().isNotEmpty()
        }
        compose.waitForIdle()
    }

    private fun awaitReader() {
        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            compose.onAllNodesWithTag(READER_PAGE_TAG).fetchSemanticsNodes().isNotEmpty()
        }
        compose.waitForIdle()
    }

    private fun awaitLibrary() {
        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            compose.onAllNodesWithTag(LIBRARY_TITLE_TAG).fetchSemanticsNodes().isNotEmpty()
        }
        compose.waitForIdle()
    }

    /** The budget for a wait that follows work on the app's injected dispatcher. */
    private companion object {
        const val AWAIT_DISPATCHED_WORK_MILLIS: Long = 10_000
    }
}
