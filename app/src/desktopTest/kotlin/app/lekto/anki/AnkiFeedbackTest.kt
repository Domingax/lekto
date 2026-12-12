package app.lekto.anki

import app.lekto.desktopAnkiUnavailable
import app.lekto.integrations.anki.AnkiFailure
import app.lekto.integrations.anki.AnkiSendResult
import app.lekto.text.TextKey
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * The one line a send leaves in its panel (issue #344; ticket #350): every typed
 * outcome maps to exactly one localised sentence, and no provider message ever
 * reaches the reader.
 */
class AnkiFeedbackTest {

    @Test
    fun `every send outcome maps to one localised line`() {
        assertEquals(AnkiFeedback.SENT, AnkiFeedback.of(AnkiSendResult.Added(true, true, false)))
        assertEquals(AnkiFeedback.FALLBACK, AnkiFeedback.of(AnkiSendResult.Added(true, false, true)))
        assertEquals(AnkiFeedback.ALREADY_THERE, AnkiFeedback.of(AnkiSendResult.AlreadyThere))

        AnkiFailure.entries.forEach { failure ->
            assertNotNull(AnkiFeedback.of(AnkiSendResult.Failed(failure)), "no line for $failure")
        }
        assertEquals(AnkiFeedback.FAILED_UNAVAILABLE, AnkiFeedback.of(AnkiSendResult.Failed(AnkiFailure.UNAVAILABLE)))
        assertEquals(
            AnkiFeedback.FAILED_UNAVAILABLE,
            AnkiFeedback.of(AnkiSendResult.Failed(AnkiFailure.BRIDGE_DISABLED)),
        )
        assertEquals(
            AnkiFeedback.FAILED_PERMISSION,
            AnkiFeedback.of(AnkiSendResult.Failed(AnkiFailure.PERMISSION_DENIED)),
        )
        assertEquals(
            AnkiFeedback.FAILED_INCOMPATIBLE,
            AnkiFeedback.of(AnkiSendResult.Failed(AnkiFailure.INCOMPATIBLE_NOTE_TYPE)),
        )
        assertEquals(AnkiFeedback.FAILED, AnkiFeedback.of(AnkiSendResult.Failed(AnkiFailure.FAILED)))
    }

    @Test
    fun `the failure lines are distinct and only failures are marked`() {
        val failures = AnkiFeedback.entries.filter { feedback -> feedback.failed }

        assertEquals(failures.size, failures.map(AnkiFeedback::key).distinct().size)
        assertTrue(
            failures.none { feedback ->
                feedback in
                    setOf(AnkiFeedback.SENT, AnkiFeedback.ALREADY_THERE, AnkiFeedback.FALLBACK)
            },
        )
        assertEquals(TextKey.ANKI_SENT, AnkiFeedback.SENT.key)
    }

    @Test
    fun `the unreachable line is the platform's, and every other line is shared`() {
        // The driver cannot know whether AnkiDroid or AnkiConnect is missing, so
        // the composition root supplies that one sentence (ticket #433).
        val unreachable = AnkiFeedback.of(AnkiSendResult.Failed(AnkiFailure.UNAVAILABLE))

        assertEquals(TextKey.ANKI_FAILED_UNAVAILABLE, unreachable.key)
        assertEquals(TextKey.ANKI_UNAVAILABLE, unreachable.messageKey(desktopAnkiUnavailable))
        assertEquals(TextKey.ANKI_SENT, AnkiFeedback.SENT.messageKey(desktopAnkiUnavailable))
    }
}
