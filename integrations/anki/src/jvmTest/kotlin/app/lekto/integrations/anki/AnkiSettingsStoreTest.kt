package app.lekto.integrations.anki

import app.lekto.core.vault.VaultFileSystem
import app.lekto.testkit.InMemoryVaultFileSystem
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The app-private card choice (issue #344; ticket #352; ADR-0023): one JSON
 * document beside the other device-local settings, never a **Vault** record. A
 * missing document is the default both-card choice, a save round-trips, a
 * document this version cannot read falls back to the default rather than
 * throwing, and a write the disk refuses is reported instead of thrown (ticket
 * #353).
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

    @Test
    fun `a save the disk refuses reports false and keeps the old document`() {
        val files = FlakyVaultFileSystem()
        val store = JsonAnkiSettingsStore(files)
        assertTrue(store.save(AnkiSettings(cards = AnkiCards.RECOGNITION)))

        files.failWrites = true

        assertFalse(store.save(AnkiSettings(cards = AnkiCards.CONTEXT)))
        assertEquals(AnkiSettings(cards = AnkiCards.RECOGNITION), store.load())
    }

    /** The store over a filesystem whose writes can be made to fail. */
    private class FlakyVaultFileSystem : VaultFileSystem {
        private val files = InMemoryVaultFileSystem()
        var failWrites = false

        override fun read(path: String): ByteArray? = files.read(path)

        override fun writeAtomically(path: String, bytes: ByteArray) {
            if (failWrites) error("the disk is full")
            files.writeAtomically(path, bytes)
        }

        override fun delete(path: String) = files.delete(path)

        override fun listFiles(): List<String> = files.listFiles()

        override fun size(path: String): Long? = files.size(path)

        override fun storedPath(path: String): String = files.storedPath(path)
    }
}
