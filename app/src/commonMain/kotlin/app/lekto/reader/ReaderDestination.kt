package app.lekto.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.lekto.ReadingProgressWriter
import app.lekto.anki.AnkiController
import app.lekto.anki.AnkiLibrary
import app.lekto.anki.AnkiUiState
import app.lekto.anki.AnkiWordSend
import app.lekto.anki.LocalAnkiUnavailable
import app.lekto.anki.ankiPanel
import app.lekto.core.MasteryLookup
import app.lekto.core.book.Book
import app.lekto.core.book.BookSessions
import app.lekto.core.book.ReadingSession
import app.lekto.core.reading.ReadingPreferences
import app.lekto.core.secret.SecretStore
import app.lekto.core.speech.Pronouncer
import app.lekto.core.speech.SpeechFailure
import app.lekto.core.speech.SpeechResult
import app.lekto.core.text.LemmaLookup
import app.lekto.core.text.TextSegmenter
import app.lekto.core.vocabulary.BookWords
import app.lekto.dictionary.DictionaryServices
import app.lekto.dictionary.Pronunciation
import app.lekto.dictionary.VocabularyPanel
import app.lekto.dictionary.wordTapHandler
import app.lekto.language.LanguageSettingsController
import app.lekto.platform.LlmServices
import app.lekto.platform.OfflineTranslationServices
import app.lekto.text.LocalAppTexts
import app.lekto.text.TextKey
import app.lekto.theme.LektoRadii
import app.lekto.theme.LektoSpacing
import app.lekto.translation.rememberTranslation
import app.lekto.ui.LocalAnnouncer
import app.lekto.ui.LocalScreenEntry
import app.lekto.vocabulary.VocabularyWriter
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The Reader package's session (issue #392): everything the open book's page needs,
 * declared once here rather than carried through three composables. The old chain
 * was `ReaderDestination` (19 parameters) → `ReaderLoaded` (16) → `ReaderSurface`;
 * `ReaderLoaded` is gone, and the page reads this session instead of re-taking the
 * same list.
 *
 * It holds the live dependencies and the values the root already read; it writes
 * nothing of its own. [progress], [writer] and [books] are the root's
 * — a page turn's write must survive the page, and a **Finished** declaration
 * refreshes the **Library** — while [onLibraryChanged] and [onTranslationChanged]
 * are the app effects their controllers raise. Movement is [ReaderNavigation], not
 * this session.
 */
@Suppress("LongParameterList") // The open book's platform seams and the root's holders, each independent.
internal class ReaderSession(
    val dispatcher: CoroutineDispatcher,
    val pronouncer: Pronouncer?,
    val dictionary: DictionaryServices?,
    val segmenter: TextSegmenter,
    val openUrl: (String) -> Unit,
    val llm: LlmServices?,
    val secrets: SecretStore?,
    val offlineTranslation: OfflineTranslationServices?,
    val mastery: MasteryController?,
    val defaultMastery: MasteryLookup,
    val lemmas: LemmaLookup,
    val languageSettings: LanguageSettingsController?,
    val readingPreferences: ReadingPreferencesController?,
    val anki: AnkiController?,
    val ankiState: AnkiUiState,
    val ankiLibrary: AnkiLibrary,
    val books: BookSessions,
    val writer: VocabularyWriter,
    val progress: ReadingProgressWriter,
    val scope: CoroutineScope,
    val onLibraryChanged: () -> Unit,
    val onTranslationChanged: () -> Unit,
)

/** Where the open book leads: back to the shelf, to Settings, or to the words it gave. */
internal class ReaderNavigation(val onBack: () -> Unit, val onOpenSettings: () -> Unit, val onSeeWords: () -> Unit)

/**
 * Builds the reader's session once, while a book is open. It is called from the
 * reader's place in the composition, so the phrase translation, the Anki send and
 * the word-tap resolution it owns live exactly as long as the book does.
 */
@Composable
@Suppress("LongParameterList", "LongMethod") // The session's inputs and the one value it builds from them.
internal fun rememberReaderSession(
    dispatcher: CoroutineDispatcher,
    pronouncer: Pronouncer?,
    dictionary: DictionaryServices?,
    segmenter: TextSegmenter,
    openUrl: (String) -> Unit,
    llm: LlmServices?,
    secrets: SecretStore?,
    offlineTranslation: OfflineTranslationServices?,
    mastery: MasteryController?,
    defaultMastery: MasteryLookup,
    lemmas: LemmaLookup,
    languageSettings: LanguageSettingsController?,
    readingPreferences: ReadingPreferencesController?,
    anki: AnkiController?,
    ankiState: AnkiUiState,
    ankiLibrary: AnkiLibrary,
    books: BookSessions,
    writer: VocabularyWriter,
    progress: ReadingProgressWriter,
    scope: CoroutineScope,
    onLibraryChanged: () -> Unit,
    onTranslationChanged: () -> Unit,
): ReaderSession = remember(
    dispatcher,
    pronouncer,
    dictionary,
    segmenter,
    openUrl,
    llm,
    secrets,
    offlineTranslation,
    mastery,
    defaultMastery,
    lemmas,
    languageSettings,
    readingPreferences,
    anki,
    ankiState,
    ankiLibrary,
    books,
    writer,
    progress,
    scope,
    onLibraryChanged,
    onTranslationChanged,
) {
    ReaderSession(
        dispatcher = dispatcher,
        pronouncer = pronouncer,
        dictionary = dictionary,
        segmenter = segmenter,
        openUrl = openUrl,
        llm = llm,
        secrets = secrets,
        offlineTranslation = offlineTranslation,
        mastery = mastery,
        defaultMastery = defaultMastery,
        lemmas = lemmas,
        languageSettings = languageSettings,
        readingPreferences = readingPreferences,
        anki = anki,
        ankiState = ankiState,
        ankiLibrary = ankiLibrary,
        books = books,
        writer = writer,
        progress = progress,
        scope = scope,
        onLibraryChanged = onLibraryChanged,
        onTranslationChanged = onTranslationChanged,
    )
}

/**
 * The reader destination (issue #15): it opens the book, shows the frame while the
 * vault is read, and hands the opened book to [ReaderSurface]. The book's live
 * holder is created here, so it survives the loading frame's recompositions and
 * the page's own recomposition on a lookup.
 */
@Composable
internal fun ReaderDestination(
    session: ReaderSession,
    book: Book,
    opened: ReadingSession?,
    navigation: ReaderNavigation,
) {
    var loaded by remember(book.id) { mutableStateOf(opened) }
    var failed by remember(book.id) { mutableStateOf(false) }
    LaunchedEffect(book.id, opened) {
        if (loaded == null) {
            val openedSession = withContext(session.dispatcher) {
                session.books.open(book.id)
            }
            if (openedSession == null) failed = true else loaded = openedSession
        }
    }
    val current = loaded
    if (current == null) {
        ReaderOpening(book, onBack = navigation.onBack, failed = failed)
    } else {
        // The open book's one holder (issue #388): it owns the live lookup and the
        // book's two writes, and survives the loading frame's recompositions.
        val reader = remember(current.book.id, session.writer, session.books, session.progress) {
            ReadingSessionController(
                session = current,
                writer = session.writer,
                books = session.books,
                progress = session.progress,
                dispatcher = session.dispatcher,
                onLibraryChanged = session.onLibraryChanged,
            )
        }
        ReaderSurface(session, reader, navigation)
    }
}

/**
 * The reader over an opened book, with its lookup panel and the words it gave
 * (issue #388's holder, issue #199's panel). This was `ReaderLoaded` plus
 * `ReaderSurface`; the two are one now because the page's inputs come from the
 * session rather than from a parameter list passed down three times (issue #392).
 */
@Composable
@Suppress("LongParameterList", "LongMethod", "CyclomaticComplexMethod") // The page and its lookup panel: one wiring.
internal fun ReaderSurface(
    session: ReaderSession,
    reader: ReadingSessionController,
    navigation: ReaderNavigation,
) {
    val opened = reader.session
    // The reader's frame preceded this content while the text loaded; when the
    // page takes over, the push's focus request must land on the same back
    // control rather than being lost with the skeleton's title band.
    val entry = LocalScreenEntry.current
    LaunchedEffect(entry) { entry?.requestFocus() }
    var speech by remember { mutableStateOf<SpeechResult?>(null) }
    // The send's own transient state (ticket #350) lives in the AnkiWordSend
    // below: the word in flight and the one line the panel shows afterwards both
    // clear when another word is tapped or the sheet closes.
    // The one live region and its words: a landed level write speaks the saved
    // level's name, once per write (issue #339).
    val announce = LocalAnnouncer.current
    val texts = LocalAppTexts.current
    val speak = speakHandler(session.pronouncer, session.scope, session.dispatcher) { result -> speech = result }
    val wordMastery = session.mastery?.mastery ?: session.defaultMastery
    val translation = rememberTranslation(
        llm = session.llm,
        secrets = session.secrets,
        offlineTranslation = session.offlineTranslation,
        dispatcher = session.dispatcher,
        scope = session.scope,
        languageSettings = session.languageSettings,
        onEngineChanged = session.onTranslationChanged,
    )
    // A model run the process did not finish is reported now, once, rather than
    // reloaded blindly on the next answer (issue #372).
    LaunchedEffect(session.offlineTranslation, session.llm) { translation.readerOpened() }
    // The offline model is loaded lazily by the first translation and stays
    // resident while the reader is open; leaving the book unloads it (issue #371).
    DisposableEffect(session.offlineTranslation, session.llm) {
        onDispose { translation.release() }
    }
    val chosenLanguage = session.languageSettings?.translationLanguage
    // The reader's own book is part of the resolution even before the library
    // listing catches up (ticket #350).
    val sendLibrary = remember(session.ankiLibrary, opened.book) { session.ankiLibrary.withBook(opened.book) }
    val latestSendLibrary = rememberUpdatedState(sendLibrary)
    val ankiUnavailable = LocalAnkiUnavailable.current
    val send = remember(session.anki, session.scope, announce, texts, ankiUnavailable) {
        AnkiWordSend(session.anki, { latestSendLibrary.value }, session.scope, announce, texts, ankiUnavailable)
    }
    val lookup = Lookup(
        selection = reader.selection,
        phrase = reader.phrase,
        pronunciation = pronunciationFor(reader.selection, speech, speak),
        vocabulary = VocabularyPanel(
            entry = reader.selection?.let { selected -> session.mastery?.entryFor(selected.tap.token.key) },
            onSave = { level ->
                session.scope.launch {
                    // The footer states the fact; the one live region says the
                    // level, and only for a write that landed (issue #339).
                    if (reader.save(level)) announce?.announce(texts.masteryName(level))
                }
            },
            suggestedLevel = reader.selection?.let { selected ->
                session.mastery?.freshSaveLevel(selected.tap.token.key)
            },
            saveFailed = reader.saveFailed,
            anki = reader.selection?.let { selected ->
                val word = session.mastery?.entryFor(selected.tap.token.key)
                word?.let { entry ->
                    ankiPanel(session.ankiState, sendLibrary, entry, send.sending, send::invoke)
                }
            },
            // A failed send demotes the availability and takes the panel above
            // with it; its line is what still says why (ticket #438). The send
            // clears it when another word opens, so it never outlives its word.
            ankiFeedback = send.feedback,
        ),
        translation = translation.state,
        translationLanguage = chosenLanguage,
        onTranslateCancel = translation::cancel,
        onTranslateRetry = translation::retry,
        onDownloadModel = translation::redownload,
        onUseProvider = translation::useProvider,
        onOpenSettings = navigation.onOpenSettings,
        onWordTap = wordTapHandler(session.dictionary, session.dispatcher, session.scope, chosenLanguage) {
                tap,
                result,
            ->
            reader.select(WordSelection(tap, result))
            translation.dismiss()
            speech = null
            send.clear()
        },
        onPhraseSelected = { chosen ->
            reader.selectPhrase(chosen)
            translation.start(chosen)
            send.clear()
        },
        onDismiss = {
            reader.dismiss()
            translation.dismiss()
            send.clear()
        },
    )
    // The reader shows the whole book and its chapter list; the chrome carries
    // the book's title. It opens at the saved reading position, or the start for
    // a book never opened (ADR-0037).
    val text = ReaderText(
        title = opened.book.title,
        language = opened.book.language,
        blocks = opened.text.blocks,
        chapters = opened.text.chapters,
    )
    // The word sheet's measured height, so the page can lift under it and keep
    // the touched word visible without repaginating (issue #210).
    var wordPanelHeightPx by remember { mutableStateOf(0) }
    // The session's picture loader is held once (issue #408): a fresh lambda each
    // composition would re-key the page and reset its pagination.
    val pictures = remember(opened.pictures) { opened.pictures.loader() }
    ReaderScreen(
        document = ReaderDocument(
            text = text,
            renderer = ReaderRenderer(
                segmenter = session.segmenter,
                mastery = wordMastery,
                lemmas = session.lemmas,
            ),
            initialOffset = opened.position?.offset ?: 0,
            selectedRange = lookup.selection?.let { selected ->
                selected.tap.token.start..selected.tap.token.end
            } ?: lookup.phrase?.range,
            masteryRevision = session.mastery?.revision ?: 0,
            preferences = session.readingPreferences?.preferences ?: ReadingPreferences.DEFAULT,
            images = pictures,
        ),
        actions = ReaderActions(
            onWordTap = lookup.onWordTap,
            onPhraseSelected = lookup.onPhraseSelected,
            onBack = navigation.onBack,
            onPositionChange = reader::positionChanged,
            onReadingPreferencesChange = { next -> session.readingPreferences?.update(next) },
            // A lookup sheet is open above the page on a phone: a tap on the page
            // outside it closes it, rather than looking a word up or turning the
            // page. In the context column the reader ignores this, because the
            // panel is beside the page rather than over it (issue #199).
            onDismissOverlay = if (lookup.hasPanel) lookup.onDismiss else null,
            onMarkFinished = {
                // The end panel flips to its marked face; the one live region says
                // the same fact to a screen reader (issue #339).
                announce?.announce(texts[TextKey.READING_STATE_FINISHED])
                session.scope.launch { reader.setFinished(true) }
            },
            onMarkUnfinished = { session.scope.launch { reader.setFinished(false) } },
            onSeeWords = navigation.onSeeWords,
        ),
        overlayHeightPx = if (lookup.selection != null) wordPanelHeightPx else 0,
        initiallyFinished = opened.finished != null,
        bookWords = session.mastery?.let { controller -> BookWords.of(controller.all(), opened.book.id) },
        // The word or phrase panel is the reader's to place (issue #199): the
        // context column on desktop, the bottom sheet on a phone.
        context = ReaderContext(
            isLookupOpen = lookup.hasPanel,
            panel = { modifier, inColumn, origin ->
                LookupOverlays(
                    lookup = lookup,
                    language = opened.book.language,
                    openUrl = session.openUrl,
                    inColumn = inColumn,
                    modifier = modifier,
                    origin = origin,
                    onWordPanelHeight = { height -> wordPanelHeightPx = height },
                )
            },
        ),
    )
}

/**
 * The reader's frame while its text is still being read from the vault: the same
 * top band as the reader, a skeleton page and the way back. It is not a second
 * screen — [ReaderDestination] swaps it out in place, so the push the shelf
 * started is the only transition the reader sees.
 */
@Composable
private fun ReaderOpening(book: Book, onBack: () -> Unit, failed: Boolean) {
    val texts = LocalAppTexts.current
    val theme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().background(theme.background)) {
        ReaderTitle(book.title, onBack = onBack, onPreferences = {}, showPreferences = false)
        if (failed) {
            Text(
                text = texts[TextKey.READER_OPEN_FAILED],
                style = MaterialTheme.typography.bodyMedium,
                color = theme.onSurfaceVariant,
                modifier = Modifier.padding(LektoSpacing.ScreenEdge),
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        start = LektoSpacing.ScreenEdge,
                        end = LektoSpacing.ScreenEdge,
                        top = LektoSpacing.InsidePanel,
                    ),
                verticalArrangement = Arrangement.spacedBy(LektoSpacing.BetweenRelatedLines),
            ) {
                repeat(OPENING_LINES) { line ->
                    Box(
                        Modifier
                            .fillMaxWidth(if (line == OPENING_LINES - 1) OPENING_LAST_LINE_FRACTION else 1f)
                            .height(10.dp)
                            .background(theme.outline.copy(alpha = OPENING_LINE_ALPHA), LektoRadii.Control),
                    )
                }
            }
        }
    }
}

/** How many skeleton lines stand in for the page while the book is read. */
private const val OPENING_LINES = 8

/** How faint the opening page's rules are: enough to say "page", not enough to read. */
private const val OPENING_LINE_ALPHA = 0.18f

/** The last skeleton line is shorter, the way a paragraph ends. */
private const val OPENING_LAST_LINE_FRACTION = 0.55f

/** The pronunciation control for the selected word, or a no-op when nothing is selected. */
private fun pronunciationFor(
    selection: WordSelection?,
    speech: SpeechResult?,
    speak: (String, String?) -> Unit,
): Pronunciation = Pronunciation(
    onSpeak = { selection?.tap?.token?.let { word -> speak(word.surface, word.key.language) } },
    result = speech,
)

/**
 * The pronunciation handler (issue #21): speak the word off the UI thread — the
 * platform call blocks — and report the honest [SpeechResult] back, or report
 * that no engine is wired. Returned as a function so the reader's action bundle
 * stays a plain value.
 */
internal fun speakHandler(
    pronouncer: Pronouncer?,
    scope: CoroutineScope,
    dispatcher: CoroutineDispatcher,
    onResult: (SpeechResult) -> Unit,
): (String, String?) -> Unit = { text, language ->
    if (pronouncer == null) {
        onResult(SpeechResult.Unavailable(SpeechFailure.NoEngine))
    } else {
        scope.launch { onResult(withContext(dispatcher) { pronouncer.speak(text, language) }) }
    }
}
