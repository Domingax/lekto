package app.lekto.vocabulary

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import app.lekto.anki.AnkiBulkSend
import app.lekto.anki.AnkiController
import app.lekto.anki.AnkiFeedback
import app.lekto.anki.AnkiLibrary
import app.lekto.anki.AnkiPanel
import app.lekto.anki.AnkiResultSheet
import app.lekto.anki.AnkiUiState
import app.lekto.anki.AnkiWordSend
import app.lekto.anki.LocalAnkiUnavailable
import app.lekto.anki.ankiPanel
import app.lekto.anki.bulkAnnouncement
import app.lekto.core.MasteryLevel
import app.lekto.core.dictionary.DictionaryUnavailable
import app.lekto.core.dictionary.WordLookup
import app.lekto.core.text.WordKey
import app.lekto.core.vocabulary.VocabularyEntry
import app.lekto.dictionary.DictionaryServices
import app.lekto.integrations.anki.AnkiBatchResult
import app.lekto.language.LanguageSettingsController
import app.lekto.reader.MasteryController
import app.lekto.text.LocalAppTexts
import app.lekto.theme.WIDE_WINDOW_BREAKPOINT
import app.lekto.ui.LocalAnnouncer
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The Vocabulary package's session and destination (issue #392): the level sheet,
 * the book filter and the batch send are wired here, beside the screen, rather
 * than in `App.kt`.
 *
 * The session carries the live pieces and the values the root already read; it
 * writes nothing of its own. [mastery] is the reader's one mastery
 * composition; [writer] is the one write funnel (ADR-0062); [dictionary] and
 * [dispatcher] are what a row's **pack-derived translation** is resolved through
 * (ADR-0032), on the blocking dispatcher because a pack read is a file read.
 */
@Suppress("LongParameterList") // The list's mastery, its writer, its Anki pieces and the pack lookup.
internal class VocabularySession(
    val mastery: MasteryController?,
    val writer: VocabularyWriter,
    val languageSettings: LanguageSettingsController?,
    val anki: AnkiController?,
    val ankiState: AnkiUiState,
    val ankiLibrary: AnkiLibrary,
    val dictionary: DictionaryServices?,
    val dispatcher: CoroutineDispatcher,
    val scope: CoroutineScope,
)

/** Builds the Vocabulary's session once, above the router, over the controllers the root owns. */
@Suppress("LongParameterList") // The session's own inputs, each one the list names.
@Composable
internal fun rememberVocabularySession(
    mastery: MasteryController?,
    writer: VocabularyWriter,
    languageSettings: LanguageSettingsController?,
    anki: AnkiController?,
    ankiState: AnkiUiState,
    ankiLibrary: AnkiLibrary,
    dictionary: DictionaryServices?,
    dispatcher: CoroutineDispatcher,
    scope: CoroutineScope,
): VocabularySession = remember(
    mastery,
    writer,
    languageSettings,
    anki,
    ankiState,
    ankiLibrary,
    dictionary,
    dispatcher,
    scope,
) {
    VocabularySession(
        mastery = mastery,
        writer = writer,
        languageSettings = languageSettings,
        anki = anki,
        ankiState = ankiState,
        ankiLibrary = ankiLibrary,
        dictionary = dictionary,
        dispatcher = dispatcher,
        scope = scope,
    )
}

/** Where the list's taps lead: out of the book it was narrowed to, back to the whole vocabulary. */
internal class VocabularyNavigation(val onClearBook: () -> Unit)

/**
 * The vocabulary list destination (issue #23; the level sheet #178; the book
 * filter #280): the reader's live vocabulary, the search query the user has
 * typed, the entry whose level sheet is open, and the delete that removes an
 * entry from the vault. The query, the book and the open word are local to the
 * screen; the writes are blocking vault writes, so they run on the environment's
 * dispatcher, and the reader recolours through the controller's bumped revision.
 *
 * The order is the controller's recently-modified one, frozen when the screen
 * opens ([VocabularyOrder]): a level change rewrites the word's record but never
 * reorders the rows under the reader. [book] is the book `See the words` came
 * from; its narrowing is view state that never reaches the vault, and the count
 * beside the title stays the whole vocabulary.
 *
 * The translation each row shows is derived from the installed **Dictionary
 * packs** (issue #67; ADR-0032), not the one the entry froze at save time, so the
 * search matches the resolved translation — the list searches what it shows, and
 * nothing derived is written back to the vault.
 *
 * The open word is read from the **unfiltered** list, so a level the active filter
 * excludes lets the row leave while the panel stays open, and the write goes
 * through the **stored** entry (see [VocabularyWriter.raise]).
 */
@Composable
@Suppress("LongParameterList", "LongMethod") // The composition's inputs; a bundle would only hide that.
internal fun VocabularyDestination(
    session: VocabularySession,
    book: VocabularyBook?,
    navigation: VocabularyNavigation,
) {
    var query by remember { mutableStateOf("") }
    var masteryLevel by remember { mutableStateOf<MasteryLevel?>(null) }
    var openKey by remember { mutableStateOf<WordKey?>(null) }
    var openOrigin by remember { mutableStateOf<FocusRequester?>(null) }
    // The open word's send (ticket #350) lives in the AnkiWordSend below, and is
    // cleared when another word opens or the panel closes, never kept across
    // words.
    // The bulk send's selection (ticket #351): the mode and its picks in their own
    // holder, the batch in flight, and the result the sheet shows. View state only
    // — the Vault is never written — and it dies with the screen, so leaving the
    // list leaves selection too. A bridge that lands after the first frame
    // replaces the holder, empty.
    var bulkSending by remember { mutableStateOf(false) }
    var bulkResult by remember { mutableStateOf<AnkiBatchResult?>(null) }
    val selection = remember(session.ankiState.available) { SelectionMode(session.ankiState.available) }
    // The one live region and its words: a level write speaks the saved level's
    // name, once per write (issue #339).
    val announce = LocalAnnouncer.current
    val texts = LocalAppTexts.current
    val all = session.mastery?.all().orEmpty()
    // Taken once, when the screen opens: leaving and returning takes a new one.
    val openingOrder = remember { VocabularyOrder(all) }
    val recent = openingOrder.apply(all)
    val derived = derivedTranslations(recent, session.languageSettings?.translationLanguage, session)
    val shown = recent.map { entry -> entry.copy(translation = derived[entry.key] ?: entry.translation) }
    // The open word is resolved from the whole list, not the narrowed one, so a
    // filter that excludes the chosen level cannot close the sheet.
    val open = openKey?.let { key -> shown.firstOrNull { entry -> entry.key == key } }
    val vanished = openKey != null && open == null
    // A word a sync removed, or the reader deleted, closes its own sheet rather
    // than leaving a stale one over the list.
    LaunchedEffect(openKey, vanished) { if (vanished) openKey = null }
    // Sends go through the Vault's own record, never the row's pack-derived copy
    // (ticket #350; the same trap the writer's raise avoids).
    val openStored = openKey?.let { key -> session.mastery?.entryFor(key) }
    val latestAnkiLibrary = rememberUpdatedState(session.ankiLibrary)
    val ankiUnavailable = LocalAnkiUnavailable.current
    val send = remember(session.anki, session.scope, announce, texts, ankiUnavailable) {
        AnkiWordSend(session.anki, { latestAnkiLibrary.value }, session.scope, announce, texts, ankiUnavailable)
    }
    val openAnki = openStored?.let { entry ->
        ankiPanel(session.ankiState, session.ankiLibrary, entry, send.sending, send::invoke)
    }
    // The line a send left belongs to the open word: a failure that meets an
    // unreachable bridge takes the panel away, and this line is what stays to say
    // why (ticket #438).
    val openAnkiFeedback = openStored?.let { send.feedback }

    val entries = filterByMastery(
        searchVocabulary(filterByBook(shown, book?.id), query),
        masteryLevel,
    )
    val state = vocabularyState(
        entries = entries,
        query = query,
        masteryLevel = masteryLevel,
        total = all.size,
        book = book,
        selection = VocabularySelectionView(
            canSelect = session.ankiState.available,
            selecting = selection.selecting,
            selected = selection.selected,
            sending = bulkSending,
        ),
    )
    // The filters narrow what a send may take, so changing one drops the picks: a
    // hidden word must never ride along on a bar that still counts it. The mode
    // stays on, which leaves Send (0) disabled and in place (ticket #351).
    LaunchedEffect(query, masteryLevel, book?.id) { selection.clear() }
    // A word the list no longer shows is pruned from the picks rather than sent
    // blind, and a list with no row left leaves the mode so the empty and no-match
    // states keep their own shape.
    LaunchedEffect(entries) { selection.sync(entries) }
    val bulk = AnkiBulkSend(
        bridge = session.anki,
        library = session.ankiLibrary,
        cards = session.ankiState.cards,
        mastery = session.mastery,
        available = session.ankiState.available,
        scope = session.scope,
        onStarted = { bulkSending = true },
        onFinished = { result ->
            bulkSending = false
            bulkResult = result
            // The result is the receipt: leaving selection here means closing the
            // sheet lands on the ordinary list.
            selection.exit()
            announce?.announce(bulkAnnouncement(texts, result, ankiUnavailable))
        },
    )
    val actions = VocabularyActions(
        onSearch = { text -> query = text },
        onFilter = { chosen -> masteryLevel = chosen },
        onClearSearch = { query = "" },
        onClearBook = navigation.onClearBook,
        onDelete = { entry ->
            session.scope.launch { session.writer.delete(entry.key) }
        },
        onOpen = { entry, origin ->
            openKey = entry.key
            openOrigin = origin
            send.clear()
        },
        // The long press is the only way in: it takes the pressed row and closes
        // any open word, because the list is now a picking surface.
        onLongPress = { entry ->
            selection.longPress(entry) {
                openKey = null
                send.clear()
            }
        },
        onToggleSelection = selection::toggle,
        // The filtered list, never the whole Vault (issue #344).
        onSelectAll = { selection.selectAll(entries) },
        onClearSelection = selection::clear,
        onSendSelected = { bulk.send(entries, selection.selected, bulkSending) },
        onExitSelection = selection::exit,
    )
    val raise: (VocabularyEntry, MasteryLevel) -> Unit = { entry, level ->
        session.scope.launch {
            // The row's dot and name change at once; the live region says the
            // level to a screen reader, once per landed write (issue #339).
            if (session.writer.raise(entry.key, level) != null) announce?.announce(texts.masteryName(level))
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val list = VocabularyList(
            state = state,
            actions = actions,
            open = open,
            raise = raise,
            anki = openAnki,
            ankiFeedback = openAnkiFeedback,
            onDismiss = {
                openKey = null
                send.clear()
            },
            origin = openOrigin,
        )
        if (maxWidth >= WIDE_WINDOW_BREAKPOINT) WideVocabulary(list) else NarrowVocabulary(list)
        AnkiResultSheet(result = bulkResult, onDismiss = { bulkResult = null })
    }
}

/**
 * The list's state: the entries the search, the level filter and the book leave,
 * and the vocabulary's own count beside the title — the count is not the narrowed
 * list's (docs/design.md §7.4). [book] is the book the list was reached from,
 * carried so the screen can name it and widen back.
 *
 * [selection] is ticket #351's view state: whether a long press may enter
 * selection at all, whether it has, which words it holds, and whether its batch
 * is in flight (ticket #353).
 */
@Suppress("LongParameterList") // The rows, the filters, the count, the book and the selection are independent.
private fun vocabularyState(
    entries: List<VocabularyEntry>,
    query: String,
    masteryLevel: MasteryLevel?,
    total: Int,
    book: VocabularyBook?,
    selection: VocabularySelectionView,
): VocabularyUiState = if (total == 0) {
    VocabularyUiState.Empty
} else {
    VocabularyUiState.Results(
        entries = entries,
        query = query,
        masteryLevel = masteryLevel,
        total = total,
        book = book,
        selection = selection,
    )
}

/**
 * The list's live pieces, so its two shapes take one input rather than five: the
 * state it renders, the taps it raises, the open word, the write that word's level
 * takes, and the dismissal. A plain class, not a data class: a composable lambda
 * has no value equality, so a `copy` would compare two different ones as different.
 */
@Suppress("LongParameterList") // The list's state, its actions, its open word, its write, its exit and its origin.
private class VocabularyList(
    val state: VocabularyUiState,
    val actions: VocabularyActions,
    val open: VocabularyEntry?,
    val raise: (VocabularyEntry, MasteryLevel) -> Unit,
    val anki: AnkiPanel?,
    val ankiFeedback: AnkiFeedback?,
    val onDismiss: () -> Unit,
    val origin: FocusRequester?,
)

/**
 * The desktop shape of the list (issue #178; docs/design.md §6): the rows, and the
 * open word in the same reserved column the reader shows its lookup in, so opening
 * a word never narrows the list under the reader's eye.
 */
@Composable
private fun WideVocabulary(list: VocabularyList) {
    Row(Modifier.fillMaxSize()) {
        VocabularyScreen(
            state = list.state,
            actions = list.actions,
            modifier = Modifier.weight(1f).fillMaxHeight(),
        )
        VocabularyLevelColumn(
            entry = list.open,
            onSave = { level -> list.open?.let { entry -> list.raise(entry, level) } },
            onDismiss = list.onDismiss,
            origin = list.origin,
            anki = list.anki,
            ankiFeedback = list.ankiFeedback,
        )
    }
}

/** The phone shape: the sheet raised from the bottom edge over the rows. */
@Composable
private fun NarrowVocabulary(list: VocabularyList) {
    var lastEntry by remember { mutableStateOf(list.open) }
    list.open?.let { shown -> lastEntry = shown }
    Box(Modifier.fillMaxSize()) {
        VocabularyScreen(state = list.state, actions = list.actions)
        lastEntry?.let { entry ->
            VocabularyLevelSheet(
                entry = entry,
                onSave = { level -> list.open?.let { current -> list.raise(current, level) } },
                onDismiss = list.onDismiss,
                open = list.open != null,
                origin = list.origin,
                anki = list.anki,
                ankiFeedback = list.ankiFeedback,
            )
        }
    }
}

/**
 * The translation each row shows, derived from the installed **Dictionary packs**
 * (issue #67; ADR-0032): the whole list is queried once per entry set and
 * **Translation language**, off the UI thread because the pack read blocks, and an
 * entry no pack answers falls back to its stored translation.
 */
@Composable
private fun derivedTranslations(
    all: List<VocabularyEntry>,
    translationLanguage: String?,
    session: VocabularySession,
): Map<WordKey, String> {
    var derived by remember { mutableStateOf(emptyMap<WordKey, String>()) }
    // Keyed on what the query reads, not on the entries themselves: a level change
    // rewrites an entry, and re-querying every pack for the whole list to answer a
    // question whose answer did not change would make each save cost a list.
    val sources = all.map { entry -> entry.key to entry.translation }
    LaunchedEffect(sources, translationLanguage, session.dictionary) {
        // Each Reading language's pack is resolved here, on the composition thread
        // where the reader resolves its own, so the services' per-pair installer
        // cache is only ever written from one thread; only the blocking query moves
        // off it (docs/development.md, "Deterministic seams").
        val dictionary = session.dictionary
        val lookups = all.map { entry -> entry.key.language }.distinct()
            .associateWith { reading -> dictionary?.lookup(reading, translationLanguage) }
        derived = withContext(session.dispatcher) {
            packTranslations(all) { reading, surface ->
                lookups[reading]?.lookup(surface, reading)
                    ?: WordLookup.Unavailable(DictionaryUnavailable.NotInstalled)
            }
        }
    }
    return derived
}
