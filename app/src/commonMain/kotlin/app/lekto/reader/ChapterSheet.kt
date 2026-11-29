package app.lekto.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.lekto.text.LocalAppTexts
import app.lekto.text.TextKey
import app.lekto.theme.FeedbackInk
import app.lekto.theme.LektoSpacing
import app.lekto.ui.LocalSheetDismiss
import app.lekto.ui.LookupCloseButton
import app.lekto.ui.SelectablePressable
import app.lekto.ui.Sheet

/** How much of the reader the chapter sheet may cover (ADR-0037, docs/design.md §7.2). */
internal const val CHAPTER_SHEET_MAX_HEIGHT_FRACTION: Float = 0.6f

/** The indent one level of the chapter hierarchy adds to its rows. */
internal val CHAPTER_INDENT = 16.dp

/** The test tag on one chapter row, by its index in the flattened list. */
internal fun readerChapterRowTag(index: Int): String = "reader-chapter-row-$index"

/**
 * The chapter list (ADR-0037; docs/design.md §7.2): a bottom sheet over the
 * page, capped at [CHAPTER_SHEET_MAX_HEIGHT_FRACTION] of it, keeping the book's
 * hierarchy. It highlights the current chapter and scrolls it into view when it
 * opens, and closes on a choice, a tap outside, **Close** or Back.
 *
 * A **Part** that only groups is a heading, not a choice: it has no text of its
 * own to jump to. A leaf, or a part with text before its first child, is a row
 * that moves the **Reading position**.
 */
@Suppress("LongParameterList") // The list, its place and its two actions are the sheet's whole surface.
@Composable
internal fun ChapterSheet(
    entries: List<ReaderChapterEntry>,
    current: ReaderChapterEntry?,
    onChoose: (ReaderChapterEntry) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    open: Boolean = true,
    origin: FocusRequester? = null,
) {
    Sheet(
        open = open,
        onDismiss = onDismiss,
        modifier = modifier,
        sheetModifier = Modifier.testTag(READER_CHAPTER_SHEET_TAG),
        scrimModifier = Modifier.testTag(READER_CHAPTER_SHEET_SCRIM_TAG),
        maxHeightFraction = CHAPTER_SHEET_MAX_HEIGHT_FRACTION,
        origin = origin,
    ) {
        ChapterSheetBody(entries, current, onChoose, LocalSheetDismiss.current)
    }
}

/**
 * The sheet over the page, behind its dismiss scrim, low enough to keep the book
 * visible. It is the phone's way into the chapter list; at the context column's
 * breakpoint the list is always in the column instead (issue #199).
 */
@Suppress("LongParameterList") // The list, its place, its choice, its exit, its intent and its origin.
@Composable
internal fun ChapterSheetOverlay(
    entries: List<ReaderChapterEntry>,
    current: ReaderChapterEntry?,
    onChoose: (ReaderChapterEntry) -> Unit,
    onDismiss: () -> Unit,
    open: Boolean = true,
    origin: FocusRequester? = null,
) {
    ChapterSheet(
        entries = entries,
        current = current,
        onChoose = onChoose,
        onDismiss = onDismiss,
        modifier = Modifier.fillMaxSize(),
        open = open,
        origin = origin,
    )
}

@Composable
private fun ChapterSheetBody(
    entries: List<ReaderChapterEntry>,
    current: ReaderChapterEntry?,
    onChoose: (ReaderChapterEntry) -> Unit,
    onDismiss: () -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        ChapterList(
            entries = entries,
            current = current,
            onChoose = onChoose,
            trailing = { ChapterSheetClose(onDismiss) },
        )
    }
}

/**
 * The chapter list itself (ADR-0037): the book's hierarchy, the current chapter
 * marked and scrolled into view, under its **Chapters** heading. One component
 * renders it in the phone's sheet and in the desktop's context column (issue
 * #199), so the two cannot drift apart; [trailing] is the sheet's **Close**, and
 * a list with nothing to show says so instead of standing empty.
 */
@Composable
internal fun ChapterList(
    entries: List<ReaderChapterEntry>,
    current: ReaderChapterEntry?,
    onChoose: (ReaderChapterEntry) -> Unit,
    trailing: @Composable (() -> Unit)? = null,
) {
    val listState = rememberLazyListState()
    val currentIndex = entries.indexOfFirst { entry -> entry === current }
    LaunchedEffect(currentIndex) {
        if (currentIndex >= 0) listState.scrollToItem(currentIndex)
    }
    Column(Modifier.fillMaxWidth()) {
        ChapterListHeading(trailing)
        if (entries.isEmpty()) {
            NoChapters()
        } else {
            LazyColumn(state = listState, modifier = Modifier.fillMaxWidth()) {
                itemsIndexed(entries) { index, entry ->
                    ChapterRow(
                        entry = entry,
                        current = entry === current,
                        onClick = { onChoose(entry) },
                        tag = readerChapterRowTag(index),
                    )
                }
            }
        }
    }
}

/** The list's **Chapters** heading, and the sheet's **Close** when it is the sheet drawing it. */
@Composable
private fun ChapterListHeading(trailing: @Composable (() -> Unit)?) {
    val texts = LocalAppTexts.current
    Row(
        modifier = Modifier.fillMaxWidth().padding(
            start = LektoSpacing.InsidePanel,
            end = LektoSpacing.InsideLabelPair,
            top = LektoSpacing.InsideLabelPair,
            bottom = LektoSpacing.BetweenRelatedLines,
        ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = texts[TextKey.CHAPTERS],
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f),
        )
        trailing?.invoke()
    }
}

/** What a book with no chapter list says in the column, instead of standing empty (issue #199). */
@Composable
private fun NoChapters() {
    Text(
        text = LocalAppTexts.current[TextKey.NO_CHAPTERS],
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(
            start = LektoSpacing.InsidePanel,
            end = LektoSpacing.InsidePanel,
            bottom = LektoSpacing.InsidePanel,
        ),
    )
}

/** The sheet's close action, named so a screen reader meets a control. */
@Composable
private fun ChapterSheetClose(onDismiss: () -> Unit) {
    LookupCloseButton(onDismiss = onDismiss, tag = READER_CHAPTER_SHEET_CLOSE_TAG)
}

/**
 * One row: indented by its depth, a heading when it only groups, and a control
 * otherwise. The current chapter carries the accent colour and the selected
 * state, so it reads as "where you are" as well as looking like it.
 */
@Composable
private fun ChapterRow(entry: ReaderChapterEntry, current: Boolean, onClick: () -> Unit, tag: String) {
    val theme = MaterialTheme.colorScheme
    val choice = entry.chapter.isReadingUnit
    val indent = CHAPTER_INDENT * entry.depth
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val wash = if (hovered) FeedbackInk.of(theme).hover(theme.onBackground) else Color.Transparent
    val base = Modifier
        .fillMaxWidth()
        .background(wash)
        .padding(start = LektoSpacing.InsidePanel + indent, end = LektoSpacing.InsidePanel)
        .heightIn(min = LektoSpacing.TouchTarget)
    if (!choice) {
        Text(
            text = entry.chapter.title,
            style = MaterialTheme.typography.labelLarge,
            color = theme.onSurfaceVariant,
            modifier = base.padding(vertical = LektoSpacing.BetweenRelatedLines).testTag(tag),
        )
    } else {
        SelectablePressable(
            selected = current,
            onClick = onClick,
            modifier = base.testTag(tag),
            role = Role.Button,
            interactionSource = interaction,
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(
                text = entry.chapter.title,
                style = MaterialTheme.typography.bodyLarge,
                color = if (current) theme.primary else theme.onSurface,
            )
        }
    }
}
