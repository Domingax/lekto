package app.lekto.tools.catalogue

import java.io.IOException

/**
 * The Liber Liber source's constants and adapter (ticket #364).
 *
 * Discovery is one GET of the ePub index. The index's `page/N/` links all
 * return the same list with a canonical pointing at page 1, so the walk never
 * follows `rel="next"` or any pagination. Each work page names an opaque
 * `/opere/download/?op=…&type=opera_url_epub` endpoint whose interstitial holds
 * the static `.epub` address; the EPUB itself is never downloaded. The source's
 * notes and synopses are outside the licence that covers its editions, so no
 * entry carries a description.
 */
object LiberLiber {

    /** The source id the catalogue and the app's origin use for Liber Liber. */
    const val SOURCE: String = "liber_liber"

    /** The ePub category index; the only discovery page. */
    const val INDEX_URL: String = "https://liberliber.it/opere/libri/argomento/epub/"

    /** The opaque endpoint prefix every book page links for its free EPUB. */
    const val DOWNLOAD_PREFIX: String = "https://liberliber.it/opere/download/"

    /** The licence the source states for its editions, non-commercial qualifier included. */
    const val CC_BY_NC_SA_URL: String = "https://creativecommons.org/licenses/by-nc-sa/4.0"

    /** The host that serves the static EPUB; nothing else is accepted as a file address. */
    const val STATIC_HOST: String = "www.liberliber.eu"

    /** The only file format the source offers. */
    const val EPUB_SUFFIX: String = ".epub"
}

/**
 * Reads the Liber Liber ePub index, then each work page and its download
 * interstitial, one request at a time through [fetcher], and returns the
 * **Entries** it could build.
 *
 * A work page with no language, an unknown licence or no EPUB endpoint is
 * skipped and reported through [onSkip]; so is a work page or interstitial the
 * source answers with an error, and an interstitial without a static EPUB on
 * [LiberLiber.STATIC_HOST]. The index can carry a stale work URL, so one bad
 * page does not fail the walk. A 200 interstitial occasionally arrives empty, so
 * an empty one is read once more before the entry is skipped.
 */
class LiberLiberAdapter(private val fetcher: Fetcher, private val onSkip: (String) -> Unit = {}) {

    /** The **Entries** this source currently publishes, in index order. */
    fun entries(): List<CatalogueEntry> = indexedBooks(fetcher.get(LiberLiber.INDEX_URL))
        .mapNotNull(::entryFor)

    private fun entryFor(book: IndexedBook): CatalogueEntry? {
        val html = fetch(book.pageUrl) ?: return null
        return when (val read = readLiberLiberPage(html, book.pageUrl)) {
            is BookPageRead.Skipped -> skip(book.pageUrl, read.reason)
            is BookPageRead.Read -> entryFor(book, read.page)
        }
    }

    private fun entryFor(book: IndexedBook, page: BookPage): CatalogueEntry? {
        val fileUrl = staticEpub(page.epubEndpoint) ?: return skip(page.epubEndpoint, "no static epub")
        return CatalogueEntry(
            source = LiberLiber.SOURCE,
            sourceId = book.sourceId,
            title = book.title,
            author = book.author,
            language = page.language,
            description = null,
            fileUrl = fileUrl,
            pageUrl = page.pageUrl,
            fileName = fileUrl.substringBefore('?').substringAfterLast('/'),
            licence = page.licence,
        )
    }

    /** The static EPUB the interstitial names, retried once because an empty 200 is observed. */
    private fun staticEpub(endpoint: String): String? {
        val first = fetch(endpoint) ?: return null
        return readLiberLiberInterstitial(first)
            ?: fetch(endpoint)?.let(::readLiberLiberInterstitial)
    }

    /** The response body, or null after reporting the source's error and skipping the entry. */
    private fun fetch(url: String): String? = try {
        fetcher.get(url)
    } catch (error: IOException) {
        onSkip("$url: ${error.message ?: "unreadable"}")
        null
    }

    private fun skip(subject: String, reason: String): CatalogueEntry? {
        onSkip("$subject: $reason")
        return null
    }
}
