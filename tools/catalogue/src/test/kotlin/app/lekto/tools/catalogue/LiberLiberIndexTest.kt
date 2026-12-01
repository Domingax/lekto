package app.lekto.tools.catalogue

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * The Liber Liber index reader (ticket #364): one `<ul>` under
 * `div.fusion-text.fusion-text-1`, one row per ePub work, the duplicate row
 * collapsed, and the index's own typography kept. The full 443 KB index is a
 * real response; no test touches the network.
 */
class LiberLiberIndexTest {

    @Test
    fun `the full index names 493 unique works from 494 rows`() {
        val books = indexedBooks(Fixtures.text("ll-index-epub.html"))

        assertEquals(493, books.size)
        assertEquals(493, books.map(IndexedBook::sourceId).distinct().size)
    }

    @Test
    fun `the duplicated row appears once`() {
        val books = indexedBooks(Fixtures.text("ll-index-epub.html"))

        assertEquals(1, books.count { book -> book.sourceId == "guglielmo-ferrero/le-donne-dei-cesari" })
    }

    @Test
    fun `the first and last rows are pinned to the fixture`() {
        val books = indexedBooks(Fixtures.text("ll-index-epub.html"))

        assertEquals("Il 20. secolo. La conquista delle regioni aeree", books.first().title)
        assertEquals("La volpe", books.last().title)
    }

    @Test
    fun `the index's own title and author typography is kept`() {
        val books = indexedBooks(Fixtures.text("ll-index-epub.html")).associateBy(IndexedBook::title)

        assertEquals("Lettere d’amore", books.getValue("Lettere d’amore").title)
        assertEquals(
            "Guido Gozzano e Amalia Guglielminetti",
            books.getValue("Lettere d’amore").author,
        )
        assertEquals(
            "Lewis Carroll (alias Charles Lutwidge Dodgson)",
            books.getValue("Alice nel paese delle meraviglie").author,
        )
        assertEquals("Errico Malatesta e Francesco Saverio Merlino", books.getValue("Anarchismo e democrazia").author)
    }

    @Test
    fun `an anonymous work whose author text repeats its title omits the author`() {
        val books = indexedBooks(Fixtures.text("ll-index-epub.html"))

        assertNull(books.first { book -> book.title == "Kalevala" }.author)
    }

    @Test
    fun `the excerpt names the four fixture works and their stable ids`() {
        val books = indexedBooks(Fixtures.text("ll-index-excerpt.html"))

        assertEquals(
            listOf(
                "alessandro-francesco-tommaso-manzoni/i-promessi-sposi-edizione-a-mondadori-1985",
                "guido-gozzano/lettere-damore",
                "errico-malatesta/anarchismo-e-democrazia",
                "luigi-pirandello/quaderni-di-serafino-gubbio-operatore",
            ),
            books.map(IndexedBook::sourceId),
        )
    }
}
