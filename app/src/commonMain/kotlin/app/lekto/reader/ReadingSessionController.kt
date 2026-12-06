package app.lekto.reader

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.lekto.ReadingProgressWriter
import app.lekto.core.MasteryLevel
import app.lekto.core.book.BookSessions
import app.lekto.core.book.ReadingPosition
import app.lekto.core.book.ReadingSession
import app.lekto.core.dictionary.firstGloss
import app.lekto.vocabulary.VocabularyWriter
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

/**
 * One open **Reading session**'s live lookup and its two book writes (issue
 * #388): which word or phrase is being looked up, whether the last save was
 * refused, where the reader is, and whether the book is **Finished**.
 *
 * It owns the reader's state so the composable renders instead of deciding: a
 * tap, a phrase, a dismissal and a save are the controller's, and a save is the
 * one [VocabularyWriter] funnel the **Guide** and the **Vocabulary** list use
 * too. The position write wraps [ReadingProgressWriter], which keeps its
 * coalescing rule; **Finished** goes through the ownership seam
 * ([BookSessions]) off the caller's thread and tells [onLibraryChanged] once it
 * landed, so the **Library**'s filter sees the fact on return (ADR-0038).
 *
 * It does not own the pronunciation, the phrase translation or the Anki send:
 * those have their own holders and their own async state, and keeping them here
 * would turn the session into a UI state dump.
 */
@Suppress("LongParameterList") // The book, the funnel, the seam, the writer, the dispatcher, the refresh.
internal class ReadingSessionController(
    private val session: ReadingSession,
    private val writer: VocabularyWriter,
    private val books: BookSessions,
    private val progress: ReadingProgressWriter,
    private val dispatcher: CoroutineDispatcher,
    private val onLibraryChanged: () -> Unit,
) {

    /** The word whose panel is open, or `null` when the reader closed it. */
    var selection by mutableStateOf<WordSelection?>(null)
        private set

    /** The phrase whose panel is open, or `null` when the reader closed it. */
    var phrase by mutableStateOf<PhraseSelection?>(null)
        private set

    /** Whether the last save was refused, so the panel can state it (issue #279). */
    var saveFailed by mutableStateOf(false)
        private set

    /** Opens [selection]'s panel and forgets the last refusal: a new word is a new attempt. */
    fun select(selection: WordSelection) {
        phrase = null
        this.selection = selection
        saveFailed = false
    }

    /** Opens [phrase]'s panel; the word's panel closes, and its save state is not a phrase's. */
    fun selectPhrase(phrase: PhraseSelection) {
        selection = null
        this.phrase = phrase
    }

    /** Closes both panels without writing anything. */
    fun dismiss() {
        selection = null
        phrase = null
    }

    /**
     * Saves the selected word at [level] through the one funnel, remembering
     * [ReadingSession.book] as where it came from, and returns whether the write
     * landed. A refusal is stated by [saveFailed], not thrown (issue #279).
     */
    suspend fun save(level: MasteryLevel): Boolean {
        val chosen = selection ?: return false
        saveFailed = false
        val saved = writer.save(
            key = chosen.tap.token.key,
            surface = chosen.tap.token.surface,
            translation = chosen.result.firstGloss(),
            contextSentence = chosen.tap.contextSentence,
            level = level,
            bookId = session.book.id,
        )
        saveFailed = saved == null && writer.canSave
        return saved != null
    }

    /** Records the page the reader reached, with the blocks its **Resume snippet** is cut from. */
    fun positionChanged(offset: Int) {
        progress.record(ReadingPosition(session.book.id, offset), session.text.blocks)
    }

    /**
     * Declares or undoes the **Finished** fact (issue #200; ADR-0038). A failed
     * write is swallowed like a failed position save: losing one declaration is
     * better than bringing the reader down, and the Library is only refreshed
     * when the write landed.
     */
    suspend fun setFinished(finished: Boolean) {
        runCatching {
            withContext(dispatcher) { books.setFinished(session.book.id, finished) }
        }.onSuccess { onLibraryChanged() }
    }
}
