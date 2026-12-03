package app.lekto.catalogue

import app.lekto.core.catalogue.CatalogueEntry

/**
 * What the app can state about a **Catalogue source** from the **Entries** it
 * ships (CONTEXT.md, "Catalogue source"; docs/design.md §7.9): the id the asset
 * writes, the name the app shows for it, one licence its entries arrive under,
 * and the page that describes the source.
 *
 * There is one fact per distinct (source, licence, page) triple. ADR-0056 makes
 * the licence a property of the **Entry** rather than of the source, so a source
 * whose editions carry two licences yields two facts and neither is hidden
 * behind the other.
 */
data class CatalogueSourceFacts(
    /** The id the asset writes in an entry's `source` field. */
    val id: String,
    /** The name a book's page and the attribution screen show. */
    val name: String,
    /** The SPDX identifier shown verbatim for the entries that carry it. */
    val licence: String,
    /**
     * The page that states [licence]'s terms, for the ids this build knows; null
     * for an id it does not, which still appears by its identifier rather than
     * borrowing another licence's address.
     */
    val licenceUrl: String?,
    /** The source's own page, the origin of the pages its entries name. */
    val pageUrl: String,
)

/**
 * The facts [entries] support, in the order the attribution screen lists them:
 * by display name, then by licence. It is derived from the shipped asset, so a
 * source the pipeline adds appears without an app edit, and an entry with a
 * different licence adds its own fact rather than being reported as the first
 * one's.
 */
fun catalogueSources(entries: List<CatalogueEntry>): List<CatalogueSourceFacts> = entries
    .map { entry ->
        CatalogueSourceFacts(
            id = entry.source,
            name = catalogueSourceName(entry.source),
            licence = entry.licence,
            licenceUrl = catalogueLicenceUrl(entry.licence),
            pageUrl = entry.pageUrl.sourcePage(),
        )
    }
    .distinct()
    .sortedWith(compareBy<CatalogueSourceFacts>(CatalogueSourceFacts::name).thenBy { facts -> facts.licence })

/**
 * The display name a reader sees for [source] (docs/design.md §7.9). The map
 * names the sources this build knows; an id it does not is humanised — its
 * underscores become spaces and its first letter is capitalised — rather than
 * shown as a raw machine id or invented as a brand.
 */
fun catalogueSourceName(source: String): String = CATALOGUE_SOURCE_NAMES[source] ?: source.humanised()

/** The names this build gives the sources it ships today; a new source needs no entry here. */
private val CATALOGUE_SOURCE_NAMES: Map<String, String> = mapOf(
    "standard_ebooks" to "Standard Ebooks",
    "liber_liber" to "Liber Liber",
)

/**
 * The page that carries [licence]'s own terms, for the SPDX ids this build knows.
 * An id it does not know returns null rather than a guessed address; the licence
 * still appears by its identifier.
 */
fun catalogueLicenceUrl(licence: String): String? = CATALOGUE_LICENCE_URLS[licence]

/** The deeds the shipped editions' licences point at. */
private val CATALOGUE_LICENCE_URLS: Map<String, String> = mapOf(
    "CC0-1.0" to "https://creativecommons.org/publicdomain/zero/1.0/",
    "CC-BY-NC-SA-4.0" to "https://creativecommons.org/licenses/by-nc-sa/4.0/",
)

/** `a_new_source` reads as "A new source", which is honest about where an unknown id came from. */
private fun String.humanised(): String = replace('_', ' ').replaceFirstChar { character -> character.uppercase() }

/** The source's own page: the scheme and host an entry's page is published under. */
private fun String.sourcePage(): String {
    val schemeEnd = indexOf(SCHEME_SEPARATOR)
    if (schemeEnd <= 0) return this
    val authorityStart = schemeEnd + SCHEME_SEPARATOR.length
    return substring(0, authorityStart) + substring(authorityStart).substringBefore('/')
}

/** Where a URL's scheme ends and its host begins. */
private const val SCHEME_SEPARATOR: String = "://"
