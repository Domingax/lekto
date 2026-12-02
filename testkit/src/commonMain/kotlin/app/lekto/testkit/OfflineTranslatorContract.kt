package app.lekto.testkit

import app.lekto.core.offline.OfflineAvailability
import app.lekto.core.offline.OfflineFailure
import app.lekto.core.offline.OfflineTranslationEvent
import app.lekto.core.offline.OfflineTranslator
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch

/**
 * The specification of the [OfflineTranslator] seam (spec #367; ticket #369), as
 * executable cases. They record only the port's promises — availability is a
 * first-class answer, a preparation outcome is a value, deltas stream in order
 * and end in exactly one terminal event, a failure is an event, cancellation
 * stops the stream, and release is idempotent — never an adapter's internals.
 *
 * The contract runs against [FakeOfflineTranslator] in `core/commonTest`, so the
 * port is proved with no model file; the real engine adapter is proved
 * separately in `integrations/offline-translation` against a fake engine.
 */
class OfflineTranslatorContract(private val newTranslator: () -> FakeOfflineTranslator) {

    /** Every blocking behaviour the seam promises, as `(name, run)` pairs. */
    fun cases(): List<ContractCase> = listOf(
        ContractCase("availability is a first-class answer") { reportsAvailability() },
        ContractCase("prepare reports its outcome without throwing") { reportsPreparation() },
        ContractCase("release is safe to call twice") { releasesTwice() },
    )

    /** Every streaming behaviour the seam promises; the bodies suspend on the flow. */
    fun translationCases(): List<SuspendContractCase> = listOf(
        SuspendContractCase("the deltas stream in order and complete") { streamsDeltas() },
        SuspendContractCase("a failure is a terminal event, not thrown") { reportsFailure() },
        SuspendContractCase("cancelling the collection stops the stream") { stopsOnCancel() },
        SuspendContractCase("the sentence and language reach the translator unchanged") {
            passesTheRequestThrough()
        },
    )

    private fun reportsAvailability() {
        val translator = newTranslator()
        val belowFloor = OfflineAvailability.BelowMemoryFloor(5_000_000_000L)
        translator.availability = belowFloor
        expectEquals(belowFloor, translator.availability(), "the scripted availability")
        expectEquals(0, translator.prepares, "availability must not prepare the model")

        translator.availability = OfflineAvailability.NotInstalled
        expectEquals(OfflineAvailability.NotInstalled, translator.availability(), "a missing model")
    }

    private fun reportsPreparation() {
        val translator = newTranslator()
        val unusable = OfflineAvailability.Unusable(OfflineFailure.LoadFailed)
        translator.preparation = unusable
        expectEquals(unusable, translator.prepare(), "the scripted preparation outcome")
        expectEquals(1, translator.prepares, "prepare must reach the translator once")
    }

    private fun releasesTwice() {
        val translator = newTranslator()
        translator.availability = OfflineAvailability.Ready
        translator.release()
        translator.release()
        expectEquals(2, translator.releases, "release must be delivered twice")
        expectEquals(OfflineAvailability.Ready, translator.availability(), "availability after release")
    }

    private suspend fun streamsDeltas() {
        val translator = newTranslator()
        translator.deltas = listOf("Bon", "jour")
        expectEquals(
            listOf(
                OfflineTranslationEvent.Delta("Bon"),
                OfflineTranslationEvent.Delta("jour"),
                OfflineTranslationEvent.Completed,
            ),
            translator.translate("Le lantern.", "French").toList(),
            "the streamed deltas and their terminal event",
        )
    }

    private suspend fun reportsFailure() {
        val translator = newTranslator()
        translator.failure = OfflineFailure.OutOfMemory
        expectEquals(
            listOf(OfflineTranslationEvent.Failed(OfflineFailure.OutOfMemory)),
            translator.translate("Le lantern.", "French").toList(),
            "a streamed failure",
        )
    }

    private suspend fun stopsOnCancel() {
        val translator = newTranslator()
        translator.gate = CompletableDeferred()
        coroutineScope {
            val collection = launch { translator.translate("Le lantern.", "French").collect { } }
            translator.started.await()
            collection.cancelAndJoin()
        }
        expectEquals(1, translator.cancelled, "the cancelled stream")
    }

    private suspend fun passesTheRequestThrough() {
        val translator = newTranslator()
        translator.translate("The lantern is on the bank.", "French").toList()
        expectEquals(
            "The lantern is on the bank." to "French",
            translator.translations.single(),
            "the recorded sentence and language",
        )
    }
}
