@file:Suppress("TooManyFunctions") // The list, its two empty states, its filters and their chips are one surface.

package app.lekto.vocabulary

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import app.lekto.core.MasteryLevel
import app.lekto.core.text.WordKey
import app.lekto.core.vocabulary.VocabularyEntry
import app.lekto.navigation.ShellSection
import app.lekto.reader.LocalMasteryPalette
import app.lekto.reader.readerColorOr
import app.lekto.text.AppMessage
import app.lekto.text.AppTexts
import app.lekto.text.LocalAppTexts
import app.lekto.text.TextKey
import app.lekto.theme.LektoSpacing
import app.lekto.ui.ChoiceChip
import app.lekto.ui.ConfirmationDialog
import app.lekto.ui.FilledAction
import app.lekto.ui.OutlinedAction
import app.lekto.ui.Pressable
import app.lekto.ui.ScrollEdge
import app.lekto.ui.SearchField
import app.lekto.ui.ToggleChip
import app.lekto.ui.icons.LektoIcons
import app.lekto.ui.icons.X
import app.lekto.ui.sectionTitle
import app.lekto.ui.touchClient

/** The test tag on the search field, so a UI test can type into it unambiguously. */
internal const val VOCABULARY_SEARCH_TAG: String = "vocabulary-search"

/** The test tag on the screen's title, so a test can tell the screen from the shell's bar (issue #185). */
internal const val VOCABULARY_TITLE_TAG: String = "vocabulary-title"

/** The test tag on the saved-word count beside the title, so a test can read it apart from a row's word. */
internal const val VOCABULARY_COUNT_TAG: String = "vocabulary-count"

/** The test tag on the action that empties the search, so a no-match test can click it. */
internal const val VOCABULARY_CLEAR_SEARCH_TAG: String = "vocabulary-clear-search"

/** The test tag on a mastery filter chip; `null` is the "All levels" chip. */
internal fun vocabularyFilterTag(level: MasteryLevel?): String = "vocabulary-filter-${level?.name ?: "ALL"}"

/** The test tag on the book chip, present only while the list is reached from a book (issue #280). */
internal const val VOCABULARY_BOOK_CHIP_TAG: String = "vocabulary-book-chip"

/** The test tag on the selection bar, so a test can tell selection mode from the list's own header. */
internal const val VOCABULARY_SELECTION_BAR_TAG: String = "vocabulary-selection-bar"

/** The test tag on the action that leaves selection mode. */
internal const val VOCABULARY_SELECTION_CLOSE_TAG: String = "vocabulary-selection-close"

/** The test tag on `n selected` in the selection bar. */
internal const val VOCABULARY_SELECTED_COUNT_TAG: String = "vocabulary-selected-count"

/** The test tag on **Send (n)**, so a test can prove it is disabled at zero rather than gone. */
internal const val VOCABULARY_SEND_SELECTED_TAG: String = "vocabulary-send-selected"

/** The test tag on `Select all`, the quiet action that takes the filtered list. */
internal const val VOCABULARY_SELECT_ALL_TAG: String = "vocabulary-select-all"

/** The test tag on the filtered count beside `Select all`, so a test reads what the action covers. */
internal const val VOCABULARY_FILTERED_COUNT_TAG: String = "vocabulary-filtered-count"

/** The test tag on the hint under the filters, present only when the Anki bridge is available. */
internal const val VOCABULARY_SELECTION_HINT_TAG: String = "vocabulary-selection-hint"

/**
 * The book a `See the words` opening narrows the Vocabulary to (issue #280):
 * its identity for the filter and the title the chip carries. View state only —
 * it is never written to the **Vault**, and the list's count stays the whole
 * vocabulary.
 */
data class VocabularyBook(val id: String, val title: String)

/**
 * The selection and send view state of the Vocabulary list (issue #344; tickets
 * #351, #353), bundled so the list's state and its builder stay within the
 * parameter bound.
 *
 * [canSelect] is whether a long press may enter selection at all — the Anki
 * bridge's availability, read at composition and re-read on resume, so a bridge
 * that is never wired and an absent AnkiDroid show neither the hint nor the
 * gesture. [selecting] and [selected] are the mode itself: view state the
 * composition root owns, cleared when a filter changes and pruned when a selected
 * word leaves the list. [sending] disables **Send (n)** while its batch runs, so a
 * second tap cannot start another.
 */
data class VocabularySelectionView(
    val canSelect: Boolean = false,
    val selecting: Boolean = false,
    val selected: Set<WordKey> = emptySet(),
    val sending: Boolean = false,
)

/**
 * The vocabulary list's state (issue #23), one value per thing the screen can
 * show, so "nothing saved yet" cannot be confused with "nothing matched".
 */
sealed interface VocabularyUiState {

    /** The vocabulary holds nothing, so the screen shows the instructional empty state. */
    data object Empty : VocabularyUiState

    /**
     * The vocabulary holds entries: those matching [query], [masteryLevel] and —
     * when the list was reached from a book — [book] — every entry when the
     * filters are empty — and the filters themselves. An empty [entries] here
     * means the filters matched nothing.
     *
     * [total] is how many words the vocabulary holds, which is not
     * [entries]`size` while a filter narrows the list: the count beside the
     * title counts the vocabulary, not the rows the reader narrowed it to.
     *
     * [selection] carries the long-press mode, its picks and its in-flight batch;
     * at rest it is the empty value and the list is exactly what it was before
     * selection existed.
     */
    data class Results(
        val entries: List<VocabularyEntry>,
        val query: String,
        val masteryLevel: MasteryLevel? = null,
        val total: Int = entries.size,
        val book: VocabularyBook? = null,
        val selection: VocabularySelectionView = VocabularySelectionView(),
    ) : VocabularyUiState
}

/**
 * The vocabulary list's actions (issue #23, filter #66, clear-search #212): change
 * the search query, change the mastery level filter (`null` is every level), empty
 * the query, widen the list back from a book (issue #280), delete an entry, and open
 * an entry's level sheet (issue #178). It is a section of the shell now, so the bar
 * replaces its back action (issue #185).
 *
 * The selection actions are ticket #351's bulk send: a long press on a row enters
 * the mode and selects it, a tap toggles while selecting, `Select all` takes the
 * filtered list, and **Send (n)** hands the selected keys to the composition root.
 * They all default to nothing, so a screen or a test that knows nothing about
 * selection renders the list exactly as it was.
 */
data class VocabularyActions(
    val onSearch: (String) -> Unit = {},
    val onFilter: (MasteryLevel?) -> Unit = {},
    val onClearSearch: () -> Unit = {},
    val onClearBook: () -> Unit = {},
    val onDelete: (VocabularyEntry) -> Unit = {},
    val onOpen: (VocabularyEntry, FocusRequester) -> Unit = { _, _ -> },
    val onLongPress: (VocabularyEntry) -> Unit = {},
    val onToggleSelection: (VocabularyEntry) -> Unit = {},
    val onSelectAll: () -> Unit = {},
    val onClearSelection: () -> Unit = {},
    val onSendSelected: () -> Unit = {},
    val onExitSelection: () -> Unit = {},
)

/**
 * The vocabulary list (issue #23; issue #212 for its anatomy): the saved words
 * with their level, translation and context sentence, searchable, filterable and
 * deletable, with the instructional empty state `docs/design.md` prescribes when
 * nothing is saved (§7.4).
 *
 * The screen renders [state] and raises the [actions]; the only state it owns is
 * the pending confirmation, which is view-local, so the vault is untouched until
 * the reader confirms — the same shape the Library's delete has (§8). The
 * composition root (`App`) owns the query, the filter and the delete, and runs
 * the blocking vault write off the UI thread.
 *
 * Its anatomy is the identity's (§7.4): the count beside the screen title, the
 * shared [SearchField], a row whose word keeps the book's serif and whose level
 * is a colour dot and its name, and a delete that is a row gesture behind the
 * one confirmation — never a red word on every row. The two empty states stay
 * distinct (§8): one says how words arrive, the other names the search and
 * offers to clear it.
 */
@Composable
fun VocabularyScreen(
    state: VocabularyUiState,
    actions: VocabularyActions = VocabularyActions(),
    modifier: Modifier = Modifier,
) {
    var pendingDelete by remember { mutableStateOf<VocabularyEntry?>(null) }
    val texts = LocalAppTexts.current

    Column(modifier.fillMaxSize().padding(horizontal = LektoSpacing.ScreenEdge, vertical = LektoSpacing.InsidePanel)) {
        // One count for both states: nothing saved is `0 words`, which is honest
        // and keeps the header from moving when the first word lands.
        when (state) {
            VocabularyUiState.Empty -> {
                Header(0)
                EmptyVocabulary()
            }

            // Selection replaces the title with its own bar (ticket #351): the
            // count of saved words has nothing to say while the reader is
            // picking rows, and the bar must not appear on the empty state.
            is VocabularyUiState.Results -> {
                if (state.selection.selecting) SelectionBar(state, actions) else Header(state.total)
                Results(
                    state,
                    actions,
                    onDelete = { target -> pendingDelete = target },
                    onOpen = actions.onOpen,
                )
            }
        }
    }

    pendingDelete?.let { target ->
        ConfirmationDialog(
            title = texts.message(AppMessage.of(TextKey.DELETE_WORD_TITLE, target.surface)),
            message = texts[TextKey.DELETE_WORD_MESSAGE],
            confirmLabel = texts[TextKey.DELETE],
            onConfirm = {
                pendingDelete = null
                actions.onDelete(target)
            },
            onDismiss = { pendingDelete = null },
        )
    }
}

/** The screen's chrome: its title, and the count of saved words beside it in the muted ink (§7.4). */
@Composable
private fun Header(total: Int) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = LocalAppTexts.current[TextKey.VOCABULARY],
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.testTag(VOCABULARY_TITLE_TAG).sectionTitle(ShellSection.VOCABULARY),
        )
        SavedWords(total)
    }
}

/** `128 words` in the muted ink, singular at one: the count is about the vocabulary, not the filtered list. */
@Composable
private fun SavedWords(total: Int) {
    val texts = LocalAppTexts.current
    Text(
        text = texts.count(total, TextKey.VOCABULARY_COUNT_ONE, TextKey.VOCABULARY_COUNT_MANY),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.testTag(VOCABULARY_COUNT_TAG),
    )
}

/**
 * The selection bar (issue #344; ticket #351; plate C3): the way out, the count of
 * picked words and **Send (n)**, in the place the title usually takes. It is the
 * screen's own bar because the shell draws no content bar, so the rows below keep
 * their header position and the list does not jump.
 *
 * **Send (0)** is disabled, never hidden: at zero the controls would otherwise
 * move under the finger the moment the last word was unpicked.
 */
@Composable
private fun SelectionBar(state: VocabularyUiState.Results, actions: VocabularyActions) {
    Row(
        modifier = Modifier.fillMaxWidth().testTag(VOCABULARY_SELECTION_BAR_TAG),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SelectionSummary(state.selection.selected.size, actions.onExitSelection)
        FilledAction(
            onClick = actions.onSendSelected,
            enabled = state.selection.selected.isNotEmpty() && !state.selection.sending,
            modifier = Modifier.testTag(VOCABULARY_SEND_SELECTED_TAG),
        ) {
            Text(
                text = LocalAppTexts.current.message(
                    AppMessage.of(TextKey.ANKI_SEND_COUNT, state.selection.selected.size),
                ),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

/** The bar's leading half: the way out of the mode, then how many words it holds. */
@Composable
private fun SelectionSummary(count: Int, onExit: () -> Unit) {
    val texts = LocalAppTexts.current
    Row(
        horizontalArrangement = Arrangement.spacedBy(LektoSpacing.BetweenRelatedLines),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Pressable(
            onClick = onExit,
            modifier = Modifier.size(LektoSpacing.TouchTarget).testTag(VOCABULARY_SELECTION_CLOSE_TAG),
            shape = CircleShape,
        ) {
            Icon(
                imageVector = LektoIcons.X,
                contentDescription = texts[TextKey.ANKI_EXIT_SELECTION],
            )
        }
        Text(
            text = texts.count(count, TextKey.ANKI_SELECTED_COUNT_ONE, TextKey.ANKI_SELECTED_COUNT),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.testTag(VOCABULARY_SELECTED_COUNT_TAG),
        )
    }
}

/**
 * `Select all` and what it covers (plate C3; ADR-0059): an outlined button and the
 * filtered count beside it, so the reader can see it takes the rows the filters
 * leave and never the whole **Vault** (issue #344; ticket #351).
 */
@Composable
private fun SelectAllRow(count: Int, onSelectAll: () -> Unit) {
    val texts = LocalAppTexts.current
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = LektoSpacing.BetweenRelatedLines),
        horizontalArrangement = Arrangement.spacedBy(LektoSpacing.BetweenRelatedLines),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedAction(
            onClick = onSelectAll,
            modifier = Modifier.testTag(VOCABULARY_SELECT_ALL_TAG),
            compact = true,
        ) {
            Text(
                text = texts[TextKey.ANKI_SELECT_ALL],
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        Text(
            text = texts.count(count, TextKey.ANKI_FILTERED_COUNT_ONE, TextKey.ANKI_FILTERED_COUNT),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag(VOCABULARY_FILTERED_COUNT_TAG),
        )
    }
}

/**
 * The one line that says a long press selects (issue #344; ticket #351). It is a
 * hint, not an entry point: there is no `Select` button anywhere, and it is drawn
 * only when the bridge is available and there is a row to press, because without
 * AnkiDroid there is nothing to select for.
 */
@Composable
private fun SelectionHint() {
    Text(
        text = LocalAppTexts.current[TextKey.ANKI_SELECTION_HINT],
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = LektoSpacing.BetweenRelatedLines)
            .testTag(VOCABULARY_SELECTION_HINT_TAG),
    )
}

@Composable
private fun ColumnScope.Results(
    state: VocabularyUiState.Results,
    actions: VocabularyActions,
    onDelete: (VocabularyEntry) -> Unit,
    onOpen: (VocabularyEntry, FocusRequester) -> Unit,
) {
    // The plate puts `Select all` directly under the bar, above the search, so the
    // action is found before the filters it obeys and never scrolls out of reach.
    if (state.selection.selecting) SelectAllRow(state.entries.size, actions.onSelectAll)
    SearchField(
        query = state.query,
        onSearch = actions.onSearch,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = LektoSpacing.InsidePanel)
            .testTag(VOCABULARY_SEARCH_TAG),
    )
    MasteryFilter(
        book = state.book,
        selected = state.masteryLevel,
        onFilter = actions.onFilter,
        onClearBook = actions.onClearBook,
        modifier = Modifier.padding(top = LektoSpacing.BetweenRelatedLines),
    )
    if (state.entries.isEmpty()) {
        NoWords(state, onClearSearch = actions.onClearSearch)
    } else {
        if (state.selection.canSelect && !state.selection.selecting) SelectionHint()
        VocabularyList(state.entries, selectionOf(state, actions), onDelete, onOpen)
    }
}

/**
 * The gesture a row raises, or `null` when the bridge is unavailable: a row with no
 * bridge has no second gesture and no label for one, so the list is exactly the
 * list it was before selection existed.
 */
private fun selectionOf(state: VocabularyUiState.Results, actions: VocabularyActions): VocabularySelection? =
    if (state.selection.canSelect) {
        VocabularySelection(
            selecting = state.selection.selecting,
            selected = state.selection.selected,
            onLongPress = actions.onLongPress,
            onToggle = actions.onToggleSelection,
        )
    } else {
        null
    }

/** The rows, each keyed by its word so the lazy list can reuse it, and parted by a hairline (§4). */
@Composable
private fun ColumnScope.VocabularyList(
    entries: List<VocabularyEntry>,
    selection: VocabularySelection?,
    onDelete: (VocabularyEntry) -> Unit,
    onOpen: (VocabularyEntry, FocusRequester) -> Unit,
) {
    // The list's own offset drives the scroll edge under the filter row (issue #339).
    val rows = rememberLazyListState()
    Box(Modifier.fillMaxWidth().weight(1f)) {
        LazyColumn(
            state = rows,
            modifier = Modifier.fillMaxSize().padding(top = LektoSpacing.BetweenRelatedLines),
        ) {
            items(entries, key = { entry -> entry.key.rowKey() }) { entry ->
                VocabularyRow(entry, onDelete, onOpen, selection)
            }
        }
        ScrollEdge(rows, Modifier.align(Alignment.TopCenter))
    }
}

/**
 * The filter row (issue #66; the **Aa** panel's chip, #212; the book chip, #280):
 * the book the list was reached from, then `All levels` and one chip per level,
 * drawn as the reader's own value chips so the filter and the panel cannot drift
 * into two looks.
 *
 * A touch screen gets one line that scrolls, and a partly cut chip is what says
 * it moves: that is the thumb's idiom, and a phone has no height to spare. A
 * pointer gets the chips wrapped instead — a mouse cannot swipe a row of buttons,
 * and Material's own guidance is to wrap a small chip set rather than hide its
 * ends behind a scrollbar (the seven chips take two rows at most).
 */
@OptIn(ExperimentalLayoutApi::class) // `FlowRow` is the wrapping layout a pointer gets.
@Suppress("LongParameterList") // The book, the level, their two taps and the modifier are independent.
@Composable
private fun MasteryFilter(
    book: VocabularyBook?,
    selected: MasteryLevel?,
    onFilter: (MasteryLevel?) -> Unit,
    onClearBook: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (touchClient) {
        Row(
            modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(LektoSpacing.BetweenRelatedLines),
        ) {
            FilterChips(book, selected, onFilter, onClearBook)
        }
    } else {
        FlowRow(
            modifier = modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(LektoSpacing.BetweenRelatedLines),
            verticalArrangement = Arrangement.spacedBy(LektoSpacing.InsideLabelPair),
        ) {
            FilterChips(book, selected, onFilter, onClearBook)
        }
    }
}

/** The book chip and the six level chips themselves, emitted into whichever layout the platform asked for. */
@Composable
private fun FilterChips(
    book: VocabularyBook?,
    selected: MasteryLevel?,
    onFilter: (MasteryLevel?) -> Unit,
    onClearBook: () -> Unit,
) {
    val texts = LocalAppTexts.current
    book?.let { narrowed -> BookChip(narrowed, onClearBook) }
    FilterChip(
        level = null,
        label = texts[TextKey.ALL_LEVELS],
        selected = selected == null,
        onClick = { onFilter(null) },
        modifier = Modifier.testTag(vocabularyFilterTag(null)),
    )
    MasteryLevel.entries.forEach { level ->
        FilterChip(
            level = level,
            label = texts.masteryName(level),
            selected = level == selected,
            onClick = { onFilter(level) },
            modifier = Modifier.testTag(vocabularyFilterTag(level)),
        )
    }
}

/**
 * The book the list was reached from (issue #280): its title on a selected chip,
 * the same control as the level filters. Tapping it drops the narrowing and the
 * chip with it, so the reader can widen the list without leaving the screen; the
 * filter is view state and never a **Vault** record.
 */
@Composable
private fun BookChip(book: VocabularyBook, onClear: () -> Unit) {
    ToggleChip(
        label = book.title,
        selected = true,
        onClick = onClear,
        modifier = Modifier.testTag(VOCABULARY_BOOK_CHIP_TAG),
    )
}

/**
 * One filter, drawn by the shared [ChoiceChip]: the level's coloured dot before
 * its name, and the chip's frame the same as the **Aa** panel's. The name carries
 * the meaning and the dot ties it to the reader's ramp, so a reader who cannot
 * tell the hues apart loses nothing (§2.2).
 */
@Suppress("LongParameterList") // The chip's level, its label, its state and its tap are independent.
@Composable
private fun FilterChip(
    level: MasteryLevel?,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val theme = MaterialTheme.colorScheme
    val palette = LocalMasteryPalette.current
    val ramp = remember(palette, theme) { palette.rampFor(theme) }
    ChoiceChip(
        label = label,
        selected = selected,
        onClick = onClick,
        modifier = modifier,
        leading = level?.let { drawn ->
            { LevelDot(drawn.readerColorOr(theme.outline, ramp)) }
        },
    )
}

/**
 * The empty vocabulary (§7.4, §8): a heading and the one sentence that says how
 * words arrive. It is not the no-match state — that one names the query back and
 * offers to clear it — so the two can never be read for each other.
 */
@Composable
private fun EmptyVocabulary() {
    val texts = LocalAppTexts.current
    Centred {
        Text(
            text = texts[TextKey.VOCABULARY_EMPTY_TITLE],
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
        )
        Text(
            text = texts[TextKey.VOCABULARY_EMPTY],
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = LektoSpacing.BetweenRelatedLines),
        )
    }
}

/**
 * Why the filtered list is empty (§7.4, §8): the query — or the level, or both —
 * named back. A query also says what it covered and offers to clear it; a level
 * alone needs no action, because its chip is right above the message.
 */
@Composable
private fun NoWords(state: VocabularyUiState.Results, onClearSearch: () -> Unit) {
    val texts = LocalAppTexts.current
    val searched = state.query.trim().isNotEmpty()
    Centred {
        Text(
            text = noMatchMessage(texts, state.query, state.masteryLevel),
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
        )
        if (searched) {
            Text(
                text = texts[TextKey.NO_WORDS_MATCH_DETAIL],
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = LektoSpacing.BetweenRelatedLines),
            )
            OutlinedAction(
                onClick = onClearSearch,
                modifier = Modifier
                    .padding(top = LektoSpacing.BetweenRelatedLines)
                    .testTag(VOCABULARY_CLEAR_SEARCH_TAG),
            ) { Text(texts[TextKey.CLEAR_SEARCH]) }
        }
    }
}

/** A message block under the chrome: centred, one block away from the filters (docs/design.md §4). */
@Composable
private fun Centred(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = LektoSpacing.BetweenBlocks),
        horizontalAlignment = Alignment.CenterHorizontally,
        content = content,
    )
}

/** Why the filtered list is empty, naming each filter that emptied it. */
private fun noMatchMessage(texts: AppTexts, query: String, masteryLevel: MasteryLevel?): String {
    val searched = query.trim()
    return when {
        searched.isNotEmpty() && masteryLevel != null -> texts.message(
            AppMessage.of(TextKey.NO_WORDS_MATCH_QUERY_AT_LEVEL, searched, texts.masteryName(masteryLevel)),
        )

        searched.isNotEmpty() -> texts.message(AppMessage.of(TextKey.NO_WORDS_MATCH_QUERY, searched))

        masteryLevel != null -> texts.message(
            AppMessage.of(TextKey.NO_WORDS_AT_LEVEL, texts.masteryName(masteryLevel)),
        )

        else -> texts[TextKey.NO_WORDS_TO_SHOW]
    }
}

/**
 * The entries matching [query] (issue #23): a blank query returns them all, and a
 * non-blank one matches case-insensitively against the spelling the user sees,
 * its translation and its context sentence — and against the lemma the entry is
 * keyed by, so an inflected word is found by its dictionary form.
 */
fun searchVocabulary(entries: List<VocabularyEntry>, query: String): List<VocabularyEntry> {
    val needle = query.trim()
    if (needle.isEmpty()) return entries
    return entries.filter { entry -> entry.matches(needle) }
}

private fun VocabularyEntry.matches(needle: String): Boolean = surface.contains(needle, ignoreCase = true) ||
    key.key.contains(needle, ignoreCase = true) ||
    translation.orEmpty().contains(needle, ignoreCase = true) ||
    contextSentence.orEmpty().contains(needle, ignoreCase = true)

/**
 * The entries saved at [masteryLevel] (issue #66), or every entry when
 * [masteryLevel] is `null` — the "All levels" chip. The filter and
 * [searchVocabulary] compose, either order giving the same set.
 */
fun filterByMastery(entries: List<VocabularyEntry>, masteryLevel: MasteryLevel?): List<VocabularyEntry> =
    if (masteryLevel == null) entries else entries.filter { entry -> entry.mastery == masteryLevel }

/**
 * The entries whose book history names [bookId] (issue #280), or every entry when
 * [bookId] is `null` — the Vocabulary opened any other way. An entry is listed
 * under each book it was saved from; a word with no history belongs to none, so a
 * book read before the history existed narrows to an honest empty list.
 */
fun filterByBook(entries: List<VocabularyEntry>, bookId: String?): List<VocabularyEntry> =
    if (bookId == null) entries else entries.filter { entry -> bookId in entry.bookIds }
