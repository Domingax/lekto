package app.lekto.catalogue

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runComposeUiTest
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
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The **Catalogue** section and its list (issue #362; docs/design.md §7.9): the
 * shell's second section, its always-present count, search by
 * title and author, the language chips, the no-match state, an owned row, a row
 * with no author, the 48 dp floor, and the sources named in **Attribution**.
 *
 * The screen is driven through its own controller, so a query or a chip tap is
 * the reader's action rather than a fixture's, and the shell is walked for its
 * order and its current marker. The Android twin is the parity rule (issue #73).
 */
@OptIn(ExperimentalTestApi::class)
@Suppress("TooManyFunctions") // One case per behaviour; the list is the screen's whole surface.
class CatalogueScreenSemanticsTest {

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
    fun theSectionIsSecondAndCurrentWhenOpened() = runComposeUiTest {
        setContent {
            LektoTheme {
                AppShell(current = ShellSection.CATALOGUE, onSelect = {}) { Text("screen") }
            }
        }

        val sections = ShellSection.entries
        assertEquals("CATALOGUE", sections[1].name, "the Catalogue is the shell's second section")
        // The desktop rail stacks in enum order.
        val tops = sections.map { section -> onNodeWithTag(shellSectionTag(section)).getUnclippedBoundsInRoot().top }
        assertEquals(tops.sorted(), tops, "the rail carries the sections in order: $tops")
        onNodeWithTag(shellSectionTag(ShellSection.CATALOGUE)).assertIsSelected()
        onNodeWithTag(shellSectionTag(ShellSection.LIBRARY)).assertIsDisplayed()
        onNodeWithTag(shellSectionTag(ShellSection.VOCABULARY)).assertIsDisplayed()
        onNodeWithTag(shellSectionTag(ShellSection.SETTINGS)).assertIsDisplayed()
    }

    @Test
    fun theCountIsAlwaysShown() = runComposeUiTest {
        val controller = CatalogueController(entries, readingLanguages = listOf("en", "fr", "it"))
        setContent { Catalogue(controller) }

        onNodeWithTag(CATALOGUE_COUNT_TAG).assertTextContains("4 books")

        onNodeWithTag(CATALOGUE_SEARCH_TAG).performTextInput("collins")
        onNodeWithTag(CATALOGUE_COUNT_TAG).assertTextContains("1 book")

        onNodeWithTag(CATALOGUE_SEARCH_TAG).performTextClearance()
        onNodeWithTag(CATALOGUE_COUNT_TAG).assertTextContains("4 books")

        onNodeWithTag(catalogueLanguageTag("fr")).performClick()
        onNodeWithTag(CATALOGUE_COUNT_TAG).assertTextContains("3 books")
        onNodeWithTag(CATALOGUE_COUNT_TAG).assertIsDisplayed()
    }

    @Test
    fun theChipsOpenOnTheDeclaredLanguagesOrOnEveryOfferedOne() = runComposeUiTest {
        val declared = CatalogueController(entries, readingLanguages = listOf("it"))
        setContent { Catalogue(declared) }

        onNodeWithTag(catalogueLanguageTag("it")).assertIsOn()
        onNodeWithTag(catalogueLanguageTag("en")).assertIsOff()
        onNodeWithTag(catalogueLanguageTag("fr")).assertIsOff()
        onNodeWithTag(CATALOGUE_COUNT_TAG).assertTextContains("1 book")
        onNodeWithText("I Malavoglia").assertIsDisplayed()
        onNodeWithText("The Moonstone").assertDoesNotExist()
    }

    @Test
    fun anUnofferedDeclaredLanguageOpensEveryChip() = runComposeUiTest {
        val controller = CatalogueController(entries, readingLanguages = listOf("de"))
        setContent { Catalogue(controller) }

        listOf("en", "fr", "it").forEach { language ->
            onNodeWithTag(catalogueLanguageTag(language)).assertIsOn()
        }
        onNodeWithTag(CATALOGUE_COUNT_TAG).assertTextContains("4 books")
        onNodeWithText("The Moonstone").assertIsDisplayed()
        onNodeWithText("I Malavoglia").assertIsDisplayed()
        onNodeWithText("Les Misérables").assertIsDisplayed()
    }

    @Test
    fun searchNarrowsByTitleAndByAuthorIgnoringCaseAndAccents() = runComposeUiTest {
        val controller = CatalogueController(entries, readingLanguages = listOf("en", "fr", "it"))
        setContent { Catalogue(controller) }

        onNodeWithTag(CATALOGUE_SEARCH_TAG).performTextInput("AUSTEN")
        onNodeWithText("No books match \"AUSTEN\".").assertIsDisplayed()

        onNodeWithTag(CATALOGUE_SEARCH_TAG).performTextClearance()
        onNodeWithTag(CATALOGUE_SEARCH_TAG).performTextInput("collins")
        onNodeWithText("The Moonstone").assertIsDisplayed()
        onNodeWithText("I Malavoglia").assertDoesNotExist()

        onNodeWithTag(CATALOGUE_SEARCH_TAG).performTextClearance()
        onNodeWithTag(CATALOGUE_SEARCH_TAG).performTextInput("miserables")
        onNodeWithText("Les Misérables").assertIsDisplayed()
        onNodeWithText("The Moonstone").assertDoesNotExist()
    }

    @Test
    fun aChipNarrowsAndTheLastChipCannotBeTurnedOff() = runComposeUiTest {
        val controller = CatalogueController(entries, readingLanguages = listOf("en", "fr", "it"))
        setContent { Catalogue(controller) }

        // Turning off French and English leaves Italian, and Italian cannot be
        // turned off because the design has no empty-selection state.
        onNodeWithTag(catalogueLanguageTag("fr")).performClick()
        onNodeWithTag(catalogueLanguageTag("en")).performClick()
        onNodeWithTag(CATALOGUE_COUNT_TAG).assertTextContains("1 book")
        onNodeWithText("I Malavoglia").assertIsDisplayed()

        onNodeWithTag(catalogueLanguageTag("it")).performClick()
        onNodeWithTag(catalogueLanguageTag("it")).assertIsOn()
        onNodeWithText("I Malavoglia").assertIsDisplayed()
        onNodeWithTag(CATALOGUE_COUNT_TAG).assertTextContains("1 book")
    }

    @Test
    fun aQueryAndAChipApplyTogether() = runComposeUiTest {
        val controller = CatalogueController(entries, readingLanguages = listOf("en", "fr", "it"))
        setContent { Catalogue(controller) }

        onNodeWithTag(CATALOGUE_SEARCH_TAG).performTextInput("collins")
        onNodeWithTag(catalogueLanguageTag("en")).performClick()

        onNodeWithText("No books match \"collins\".").assertIsDisplayed()
        onNodeWithText("The Moonstone").assertDoesNotExist()
    }

    @Test
    fun aQueryWithNoMatchNamesItAndClearSearchEmptiesIt() = runComposeUiTest {
        val controller = CatalogueController(entries, readingLanguages = listOf("en", "fr", "it"))
        setContent { Catalogue(controller) }

        onNodeWithTag(CATALOGUE_SEARCH_TAG).performTextInput("zzz")
        onNodeWithText("No books match \"zzz\".").assertIsDisplayed()
        onNodeWithTag(CATALOGUE_COUNT_TAG).assertTextContains("0 books")
        onNodeWithTag(CATALOGUE_CLEAR_SEARCH_TAG).assertHasClickAction().performClick()

        onNodeWithTag(CATALOGUE_CLEAR_SEARCH_TAG).assertDoesNotExist()
        onNodeWithText("The Moonstone").assertIsDisplayed()
        onNodeWithTag(CATALOGUE_COUNT_TAG).assertTextContains("4 books")
    }

    @Test
    fun anOwnedEntryReadsInYourLibraryWithACheck() = runComposeUiTest {
        val controller = CatalogueController(entries, readingLanguages = listOf("en", "fr", "it"))
        val owned = listOf(ownedBook(moonstone))
        setContent { Catalogue(controller, owned) }

        onNodeWithTag(catalogueRowTag(moonstone)).assertContentDescriptionEquals(
            "The Moonstone. Wilkie Collins. English. In your library.",
        )
        onNodeWithTag(catalogueOwnedTag(moonstone), useUnmergedTree = true).assertExists()
        onNodeWithTag(catalogueRowTag(malavoglia)).assertContentDescriptionEquals(
            "I Malavoglia. Giovanni Verga. Italian. Not downloaded.",
        )
        onNodeWithTag(catalogueOwnedTag(malavoglia), useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun aSourceCoverReplacesTheRowPlateAndItsAbsenceKeepsThePlate() = runComposeUiTest {
        val covered = anEntry(
            sourceId = "covered",
            title = "Covered",
            author = "An Author",
            language = "en",
            coverUrl = "https://covers.test/covered.jpg",
        )
        val controller = CatalogueController(listOf(covered, moonstone), readingLanguages = listOf("en"))
        setContent { Catalogue(controller, covers = CatalogueCoverLoader { ImageBitmap(2, 2) }) }

        onNodeWithTag(catalogueCoverTag(covered), useUnmergedTree = true).assertExists()
        onNodeWithTag(catalogueCoverTag(moonstone), useUnmergedTree = true).assertDoesNotExist()
        onNodeWithText("Covered").assertIsDisplayed()
        onNodeWithText("The Moonstone").assertIsDisplayed()
    }

    @Test
    fun aCoverFailureOrAMissingLoaderLeavesThePlateInPlace() = runComposeUiTest {
        val covered = anEntry(
            sourceId = "covered",
            title = "Covered",
            author = "An Author",
            language = "en",
            coverUrl = "https://covers.test/covered.jpg",
        )
        val controller = CatalogueController(listOf(covered), readingLanguages = listOf("en"))
        setContent { Catalogue(controller, covers = CatalogueCoverLoader { null }) }

        onNodeWithTag(catalogueCoverTag(covered), useUnmergedTree = true).assertDoesNotExist()
        onNodeWithText("Covered").assertIsDisplayed()
    }

    @Test
    fun aRowWithNoAuthorShowsNoAuthorLineAndNoPlaceholder() = runComposeUiTest {
        val controller = CatalogueController(entries, readingLanguages = listOf("en", "fr", "it"))
        setContent { Catalogue(controller) }

        onNodeWithTag(catalogueRowTag(anonymous)).assertContentDescriptionEquals(
            "Anonymous Poem. English. Not downloaded.",
        )
        onNodeWithText("Author unknown").assertDoesNotExist()
        onNodeWithTag(catalogueRowTag(anonymous)).assertTextContains("Anonymous Poem")
        onNodeWithTag(catalogueRowTag(anonymous)).assertTextContains("English · Not downloaded", substring = true)
    }

    @Test
    fun everyControlClearsTheTouchTargetFloor() = runComposeUiTest {
        val controller = CatalogueController(entries, readingLanguages = listOf("en", "fr", "it"))
        setContent { Catalogue(controller) }

        assertEveryTouchTargetClearsTheFloor("Catalogue")
    }

    @Test
    fun attributionNamesEachCatalogueSourceAndItsLicence() = runComposeUiTest {
        setContent {
            LektoTheme {
                AttributionScreen(
                    metadata = null,
                    catalogue = entries,
                    modifier = Modifier.size(width = 360.dp, height = 1200.dp),
                )
            }
        }

        onNodeWithText("Standard Ebooks").assertIsDisplayed()
        onNodeWithText("CC0-1.0", substring = true).assertIsDisplayed()
        onNodeWithText("Liber Liber").assertIsDisplayed()
        onNodeWithText("CC-BY-NC-SA-4.0", substring = true).assertIsDisplayed()
        onNodeWithText("https://creativecommons.org/publicdomain/zero/1.0/", substring = true).assertIsDisplayed()
        onNodeWithText("https://creativecommons.org/licenses/by-nc-sa/4.0/", substring = true).assertIsDisplayed()
        onAllNodesWithText("https://example.com").assertCountEquals(2)
    }

    @Test
    fun attributionListsAThirdSourceAndAnotherLicenceWithoutAnAppEdit() = runComposeUiTest {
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
        setContent {
            LektoTheme {
                AttributionScreen(
                    metadata = null,
                    catalogue = shipped,
                    modifier = Modifier.size(width = 360.dp, height = 1200.dp),
                )
            }
        }

        onNodeWithText("A new source").assertIsDisplayed()
        onNodeWithText("CC0-1.0", substring = true).assertIsDisplayed()
        onNodeWithText("Standard Ebooks").assertIsDisplayed()
        onNodeWithText("CC-BY-NC-SA-4.0", substring = true).assertIsDisplayed()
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
