package app.lekto.tools.catalogue

import org.jsoup.Jsoup
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * The Liber Liber book page and download interstitial (ticket #364): the page
 * names its canonical address, licence, language and opaque EPUB endpoint; the
 * interstitial names the one static EPUB file. No test touches the network.
 */
class LiberLiberPageTest {

    @Test
    fun `the page yields its canonical address, licence, language and epub endpoint`() {
        val page = parsedPage("ll-promessi-sposi.html", Fixtures.PROMESSI_PAGE_URL)

        assertEquals(Fixtures.PROMESSI_PAGE_URL, page.pageUrl)
        assertEquals("CC-BY-NC-SA-4.0", page.licence)
        assertEquals("it", page.language)
        assertEquals(Fixtures.PROMESSI_ENDPOINT, page.epubEndpoint)
    }

    @Test
    fun `the canonical address keeps its trailing slash`() {
        val page = parsedPage("ll-lettere-damore.html", Fixtures.LETTERE_PAGE_URL)

        assertEquals(Fixtures.LETTERE_PAGE_URL, page.pageUrl)
    }

    @Test
    fun `the amazon shop link is not mistaken for the free epub endpoint`() {
        val html = Fixtures.text("ll-promessi-sposi.html").replace(
            "<a href=\"https://liberliber.it/opere/download/?op=2346366&type=opera_url_epub\">",
            "<a href=\"https://liberliber.it/opere/download/?op=2346366&type=opera_url_epub_amazon_a\">Amazon</a>" +
                "<a href=\"https://liberliber.it/opere/download/?op=2346366&type=opera_url_epub\">",
        )

        assertEquals(Fixtures.PROMESSI_ENDPOINT, pageOf(html).epubEndpoint)
    }

    @Test
    fun `an unknown licence is skipped rather than guessed`() {
        val html = Fixtures.text("ll-promessi-sposi.html").replace(
            "https://creativecommons.org/licenses/by-nc-sa/4.0/",
            "https://example.com/not-a-licence/",
        )

        assertEquals(BookPageRead.Skipped("unknown licence"), readLiberLiberPage(html, Fixtures.PROMESSI_PAGE_URL))
    }

    @Test
    fun `a page without the epub endpoint is skipped`() {
        val document = Jsoup.parse(Fixtures.text("ll-promessi-sposi.html"))
        document.select("a[href*=\"type=opera_url_epub\"]").forEach { element -> element.remove() }

        assertEquals(
            BookPageRead.Skipped("no epub endpoint"),
            readLiberLiberPage(document.outerHtml(), Fixtures.PROMESSI_PAGE_URL),
        )
    }

    @Test
    fun `each fixture interstitial yields its static epub`() {
        assertEquals(
            "https://www.liberliber.eu/mediateca/libri/m/manzoni/i_promessi_sposi/epub/manzoni_i_promessi_sposi.epub",
            readLiberLiberInterstitial(Fixtures.text("ll-download-interstitial-promessi.html")),
        )
        assertEquals(
            "https://www.liberliber.eu/mediateca/libri/g/gozzano/lettere_d_amore/epub/gozzano_lettere_d_amore.epub",
            readLiberLiberInterstitial(Fixtures.text("ll-download-interstitial-lettere.html")),
        )
        assertEquals(
            "https://www.liberliber.eu/mediateca/libri/p/pirandello/quaderni_di_serafino_gubbio/epub/" +
                "pirandello_quaderni_di_sera_etc.epub",
            readLiberLiberInterstitial(Fixtures.text("ll-download-interstitial-quaderni.html")),
        )
    }

    @Test
    fun `an interstitial outside the static host is refused`() {
        val html = Fixtures.text("ll-download-interstitial-promessi.html").replace(
            "https://www.liberliber.eu/",
            "https://example.com/",
        )

        assertNull(readLiberLiberInterstitial(html))
    }

    @Test
    fun `an interstitial without the hidden input is refused`() {
        val html = Fixtures.text("ll-download-interstitial-promessi.html").replace("id=\"myUrl\"", "id=\"other\"")

        assertNull(readLiberLiberInterstitial(html))
    }

    private fun parsedPage(fixtureName: String, pageUrl: String): BookPage = pageOf(Fixtures.text(fixtureName), pageUrl)

    private fun pageOf(html: String, pageUrl: String = Fixtures.PROMESSI_PAGE_URL): BookPage =
        (readLiberLiberPage(html, pageUrl) as BookPageRead.Read).page
}
