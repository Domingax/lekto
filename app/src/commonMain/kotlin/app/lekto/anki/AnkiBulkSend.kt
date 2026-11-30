package app.lekto.anki

import app.lekto.core.text.WordKey
import app.lekto.core.vocabulary.VocabularyEntry
import app.lekto.integrations.anki.AnkiBatchResult
import app.lekto.integrations.anki.AnkiCards
import app.lekto.integrations.anki.AnkiSendRequest
import app.lekto.reader.MasteryController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * The bulk send (issue #344; ticket #351): the picked keys resolved to the
 * **Vault**'s own records, then handed to [AnkiController] off the UI thread.
 *
 * It carries the rules the per-word send already settled: a request starts from
 * `mastery.entryFor(key)`, never a row's pack-derived copy, because a derived
 * translation must not reach Anki (ticket #350); a key with no record is simply
 * not in the batch; and the port's own `sendAll` keeps going past a per-word
 * failure, so a partial batch still reports the rest. A whole-batch condition — a
 * denied permission, say — stops it and comes back as the batch's one refusal
 * (ticket #353).
 *
 * [onFinished] runs with the batch's result on the composition's thread, once per
 * send. [available] and [sending] are read here rather than by the screen, so a
 * second tap during a send is dropped instead of stacking a batch behind it; the
 * screen also disables **Send (n)** while [sending].
 */
@Suppress("LongParameterList") // The bridge, the library, the card setting, the Vault and the two receipts.
internal class AnkiBulkSend(
    private val bridge: AnkiController?,
    private val library: AnkiLibrary,
    private val cards: AnkiCards,
    private val mastery: MasteryController?,
    private val available: Boolean,
    private val scope: CoroutineScope,
    private val onStarted: () -> Unit,
    private val onFinished: (AnkiBatchResult) -> Unit,
) {

    /** Sends [selected] out of [entries], in the list's own order, when a send may happen. */
    fun send(entries: List<VocabularyEntry>, selected: Set<WordKey>, sending: Boolean) {
        val controller = bridge
        if (controller == null || !available || sending) return
        val requests = requests(entries, selected)
        if (requests.isEmpty()) return
        onStarted()
        scope.launch {
            val result = controller.sendAll(requests)
            onFinished(result)
        }
    }

    /** One request per visible picked word, from the stored entry, never the displayed row. */
    private fun requests(entries: List<VocabularyEntry>, selected: Set<WordKey>): List<AnkiSendRequest> =
        entries.filter { entry -> entry.key in selected }
            .mapNotNull { entry ->
                mastery?.entryFor(entry.key)?.let { stored -> library.sendRequest(stored, cards) }
            }
}
