package app.lekto.anki

import app.lekto.integrations.anki.AnkiFailure
import app.lekto.integrations.anki.AnkiSendResult
import app.lekto.text.TextKey

/**
 * The one line a send leaves in its panel (ticket #350), typed so the controller
 * never carries a provider message and the app renders every outcome in the
 * reader's language.
 *
 * It is deliberately not a live region of its own: the app's one polite region
 * announces the same sentence once (issue #339; docs/design.md §8), and there is
 * no toast, no undo and no dialog.
 */
enum class AnkiFeedback(val key: TextKey, val failed: Boolean = false) {

    /** The note was added with the cards the setting asked for. */
    SENT(TextKey.ANKI_SENT),

    /** The target deck already held this word. */
    ALREADY_THERE(TextKey.ANKI_ALREADY_THERE),

    /** A context card was asked for but the word has no context, so recognition was created. */
    FALLBACK(TextKey.ANKI_FALLBACK),

    /**
     * The note was added but the card the choice did not ask for could not be
     * suspended, so it is still active. The note is an addition, never a failure
     * (ticket #434); the sentence is the same one the batch sheet shows.
     */
    LEFT_ACTIVE(TextKey.ANKI_RESULT_LEFT_ACTIVE_ONE),

    /** Any failure the bridge did not name more precisely. */
    FAILED(TextKey.ANKI_FAILED, failed = true),

    /** AnkiDroid is absent or its API is disabled. */
    FAILED_UNAVAILABLE(TextKey.ANKI_FAILED_UNAVAILABLE, failed = true),

    /** The runtime permission was denied. */
    FAILED_PERMISSION(TextKey.ANKI_FAILED_PERMISSION, failed = true),

    /** An existing `Lekto` note type cannot be used. */
    FAILED_INCOMPATIBLE(TextKey.ANKI_FAILED_INCOMPATIBLE, failed = true),
    ;

    companion object {

        /**
         * The feedback [result] deserves. Every [AnkiFailure] maps to exactly one
         * line; a driver's own message never reaches the reader.
         */
        fun of(result: AnkiSendResult): AnkiFeedback = when (result) {
            is AnkiSendResult.Added -> addedFeedback(result)
            AnkiSendResult.AlreadyThere -> ALREADY_THERE
            is AnkiSendResult.Failed -> failureFeedback(result.reason)
        }

        private fun addedFeedback(result: AnkiSendResult.Added): AnkiFeedback = when {
            result.suspendFailed -> LEFT_ACTIVE
            result.fallbackToRecognition -> FALLBACK
            else -> SENT
        }

        private fun failureFeedback(reason: AnkiFailure): AnkiFeedback = when (reason) {
            AnkiFailure.UNAVAILABLE, AnkiFailure.BRIDGE_DISABLED -> FAILED_UNAVAILABLE
            AnkiFailure.PERMISSION_DENIED -> FAILED_PERMISSION
            AnkiFailure.INCOMPATIBLE_NOTE_TYPE -> FAILED_INCOMPATIBLE
            AnkiFailure.FAILED -> FAILED
        }
    }
}

/**
 * The line [this] renders with [unavailable]: the unreachable bridge is the one
 * outcome whose wording belongs to the platform, because AnkiDroid and
 * AnkiConnect are unreachable for different reasons (ticket #433). Every other
 * line is the same on both.
 */
internal fun AnkiFeedback.messageKey(unavailable: AnkiUnavailable): TextKey =
    if (this == AnkiFeedback.FAILED_UNAVAILABLE) unavailable.sendFailed else key
