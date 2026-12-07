package app.lekto.core.catalogue

import app.lekto.core.book.Book
import app.lekto.core.text.foldForSearch

/**
 * The **Catalogue** asset prepared once (issue #418): its offered languages in
 * name order, every entry in title order, and each entry's title and **Author**
 * folded for search.
 *
 * A query and a chip selection then only filter this list. Without the
 * preparation, every keystroke folded 2 041 titles and authors and sorted the
 * survivors again — ~6 ms on a desktop and a large share of the frame on a phone.
 *
 * The index is immutable, so a controller keeps one for the asset's life and
 * asks it for each view state.
 */
class CatalogueIndex private constructor(
    /** The languages the asset offers, each once, in the **Languages** surface's name order. */
    val offeredLanguages: List<String>,
    /** Every entry in title order, with its folded search keys. */
    private val entries: List<IndexedEntry>,
) {

    /**
     * The rows [books], [query] and [selectedLanguages] leave, in title order.
     *
     * The rule is [CatalogueListing.of]'s: a query matches the title or the
     * **Author** as a case- and accent-insensitive substring, a blank one matches
     * everything, a selected language keeps only entries in it, an empty or
     * unoffered selection narrows nothing, and the vault's **Catalogue origins**
     * mark rows owned whether or not they show.
     */
    fun listing(
        books: List<Book> = emptyList(),
        query: String = "",
        selectedLanguages: Set<String> = emptySet(),
    ): CatalogueListing {
        val selected = selectedLanguages.filterTo(mutableSetOf()) { language -> language in offeredLanguages }
        val shown = selected.ifEmpty { offeredLanguages.toSet() }
        val owned = books.ownedIdentities()
        val needle = foldForSearch(query)
        val rows = entries
            .asSequence()
            .filter { indexed -> indexed.entry.language in shown && indexed.matches(needle) }
            .map { indexed -> CatalogueRow(indexed.entry, indexed.entry.identity in owned) }
            .toList()
        return CatalogueListing(offeredLanguages, rows, owned)
    }

    companion object {

        /** Prepares [entries] once: offered languages, folded keys and title order. */
        fun of(entries: List<CatalogueEntry>): CatalogueIndex = CatalogueIndex(
            offeredLanguages = entries.offeredLanguages(),
            entries = entries
                .map { entry ->
                    IndexedEntry(
                        entry = entry,
                        foldedTitle = foldForSearch(entry.title),
                        foldedAuthor = foldForSearch(entry.author.orEmpty()),
                    )
                }
                .sortedBy { indexed -> indexed.entry.title.lowercase() },
        )
    }
}

/** One entry with the folded keys a query matches, computed when the index is built. */
private class IndexedEntry(val entry: CatalogueEntry, val foldedTitle: String, val foldedAuthor: String) {

    /** Whether this entry's title or **Author** contains [needle]; a blank needle matches everything. */
    fun matches(needle: String): Boolean = needle.isEmpty() ||
        foldedTitle.contains(needle) ||
        foldedAuthor.contains(needle)
}
