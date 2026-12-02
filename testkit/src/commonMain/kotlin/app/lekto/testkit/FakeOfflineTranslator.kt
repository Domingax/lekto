package app.lekto.testkit

import app.lekto.core.offline.OfflineAvailability
import app.lekto.core.offline.OfflineFailure
import app.lekto.core.offline.OfflineTranslationEvent
import app.lekto.core.offline.OfflineTranslator
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.isActive

/**
 * A scripted [OfflineTranslator] for tests (spec #367; ticket #369): availability
 * and preparation are outcomes the test sets, and [translate] streams the
 * scripted [deltas] followed by the scripted [failure] or [OfflineTranslationEvent.Completed].
 *
 * [gate] holds the stream open after the deltas, so a test can prove cancellation
 * stops it; [started] completes when the flow begins. [cancelled] counts streams
 * a collector cancelled, and [releases] counts release calls.
 */
class FakeOfflineTranslator(
    /** The answer [availability] returns; [OfflineAvailability.Ready] by default. */
    var availability: OfflineAvailability = OfflineAvailability.Ready,
    /** The outcome [prepare] returns; [OfflineAvailability.Ready] by default. */
    var preparation: OfflineAvailability = OfflineAvailability.Ready,
    /** The text deltas [translate] emits, in order. */
    var deltas: List<String> = emptyList(),
    /** When set, the terminal event after the deltas; `null` completes instead. */
    var failure: OfflineFailure? = null,
) : OfflineTranslator {

    /** Every `(sentence, language)` the translator was asked to translate, in order. */
    val translations: MutableList<Pair<String, String>> = mutableListOf()

    /** How many times [prepare] was called. */
    var prepares: Int = 0
        private set

    /** How many times [release] was called. */
    var releases: Int = 0
        private set

    /** How many streams a collector cancelled. */
    var cancelled: Int = 0
        private set

    /** Completes when a translation starts; a test awaits it before cancelling. */
    val started: CompletableDeferred<Unit> = CompletableDeferred()

    /** When set, the stream waits for it after the deltas instead of ending. */
    var gate: CompletableDeferred<Unit>? = null

    override fun availability(): OfflineAvailability = availability

    override fun prepare(): OfflineAvailability {
        prepares++
        return preparation
    }

    override fun translate(sentence: String, targetLanguage: String): Flow<OfflineTranslationEvent> = flow {
        translations += sentence to targetLanguage
        started.complete(Unit)
        try {
            deltas.forEach { delta -> emit(OfflineTranslationEvent.Delta(delta)) }
            gate?.await()
            failure?.let { reason -> emit(OfflineTranslationEvent.Failed(reason)) }
                ?: emit(OfflineTranslationEvent.Completed)
        } finally {
            if (!currentCoroutineContext().isActive) cancelled++
        }
    }

    override fun release() {
        releases++
    }
}
