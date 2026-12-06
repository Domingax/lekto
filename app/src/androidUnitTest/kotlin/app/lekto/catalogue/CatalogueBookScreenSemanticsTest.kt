package app.lekto.catalogue

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.unit.dp
import app.lekto.App
import app.lekto.core.catalogue.CatalogueEntry
import app.lekto.core.catalogue.origin
import app.lekto.environment
import app.lekto.navigation.ShellSection
import app.lekto.navigation.shellSectionTag
import app.lekto.reader.READER_BACK_TAG
import app.lekto.reader.READER_TITLE_TAG
import app.lekto.testkit.BookDownloadResponse
import app.lekto.testkit.InMemoryBookDownloader
import app.lekto.testkit.InMemoryLibrary
import app.lekto.testkit.TEST_EPUB_BYTES
import app.lekto.theme.LektoTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The same-named twin of `app/desktopTest`'s `CatalogueBookScreenSemanticsTest`
 * (the parity rule, issue #73): the **Catalogue** book page on the runtime Android
 * uses — a row pushes the fourth cover and Back returns focus to it, the page
 * tells the entry and its action bar walks `Download`, the running transfer with
 * `Cancel`, the failure block and the filled `Read`.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h640dp") // `android-compileSdk`; Robolectric 4.16 supports API 36.
@Suppress("TooManyFunctions") // One case per state and per way into the reader.
class CatalogueBookScreenSemanticsTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val entry = anEntry()
    private val italian = anItalianEntry()

    @Test
    fun aRowPushesThePageAndBackReturnsFocusToThatRow() {
        compose.setContent { App(environment(InMemoryLibrary(), catalogue = listOf(entry))) }
        openCatalogue()
        openPage()

        compose.onNodeWithTag(CATALOGUE_BACK_TAG).assertIsFocused()
        compose.onNodeWithText("The Moonstone").assertIsDisplayed()
        compose.onNodeWithText("Wilkie Collins").assertIsDisplayed()
        compose.onNodeWithText("English").assertIsDisplayed()
        compose.onNodeWithText("Standard Ebooks").assertIsDisplayed()
        compose.onNodeWithText("CC0-1.0").assertIsDisplayed()
        compose.onNodeWithContentDescription("A diamond, a household and a long night.").assertIsDisplayed()
        compose.onNodeWithText("Text by Wilkie Collins. Public domain edition from Standard Ebooks, under CC0-1.0.")
            .assertIsDisplayed()
        compose.onNodeWithTag(CATALOGUE_SOURCE_PAGE_TAG).assertIsDisplayed()
        compose.onNodeWithTag(CATALOGUE_DOWNLOAD_TAG).assertIsDisplayed()

        compose.onNodeWithTag(CATALOGUE_BACK_TAG).performClick()
        awaitRow()

        compose.onNodeWithTag(catalogueRowTag(entry)).assertIsFocused()
    }

    @Test
    fun theSourcePageActionOpensTheEditionAtItsSource() {
        var opened: String? = null
        compose.setContent {
            App(
                environment(
                    InMemoryLibrary(),
                    catalogue = listOf(entry),
                    openUrl = { url -> opened = url },
                ),
            )
        }
        openCatalogue()
        openPage()

        compose.onNodeWithTag(CATALOGUE_SOURCE_PAGE_TAG).performClick()

        assertEquals(entry.pageUrl, opened)
    }

    @Test
    fun anEntryWithoutALicenceKeepsItsSourcePageAction() {
        val bare = entry.copy(licence = "")
        compose.setContent { App(environment(InMemoryLibrary(), catalogue = listOf(bare))) }
        openCatalogue(bare)
        openPage(bare)

        compose.onNodeWithTag(CATALOGUE_CREDIT_TAG).assertDoesNotExist()
        compose.onNodeWithTag(CATALOGUE_SOURCE_PAGE_TAG).assertIsDisplayed()
    }

    @Test
    fun anEntryWithoutAPageShowsNoSourcePageAction() {
        val bare = entry.copy(pageUrl = "")
        compose.setContent { App(environment(InMemoryLibrary(), catalogue = listOf(bare))) }
        openCatalogue(bare)
        openPage(bare)

        compose.onNodeWithTag(CATALOGUE_CREDIT_TAG).assertIsDisplayed()
        compose.onNodeWithTag(CATALOGUE_SOURCE_PAGE_TAG).assertDoesNotExist()
    }

    @Test
    fun downloadImportsTheBookAndTheRowSaysInYourLibrary() {
        val library = InMemoryLibrary()
        val downloader = InMemoryBookDownloader(BookDownloadResponse.Complete(TEST_EPUB_BYTES))
        compose.setContent { App(environment(library, catalogue = listOf(entry), bookDownloader = downloader)) }
        openCatalogue()
        openPage()

        compose.onNodeWithTag(CATALOGUE_DOWNLOAD_TAG).performClick()
        awaitTag(CATALOGUE_READ_TAG)
        compose.onNodeWithText("Read").assertIsDisplayed()

        compose.onNodeWithTag(CATALOGUE_BACK_TO_CATALOGUE_TAG).performClick()
        awaitRow()

        compose.onNodeWithTag(catalogueRowTag(entry)).assertContentDescriptionEquals(
            "The Moonstone. Wilkie Collins. English. In your library.",
        )
        compose.onNodeWithTag(catalogueOwnedTag(entry), useUnmergedTree = true).assertExists()
        assertEquals(entry.origin(), library.books().single().catalogueOrigin)
    }

    @Test
    fun readOpensTheBookThatWasJustDownloadedAndBackReturnsToThePage() {
        val library = InMemoryLibrary()
        val downloader = InMemoryBookDownloader(BookDownloadResponse.Complete(TEST_EPUB_BYTES))
        compose.setContent { App(environment(library, catalogue = listOf(entry), bookDownloader = downloader)) }
        openCatalogue()
        openPage()

        compose.onNodeWithTag(CATALOGUE_DOWNLOAD_TAG).performClick()
        awaitTag(CATALOGUE_READ_TAG)
        compose.onNodeWithTag(CATALOGUE_READ_TAG).performClick()
        awaitTag(READER_TITLE_TAG)
        compose.onNodeWithTag(READER_TITLE_TAG).assertIsDisplayed()

        compose.onNodeWithTag(READER_BACK_TAG).performClick()
        awaitTag(CATALOGUE_READ_TAG)
        assertTrue("Read opens the imported book rather than asking again", library.books().isNotEmpty())
    }

    @Test
    fun readResolvesAnOwnedEntryOpenedWithoutADownload() {
        val library = InMemoryLibrary()
        library.import(entry.fileName, TEST_EPUB_BYTES, {}, entry.origin())
        compose.setContent { App(environment(library, catalogue = listOf(entry))) }
        openCatalogue()
        openPage()

        compose.onNodeWithTag(CATALOGUE_READ_TAG).assertIsDisplayed()
        compose.onNodeWithTag(CATALOGUE_DOWNLOAD_TAG).assertDoesNotExist()

        compose.onNodeWithTag(CATALOGUE_READ_TAG).performClick()
        awaitTag(READER_TITLE_TAG)
        compose.onNodeWithTag(READER_TITLE_TAG).assertIsDisplayed()
    }

    @Test
    fun aFailedDownloadShowsItsSnackbarOnThePageAndItsMarkOnTheRow() {
        val library = InMemoryLibrary()
        val downloader = InMemoryBookDownloader(BookDownloadResponse.Status(404))
        compose.setContent { App(environment(library, catalogue = listOf(entry), bookDownloader = downloader)) }
        openCatalogue()
        openPage()

        compose.onNodeWithTag(CATALOGUE_DOWNLOAD_TAG).performClick()
        awaitTag(CATALOGUE_FAILURE_TAG)
        compose.onNodeWithText("Download failed.").assertIsDisplayed()
        compose.onNodeWithTag(CATALOGUE_RETRY_TAG).assertIsDisplayed().assertTextEquals("Retry")
        compose.onNodeWithTag(CATALOGUE_DOWNLOAD_TAG).assertDoesNotExist()

        compose.onNodeWithTag(CATALOGUE_BACK_TAG).performClick()
        awaitRow()
        compose.onNodeWithTag(catalogueRowTag(entry)).assertContentDescriptionEquals(
            "The Moonstone. Wilkie Collins. English. Failed.",
        )
        compose.onNodeWithTag(catalogueFailedTag(entry), useUnmergedTree = true).assertExists()

        openPage()
        compose.onNodeWithTag(CATALOGUE_RETRY_TAG).performClick()
        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) { downloader.requests.size == 2 }
        awaitTag(CATALOGUE_FAILURE_TAG)

        compose.onNodeWithTag(CATALOGUE_FAILURE_TAG).performTouchInput { swipeLeft() }
        compose.onNodeWithTag(CATALOGUE_DOWNLOAD_TAG).assertIsDisplayed()
        compose.onNodeWithTag(CATALOGUE_FAILURE_TAG).assertDoesNotExist()

        compose.onNodeWithTag(CATALOGUE_BACK_TAG).performClick()
        awaitRow()
        compose.onNodeWithTag(catalogueRowTag(entry)).assertContentDescriptionEquals(
            "The Moonstone. Wilkie Collins. English. Not downloaded.",
        )
    }

    @Test
    fun aRunningDownloadSurvivesThePageAndReopensOnCancel() {
        val library = InMemoryLibrary()
        val downloader = InMemoryBookDownloader(
            BookDownloadResponse.Slow(firstChunk = TEST_EPUB_BYTES, rest = TEST_EPUB_BYTES),
        )
        compose.setContent { App(environment(library, catalogue = listOf(entry), bookDownloader = downloader)) }
        openCatalogue()
        openPage()

        compose.onNodeWithTag(CATALOGUE_DOWNLOAD_TAG).performClick()
        awaitTag(CATALOGUE_CANCEL_TAG)
        runBlocking { downloader.awaitStarted() }
        compose.waitForIdle()
        val range = ProgressBarRangeInfo(HALF_SHARE, 0f..1f, steps = 0)
        compose.onNodeWithTag(CATALOGUE_ACTION_PROGRESS_TAG)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.ProgressBarRangeInfo, range))

        compose.onNodeWithTag(CATALOGUE_BACK_TAG).performClick()
        awaitRow()
        compose.onNodeWithTag(catalogueRowTag(entry)).assertContentDescriptionEquals(
            "The Moonstone. Wilkie Collins. English. Downloading.",
        )
        compose.onNodeWithTag(catalogueRowProgressTag(entry), useUnmergedTree = true)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.ProgressBarRangeInfo, range))

        openPage()
        compose.onNodeWithTag(CATALOGUE_CANCEL_TAG).performClick()
        awaitTag(CATALOGUE_DOWNLOAD_TAG)

        compose.onNodeWithTag(CATALOGUE_BACK_TAG).performClick()
        awaitRow()
        compose.onNodeWithTag(catalogueRowTag(entry)).assertContentDescriptionEquals(
            "The Moonstone. Wilkie Collins. English. Not downloaded.",
        )
        assertTrue("a cancelled transfer imports nothing", library.books().isEmpty())
    }

    @Test
    fun aSourceCoverReplacesThePagePlate() {
        val covered = entry.copy(coverUrl = "https://covers.test/moonstone.jpg")
        compose.setContent {
            App(
                environment(
                    InMemoryLibrary(),
                    catalogue = listOf(covered),
                    catalogueCovers = CatalogueCoverLoader { aCover() },
                ),
            )
        }
        openCatalogue(covered)
        openPage(covered)

        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodesWithTag(CATALOGUE_PAGE_COVER_TAG, useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag(CATALOGUE_PAGE_COVER_TAG, useUnmergedTree = true).assertExists()
    }

    @Test
    fun aMissingCoverKeepsThePagePlate() {
        compose.setContent { App(environment(InMemoryLibrary(), catalogue = listOf(entry))) }
        openCatalogue()
        openPage()

        compose.onNodeWithTag(CATALOGUE_PAGE_COVER_TAG, useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun aCompletingTransferOffersNoCancel() {
        compose.setContent {
            LektoTheme {
                CatalogueBookScreen(
                    entry = entry,
                    state = CatalogueEntryState.Downloading(1f, completing = true),
                    actions = CatalogueBookActions(),
                    modifier = Modifier.size(width = 360.dp, height = 640.dp),
                )
            }
        }

        compose.onNodeWithTag(CATALOGUE_CANCEL_TAG).assertDoesNotExist()
        compose.onNodeWithTag(CATALOGUE_ACTION_PROGRESS_TAG).assertExists()
    }

    @Test
    fun anItalianEntryWithoutSynopsisLeavesNoBlankBlockAndNamesItsItalianLanguage() {
        compose.setContent { App(environment(InMemoryLibrary(), catalogue = listOf(italian))) }
        openCatalogue(italian)
        openPage(italian)

        // #363's page closes the gap: no synopsis block, and no placeholder in its place.
        compose.onNodeWithTag(CATALOGUE_SYNOPSIS_TAG).assertDoesNotExist()
        // The plate's hue is a desktop pixel assertion; this lane sees the same `it`
        // language in the band, and LanguageHuesTest owns the hue itself.
        compose.onNodeWithText("Italian").assertIsDisplayed()
        compose.onNodeWithText("IT").assertIsDisplayed()
        compose.onNodeWithText("Liber Liber").assertIsDisplayed()
        compose.onNodeWithText("CC-BY-NC-SA-4.0").assertIsDisplayed()
        compose.onNodeWithText("Text by Giovanni Verga. Edition from Liber Liber, under CC-BY-NC-SA-4.0.")
            .assertIsDisplayed()
    }

    private fun openCatalogue(target: CatalogueEntry = entry) {
        compose.onNodeWithTag(shellSectionTag(ShellSection.CATALOGUE)).performClick()
        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            compose.onAllNodesWithTag(catalogueRowTag(target)).fetchSemanticsNodes().isNotEmpty()
        }
        compose.waitForIdle()
    }

    private fun openPage(target: CatalogueEntry = entry) {
        compose.onNodeWithTag(catalogueRowTag(target)).performClick()
        awaitTag(CATALOGUE_BACK_TAG)
    }

    private fun awaitRow(target: CatalogueEntry = entry) {
        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            compose.onAllNodesWithTag(catalogueRowTag(target)).fetchSemanticsNodes().isNotEmpty()
        }
        compose.waitForIdle()
    }

    private fun awaitTag(tag: String) {
        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
        }
        compose.waitForIdle()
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

/** An Italian entry as the Liber Liber source supplies it: no synopsis, its own licence. */
private fun anItalianEntry(): CatalogueEntry = CatalogueEntry(
    source = "liber_liber",
    sourceId = "i-malavoglia",
    title = "I Malavoglia",
    author = "Giovanni Verga",
    language = "it",
    description = null,
    fileUrl = "https://www.liberliber.test/i-malavoglia.epub",
    pageUrl = "https://www.liberliber.test/i-malavoglia/",
    fileName = "i-malavoglia.epub",
    licence = "CC-BY-NC-SA-4.0",
)

/** A 2 × 2 bitmap through Robolectric's own factory, which Compose's does not support. */
private fun aCover() = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888).asImageBitmap()
