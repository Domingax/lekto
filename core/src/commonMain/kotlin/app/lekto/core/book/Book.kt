package app.lekto.core.book

import app.lekto.core.catalogue.CatalogueOrigin
import app.lekto.core.text.StructuredText
import kotlinx.serialization.Serializable

/**
 * An imported piece of reading content (CONTEXT.md, "Book"): the metadata the
 * library lists. The original file is the book's **vault attachment** and the
 * text Lekto renders is its **derived asset**, so neither is duplicated here
 * (ADR-0005, ADR-0016).
 *
 * [id] is both the book's identity and its vault record id; [fileName] keeps the
 * imported file's name for display and error messages. [author] is the **Author**
 * the original names, read at **Import** (issue #286); a TXT, a book that names
 * none, and a placeholder carry `null`. It is appended last and defaulted, so a
 * record written before it existed still decodes (ADR-0003).
 *
 * [catalogueSource], [catalogueSourceId], [cataloguePageUrl] and
 * [catalogueLicence] are where a downloaded book came from (ADR-0056). They are
 * four optional, individually defaulted fields rather than a nested object, so a
 * record written before the origin existed — or a partial one written by a
 * build that knew only some of the facts — still decodes and stays listed.
 * [catalogueOrigin] is the one accessor that assembles them, and it answers only
 * when both the source and the identity are present: those two are what the
 * **Catalogue** matches on, and the page and the licence are what it cites.
 * A book imported by hand carries none of the four.
 */
@Serializable
data class Book(
    val id: String,
    val title: String,
    val language: String? = null,
    val format: BookFormat,
    val fileName: String,
    val author: String? = null,
    val catalogueSource: String? = null,
    val catalogueSourceId: String? = null,
    val cataloguePageUrl: String? = null,
    val catalogueLicence: String? = null,
) {

    /**
     * Where this book was downloaded from, or `null` when it was imported by
     * hand or its record is too partial to name an **Entry**. Both the
     * **Catalogue source** and the identity within it must be present.
     */
    val catalogueOrigin: CatalogueOrigin?
        get() {
            val source = catalogueSource?.takeIf(String::isNotBlank) ?: return null
            val sourceId = catalogueSourceId?.takeIf(String::isNotBlank) ?: return null
            return CatalogueOrigin(
                source = source,
                sourceId = sourceId,
                pageUrl = cataloguePageUrl.orEmpty(),
                licence = catalogueLicence.orEmpty(),
            )
        }
}

/**
 * A book opened for reading: the [book] and the [text] the reader renders. The
 * reader consumes this and never learns where either came from.
 *
 * [position] is the saved reading position, or `null` when the book has never
 * been opened; the reader may restore it to open where the user left off.
 * [finished] is the reader's declaration, or `null` when they have not made one:
 * the reader shows its end-of-book state from the fact, and always opens at
 * [position], never on that state (ADR-0038).
 */
data class ReadingSession(
    val book: Book,
    val text: StructuredText,
    val position: ReadingPosition? = null,
    val finished: FinishedBook? = null,
)
