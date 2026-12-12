package app.lekto.anki

import app.lekto.core.vocabulary.VocabularyEntry
import app.lekto.integrations.anki.AnkiBatchResult
import app.lekto.integrations.anki.AnkiSendResult
import app.lekto.integrations.anki.ankiDeckName
import app.lekto.text.AppMessage
import app.lekto.text.AppTexts
import app.lekto.text.TextKey

/**
 * The send controls for [entry], or `null` when the bridge is not available —
 * the one condition a panel needs, and the reason a word that is not saved shows
 * nothing. The deck is derived from the resolved language the same way the
 * bridge will name it, so the hint and the actual send cannot drift (ticket #350).
 *
 * It lives in the Anki package (issue #392): the reader's lookup panel and the
 * Vocabulary list both show it, so it belongs where the concept does.
 */
@Suppress("LongParameterList") // The availability, the library, the word, its send and the line it left.
internal fun ankiPanel(
    state: AnkiUiState,
    library: AnkiLibrary,
    entry: VocabularyEntry,
    sending: Boolean,
    feedback: AnkiFeedback?,
    send: (VocabularyEntry) -> Unit,
): AnkiPanel? = if (!state.available) {
    null
} else {
    AnkiPanel(
        deckName = ankiDeckName(library.languageFor(entry)),
        onSend = { send(entry) },
        sending = sending,
        feedback = feedback,
    )
}

/**
 * The one sentence the app's live region speaks for a finished batch (ticket
 * #351): the same three counts the sheet shows, so the sheet and the region
 * cannot drift — or, when the batch stopped at a whole-batch condition, that one
 * reason instead of counts that would hide why (ticket #353). A fallback the
 * sheet states is spoken too, and so is a card the choice could not suspend, so
 * the two receipts say the same thing (tickets #434, #438).
 */
internal fun bulkAnnouncement(texts: AppTexts, result: AnkiBatchResult, unavailable: AnkiUnavailable): String {
    val aborted = result.aborted
    return if (aborted != null) {
        texts[AnkiFeedback.of(AnkiSendResult.Failed(aborted)).messageKey(unavailable)]
    } else {
        val counts = if (result.fallbacks.isEmpty()) {
            texts.message(AppMessage.of(TextKey.ANKI_RESULT_ANNOUNCED, result.added, result.skipped, result.failed))
        } else {
            texts.message(
                AppMessage.of(
                    TextKey.ANKI_RESULT_FALLBACK_ANNOUNCED,
                    result.added,
                    result.skipped,
                    result.failed,
                    result.fallbacks.size,
                ),
            )
        }
        if (result.leftActive.isEmpty()) {
            counts
        } else {
            val leftActive = texts.count(
                result.leftActive.size,
                TextKey.ANKI_RESULT_LEFT_ACTIVE_ONE,
                TextKey.ANKI_RESULT_LEFT_ACTIVE,
            )
            "$counts $leftActive"
        }
    }
}
