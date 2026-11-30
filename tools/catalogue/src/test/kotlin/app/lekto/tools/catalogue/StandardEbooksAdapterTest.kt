package app.lekto.tools.catalogue

import org.jsoup.Jsoup
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * The Standard Ebooks adapter's golden (ticket #360): the committed sitemap
 * excerpt and page fixtures produce the pinned asset, and a second run over the
 * same bytes is byte-identical. The fixtures are real responses fetched for the
 * #358 spike; no test touches the network.
 */
class StandardEbooksAdapterTest {

    @Test
    fun `the sitemap names the three published pages and not the placeholder`() {
        assertEquals(THREE_PUBLISHED_PAGES, publishedPages(fixture("se-sitemap-excerpt.xml")))
    }

    @Test
    fun `the fixture walk produces the pinned catalogue`() {
        val produced = encodeCatalogue(StandardEbooksAdapter(sitemapFetcher()).entries())

        assertEquals(fixture("golden/catalogue.json"), produced)
    }

    @Test
    fun `a second run over unchanged input is byte-identical`() {
        val first = encodeCatalogue(StandardEbooksAdapter(sitemapFetcher()).entries())
        val second = encodeCatalogue(StandardEbooksAdapter(sitemapFetcher()).entries())

        assertEquals(first, second)
    }

    @Test
    fun `the walk fetches the sitemap and only the three published pages`() {
        val fetcher = sitemapFetcher()

        StandardEbooksAdapter(fetcher).entries()

        assertEquals(4, fetcher.requests.size)
        assertEquals(StandardEbooks.SITEMAP_URL, fetcher.requests.first())
        assertEquals(THREE_PUBLISHED_PAGES, fetcher.requests.drop(1))
    }

    @Test
    fun `a placeholder page is skipped without an entry`() {
        val pageUrl = "https://standardebooks.org/ebooks/m-p-shiel/prince-zaleski"

        val result = parseStandardEbooksPage(fixture("se-placeholder-prince-zaleski.html"), pageUrl)

        assertEquals(PageResult.Skipped("placeholder"), result)
    }

    @Test
    fun `a page without a synopsis falls back to the abstract`() {
        val html = without("div[property=\"schema:description\"]", fixture("se-pride-and-prejudice.html"))

        val entry = (parseStandardEbooksPage(html, PRIDE_PAGE_URL) as PageResult.Parsed).entry

        assertEquals(
            "A Regency-era novel of manners in which five women try to adjust to their new neighbor, " +
                "an eligible gentleman.",
            entry.description,
        )
    }

    @Test
    fun `a page with no author omits the field`() {
        val html = without("a[property=\"schema:author\"]", fixture("se-pride-and-prejudice.html"))

        val entry = (parseStandardEbooksPage(html, PRIDE_PAGE_URL) as PageResult.Parsed).entry

        assertNull(entry.author)
    }

    @Test
    fun `an unknown licence is skipped rather than guessed`() {
        val html = fixture("se-pride-and-prejudice.html").replace(
            "https://creativecommons.org/publicdomain/zero/1.0/",
            "https://example.com/not-a-licence/",
        )

        val result = parseStandardEbooksPage(html, PRIDE_PAGE_URL)

        assertEquals(PageResult.Skipped("unknown licence"), result)
    }

    @Test
    fun `the compatible epub is chosen over the advanced and kepub editions`() {
        val entry = (
            parseStandardEbooksPage(
                fixture("se-pride-and-prejudice.html"),
                PRIDE_PAGE_URL,
            ) as PageResult.Parsed
            )
            .entry

        assertEquals("jane-austen_pride-and-prejudice.epub", entry.fileName)
        assertEquals(
            "https://standardebooks.org/ebooks/jane-austen/pride-and-prejudice/downloads/" +
                "jane-austen_pride-and-prejudice.epub?source=download",
            entry.fileUrl,
        )
    }

    private fun sitemapFetcher(): FixtureFetcher = FixtureFetcher(
        mapOf(
            StandardEbooks.SITEMAP_URL to fixture("se-sitemap-excerpt.xml"),
            PRIDE_PAGE_URL to fixture("se-pride-and-prejudice.html"),
            INHERITORS_PAGE_URL to fixture("se-the-inheritors.html"),
            LES_MISERABLES_PAGE_URL to fixture("se-les-miserables-hapgood.html"),
        ),
    )
}

/** An in-memory [Fetcher] over the committed fixtures; it records every request. */
private class FixtureFetcher(private val bodies: Map<String, String>) : Fetcher {

    val requests: MutableList<String> = mutableListOf()

    override fun get(url: String): String {
        requests += url
        return bodies[url] ?: error("unexpected request: $url")
    }
}

private fun fixture(name: String): String = checkNotNull(
    StandardEbooksAdapterTest::class.java.getResourceAsStream("/$name"),
) { "missing test resource /$name" }.bufferedReader().use { it.readText() }

/** The fixture with [selector] removed, to pin one page-level edge case. */
private fun without(selector: String, html: String): String {
    val document = Jsoup.parse(html)
    document.select(selector).forEach { element -> element.remove() }
    return document.outerHtml()
}

private const val PRIDE_PAGE_URL = "https://standardebooks.org/ebooks/jane-austen/pride-and-prejudice"
private const val INHERITORS_PAGE_URL =
    "https://standardebooks.org/ebooks/joseph-conrad_ford-madox-ford/the-inheritors"
private const val LES_MISERABLES_PAGE_URL =
    "https://standardebooks.org/ebooks/victor-hugo/les-miserables/isabel-f-hapgood"

private val THREE_PUBLISHED_PAGES = listOf(PRIDE_PAGE_URL, INHERITORS_PAGE_URL, LES_MISERABLES_PAGE_URL)
    .sorted()
