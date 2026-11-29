package app.lekto.anki

import app.lekto.core.book.Book
import app.lekto.core.book.BookFormat
import app.lekto.core.text.WordKey
import app.lekto.core.vocabulary.VocabularyEntry
import app.lekto.integrations.anki.AnkiCards
import app.lekto.integrations.anki.AnkiFailure
import app.lekto.integrations.anki.AnkiSendResult
import app.lekto.integrations.anki.noteFor
import app.lekto.text.TextKey
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * How a saved word becomes an [app.lekto.integrations.anki.AnkiSendRequest]
 * (issue #344; ticket #350): the target language's fallbacks, the newest book's
 * title, and the typed outcome each send reports. The bridge owns the note's
 * shape; the app owns these three facts.
 */
@Suppress("TooManyFunctions") // One case per fallback and per outcome; splitting hides them.
class AnkiSendTest {

    @Test
    fun `the entrys own language wins`() {
        val library = libraryOf(book("b1", "The Lantern Keeper", "en"))

        val language = library.languageFor(entry(language = "fr", bookIds = listOf("b1")))

        assertEquals("fr", language)
    }

    @Test
    fun `a regional tag is kept for the bridge to fold`() {
        val library = libraryOf(book("b1", "The Lantern Keeper", "en"))

        val language = library.languageFor(entry(language = "fr-CA"))

        assertEquals("fr-CA", language)
    }

    @Test
    fun `an entry with no language takes the newest books`() {
        val library = libraryOf(
            book("b1", "Old", "en"),
            book("b2", "New", "de"),
        )

        val language = library.languageFor(entry(language = null, bookIds = listOf("b1", "b2")))

        assertEquals("de", language)
    }

    @Test
    fun `a deleted newest book falls back to the first reading language`() {
        val library = libraryOf(book("b1", "Old", "en"))

        // b2 is gone: the entry's history still names it, but no earlier book may
        // stand in, so the library's reading-language order decides.
        val language = library.languageFor(entry(language = null, bookIds = listOf("b1", "b2")))

        assertEquals("en", language)
    }

    @Test
    fun `a word with no history and no language is undetermined`() {
        val language = AnkiLibrary.Empty.languageFor(entry(language = null))

        assertEquals("und", language)
    }

    @Test
    fun `the book title is the newest books and a deleted one yields none`() {
        val library = libraryOf(
            book("b1", "Old", "en"),
            book("b2", "The Lantern Keeper", "en"),
        )

        assertEquals(
            "The Lantern Keeper",
            library.sendRequest(entry(language = "en", bookIds = listOf("b1", "b2"))).bookTitle,
        )
        assertNull(library.sendRequest(entry(language = "en", bookIds = listOf("b1", "gone"))).bookTitle)
    }

    @Test
    fun `a request asks for both cards until the setting exists`() {
        val library = libraryOf(book("b1", "The Lantern Keeper", "en"))

        val request = library.sendRequest(entry(language = "en", bookIds = listOf("b1")))

        assertEquals(AnkiCards.BOTH, request.target.cards)
        assertEquals("Lekto::English", request.target.deckName)
    }

    @Test
    fun `the readers own book joins the library the request resolves against`() {
        val library = libraryOf(book("b1", "Old", "de"))
        val session = book("b2", "The Lantern Keeper", "fr")

        val language = library.withBook(session).languageFor(entry(language = null, bookIds = listOf("b2")))

        assertEquals("fr", language)
    }

    @Test
    fun `a request for a word without translation or context sends empty fields`() {
        // The missing-field matrix (issue #344; ticket #353): a bare saved word is
        // still a send, with empty fields and no context card.
        val library = libraryOf(book("b1", "The Lantern Keeper", "en"))
        val bare =
            VocabularyEntry(WordKey("en", "lantern"), "lantern", mastery = app.lekto.core.MasteryLevel.RECOGNIZED)

        val request = library.sendRequest(bare)
        val mapping = noteFor(request.entry, request.bookTitle, request.target)

        assertEquals("", mapping.note.translation)
        assertEquals("", mapping.note.context)
        assertEquals("", mapping.note.contextBlank)
        assertFalse(mapping.note.hasContextCard)
        assertFalse(mapping.fallbackToRecognition, "both cards is still both; Anki simply has no context card")
    }

    @Test
    fun `a surface absent from the saved context sends empty context fields`() {
        val library = libraryOf(book("b1", "The Lantern Keeper", "en"))
        val bare = VocabularyEntry(
            WordKey("en", "lantern"),
            "lantern",
            contextSentence = "the keeper lit a lamp",
            mastery = app.lekto.core.MasteryLevel.RECOGNIZED,
        )

        val mapping = noteFor(bare, library.sendRequest(bare).bookTitle, library.sendRequest(bare).target)

        assertEquals("", mapping.note.context)
        assertEquals("", mapping.note.contextBlank)
        assertFalse(mapping.note.hasContextCard)
    }

    @Test
    fun `the context setting without a context falls back and says so`() {
        val library = libraryOf(book("b1", "The Lantern Keeper", "en"))
        val bare =
            VocabularyEntry(WordKey("en", "lantern"), "lantern", mastery = app.lekto.core.MasteryLevel.RECOGNIZED)

        val request = library.sendRequest(bare, AnkiCards.CONTEXT)
        val mapping = noteFor(request.entry, request.bookTitle, request.target)

        assertEquals(AnkiCards.RECOGNITION, mapping.cards)
        assertTrue(mapping.fallbackToRecognition)
        assertEquals(AnkiFeedback.FALLBACK, AnkiFeedback.of(AnkiSendResult.Added(true, false, true)))
    }

    @Test
    fun `every send outcome maps to one localised line`() {
        assertEquals(AnkiFeedback.SENT, AnkiFeedback.of(AnkiSendResult.Added(true, true, false)))
        assertEquals(AnkiFeedback.FALLBACK, AnkiFeedback.of(AnkiSendResult.Added(true, false, true)))
        assertEquals(AnkiFeedback.ALREADY_THERE, AnkiFeedback.of(AnkiSendResult.AlreadyThere))

        AnkiFailure.entries.forEach { failure ->
            assertNotNull(AnkiFeedback.of(AnkiSendResult.Failed(failure)), "no line for $failure")
        }
        assertEquals(AnkiFeedback.FAILED_UNAVAILABLE, AnkiFeedback.of(AnkiSendResult.Failed(AnkiFailure.UNAVAILABLE)))
        assertEquals(
            AnkiFeedback.FAILED_UNAVAILABLE,
            AnkiFeedback.of(AnkiSendResult.Failed(AnkiFailure.BRIDGE_DISABLED)),
        )
        assertEquals(
            AnkiFeedback.FAILED_PERMISSION,
            AnkiFeedback.of(AnkiSendResult.Failed(AnkiFailure.PERMISSION_DENIED)),
        )
        assertEquals(
            AnkiFeedback.FAILED_INCOMPATIBLE,
            AnkiFeedback.of(AnkiSendResult.Failed(AnkiFailure.INCOMPATIBLE_NOTE_TYPE)),
        )
        assertEquals(AnkiFeedback.FAILED, AnkiFeedback.of(AnkiSendResult.Failed(AnkiFailure.FAILED)))
    }

    @Test
    fun `the failure lines are distinct and only failures are marked`() {
        val failures = AnkiFeedback.entries.filter { feedback -> feedback.failed }

        assertEquals(failures.size, failures.map(AnkiFeedback::key).distinct().size)
        assertTrue(
            failures.none { feedback ->
                feedback in
                    setOf(AnkiFeedback.SENT, AnkiFeedback.ALREADY_THERE, AnkiFeedback.FALLBACK)
            },
        )
        assertEquals(TextKey.ANKI_SENT, AnkiFeedback.SENT.key)
    }

    private fun libraryOf(vararg books: Book): AnkiLibrary = AnkiLibrary.of(books.toList())

    private fun book(id: String, title: String, language: String?): Book = Book(
        id = id,
        title = title,
        language = language,
        format = BookFormat.EPUB,
        fileName = "$id.epub",
    )

    private fun entry(language: String?, bookIds: List<String> = emptyList()): VocabularyEntry = VocabularyEntry(
        key = WordKey(language, "lantern"),
        surface = "lantern",
        translation = "lanterne",
        mastery = app.lekto.core.MasteryLevel.RECOGNIZED,
        bookIds = bookIds,
    )
}
