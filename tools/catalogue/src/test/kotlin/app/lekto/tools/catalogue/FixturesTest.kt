package app.lekto.tools.catalogue

/**
 * Shared test fixtures for both catalogue sources. The architecture policy keeps
 * a module's test source set to `*Test.kt` files, so this support file carries the
 * suffix too; it holds no tests of its own.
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
