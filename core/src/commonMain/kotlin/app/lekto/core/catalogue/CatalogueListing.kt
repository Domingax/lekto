package app.lekto.core.catalogue

import app.lekto.core.book.Book
import app.lekto.core.language.readingLanguageName
import app.lekto.core.text.foldForSearch

/**
 * One row the **Catalogue** shows (issue #359): the [entry] and whether the
 * **Library** already holds it ([owned]). The download state is the app's view
 * state and deliberately absent here.
 */
data class CatalogueRow(val entry: CatalogueEntry, val owned: Boolean)

/**
 * What a query and a set of language chips leave of the **Catalogue**: the rows
 * the screen shows and the languages it may offer as chips.
 *
 * [offeredLanguages] is every **Reading language** an entry names, in the order
 * the **Languages** surface names languages, so a language with no entry is
 * never a chip. It is computed from the whole asset, never from [rows]: a chip
 * selection cannot remove a chip.
 *
 * [owned] is every identity the vault's books carry as a **Catalogue origin**,
 * so [owns] answers for an entry the query or a chip has hidden as well as for a
 * row that is showing. It is the one ownership rule: [of] fills each row from
 * it, and a caller that needs one entry's state asks [owns] rather than
 * re-deriving the match.
 *
 * [of] applies a [query] and a [selectedLanguages] chip selection together.
 * [query] matches the title or the **Author**, as a case- and accent-insensitive
 * substring; a blank query matches every entry. A selected language keeps only
 * entries in it. An empty selection, or one naming no offered language, narrows
 * nothing — every entry is considered — so a selection can never empty the list
 * on its own. The app keeps the last chip selected so the reader never sees the
 * selection fall back to "all"; this rule is total on its own.
 *
 * Rows are ordered by title, as the Library's `Other books` are.
 */
data class CatalogueListing(
    val offeredLanguages: List<String>,
    val rows: List<CatalogueRow>,
    val owned: Set<CatalogueIdentity> = emptySet(),
) {
    /** Whether the vault holds [entry]'s downloaded copy, whether or not it has a row here. */
    fun owns(entry: CatalogueEntry): Boolean = entry.identity in owned

    companion object {

        /** The listing [entries] produce for [query] and [selectedLanguages], from the vault's [books]. */
        fun of(
            entries: List<CatalogueEntry>,
            books: List<Book> = emptyList(),
            query: String = "",
            selectedLanguages: Set<String> = emptySet(),
        ): CatalogueListing {
            val offeredLanguages = entries.offeredLanguages()
            val selected = selectedLanguages.filterTo(mutableSetOf()) { language -> language in offeredLanguages }
            val shownLanguages = selected.ifEmpty { offeredLanguages.toSet() }
            val owned = books.ownedIdentities()
            val needle = foldForSearch(query)
            val rows = entries
                .filter { entry -> entry.language in shownLanguages && entry.matches(needle) }
                .sortedBy { entry -> entry.title.lowercase() }
                .map { entry -> CatalogueRow(entry, entry.identity in owned) }
            return CatalogueListing(offeredLanguages, rows, owned)
        }
    }
}

/** The languages [entries] offer, each once, in English-name order. */
private fun List<CatalogueEntry>.offeredLanguages(): List<String> = map(CatalogueEntry::language)
    .distinct()
    .sortedWith(compareBy<String>(::readingLanguageName).thenBy { language -> language })

/** Whether this entry's title or author contains the folded [needle]; a blank needle matches everything. */
private fun CatalogueEntry.matches(needle: String): Boolean = needle.isEmpty() ||
    foldForSearch(title).contains(needle) ||
    foldForSearch(author.orEmpty()).contains(needle)

/**
 * The identities the vault's [books] carry as **Catalogue origins** (ADR-0056):
 * a hand-imported book names none, so it does not mark an entry owned.
 */
fun List<Book>.ownedIdentities(): Set<CatalogueIdentity> =
    mapNotNull(Book::catalogueOrigin).mapTo(mutableSetOf()) { origin -> origin.identity }
