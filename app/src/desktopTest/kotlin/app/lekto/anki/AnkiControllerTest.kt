package app.lekto.anki

import app.lekto.core.MasteryLevel
import app.lekto.core.text.WordKey
import app.lekto.core.vault.DeviceId
import app.lekto.core.vocabulary.VaultVocabulary
import app.lekto.core.vocabulary.VocabularyEntry
import app.lekto.core.vocabulary.VocabularyRecord
import app.lekto.integrations.anki.AnkiAvailability
import app.lekto.integrations.anki.AnkiBatchResult
import app.lekto.integrations.anki.AnkiCards
import app.lekto.integrations.anki.AnkiFailure
import app.lekto.integrations.anki.AnkiSendRequest
import app.lekto.integrations.anki.AnkiSendResult
import app.lekto.integrations.anki.AnkiSettings
import app.lekto.integrations.anki.AnkiSettingsStore
import app.lekto.integrations.anki.AnkiTarget
import app.lekto.integrations.anki.AnkiWordFailure
import app.lekto.testkit.FakeAnkiBridge
import app.lekto.testkit.InMemoryTombstoneStore
import app.lekto.testkit.InMemoryVaultStore
import app.lekto.testkit.deterministicSeams
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The app's Anki state holder (issue #344; tickets #350, #353): it publishes the
 * bridge's availability off the composition thread, reads and writes the card
 * choice without crashing on a disk failure, and forwards one send or a batch
 * unchanged. It never writes the **Vault**, so nothing here produces a
 * `LocalChanges` signal.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@Suppress("TooManyFunctions") // One case per seam: availability, the choice, a send, a batch and the vault.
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
        val bridge = FakeAnkiBridge(availability = AnkiAvailability.UNAVAILABLE)
        val controller = AnkiController(bridge, StandardTestDispatcher(testScheduler))

        controller.refreshAvailability()

        assertFalse(controller.state.value.available)
        assertEquals(AnkiAvailability.UNAVAILABLE, controller.state.value.availability)
    }

    @Test
    fun `a sticky probe that fails after a success never takes the affordances back`() = runTest {
        // Anki may close while the reader reads; the send action must not vanish
        // and reappear, so on desktop only a higher probe changes the session
        // (ticket #433; ADR-0068).
        val bridge = FakeAnkiBridge(availability = AnkiAvailability.AVAILABLE)
        val controller = AnkiController(
            bridge,
            StandardTestDispatcher(testScheduler),
            policy = AnkiAvailabilityPolicy.STICKY,
        )
        controller.refreshAvailability()
        bridge.availability = AnkiAvailability.UNAVAILABLE

        controller.refreshAvailability()

        assertEquals(AnkiAvailability.AVAILABLE, controller.state.value.availability)
        assertTrue(controller.state.value.available)
    }

    @Test
    fun `a send that meets an unreachable bridge hides the affordances`() = runTest {
        // A failed probe still changes nothing, so opening Anki cannot make the
        // action flicker; a send that meets a closed Anki is a fact the reader
        // acted on, so the next look tells the truth (ticket #438; ADR-0068).
        val bridge = FakeAnkiBridge(
            availability = AnkiAvailability.AVAILABLE,
            result = AnkiSendResult.Failed(AnkiFailure.UNAVAILABLE),
        )
        val controller = AnkiController(
            bridge,
            StandardTestDispatcher(testScheduler),
            policy = AnkiAvailabilityPolicy.STICKY,
        )
        controller.refreshAvailability()
        assertTrue(controller.state.value.available)

        val result = controller.send(request)

        assertEquals(AnkiSendResult.Failed(AnkiFailure.UNAVAILABLE), result)
        assertEquals(AnkiAvailability.UNAVAILABLE, controller.state.value.availability)
        assertFalse(controller.state.value.available)
    }

    @Test
    fun `a send that fails for its own reason leaves the affordances up`() = runTest {
        // Only an unreachable bridge is proof Anki is gone: a per-note refusal or
        // an unusable note type says nothing about the next send (ticket #438).
        val failures = listOf(AnkiFailure.FAILED, AnkiFailure.INCOMPATIBLE_NOTE_TYPE)

        failures.forEach { failure ->
            val bridge = FakeAnkiBridge(
                availability = AnkiAvailability.AVAILABLE,
                result = AnkiSendResult.Failed(failure),
            )
            val controller = AnkiController(
                bridge,
                StandardTestDispatcher(testScheduler),
                policy = AnkiAvailabilityPolicy.STICKY,
            )
            controller.refreshAvailability()

            controller.send(request)

            assertEquals(AnkiAvailability.AVAILABLE, controller.state.value.availability, "$failure")
            assertTrue(controller.state.value.available, "$failure")
        }
    }

    @Test
    fun `a batch aborted by an unreachable bridge hides the affordances`() = runTest {
        val bridge = FakeAnkiBridge(
            availability = AnkiAvailability.AVAILABLE,
            batch = AnkiBatchResult(added = 0, skipped = 0, failures = emptyList(), aborted = AnkiFailure.UNAVAILABLE),
        )
        val controller = AnkiController(
            bridge,
            StandardTestDispatcher(testScheduler),
            policy = AnkiAvailabilityPolicy.STICKY,
        )
        controller.refreshAvailability()

        controller.sendAll(listOf(request))

        assertEquals(AnkiAvailability.UNAVAILABLE, controller.state.value.availability)
        assertFalse(controller.state.value.available)
    }

    @Test
    fun `a batch with only per-word failures leaves the affordances up`() = runTest {
        val bridge = FakeAnkiBridge(
            availability = AnkiAvailability.AVAILABLE,
            batch = AnkiBatchResult(
                added = 0,
                skipped = 0,
                failures = listOf(AnkiWordFailure("lanterne", AnkiFailure.FAILED)),
            ),
        )
        val controller = AnkiController(
            bridge,
            StandardTestDispatcher(testScheduler),
            policy = AnkiAvailabilityPolicy.STICKY,
        )
        controller.refreshAvailability()

        controller.sendAll(listOf(request))

        assertEquals(AnkiAvailability.AVAILABLE, controller.state.value.availability)
        assertTrue(controller.state.value.available)
    }

    @Test
    fun `a replacing probe lets a vanished AnkiDroid hide the affordances`() = runTest {
        // Android runs the other rule (issue #353; ADR-0068): a probe reports what
        // is installed now, so removing AnkiDroid or disabling its API retracts the
        // send action instead of leaving a row that names an absent app.
        val bridge = FakeAnkiBridge(availability = AnkiAvailability.AVAILABLE)
        val controller = AnkiController(
            bridge,
            StandardTestDispatcher(testScheduler),
            policy = AnkiAvailabilityPolicy.REPLACING,
        )
        controller.refreshAvailability()

        bridge.availability = AnkiAvailability.UNAVAILABLE
        controller.refreshAvailability()

        assertEquals(AnkiAvailability.UNAVAILABLE, controller.state.value.availability)
        assertFalse(controller.state.value.available)
    }

    @Test
    fun `a sticky probe that names an Android API as disabled promotes the more precise reason`() = runTest {
        // API_DISABLED is not a fall: it names *why* the same absence exists, and
        // the sticky rule keeps it over a later UNAVAILABLE.
        val bridge = FakeAnkiBridge(availability = AnkiAvailability.API_DISABLED)
        val controller = AnkiController(
            bridge,
            StandardTestDispatcher(testScheduler),
            policy = AnkiAvailabilityPolicy.STICKY,
        )

        controller.refreshAvailability()
        bridge.availability = AnkiAvailability.UNAVAILABLE
        controller.refreshAvailability()

        assertEquals(AnkiAvailability.API_DISABLED, controller.state.value.availability)
        assertFalse(controller.state.value.available)
    }

    @Test
    fun `a send forwards the request and returns the result`() = runTest {
        val result = AnkiSendResult.Added(recognition = true, context = true, fallbackToRecognition = false)
        val bridge = FakeAnkiBridge(result = result)
        val controller = AnkiController(bridge, StandardTestDispatcher(testScheduler))

        val answer = controller.send(request)

        assertEquals(result, answer)
        assertEquals(listOf(request), bridge.requests)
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
    fun `the card choice is read from the store off the composition thread`() = runTest {
        val store = FakeAnkiSettingsStore(AnkiSettings(cards = AnkiCards.CONTEXT))
        val controller = AnkiController(FakeAnkiBridge(), StandardTestDispatcher(testScheduler), store)

        assertFalse(controller.state.value.cardsLoaded, "the constructor must not read the disk")
        assertEquals(AnkiCards.BOTH, controller.state.value.cards)

        controller.loadSettings()

        assertEquals(AnkiCards.CONTEXT, controller.state.value.cards)
        assertTrue(controller.state.value.cardsLoaded)
        assertEquals(AnkiCards.CONTEXT, controller.cards)
    }

    @Test
    fun `a choice is not shown until its read lands`() = runTest {
        // A slow disk must not flash the default and then replace it: the state
        // stays "not loaded" until the store answers (ticket #353).
        val store = FakeAnkiSettingsStore(AnkiSettings(cards = AnkiCards.RECOGNITION))
        val controller = AnkiController(FakeAnkiBridge(), StandardTestDispatcher(testScheduler), store)

        val load = launch { controller.loadSettings() }

        assertFalse(controller.state.value.cardsLoaded)
        load.join()
        assertEquals(AnkiCards.RECOGNITION, controller.state.value.cards)
        assertTrue(controller.state.value.cardsLoaded)
    }

    @Test
    fun `a read the disk refuses keeps the last good choice`() = runTest {
        val store = FakeAnkiSettingsStore(AnkiSettings(cards = AnkiCards.RECOGNITION))
        val controller = AnkiController(FakeAnkiBridge(), StandardTestDispatcher(testScheduler), store)
        controller.loadSettings()
        store.failLoad = true

        controller.loadSettings()

        assertEquals(AnkiCards.RECOGNITION, controller.state.value.cards)
        assertTrue(controller.state.value.cardsLoaded, "the landed choice is still good")
    }

    @Test
    fun `a read the disk refuses before any read leaves the default choice`() = runTest {
        // With no last good value the store's own fallback is the honest answer,
        // and the Settings row is not left permanently blank (ticket #353).
        val store = FakeAnkiSettingsStore(AnkiSettings(cards = AnkiCards.CONTEXT)).apply { failLoad = true }
        val controller = AnkiController(FakeAnkiBridge(), StandardTestDispatcher(testScheduler), store)

        controller.loadSettings()

        assertEquals(AnkiCards.BOTH, controller.state.value.cards)
        assertTrue(controller.state.value.cardsLoaded)
    }

    @Test
    fun `choosing cards persists them and updates the state`() = runTest {
        val store = FakeAnkiSettingsStore()
        val controller = AnkiController(FakeAnkiBridge(), StandardTestDispatcher(testScheduler), store)

        controller.chooseCards(AnkiCards.RECOGNITION)

        assertEquals(AnkiCards.RECOGNITION, controller.state.value.cards)
        assertTrue(controller.state.value.cardsLoaded)
        assertEquals(AnkiSettings(cards = AnkiCards.RECOGNITION), store.stored)
    }

    @Test
    fun `choosing cards writes off the composition thread`() = runTest {
        // The disk write is a blocking call: the tap must return before it, and
        // the state must not claim a choice the store has not taken yet.
        val store = FakeAnkiSettingsStore()
        val controller = AnkiController(FakeAnkiBridge(), StandardTestDispatcher(testScheduler), store)

        val choice = launch { controller.chooseCards(AnkiCards.CONTEXT) }

        assertEquals(AnkiCards.BOTH, controller.state.value.cards)
        assertFalse(controller.state.value.cardsLoaded)
        runCurrent()
        choice.join()
        assertEquals(AnkiCards.CONTEXT, controller.state.value.cards)
        assertTrue(controller.state.value.cardsLoaded)
        assertEquals(AnkiSettings(cards = AnkiCards.CONTEXT), store.stored)
    }

    @Test
    fun `a write the disk refuses keeps the previous choice`() = runTest {
        val store = FakeAnkiSettingsStore(AnkiSettings(cards = AnkiCards.RECOGNITION))
        val controller = AnkiController(FakeAnkiBridge(), StandardTestDispatcher(testScheduler), store)
        controller.loadSettings()
        store.failSave = true

        controller.chooseCards(AnkiCards.CONTEXT)

        assertEquals(AnkiSettings(cards = AnkiCards.RECOGNITION), store.stored)
        assertEquals(AnkiCards.RECOGNITION, controller.state.value.cards, "the state never claims an unstored choice")
    }

    @Test
    fun `a new send carries the chosen cards`() = runTest {
        val bridge = FakeAnkiBridge()
        val store = FakeAnkiSettingsStore()
        val controller = AnkiController(bridge, StandardTestDispatcher(testScheduler), store)
        controller.chooseCards(AnkiCards.CONTEXT)

        controller.send(request.copy(target = request.target.copy(cards = controller.cards)))

        assertEquals(AnkiCards.CONTEXT, bridge.requests.single().target.cards)
    }

    @Test
    fun `changing the choice leaves availability and decks alone`() = runTest {
        val bridge = FakeAnkiBridge(availability = AnkiAvailability.AVAILABLE)
        val controller = AnkiController(bridge, StandardTestDispatcher(testScheduler), FakeAnkiSettingsStore())
        controller.refreshAvailability()
        val before = controller.state.value

        controller.chooseCards(AnkiCards.CONTEXT)

        assertEquals(before.copy(cards = AnkiCards.CONTEXT, cardsLoaded = true), controller.state.value)
        assertTrue(bridge.requests.isEmpty(), "choosing cards must not send anything")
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
    fun `a failed send never changes the vault`() = runTest {
        // The failure matrix (issue #344; ticket #353): every kind of refusal
        // reports its line and leaves the saved word exactly as it was.
        val vault = InMemoryVaultStore()
        val vocabulary = VaultVocabulary(vault, InMemoryTombstoneStore(), deterministicSeams(), DeviceId("device-a"))
        val saved = VocabularyEntry(WordKey("fr", "lanterne"), "lanterne", mastery = MasteryLevel.LEARNED)
        vocabulary.save(saved)
        val before = vocabulary.all()

        AnkiFailure.entries.forEach { failure ->
            val controller = AnkiController(
                FakeAnkiBridge(result = AnkiSendResult.Failed(failure)),
                StandardTestDispatcher(testScheduler),
            )

            val answer = controller.send(request.copy(entry = saved))

            assertEquals(AnkiSendResult.Failed(failure), answer)
            assertEquals(before, vocabulary.all(), "a $failure must not touch the vault")
            assertEquals(1, vault.all().count { record -> record.kind == VocabularyRecord.KIND })
        }
    }

    @Test
    fun `a middle failure is kept and the batch continues`() = runTest {
        // The port's own fold is what a driver gets by default: a word the
        // provider refused never aborts the rest, and the counts add up to the
        // selection (ticket #351's partial failure).
        val bridge = FakeAnkiBridge().apply {
            willAnswer(
                AnkiSendResult.Added(recognition = true, context = true, fallbackToRecognition = false),
                AnkiSendResult.Failed(AnkiFailure.FAILED),
                AnkiSendResult.AlreadyThere,
            )
        }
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
        assertEquals(listOf(AnkiWordFailure("two", AnkiFailure.FAILED)), answer.failures)
        assertEquals(requests, bridge.requests, "every request is forwarded, in order")
    }
}

/** A settings store that keeps the card choice in memory, so a choice can be read back. */
private class FakeAnkiSettingsStore(initial: AnkiSettings = AnkiSettings()) : AnkiSettingsStore {

    var stored: AnkiSettings = initial
        private set

    var failLoad = false
    var failSave = false

    override fun load(): AnkiSettings {
        if (failLoad) error("the disk is busy")
        return stored
    }

    override fun save(settings: AnkiSettings): Boolean {
        if (failSave) return false
        stored = settings
        return true
    }
}
