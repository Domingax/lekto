package app.lekto.library

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import app.lekto.core.book.Book
import app.lekto.text.AppMessage
import app.lekto.text.AppTexts
import app.lekto.text.LocalAppTexts
import app.lekto.text.TextKey
import app.lekto.theme.LektoSpacing

/** The lazy item key of the **Resume card**, which leads the shelf (issue #288). */
private fun resumeBlockKey(bookId: String): String = "resume-block-$bookId"

/** The lazy item key of the `In progress` heading over the books that did not lead. */
private const val IN_PROGRESS_KEY: String = "in-progress"

/** The lazy item key of the "Other books" heading, which is not a book either. */
private const val OTHER_BOOKS_KEY: String = "other-books"

/** The test tag on the `In progress` heading, which shares its words with a filter chip. */
internal const val LIBRARY_IN_PROGRESS_HEADING_TAG: String = "library-heading-in-progress"

/** The test tag on the `Other books` heading. */
internal const val LIBRARY_OTHER_BOOKS_HEADING_TAG: String = "library-heading-other-books"

/**
 * What every card on the shelf shares: the state that says its facts, the two
 * actions it raises and its place in the entrance. One value, so the shelf's item
 * builders stay three parameters rather than a list.
 */
internal class ShelfContext(val state: LibraryUiState, val actions: BookCardActions, val entrance: ShelfEntranceState)

/** A full-width item: a block that belongs to the shelf rather than to one card. */
internal fun LazyGridScope.fullWidthItem(key: String, content: @Composable () -> Unit) {
    item(key = key, span = { GridItemSpan(maxLineSpan) }) { content() }
}

/**
 * The level line under the sample (issue #277): it says where the Reader level is
 * set, and goes once the sample's language has one.
 */
@Composable
internal fun LevelNotSetLine(message: AppMessage) {
    Text(
        text = LocalAppTexts.current.message(message),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = LektoSpacing.BetweenRelatedLines),
    )
}

/**
 * The groups of a shelf the reader is browsing: the resume card, then the
 * recently read books that did not lead, then the rest, each named (issues #188,
 * #288). A shelf with no reading history keeps one list by title and neither
 * heading.
 */
internal fun LazyGridScope.shelfGroups(context: ShelfContext, texts: AppTexts, startIndex: Int) {
    var index = startIndex
    val state = context.state
    val resume = state.resumeBook
    if (resume != null) {
        val resumeIndex = index++
        fullWidthItem(key = resumeBlockKey(resume.id)) {
            ResumeBlock(
                book = resume,
                facts = ResumeFacts(
                    progress = state.listing.progressOf(resume),
                    chapter = state.listing.chapterTitleOf(resume),
                ),
                actions = context.actions,
                modifier = Modifier.shelfEntrance(context.entrance, resumeIndex),
            )
        }
    }
    val recent = state.visibleLastRead.filterNot { book -> book.id == resume?.id }
    val rest = state.visibleOthers
    if (recent.isNotEmpty()) {
        headingItem(
            key = IN_PROGRESS_KEY,
            tag = LIBRARY_IN_PROGRESS_HEADING_TAG,
            text = texts[TextKey.READING_STATE_IN_PROGRESS],
            top = LektoSpacing.BetweenRelatedLines,
        )
        bookItems(recent, context, index)
        index += recent.size
    }
    if (rest.isNotEmpty()) {
        // A shelf with no reading history is one list by title, so only a shelf
        // that has a leading group — the block or the books under it — needs the
        // second heading.
        if (resume != null || recent.isNotEmpty()) {
            otherBooksHeading(texts)
        }
        bookItems(rest, context, index)
    }
}

/** The heading that parts the rest of the shelf from the books the reader is already in. */
private fun LazyGridScope.otherBooksHeading(texts: AppTexts) {
    headingItem(
        key = OTHER_BOOKS_KEY,
        tag = LIBRARY_OTHER_BOOKS_HEADING_TAG,
        text = texts[TextKey.OTHER_BOOKS],
        top = LektoSpacing.BetweenBlocks,
    )
}

/** A group's heading item, keyed so a lazy grid keeps its place when the shelf moves. */
private fun LazyGridScope.headingItem(key: String, tag: String, text: String, top: Dp) {
    fullWidthItem(key = key) { SectionHeading(text, top, tag) }
}

/** A group's cards, each keyed by its book so the lazy grid can reuse them, and each in the entrance. */
internal fun LazyGridScope.bookItems(books: List<Book>, context: ShelfContext, startIndex: Int) {
    itemsIndexed(books, key = { _, book -> book.id }) { offset, book ->
        val state = context.state
        BookCard(
            book = book,
            progress = state.listing.progressOf(book),
            state = state.listing.readingStateOf(book),
            actions = context.actions,
            modifier = Modifier.shelfEntrance(context.entrance, startIndex + offset),
        )
    }
}

/** A group's heading: the design's serif section title, so the two groups read as sections (§3). */
@Composable
private fun SectionHeading(text: String, top: Dp, tag: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleLarge,
        modifier = Modifier
            .padding(top = top, bottom = LektoSpacing.BetweenRelatedLines)
            .testTag(tag),
    )
}
