package app.lekto.catalogue

import app.lekto.core.catalogue.CatalogueEntry
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * The source facts the app derives from the shipped **Entries** (issue #362;
 * docs/design.md §7.9): a source's licence is per entry (ADR-0056), so the facts
 * are the distinct (source, licence, page) triples the asset supports and nothing
 * the app writes down for itself.
 */
class CatalogueSourceFactsTest {

    @Test
    fun `the facts are the distinct source, licence and page triples the entries carry`() {
        val entries = listOf(
            anEntry(source = "standard_ebooks", sourceId = "pride", licence = "CC0-1.0"),
            anEntry(source = "standard_ebooks", sourceId = "emma", licence = "CC0-1.0"),
            anEntry(source = "liber_liber", sourceId = "malavoglia", licence = "CC-BY-NC-SA-4.0"),
        )

        assertEquals(
            listOf(
                CatalogueSourceFacts(
                    "liber_liber",
                    "Liber Liber",
                    "CC-BY-NC-SA-4.0",
                    "https://creativecommons.org/licenses/by-nc-sa/4.0/",
                    "https://liber_liber.example",
                ),
                CatalogueSourceFacts(
                    "standard_ebooks",
                    "Standard Ebooks",
                    "CC0-1.0",
                    "https://creativecommons.org/publicdomain/zero/1.0/",
                    "https://standard_ebooks.example",
                ),
            ),
            catalogueSources(entries),
        )
    }

    @Test
    fun `a source whose entries carry two licences yields a fact for each`() {
        val entries = listOf(
            anEntry(source = "standard_ebooks", sourceId = "pride", licence = "CC0-1.0"),
            anEntry(source = "standard_ebooks", sourceId = "a-nc-edition", licence = "CC-BY-NC-SA-4.0"),
        )

        assertEquals(
            listOf("CC-BY-NC-SA-4.0", "CC0-1.0"),
            catalogueSources(entries).map(CatalogueSourceFacts::licence).sorted(),
        )
    }

    @Test
    fun `an unknown source is listed under a humanised id without an app edit`() {
        val entries = listOf(anEntry(source = "a_new_source", sourceId = "new-book", licence = "CC0-1.0"))

        val facts = catalogueSources(entries).single()

        assertEquals("a_new_source", facts.id)
        assertEquals("A new source", facts.name)
        assertEquals("CC0-1.0", facts.licence)
    }

    @Test
    fun `a known source keeps the name the app writes for it`() {
        assertEquals("Standard Ebooks", catalogueSourceName("standard_ebooks"))
        assertEquals("Liber Liber", catalogueSourceName("liber_liber"))
    }

    @Test
    fun `a shipped licence points at its deed and an unknown one names no address`() {
        assertEquals(
            "https://creativecommons.org/publicdomain/zero/1.0/",
            catalogueLicenceUrl("CC0-1.0"),
        )
        assertEquals(
            "https://creativecommons.org/licenses/by-nc-sa/4.0/",
            catalogueLicenceUrl("CC-BY-NC-SA-4.0"),
        )
        assertNull(catalogueLicenceUrl("CC-BY-4.0"))
    }
}

/** An entry shaped like a source's, with the three fields the facts read. */
private fun anEntry(source: String, sourceId: String, licence: String): CatalogueEntry = CatalogueEntry(
    source = source,
    sourceId = sourceId,
    title = "A Book",
    author = null,
    language = "en",
    fileUrl = "https://$source.example/$sourceId.epub",
    pageUrl = "https://$source.example/$sourceId",
    fileName = "$sourceId.epub",
    licence = licence,
)
