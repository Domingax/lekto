package app.lekto.tools.catalogue

import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import java.net.URI
import java.text.Normalizer

/**
 * One work the Liber Liber ePub index names, before its page is read: its
 * stable identity, the page that describes it, and the index's own title and
 * author text (ticket #364).
 *
 * [author] is absent when the row names none, or when the source repeats the
 * work's title in the author position (an anonymous work such as *Kalevala*);
 * it is never invented.
 */
internal data class IndexedBook(val sourceId: String, val pageUrl: String, val title: String, val author: String?)

/**
 * The works the ePub index names, deduplicated by work URL.
 *
 * The list is `div.fusion-text.fusion-text-1 > ul > li`; a row is kept only when
 * it carries a work-shaped anchor (`/autori/{bucket}/{author}/{work}/`). The
 * index prints one duplicate row, so the result is deduplicated by page URL.
 */
internal fun indexedBooks(indexHtml: String): List<IndexedBook> = Jsoup.parse(indexHtml, LiberLiber.INDEX_URL)
    .select("div.fusion-text.fusion-text-1 > ul > li")
    .mapNotNull(::indexedBook)
    .distinctBy(IndexedBook::pageUrl)

@Suppress("ReturnCount") // Each guard rejects one malformed row; a flat `when` would obscure them.
private fun indexedBook(row: Element): IndexedBook? {
    val (workAnchor, pageUrl) = row.select("a[href]")
        .firstNotNullOfOrNull { anchor -> anchor.workPage() }
        ?: return null
    val sourceId = sourceIdOf(pageUrl) ?: return null
    val titleElement = row.selectFirst("em") ?: workAnchor
    val title = titleElement.text().collapsed().ifBlank { workAnchor.text().collapsed() }
    if (title.isEmpty()) return null
    return IndexedBook(sourceId, pageUrl, title, authorOf(row, titleElement, title))
}

/** This anchor's absolute work-page address, when its path has the documented shape. */
private fun Element.workPage(): Pair<Element, String>? {
    val href = absUrl("href").ifBlank { attr("href") }
    val path = runCatching { URI(href).path }.getOrNull() ?: return null
    return if (WORK_PAGE.matches(path)) this to href else null
}

/** The canonical path below `/autori/{bucket}/`, without its trailing slash. */
private fun sourceIdOf(pageUrl: String): String? = runCatching { URI(pageUrl).path }.getOrNull()
    ?.removePrefix("/autori/")
    ?.split('/')
    ?.filter(String::isNotBlank)
    ?.drop(1)
    ?.joinToString("/")
    ?.ifBlank { null }

/**
 * The index's author text: the row with its title removed, stripped of the
 * leading `di` and of separator punctuation. The Italian conjunction and
 * aliases are kept exactly as printed; a name equal to the title is an
 * anonymous work and yields no author.
 */
private fun authorOf(row: Element, titleElement: Element, title: String): String? {
    titleElement.remove()
    val author = row.text().collapsed()
        .trim { character -> character in AUTHOR_SEPARATORS }
        .replaceFirst(DI_PREFIX, "")
        .trim { character -> character in AUTHOR_SEPARATORS }
    return author.takeIf { name -> name.isNotEmpty() && name.folded() != title.folded() }
}

/** The case-, accent- and punctuation-insensitive form used only for the anonymous-work rule. */
private fun String.folded(): String = Normalizer.normalize(lowercase(), Normalizer.Form.NFD)
    .replace(MARKS, "")
    .replace(NON_ALPHANUMERIC, " ")
    .trim()

private val WORK_PAGE = Regex("""^/autori/[^/]+/[^/]+/[^/]+/?$""")
private val DI_PREFIX = Regex("""^di\b""")
private val MARKS = Regex("""\p{M}+""")
private val NON_ALPHANUMERIC = Regex("""[^a-z0-9]+""")
private const val AUTHOR_SEPARATORS = " \u00A0\t\n\r,;:.-–—"
