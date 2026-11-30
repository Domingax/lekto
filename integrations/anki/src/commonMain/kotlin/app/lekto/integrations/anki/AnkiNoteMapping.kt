package app.lekto.integrations.anki

import app.lekto.core.text.baseLanguage
import app.lekto.core.vocabulary.VocabularyEntry

/**
 * A note and the card choice it resolves to: what the driver needs to add the
 * note and to keep only the cards the setting asked for.
 *
 * [cards] is the choice **after** the context fallback, so it never says
 * [AnkiCards.CONTEXT] for a note without a context prompt. [fallbackToRecognition]
 * is the part the user is told about ("Contexte" silently becomes recognition);
 * the driver only reads [cards] and [AnkiNote.hasContextCard].
 */
data class AnkiNoteMapping(val note: AnkiNote, val cards: AnkiCards, val fallbackToRecognition: Boolean)

/**
 * The pure mapping at the heart of the bridge (issue #344): one saved
 * **Vocabulary entry**, the book it came from and the target become the note
 * fields documented in plate C6.
 *
 * Rules:
 * - `Word` is the entry's surface form, escaped.
 * - `Translation`, `Book` are the entry's translation and the resolved book
 *   title, or empty, escaped.
 * - `Context` wraps the **first case-insensitive** occurrence of the surface in
 *   the sentence in `<b>`; `ContextBlank` replaces that same occurrence with
 *   `[...]`. Both are empty when there is no sentence or the surface is absent,
 *   and both keep the sentence's own casing. Every escaped segment is escaped
 *   before the `<b>` tags are added, so the tags are the only markup.
 * - `Key` is `<base language>:<WordKey.key>`, so a regional tag and its base
 *   share one duplicate key.
 * - Tags are `lekto` and `lekto::<base language>`.
 *
 * The note's language comes from [AnkiTarget.language], not from
 * `entry.key.language`: the app resolves a missing entry language to the current
 * reading language before calling, so an entry saved before languages were
 * recorded still lands in the right deck with a usable key.
 */
fun noteFor(entry: VocabularyEntry, bookTitle: String?, target: AnkiTarget): AnkiNoteMapping {
    val language = baseLanguage(target.language)
    val (context, contextBlank) = contextFields(entry.surface, entry.contextSentence)
    val note = AnkiNote(
        word = escapeHtml(entry.surface),
        translation = escapeHtml(entry.translation.orEmpty()),
        context = context,
        contextBlank = contextBlank,
        book = escapeHtml(bookTitle.orEmpty()),
        key = escapeHtml("$language:${entry.key.key}"),
        tags = listOf(LEKTO_TAG, "$LEKTO_TAG::$language"),
    )
    val fallbackToRecognition = target.cards == AnkiCards.CONTEXT && !note.hasContextCard
    return AnkiNoteMapping(
        note = note,
        cards = if (fallbackToRecognition) AnkiCards.RECOGNITION else target.cards,
        fallbackToRecognition = fallbackToRecognition,
    )
}

/**
 * The `Context` and `ContextBlank` pair for [surface] in [sentence]. Both are
 * empty when the sentence is missing or the surface does not occur in it — the
 * trigger for "no context card" and the recognition fallback.
 */
private fun contextFields(surface: String, sentence: String?): Pair<String, String> {
    val text = sentence.orEmpty()
    val start = if (text.isEmpty() || surface.isEmpty()) -1 else text.indexOf(surface, ignoreCase = true)
    return if (start < 0) {
        EMPTY_CONTEXT to EMPTY_CONTEXT
    } else {
        val end = start + surface.length
        val before = escapeHtml(text.substring(0, start))
        val after = escapeHtml(text.substring(end))
        val found = escapeHtml(text.substring(start, end))
        (before + "<b>" + found + "</b>" + after) to (before + BLANK + after)
    }
}

/**
 * Escapes the five characters that would otherwise be read as markup, `&` first
 * so the entities it produces are not escaped again.
 *
 * Anki stores every field as HTML, so this is applied to each field value
 * before any `<b>` wrapper: the wrapper is the only markup a note carries.
 */
internal fun escapeHtml(value: String): String = buildString(value.length) {
    for (character in value) {
        when (character) {
            '&' -> append("&amp;")
            '<' -> append("&lt;")
            '>' -> append("&gt;")
            '"' -> append("&quot;")
            '\'' -> append("&#39;")
            else -> append(character)
        }
    }
}

private const val LEKTO_TAG = "lekto"

/** What the context card's front asks the reader to recall. */
private const val BLANK = "[...]"

private const val EMPTY_CONTEXT = ""
