package app.lekto.catalogue

import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import app.lekto.App
import app.lekto.InMemoryLibrary
import app.lekto.core.catalogue.CatalogueEntry
import app.lekto.core.catalogue.origin
import app.lekto.environment
import app.lekto.navigation.ShellSection
import app.lekto.navigation.shellSectionTag
import app.lekto.testkit.BookDownloadResponse
import app.lekto.testkit.InMemoryBookDownloader
import app.lekto.testkit.TEST_EPUB_BYTES
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The **Catalogue** book page through the real app (issue #363; docs/design.md
 * §7.9): a row pushes the fourth cover, Back hands focus back to that row, the
 * page tells the entry (plate, title, author, language, synopsis, `Source`,
 * `Licence`, credit), and its one action bar walks all four states — `Download`,
 * the determinate transfer with `Cancel`, the failure block with `Retry` and
 * `Dismiss`, and `In your library` with `Back to the catalogue`.
 *
 * The download is the in-memory seam, so success imports an ordinary book and
 * reaches the row's `In your library`; leaving a running page leaves it running,
 * and reopening it returns to the one place `Cancel` lives.
 *
 * The Android twin is the same-named file under `androidUnitTest` (the parity
 * rule, issue #73).
 */
@OptIn(ExperimentalTestApi::class)
class CatalogueBookScreenSemanticsTest {

    private val entry = anEntry()

    @Test
    fun aRowPushesThePageAndBackReturnsFocusToThatRow() = runComposeUiTest {
        setContent { App(environment(InMemoryLibrary(), catalogue = listOf(entry))) }
        openCatalogue()
        openPage()

        onNodeWithTag(CATALOGUE_BACK_TAG).assertIsFocused()
        onNodeWithText("The Moonstone").assertIsDisplayed()
        onNodeWithText("Wilkie Collins").assertIsDisplayed()
        onNodeWithText("English").assertIsDisplayed()
        onNodeWithText("Standard Ebooks").assertIsDisplayed()
        onNodeWithText("CC0-1.0").assertIsDisplayed()
        onNodeWithContentDescription("A diamond, a household and a long night.").assertIsDisplayed()
        onNodeWithText("Text by Wilkie Collins. Public domain edition from Standard Ebooks, under CC0-1.0.")
            .assertIsDisplayed()
        onNodeWithTag(CATALOGUE_DOWNLOAD_TAG).assertIsDisplayed()

        onNodeWithTag(CATALOGUE_BACK_TAG).performClick()
        awaitRow()

        onNodeWithTag(catalogueRowTag(entry)).assertIsFocused()
    }

    @Test
    fun downloadImportsTheBookAndTheRowSaysInYourLibrary() = runComposeUiTest {
        val library = InMemoryLibrary()
        val downloader = InMemoryBookDownloader(BookDownloadResponse.Complete(TEST_EPUB_BYTES))
        setContent { App(environment(library, catalogue = listOf(entry), bookDownloader = downloader)) }
        openCatalogue()
        openPage()

        onNodeWithTag(CATALOGUE_DOWNLOAD_TAG).performClick()
        awaitTag(CATALOGUE_PAGE_OWNED_TAG)
        onNodeWithText("In your library").assertIsDisplayed()

        onNodeWithTag(CATALOGUE_BACK_TO_CATALOGUE_TAG).performClick()
        awaitRow()

        onNodeWithTag(catalogueRowTag(entry)).assertContentDescriptionEquals(
            "The Moonstone. Wilkie Collins. English. In your library.",
        )
        onNodeWithTag(catalogueOwnedTag(entry), useUnmergedTree = true).assertExists()
        assertEquals(entry.origin(), library.books().single().catalogue)
    }

    @Test
    fun aFailedDownloadShowsItsBlockOnThePageAndItsMarkOnTheRow() = runComposeUiTest {
        val library = InMemoryLibrary()
        val downloader = InMemoryBookDownloader(BookDownloadResponse.Status(404))
        setContent { App(environment(library, catalogue = listOf(entry), bookDownloader = downloader)) }
        openCatalogue()
        openPage()

        onNodeWithTag(CATALOGUE_DOWNLOAD_TAG).performClick()
        awaitTag(CATALOGUE_FAILURE_TAG)
        onNodeWithText("Download failed. Check the connection and try again.").assertIsDisplayed()
        onNodeWithTag(CATALOGUE_RETRY_TAG).assertIsDisplayed()
        onNodeWithTag(CATALOGUE_DISMISS_TAG).assertIsDisplayed()
        onNodeWithTag(CATALOGUE_DOWNLOAD_TAG).assertDoesNotExist()

        onNodeWithTag(CATALOGUE_BACK_TAG).performClick()
        awaitRow()
        onNodeWithTag(catalogueRowTag(entry)).assertContentDescriptionEquals(
            "The Moonstone. Wilkie Collins. English. Failed.",
        )
        onNodeWithTag(catalogueFailedTag(entry), useUnmergedTree = true).assertExists()

        openPage()
        onNodeWithTag(CATALOGUE_RETRY_TAG).performClick()
        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) { downloader.requests.size == 2 }
        awaitTag(CATALOGUE_FAILURE_TAG)

        onNodeWithTag(CATALOGUE_DISMISS_TAG).performClick()
        onNodeWithTag(CATALOGUE_DOWNLOAD_TAG).assertIsDisplayed()
        onNodeWithTag(CATALOGUE_FAILURE_TAG).assertDoesNotExist()

        onNodeWithTag(CATALOGUE_BACK_TAG).performClick()
        awaitRow()
        onNodeWithTag(catalogueRowTag(entry)).assertContentDescriptionEquals(
            "The Moonstone. Wilkie Collins. English. Not downloaded.",
        )
    }

    @Test
    fun aRunningDownloadSurvivesThePageAndReopensOnCancel() = runComposeUiTest {
        val library = InMemoryLibrary()
        val downloader = InMemoryBookDownloader(
            BookDownloadResponse.Slow(firstChunk = TEST_EPUB_BYTES, rest = TEST_EPUB_BYTES),
        )
        setContent { App(environment(library, catalogue = listOf(entry), bookDownloader = downloader)) }
        openCatalogue()
        openPage()

        onNodeWithTag(CATALOGUE_DOWNLOAD_TAG).performClick()
        awaitTag(CATALOGUE_CANCEL_TAG)
        runBlocking { downloader.awaitStarted() }
        waitForIdle()
        val range = ProgressBarRangeInfo(HALF_SHARE, 0f..1f, steps = 0)
        onNodeWithTag(
            CATALOGUE_ACTION_PROGRESS_TAG,
        ).assert(SemanticsMatcher.expectValue(SemanticsProperties.ProgressBarRangeInfo, range))

        // Back leaves the transfer running: the row keeps the count and its rule.
        onNodeWithTag(CATALOGUE_BACK_TAG).performClick()
        awaitRow()
        onNodeWithTag(catalogueRowTag(entry)).assertContentDescriptionEquals(
            "The Moonstone. Wilkie Collins. English. Downloading.",
        )
        onNodeWithTag(catalogueRowProgressTag(entry), useUnmergedTree = true)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.ProgressBarRangeInfo, range))

        // Reopening returns to the page where Cancel lives.
        openPage()
        onNodeWithTag(CATALOGUE_CANCEL_TAG).performClick()
        awaitTag(CATALOGUE_DOWNLOAD_TAG)

        onNodeWithTag(CATALOGUE_BACK_TAG).performClick()
        awaitRow()
        onNodeWithTag(catalogueRowTag(entry)).assertContentDescriptionEquals(
            "The Moonstone. Wilkie Collins. English. Not downloaded.",
        )
        assertTrue(library.books().isEmpty(), "a cancelled transfer imports nothing")
    }

    private fun ComposeUiTest.openCatalogue() {
        onNodeWithTag(shellSectionTag(ShellSection.CATALOGUE)).performClick()
        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            onAllNodesWithTag(catalogueRowTag(entry)).fetchSemanticsNodes().isNotEmpty()
        }
        waitForIdle()
    }

    private fun ComposeUiTest.openPage() {
        onNodeWithTag(catalogueRowTag(entry)).performClick()
        awaitTag(CATALOGUE_BACK_TAG)
    }

    private fun ComposeUiTest.awaitRow() {
        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            onAllNodesWithTag(catalogueRowTag(entry)).fetchSemanticsNodes().isNotEmpty()
        }
        waitForIdle()
    }

    private fun ComposeUiTest.awaitTag(tag: String) {
        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
        }
        waitForIdle()
    }

    private companion object {
        /** The budget for a wait that follows work on the app's injected dispatcher. */
        const val AWAIT_DISPATCHED_WORK_MILLIS: Long = 10_000

        /** The slow fake sends half its body in its first chunk, so the determinate share is one half. */
        const val HALF_SHARE: Float = 0.5f
    }
}

/** An entry shaped like a source's, with every field the page reads populated. */
private fun anEntry(): CatalogueEntry = CatalogueEntry(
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
