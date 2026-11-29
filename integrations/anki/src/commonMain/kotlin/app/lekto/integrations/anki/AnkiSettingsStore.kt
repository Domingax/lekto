package app.lekto.integrations.anki

import app.lekto.core.vault.VaultFileSystem
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * The device's Anki preferences (issue #344; ticket #352): which cards a new
 * send creates.
 *
 * It is deliberately small and app-private, like the other device settings
 * (ADR-0023): it is never a **Vault** record, never exported and never synced,
 * because it describes this device's AnkiDroid, not the reader's library. A
 * missing or unreadable document reads as [AnkiCards.BOTH].
 */
@Serializable
data class AnkiSettings(val cards: AnkiCards = AnkiCards.BOTH)

/**
 * The app-private home of the Anki preferences (ticket #352; ADR-0023): the card
 * choice, and nothing about a note already in Anki. A store that cannot decode
 * what it read reports the default rather than throwing, so a corrupt file never
 * blocks the Settings screen.
 */
interface AnkiSettingsStore {

    /** The stored preferences, or the default both-card choice when none is stored. */
    fun load(): AnkiSettings

    /**
     * Replaces the stored preferences and reports whether the write landed. A
     * device whose disk refuses the write keeps the previous document rather
     * than losing it, and the caller keeps the previous choice (ticket #353).
     */
    fun save(settings: AnkiSettings): Boolean
}

/**
 * The platform [AnkiSettingsStore] (ticket #352): the preferences as one JSON
 * document in an app-private byte store, the same write-temp-rename store the
 * vault and the other settings sit on, rooted elsewhere (ADR-0023).
 *
 * A document this version cannot read — corrupt, or written by a future one — is
 * treated as "both cards" rather than a crash: the choice is reversible and the
 * only cost is that the reader picks it again. A write the disk refuses is
 * reported as `false` rather than thrown, so a full disk cannot take the Settings
 * screen down with it (ticket #353).
 */
class JsonAnkiSettingsStore(private val files: VaultFileSystem, private val json: Json = Json) : AnkiSettingsStore {

    override fun load(): AnkiSettings {
        val bytes = files.read(PATH) ?: return AnkiSettings()
        return runCatching { json.decodeFromString<AnkiSettings>(bytes.decodeToString()) }
            .getOrDefault(AnkiSettings())
    }

    override fun save(settings: AnkiSettings): Boolean = runCatching {
        files.writeAtomically(PATH, json.encodeToString(settings).encodeToByteArray())
    }.isSuccess

    companion object {
        /** The single document the store owns, relative to its root. */
        const val PATH: String = "anki-settings.json"
    }
}
