package app.lekto.integrations.anki

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

/**
 * The `Lekto` note type as AnkiConnect sees it (ADR-0067, research §3.2):
 * `findModelsByName` returns fields and templates with their ordinals, so a
 * matching type is reused exactly and a different one is refused. The driver
 * never edits or recreates an existing type — a reader's cards are never
 * rewritten.
 */
internal object LektoModelShape {

    /** Whether [model] has the six fields in order and both templates, ord by ord. */
    fun matches(model: JsonObject): Boolean = fieldsMatch(model) && templatesMatch(model)

    private fun fieldsMatch(model: JsonObject): Boolean {
        val fields = model["flds"] as? JsonArray ?: return false
        val names = fields.map { field -> (field as? JsonObject)?.get("name").stringOrNull() }
        return names.size == LektoNoteType.FIELD_NAMES.size && names == LektoNoteType.FIELD_NAMES
    }

    private fun templatesMatch(model: JsonObject): Boolean {
        val templates = model["tmpls"] as? JsonArray ?: return false
        val byOrdinal = templates.mapNotNull(::templateByOrdinal).toMap()
        return byOrdinal.size == templates.size &&
            templates.size == LektoNoteType.TEMPLATES.size &&
            LektoNoteType.TEMPLATES.all { expected ->
                byOrdinal[expected.ordinal]?.matches(expected) == true
            }
    }

    private fun templateByOrdinal(template: JsonElement): Pair<Int, JsonObject>? =
        (template as? JsonObject)?.let { entry ->
            entry["ord"].intOrNull()?.let { ordinal -> ordinal to entry }
        }

    private fun JsonObject.matches(expected: AnkiCardTemplate): Boolean =
        this["name"].stringOrNull() == expected.name &&
            this["qfmt"].stringOrNull() == expected.question &&
            this["afmt"].stringOrNull() == expected.answer

    /** The `createModel` parameters for the one global note type. */
    fun createParams(): JsonObject = buildJsonObject {
        put("modelName", LektoNoteType.NAME)
        putJsonArray("inOrderFields") {
            LektoNoteType.FIELD_NAMES.forEach { field -> add(JsonPrimitive(field)) }
        }
        putJsonArray("cardTemplates") {
            LektoNoteType.TEMPLATES.forEach { template ->
                addJsonObject {
                    put("Name", template.name)
                    put("Front", template.question)
                    put("Back", template.answer)
                }
            }
        }
    }
}
