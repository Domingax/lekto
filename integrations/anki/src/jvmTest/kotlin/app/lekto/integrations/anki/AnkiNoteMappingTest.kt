package app.lekto.integrations.anki

import app.lekto.core.text.WordKey
import app.lekto.core.vocabulary.VocabularyEntry
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The note mapping (issue #344, plate C6): the six field values in order, the
 * context pair's first case-insensitive occurrence, HTML escaping, the key, tags
 * and templates, and the card choice with its context fallback.
 */
class AnkiNoteMappingTest {

    @Test
    fun `the six fields are in the note type's order`() {
        val mapping = noteFor(entry(), BOOK, AnkiTarget("fr"))

        assertEquals(
            listOf(
                "antichambre",
                "anteroom; waiting room",
                "il rencontra dans son <b>antichambre</b> trois jeunes gens",
                "il rencontra dans son [...] trois jeunes gens",
                "Les Trois Mousquetaires",
                "fr:antichambre",
            ),
            mapping.note.fields,
        )
    }

    @Test
    fun `the recognition template asks the word and answers with translation context and book`() {
        val note = noteFor(entry(), BOOK, AnkiTarget("fr")).note
        val recognition = note.templates.first()

        assertEquals(listOf("Word", "Translation", "Context", "ContextBlank", "Book", "Key"), LektoNoteType.FIELD_NAMES)
        assertEquals("Reconnaissance", recognition.name)
        assertEquals(0, recognition.ordinal)
        assertEquals("{{Word}}", recognition.question)
        assertTrue(recognition.answer.contains("{{Translation}}"))
        assertTrue(recognition.answer.contains("{{Context}}"))
        assertTrue(recognition.answer.contains("{{Book}}"))
        assertFalse(recognition.answer.contains("{{Word}}"))
    }

    @Test
    fun `the context template asks the blank and answers with word translation and book`() {
        val note = noteFor(entry(), BOOK, AnkiTarget("fr")).note
        val context = note.templates.last()

        assertEquals("Contexte", context.name)
        assertEquals(1, context.ordinal)
        assertEquals("{{ContextBlank}}", context.question)
        assertTrue(context.answer.contains("{{Word}}"))
        assertTrue(context.answer.contains("{{Translation}}"))
        assertTrue(context.answer.contains("{{Book}}"))
        assertFalse(context.answer.contains("{{Context}}"))
    }

    @Test
    fun `the template bodies stack lines with markup, not literal plus signs`() {
        val answers = LektoNoteType.TEMPLATES.map { template -> template.answer }

        answers.forEach { answer ->
            assertFalse(answer.contains(" + "), "template bodies must not join fields with '+': $answer")
            assertTrue(answer.contains("<div class="), "each line carries its own class: $answer")
        }
    }

    @Test
    fun `a missing translation leaves the field empty`() {
        val mapping = noteFor(entry(translation = null), BOOK, AnkiTarget("fr"))

        assertEquals("", mapping.note.translation)
    }

    @Test
    fun `a missing context leaves both context fields empty`() {
        val mapping = noteFor(entry(context = null), BOOK, AnkiTarget("fr"))

        assertEquals("", mapping.note.context)
        assertEquals("", mapping.note.contextBlank)
        assertFalse(mapping.note.hasContextCard)
    }

    @Test
    fun `a surface absent from the context leaves both context fields empty`() {
        val mapping = noteFor(
            entry(surface = "bonjour", context = "il rencontra dans son antichambre"),
            BOOK,
            AnkiTarget("fr"),
        )

        assertEquals("", mapping.note.context)
        assertEquals("", mapping.note.contextBlank)
    }

    @Test
    fun `the context keeps its own casing and only the first occurrence is marked`() {
        val mapping = noteFor(
            entry(surface = "word", context = "Word word WORD"),
            null,
            AnkiTarget("en"),
        )

        assertEquals("<b>Word</b> word WORD", mapping.note.context)
        assertEquals("[...] word WORD", mapping.note.contextBlank)
    }

    @Test
    fun `html-sensitive text is escaped in every field`() {
        val mapping = noteFor(
            entry(
                surface = "a<b>&\"c'",
                translation = "quote \" apostrophe ' <&>",
                context = "x a<b>&\"c' y",
            ),
            "Tom & \"Jerry\" <1>'s",
            AnkiTarget("fr"),
        )

        assertEquals("a&lt;b&gt;&amp;&quot;c&#39;", mapping.note.word)
        assertEquals("quote &quot; apostrophe &#39; &lt;&amp;&gt;", mapping.note.translation)
        assertEquals("x <b>a&lt;b&gt;&amp;&quot;c&#39;</b> y", mapping.note.context)
        assertEquals("x [...] y", mapping.note.contextBlank)
        assertEquals("Tom &amp; &quot;Jerry&quot; &lt;1&gt;&#39;s", mapping.note.book)
    }

    @Test
    fun `the key is the base language and the entry key`() {
        val note = noteFor(entry(language = "fr"), null, AnkiTarget("fr")).note

        assertEquals("fr:antichambre", note.key)
    }

    @Test
    fun `a null entry language uses the target language`() {
        val note = noteFor(entry(language = null), null, AnkiTarget("fr")).note

        assertEquals("fr:antichambre", note.key)
    }

    @Test
    fun `a regional target folds to its base language`() {
        val note = noteFor(entry(language = "fr"), null, AnkiTarget("fr-CA")).note

        assertEquals("fr:antichambre", note.key)
        assertEquals(listOf("lekto", "lekto::fr"), note.tags)
    }

    @Test
    fun `the tags name Lekto and the base language`() {
        val note = noteFor(entry(), null, AnkiTarget("fr")).note

        assertEquals(listOf("lekto", "lekto::fr"), note.tags)
    }

    @Test
    fun `the deck is the Lekto deck of the language's endonym`() {
        assertEquals("Lekto::Français", AnkiTarget("fr").deckName)
        assertEquals("Lekto::Français", AnkiTarget("fr-CA").deckName)
        assertEquals("Lekto::English", AnkiTarget("en-GB").deckName)
        assertEquals("Lekto::xx", AnkiTarget("xx").deckName)
    }

    @Test
    fun `both cards are kept when the setting asks for both`() {
        val mapping = noteFor(entry(), BOOK, AnkiTarget("fr", AnkiCards.BOTH))

        assertEquals(AnkiCards.BOTH, mapping.cards)
        assertFalse(mapping.fallbackToRecognition)
        assertTrue(mapping.note.hasContextCard)
    }

    @Test
    fun `the recognition setting keeps recognition only`() {
        val mapping = noteFor(entry(), BOOK, AnkiTarget("fr", AnkiCards.RECOGNITION))

        assertEquals(AnkiCards.RECOGNITION, mapping.cards)
        assertFalse(mapping.fallbackToRecognition)
    }

    @Test
    fun `the context setting keeps the context card when it has a prompt`() {
        val mapping = noteFor(entry(), BOOK, AnkiTarget("fr", AnkiCards.CONTEXT))

        assertEquals(AnkiCards.CONTEXT, mapping.cards)
        assertFalse(mapping.fallbackToRecognition)
    }

    @Test
    fun `the context setting falls back to recognition without a context`() {
        val mapping = noteFor(entry(context = null), BOOK, AnkiTarget("fr", AnkiCards.CONTEXT))

        assertEquals(AnkiCards.RECOGNITION, mapping.cards)
        assertTrue(mapping.fallbackToRecognition)
        assertFalse(mapping.note.hasContextCard)
    }

    @Test
    fun `the context setting falls back when the surface is not in the sentence`() {
        val mapping = noteFor(
            entry(surface = "bonjour", context = "il rencontra dans son antichambre"),
            BOOK,
            AnkiTarget("fr", AnkiCards.CONTEXT),
        )

        assertEquals(AnkiCards.RECOGNITION, mapping.cards)
        assertTrue(mapping.fallbackToRecognition)
    }

    private companion object {
        const val BOOK = "Les Trois Mousquetaires"

        fun entry(
            surface: String = "antichambre",
            translation: String? = "anteroom; waiting room",
            context: String? = "il rencontra dans son antichambre trois jeunes gens",
            language: String? = "fr",
        ): VocabularyEntry = VocabularyEntry(
            key = WordKey(language, surface.lowercase()),
            surface = surface,
            translation = translation,
            contextSentence = context,
        )
    }
}
