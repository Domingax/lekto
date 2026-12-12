package app.lekto.anki

import androidx.compose.runtime.staticCompositionLocalOf
import app.lekto.integrations.anki.AnkiAvailability
import app.lekto.text.TextKey

/**
 * The lines a platform shows when its Anki driver cannot reach Anki (ticket
 * #433). They are [TextKey]s rather than sentences: the driver reports a typed
 * availability, the composition root names the platform's wording, and the
 * reader's **app language** still renders it (ADR-0034).
 *
 * Android and desktop do not mean the same thing by "unavailable": there
 * AnkiDroid may be absent or its API switched off, here AnkiConnect may be
 * missing or Anki closed, and the app cannot tell those apart. Keeping the words
 * with the platform entry point is what stops one platform's nouns appearing on
 * the other.
 *
 * [row] is the Settings index's reason in place of the card choice; it is
 * `null` only when the bridge is [AnkiAvailability.AVAILABLE]. [sendFailed] is
 * the line a panel leaves when a send meets an unreachable bridge.
 */
data class AnkiUnavailable(val row: (AnkiAvailability) -> TextKey?, val sendFailed: TextKey) {

    companion object {

        /**
         * The AnkiDroid lines the app shipped before desktop had a driver, kept
         * as the default so a build that wires no copy — and every screen test —
         * still reads as Android does.
         */
        val Default: AnkiUnavailable = AnkiUnavailable(
            row = { availability ->
                when (availability) {
                    AnkiAvailability.UNAVAILABLE -> TextKey.ANKI_APP_UNAVAILABLE
                    AnkiAvailability.API_DISABLED -> TextKey.ANKI_API_DISABLED
                    AnkiAvailability.AVAILABLE -> null
                }
            },
            sendFailed = TextKey.ANKI_FAILED_UNAVAILABLE,
        )
    }
}

/**
 * The line set of the platform this composition was handed. The root provides
 * `AppEnvironment.ankiUnavailable` here, so no screen or panel hard-codes one
 * platform's wording (ticket #433).
 */
val LocalAnkiUnavailable = staticCompositionLocalOf { AnkiUnavailable.Default }
