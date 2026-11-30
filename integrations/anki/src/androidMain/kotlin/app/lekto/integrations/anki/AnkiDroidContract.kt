package app.lekto.integrations.anki

import android.net.Uri

/**
 * The slice of AnkiDroid's `FlashCardsContract` the bridge uses (ticket #347
 * spike, `docs/research/anki-bridge/spike.md`). The constants are transcribed,
 * not imported: AnkiDroid's contract header permits copying without royalty and
 * the published artifact is an LGPL-3.0 AAR we deliberately do not depend on.
 *
 * Authority `com.ichi2.anki.flashcards` is `CardContentProvider`. Its declared
 * `com.ichi2.anki.provider.spec` must be at least [REQUIRED_PROVIDER_SPEC]:
 * spec 2 (AnkiDroid 2.6+) persists custom note types and bulk-inserts a note
 * into a named deck, which the per-language target needs.
 */
internal object AnkiDroidContract {

    /** The package the provider belongs to; used only to tell "disabled" from "absent". */
    const val PACKAGE: String = "com.ichi2.anki"

    /** The provider authority AnkiDroid enables and disables from its Advanced settings. */
    const val PROVIDER_AUTHORITY: String = "com.ichi2.anki.flashcards"

    /** The provider-spec metadata key on the resolved [`android.content.pm.ProviderInfo`]. */
    const val PROVIDER_SPEC: String = "com.ichi2.anki.provider.spec"

    /** The oldest provider contract this bridge can drive; spec 1 cannot target a deck. */
    const val REQUIRED_PROVIDER_SPEC: Int = 2

    /** AnkiDroid joins a note's fields and a note type's field names with U+001F. */
    const val FIELD_SEPARATOR: String = "\u001f"

    /** `Key` is the sixth field of the `Lekto` note type. */
    const val KEY_FIELD_INDEX: Int = 5

    private val AUTHORITY_URI: Uri = Uri.parse("content://$PROVIDER_AUTHORITY")

    /** `…/decks`: the deck list and the deck insert. */
    object Decks {

        val CONTENT_URI: Uri = Uri.withAppendedPath(AUTHORITY_URI, "decks")
        const val ID: String = "deck_id"
        const val NAME: String = "deck_name"
        val PROJECTION: Array<String> = arrayOf(ID, NAME)
    }

    /** `…/models`: the note-type list and insert, with templates under `models/<id>/templates/<ord>`. */
    object Models {

        val CONTENT_URI: Uri = Uri.withAppendedPath(AUTHORITY_URI, "models")
        const val ID: String = "_id"
        const val NAME: String = "name"
        const val FIELD_NAMES: String = "field_names"
        const val NUM_CARDS: String = "num_cards"
        const val DECK_ID: String = "deck_id"
        const val SORT_FIELD_INDEX: String = "sort_field_index"
        val PROJECTION: Array<String> = arrayOf(ID, NAME, FIELD_NAMES, NUM_CARDS)
    }

    /** The card-template columns the note-type update writes and the compatibility check reads. */
    object Templates {

        const val ID: String = "_id"
        const val MODEL_ID: String = "model_id"
        const val ORD: String = "ord"
        const val NAME: String = "card_template_name"
        const val QUESTION_FORMAT: String = "question_format"
        const val ANSWER_FORMAT: String = "answer_format"

        /** The projection an existing note type's templates are compared on. */
        val PROJECTION: Array<String> = arrayOf(ID, MODEL_ID, ORD, NAME, QUESTION_FORMAT, ANSWER_FORMAT)
    }

    /** `…/notes`: the duplicate browser search, and `notes?deckId=<id>` for the add. */
    object Notes {

        val CONTENT_URI: Uri = Uri.withAppendedPath(AUTHORITY_URI, "notes")
        const val DECK_ID_QUERY_PARAM: String = "deckId"
        const val ID: String = "_id"
        const val MID: String = "mid"
        const val FLDS: String = "flds"
        const val TAGS: String = "tags"

        /** The duplicate search reads the id and the fields back to compare `Key` exactly. */
        val PROJECTION: Array<String> = arrayOf(ID, FLDS)
    }

    /** `…/schedule`: suspending one card of a note. */
    object Schedule {

        val CONTENT_URI: Uri = Uri.withAppendedPath(AUTHORITY_URI, "schedule")
        const val NOTE_ID: String = "note_id"
        const val ORD: String = "ord"
        const val SUSPENDED: String = "suspended"
    }
}
