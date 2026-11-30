package app.lekto.tools.catalogue

import org.jsoup.Jsoup
import org.jsoup.parser.Parser
import java.net.URI

/**
 * The published page URLs a Standard Ebooks sitemap names, sorted so the walk is
 * deterministic.
 *
 * A candidate is a work page (`/ebooks/{author}/{work}`) or a translated edition
 * (`/ebooks/{author}/{work}/{translator}`), but not a `/text` or
 * `/text/single-page` reading view. It is published when the flat sitemap also
 * names its `/text` child; the other candidates are placeholders with no EPUB.
 */
internal fun publishedPages(sitemap: String): List<String> {
    val locs = Jsoup.parse(sitemap, "", Parser.xmlParser())
        .select("loc")
        .map { loc -> loc.text().trim() }
        .filter(String::isNotEmpty)
        .toSet()
    return locs
        .filter { url -> isEbookPage(url) && "${url.trimEnd('/')}/text" in locs }
        .sorted()
}

private val WORK_PAGE = Regex("""^/ebooks/[^/]+/[^/]+$""")
private val TRANSLATED_PAGE = Regex("""^/ebooks/[^/]+/[^/]+/[^/]+$""")

private fun isEbookPage(url: String): Boolean {
    val path = runCatching { URI(url).path }.getOrNull() ?: return false
    val isReadingView = path.endsWith("/text") || path.endsWith("/text/single-page")
    return !isReadingView && (WORK_PAGE.matches(path) || TRANSLATED_PAGE.matches(path))
}
