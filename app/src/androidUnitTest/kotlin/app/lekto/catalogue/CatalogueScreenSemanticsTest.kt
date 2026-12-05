package app.lekto.catalogue

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import app.lekto.core.book.Book
import app.lekto.core.book.BookFormat
import app.lekto.core.catalogue.CatalogueEntry
import app.lekto.navigation.AppShell
import app.lekto.navigation.ShellSection
import app.lekto.navigation.shellSectionTag
import app.lekto.settings.AttributionScreen
import app.lekto.theme.LektoTheme
import app.lekto.ui.assertEveryTouchTargetClearsTheFloor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The same-named twin of `app/desktopTest`'s `CatalogueScreenSemanticsTest` (the
 * parity rule, issue #73): the **Catalogue** section and its list on the runtime
 * Android uses — the shell's second section in the phone bar, the always-present
 * count, search by title and author, the language chips, the no-match state,
 * an owned row, a no-author row, the 48 dp floor, and the sources named in
 * **Attribution** (issue #362; docs/design.md §7.9).
 */
@RunWith(RobolectricTestRunner::class)
@Suppress("TooManyFunctions") // One case per behaviour; the list is the screen's whole surface.
@Config(sdk = [36], qualifiers = "w360dp-h640dp") // `android-compileSdk`; Robolectric 4.16 supports API 36.
class CatalogueScreenSemanticsTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val moonstone = anEntry(
        sourceId = "the-moonstone",
        title = "The Moonstone",
        author = "Wilkie Collins",
        language = "en",
    )
    private val malavoglia = anEntry(
        sourceId = "i-malavoglia",
        title = "I Malavoglia",
        author = "Giovanni Verga",
        language = "it",
        source = "liber_liber",
        licence = "CC-BY-NC-SA-4.0",
    )
    private val anonymous = anEntry(
        sourceId = "anonymous-poem",
        title = "Anonymous Poem",
        author = null,
        language = "en",
    )
    private val miserables = anEntry(
        sourceId = "les-miserables",
        title = "Les Misérables",
        author = "Victor Hugo",
        language = "fr",
    )
    private val entries = listOf(moonstone, malavoglia, anonymous, miserables)

    @Test
    fun theSectionIsSecondAndCurrentWhenOpened() {
        compose.setContent {
            LektoTheme {
                AppShell(current = ShellSection.CATALOGUE, onSelect = {}) { Text("screen") }
            }
        }

        val sections = ShellSection.entries
        assertEquals("the Catalogue is the shell's second section", "CATALOGUE", sections[1].name)
        // The phone bar lays the items out left to right in enum order.
        val lefts = sections.map { section ->
            compose.onNodeWithTag(shellSectionTag(section)).getUnclippedBoundsInRoot().left
        }
        assertTrue("the bar carries the sections in order: $lefts", lefts == lefts.sorted())
        compose.onNodeWithTag(shellSectionTag(ShellSection.CATALOGUE)).assertIsSelected()
        compose.onNodeWithTag(shellSectionTag(ShellSection.LIBRARY)).assertIsDisplayed()
        compose.onNodeWithTag(shellSectionTag(ShellSection.VOCABULARY)).assertIsDisplayed()
        compose.onNodeWithTag(shellSectionTag(ShellSection.SETTINGS)).assertIsDisplayed()
    }

    @Test
    fun theCountIsAlwaysShown() {
        val controller = CatalogueController(entries, readingLanguages = listOf("en", "fr", "it"))
        compose.setContent { Catalogue(controller) }

        compose.onNodeWithTag(CATALOGUE_COUNT_TAG).assertTextContains("4 books")

        compose.onNodeWithTag(CATALOGUE_SEARCH_TAG).performTextInput("collins")
        compose.onNodeWithTag(CATALOGUE_COUNT_TAG).assertTextContains("1 book")

        compose.onNodeWithTag(CATALOGUE_SEARCH_TAG).performTextClearance()
        compose.onNodeWithTag(CATALOGUE_COUNT_TAG).assertTextContains("4 books")

        compose.onNodeWithTag(catalogueLanguageTag("fr")).performClick()
        compose.onNodeWithTag(CATALOGUE_COUNT_TAG).assertTextContains("3 books")
        compose.onNodeWithTag(CATALOGUE_COUNT_TAG).assertIsDisplayed()
    }

    @Test
    fun theChipsOpenOnTheDeclaredLanguagesOrOnEveryOfferedOne() {
        val declared = CatalogueController(entries, readingLanguages = listOf("it"))
        compose.setContent { Catalogue(declared) }

        compose.onNodeWithTag(catalogueLanguageTag("it")).assertIsOn()
        compose.onNodeWithTag(catalogueLanguageTag("en")).assertIsOff()
        compose.onNodeWithTag(catalogueLanguageTag("fr")).assertIsOff()
        compose.onNodeWithTag(CATALOGUE_COUNT_TAG).assertTextContains("1 book")
        compose.onNodeWithText("I Malavoglia").assertIsDisplayed()
        compose.onNodeWithText("The Moonstone").assertDoesNotExist()
    }

    @Test
    fun anUnofferedDeclaredLanguageOpensEveryChip() {
        val controller = CatalogueController(entries, readingLanguages = listOf("de"))
        compose.setContent { Catalogue(controller) }

        listOf("en", "fr", "it").forEach { language ->
            compose.onNodeWithTag(catalogueLanguageTag(language)).assertIsOn()
        }
        compose.onNodeWithTag(CATALOGUE_COUNT_TAG).assertTextContains("4 books")
        compose.onNodeWithText("The Moonstone").assertIsDisplayed()
        compose.onNodeWithText("I Malavoglia").assertIsDisplayed()
        compose.onNodeWithText("Les Misérables").assertIsDisplayed()
    }

    @Test
    fun searchNarrowsByTitleAndByAuthorIgnoringCaseAndAccents() {
        val controller = CatalogueController(entries, readingLanguages = listOf("en", "fr", "it"))
        compose.setContent { Catalogue(controller) }

        compose.onNodeWithTag(CATALOGUE_SEARCH_TAG).performTextInput("AUSTEN")
        compose.onNodeWithText("No books match \"AUSTEN\".").assertIsDisplayed()

        compose.onNodeWithTag(CATALOGUE_SEARCH_TAG).performTextClearance()
        compose.onNodeWithTag(CATALOGUE_SEARCH_TAG).performTextInput("collins")
        compose.onNodeWithText("The Moonstone").assertIsDisplayed()
        compose.onNodeWithText("I Malavoglia").assertDoesNotExist()

        compose.onNodeWithTag(CATALOGUE_SEARCH_TAG).performTextClearance()
        compose.onNodeWithTag(CATALOGUE_SEARCH_TAG).performTextInput("miserables")
        compose.onNodeWithText("Les Misérables").assertIsDisplayed()
        compose.onNodeWithText("The Moonstone").assertDoesNotExist()
    }

    @Test
    fun aChipNarrowsAndTheLastChipCannotBeTurnedOff() {
        val controller = CatalogueController(entries, readingLanguages = listOf("en", "fr", "it"))
        compose.setContent { Catalogue(controller) }

        compose.onNodeWithTag(catalogueLanguageTag("fr")).performClick()
        compose.onNodeWithTag(catalogueLanguageTag("en")).performClick()
        compose.onNodeWithTag(CATALOGUE_COUNT_TAG).assertTextContains("1 book")
        compose.onNodeWithText("I Malavoglia").assertIsDisplayed()

        compose.onNodeWithTag(catalogueLanguageTag("it")).performClick()
        compose.onNodeWithTag(catalogueLanguageTag("it")).assertIsOn()
        compose.onNodeWithText("I Malavoglia").assertIsDisplayed()
        compose.onNodeWithTag(CATALOGUE_COUNT_TAG).assertTextContains("1 book")
    }

    @Test
    fun aQueryAndAChipApplyTogether() {
        val controller = CatalogueController(entries, readingLanguages = listOf("en", "fr", "it"))
        compose.setContent { Catalogue(controller) }

        compose.onNodeWithTag(CATALOGUE_SEARCH_TAG).performTextInput("collins")
        compose.onNodeWithTag(catalogueLanguageTag("en")).performClick()

        compose.onNodeWithText("No books match \"collins\".").assertIsDisplayed()
        compose.onNodeWithText("The Moonstone").assertDoesNotExist()
    }

    @Test
    fun aQueryWithNoMatchNamesItAndClearSearchEmptiesIt() {
        val controller = CatalogueController(entries, readingLanguages = listOf("en", "fr", "it"))
        compose.setContent { Catalogue(controller) }

        compose.onNodeWithTag(CATALOGUE_SEARCH_TAG).performTextInput("zzz")
        compose.onNodeWithText("No books match \"zzz\".").assertIsDisplayed()
        compose.onNodeWithTag(CATALOGUE_COUNT_TAG).assertTextContains("0 books")
        compose.onNodeWithTag(CATALOGUE_CLEAR_SEARCH_TAG).assertHasClickAction().performClick()

        compose.onNodeWithTag(CATALOGUE_CLEAR_SEARCH_TAG).assertDoesNotExist()
        compose.onNodeWithText("The Moonstone").assertIsDisplayed()
        compose.onNodeWithTag(CATALOGUE_COUNT_TAG).assertTextContains("4 books")
    }

    @Test
    fun anOwnedEntryReadsInYourLibraryWithACheck() {
        val controller = CatalogueController(entries, readingLanguages = listOf("en", "fr", "it"))
        val owned = listOf(ownedBook(moonstone))
        compose.setContent { Catalogue(controller, owned) }

        compose.onNodeWithTag(catalogueRowTag(moonstone)).assertContentDescriptionEquals(
            "The Moonstone. Wilkie Collins. English. In your library.",
        )
        compose.onNodeWithTag(catalogueOwnedTag(moonstone), useUnmergedTree = true).assertExists()
        compose.onNodeWithTag(catalogueRowTag(malavoglia)).assertContentDescriptionEquals(
            "I Malavoglia. Giovanni Verga. Italian. Not downloaded.",
        )
        compose.onNodeWithTag(catalogueOwnedTag(malavoglia), useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun aSourceCoverReplacesTheRowPlateAndItsAbsenceKeepsThePlate() {
        val covered = anEntry(
            sourceId = "covered",
            title = "Covered",
            author = "An Author",
            language = "en",
            coverUrl = "https://covers.test/covered.jpg",
        )
        val controller = CatalogueController(listOf(covered, moonstone), readingLanguages = listOf("en"))
        compose.setContent { Catalogue(controller, covers = CatalogueCoverLoader { aCover() }) }

        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodesWithTag(catalogueCoverTag(covered), useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag(catalogueCoverTag(covered), useUnmergedTree = true).assertExists()
        compose.onNodeWithTag(catalogueCoverTag(moonstone), useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithText("Covered").assertIsDisplayed()
        compose.onNodeWithText("The Moonstone").assertIsDisplayed()
    }

    @Test
    fun aCoverFailureOrAMissingLoaderLeavesThePlateInPlace() {
        val covered = anEntry(
            sourceId = "covered",
            title = "Covered",
            author = "An Author",
            language = "en",
            coverUrl = "https://covers.test/covered.jpg",
        )
        val controller = CatalogueController(listOf(covered), readingLanguages = listOf("en"))
        compose.setContent { Catalogue(controller, covers = CatalogueCoverLoader { null }) }

        compose.onNodeWithTag(catalogueCoverTag(covered), useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithText("Covered").assertIsDisplayed()
    }

    @Test
    fun aRowWithNoAuthorShowsNoAuthorLineAndNoPlaceholder() {
        val controller = CatalogueController(entries, readingLanguages = listOf("en", "fr", "it"))
        compose.setContent { Catalogue(controller) }

        compose.onNodeWithTag(catalogueRowTag(anonymous)).assertContentDescriptionEquals(
            "Anonymous Poem. English. Not downloaded.",
        )
        compose.onNodeWithText("Author unknown").assertDoesNotExist()
        compose.onNodeWithTag(catalogueRowTag(anonymous)).assertTextContains("Anonymous Poem")
        compose.onNodeWithTag(
            catalogueRowTag(anonymous),
        ).assertTextContains("English · Not downloaded", substring = true)
    }

    @Test
    fun everyControlClearsTheTouchTargetFloor() {
        val controller = CatalogueController(entries, readingLanguages = listOf("en", "fr", "it"))
        compose.setContent { Catalogue(controller) }

        compose.assertEveryTouchTargetClearsTheFloor("Catalogue")
    }

    @Test
    fun attributionNamesEachCatalogueSourceAndItsLicence() {
        compose.setContent {
            LektoTheme {
                AttributionScreen(
                    metadata = null,
                    catalogue = entries,
                    modifier = Modifier.size(width = 360.dp, height = 1200.dp),
                )
            }
        }

        compose.onNodeWithText("Standard Ebooks").assertIsDisplayed()
        compose.onNodeWithText("CC0-1.0", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Liber Liber").assertIsDisplayed()
        compose.onNodeWithText("CC-BY-NC-SA-4.0", substring = true).assertIsDisplayed()
        compose.onNodeWithText("https://creativecommons.org/publicdomain/zero/1.0/", substring = true)
            .assertIsDisplayed()
        compose.onNodeWithText("https://creativecommons.org/licenses/by-nc-sa/4.0/", substring = true)
            .assertIsDisplayed()
        compose.onAllNodesWithText("https://example.com").assertCountEquals(2)
    }

    @Test
    fun attributionListsAThirdSourceAndAnotherLicenceWithoutAnAppEdit() {
        val shipped = listOf(
            anEntry(
                source = "a_new_source",
                sourceId = "new-book",
                title = "A New Book",
                author = null,
                language = "en",
            ),
            anEntry(
                source = "standard_ebooks",
                sourceId = "nc-book",
                title = "An NC Book",
                author = null,
                language = "en",
                licence = "CC-BY-NC-SA-4.0",
            ),
        )
        compose.setContent {
            LektoTheme {
                AttributionScreen(
                    metadata = null,
                    catalogue = shipped,
                    modifier = Modifier.size(width = 360.dp, height = 1200.dp),
                )
            }
        }

        compose.onNodeWithText("A new source").assertIsDisplayed()
        compose.onNodeWithText("CC0-1.0", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Standard Ebooks").assertIsDisplayed()
        compose.onNodeWithText("CC-BY-NC-SA-4.0", substring = true).assertIsDisplayed()
    }
}

/** The screen over a controller, so a query or a chip tap is the reader's action. */
@Composable
private fun Catalogue(
    controller: CatalogueController,
    books: List<Book> = emptyList(),
    covers: CatalogueCoverLoader? = null,
) {
    LektoTheme {
        CatalogueScreen(
            state = controller.state(books),
            actions = CatalogueActions(
                onSearch = controller::search,
                onToggleLanguage = controller::toggleLanguage,
                onClearSearch = controller::clearSearch,
            ),
            modifier = Modifier.size(width = 360.dp, height = 640.dp),
            covers = covers,
        )
    }
}

/** An entry shaped like a source's, with the fields this screen reads a test can vary. */
@Suppress("LongParameterList") // One parameter per field the screen reads; a bundle would hide it.
private fun anEntry(
    source: String = "standard_ebooks",
    sourceId: String,
    title: String,
    author: String?,
    language: String,
    licence: String = "CC0-1.0",
    coverUrl: String? = null,
): CatalogueEntry = CatalogueEntry(
    source = source,
    sourceId = sourceId,
    title = title,
    author = author,
    language = language,
    fileUrl = "https://example.com/$sourceId.epub",
    pageUrl = "https://example.com/$sourceId",
    fileName = "$sourceId.epub",
    licence = licence,
    coverUrl = coverUrl,
)

/** A vault book that came from [entry], so the Catalogue marks the entry owned. */
private fun ownedBook(entry: CatalogueEntry): Book = Book(
    id = "book-${entry.sourceId}",
    title = entry.title,
    language = entry.language,
    format = BookFormat.EPUB,
    fileName = entry.fileName,
    author = entry.author,
    catalogueSource = entry.source,
    catalogueSourceId = entry.sourceId,
    cataloguePageUrl = entry.pageUrl,
    catalogueLicence = entry.licence,
)

/** A 2 × 2 bitmap through Robolectric's own factory, which Compose's does not support. */
private fun aCover() = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888).asImageBitmap()
