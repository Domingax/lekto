package app.lekto.tools.catalogue

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * One **Entry** in the shipped **Catalogue** asset (ticket #357): the wire shape
 * `core`'s `readCatalogue` decodes. [author], [description] and [coverUrl] are
 * optional and absent keys rather than nulls; every other field is required. The
 * field order is fixed because the producer serialises the data class in
 * declaration order.
 */
@Serializable
data class CatalogueEntry(
    val source: String,
    val sourceId: String,
    val title: String,
    val author: String? = null,
    val language: String,
    val description: String? = null,
    val fileUrl: String,
    val pageUrl: String,
    val fileName: String,
    val licence: String,
    val coverUrl: String? = null,
)

/** The asset's document shape: the format handshake plus the **Entries**. */
@Serializable
data class CatalogueDocument(val formatVersion: Int, val entries: List<CatalogueEntry>)

/**
 * The bytes of the committed asset (ticket #360).
 *
 * Entries are deduplicated by `(source, sourceId)` and sorted by the same pair
 * with ordinal string comparison, so a second run over an unchanged source
 * produces identical bytes. The output is pretty-printed for review and ends in
 * one newline. No timestamp, count or locale-dependent value is written.
 */
internal fun encodeCatalogue(entries: List<CatalogueEntry>): String =
    catalogueJson.encodeToString(CatalogueDocument(CatalogueFormat.VERSION, canonicalEntries(entries))) + "\n"

/** The asset's stable order: one entry per source identity, sorted for a readable diff. */
internal fun canonicalEntries(entries: List<CatalogueEntry>): List<CatalogueEntry> = entries
    .distinctBy { entry -> entry.source to entry.sourceId }
    .sortedWith(compareBy(CatalogueEntry::source, CatalogueEntry::sourceId))

@OptIn(ExperimentalSerializationApi::class)
private val catalogueJson = Json {
    prettyPrint = true
    prettyPrintIndent = "  "
    encodeDefaults = false
}
