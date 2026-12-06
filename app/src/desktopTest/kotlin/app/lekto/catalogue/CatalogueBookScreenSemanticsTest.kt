package app.lekto.catalogue

import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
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
import app.lekto.theme.Dark
import app.lekto.theme.LanguageHues
import app.lekto.theme.LektoTheme
import app.lekto.theme.Light
import kotlinx.coroutines.runBlocking
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The **Catalogue** book page through the real app (issue #363; docs/design.md
 * §7.9): a row pushes the fourth cover, Back hands focus back to that row, the
 * page tells the entry (plate, title, author, language, synopsis, `Source`,
 * `Licence`, credit), and its one action bar walks all four states — `Download`,
 * the determinate transfer with `Cancel`, the failure block with `Retry` and
 * `Dismiss`, and the filled `Read` with `Back to the catalogue`.
 *
 * The download is the in-memory seam, so success imports an ordinary book and
 * reaches the row's `In your library` and the page's `Read`; leaving a running page leaves it running,
 * and reopening it returns to the one place `Cancel` lives.
 *
 * The Android twin is the same-named file under `androidUnitTest` (the parity
 * rule, issue #73).
 */
@OptIn(ExperimentalTestApi::class)
@Suppress("TooManyFunctions") // One case per state and per way into the reader.
class CatalogueBookScreenSemanticsTest {

    private val entry = anEntry()
    private val italian = anItalianEntry()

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
        onNodeWithTag(CATALOGUE_SOURCE_PAGE_TAG).assertIsDisplayed()
        onNodeWithTag(CATALOGUE_DOWNLOAD_TAG).assertIsDisplayed()

        onNodeWithTag(CATALOGUE_BACK_TAG).performClick()
        awaitRow()

        onNodeWithTag(catalogueRowTag(entry)).assertIsFocused()
    }

    @Test
    fun theSourcePageActionOpensTheEditionAtItsSource() = runComposeUiTest {
        var opened: String? = null
        setContent {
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

        onNodeWithTag(CATALOGUE_SOURCE_PAGE_TAG).performClick()

        assertEquals(entry.pageUrl, opened)
    }

    @Test
    fun aWideWindowAlsoShowsTheSourcePageAction() = runSkikoComposeUiTest(
        size = Size(WIDE_WINDOW_WIDTH.value, WIDE_WINDOW_HEIGHT.value),
    ) {
        setContent {
            LektoTheme {
                CatalogueBookScreen(
                    entry = entry,
                    state = CatalogueEntryState.NotDownloaded,
                    actions = CatalogueBookActions(),
                    modifier = Modifier.size(width = WIDE_WINDOW_WIDTH, height = WIDE_WINDOW_HEIGHT),
                )
            }
        }

        onNodeWithText("Standard Ebooks").assertIsDisplayed()
        onNodeWithTag(CATALOGUE_SOURCE_PAGE_TAG).assertIsDisplayed()
    }

    @Test
    fun anEntryWithoutALicenceKeepsItsSourcePageAction() = runComposeUiTest {
        val bare = entry.copy(licence = "")
        setContent { App(environment(InMemoryLibrary(), catalogue = listOf(bare))) }
        openCatalogue(bare)
        openPage(bare)

        onNodeWithTag(CATALOGUE_CREDIT_TAG).assertDoesNotExist()
        onNodeWithTag(CATALOGUE_SOURCE_PAGE_TAG).assertIsDisplayed()
    }

    @Test
    fun anEntryWithoutAPageShowsNoSourcePageAction() = runComposeUiTest {
        val bare = entry.copy(pageUrl = "")
        setContent { App(environment(InMemoryLibrary(), catalogue = listOf(bare))) }
        openCatalogue(bare)
        openPage(bare)

        onNodeWithTag(CATALOGUE_CREDIT_TAG).assertIsDisplayed()
        onNodeWithTag(CATALOGUE_SOURCE_PAGE_TAG).assertDoesNotExist()
    }

    @Test
    fun downloadImportsTheBookAndTheRowSaysInYourLibrary() = runComposeUiTest {
        val library = InMemoryLibrary()
        val downloader = InMemoryBookDownloader(BookDownloadResponse.Complete(TEST_EPUB_BYTES))
        setContent { App(environment(library, catalogue = listOf(entry), bookDownloader = downloader)) }
        openCatalogue()
        openPage()

        onNodeWithTag(CATALOGUE_DOWNLOAD_TAG).performClick()
        awaitTag(CATALOGUE_READ_TAG)
        onNodeWithText("Read").assertIsDisplayed()

        onNodeWithTag(CATALOGUE_BACK_TO_CATALOGUE_TAG).performClick()
        awaitRow()

        onNodeWithTag(catalogueRowTag(entry)).assertContentDescriptionEquals(
            "The Moonstone. Wilkie Collins. English. In your library.",
        )
        onNodeWithTag(catalogueOwnedTag(entry), useUnmergedTree = true).assertExists()
        assertEquals(entry.origin(), library.books().single().catalogueOrigin)
    }

    @Test
    fun readOpensTheBookThatWasJustDownloadedAndBackReturnsToThePage() = runComposeUiTest {
        val library = InMemoryLibrary()
        val downloader = InMemoryBookDownloader(BookDownloadResponse.Complete(TEST_EPUB_BYTES))
        setContent { App(environment(library, catalogue = listOf(entry), bookDownloader = downloader)) }
        openCatalogue()
        openPage()

        onNodeWithTag(CATALOGUE_DOWNLOAD_TAG).performClick()
        awaitTag(CATALOGUE_READ_TAG)
        onNodeWithTag(CATALOGUE_READ_TAG).performClick()
        awaitTag(READER_TITLE_TAG)
        onNodeWithTag(READER_TITLE_TAG).assertIsDisplayed()

        onNodeWithTag(READER_BACK_TAG).performClick()
        awaitTag(CATALOGUE_READ_TAG)
        assertTrue(library.books().isNotEmpty(), "Read opens the imported book rather than asking again")
    }

    @Test
    fun readResolvesAnOwnedEntryOpenedWithoutADownload() = runComposeUiTest {
        val library = InMemoryLibrary()
        library.import(entry.fileName, TEST_EPUB_BYTES, {}, entry.origin())
        setContent { App(environment(library, catalogue = listOf(entry))) }
        openCatalogue()
        openPage()

        onNodeWithTag(CATALOGUE_READ_TAG).assertIsDisplayed()
        onNodeWithTag(CATALOGUE_DOWNLOAD_TAG).assertDoesNotExist()

        onNodeWithTag(CATALOGUE_READ_TAG).performClick()
        awaitTag(READER_TITLE_TAG)
        onNodeWithTag(READER_TITLE_TAG).assertIsDisplayed()
    }

    @Test
    fun aFailedDownloadShowsItsSnackbarOnThePageAndItsMarkOnTheRow() = runComposeUiTest {
        val library = InMemoryLibrary()
        val downloader = InMemoryBookDownloader(BookDownloadResponse.Status(404))
        setContent { App(environment(library, catalogue = listOf(entry), bookDownloader = downloader)) }
        openCatalogue()
        openPage()

        onNodeWithTag(CATALOGUE_DOWNLOAD_TAG).performClick()
        awaitTag(CATALOGUE_FAILURE_TAG)
        onNodeWithText("Download failed.").assertIsDisplayed()
        onNodeWithTag(CATALOGUE_RETRY_TAG).assertIsDisplayed().assertTextEquals("Retry")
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

    @Test
    fun aSourceCoverReplacesThePagePlate() = runComposeUiTest {
        val covered = entry.copy(coverUrl = "https://covers.test/moonstone.jpg")
        setContent {
            App(
                environment(
                    InMemoryLibrary(),
                    catalogue = listOf(covered),
                    catalogueCovers = CatalogueCoverLoader { ImageBitmap(2, 2) },
                ),
            )
        }
        openCatalogue(covered)
        openPage(covered)

        onNodeWithTag(CATALOGUE_PAGE_COVER_TAG, useUnmergedTree = true).assertExists()
    }

    @Test
    fun aMissingCoverKeepsThePagePlate() = runComposeUiTest {
        setContent { App(environment(InMemoryLibrary(), catalogue = listOf(entry))) }
        openCatalogue()
        openPage()

        onNodeWithTag(CATALOGUE_PAGE_COVER_TAG, useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun aCompletingTransferOffersNoCancel() = runComposeUiTest {
        // The body is whole and the import is under way: the bar keeps the
        // determinate track but drops the one action that can no longer win.
        setContent {
            LektoTheme {
                CatalogueBookScreen(
                    entry = entry,
                    state = CatalogueEntryState.Downloading(1f, completing = true),
                    actions = CatalogueBookActions(),
                    modifier = Modifier.size(width = 360.dp, height = 640.dp),
                )
            }
        }

        onNodeWithTag(CATALOGUE_CANCEL_TAG).assertDoesNotExist()
        onNodeWithTag(CATALOGUE_ACTION_PROGRESS_TAG).assertExists()
    }

    @Test
    fun anItalianEntryWithoutSynopsisLeavesNoBlankBlockAndItsPlateTakesTheItalianHue() = runComposeUiTest {
        setContent { App(environment(InMemoryLibrary(), catalogue = listOf(italian))) }
        openCatalogue(italian)
        openPage(italian)

        // #363's page closes the gap: no synopsis block, and no placeholder in its place.
        onNodeWithTag(CATALOGUE_SYNOPSIS_TAG).assertDoesNotExist()
        onNodeWithText("Italian").assertIsDisplayed()
        onNodeWithText("IT").assertIsDisplayed()
        onNodeWithText("Liber Liber").assertIsDisplayed()
        onNodeWithText("CC-BY-NC-SA-4.0").assertIsDisplayed()
        onNodeWithText("Text by Giovanni Verga. Edition from Liber Liber, under CC-BY-NC-SA-4.0.")
            .assertIsDisplayed()

        // The plate's field is the Italian hue composed over the paper: 24 % on a
        // daylight paper, 34 % on a dark one, whichever the runtime resolved.
        val fields = listOf(
            lerp(Light.background, LanguageHues.fill("it", Light), LIGHT_FIELD_SHARE),
            lerp(Dark.background, LanguageHues.fill("it", Dark), DARK_FIELD_SHARE),
        )
        val page = onRoot().captureToImage()
        assertTrue(
            fields.any(page::containsColour),
            "the Italian plate must paint the Italian hue",
        )
    }

    private fun ComposeUiTest.openCatalogue(target: CatalogueEntry = entry) {
        onNodeWithTag(shellSectionTag(ShellSection.CATALOGUE)).performClick()
        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            onAllNodesWithTag(catalogueRowTag(target)).fetchSemanticsNodes().isNotEmpty()
        }
        waitForIdle()
    }

    private fun ComposeUiTest.openPage(target: CatalogueEntry = entry) {
        onNodeWithTag(catalogueRowTag(target)).performClick()
        awaitTag(CATALOGUE_BACK_TAG)
    }

    private fun ComposeUiTest.awaitRow(target: CatalogueEntry = entry) {
        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            onAllNodesWithTag(catalogueRowTag(target)).fetchSemanticsNodes().isNotEmpty()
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

/** A window past the shell's 1100 dp breakpoint, so the book page lays out its wide body. */
private val WIDE_WINDOW_WIDTH = 1200.dp
private val WIDE_WINDOW_HEIGHT = 900.dp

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

/** Whether the captured surface paints [colour] anywhere, within the capture's rounding. */
private fun ImageBitmap.containsColour(colour: Color): Boolean {
    val pixels = toPixelMap()
    return (0 until pixels.width).any { x ->
        (0 until pixels.height).any { y ->
            val pixel = pixels[x, y]
            abs(pixel.red - colour.red) <= COLOUR_TOLERANCE &&
                abs(pixel.green - colour.green) <= COLOUR_TOLERANCE &&
                abs(pixel.blue - colour.blue) <= COLOUR_TOLERANCE
        }
    }
}

/** The shares of the paper's Italian hue the plate's field carries (`CataloguePlate`'s Light/Dark shares). */
private const val LIGHT_FIELD_SHARE = 0.24f
private const val DARK_FIELD_SHARE = 0.34f

/** Two 8-bit channels' worth of slack for the capture's rounding. */
private const val COLOUR_TOLERANCE = 2f / 255f
