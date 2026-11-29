package app.lekto.integrations.anki

import app.lekto.core.text.WordKey
import app.lekto.core.vocabulary.VocabularyEntry
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

/**
 * The batch verb on the port (issue #344): a partial failure names the words it
 * could not send and does not abort the rest, and the driver under test is the
 * fake the app tests share.
 */
class AnkiBridgeTest {

    @Test
    fun `sendAll continues past a failure and counts added and skipped`() = runBlocking {
        val bridge = FakeAnkiBridge()
        bridge.willAnswer(
            AnkiSendResult.Added(recognition = true, context = true, fallbackToRecognition = false),
            AnkiSendResult.Failed(AnkiFailure.PERMISSION_DENIED),
            AnkiSendResult.AlreadyThere,
        )

        val result = bridge.sendAll(listOf(request("antichambre"), request("bonjour"), request("chat")))

        assertEquals(1, result.added)
        assertEquals(1, result.skipped)
        assertEquals(1, result.failed)
        assertEquals(listOf(AnkiWordFailure("bonjour", AnkiFailure.PERMISSION_DENIED)), result.failures)
        assertEquals(
            listOf("antichambre", "bonjour", "chat"),
            bridge.requests.map { request -> request.entry.surface },
        )
    }

    @Test
    fun `an empty batch does nothing`() = runBlocking {
        val result = FakeAnkiBridge().sendAll(emptyList())

        assertEquals(AnkiBatchResult(added = 0, skipped = 0, failures = emptyList()), result)
    }

    private fun request(surface: String): AnkiSendRequest = AnkiSendRequest(
        entry = VocabularyEntry(key = WordKey("fr", surface), surface = surface),
        bookTitle = null,
        target = AnkiTarget("fr"),
    )
}
