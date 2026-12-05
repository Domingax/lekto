package app.lekto.core.document

import app.lekto.core.vault.VaultFileSystem
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json

/**
 * One **App-private document** (CONTEXT.md; ADR-0061): the device-local state
 * that is neither a **Vault** record nor a **Derived asset**, written as one JSON
 * file over the same byte seam as the vault (ADR-0003, ADR-0010).
 *
 * The document owns the read, the decode, the fallback and the atomic write, so a
 * store is a path, a serializer and a default. A store whose wire shape differs
 * from its domain type keeps that mapping, and a store whose save reports a
 * refusal keeps that policy; a nullable document passes a nullable serializer and
 * `null` as its default. [read] answers [default] when the file is absent,
 * corrupt, or written in a shape this build cannot read (the policy ADR-0023
 * established); [write] leaves a refused write to the caller, which reports it or
 * lets it propagate. [delete] removes the document, and removing an absent one is
 * not an error.
 *
 * The instance is safe to share: [Json] is immutable and [VaultFileSystem] is the
 * documented thread-safe seam.
 *
 * The [Json] is strict on purpose. A document records choices, not defaults, and
 * a shape this build cannot fully read degrades to [default] rather than being
 * partially interpreted; tolerating additive fields is a separate decision
 * (issue #396).
 */
class JsonDocument<T>(
    private val files: VaultFileSystem,
    private val path: String,
    private val serializer: KSerializer<T>,
    private val default: T,
) {

    /** The decoded document, or [default] when it is absent or unreadable. */
    fun read(): T {
        val bytes = files.read(path) ?: return default
        return runCatching { json.decodeFromString(serializer, bytes.decodeToString()) }
            .getOrDefault(default)
    }

    /** Replaces the document with [value]; a refused write propagates. */
    fun write(value: T) {
        files.writeAtomically(path, json.encodeToString(serializer, value).encodeToByteArray())
    }

    /** Removes the document; removing an absent document is not an error. */
    fun delete() {
        files.delete(path)
    }

    private companion object {
        /** One strict instance for every document (ADR-0061). */
        private val json: Json = Json
    }
}
