package app.lekto.integrations.anki

/**
 * One card template of the `Lekto` note type. [ordinal] is the position the
 * provider keeps it at (`models/<id>/templates/<ordinal>`), and [question] and
 * [answer] are the Anki template bodies.
 */
data class AnkiCardTemplate(val ordinal: Int, val name: String, val question: String, val answer: String)

/**
 * The single note type every send uses (issue #344, plate C6): six fields and two
 * templates. One type is global — decks are per reading language — so the
 * driver creates or reuses it once and every note refers to it by [NAME].
 *
 * `Key` has no template: it exists so the duplicate search can find the word
 * without reading a rendered card.
 */
object LektoNoteType {

    /** The note type's name in Anki, and the one an existing type is matched by. */
    const val NAME: String = "Lekto"

    /** The six field values a note carries, in the order the note type declares them. */
    val FIELD_NAMES: List<String> = listOf("Word", "Translation", "Context", "ContextBlank", "Book", "Key")

    /** The two cards, recognition first: their ordinals are the provider's template ordinals. */
    val TEMPLATES: List<AnkiCardTemplate> = listOf(
        AnkiCardTemplate(
            ordinal = 0,
            name = "Reconnaissance",
            question = "{{Word}}",
            answer = """
                |<div class="lekto-translation">{{Translation}}</div>
                |<div class="lekto-context">{{Context}}</div>
                |<div class="lekto-book">{{Book}}</div>
            """.trimMargin(),
        ),
        AnkiCardTemplate(
            ordinal = 1,
            name = "Contexte",
            question = "{{ContextBlank}}",
            answer = """
                |<div class="lekto-word">{{Word}}</div>
                |<div class="lekto-translation">{{Translation}}</div>
                |<div class="lekto-book">{{Book}}</div>
            """.trimMargin(),
        ),
    )
}

/**
 * A note ready for the `Lekto` note type: the six field values, its tags, and the
 * templates the type carries. The values are already HTML-escaped; the only
 * markup they contain is the `<b>` the mapping adds around the word in [context].
 *
 * [fields] is the order [LektoNoteType.FIELD_NAMES] declares, and the driver
 * joins it with AnkiDroid's unit separator to bulk-insert the note.
 */
data class AnkiNote(
    val word: String,
    val translation: String,
    val context: String,
    val contextBlank: String,
    val book: String,
    val key: String,
    val tags: List<String>,
) {

    /** The field values in the note type's order. */
    val fields: List<String> = listOf(word, translation, context, contextBlank, book, key)

    /** The two templates of [LektoNoteType], recognition first. */
    val templates: List<AnkiCardTemplate> = LektoNoteType.TEMPLATES

    /**
     * Whether the note has a context prompt. An empty `ContextBlank` makes Anki
     * create no context card, so the driver must not try to suspend one.
     */
    val hasContextCard: Boolean get() = contextBlank.isNotEmpty()
}
