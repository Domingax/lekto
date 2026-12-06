package app.lekto.testkit

import app.lekto.core.book.Book
import app.lekto.core.book.BookOwner
import app.lekto.core.book.BookProgress
import app.lekto.core.book.LibraryListing
import app.lekto.core.book.LibraryRow
import app.lekto.core.book.ReadingState

/**
 * A **Library** listing built from books and the maps a test used to carry
 * beside them (issue #408).
 *
 * The production listing returns rows that already hold their owner and their
 * derived facts, so a UI test that only needs "these books with these states"
 * would otherwise repeat the row construction. This fixture folds the old
 * shape into rows once, keeping the test's intent readable; a test that pins a
 * row's own facts builds the [LibraryRow] directly.
 */
@Suppress("LongParameterList") // The one fixture folds the old five-argument listing shape.
fun listingOf(
    lastRead: List<Book> = emptyList(),
    others: List<Book> = emptyList(),
    progressByBook: Map<String, BookProgress> = emptyMap(),
    readingStateByBook: Map<String, ReadingState> = emptyMap(),
    chapterTitleByBook: Map<String, String> = emptyMap(),
): LibraryListing {
    fun row(book: Book): LibraryRow = LibraryRow(
        book = book,
        owner = BookOwner.Vault,
        progress = progressByBook[book.id] ?: BookProgress.NotStarted,
        state = readingStateByBook[book.id]
            ?: if (book.id in progressByBook) ReadingState.IN_PROGRESS else ReadingState.UNREAD,
        chapterTitle = chapterTitleByBook[book.id],
    )
    return LibraryListing(lastRead = lastRead.map(::row), others = others.map(::row))
}
