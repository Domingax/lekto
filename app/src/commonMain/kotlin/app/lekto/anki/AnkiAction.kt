package app.lekto.anki

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import app.lekto.text.AppMessage
import app.lekto.text.LocalAppTexts
import app.lekto.text.TextKey
import app.lekto.theme.LektoSpacing
import app.lekto.ui.OutlinedAction

/** The test tag on a panel's send action, so both surfaces can prove the same control. */
internal const val ANKI_SEND_TAG: String = "anki-send"

/** The test tag on a panel's transient feedback line. */
internal const val ANKI_FEEDBACK_TAG: String = "anki-feedback"

/**
 * The per-word Anki controls a lookup or level panel renders (ticket #350): the
 * target deck, the deliberate send, and whether one is in flight.
 *
 * The panel is only built when a word is **saved** and the bridge is available,
 * so `null` is the only "hidden" state a screen needs to handle. [sending] keeps
 * the action in place and disables it rather than removing it, so the footer does
 * not jump under the finger.
 *
 * The last send's line is **not** part of the panel: a failed send demotes the
 * availability and takes the panel with it, while its line is the only thing that
 * can tell the reader why (ticket #438). It travels beside the panel.
 */
data class AnkiPanel(val deckName: String, val onSend: () -> Unit, val sending: Boolean = false)

/**
 * **Send to Anki**, the panel's secondary action (ticket #350; plates C1, C2;
 * ADR-0059): an outlined button, never a filled one — saving stays one gesture
 * and sending is a second, deliberate one. The compact frame keeps it on the
 * state line's scale.
 *
 * [showDeck] names the target deck under the action — the Vocabulary panel names
 * where the word will land, while the reader's footer keeps to the action the
 * plate draws. The action keeps its place and greys while [AnkiPanel.sending].
 */
@Composable
internal fun AnkiSendAction(panel: AnkiPanel, modifier: Modifier = Modifier, showDeck: Boolean = false) {
    val texts = LocalAppTexts.current
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(LektoSpacing.InsideLabelPair),
        horizontalAlignment = Alignment.Start,
    ) {
        OutlinedAction(
            onClick = panel.onSend,
            enabled = !panel.sending,
            modifier = Modifier.testTag(ANKI_SEND_TAG),
            compact = true,
        ) {
            Text(
                text = texts[TextKey.ANKI_SEND],
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        if (showDeck) {
            // The button's 48 dp target keeps its air below the 36 dp frame, so the
            // gap the eye sees is the label pair plus that invisible target air.
            Text(
                text = texts.message(AppMessage.of(TextKey.ANKI_DECK, panel.deckName)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * The transient outcome a send left for a word (ticket #350): added, already
 * there, the recognition fallback, or one line of failure. It is not its own live
 * region — the app's one polite region announces the same sentence (issue #339) —
 * and a failure says a reason the app wrote, never a provider's.
 *
 * It takes the line itself, not the panel it came from: a failure that meets an
 * unreachable bridge hides that panel, and the line has to outlive it (ticket
 * #438).
 */
@Composable
internal fun AnkiFeedbackLine(feedback: AnkiFeedback?, modifier: Modifier = Modifier) {
    feedback ?: return
    Text(
        text = LocalAppTexts.current[feedback.messageKey(LocalAnkiUnavailable.current)],
        style = MaterialTheme.typography.bodySmall,
        color = if (feedback.failed) {
            MaterialTheme.colorScheme.error
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        modifier = modifier.testTag(ANKI_FEEDBACK_TAG),
    )
}
