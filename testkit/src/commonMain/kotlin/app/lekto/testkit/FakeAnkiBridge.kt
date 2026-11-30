package app.lekto.testkit

import app.lekto.integrations.anki.AnkiAvailability
import app.lekto.integrations.anki.AnkiBatchResult
import app.lekto.integrations.anki.AnkiBridge
import app.lekto.integrations.anki.AnkiSendRequest
import app.lekto.integrations.anki.AnkiSendResult

/**
 * An in-memory [AnkiBridge] the app and integration tests drive: every send is
 * recorded, the availability is mutable so a resume test can enable or disable
 * AnkiDroid mid-session, and the results are scripted so a test can name what
 * each word does (ticket #350; the queue is ticket #353's).
 *
 * The default [sendAll] runs the port's own fold, so a test that wants a partial
 * batch exercises the same rule a driver inherits; set [batch] to pin a whole
 * result instead. It is a shared fixture, which is why it belongs in `testkit`
 * rather than a test source set (docs/development.md#naming-and-placement).
 */
class FakeAnkiBridge(
    var availability: AnkiAvailability = AnkiAvailability.AVAILABLE,
    var result: AnkiSendResult = AnkiSendResult.Added(
        recognition = true,
        context = true,
        fallbackToRecognition = false,
    ),
    var batch: AnkiBatchResult? = null,
) : AnkiBridge {

    /** Every request [send] has seen, in call order. */
    val requests: MutableList<AnkiSendRequest> = mutableListOf()

    /** [requests] under the name the controller tests use for one send. */
    val sent: List<AnkiSendRequest> get() = requests

    /** Every batch [sendAll] has seen, in call order, whether or not [batch] overrode its result. */
    val batches: MutableList<List<AnkiSendRequest>> = mutableListOf()

    /** How many times [availability] was read, so a resume test can prove the re-read happened. */
    var availabilityReads: Int = 0
        private set

    private val scripted: ArrayDeque<AnkiSendResult> = ArrayDeque()

    /** Answers the next sends with [results] in order, then falls back to [result]. */
    fun willAnswer(vararg results: AnkiSendResult) {
        scripted.addAll(results)
    }

    override fun availability(): AnkiAvailability {
        availabilityReads++
        return availability
    }

    override suspend fun send(request: AnkiSendRequest): AnkiSendResult {
        requests += request
        return scripted.removeFirstOrNull() ?: result
    }

    override suspend fun sendAll(requests: List<AnkiSendRequest>): AnkiBatchResult {
        batches += requests
        return batch ?: super.sendAll(requests)
    }
}
