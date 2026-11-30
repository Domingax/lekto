package app.lekto.anki

import app.lekto.core.MasteryLevel
import app.lekto.core.book.Book
import app.lekto.core.book.BookFormat
import app.lekto.core.text.WordKey
import app.lekto.core.vocabulary.VocabularyEntry
import app.lekto.integrations.anki.AnkiCards
import app.lekto.integrations.anki.AnkiSendResult
import app.lekto.integrations.anki.noteFor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * How a saved word resolves to an [app.lekto.integrations.anki.AnkiSendRequest]
 * (issue #344; ticket #350): the target language's fallbacks, the newest book's
 * title, and the mapping a request reaches. The bridge owns the note's shape; the
 * app owns these facts.
 */
@Suppress("TooManyFunctions") // One case per fallback; splitting hides them.
class AnkiLibraryTest {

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
        val bare = VocabularyEntry(WordKey("en", "lantern"), "lantern", mastery = MasteryLevel.RECOGNIZED)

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
            mastery = MasteryLevel.RECOGNIZED,
        )

        val mapping = noteFor(bare, library.sendRequest(bare).bookTitle, library.sendRequest(bare).target)

        assertEquals("", mapping.note.context)
        assertEquals("", mapping.note.contextBlank)
        assertFalse(mapping.note.hasContextCard)
    }

    @Test
    fun `the context setting without a context falls back and says so`() {
        val library = libraryOf(book("b1", "The Lantern Keeper", "en"))
        val bare = VocabularyEntry(WordKey("en", "lantern"), "lantern", mastery = MasteryLevel.RECOGNIZED)

        val request = library.sendRequest(bare, AnkiCards.CONTEXT)
        val mapping = noteFor(request.entry, request.bookTitle, request.target)

        assertEquals(AnkiCards.RECOGNITION, mapping.cards)
        assertTrue(mapping.fallbackToRecognition)
        assertEquals(
            AnkiFeedback.FALLBACK,
            AnkiFeedback.of(AnkiSendResult.Added(true, false, true)),
        )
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
        mastery = MasteryLevel.RECOGNIZED,
        bookIds = bookIds,
    )
}
