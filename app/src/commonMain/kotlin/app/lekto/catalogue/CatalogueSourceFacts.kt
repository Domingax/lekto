package app.lekto.catalogue

/**
 * The facts a **Catalogue source** is named by in the app (CONTEXT.md,
 * "Catalogue source"; docs/design.md §7.9): its display name, the licence every
 * entry it supplies arrives under, and the page that describes the source. The
 * asset carries the source's id, never a display name or licence claim, so this is
 * the one place the app maps an id to the words a reader sees.
 */
data class CatalogueSourceFacts(
    /** The id the asset writes in an entry's `source` field. */
    val id: String,
    /** The name the **Catalogue** and the attribution screen show. */
    val name: String,
    /** The SPDX identifier shown verbatim for this source's entries. */
    val licence: String,
    /** The source's own page, for the attribution screen. */
    val pageUrl: String,
)

/** The facts a source id names, or `null` for an id this build does not know. */
fun catalogueSource(source: String): CatalogueSourceFacts? =
    CATALOGUE_SOURCES.firstOrNull { facts -> facts.id == source }

/**
 * The display name a reader sees for [source] (docs/design.md §7.9). An unknown
 * id is shown verbatim rather than invented: the asset is data, and the source
 * itself is the honest name when this build has no mapping yet.
 */
fun catalogueSourceName(source: String): String = catalogueSource(source)?.name ?: source

/**
 * The sources this build names, in the order the attribution screen lists them.
 * Standard Ebooks is the English source the asset ships today; Liber Liber is the
 * Italian source the next catalogue pipeline adds.
 */
val CATALOGUE_SOURCES: List<CatalogueSourceFacts> = listOf(
    CatalogueSourceFacts(
        id = "standard_ebooks",
        name = "Standard Ebooks",
        licence = "CC0-1.0",
        pageUrl = "https://standardebooks.org/",
    ),
    CatalogueSourceFacts(
        id = "liber_liber",
        name = "Liber Liber",
        licence = "CC-BY-NC-SA-4.0",
        pageUrl = "https://www.liberliber.it/",
    ),
)
