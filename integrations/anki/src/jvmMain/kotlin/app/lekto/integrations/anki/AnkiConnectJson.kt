package app.lekto.integrations.anki

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive

/**
 * Small readers for AnkiConnect's JSON results. A value of the wrong shape is
 * `null` rather than an exception: the driver turns that into the same typed
 * failure a malformed envelope gets, so a protocol surprise never becomes a
 * reader-facing message.
 */
internal fun JsonElement?.longOrNull(): Long? =
    (this as? JsonPrimitive)?.takeIf { primitive -> !primitive.isString }?.content?.toLongOrNull()

internal fun JsonElement?.intOrNull(): Int? =
    (this as? JsonPrimitive)?.takeIf { primitive -> !primitive.isString }?.content?.toIntOrNull()

internal fun JsonElement?.stringOrNull(): String? = (this as? JsonPrimitive)?.takeIf(JsonPrimitive::isString)?.content
