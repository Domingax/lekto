package app.lekto.anki

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.lekto.core.vocabulary.VocabularyEntry
import app.lekto.text.AppTexts
import app.lekto.ui.Announcer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * The per-word send a lookup or Vocabulary panel raises (ticket #350): whether a
 * send is in flight and the one line the last one left, beside the call that
 * starts it.
 *
 * Both surfaces host this same object, so the reader and the list cannot drift in
 * how a send begins, what disables the action and what the live region says. It is
 * held with `remember`, because the state must survive the recomposition a
 * callback causes; [clear] drops the line when another word is opened or the
 * panel closes, so feedback never follows the reader to a word it is not about.
 * [library] is read when the send is built, so a listing that catches up
 * mid-session is the one the request resolves against.
 */
@Suppress("LongParameterList") // The controller, library, scope, announcer, texts and platform words are independent.
internal class AnkiWordSend(
    private val controller: AnkiController?,
    private val library: () -> AnkiLibrary,
    private val scope: CoroutineScope,
    private val announce: Announcer?,
    private val texts: AppTexts,
    private val unavailable: AnkiUnavailable,
) {

    /** Whether a send is in flight; the action keeps its place and greys rather than disappearing. */
    var sending by mutableStateOf(false)
        private set

    /** The one line the last send left, or `null` while there is nothing to say. */
    var feedback by mutableStateOf<AnkiFeedback?>(null)
        private set

    /** Drops the last line, because the panel now belongs to another word or is closing. */
    fun clear() {
        feedback = null
    }

    /** Sends [word] when a bridge exists and no send is already in flight. */
    operator fun invoke(word: VocabularyEntry) {
        val controller = controller ?: return
        if (sending) return
        sending = true
        feedback = null
        scope.launch {
            val line = AnkiFeedback.of(controller.send(library().sendRequest(word, controller.cards)))
            feedback = line
            sending = false
            announce?.announce(texts[line.messageKey(unavailable)])
        }
    }
}
