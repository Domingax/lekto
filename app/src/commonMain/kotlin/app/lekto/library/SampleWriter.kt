package app.lekto.library

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.lekto.core.book.Library
import app.lekto.text.AppMessage
import app.lekto.text.TextKey
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The one funnel for the **Sample book**'s writes (issue #408): the first
 * launch's language answer materialises the sample through it, and the shelf's
 * removal dismisses it through it too, so the blocking derived-store write runs
 * on [dispatcher] once and the shelf is re-read once.
 *
 * It is the exact counterpart of [app.lekto.vocabulary.VocabularyWriter]
 * (ADR-0062): the **Guide** names this writer, never a screen controller, and a
 * failure becomes one honest line rather than an exception in a composition.
 * [onShelfChanged] is the **Library** controller's refresh, raised after every
 * attempt — a landed write moved a row, a refused one must leave the shelf in
 * the state it could actually write.
 */
class SampleWriter(
    private val library: Library,
    private val dispatcher: CoroutineDispatcher,
    private val scope: CoroutineScope,
    private val onShelfChanged: () -> Unit,
) {

    /**
     * The one line a failed sample write leaves, or `null` once a write lands or
     * the reader dismisses it. The shelf renders it above its rows and never as
     * a row pointing at files that were not written (issue #278).
     */
    var failure by mutableStateOf<AppMessage?>(null)
        private set

    /**
     * Materialises [language]'s **Sample book** off the main thread. A second
     * call — the reader adding a language in Settings — still holds one sample,
     * because the **Library** replaces it rather than adding a second.
     */
    fun materialise(language: String) {
        write(TextKey.LIBRARY_SAMPLE_FAILED) { library.materialise(language) }
    }

    /** Removes the sample with [bookId] off the main thread; one confirmation is the screen's. */
    fun dismiss(bookId: String) {
        write(TextKey.LIBRARY_SAMPLE_REMOVE_FAILED) { library.remove(bookId) }
    }

    /** Clears the failure line, so the shelf is usable after a refusal. */
    fun dismissFailure() {
        failure = null
    }

    @Suppress("TooGenericExceptionCaught") // Any write failure becomes one line; the shelf stays usable.
    private fun write(failed: TextKey, action: () -> Unit) {
        scope.launch {
            failure = try {
                withContext(dispatcher) { action() }
                null
            } catch (_: Exception) { // The failure is the fact, not its reason: the reader gets one honest line.
                AppMessage.of(failed)
            }
            onShelfChanged()
        }
    }
}
