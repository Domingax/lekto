package app.lekto.tools.catalogue

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/**
 * The fixtures both catalogue sources' suites share: the committed pages the
 * adapters parse, and the in-memory fetcher that answers them. The file also
 * carries the test that the fixtures resolve, so its `*Test.kt` name — which the
 * architecture policy requires in a test source set — describes what it holds.
 */
internal object Fixtures {

    fun text(name: String): String = checkNotNull(
        Fixtures::class.java.getResourceAsStream("/$name"),
    ) { "missing test resource /$name" }.bufferedReader().use { reader -> reader.readText() }

    const val PROMESSI_PAGE_URL: String =
        "https://liberliber.it/autori/autori-m/alessandro-francesco-tommaso-manzoni/" +
            "i-promessi-sposi-edizione-a-mondadori-1985/"
    const val LETTERE_PAGE_URL: String = "https://liberliber.it/autori/autori-g/guido-gozzano/lettere-damore/"
    const val ANARCHISMO_PAGE_URL: String =
        "https://liberliber.it/autori/autori-m/errico-malatesta/anarchismo-e-democrazia/"
    const val QUADERNI_PAGE_URL: String =
        "https://liberliber.it/autori/autori-p/luigi-pirandello/quaderni-di-serafino-gubbio-operatore/"

    const val PROMESSI_ENDPOINT: String = "https://liberliber.it/opere/download/?op=2346366&type=opera_url_epub"
    const val LETTERE_ENDPOINT: String = "https://liberliber.it/opere/download/?op=2345975&type=opera_url_epub"
    const val ANARCHISMO_ENDPOINT: String = "https://liberliber.it/opere/download/?op=2346328&type=opera_url_epub"
    const val QUADERNI_ENDPOINT: String = "https://liberliber.it/opere/download/?op=2346921&type=opera_url_epub"
}

/** An in-memory [Fetcher] over the committed fixtures; it records every request. */
internal class FixtureFetcher(private val bodies: Map<String, String>) : Fetcher {

    val requests: MutableList<String> = mutableListOf()

    override fun get(url: String): String {
        requests += url
        return bodies[url] ?: error("unexpected request: $url")
    }
}

/**
 * The fixtures' own suite (ticket #357): a renamed or missing resource fails here,
 * named, instead of in whichever adapter suite happened to load it first.
 */
class CatalogueFixturesTest {

    @Test
    fun `every fixture the adapters name resolves`() {
        val names = listOf(
            "se-sitemap-excerpt.xml",
            "se-pride-and-prejudice.html",
            "se-the-inheritors.html",
            "se-placeholder-prince-zaleski.html",
            "ll-index-epub.html",
            "ll-promessi-sposi.html",
            "ll-lettere-damore.html",
            "ll-anarchismo.html",
            "ll-quaderni-serafino.html",
        )

        names.forEach { name -> assertEquals(true, Fixtures.text(name).isNotBlank(), name) }
    }

    @Test
    fun `the fetcher answers only the bodies it was given and records every request`() {
        val fetcher = FixtureFetcher(mapOf(Fixtures.PROMESSI_PAGE_URL to "<html></html>"))

        assertEquals("<html></html>", fetcher.get(Fixtures.PROMESSI_PAGE_URL))
        assertEquals(listOf(Fixtures.PROMESSI_PAGE_URL), fetcher.requests)
        assertFailsWith<IllegalStateException> { fetcher.get(Fixtures.LETTERE_PAGE_URL) }
    }
}
