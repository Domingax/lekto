package app.lekto.tools.catalogue

import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import java.net.URI

/** What reading one Standard Ebooks page produced. */
internal sealed interface PageResult {

    /** A page that yields one complete **Entry**. */
    data class Parsed(val entry: CatalogueEntry) : PageResult

    /** A page that must not become an entry, with the reason to report. */
    data class Skipped(val reason: String) : PageResult
}

/**
 * Reads one Standard Ebooks XHTML page (ticket #360) through the selectors the
 * sitemap spike pinned, or refuses it without throwing.
 *
 * The synopsis is the `div[property="schema:description"]`, not the bare
 * `schema:description` (five encoding descriptions share the property). The
 * compatible EPUB is the `application/epub+zip` encoding item that also carries
 * `schema:description` `epub`; the advanced and Kobo EPUBs are rejected again by
 * name because all three end in `.epub`.
 */
@Suppress("ReturnCount") // Each guard is one documented skip reason; a flat `when` would obscure them.
internal fun parseStandardEbooksPage(html: String, requestedPageUrl: String): PageResult {
    val document = Jsoup.parse(html, requestedPageUrl)
    if (document.selectFirst("article.ebook-placeholder") != null) {
        return PageResult.Skipped("placeholder")
    }
    val title = document.selectFirst("h1[property=\"schema:name\"]")?.text().collapsed()
    if (title.isEmpty()) return PageResult.Skipped("no title")
    val pageUrl = canonicalPageUrl(document, requestedPageUrl)
    val sourceId = sourceIdOf(pageUrl) ?: return PageResult.Skipped("no ebook path")
    val language = languageOf(document) ?: return PageResult.Skipped("no language")
    val licence = licenceOf(document.selectFirst("meta[property=\"schema:license\"]")?.attr("content"))
        ?: return PageResult.Skipped("unknown licence")
    val href = compatibleEpubHref(document) ?: return PageResult.Skipped("no compatible epub")
    val fileUrl = downloadUrl(pageUrl, href)
    val fileName = fileUrl.substringBefore('?').substringAfterLast('/')
    return PageResult.Parsed(
        CatalogueEntry(
            source = StandardEbooks.SOURCE,
            sourceId = sourceId,
            title = title,
            author = authorOf(document),
            language = language,
            description = descriptionOf(document),
            fileUrl = fileUrl,
            pageUrl = pageUrl,
            fileName = fileName,
            licence = licence,
            coverUrl = coverUrlOf(document, pageUrl),
        ),
    )
}

/**
 * The page's small portrait cover, the one its own downloads block prints: the
 * hashed `/images/covers/...` address from `figure.realistic-ebook`, preferring
 * the `@2x.jpg` variant over the 1x. It deliberately avoids `schema:image`, the
 * full-size `downloads/cover.jpg` that is too heavy for a row, and the
 * recommendations' covers further down the page.
 */
private fun coverUrlOf(document: Document, pageUrl: String): String? {
    val picture = document.selectFirst("section#read-free figure.realistic-ebook picture") ?: return null
    val source = picture.select("source[type=\"image/jpeg\"]")
        .firstOrNull { source -> source.attr("srcset").contains(COVER_2X) }
    val raw = source?.let { element -> jpegUrl(element.attr("srcset"), COVER_2X) }
        ?: picture.selectFirst("img[src]")?.attr("src")?.takeIf { src -> src.isNotBlank() }
    return raw?.let { value -> runCatching { URI(pageUrl).resolve(value.trim()).toString() }.getOrNull() }
}

/** The URL a `srcset` pairs with [marker], e.g. the `2x` variant of the portrait cover. */
private fun jpegUrl(srcset: String, marker: String): String? = srcset
    .split(',')
    .map(String::trim)
    .firstOrNull { candidate -> candidate.startsWith(marker) || candidate.contains(marker) }
    ?.substringBefore(' ')
    ?.takeIf { url -> url.isNotBlank() }

/** The page's own canonical address, falling back to the sitemap URL that was fetched. */
private fun canonicalPageUrl(document: Document, requestedPageUrl: String): String =
    document.selectFirst("link[rel=\"canonical\"]")
        ?.attr("href")
        ?.trim()
        ?.takeIf(String::isNotEmpty)
        ?: requestedPageUrl

/** The path below `/ebooks/`, which is the entry's stable identity. */
private fun sourceIdOf(pageUrl: String): String? {
    val prefix = "/ebooks/"
    return runCatching { URI(pageUrl).path }.getOrNull()
        ?.takeIf { path -> path.startsWith(prefix) }
        ?.removePrefix(prefix)
        ?.trim('/')
        ?.ifBlank { null }
}

/** The primary language subtag, lower-cased: `en-GB`, `en-US` and `en-CA` all become `en`. */
private fun languageOf(document: Document): String? = document
    .selectFirst("meta[property=\"schema:inLanguage\"]")
    ?.attr("content")
    ?.trim()
    ?.substringBefore('-')
    ?.lowercase()
    ?.ifBlank { null }

/** Author names in page order, joined with ", "; absent when the page names none. */
private fun authorOf(document: Document): String? = document
    .select("a[property=\"schema:author\"]")
    .map { author -> author.selectFirst("span[property=\"schema:name\"]")?.text() ?: author.text() }
    .map { name -> name.collapsed() }
    .filter(String::isNotEmpty)
    .joinToString(", ")
    .ifBlank { null }

/** The synopsis as plain text, or the shorter abstract when no synopsis is present. */
private fun descriptionOf(document: Document): String? {
    val synopsis = document.selectFirst("div[property=\"schema:description\"]")
        ?.let(::plainTextBlocks)
    return synopsis ?: document
        .selectFirst("meta[property=\"schema:abstract\"]")
        ?.attr("content")
        ?.collapsed()
        ?.ifBlank { null }
}

/** Each block child's text on its own paragraph, with tags dropped and entities decoded. */
private fun plainTextBlocks(element: Element): String? {
    val blocks = element.children()
        .filter { child -> child.tagName().lowercase() in BLOCK_TAGS }
        .map { child -> child.text().collapsed() }
        .filter(String::isNotEmpty)
    val text = if (blocks.isEmpty()) element.text().collapsed() else blocks.joinToString("\n\n")
    return text.ifBlank { null }
}

/** The compatible EPUB href: the `epub` description inside an `application/epub+zip` item. */
private fun compatibleEpubHref(document: Document): String? {
    val compatible = document.select("section#download li[property=\"schema:encoding\"]")
        .firstOrNull { item -> item.selectFirst("meta[property=\"schema:description\"][content=\"epub\"]") != null }
        ?: return null
    return compatible
        .selectFirst("a[property=\"schema:contentUrl\"]")
        ?.attr("href")
        ?.trim()
        ?.ifBlank { null }
        ?.takeIf { href -> href.endsWith(StandardEbooks.EPUB_SUFFIX) }
        ?.takeIf { href -> !href.endsWith(".kepub.epub") }
        ?.takeIf { href -> !href.endsWith("_advanced.epub") }
}

/** The absolute compatible href with the resolved download query, never the bare interstitial. */
private fun downloadUrl(pageUrl: String, href: String): String {
    val absolute = runCatching { URI(pageUrl).resolve(href).toString() }.getOrDefault(href)
    val separator = if ('?' in absolute) '&' else '?'
    return "$absolute${separator}source=download"
}

/** Maps the edition licence URL to its SPDX id; an unknown URL yields no entry. */
private fun licenceOf(raw: String?): String? {
    if (raw == null) return null
    val url = raw.trim()
        .removeSuffix("/")
        .replaceFirst(Regex("^http://"), "https://")
    return when (url) {
        StandardEbooks.CC0_URL -> "CC0-1.0"
        else -> null
    }
}

/** The 2x JPEG variant of a Standard Ebooks page's own portrait cover. */
private const val COVER_2X = "cover@2x.jpg"

private val BLOCK_TAGS = setOf(
    "p",
    "div",
    "blockquote",
    "ul",
    "ol",
    "li",
    "h1",
    "h2",
    "h3",
    "h4",
    "h5",
    "h6",
    "pre",
)
