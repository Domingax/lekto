package app.lekto.anki

import app.lekto.core.book.Book
import app.lekto.core.language.readingLanguagesOf
import app.lekto.core.text.baseLanguage
import app.lekto.core.vocabulary.VocabularyEntry
import app.lekto.integrations.anki.AnkiCards
import app.lekto.integrations.anki.AnkiSendRequest
import app.lekto.integrations.anki.AnkiTarget
import app.lekto.integrations.anki.mostRecentBookTitle

/**
 * The library facts a send resolves against (ticket #350): every book by id, so
 * the note's `Book` field and its fallback language can be read without touching
 * the vault again, and the **Reading language** order the app already derives for
 * Settings and Languages.
 *
 * [books] misses a book the reader deleted, which is why [languageFor] treats a
 * missing newest book as "no language" rather than looking further back.
 */
data class AnkiLibrary(val books: Map<String, Book> = emptyMap(), val readingLanguages: List<String> = emptyList()) {

    /** The library facts for [books], with the reading languages in the app's own order. */
    companion object {

        fun of(books: List<Book>): AnkiLibrary = AnkiLibrary(
            books = books.associateBy(Book::id),
            readingLanguages = readingLanguagesOf(books),
        )

        /** No library at all, so a test or a build without one still resolves a request. */
        val Empty: AnkiLibrary = AnkiLibrary()
    }

    /**
     * The same facts with the reader's open book added. The library state can lag
     * behind the session — a book opened before its listing refreshed — so the
     * reader hands its own book in rather than relying on the map alone.
     */
    fun withBook(book: Book): AnkiLibrary {
        val language = book.language?.let(::baseLanguage)?.takeIf { it.isNotBlank() }
        return copy(
            books = books + (book.id to book),
            readingLanguages = if (language == null || language in readingLanguages) {
                readingLanguages
            } else {
                readingLanguages + language
            },
        )
    }
}

/**
 * The **Reading language** a word is sent as (ticket #350): its own recorded
 * language when the save kept one; otherwise the language of the newest book it
 * came from; otherwise the first reading language in the library; otherwise
 * `und`, the ISO tag for an undetermined language, so a send never fails because
 * the history is incomplete.
 *
 * A regional tag is kept as recorded — the bridge folds it to its base when it
 * names the deck, the tag and the `Key`, so `fr-CA` and `fr` share one note.
 */
fun AnkiLibrary.languageFor(entry: VocabularyEntry): String = entry.key.language?.takeIf { it.isNotBlank() }
    ?: entry.bookIds.lastOrNull()?.let { id -> books[id]?.language }?.takeIf { it.isNotBlank() }
    ?: readingLanguages.firstOrNull { it.isNotBlank() }
    ?: UNDETERMINED_LANGUAGE

/**
 * The request the app hands the bridge for one **stored** entry (ticket #350):
 * the word, the title of the newest book it was saved from, and the language's
 * deck. [cards] is the card choice in force when the send is built (ticket
 * #352), so a new send follows the Settings screen while a note already in Anki
 * is never touched.
 *
 * The caller must pass `mastery.entryFor(key)`, never a list row's derived
 * translation: a send reads the Vault's own record.
 */
fun AnkiLibrary.sendRequest(entry: VocabularyEntry, cards: AnkiCards = AnkiCards.BOTH): AnkiSendRequest =
    AnkiSendRequest(
        entry = entry,
        bookTitle = mostRecentBookTitle(entry.bookIds) { id -> books[id]?.title },
        target = AnkiTarget(language = languageFor(entry), cards = cards),
    )

/** The tag an unrecorded language falls back to, so the deck and the note still have a name. */
private const val UNDETERMINED_LANGUAGE = "und"
