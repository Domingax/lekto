package app.lekto.integrations.offlinetranslation

import app.lekto.core.offline.OFFLINE_TRANSLATOR_MEMORY_FLOOR_BYTES
import app.lekto.core.offline.OfflineAvailability
import app.lekto.core.offline.OfflineFailure
import app.lekto.core.offline.OfflineTranslationEvent
import app.lekto.core.offline.OfflineTranslator
import app.lekto.core.offline.offlineTranslationPrompt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * The [OfflineTranslator] adapter over an [Engine] (ticket #369). It owns
 * availability, the prompt, the event order, cancellation and release, and knows
 * nothing about the engine implementation; a fake engine drives its tests on the
 * host, so the 1.26 GB model is never needed in CI.
 *
 * Generation is serialised on one [Mutex] because the engine is process-global,
 * and the blocking call runs on the injected [dispatcher] so the caller never
 * blocks the UI. Every engine failure is mapped to an [OfflineFailure] before it
 * reaches the caller.
 */
@Suppress("SwallowedException") // Every engine throwable is mapped to a typed OfflineFailure; the port never throws.
internal class LlamatikOfflineTranslator(
    private val engine: Engine?,
    private val modelPath: () -> String?,
    private val totalMemoryBytes: Long?,
    private val dispatcher: CoroutineDispatcher,
) : OfflineTranslator {

    private val generation = Mutex()
    private var loadedPath: String? = null

    override fun availability(): OfflineAvailability {
        val path = modelPath()?.takeIf { candidate -> candidate.isNotBlank() }
        return when {
            engine == null -> OfflineAvailability.Unusable(OfflineFailure.EngineUnavailable)
            path == null || !modelFileExists(path) -> OfflineAvailability.NotInstalled
            isBelowMemoryFloor() -> OfflineAvailability.BelowMemoryFloor(OFFLINE_TRANSLATOR_MEMORY_FLOOR_BYTES)
            else -> OfflineAvailability.Ready
        }
    }

    override fun prepare(): OfflineAvailability {
        val state = availability()
        val activeEngine = engine
        val path = modelPath()
        return when {
            state != OfflineAvailability.Ready -> state
            activeEngine == null -> OfflineAvailability.Unusable(OfflineFailure.EngineUnavailable)
            path == null -> OfflineAvailability.NotInstalled
            loadedPath == path -> OfflineAvailability.Ready
            else -> load(activeEngine, path)
        }
    }

    override fun translate(sentence: String, targetLanguage: String): Flow<OfflineTranslationEvent> = callbackFlow {
        val engine = engine
        val availability = prepare()
        if (engine == null || availability != OfflineAvailability.Ready) {
            trySend(OfflineTranslationEvent.Failed(failureOf(availability)))
            close()
            return@callbackFlow
        }
        val prompt = offlineTranslationPrompt(sentence, targetLanguage)
        val finished = CompletableDeferred<Unit>()
        val worker = launch(dispatcher) {
            val failure = generate(engine, prompt) { delta ->
                trySend(OfflineTranslationEvent.Delta(delta))
            }
            finished.complete(Unit)
            trySend(failure?.let(OfflineTranslationEvent::Failed) ?: OfflineTranslationEvent.Completed)
            close()
        }
        awaitClose {
            if (!finished.isCompleted) engine.cancel()
            worker.cancel()
        }
    }

    override fun release() {
        if (loadedPath == null) return
        loadedPath = null
        try {
            engine?.unload()
        } catch (ignored: OutOfMemoryError) {
            // Releasing can never fail the caller; there is nothing left to free.
        } catch (ignored: Throwable) {
            // The handle may already be gone; the port promises no exception.
        }
    }

    private fun load(engine: Engine, path: String): OfflineAvailability = try {
        if (engine.load(path)) {
            loadedPath = path
            OfflineAvailability.Ready
        } else {
            OfflineAvailability.Unusable(OfflineFailure.LoadFailed)
        }
    } catch (outOfMemory: OutOfMemoryError) {
        OfflineAvailability.Unusable(OfflineFailure.OutOfMemory)
    } catch (ignored: Throwable) {
        OfflineAvailability.Unusable(OfflineFailure.LoadFailed)
    }

    private suspend fun generate(engine: Engine, prompt: String, onDelta: (String) -> Unit): OfflineFailure? =
        generation.withLock { generateNow(engine, prompt, onDelta) }

    private fun generateNow(engine: Engine, prompt: String, onDelta: (String) -> Unit): OfflineFailure? {
        var reported: OfflineFailure? = null
        return try {
            val completed = engine.generate(prompt, onDelta) { reported = OfflineFailure.LoadFailed }
            reported ?: if (completed) null else OfflineFailure.LoadFailed
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (outOfMemory: OutOfMemoryError) {
            OfflineFailure.OutOfMemory
        } catch (ignored: Throwable) {
            OfflineFailure.LoadFailed
        }
    }

    private fun isBelowMemoryFloor(): Boolean =
        totalMemoryBytes != null && totalMemoryBytes < OFFLINE_TRANSLATOR_MEMORY_FLOOR_BYTES

    private fun failureOf(availability: OfflineAvailability): OfflineFailure = when (availability) {
        OfflineAvailability.Ready -> OfflineFailure.LoadFailed
        OfflineAvailability.NotInstalled -> OfflineFailure.Missing
        is OfflineAvailability.BelowMemoryFloor -> OfflineFailure.OutOfMemory
        is OfflineAvailability.Unusable -> availability.reason
    }
}
