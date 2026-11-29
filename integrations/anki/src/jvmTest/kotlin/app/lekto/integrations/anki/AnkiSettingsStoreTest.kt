package app.lekto.integrations.anki

import app.lekto.testkit.InMemoryVaultFileSystem
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

/**
 * The app-private card choice (issue #344; ticket #352; ADR-0023): one JSON
 * document beside the other device-local settings, never a **Vault** record. A
 * missing document is the default both-card choice, a save round-trips, and a
 * document this version cannot read falls back to the default rather than
 * throwing.
 */
class AnkiSettingsStoreTest {

    @Test
    fun `a missing document reads as both cards`() {
        val store = JsonAnkiSettingsStore(InMemoryVaultFileSystem())

        assertEquals(AnkiSettings(cards = AnkiCards.BOTH), store.load())
    }

    @Test
    fun `a saved choice round-trips under the store's own path`() {
        val files = InMemoryVaultFileSystem()
        val store = JsonAnkiSettingsStore(files)

        store.save(AnkiSettings(cards = AnkiCards.RECOGNITION))

        assertEquals(AnkiSettings(cards = AnkiCards.RECOGNITION), store.load())
        assertEquals(listOf(JsonAnkiSettingsStore.PATH), files.listFiles())
    }

    @Test
    fun `a corrupt document reads as both cards`() {
        val files = InMemoryVaultFileSystem()
        files.writeAtomically(JsonAnkiSettingsStore.PATH, "not json at all".encodeToByteArray())

        assertEquals(AnkiSettings(), JsonAnkiSettingsStore(files).load())
    }

    @Test
    fun `a document with a card choice this version cannot read reads as both cards`() {
        val files = InMemoryVaultFileSystem()
        files.writeAtomically(JsonAnkiSettingsStore.PATH, """{"cards":"MADE_UP"}""".encodeToByteArray())

        assertEquals(AnkiSettings(), JsonAnkiSettingsStore(files).load())
    }
}
