package app.lekto.tools.catalogue

import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The Liber Liber adapter's golden (ticket #364): the real index excerpt, four
 * book pages and their download interstitials produce the pinned Italian
 * entries; adding Standard Ebooks' fixture walk produces the pinned combined
 * asset. A second run is byte-identical. No test touches the network.
 */
class LiberLiberAdapterTest {

    @Test
    fun `the fixture walk produces the pinned Italian catalogue`() {
        val produced = encodeCatalogue(LiberLiberAdapter(liberLiberFetcher()).entries())

        assertEquals(Fixtures.text("golden/catalogue-liber-liber.json"), produced)
    }

    @Test
    fun `the two sources produce the pinned combined catalogue`() {
        val entries = StandardEbooksAdapter(standardEbooksFetcher()).entries() +
            LiberLiberAdapter(liberLiberFetcher()).entries()

        assertEquals(Fixtures.text("golden/catalogue-both-sources.json"), encodeCatalogue(entries))
    }

    @Test
    fun `a second run over unchanged input is byte-identical`() {
        val first = encodeCatalogue(LiberLiberAdapter(liberLiberFetcher()).entries())
        val second = encodeCatalogue(LiberLiberAdapter(liberLiberFetcher()).entries())

        assertEquals(first, second)
    }

    @Test
    fun `the walk fetches the index once then each page with its interstitial`() {
        val fetcher = liberLiberFetcher()

        LiberLiberAdapter(fetcher).entries()

        assertEquals(
            listOf(
                LiberLiber.INDEX_URL,
                Fixtures.PROMESSI_PAGE_URL,
                Fixtures.PROMESSI_ENDPOINT,
                Fixtures.LETTERE_PAGE_URL,
                Fixtures.LETTERE_ENDPOINT,
                Fixtures.ANARCHISMO_PAGE_URL,
                Fixtures.ANARCHISMO_ENDPOINT,
                Fixtures.QUADERNI_PAGE_URL,
                Fixtures.QUADERNI_ENDPOINT,
            ),
            fetcher.requests,
        )
    }

    @Test
    fun `the Italian entries omit the description even when the page carries one`() {
        assertTrue(Fixtures.text("ll-quaderni-serafino.html").contains("descrizione breve:"))

        val entries = LiberLiberAdapter(liberLiberFetcher()).entries()
        val quaderni = entries.first { entry -> entry.sourceId == QUADERNI_SOURCE_ID }

        assertNull(quaderni.description)
        assertTrue(entries.all { entry -> entry.description == null })
    }

    @Test
    fun `an empty interstitial is retried once and then used`() {
        val fetcher = EmptyOnceFetcher(liberLiberBodies(), Fixtures.PROMESSI_ENDPOINT)

        val entries = LiberLiberAdapter(fetcher).entries()

        assertEquals(4, entries.size)
        assertEquals(2, fetcher.reads(Fixtures.PROMESSI_ENDPOINT))
    }

    @Test
    fun `a work page the source no longer has is skipped, not fatal`() {
        val fetcher = FailingUrlFetcher(liberLiberBodies(), Fixtures.LETTERE_PAGE_URL)
        val skips = mutableListOf<String>()

        val entries = LiberLiberAdapter(fetcher, onSkip = skips::add).entries()

        assertEquals(3, entries.size)
        assertEquals(
            listOf("${Fixtures.LETTERE_PAGE_URL}: GET ${Fixtures.LETTERE_PAGE_URL} failed with HTTP 404"),
            skips,
        )
    }

    @Test
    fun `a persistently empty interstitial is skipped and reported`() {
        val bodies = liberLiberBodies() + (Fixtures.PROMESSI_ENDPOINT to "")
        val fetcher = FixtureFetcher(bodies)
        val skips = mutableListOf<String>()

        val entries = LiberLiberAdapter(fetcher, onSkip = skips::add).entries()

        assertEquals(3, entries.size)
        assertEquals(2, fetcher.requests.count { url -> url == Fixtures.PROMESSI_ENDPOINT })
        assertEquals(listOf("${Fixtures.PROMESSI_ENDPOINT}: no static epub"), skips)
    }

    private fun liberLiberFetcher(): FixtureFetcher = FixtureFetcher(liberLiberBodies())

    private fun standardEbooksFetcher(): FixtureFetcher = FixtureFetcher(
        mapOf(
            StandardEbooks.SITEMAP_URL to Fixtures.text("se-sitemap-excerpt.xml"),
            "https://standardebooks.org/ebooks/jane-austen/pride-and-prejudice" to
                Fixtures.text("se-pride-and-prejudice.html"),
            "https://standardebooks.org/ebooks/joseph-conrad_ford-madox-ford/the-inheritors" to
                Fixtures.text("se-the-inheritors.html"),
            "https://standardebooks.org/ebooks/victor-hugo/les-miserables/isabel-f-hapgood" to
                Fixtures.text("se-les-miserables-hapgood.html"),
        ),
    )
}

/** The excerpt index and every page and interstitial it names. */
private fun liberLiberBodies(): Map<String, String> = mapOf(
    LiberLiber.INDEX_URL to Fixtures.text("ll-index-excerpt.html"),
    Fixtures.PROMESSI_PAGE_URL to Fixtures.text("ll-promessi-sposi.html"),
    Fixtures.LETTERE_PAGE_URL to Fixtures.text("ll-lettere-damore.html"),
    Fixtures.ANARCHISMO_PAGE_URL to Fixtures.text("ll-anarchismo.html"),
    Fixtures.QUADERNI_PAGE_URL to Fixtures.text("ll-quaderni-serafino.html"),
    Fixtures.PROMESSI_ENDPOINT to Fixtures.text("ll-download-interstitial-promessi.html"),
    Fixtures.LETTERE_ENDPOINT to Fixtures.text("ll-download-interstitial-lettere.html"),
    Fixtures.ANARCHISMO_ENDPOINT to Fixtures.text("ll-download-interstitial-anarchismo.html"),
    Fixtures.QUADERNI_ENDPOINT to Fixtures.text("ll-download-interstitial-quaderni.html"),
)

/** Serves every body except [failingUrl], which the source answers with HTTP 404. */
private class FailingUrlFetcher(private val bodies: Map<String, String>, private val failingUrl: String) : Fetcher {

    override fun get(url: String): String {
        if (url == failingUrl) throw IOException("GET $url failed with HTTP 404")
        return bodies[url] ?: error("unexpected request: $url")
    }
}

/** Serves every body except [emptyUrl], which answers empty once before its real body. */
private class EmptyOnceFetcher(private val bodies: Map<String, String>, private val emptyUrl: String) : Fetcher {

    private val reads = mutableMapOf<String, Int>()

    fun reads(url: String): Int = reads[url] ?: 0

    override fun get(url: String): String {
        val count = reads.merge(url, 1, Int::plus) ?: 0
        if (url == emptyUrl && count == 1) return ""
        return bodies[url] ?: error("unexpected request: $url")
    }
}

private const val QUADERNI_SOURCE_ID = "luigi-pirandello/quaderni-di-serafino-gubbio-operatore"
