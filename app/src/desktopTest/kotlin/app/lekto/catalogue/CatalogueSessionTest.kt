package app.lekto.catalogue

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import app.lekto.core.book.Book
import app.lekto.core.book.BookFormat
import app.lekto.core.catalogue.CatalogueEntry
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotSame
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * The Catalogue session's view state (issue #418): it is built once per query,
 * chip selection, download or books change, and an unrelated ancestor
 * recomposition reads the same value instead of rebuilding the 2 041 rows.
 */
@OptIn(ExperimentalTestApi::class)
@Suppress("MagicNumber")
class CatalogueSessionTest {

    private val entry = CatalogueEntry(
        source = "standard_ebooks",
        sourceId = "the-moonstone",
        title = "The Moonstone",
        author = "Wilkie Collins",
        language = "en",
        fileUrl = "https://standardebooks.test/the-moonstone.epub",
        pageUrl = "https://standardebooks.test/the-moonstone",
        fileName = "the-moonstone.epub",
        licence = "CC0-1.0",
    )

    /** The entry as a downloaded book: its **Catalogue origin** marks it owned. */
    private val ownedBook = Book(
        id = "book",
        title = "The Moonstone",
        language = "en",
        format = BookFormat.EPUB,
        fileName = "the-moonstone.epub",
        catalogueSource = "standard_ebooks",
        catalogueSourceId = "the-moonstone",
        cataloguePageUrl = "https://standardebooks.test/the-moonstone",
        catalogueLicence = "CC0-1.0",
    )

    @Test
    fun anUnrelatedRecompositionReadsTheSameState() = runComposeUiTest {
        val controller = CatalogueController(entries = listOf(entry))
        val session = CatalogueSession(controller, emptyList(), covers = null, openUrl = {})
        var tick by mutableStateOf(0)
        val seen = mutableListOf<CatalogueUiState>()

        setContent {
            tick
            seen += session.state
        }
        runOnIdle { tick++ }
        waitForIdle()
        runOnIdle { tick++ }
        waitForIdle()

        assertEquals(3, seen.size, "each ancestor recomposition read the state")
        seen.forEach { read -> assertSame(seen.first(), read, "an unrelated recomposition reuses the same state") }
    }

    @Test
    fun aQueryProducesANewState() = runComposeUiTest {
        val controller = CatalogueController(entries = listOf(entry))
        val session = CatalogueSession(controller, emptyList(), covers = null, openUrl = {})
        setContent { session.state }

        val before = session.state
        controller.search("moon")
        waitForIdle()

        val after = session.state
        assertNotSame(before, after, "a query must rebuild the rows")
        assertEquals(listOf(entry), after.listing.rows.map { row -> row.entry })
    }

    @Test
    fun aLanguageChipProducesANewState() = runComposeUiTest {
        val italian = entry.copy(sourceId = "italian", title = "Italian", language = "it")
        val controller = CatalogueController(entries = listOf(entry, italian))
        val session = CatalogueSession(controller, emptyList(), covers = null, openUrl = {})
        setContent { session.state }

        val before = session.state
        controller.toggleLanguage("it")
        waitForIdle()

        val after = session.state
        assertNotSame(before, after, "a chip selection must rebuild the rows")
        assertTrue("it" !in after.selectedLanguages)
        assertEquals(listOf(entry), after.listing.rows.map { row -> row.entry })
    }

    @Test
    fun aBooksChangeRebuildsTheSessionAndMarksTheEntryOwned() = runComposeUiTest {
        val controller = CatalogueController(entries = listOf(entry))
        var books by mutableStateOf(emptyList<Book>())
        val sessions = mutableListOf<CatalogueSession>()

        setContent {
            sessions += rememberCatalogueSession(controller, books, covers = null, openUrl = {})
        }
        val before = sessions.first()
        assertEquals(CatalogueEntryState.NotDownloaded, before.state.stateOf(entry))

        runOnIdle { books = listOf(ownedBook) }
        waitForIdle()

        val after = sessions.last()
        assertNotSame(before, after, "a shelf change must rebuild the session")
        assertEquals(CatalogueEntryState.InLibrary, after.state.stateOf(entry))
    }

    @Test
    fun aDownloadStateChangeProducesANewState() = runComposeUiTest {
        val controller = CatalogueController(entries = listOf(entry))
        val session = CatalogueSession(controller, emptyList(), covers = null, openUrl = {})
        setContent { session.state }

        val before = session.state
        // No downloader is wired: pressing Download marks the entry failed.
        controller.download(entry)
        waitForIdle()

        val after = session.state
        assertNotSame(before, after, "a download state must reach the view state")
        assertEquals(CatalogueEntryState.Failed, after.stateOf(entry))
    }
}
