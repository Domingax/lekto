package app.lekto.integrations.anki

import app.lekto.core.text.WordKey
import app.lekto.core.vocabulary.VocabularyEntry
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

/**
 * The desktop driver until AnkiConnect (issue #344): Lekto stays usable with no
 * Anki anywhere, and every send fails with a typed reason the UI can render
 * instead of an exception.
 */
class UnavailableAnkiBridgeTest {

    @Test
    fun `the desktop bridge reports Anki as not installed`() {
        assertEquals(AnkiAvailability.NOT_INSTALLED, UnavailableAnkiBridge.availability())
    }

    @Test
    fun `a send fails as unavailable and a batch stops with one refusal`() = runBlocking {
        val request = AnkiSendRequest(
            entry = VocabularyEntry(key = WordKey("fr", "bonjour"), surface = "bonjour"),
            bookTitle = null,
            target = AnkiTarget("fr"),
        )

        assertEquals(
            AnkiSendResult.Failed(AnkiFailure.UNAVAILABLE),
            UnavailableAnkiBridge.send(request),
        )
        // An absent bridge is the batch's condition: one refusal, no word named.
        assertEquals(
            AnkiBatchResult(added = 0, skipped = 0, failures = emptyList(), aborted = AnkiFailure.UNAVAILABLE),
            UnavailableAnkiBridge.sendAll(listOf(request)),
        )
    }
}
