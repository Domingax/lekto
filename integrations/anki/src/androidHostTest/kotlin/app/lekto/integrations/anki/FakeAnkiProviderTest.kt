/*
 * Fixture for the Android bridge tests — `FakeAnkiProvider`, not a test.
 * The file name ends in `Test.kt` because the architecture suite requires every
 * file in a test source set to; it contains no `@Test` method.
 *
 * This adapts the throwaway #347 fake from
 * `app/src/androidUnitTest/kotlin/app/lekto/anki/FakeAnkiProviderTest.kt` and
 * keeps its shape: Robolectric registers the provider under AnkiDroid's real
 * authority, and every call is recorded so the bridge's exact URIs, projections
 * and `ContentValues` can be asserted. It is test-only code, never shipped.
 *
 * The fake is deliberately permissive where the real provider is defensive: it
 * models decks, note types, notes and suspension, but not permissions. A test
 * that needs a provider failure sets [FakeAnkiProvider.bulkInsertFailure].
 */
package app.lekto.integrations.anki

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.ProviderInfo
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.Bundle
import org.robolectric.Shadows.shadowOf

internal const val ANKI_PACKAGE = "com.ichi2.anki"
internal const val ANKI_AUTHORITY = "com.ichi2.anki.flashcards"
internal const val ANKI_AUTHORITY_URI = "content://$ANKI_AUTHORITY"
internal const val PROVIDER_SPEC_META_DATA = "com.ichi2.anki.provider.spec"
internal const val UNIT_SEPARATOR = "\u001f"
internal const val KEY_FIELD_INDEX = 5
internal const val FRENCH_DECK = "Lekto::Français"
internal const val SPANISH_DECK = "Lekto::Español"
internal const val LEKTO_NOTE_TYPE = "Lekto"

/** One provider call, recorded so a test can assert the request shape. */
internal data class ProviderCall(
    val operation: String,
    val uri: String,
    val values: Map<String, Any?> = emptyMap(),
    val selection: String? = null,
    val projection: List<String>? = null,
)

/** A template body a test seeds onto an existing note type. */
internal data class SeededTemplate(val name: String, val question: String, val answer: String)

/**
 * An in-memory stand-in for AnkiDroid's `CardContentProvider`, behind the real
 * authority. It implements the subset the bridge uses and mirrors libanki where
 * the client depends on it: the duplicate search is a case-insensitive substring
 * match, and a note lands in the deck named by the `deckId` query parameter.
 */
@Suppress("TooManyFunctions") // A test double of a wide provider seam; its methods are the provider's.
internal class FakeAnkiProvider : ContentProvider() {

    val calls = mutableListOf<ProviderCall>()

    /** When set, a note bulk insert throws it, simulating a rejected write. */
    var bulkInsertFailure: RuntimeException? = null

    private val decks = linkedMapOf<Long, String>()
    private val models = linkedMapOf<Long, FakeModel>()
    private val notes = linkedMapOf<Long, FakeNote>()
    private var nextId = 1L

    override fun onCreate(): Boolean = true

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? {
        calls += ProviderCall("query", uri.toString(), selection = selection, projection = projection?.toList())
        val columns = projection?.toList()
        return when (uri.pathSegments.firstOrNull()) {
            "decks" -> decksCursor(columns)

            "models" -> if (uri.pathSegments.getOrNull(2) == "templates") {
                templatesCursor(uri, columns)
            } else {
                modelsCursor(columns)
            }

            "notes" -> notesCursor(uri, columns, selection)

            else -> null
        }
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? {
        calls += ProviderCall("insert", uri.toString(), values = values.toMap())
        val required = requireNotNull(values) { "an insert without values is meaningless" }
        return when (uri.pathSegments.firstOrNull()) {
            "decks" -> Uri.withAppendedPath(uri, createDeck(required.deckName()).toString())
            "models" -> Uri.withAppendedPath(uri, createModel(required).toString())
            else -> throw UnsupportedOperationException("the fake only inserts decks and models: $uri")
        }
    }

    override fun bulkInsert(uri: Uri, values: Array<out ContentValues>): Int {
        calls += ProviderCall("bulkInsert", uri.toString(), values = values.firstOrNull().toMap())
        require(uri.pathSegments.firstOrNull() == "notes") { "the fake only bulk-inserts notes: $uri" }
        bulkInsertFailure?.let { throw it }
        val deckId = requireNotNull(uri.getQueryParameter(NoteColumns.DECK_ID_QUERY_PARAM)?.toLongOrNull()) {
            "$uri must carry a deck id, or the note lands in the note type's default deck"
        }
        values.forEach { createNote(deckId, it) }
        return values.size
    }

    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int {
        calls += ProviderCall("update", uri.toString(), values = values.toMap())
        val required = requireNotNull(values) { "an update without values is meaningless" }
        val segments = uri.pathSegments
        return when {
            segments.firstOrNull() == "schedule" -> suspendCard(required)

            segments.firstOrNull() == "models" && segments.getOrNull(
                2,
            ) == "templates" -> updateTemplate(segments, required)

            else -> throw UnsupportedOperationException("the fake does not implement update on $uri")
        }
    }

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int =
        throw UnsupportedOperationException("the bridge never deletes: $uri")

    override fun getType(uri: Uri): String? = null

    /** Seeds a deck without recording a provider call. */
    fun addDeck(name: String): Long = createDeck(name)

    /** Seeds a note type without recording a provider call. */
    fun addModel(
        name: String,
        fieldNames: List<String>,
        cardCount: Int,
        templates: List<SeededTemplate> = List(cardCount) { SeededTemplate("", "", "") },
    ): Long = createModel(name, fieldNames, cardCount, templates)

    /** Seeds a note without recording a provider call, as if Anki already held it. */
    fun addNote(deckId: Long, modelId: Long, fields: List<String>, tags: List<String> = emptyList()): Long {
        val id = nextId++
        notes[id] = FakeNote(id, modelId, deckId, fields, tags.toMutableList())
        return id
    }

    /** Moves a note to another deck, as a user reorganising Anki would. */
    fun moveNote(noteId: Long, deckId: Long) {
        requireNotNull(notes[noteId]) { "unknown note $noteId" }.deckId = deckId
    }

    fun deckId(name: String): Long? = decks.entries.firstOrNull { it.value == name }?.key

    fun modelId(name: String): Long? = models.values.firstOrNull { it.name == name }?.id

    val deckNames: List<String> get() = decks.values.toList()

    val modelNames: List<String> get() = models.values.map { it.name }

    val noteCount: Int get() = notes.size

    fun notesInDeck(name: String): List<List<String>> {
        val deckId = deckId(name) ?: return emptyList()
        return notes.values.filter { it.deckId == deckId }.map { it.fields }
    }

    fun noteIdsInDeck(name: String): List<Long> {
        val deckId = deckId(name) ?: return emptyList()
        return notes.values.filter { it.deckId == deckId }.map { it.id }
    }

    fun suspendedOrds(noteId: Long): List<Int> = notes[noteId]?.suspendedOrds?.sorted().orEmpty()

    private fun createDeck(name: String): Long {
        require(decks.values.none { it == name }) { "the deck $name already exists" }
        val id = nextId++
        decks[id] = name
        return id
    }

    private fun createModel(
        name: String,
        fieldNames: List<String>,
        cardCount: Int,
        templates: List<SeededTemplate> = List(cardCount) { SeededTemplate("", "", "") },
    ): Long {
        require(templates.size == cardCount) { "a note type needs one template per card" }
        val id = nextId++
        models[id] = FakeModel(
            id,
            name,
            fieldNames,
            templates.mapTo(mutableListOf()) { template ->
                FakeTemplate(template.name, template.question, template.answer)
            },
        )
        return id
    }

    private fun createModel(values: ContentValues): Long {
        val name = requireNotNull(values.getAsString(ModelColumns.NAME)) { "a note type needs a name" }
        val fieldNames = requireNotNull(values.getAsString(ModelColumns.FIELD_NAMES)) { "a note type needs fields" }
            .split(UNIT_SEPARATOR)
        val cardCount = requireNotNull(values.getAsInteger(ModelColumns.NUM_CARDS)) { "a note type needs a card count" }
        return createModel(name, fieldNames, cardCount)
    }

    private fun createNote(deckId: Long, values: ContentValues) {
        val id = nextId++
        notes[id] = FakeNote(
            id = id,
            modelId = requireNotNull(values.getAsLong(NoteColumns.MID)),
            deckId = deckId,
            fields = requireNotNull(values.getAsString(NoteColumns.FLDS)).split(UNIT_SEPARATOR),
            tags = requireNotNull(values.getAsString(NoteColumns.TAGS)).split(" ").filter { it.isNotBlank() }
                .toMutableList(),
        )
    }

    private fun updateTemplate(segments: List<String>, values: ContentValues): Int {
        require(!values.containsKey("mid") && !values.containsKey("ord")) {
            "the provider rejects updates to mid or ord"
        }
        val model = requireNotNull(models[segments[1].toLongOrNull()]) { "unknown note type ${segments[1]}" }
        val ord = requireNotNull(segments.getOrNull(3)?.toIntOrNull()) { "the template URI carries no ord" }
        require(ord in model.templates.indices) { "note type ${model.id} has no template $ord" }
        model.templates[ord] = FakeTemplate(
            name = values.getAsString(TemplateColumns.NAME).orEmpty(),
            question = values.getAsString(TemplateColumns.QUESTION_FORMAT).orEmpty(),
            answer = values.getAsString(TemplateColumns.ANSWER_FORMAT).orEmpty(),
        )
        return 1
    }

    private fun suspendCard(values: ContentValues): Int {
        val noteId = requireNotNull(values.getAsLong(ReviewInfoColumns.NOTE_ID)) { "suspension needs a note id" }
        val note = requireNotNull(notes[noteId]) { "unknown note $noteId" }
        if (values.getAsInteger(ReviewInfoColumns.SUSPEND) == 1) {
            note.suspendedOrds += requireNotNull(values.getAsInteger(ReviewInfoColumns.CARD_ORD)) {
                "suspension needs a card ord"
            }
        }
        return 1
    }

    private fun decksCursor(columns: List<String>?): Cursor {
        val projection = columns ?: DeckColumns.PROJECTION.toList()
        val cursor = MatrixCursor(projection.toTypedArray())
        decks.forEach { (id, name) -> cursor.addRow(projection.map { deckValue(id, name, it) }) }
        return cursor
    }

    private fun deckValue(id: Long, name: String, column: String): Any? = when (column) {
        DeckColumns.DECK_ID -> id
        DeckColumns.DECK_NAME -> name
        else -> null
    }

    private fun modelsCursor(columns: List<String>?): Cursor {
        val projection = columns ?: ModelColumns.PROJECTION.toList()
        val cursor = MatrixCursor(projection.toTypedArray())
        models.values.forEach { model -> cursor.addRow(projection.map { model.value(it) }) }
        return cursor
    }

    private fun templatesCursor(uri: Uri, columns: List<String>?): Cursor? {
        val model = uri.pathSegments.getOrNull(1)?.toLongOrNull()?.let { id -> models[id] } ?: return null
        val projection = columns ?: TemplateColumns.PROJECTION.toList()
        val cursor = MatrixCursor(projection.toTypedArray())
        model.templates.forEachIndexed { ordinal, template ->
            cursor.addRow(
                projection.map { column -> templateValue(model.id, ordinal, template, column) },
            )
        }
        return cursor
    }

    private fun templateValue(modelId: Long, ordinal: Int, template: FakeTemplate, column: String): Any? =
        when (column) {
            TemplateColumns.ID -> ordinal + 1L
            TemplateColumns.MODEL_ID -> modelId
            TemplateColumns.ORD -> ordinal
            TemplateColumns.NAME -> template.name
            TemplateColumns.QUESTION_FORMAT -> template.question
            TemplateColumns.ANSWER_FORMAT -> template.answer
            else -> null
        }

    private fun notesCursor(uri: Uri, columns: List<String>?, selection: String?): Cursor? {
        val projection = columns ?: NoteColumns.PROJECTION.toList()
        val matched = if (uri.pathSegments.size > 1) {
            singleNote(uri.pathSegments[1], selection)
        } else {
            notes.values.filter { matches(it, selection) }
        }
        if (matched.isEmpty()) return null
        val cursor = MatrixCursor(projection.toTypedArray())
        matched.forEach { note -> cursor.addRow(projection.map { note.value(it) }) }
        return cursor
    }

    private fun singleNote(idSegment: String, selection: String?): List<FakeNote> {
        val note = notes[idSegment.toLongOrNull()] ?: return emptyList()
        return if (matches(note, selection)) listOf(note) else emptyList()
    }

    private fun matches(note: FakeNote, selection: String?): Boolean {
        val terms = QUOTED_TERM.findAll(selection.orEmpty()).associate { it.groupValues[1] to it.groupValues[2] }
        val deckName = decks[note.deckId] ?: return false
        val key = note.fields.getOrNull(KEY_FIELD_INDEX).orEmpty()
        val deckMatches = terms["deck"]?.let { deckName.equals(it.unescape(), ignoreCase = true) } ?: true
        val keyMatches = terms["Key"]?.let { key.contains(it.unescape(), ignoreCase = true) } ?: true
        return deckMatches && keyMatches
    }

    private data class FakeModel(
        val id: Long,
        val name: String,
        val fields: List<String>,
        val templates: MutableList<FakeTemplate>,
    ) {
        fun value(column: String): Any? = when (column) {
            ModelColumns.ID -> id
            ModelColumns.NAME -> name
            ModelColumns.FIELD_NAMES -> fields.joinToString(UNIT_SEPARATOR)
            ModelColumns.NUM_CARDS -> templates.size
            else -> null
        }
    }

    private data class FakeTemplate(val name: String, val question: String, val answer: String)

    private data class FakeNote(
        val id: Long,
        val modelId: Long,
        var deckId: Long,
        val fields: List<String>,
        val tags: MutableList<String>,
        val suspendedOrds: MutableSet<Int> = mutableSetOf(),
    ) {
        fun value(column: String): Any? = when (column) {
            NoteColumns.ID -> id
            NoteColumns.MID -> modelId
            NoteColumns.FLDS -> fields.joinToString(UNIT_SEPARATOR)
            NoteColumns.TAGS -> tags.joinToString(" ")
            else -> null
        }
    }

    private companion object {
        val QUOTED_TERM = Regex("""(\w+):"((?:[^"\\]|\\.)*)"""")
    }
}

/** The subset of `FlashCardsContract` the fake models. */
internal object NoteColumns {
    const val DECK_ID_QUERY_PARAM = "deckId"
    const val ID = "_id"
    const val MID = "mid"
    const val TAGS = "tags"
    const val FLDS = "flds"
    val PROJECTION = arrayOf(ID, MID, FLDS, TAGS)
}

internal object ModelColumns {
    const val ID = "_id"
    const val NAME = "name"
    const val FIELD_NAMES = "field_names"
    const val NUM_CARDS = "num_cards"
    val PROJECTION = arrayOf(ID, NAME, FIELD_NAMES, NUM_CARDS)
}

internal object TemplateColumns {
    const val ID = "_id"
    const val MODEL_ID = "model_id"
    const val ORD = "ord"
    const val NAME = "card_template_name"
    const val QUESTION_FORMAT = "question_format"
    const val ANSWER_FORMAT = "answer_format"
    val PROJECTION = arrayOf(ID, MODEL_ID, ORD, NAME, QUESTION_FORMAT, ANSWER_FORMAT)
}

internal object DeckColumns {
    const val DECK_ID = "deck_id"
    const val DECK_NAME = "deck_name"
    val PROJECTION = arrayOf(DECK_ID, DECK_NAME)
}

internal object ReviewInfoColumns {
    const val NOTE_ID = "note_id"
    const val CARD_ORD = "ord"
    const val SUSPEND = "suspended"
}

/**
 * Registers the fake provider with AnkiDroid's authority **and** a package
 * manager entry advertising [spec], so the driver's availability check sees what
 * a real AnkiDroid advertises.
 */
internal fun installAnkiProvider(context: Context, spec: Int = 2) {
    val info = ProviderInfo().apply {
        authority = ANKI_AUTHORITY
        name = FakeAnkiProvider::class.java.name
        packageName = ANKI_PACKAGE
        metaData = Bundle().apply { putInt(PROVIDER_SPEC_META_DATA, spec) }
    }
    shadowOf(context.packageManager).addOrUpdateProvider(info)
}

/** Installs AnkiDroid's package without its provider, i.e. with its API disabled. */
internal fun installAnkiDroidPackage(context: Context) {
    shadowOf(context.packageManager).installPackage(PackageInfo().apply { packageName = ANKI_PACKAGE })
}

private fun ContentValues?.toMap(): Map<String, Any?> =
    this?.valueSet()?.associate { (key, value) -> key to value }.orEmpty()

private fun ContentValues.deckName(): String = requireNotNull(getAsString(DeckColumns.DECK_NAME)) {
    "a deck needs a name"
}

private fun String.unescape(): String = replace("\\\"", "\"").replace("\\\\", "\\")
