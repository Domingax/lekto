package app.lekto.library

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.lekto.core.book.Book
import app.lekto.core.book.BookOwner
import app.lekto.core.book.BookProgress
import app.lekto.core.book.LibraryRow
import app.lekto.core.book.ReadingState
import app.lekto.text.AppMessage
import app.lekto.text.LocalAppTexts
import app.lekto.text.TextKey
import app.lekto.theme.LektoRadii
import app.lekto.theme.LektoSpacing
import app.lekto.ui.CardDelete
import app.lekto.ui.DeleteAction
import app.lekto.ui.DeletingRow
import app.lekto.ui.HAIRLINE_THICKNESS
import app.lekto.ui.LocalFocusReturn
import app.lekto.ui.Pressable
import app.lekto.ui.cardHover
import app.lekto.ui.focusReturnOrigin
import app.lekto.ui.icons.Check
import app.lekto.ui.icons.ChevronRight
import app.lekto.ui.icons.LektoIcons
import app.lekto.ui.touchClient

/** The test tag on a card's delete action, so a UI test can click exactly one. */
internal fun libraryDeleteTag(bookId: String): String = "library-delete-$bookId"

/** The test tag on a card's progress rule, so a UI test can read exactly one book's percentage. */
internal fun libraryProgressTag(bookId: String): String = "library-progress-$bookId"

/** The test tag on a card's frame, so a UI test can swipe, hover or measure exactly one card. */
internal fun libraryRowTag(bookId: String): String = "library-row-$bookId"

/** The test tag on a book's cover, so a UI test can tell art from the language plaque. */
internal fun libraryCoverTag(bookId: String): String = "library-cover-$bookId"

/** The rule's thickness: 3 dp (docs/design.md §7.1). */
internal val PROGRESS_RULE_HEIGHT = 3.dp

/** The plainest card the grid will draw: a card's plate and its text keep this much room (§7.1). */
internal val LIBRARY_CARD_MIN_WIDTH = 300.dp

/** The chevron's size at a card's trailing edge: the identity's small icon (§5). */
internal val CARD_CHEVRON_SIZE = 18.dp

/** The finished line's check: the card's own small mark, not a control (docs/design.md §7.1). */
private val FINISHED_CHECK_SIZE = 16.dp

/** The title's two lines: enough for a real title, and never enough to grow the card without bound. */
private const val TITLE_LINES = 2

/** What a card can do: open its book, or delete it. Bundled so a card is two values, not a parameter list. */
internal data class BookCardActions(val onOpen: (Book) -> Unit, val onDelete: (Book) -> Unit)

/**
 * One library card: the surface §7.1 gives it (issue #337) — a 12 dp surface with
 * a hairline, the **Reading language**'s 56 × 76 plate or the book's **Cover**,
 * the title, `Author · 28 %` in muted meta with its 3 dp rule, and a trailing
 * chevron. The **Sample book** carries its mark beside the title, and a finished
 * book carries a check and no rule.
 *
 * The row carries every fact the card states (issue #408): its book, its
 * **Reading progress**, its **Reading state** and its cover's address. There is
 * no second lookup keyed by book id, so a card cannot show one book's facts
 * under another's title.
 *
 * The card answers a press with all three of the interaction layer's answers
 * (`docs/design.md` §8): the ink wash under the plate and the text, the press-in
 * and the transient shadow. The wash is drawn in [Pressable]'s draw phase, below
 * the caller's content, so it tints the card's surface and leaves the **Cover**'s
 * art as it is (`ripple = true, lift = true`; ADR-0053).
 *
 * **Delete never sits on the shelf as a red word.** The card's delete is the
 * shared gesture every list row uses ([DeletingRow], issue #212): a swipe from
 * the trailing edge on a touch screen, and a trash in the card's trailing slot on
 * hover with a mouse. Both open the confirmation, because there is no undo (§8).
 * The card also carries the action as a `customActions` entry, so a screen reader
 * can reach it without the gesture.
 *
 * The file name is deliberately gone from the card: it identifies a file, not a
 * book, so it survives only in import errors and the delete confirmation.
 *
 * @param covers where this card's cover comes from; the sample card passes
 *   [BookCoverLoader.None], because a sample has no cover and its identity is not
 *   a vault-derived address.
 * @param sample whether this is the **Sample book**, which earns the mark; it
 *   defaults to the row's owner.
 */
@Composable
@Suppress("LongParameterList") // The row's facts, its actions, its cover source and its mark are independent.
internal fun BookCard(
    row: LibraryRow,
    actions: BookCardActions,
    modifier: Modifier = Modifier,
    covers: BookCoverLoader = LocalBookCovers.current,
    sample: Boolean = row.owner == BookOwner.Sample,
) {
    val book = row.book
    val delete = DeleteAction(tag = libraryDeleteTag(book.id), onDelete = { actions.onDelete(book) })
    DeletingRow(
        delete = delete,
        modifier = modifier,
        hoverDelete = false,
        // The card takes the hover itself, on its own surface and radius.
        hoverWash = false,
        verticalPadding = 0.dp,
    ) { content ->
        BookCardFrame(row, actions, covers, sample, delete, content)
    }
}

/**
 * The tappable frame: the surface, the plate, the title and its two lines, the
 * chevron and the hover trash. It carries the delete as an accessibility action
 * too, because a screen reader cannot swipe a card the way a thumb does.
 */
@Composable
@Suppress("LongParameterList") // The row, its actions, its cover source, its mark and its delete.
private fun BookCardFrame(
    row: LibraryRow,
    actions: BookCardActions,
    covers: BookCoverLoader,
    sample: Boolean,
    delete: DeleteAction,
    modifier: Modifier,
) {
    val book = row.book
    val texts = LocalAppTexts.current
    val theme = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val focus = LocalFocusReturn.current
    val cardKey = libraryRowTag(book.id)
    Pressable(
        onClick = {
            focus?.opened(cardKey)
            actions.onOpen(book)
        },
        modifier = modifier
            .fillMaxWidth()
            .testTag(cardKey)
            .focusReturnOrigin(cardKey)
            .hoverable(interaction)
            .background(theme.surface, LektoRadii.Surface)
            .cardHover(hovered)
            .border(HAIRLINE_THICKNESS, theme.outline, LektoRadii.Surface)
            .semantics {
                customActions = listOf(
                    CustomAccessibilityAction(texts[TextKey.DELETE]) {
                        delete.onDelete()
                        true
                    },
                )
            },
        shape = LektoRadii.Surface,
        ripple = true,
        lift = true,
        contentAlignment = Alignment.Center,
    ) {
        CardContent(row, covers, sample, delete, hovered)
    }
}

/** The card's ink: its plate, its texts and the trailing slot, inside the pressed surface. */
@Composable
@Suppress("LongParameterList") // The same row facts the frame carries, plus the hover its trash answers.
private fun CardContent(
    row: LibraryRow,
    covers: BookCoverLoader,
    sample: Boolean,
    delete: DeleteAction,
    hovered: Boolean,
) {
    val book = row.book
    val theme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth().padding(LektoSpacing.BetweenRows),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val cover = rememberCover(row.coverPath, covers)
        BookPlate(
            language = book.language,
            cover = cover,
            modifier = if (cover != null) Modifier.testTag(libraryCoverTag(book.id)) else Modifier,
        )
        Spacer(Modifier.width(LektoSpacing.BetweenRows))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(LektoSpacing.InsideLabelPair),
        ) {
            CardTitle(book, sample)
            StateLine(row)
        }
        // The trailing slot is reserved at the touch target's width, so a mouse
        // revealing the trash never reflows the title beside it.
        Box(Modifier.size(LektoSpacing.TouchTarget), contentAlignment = Alignment.Center) {
            if (!touchClient && hovered) {
                CardDelete(delete)
            } else {
                Icon(
                    imageVector = LektoIcons.ChevronRight,
                    contentDescription = null,
                    tint = theme.onSurfaceVariant,
                    modifier = Modifier.size(CARD_CHEVRON_SIZE),
                )
            }
        }
    }
}

/** The card's title, with the **Sample book**'s mark beside it when this is the sample (issue #278). */
@Composable
private fun CardTitle(book: Book, sample: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = book.title,
            style = MaterialTheme.typography.titleSmall,
            maxLines = TITLE_LINES,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        if (sample) {
            Spacer(Modifier.width(LektoSpacing.BetweenRelatedLines))
            SampleMark(book.id)
        }
    }
}

/**
 * The card's second line: the **Author** then the Reading state —
 * `Author · Finished` with a check and no rule, `Author · 28 %` with its rule, or
 * one of the two unmeasured states (docs/design.md §7.1; issues #196, #200,
 * #287). A book that names no author reads the state alone, with no leading
 * separator and no placeholder word. A declaration is not a percentage, so a
 * finished book never shows the progress rule (ADR-0038).
 */
@Composable
private fun StateLine(row: LibraryRow) {
    if (row.state == ReadingState.FINISHED) {
        FinishedLine(row.book)
    } else {
        ProgressLine(row.book, row.progress)
    }
}

/** The pair of texts a card line can read: prefixed by the **Author**, and the state alone. */
private data class CardLineKeys(val alone: TextKey, val withAuthor: TextKey)

private val PROGRESS_LINE = CardLineKeys(TextKey.LIBRARY_ROW_PROGRESS, TextKey.LIBRARY_ROW_PROGRESS_WITH_AUTHOR)
private val NOT_STARTED_LINE =
    CardLineKeys(TextKey.LIBRARY_ROW_NOT_STARTED, TextKey.LIBRARY_ROW_NOT_STARTED_WITH_AUTHOR)
private val MEASURING_LINE = CardLineKeys(TextKey.LIBRARY_ROW_MEASURING, TextKey.LIBRARY_ROW_MEASURING_WITH_AUTHOR)
private val FINISHED_LINE = CardLineKeys(TextKey.LIBRARY_ROW_FINISHED, TextKey.LIBRARY_ROW_FINISHED_WITH_AUTHOR)

/** The finished book's line: the check marks the declaration, and there is no rule under it. */
@Composable
private fun FinishedLine(book: Book) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = LektoIcons.Check,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(FINISHED_CHECK_SIZE),
        )
        Spacer(Modifier.width(LektoSpacing.InsideLabelPair))
        CardLineText(book, FINISHED_LINE)
    }
}

/** The card's second line when the book is not finished: a percentage with its rule, or an unmeasured state. */
@Composable
private fun ProgressLine(book: Book, progress: BookProgress) {
    when (progress) {
        BookProgress.NotStarted -> CardLineText(book, NOT_STARTED_LINE)

        BookProgress.Unmeasured -> {
            val measuring = LocalAppTexts.current[TextKey.LIBRARY_ROW_MEASURING_DESCRIPTION]
            CardLineText(
                book,
                MEASURING_LINE,
                // `…` alone is not something a screen reader can read; the card says
                // what the data is waiting for until the background measurement lands.
                modifier = Modifier.semantics { contentDescription = measuring },
            )
        }

        is BookProgress.Measured -> {
            CardLineText(book, PROGRESS_LINE, progress.percent)
            ProgressRule(book.id, progress.percent)
        }
    }
}

/** One line of muted ink in the card's second line: the **Author** then the state, or the state alone (issue #287). */
@Composable
private fun CardLineText(book: Book, keys: CardLineKeys, vararg values: Any?, modifier: Modifier = Modifier) {
    Text(
        text = LocalAppTexts.current.message(cardLineMessage(book, keys, *values)),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier,
    )
}

/**
 * The line's message: the **Author** when the book names one, then the state
 * ([CardLineKeys.withAuthor]); the state alone ([CardLineKeys.alone]) otherwise, so
 * no separator leads a line that has nothing to separate (issue #287).
 */
private fun cardLineMessage(book: Book, keys: CardLineKeys, vararg values: Any?): AppMessage {
    val author = book.author?.takeIf { name -> name.isNotBlank() }
    return if (author == null) {
        AppMessage.of(keys.alone, *values)
    } else {
        AppMessage.of(keys.withAuthor, author, *values)
    }
}

/**
 * The 3 dp rule under a measured line: it fills to the same whole percentage as
 * the text beside it (docs/design.md §7.1). It carries a [ProgressBarRangeInfo],
 * so a screen reader announces the percentage and a semantics test can read it.
 */
@Composable
internal fun ProgressRule(bookId: String, percent: Int) {
    val fraction = percent.coerceIn(0, 100) / 100f
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = LektoSpacing.InsideLabelPair)
            .height(PROGRESS_RULE_HEIGHT)
            .testTag(libraryProgressTag(bookId))
            .semantics { progressBarRangeInfo = ProgressBarRangeInfo(fraction, 0f..1f) }
            .background(MaterialTheme.colorScheme.outlineVariant),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(fraction)
                .height(PROGRESS_RULE_HEIGHT)
                .background(MaterialTheme.colorScheme.primary),
        )
    }
}
