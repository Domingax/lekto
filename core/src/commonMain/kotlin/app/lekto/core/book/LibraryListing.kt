package app.lekto.core.book

import app.lekto.core.text.foldForSearch
import kotlin.time.Instant

/**
 * The **Library**'s rows, split the way the screen shows them (CONTEXT.md,
 * "Library"; issue #188): the few **Last read** first, then every other row by
 * title.
 *
 * An empty listing is an empty shelf. The split is derived from the records
 * every time rather than stored, so a sync that moves a position reorders the
 * list without a second rule. Each row carries its owner, so a surface keeping
 * the reader's own books filters [BookOwner.Vault] rather than trusting the
 * split (issue #408).
 */
data class LibraryListing(
    /**
     * The rows whose **Last read** is known, most recent first; never more than
     * [LAST_READ_LIMIT] vault books, plus the sample.
     */
    val lastRead: List<LibraryRow> = emptyList(),
    /** Every other row, in title order. */
    val others: List<LibraryRow> = emptyList(),
) {

    /** Every row the listing holds, in the order the screen shows them. */
    val rows: List<LibraryRow> get() = lastRead + others

    /** The row whose book has [id], or `null` when the listing holds none. */
    fun rowOf(id: String): LibraryRow? = rows.firstOrNull { row -> row.book.id == id }

    /**
     * The rows whose title matches [query] (issue #173), in the order the screen
     * shows them.
     *
     * A query that is blank once trimmed returns every listed row, the leading
     * group first: the Library's own order. A non-blank query matches a case-
     * and accent-insensitive **substring** of the title — `emile` finds `Émile` —
     * and **flattens** the two groups, because the `Continue reading` split is
     * for browsing, not for finding. The title is the only field matched: the
     * file name and the language are not on the row, so a book found by one
     * would surprise the reader.
     */
    fun matching(query: String): List<LibraryRow> {
        val needle = foldForSearch(query)
        if (needle.isEmpty()) return rows
        return rows
            .filter { row -> foldForSearch(row.book.title).contains(needle) }
            .inTitleOrder()
    }

    companion object {

        /** How many of the most recently read books lead the Library (CONTEXT.md, "Library"). */
        const val LAST_READ_LIMIT: Int = 3

        /**
         * Splits [rows] into the recently read and the rest.
         *
         * A row is recently read when [lastReadByBook] carries its book's id and
         * its [ReadingState] is not **Finished**: the leading group is for books
         * the reader can continue, so a finished book falls into the
         * title-ordered rest even if it was the last book read (ADR-0038). Both
         * groups are ordered by title, ignoring case, so the result does not
         * depend on the order [rows] arrives in; the last-read group is then
         * ordered by [lastReadByBook], most recent first. Equal last-read
         * instants keep the title order, including the tie at [LAST_READ_LIMIT].
         */
        fun of(rows: List<LibraryRow>, lastReadByBook: Map<String, Instant>): LibraryListing {
            val byTitle = rows.inTitleOrder()
            val lastRead = byTitle
                .filter { row ->
                    lastReadByBook.containsKey(row.book.id) && row.state != ReadingState.FINISHED
                }
                .sortedWith(
                    compareByDescending<LibraryRow> { row -> lastReadByBook.getValue(row.book.id) }
                        .thenBy { row -> row.book.title.lowercase() },
                )
                .take(LAST_READ_LIMIT)
            val lastReadIds = lastRead.mapTo(mutableSetOf()) { row -> row.book.id }
            return LibraryListing(
                lastRead = lastRead,
                others = byTitle.filterNot { row -> row.book.id in lastReadIds },
            )
        }
    }
}

/** The rows in title order, ignoring case: the Library's order for everything but the last read. */
internal fun List<LibraryRow>.inTitleOrder(): List<LibraryRow> = sortedBy { row -> row.book.title.lowercase() }
