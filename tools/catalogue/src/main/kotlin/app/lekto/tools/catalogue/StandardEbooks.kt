package app.lekto.tools.catalogue

/**
 * The Standard Ebooks source's constants and adapter (ticket #360). Only the
 * sitemap, the published `/ebooks/...` pages it names, and those pages' own
 * compatible `schema:contentUrl` are read; the source's `/honeypot` is never
 * requested and no arbitrary link is followed.
 */
object StandardEbooks {

    /** The source id the catalogue and the app's origin use for Standard Ebooks. */
    const val SOURCE: String = "standard_ebooks"

    /** The public sitemap. `/sitemap.xml` is a 404 and the OPDS feed is not public. */
    const val SITEMAP_URL: String = "https://standardebooks.org/sitemap"

    /** The contact User-Agent the source accepts. */
    const val USER_AGENT: String = "Lekto/0.1 (+https://github.com/Domingax/lekto; domingax@etik.com)"

    /** The edition licence Standard Ebooks publishes. */
    const val CC0_URL: String = "https://creativecommons.org/publicdomain/zero/1.0"

    /** The compatible EPUB's suffix. */
    const val EPUB_SUFFIX: String = ".epub"
}

/**
 * Reads Standard Ebooks' sitemap and every published page it names, one page at
 * a time through [fetcher], and returns the **Entries** it could build.
 *
 * A page with `article.ebook-placeholder`, no language, an unknown licence or no
 * compatible EPUB is skipped and reported through [onSkip]; it never becomes an
 * entry and never fails the walk.
 */
class StandardEbooksAdapter(private val fetcher: Fetcher, private val onSkip: (String) -> Unit = {}) {

    /** The **Entries** this source currently publishes, in walk order. */
    fun entries(): List<CatalogueEntry> = publishedPages(fetcher.get(StandardEbooks.SITEMAP_URL))
        .mapNotNull(::entryFor)

    private fun entryFor(pageUrl: String): CatalogueEntry? =
        when (val result = parseStandardEbooksPage(fetcher.get(pageUrl), pageUrl)) {
            is PageResult.Parsed -> result.entry

            is PageResult.Skipped -> {
                onSkip("$pageUrl: ${result.reason}")
                null
            }
        }
}
