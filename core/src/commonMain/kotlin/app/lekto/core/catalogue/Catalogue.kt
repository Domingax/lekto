package app.lekto.core.catalogue

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/**
 * One book the **Catalogue** offers (CONTEXT.md, "Entry"; issue #359): its
 * title, **Author**, **Reading language**, **Catalogue source**, source-supplied
 * synopsis, download and credit addresses, and the licence it arrives under.
 *
 * The wire shape is exactly the asset's: [source] is the source id
 * (`standard_ebooks`, `liber_liber`) and is data rather than an enum, so an
 * unknown source in a newer asset does not make the entry unreadable; the app
 * maps a known id to its display name. [author] and [description] are optional
 * because a source need not supply them; the reader folds a blank optional field
 * to absent, so a surface hides it rather than printing nothing. [fileName]
 * exists because **Import** derives the format from the name's extension, and a
 * source that offers no EPUB is not a source (ADR-0054). [licence] is the SPDX
 * identifier shown verbatim, stored per entry so the non-commercial editions
 * stay enumerable (ADR-0055).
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
)

/**
 * Where a downloaded **Book** came from (CONTEXT.md, "Catalogue origin";
 * ADR-0055): its **Catalogue source**, its identity in that source, the page
 * that describes it, and the licence of the edition taken.
 *
 * [source] and [sourceId] together are the identity the **Catalogue** matches
 * against its **Entries**, so a book the **Library** already holds is marked
 * owned without asking the network. A book imported by hand carries no origin,
 * which is the only difference between it and a downloaded one.
 */
@Serializable
data class CatalogueOrigin(val source: String, val sourceId: String, val pageUrl: String, val licence: String)

/**
 * The **Catalogue origin** an [entry] is stored under when it becomes a
 * **Book** (ADR-0055): the source and identity the **Catalogue** matches on, the
 * page that describes the edition, and the licence it arrived under.
 */
fun CatalogueEntry.origin(): CatalogueOrigin = CatalogueOrigin(
    source = source,
    sourceId = sourceId,
    pageUrl = pageUrl,
    licence = licence,
)

/**
 * The **Catalogue** asset's format handshake (issue #359).
 *
 * The producer (`tools/catalogue`) duplicates [VERSION] because it depends on no
 * Lekto module (ADR-0013); an architecture test owned by ticket #360 keeps the
 * two in step. A version this reader does not know is refused, never guessed
 * past.
 */
object CatalogueFormatVersion {

    /** The catalogue format this build reads. */
    const val VERSION: Int = 1
}

/** What reading a **Catalogue** asset's bytes produced. */
sealed interface CatalogueRead {

    /** An asset this build understands, as the **Entries** it offers. */
    data class Read(val entries: List<CatalogueEntry>) : CatalogueRead

    /** An asset written in a format this build does not read; its version is [found]. */
    data class Refused(val found: Int) : CatalogueRead

    /** Bytes that are not a catalogue, or an entry that cannot become a book. */
    data object Malformed : CatalogueRead
}

/**
 * Reads the **Catalogue** asset from the bytes the app ships (issue #359): a
 * pure function from bytes to its **Entries**. The handshake is strict — a
 * document whose `formatVersion` is not [CatalogueFormatVersion.VERSION] is
 * [CatalogueRead.Refused], never misread.
 *
 * An entry is refused as [CatalogueRead.Malformed] when a required field is
 * blank, its [CatalogueEntry.fileName] does not name an EPUB, or either address
 * is not a non-blank absolute http(s) URL. Nothing is fetched: an address is
 * judged by its form here and followed only on a download. An unknown source id
 * is tolerated, because a source is data the app maps to a name; unknown JSON
 * keys are tolerated at the same format version, so an additive field does not
 * break an older app. The version bump is what signals a breaking change.
 */
fun readCatalogue(bytes: ByteArray): CatalogueRead {
    val document = try {
        catalogueJson.decodeFromString<CatalogueDocument>(bytes.decodeToString())
    } catch (ignored: SerializationException) {
        return CatalogueRead.Malformed
    }
    val entries = document.entries.map(CatalogueEntry::withoutBlankOptionalFields)
    return when {
        document.formatVersion != CatalogueFormatVersion.VERSION -> CatalogueRead.Refused(document.formatVersion)
        entries.all(CatalogueEntry::isValid) -> CatalogueRead.Read(entries)
        else -> CatalogueRead.Malformed
    }
}

/** The wire shape of the catalogue, owned by the producer (`tools/catalogue`). */
@Serializable
private data class CatalogueDocument(val formatVersion: Int, val entries: List<CatalogueEntry>)

/** An optional field a producer wrote as blank is absent, not an empty line on a plate. */
private fun CatalogueEntry.withoutBlankOptionalFields(): CatalogueEntry = copy(
    author = author?.takeIf(String::isNotBlank),
    description = description?.takeIf(String::isNotBlank),
)

/** Whether this entry can become a book: every required fact is present and an address is usable. */
private fun CatalogueEntry.isValid(): Boolean = source.isNotBlank() &&
    sourceId.isNotBlank() &&
    title.isNotBlank() &&
    language.isNotBlank() &&
    licence.isNotBlank() &&
    fileName.namesAnEpub() &&
    fileUrl.isAbsoluteHttpUrl() &&
    pageUrl.isAbsoluteHttpUrl()

/** Whether this is a file name **Import** reads as an EPUB, matched as [app.lekto.core.book.BookFormat] does. */
private fun String.namesAnEpub(): Boolean = isNotBlank() && endsWith(".epub", ignoreCase = true)

/** Whether this is a non-blank absolute http(s) address. */
private fun String.isAbsoluteHttpUrl(): Boolean {
    val schemeEnd = indexOf("://")
    val scheme = if (schemeEnd > 0) substring(0, schemeEnd) else ""
    val authority = if (schemeEnd > 0) {
        substring(schemeEnd + 3).substringBefore('/').substringBefore('?').substringBefore('#')
    } else {
        ""
    }
    return schemeEnd > 0 &&
        none(Char::isWhitespace) &&
        (scheme.equals("http", ignoreCase = true) || scheme.equals("https", ignoreCase = true)) &&
        authority.isNotBlank()
}

private val catalogueJson: Json = Json { ignoreUnknownKeys = true }
