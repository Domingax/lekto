package app.lekto.core.offline

import app.lekto.core.vault.VaultFileSystem
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * The app-private record of whether the last **Offline translator** run finished
 * (issue #372). The model is written before it is loaded and cleared when the run
 * reaches a typed outcome or the reader leaves the book, so a process the system
 * kills under memory pressure leaves the flag set. The next reader open reports
 * it as the memory state instead of trying the same load again with no
 * explanation.
 *
 * It is deliberately **not** a **Vault** record: it describes this device's last
 * run, so it never travels in an export or a sync payload.
 */
interface OfflineRunMarker {

    /** Records that a model load or a translation is in flight and did not finish yet. */
    fun markUnclean()

    /** Records that the run finished and nothing was left behind. */
    fun clear()

    /** Whether the previous run did not finish cleanly. */
    fun isUnclean(): Boolean
}

/**
 * The platform [OfflineRunMarker] (ADR-0023's pattern): one JSON document in the
 * same app-private root as the engine choice. A document this version cannot
 * read — corrupt, or written by a future one — reads as a clean run, never as a
 * crash.
 */
class JsonOfflineRunMarker(private val files: VaultFileSystem, private val json: Json = Json) : OfflineRunMarker {

    override fun markUnclean() {
        files.writeAtomically(PATH, json.encodeToString(OfflineRunRecord(clean = false)).encodeToByteArray())
    }

    override fun clear() {
        files.delete(PATH)
    }

    override fun isUnclean(): Boolean = read()?.clean == false

    private fun read(): OfflineRunRecord? {
        val bytes = files.read(PATH) ?: return null
        return runCatching { json.decodeFromString<OfflineRunRecord>(bytes.decodeToString()) }.getOrNull()
    }

    companion object {
        /** The single document the marker owns, relative to its root. */
        const val PATH: String = "offline-run.json"
    }
}

/** The stored fact: [clean] is false from the moment a model run starts until it ends well. */
@Serializable
private data class OfflineRunRecord(val clean: Boolean = true)
