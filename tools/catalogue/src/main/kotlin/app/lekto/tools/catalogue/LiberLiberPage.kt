package app.lekto.tools.catalogue

import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import java.net.URI

/** What reading one Liber Liber work page produced (ticket #364). */
internal sealed interface BookPageRead {

    /** A page that names everything the entry needs beyond the index. */
    data class Read(val page: BookPage) : BookPageRead

    /** A page that must not become an entry, with the reason to report. */
    data class Skipped(val reason: String) : BookPageRead
}

/**
 * The facts a Liber Liber work page supplies: its canonical address, the
 * edition licence, the language, and the opaque endpoint whose interstitial
 * names the static EPUB. The page's notes and synopsis are deliberately never
 * read (ticket #364, ADR-0054).
 */
internal data class BookPage(val pageUrl: String, val licence: String, val language: String, val epubEndpoint: String)

/** The book page's licence and static-file endpoint, or the reason it is skipped. */
internal fun readLiberLiberPage(html: String, requestedPageUrl: String): BookPageRead {
    val document = Jsoup.parse(html, requestedPageUrl)
    val language = languageOf(document)
    val licence = licenceOf(licenceHref(document))
    val endpoint = epubEndpoint(document)
    return when {
        language == null -> BookPageRead.Skipped("no language")

        licence == null -> BookPageRead.Skipped("unknown licence")

        endpoint == null -> BookPageRead.Skipped("no epub endpoint")

        else -> BookPageRead.Read(
            BookPage(canonicalPageUrl(document, requestedPageUrl), licence, language, endpoint),
        )
    }
}

/**
 * The static EPUB the download interstitial names in `input#myUrl`, or null when
 * the page has none or names anything outside [LiberLiber.STATIC_HOST].
 */
internal fun readLiberLiberInterstitial(html: String): String? = Jsoup.parse(html)
    .selectFirst("input#myUrl")
    ?.attr("value")
    ?.trim()
    ?.takeIf(String::isStaticEpub)

/** The page's own canonical address, falling back to the index URL that was fetched. */
private fun canonicalPageUrl(document: Document, requestedPageUrl: String): String =
    document.selectFirst("link[rel=\"canonical\"]")
        ?.attr("href")
        ?.trim()
        ?.takeIf(String::isNotEmpty)
        ?: requestedPageUrl

/** The primary language subtag, lower-cased: `it-IT` becomes `it`. */
private fun languageOf(document: Document): String? = document
    .selectFirst("html[lang]")
    ?.attr("lang")
    ?.trim()
    ?.substringBefore('-')
    ?.lowercase()
    ?.ifBlank { null }

/** The SPDX id the page's `licenza:` link names; an unknown URL yields no entry. */
private fun licenceOf(rawHref: String?): String? {
    val url = rawHref
        ?.trim()
        ?.removeSuffix("/")
        ?.replaceFirst(Regex("^http://"), "https://")
        ?: return null
    return when (url) {
        LiberLiber.CC_BY_NC_SA_URL -> "CC-BY-NC-SA-4.0"
        else -> null
    }
}

/** The href of the `licenza:` metadata row's Creative Commons link. */
private fun licenceHref(document: Document): String? = metadataValue(document, "licenza:")
    ?.selectFirst("a[href^=\"https://creativecommons.org/licenses/\"]")
    ?.attr("href")

/**
 * The free EPUB endpoint the page links, never the static file it hides and
 * never the `opera_url_epub_amazon_a` shop link that shares the same prefix.
 */
private fun epubEndpoint(document: Document): String? = document
    .select("a[href^=\"${LiberLiber.DOWNLOAD_PREFIX}\"][href*=\"type=opera_url_epub\"]")
    .map { anchor -> anchor.attr("href").trim() }
    .firstOrNull(String::isFreeEpubEndpoint)

/** Whether the endpoint's `type` parameter is exactly the free EPUB one. */
private fun String.isFreeEpubEndpoint(): Boolean = substringAfter('?', "")
    .split('&')
    .any { parameter -> parameter == "type=opera_url_epub" }

/** The value row whose label is exactly [label]; labels repeat across two columns, so match the text. */
private fun metadataValue(document: Document, label: String): Element? = document
    .select("div.ll_metadati_etichetta")
    .firstOrNull { element -> element.text().collapsed() == label }
    ?.nextElementSibling()

/** Whether the value is an HTTPS EPUB on the source's static host. */
private fun String.isStaticEpub(): Boolean {
    if (!endsWith(LiberLiber.EPUB_SUFFIX, ignoreCase = true)) return false
    val uri = runCatching { URI(this) }.getOrNull()
    return uri != null &&
        uri.scheme?.equals("https", ignoreCase = true) == true &&
        uri.host == LiberLiber.STATIC_HOST
}
