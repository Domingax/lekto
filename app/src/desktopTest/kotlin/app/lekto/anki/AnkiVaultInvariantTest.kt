package app.lekto.anki

import app.lekto.core.MasteryLevel
import app.lekto.core.text.WordKey
import app.lekto.core.vault.DeviceId
import app.lekto.core.vocabulary.VaultVocabulary
import app.lekto.core.vocabulary.VocabularyEntry
import app.lekto.core.vocabulary.VocabularyRecord
import app.lekto.testkit.InMemoryTombstoneStore
import app.lekto.testkit.InMemoryVaultStore
import app.lekto.testkit.deterministicSeams
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/**
 * The invariant ADR-0053 makes structural (issue #344; ticket #353): Anki owns its
 * note ids, so none of them — and no "sent" flag — may reach the **Vault** or a
 * **Vault** export.
 *
 * The fake bridge never returns ids, so this test pins the shape rather than a
 * particular value: a vocabulary record's body holds exactly the domain fields,
 * and the exported bytes mention nothing Anki-related.
 */
class AnkiVaultInvariantTest {

    @Test
    fun `a vocabulary record holds exactly the domain fields`() {
        val vault = InMemoryVaultStore()
        val vocabulary = VaultVocabulary(vault, InMemoryTombstoneStore(), deterministicSeams(), DeviceId("device-a"))
        val entry = VocabularyEntry(
            key = WordKey("fr", "lanterne"),
            surface = "lanterne",
            translation = "lantern",
            contextSentence = "Il leva sa lanterne.",
            mastery = MasteryLevel.LEARNED,
            bookIds = listOf("b1"),
        )

        vocabulary.save(entry)

        val record = vault.all().single { stored -> stored.kind == VocabularyRecord.KIND }
        assertEquals(DOMAIN_FIELDS, record.body.keys)
    }

    @Test
    fun `an exported vault carries no Anki id or state`() {
        val vault = InMemoryVaultStore()
        val vocabulary = VaultVocabulary(vault, InMemoryTombstoneStore(), deterministicSeams(), DeviceId("device-a"))
        vocabulary.save(
            VocabularyEntry(
                key = WordKey("fr", "lanterne"),
                surface = "lanterne",
                translation = "lantern",
                contextSentence = "Il leva sa lanterne.",
                mastery = MasteryLevel.LEARNED,
                bookIds = listOf("b1"),
            ),
        )

        val exported = vault.exportBundle().decodeToString()

        assertFalse(exported.contains("anki", ignoreCase = true), "no Anki field in the export")
        assertFalse(exported.contains("noteId", ignoreCase = true), "no note id in the export")
        assertFalse(exported.contains("cardId", ignoreCase = true), "no card id in the export")
    }

    private companion object {
        /** The six fields [VocabularyEntry] is stored as, and nothing more. */
        val DOMAIN_FIELDS: Set<String> = setOf(
            "key",
            "surface",
            "translation",
            "contextSentence",
            "mastery",
            "bookIds",
        )
    }
}
