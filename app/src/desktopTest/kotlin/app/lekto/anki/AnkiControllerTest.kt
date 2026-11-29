package app.lekto.anki

import app.lekto.core.MasteryLevel
import app.lekto.core.text.WordKey
import app.lekto.core.vocabulary.VocabularyEntry
import app.lekto.integrations.anki.AnkiAvailability
import app.lekto.integrations.anki.AnkiBatchResult
import app.lekto.integrations.anki.AnkiBridge
import app.lekto.integrations.anki.AnkiCards
import app.lekto.integrations.anki.AnkiFailure
import app.lekto.integrations.anki.AnkiSendRequest
import app.lekto.integrations.anki.AnkiSendResult
import app.lekto.integrations.anki.AnkiSettings
import app.lekto.integrations.anki.AnkiSettingsStore
import app.lekto.integrations.anki.AnkiTarget
import app.lekto.integrations.anki.AnkiWordFailure
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The app's Anki state holder (issue #344; ticket #350): it publishes the
 * bridge's availability off the composition thread and forwards one send or a
 * batch unchanged. It never writes the **Vault**, so nothing here produces a
 * `LocalChanges` signal.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AnkiControllerTest {

    private val request = AnkiSendRequest(
        entry = VocabularyEntry(WordKey("fr", "lanterne"), "lanterne", mastery = MasteryLevel.LEARNED),
        bookTitle = "The Lantern Keeper",
        target = AnkiTarget("fr"),
    )

    @Test
    fun `availability starts hidden and is refreshed from the bridge`() = runTest {
        val bridge = FakeAnkiBridge(availability = AnkiAvailability.AVAILABLE)
        val controller = AnkiController(bridge, StandardTestDispatcher(testScheduler))

        assertFalse(controller.state.value.available, "the affordances stay hidden until the read lands")

        controller.refreshAvailability()

        assertEquals(AnkiAvailability.AVAILABLE, controller.state.value.availability)
        assertTrue(controller.state.value.available)
    }

    @Test
    fun `an unimplemented platform stays unavailable`() = runTest {
        val bridge = FakeAnkiBridge(availability = AnkiAvailability.NOT_INSTALLED)
        val controller = AnkiController(bridge, StandardTestDispatcher(testScheduler))

        controller.refreshAvailability()

        assertFalse(controller.state.value.available)
        assertEquals(AnkiAvailability.NOT_INSTALLED, controller.state.value.availability)
    }

    @Test
    fun `a send forwards the request and returns the result`() = runTest {
        val result = AnkiSendResult.Added(recognition = true, context = true, fallbackToRecognition = false)
        val bridge = FakeAnkiBridge(result = result)
        val controller = AnkiController(bridge, StandardTestDispatcher(testScheduler))

        val answer = controller.send(request)

        assertEquals(result, answer)
        assertEquals(listOf(request), bridge.sent)
    }

    @Test
    fun `every result and failure comes back unchanged`() = runTest {
        val results = listOf(
            AnkiSendResult.Added(true, true, false),
            AnkiSendResult.Added(true, false, true),
            AnkiSendResult.AlreadyThere,
            AnkiSendResult.Failed(AnkiFailure.UNAVAILABLE),
            AnkiSendResult.Failed(AnkiFailure.PERMISSION_DENIED),
            AnkiSendResult.Failed(AnkiFailure.INCOMPATIBLE_NOTE_TYPE),
            AnkiSendResult.Failed(AnkiFailure.FAILED),
        )

        results.forEach { expected ->
            val controller = AnkiController(FakeAnkiBridge(result = expected), StandardTestDispatcher(testScheduler))

            assertEquals(expected, controller.send(request))
        }
    }

    @Test
    fun `the card choice is loaded from the store`() = runTest {
        val store = FakeAnkiSettingsStore(AnkiSettings(cards = AnkiCards.CONTEXT))
        val controller = AnkiController(FakeAnkiBridge(), StandardTestDispatcher(testScheduler), store)

        assertEquals(AnkiCards.CONTEXT, controller.state.value.cards)
        assertEquals(AnkiCards.CONTEXT, controller.cards)
    }

    @Test
    fun `choosing cards persists them and updates the state`() = runTest {
        val store = FakeAnkiSettingsStore()
        val controller = AnkiController(FakeAnkiBridge(), StandardTestDispatcher(testScheduler), store)

        controller.chooseCards(AnkiCards.RECOGNITION)

        assertEquals(AnkiCards.RECOGNITION, controller.state.value.cards)
        assertEquals(AnkiSettings(cards = AnkiCards.RECOGNITION), store.stored)
    }

    @Test
    fun `a new send carries the chosen cards`() = runTest {
        val bridge = FakeAnkiBridge()
        val store = FakeAnkiSettingsStore()
        val controller = AnkiController(bridge, StandardTestDispatcher(testScheduler), store)
        controller.chooseCards(AnkiCards.CONTEXT)

        controller.send(request.copy(target = request.target.copy(cards = controller.cards)))

        assertEquals(AnkiCards.CONTEXT, bridge.sent.single().target.cards)
    }

    @Test
    fun `changing the choice leaves availability and decks alone`() = runTest {
        val bridge = FakeAnkiBridge(availability = AnkiAvailability.AVAILABLE)
        val controller = AnkiController(bridge, StandardTestDispatcher(testScheduler), FakeAnkiSettingsStore())
        controller.refreshAvailability()
        val before = controller.state.value

        controller.chooseCards(AnkiCards.CONTEXT)

        assertEquals(before.copy(cards = AnkiCards.CONTEXT), controller.state.value)
        assertTrue(bridge.sent.isEmpty(), "choosing cards must not send anything")
    }

    @Test
    fun `a batch reports its counts`() = runTest {
        val batch = AnkiBatchResult(
            added = 2,
            skipped = 1,
            failures = listOf(AnkiWordFailure("lanterne", AnkiFailure.PERMISSION_DENIED)),
        )
        val bridge = FakeAnkiBridge(batch = batch)
        val controller = AnkiController(bridge, StandardTestDispatcher(testScheduler))
        val requests = listOf(request, request, request, request)

        val answer = controller.sendAll(requests)

        assertEquals(batch, answer)
        assertEquals(2, answer.added)
        assertEquals(1, answer.skipped)
        assertEquals(1, answer.failed)
        assertEquals(requests, bridge.batches.single())
    }

    @Test
    fun `a middle failure is kept and the batch continues`() = runTest {
        // The port's own fold is what a driver gets by default: a word the
        // provider refused never aborts the rest, and the counts add up to the
        // selection (ticket #351's partial failure).
        val bridge = SequencedAnkiBridge(
            results = listOf(
                AnkiSendResult.Added(recognition = true, context = true, fallbackToRecognition = false),
                AnkiSendResult.Failed(AnkiFailure.PERMISSION_DENIED),
                AnkiSendResult.AlreadyThere,
            ),
        )
        val controller = AnkiController(bridge, StandardTestDispatcher(testScheduler))
        val requests = listOf("one", "two", "three").map { word ->
            AnkiSendRequest(
                entry = VocabularyEntry(WordKey("fr", word), word),
                bookTitle = null,
                target = AnkiTarget("fr"),
            )
        }

        val answer = controller.sendAll(requests)

        assertEquals(1, answer.added)
        assertEquals(1, answer.skipped)
        assertEquals(1, answer.failed)
        assertEquals(listOf(AnkiWordFailure("two", AnkiFailure.PERMISSION_DENIED)), answer.failures)
        assertEquals(requests, bridge.sent, "every request is forwarded, in order")
    }
}

/** A bridge with no batch override, so the port's own fold runs and a middle failure is kept. */
private class SequencedAnkiBridge(private val results: List<AnkiSendResult>) : AnkiBridge {

    val sent = mutableListOf<AnkiSendRequest>()

    override fun availability(): AnkiAvailability = AnkiAvailability.AVAILABLE

    override suspend fun send(request: AnkiSendRequest): AnkiSendResult {
        sent += request
        return results[sent.lastIndex]
    }
}

/** A bridge that records what the controller hands it and answers with the fixed outcome. */
private class FakeAnkiBridge(
    private val availability: AnkiAvailability = AnkiAvailability.AVAILABLE,
    private val result: AnkiSendResult = AnkiSendResult.Added(true, true, false),
    private val batch: AnkiBatchResult = AnkiBatchResult(added = 0, skipped = 0, failures = emptyList()),
) : AnkiBridge {

    val sent = mutableListOf<AnkiSendRequest>()
    val batches = mutableListOf<List<AnkiSendRequest>>()

    override fun availability(): AnkiAvailability = availability

    override suspend fun send(request: AnkiSendRequest): AnkiSendResult {
        sent += request
        return result
    }

    override suspend fun sendAll(requests: List<AnkiSendRequest>): AnkiBatchResult {
        batches += requests
        return batch
    }
}

/** A settings store that keeps the card choice in memory, so a choice can be read back. */
private class FakeAnkiSettingsStore(initial: AnkiSettings = AnkiSettings()) : AnkiSettingsStore {

    var stored: AnkiSettings = initial
        private set

    override fun load(): AnkiSettings = stored

    override fun save(settings: AnkiSettings) {
        stored = settings
    }
}
