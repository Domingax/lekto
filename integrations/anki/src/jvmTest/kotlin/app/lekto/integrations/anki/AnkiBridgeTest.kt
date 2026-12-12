package app.lekto.integrations.anki

import app.lekto.core.text.WordKey
import app.lekto.core.vocabulary.VocabularyEntry
import app.lekto.testkit.FakeAnkiBridge
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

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
            AnkiSendResult.Failed(AnkiFailure.FAILED),
            AnkiSendResult.AlreadyThere,
        )

        val result = bridge.sendAll(listOf(request("antichambre"), request("bonjour"), request("chat")))

        assertEquals(1, result.added)
        assertEquals(1, result.skipped)
        assertEquals(1, result.failed)
        assertEquals(listOf(AnkiWordFailure("bonjour", AnkiFailure.FAILED)), result.failures)
        assertEquals(null, result.aborted)
        assertEquals(
            listOf("antichambre", "bonjour", "chat"),
            bridge.requests.map { request -> request.entry.surface },
        )
    }

    @Test
    fun `a batch names the words that fell back to recognition`() = runBlocking {
        // A context-only send without a context is not a failure: the word was
        // added, and the batch says which word used recognition instead, so the
        // result sheet can state it once (ticket #353).
        val bridge = FakeAnkiBridge()
        bridge.willAnswer(
            AnkiSendResult.Added(recognition = true, context = false, fallbackToRecognition = true),
            AnkiSendResult.Added(recognition = true, context = true, fallbackToRecognition = false),
            AnkiSendResult.AlreadyThere,
        )

        val result = bridge.sendAll(listOf(request("un"), request("deux"), request("trois")))

        assertEquals(2, result.added)
        assertEquals(1, result.skipped)
        assertTrue(result.failures.isEmpty())
        assertEquals(listOf("un"), result.fallbacks)
        assertEquals(null, result.aborted)
    }

    @Test
    fun `a batch names the words whose unwanted card was left active`() = runBlocking {
        // The note landed but its suspension did not: it is still an addition, and
        // the batch says which word once so the result sheet can state it once
        // (ticket #434).
        val bridge = FakeAnkiBridge()
        bridge.willAnswer(
            AnkiSendResult.Added(
                recognition = true,
                context = true,
                fallbackToRecognition = false,
                suspendFailed = true,
            ),
            AnkiSendResult.Added(recognition = true, context = true, fallbackToRecognition = false),
            AnkiSendResult.AlreadyThere,
        )

        val result = bridge.sendAll(listOf(request("un"), request("deux"), request("trois")))

        assertEquals(2, result.added, "a landed note is never counted as a failure")
        assertEquals(listOf("un"), result.leftActive)
        assertTrue(result.failures.isEmpty())
        assertEquals(null, result.aborted)
    }

    @Test
    fun `an empty batch does nothing`() = runBlocking {
        val result = FakeAnkiBridge().sendAll(emptyList())

        assertEquals(AnkiBatchResult(added = 0, skipped = 0, failures = emptyList()), result)
    }

    @Test
    fun `a whole-batch failure stops the batch and names no word`() = runBlocking {
        // A permission denial is a property of the batch, not of the word: the
        // batch stops there so the reader reads one line, not one per selection.
        val bridge = FakeAnkiBridge()
        bridge.willAnswer(
            AnkiSendResult.Added(recognition = true, context = true, fallbackToRecognition = false),
            AnkiSendResult.Failed(AnkiFailure.PERMISSION_DENIED),
            AnkiSendResult.AlreadyThere,
        )

        val result = bridge.sendAll(listOf(request("un"), request("deux"), request("trois")))

        assertEquals(1, result.added)
        assertEquals(0, result.skipped)
        assertEquals(1, result.failed, "the refusal is one failure, not one per remaining word")
        assertTrue(result.failures.isEmpty(), "no word is named for a whole-batch refusal")
        assertEquals(AnkiFailure.PERMISSION_DENIED, result.aborted)
        assertEquals(listOf("un", "deux"), bridge.requests.map { request -> request.entry.surface })
    }

    @Test
    fun `every batch-wide failure aborts and a per-word failure does not`() {
        AnkiFailure.entries.forEach { failure ->
            assertEquals(
                failure != AnkiFailure.FAILED,
                failure.abortsBatch,
                "$failure must say whether it stops a batch",
            )
        }
    }

    private fun request(surface: String): AnkiSendRequest = AnkiSendRequest(
        entry = VocabularyEntry(key = WordKey("fr", surface), surface = surface),
        bookTitle = null,
        target = AnkiTarget("fr"),
    )
}
