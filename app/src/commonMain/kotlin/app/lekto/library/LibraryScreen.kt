package app.lekto.library

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import app.lekto.core.book.Book
import app.lekto.core.book.ReadingState
import app.lekto.navigation.ShellSection
import app.lekto.text.AppMessage
import app.lekto.text.LocalAppTexts
import app.lekto.text.TextKey
import app.lekto.theme.LektoSpacing
import app.lekto.theme.LocalReduceMotion
import app.lekto.theme.MotionPolicy
import app.lekto.ui.ACTION_ICON_SIZE
import app.lekto.ui.FilledAction
import app.lekto.ui.OutlinedAction
import app.lekto.ui.ScrollEdge
import app.lekto.ui.SearchField
import app.lekto.ui.Snackbar
import app.lekto.ui.ToggleChip
import app.lekto.ui.icons.Import
import app.lekto.ui.icons.LektoIcons
import app.lekto.ui.sectionTitle
import app.lekto.ui.snackbarSlot

/** The test tag on the Library's search field (issue #173). */
internal const val LIBRARY_SEARCH_TAG: String = "library-search"

/** The test tag on the empty shelf's filled import action (issue #208). */
internal const val LIBRARY_EMPTY_IMPORT_TAG: String = "library-empty-import"

/** The test tag on the header's **Import** word, so a test can click it without matching its text. */
internal const val LIBRARY_IMPORT_TAG: String = "library-import"

/** The test tag on a **Reading state** filter chip (issue #200). */
internal fun libraryStateTag(state: ReadingState): String = "library-state-${state.name}"

/** The test tag on the action that clears both the filter and the search. */
internal const val LIBRARY_SHOW_ALL_TAG: String = "library-show-all"

/** The test tag on the shelf's scrolling grid, so a test can scroll to a group below the fold. */
internal const val LIBRARY_LIST_TAG: String = "library-list"

/** The lazy item key of the **Sample book**'s row, which always leads the shelf while it exists (issue #278). */
private const val SAMPLE_ROW_KEY: String = "sample-row"

/** The lazy item key of the first-run sentence above the sample (issue #278). */
private const val FIRST_RUN_KEY: String = "first-run"

/** The lazy item key of the "level not set" line under the sample (issue #277). */
private const val LEVEL_LINE_KEY: String = "level-not-set"

/** The lazy item key of the explanation that stands in for an empty filtered list under the sample. */
private const val NO_MATCHES_KEY: String = "no-matches"

/** The test tag on the Library's title, so a layout test can find it apart from the shell's bar. */
internal const val LIBRARY_TITLE_TAG: String = "library-title"

/**
 * A delete the shelf is asking about: a vault book's removal, or the **Sample
 * book**'s (issue #278). One value, so a confirmation cannot be open twice;
 * internal so the confirmation row keeps its own file.
 */
internal sealed interface PendingDelete {

    /** A vault book the reader asked to delete, with the book the dialog names. */
    data class VaultBook(val book: Book) : PendingDelete

    /** The **Sample book**'s removal, which names no vault book. */
    data object Sample : PendingDelete
}

/**
 * The library screen: the books in the vault, a title search, an Import action, a
 * per-book delete behind a destructive confirmation, the import's progress
 * inline, and its failure in a snackbar so neither blocks the list (issues #15,
 * #131, #173, #208; docs/design.md §7.1, §8; ADR-0059).
 *
 * The screen renders [state] and raises the [actions]; the only state it owns is
 * the pending confirmation, which is view-local, so the vault is untouched until
 * the user confirms. The composition root (App) owns the rest and the file
 * picker, which keeps every behaviour testable through semantics alone.
 *
 * **Import** is the Library's action and never a section (issue #185;
 * docs/design.md §6, §7.1): an outlined button beside the title once there is a shelf to add
 * to, and the filled action in the empty state, where it is the one thing to do.
 * The way to another section is the shell's bar, not this screen's header.
 *
 * Its anatomy is the identity's (docs/design.md §7.1): the title is the theme's
 * screen title, the search is the shared [SearchField] rather than a Material
 * field, and a card opens with its **Cover** when it has one — the **Reading
 * language**'s vignette otherwise (issue #259). The cards sit in one column on a
 * phone and an adaptive grid on a wide window (issue #337). The states stay
 * distinct (§8): an empty vault says what to do, a shelf being read shows
 * skeleton cards rather than the empty message, and a query that matches nothing
 * names itself back.
 *
 * The most recently read unfinished book leaves the list for the **Resume
 * block** above it (issue #288); [covers] is the one derived asset the cards
 * decode, off the main thread so the shelf never waits on a file. The rows carry
 * their snippet and cover address themselves (issue #408), so there is no
 * second lookup.
 *
 * [sampleFailure] is the one line a failed sample write leaves (issue #278). It
 * comes from the **SampleWriter**, not from the shelf's own state: the shelf is
 * the view, and the writer owns that write.
 */
@Composable
@Suppress("LongParameterList") // The state, its actions, its cover loader and the sample's line are independent.
fun LibraryScreen(
    state: LibraryUiState,
    actions: LibraryActions = LibraryActions(),
    modifier: Modifier = Modifier,
    covers: BookCoverLoader = LocalBookCovers.current,
    levelLine: AppMessage? = null,
    sampleFailure: AppMessage? = null,
) {
    var pending by remember { mutableStateOf<PendingDelete?>(null) }
    // The shelf enters once per screen entry, not on every refresh, search or
    // filter: the timeline lives here, above the lazy grid (issue #337).
    val entrance = rememberShelfEntrance(MotionPolicy(LocalReduceMotion.current))

    CompositionLocalProvider(LocalBookCovers provides covers) {
        Box(modifier.fillMaxSize()) {
            LibraryContent(
                state = state,
                actions = actions,
                entrance = entrance,
                onPending = { target -> pending = target },
                levelLine = levelLine,
                sampleFailure = sampleFailure,
            )
            state.error?.let { message ->
                LibraryFailureSnackbar(
                    message = message,
                    onDismiss = actions.onDismissError,
                    modifier = snackbarSlot(),
                )
            }
        }

        DeleteConfirmation(
            pending = pending,
            onConfirm = { target ->
                pending = null
                when (target) {
                    is PendingDelete.VaultBook -> actions.onDelete(target.book)
                    PendingDelete.Sample -> actions.onDismissSample()
                }
            },
            onDismiss = { pending = null },
        )
    }
}

/** The screen's stack of chrome and shelf, lifted out so the root stays the state and the two overlays. */
@Composable
@Suppress("LongParameterList") // The state, its actions, the entrance, the delete request and the level line.
private fun LibraryContent(
    state: LibraryUiState,
    actions: LibraryActions,
    entrance: ShelfEntranceState,
    onPending: (PendingDelete) -> Unit,
    levelLine: AppMessage?,
    sampleFailure: AppMessage?,
) {
    val texts = LocalAppTexts.current
    Column(
        Modifier.fillMaxSize().padding(
            horizontal = LektoSpacing.ScreenEdge,
            vertical = LektoSpacing.InsidePanel,
        ),
    ) {
        LibraryHeader(hasRows = state.hasRows, importing = state.importing, onImport = actions.onImport)
        LibraryNarrowing(state, actions)
        if (state.importing) Importing(state.progress)
        sampleFailure?.let { message -> SampleFailure(texts.message(message)) }
        LibraryBody(
            state,
            actions,
            entrance,
            onDelete = { target -> onPending(PendingDelete.VaultBook(target)) },
            onSampleDelete = { onPending(PendingDelete.Sample) },
            levelLine = levelLine,
        )
    }
}

/** The library's one failure, at the foot of the screen above the shell's navigation (ADR-0059). */
@Composable
private fun LibraryFailureSnackbar(message: AppMessage, onDismiss: () -> Unit, modifier: Modifier) {
    val texts = LocalAppTexts.current
    Snackbar(
        message = texts.message(message),
        onDismiss = onDismiss,
        modifier = modifier,
    )
}

/**
 * The Library's two narrowings under the title (issues #173, #200): the title
 * search and the **Reading state** chips, hidden while the vault holds no book,
 * because a field over nothing would search nothing and the empty state keeps its
 * one sentence and its action.
 */
@Composable
private fun LibraryNarrowing(state: LibraryUiState, actions: LibraryActions) {
    if (state.vaultEmpty) return
    SearchField(
        query = state.query,
        onSearch = actions.onSearch,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = LektoSpacing.InsidePanel)
            .testTag(LIBRARY_SEARCH_TAG),
    )
    StateFilters(
        selected = state.selectedStates,
        onToggle = actions.onToggleState,
        modifier = Modifier.padding(top = LektoSpacing.BetweenRelatedLines),
    )
}

/**
 * What fills the shelf under the chrome, one branch per case (docs/design.md §8):
 * the skeleton rows of a shelf being read, the empty state, the no-match state,
 * or the list. Keeping them apart means the empty message can never stand in for
 * a list that is on its way (issue #208).
 *
 * The **Sample book** splits two of those cases (issue #278): a vault with no
 * book but a sample is a shelf with a row, so it reads its first-run sentence
 * instead of the empty state; and a vault whose filter hides every book still
 * shows the sample above the explanation. The §7.1 empty state is reserved for a
 * shelf with no row at all.
 */
@Suppress("LongParameterList") // The state, its actions, the shelf's entrance and its three gestures.
@Composable
private fun ColumnScope.LibraryBody(
    state: LibraryUiState,
    actions: LibraryActions,
    entrance: ShelfEntranceState,
    onDelete: (Book) -> Unit,
    onSampleDelete: () -> Unit,
    levelLine: AppMessage?,
) {
    when {
        // A shelf being read is not an empty one: skeleton cards say what is
        // coming, and the empty message would claim there is nothing to wait for.
        state.vaultEmpty && state.loading -> LibrarySkeletons()

        // A first import is not an empty shelf either, but its own inline
        // progress, above, is the state: neither the empty words nor an action
        // that would start a second transfer belongs under it.
        state.vaultEmpty && state.importing -> Unit

        !state.hasRows -> LibraryEmpty(onImport = actions.onImport)

        state.visibleRows.isEmpty() && state.sample == null -> LibraryNoMatches(state, actions)

        else -> LibraryList(
            state,
            actions,
            entrance,
            onOpen = actions.onOpen,
            onDelete = onDelete,
            onSampleDelete = onSampleDelete,
            levelLine = levelLine,
        )
    }
}

/**
 * The empty shelf (docs/design.md §7.1, §8; issue #208): what to do, and the one
 * action — the filled button. The header keeps its action to itself here, so the
 * import is not offered twice.
 */
@Composable
private fun LibraryEmpty(onImport: () -> Unit) {
    val texts = LocalAppTexts.current
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = LektoSpacing.BetweenSections),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = texts[TextKey.LIBRARY_EMPTY_TITLE],
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
        )
        Text(
            text = texts[TextKey.LIBRARY_EMPTY],
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(top = LektoSpacing.BetweenRelatedLines),
        )
        FilledAction(
            onClick = onImport,
            modifier = Modifier
                .testTag(LIBRARY_EMPTY_IMPORT_TAG)
                .padding(top = LektoSpacing.InsidePanel),
        ) { Text(texts[TextKey.IMPORT_BOOK]) }
    }
}

/**
 * Why nothing is shown: the query is named back, or the **Reading state** filter
 * explains itself (issues #173, #200). A search offers `Clear search` as well as
 * `Show all books`, because the reader may want to keep the filter; `Show all
 * books` clears both narrowings and is the way back to the whole shelf.
 */
@Composable
private fun LibraryNoMatches(state: LibraryUiState, actions: LibraryActions) {
    val texts = LocalAppTexts.current
    Column(Modifier.fillMaxWidth().padding(top = LektoSpacing.BetweenSections)) {
        val message = when {
            state.queryMatchesNothing -> AppMessage.of(TextKey.NO_BOOKS_MATCH_QUERY, state.query.trim())
            state.everyBookIsFinished -> AppMessage.of(TextKey.LIBRARY_ALL_FINISHED)
            else -> AppMessage.of(TextKey.LIBRARY_NO_BOOKS_IN_STATE)
        }
        Text(
            text = texts.message(message),
            style = MaterialTheme.typography.bodyLarge,
        )
        Column(
            modifier = Modifier.padding(top = LektoSpacing.BetweenRelatedLines),
            verticalArrangement = Arrangement.spacedBy(LektoSpacing.BetweenRelatedLines),
        ) {
            if (state.searching) {
                OutlinedAction(onClick = actions.onClearSearch) {
                    Text(texts[TextKey.CLEAR_SEARCH])
                }
            }
            OutlinedAction(
                onClick = actions.onShowAllBooks,
                modifier = Modifier.testTag(LIBRARY_SHOW_ALL_TAG),
            ) {
                Text(texts[TextKey.SHOW_ALL_BOOKS])
            }
        }
    }
}

/**
 * The **Reading state** filter (docs/design.md §7.1; issue #200): one row of
 * multi-select chips under the search field, scrolled horizontally when a
 * translation overflows it. A chip carries no count — the shelf is not a
 * dashboard — and the controller keeps the last selected one from being turned
 * off.
 */
@Composable
private fun StateFilters(selected: Set<ReadingState>, onToggle: (ReadingState) -> Unit, modifier: Modifier = Modifier) {
    val texts = LocalAppTexts.current
    Row(
        modifier = modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(LektoSpacing.BetweenRelatedLines),
    ) {
        ReadingState.entries.forEach { state ->
            ToggleChip(
                label = texts[state.textKey],
                selected = state in selected,
                onClick = { onToggle(state) },
                modifier = Modifier.testTag(libraryStateTag(state)),
            )
        }
    }
}

/** The text a **Reading state** chip carries, in the reader's app language. */
private val ReadingState.textKey: TextKey
    get() = when (this) {
        ReadingState.UNREAD -> TextKey.READING_STATE_UNREAD
        ReadingState.IN_PROGRESS -> TextKey.READING_STATE_IN_PROGRESS
        ReadingState.FINISHED -> TextKey.READING_STATE_FINISHED
    }

/**
 * The shelf (issue #337; docs/design.md §7.1): the **Resume card** for the most
 * recently read unfinished book (issue #288), then the remaining recently read
 * books under `In progress`, then the rest under `Other books`, every group by
 * title. A search flattens them, so no heading and no block shows while the
 * reader is browsing a query (issue #173).
 *
 * One adaptive grid, so a phone is a single column and a wide window is several:
 * every card keeps at least [LIBRARY_CARD_MIN_WIDTH] for its plate and its text.
 * The resume card, the first-run sentence and the group headings span every
 * column, because they belong to the shelf rather than to one card.
 *
 * Two named groups, not one heading over everything: a single heading left the
 * reader unable to see where "read recently" ended, which was the first note on
 * issue #208's review. The block is the hierarchy that note asked for.
 *
 * The **Sample book** leads the list, above every group, and its first-run
 * sentence stands over it while the vault holds no book (issue #278). A search or
 * a filter narrows the vault's books under it and never hides the sample.
 */
@Composable
@Suppress("LongParameterList") // The state, its actions, the shelf's entrance and its three gestures are independent.
private fun ColumnScope.LibraryList(
    state: LibraryUiState,
    actions: LibraryActions,
    entrance: ShelfEntranceState,
    onOpen: (Book) -> Unit,
    onDelete: (Book) -> Unit,
    onSampleDelete: () -> Unit,
    levelLine: AppMessage?,
) {
    // The sample leads the shelf and the entrance, so the books' stagger starts
    // after it; the group headings take no place in the staircase.
    val sample = state.sample
    val firstBookIndex = if (sample == null) 0 else 1
    val texts = LocalAppTexts.current
    val shelf = ShelfContext(state, BookCardActions(onOpen = onOpen, onDelete = onDelete), entrance)
    // The grid's own offset drives the header's scroll edge, so the state is read
    // here rather than inside the lazy layout (issue #339).
    val grid = rememberLazyGridState()
    Box(Modifier.fillMaxWidth().weight(1f)) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(LIBRARY_CARD_MIN_WIDTH),
            state = grid,
            modifier = Modifier
                .fillMaxSize()
                .padding(top = LektoSpacing.BetweenRelatedLines)
                .testTag(LIBRARY_LIST_TAG),
            verticalArrangement = Arrangement.spacedBy(LektoSpacing.BetweenRows),
            horizontalArrangement = Arrangement.spacedBy(LektoSpacing.BetweenRows),
        ) {
            // The shelf's first-run sentence is the only thing above the sample when
            // the vault holds no book: one sentence, and the sample as the first card,
            // rather than the empty state's second set of words (issue #278).
            if (state.vaultEmpty) {
                fullWidthItem(key = FIRST_RUN_KEY) { FirstRunShelf() }
            }
            sample?.let { card ->
                item(key = SAMPLE_ROW_KEY) {
                    SampleShelfCard(card, onOpen, onSampleDelete, Modifier.shelfEntrance(entrance, 0))
                }
            }
            // The sample is on the shelf but no Reader level colours it yet (issue
            // #277): the line says where that level is set, and goes when it exists.
            levelLine?.let { message ->
                fullWidthItem(key = LEVEL_LINE_KEY) { LevelNotSetLine(message) }
            }
            if (!state.vaultEmpty && state.visibleRows.isEmpty()) {
                fullWidthItem(key = NO_MATCHES_KEY) { LibraryNoMatches(state, actions) }
            } else if (state.searching) {
                bookItems(state.visibleRows, shelf, firstBookIndex)
            } else {
                shelfGroups(shelf, texts, firstBookIndex)
            }
        }
        ScrollEdge(grid, Modifier.align(Alignment.TopCenter))
    }
}

/**
 * The library's chrome: its title, and Import as an outlined button beside it
 * once there is a shelf to add to (docs/design.md §6, §7.1, §8). A **FlowRow**,
 * not a **Row**: the
 * French title ("Bibliothèque") is wider than the English one, so on a phone the
 * action wraps to its own line rather than being squeezed.
 *
 * [hasRows] rather than "the vault is not empty" (issue #278): a shelf holding
 * only the **Sample book** is a shelf to add to, so the word is there; it
 * disappears only when there is no row at all and the empty state's filled button
 * is the one action.
 */
@OptIn(ExperimentalLayoutApi::class) // `FlowRow` wraps an action below a title too wide to share the line.
@Composable
private fun LibraryHeader(hasRows: Boolean, importing: Boolean, onImport: () -> Unit) {
    val texts = LocalAppTexts.current
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(LektoSpacing.InsideLabelPair),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = texts[TextKey.LIBRARY],
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.testTag(LIBRARY_TITLE_TAG).sectionTitle(ShellSection.LIBRARY),
        )
        // An empty shelf's action is the filled button in the empty state, so the
        // header does not repeat it; while a transfer runs, the button is disabled
        // rather than making a second one.
        if (hasRows) {
            OutlinedAction(
                onClick = onImport,
                modifier = Modifier.testTag(LIBRARY_IMPORT_TAG),
                enabled = !importing,
                compact = true,
            ) {
                Icon(
                    imageVector = LektoIcons.Import,
                    contentDescription = null,
                    modifier = Modifier.size(ACTION_ICON_SIZE),
                )
                Text(texts[TextKey.IMPORT], style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

/** The inline import progress, determinate so it reports how far along it is. */
@Composable
private fun Importing(fraction: Float) {
    val texts = LocalAppTexts.current
    Column(Modifier.fillMaxWidth().padding(top = LektoSpacing.InsidePanel)) {
        Text(
            text = texts[TextKey.IMPORTING],
            style = MaterialTheme.typography.bodyMedium,
        )
        LinearProgressIndicator(
            progress = { fraction },
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = LektoSpacing.InsideLabelPair)
                .semantics { contentDescription = texts[TextKey.IMPORT_PROGRESS] },
        )
    }
}
