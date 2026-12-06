package app.lekto.reader

import app.lekto.LocalChanges
import app.lekto.ReadingProgressWriter
import app.lekto.core.MasteryLevel
import app.lekto.core.book.Book
import app.lekto.core.book.BookFormat
import app.lekto.core.book.BookSessions
import app.lekto.core.book.ReadingPosition
import app.lekto.core.book.ReadingSession
import app.lekto.core.dictionary.DictionaryEntry
import app.lekto.core.dictionary.DictionarySense
import app.lekto.core.dictionary.WordLookup
import app.lekto.core.readinglevel.ReaderLevels
import app.lekto.core.text.BlockKind
import app.lekto.core.text.StructuredText
import app.lekto.core.text.TextBlock
import app.lekto.core.text.TextRun
import app.lekto.core.text.WordKey
import app.lekto.core.text.WordToken
import app.lekto.core.vault.DeviceId
import app.lekto.core.vault.JsonVaultStore
import app.lekto.core.vocabulary.VaultVocabulary
import app.lekto.core.vocabulary.Vocabulary
import app.lekto.testkit.FlakyVaultFileSystem
import app.lekto.testkit.InMemoryTombstoneStore
import app.lekto.testkit.deterministicSeams
import app.lekto.testkit.inMemoryVocabulary
import app.lekto.vocabulary.VocabularyController
import app.lekto.vocabulary.VocabularyWriter
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * One open reading session's live lookup and book writes (issue #388): a tap, a
 * phrase, a dismissal, a save through the one funnel, a page turn and a
 * **Finished** declaration. The composable only renders this state, so the rules
 * are proved without Compose.
 */
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
@Suppress("TooManyFunctions") // One rule per test; splitting the holder's contract hides it.
class ReadingSessionControllerTest {

    private val book = Book(
        id = "b1",
        title = "The Lantern Keeper",
        language = "en",
        format = BookFormat.EPUB,
        fileName = "lantern.epub",
    )
    private val blocks = listOf(
        TextBlock(BlockKind.PARAGRAPH, listOf(TextRun("The lantern burned all night."))),
    )
    private val session = ReadingSession(
        book = book,
        text = StructuredText(title = book.title, language = book.language, blocks = blocks),
    )
    private val word = selection("lantern", "lanterne")
    private val otherWord = selection("keeper", "gardien")
    private val phrase = PhraseSelection("the lantern", 0..10, sentence = null)

    private fun selection(surface: String, translation: String): WordSelection = WordSelection(
        tap = WordTap(
            token = WordToken(surface, 0, surface.length, WordKey("en", surface)),
            contextSentence = "The $surface burned all night.",
        ),
        result = gloss(translation),
    )

    private fun gloss(translation: String): WordLookup = WordLookup.Found(
        query = "lantern",
        language = "en",
        lemma = "lantern",
        entries = listOf(
            DictionaryEntry(
                lemma = "lantern",
                language = "en",
                partOfSpeech = null,
                pronunciation = null,
                audioUrl = null,
                senses = listOf(DictionarySense(definition = "a lamp", translations = listOf(translation))),
            ),
        ),
    )

    private fun writerOver(
        vocabulary: Vocabulary = inMemoryVocabulary(),
        dispatcher: CoroutineDispatcher = UnconfinedTestDispatcher(),
    ): VocabularyWriter {
        val changes = LocalChanges()
        return VocabularyWriter(
            MasteryController(
                VocabularyController(vocabulary, changes),
                ReaderLevels.None,
                { null },
                changes,
            ),
            dispatcher,
        )
    }

    @Suppress("LongParameterList") // The holder's independent inputs; a fixture bundle would hide them.
    private fun controller(
        writer: VocabularyWriter = writerOver(),
        scope: CoroutineScope,
        dispatcher: CoroutineDispatcher = UnconfinedTestDispatcher(),
        books: BookSessions = RecordingBooks(),
        onProgress: (ReadingPosition, List<TextBlock>) -> Unit = { _, _ -> },
        onLibraryChanged: () -> Unit = {},
    ): ReadingSessionController = ReadingSessionController(
        session = session,
        writer = writer,
        books = books,
        progress = ReadingProgressWriter(scope, dispatcher, onProgress),
        dispatcher = dispatcher,
        onLibraryChanged = onLibraryChanged,
    )

    @Test
    fun selectingAWordClosesThePhraseAndClearsTheRefusal() = runTest {
        val files = FlakyVaultFileSystem().apply { failOn = { path -> path.startsWith("vocabulary/") } }
        val failing = VaultVocabulary(
            JsonVaultStore(files),
            InMemoryTombstoneStore(),
            deterministicSeams(),
            DeviceId("device-a"),
        )
        val controller = controller(writerOver(failing), backgroundScope)
        controller.selectPhrase(phrase)
        controller.select(word)
        assertFalse(controller.save(MasteryLevel.LEARNED))
        assertTrue(controller.saveFailed)

        controller.select(otherWord)

        assertEquals(otherWord, controller.selection)
        assertNull(controller.phrase, "a word closes the phrase's panel")
        assertFalse(controller.saveFailed, "a new word is a new attempt")
    }

    @Test
    fun selectingAPhraseClosesTheWord() = runTest {
        val controller = controller(scope = backgroundScope)
        controller.select(word)

        controller.selectPhrase(phrase)

        assertNull(controller.selection)
        assertEquals(phrase, controller.phrase)
    }

    @Test
    fun dismissingClosesBothPanels() = runTest {
        val controller = controller(scope = backgroundScope)
        controller.select(word)
        controller.selectPhrase(phrase)

        controller.dismiss()

        assertNull(controller.selection)
        assertNull(controller.phrase)
    }

    @Test
    fun savingTheSelectedWordWritesItsFactsAndTheBookItCameFrom() = runTest {
        val vocabulary = inMemoryVocabulary()
        val controller = controller(writerOver(vocabulary), backgroundScope)
        controller.select(word)

        val landed = controller.save(MasteryLevel.LEARNED)

        assertTrue(landed)
        assertFalse(controller.saveFailed)
        val entry = vocabulary.entryFor(WordKey("en", "lantern"))
        assertEquals("lanterne", entry?.translation)
        assertEquals("The lantern burned all night.", entry?.contextSentence)
        assertEquals(MasteryLevel.LEARNED, entry?.mastery)
        assertEquals(listOf("b1"), entry?.bookIds)
    }

    @Test
    fun aRefusedSaveStatesTheFailureAndWritesNothing() = runTest {
        val files = FlakyVaultFileSystem().apply { failOn = { path -> path.startsWith("vocabulary/") } }
        val vocabulary = VaultVocabulary(
            JsonVaultStore(files),
            InMemoryTombstoneStore(),
            deterministicSeams(),
            DeviceId("device-a"),
        )
        val controller = controller(writerOver(vocabulary), backgroundScope)
        controller.select(word)

        val landed = controller.save(MasteryLevel.LEARNED)

        assertFalse(landed)
        assertTrue(controller.saveFailed)
        assertTrue(vocabulary.all().isEmpty())
    }

    @Test
    fun savingWithNoSelectedWordIsANoOp() = runTest {
        val vocabulary = inMemoryVocabulary()
        val controller = controller(writerOver(vocabulary), backgroundScope)

        val landed = controller.save(MasteryLevel.LEARNED)

        assertFalse(landed)
        assertFalse(controller.saveFailed, "there is no panel to state a failure in")
        assertTrue(vocabulary.all().isEmpty())
    }

    @Test
    fun aBuildWithNoStoreStaysSilentRatherThanClaimingARefusal() = runTest {
        val controller = controller(
            writer = VocabularyWriter(mastery = null, dispatcher = UnconfinedTestDispatcher()),
            scope = backgroundScope,
        )
        controller.select(word)

        val landed = controller.save(MasteryLevel.LEARNED)

        assertFalse(landed)
        assertFalse(controller.saveFailed, "no store is not a refusal the panel should state")
    }

    @Test
    fun aPageTurnWritesThePositionWithTheBlocks() = runTest {
        var written: Pair<ReadingPosition, List<TextBlock>>? = null
        val controller = controller(
            scope = backgroundScope,
            dispatcher = UnconfinedTestDispatcher(testScheduler),
            onProgress = { position, rendered -> written = position to rendered },
        )

        controller.positionChanged(PAGE_TURN)
        advanceUntilIdle()

        assertEquals(ReadingPosition("b1", PAGE_TURN), written?.first)
        assertEquals(blocks, written?.second)
    }

    @Test
    fun finishingWritesThroughTheOwnershipSeamAndRefreshesTheLibrary() = runTest {
        val books = RecordingBooks()
        var refreshed = 0
        val controller = controller(scope = backgroundScope, books = books, onLibraryChanged = { refreshed++ })

        controller.setFinished(true)

        assertEquals(listOf("b1" to true), books.finished)
        assertEquals(1, refreshed, "the Library's filter sees the fact on return")
    }

    @Test
    fun aFailedFinishedIsSwallowed() = runTest {
        val books = RecordingBooks(fail = true)
        var refreshed = 0
        val controller = controller(scope = backgroundScope, books = books, onLibraryChanged = { refreshed++ })

        controller.setFinished(true)

        assertEquals(0, refreshed, "a refused declaration does not pretend the Library changed")
    }

    private class RecordingBooks(var fail: Boolean = false) : BookSessions {
        val finished = mutableListOf<Pair<String, Boolean>>()

        override fun open(id: String): ReadingSession? = null

        override fun savePosition(position: ReadingPosition, blocks: List<TextBlock>) = Unit

        override fun setFinished(bookId: String, finished: Boolean) {
            if (fail) error("the vault refused")
            this.finished += bookId to finished
        }
    }

    private companion object {
        /** A page turn's offset, distinct from the start so the assertion can tell it moved. */
        const val PAGE_TURN = 7
    }
}
