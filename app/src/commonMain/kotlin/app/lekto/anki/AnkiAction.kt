package app.lekto.anki

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextDecoration
import app.lekto.text.AppMessage
import app.lekto.text.LocalAppTexts
import app.lekto.text.TextKey
import app.lekto.ui.TextAction

/** The test tag on a panel's send action, so both surfaces can prove the same control. */
internal const val ANKI_SEND_TAG: String = "anki-send"

/** The test tag on a panel's transient feedback line. */
internal const val ANKI_FEEDBACK_TAG: String = "anki-feedback"

/**
 * The per-word Anki controls a lookup or level panel renders (ticket #350): the
 * target deck, the deliberate send, whether one is in flight, and the last
 * outcome's line.
 *
 * The panel is only built when a word is **saved** and the bridge is available,
 * so `null` is the only "hidden" state a screen needs to handle. [sending] keeps
 * the action in place and disables it rather than removing it, so the footer does
 * not jump under the finger.
 */
data class AnkiPanel(
    val deckName: String,
    val onSend: () -> Unit,
    val sending: Boolean = false,
    val feedback: AnkiFeedback? = null,
)

/**
 * **Send to Anki**, the panel's secondary action (ticket #350; plates C1, C2): a
 * quiet [TextAction] with the words underlined, never a filled button, because
 * saving stays one gesture and sending is a second, deliberate one.
 *
 * [showDeck] adds the target deck beside the action — the Vocabulary panel names
 * where the word will land, while the reader's footer keeps to the action the
 * plate draws. The action keeps its place and greys while [AnkiPanel.sending].
 */
@Composable
internal fun AnkiSendAction(panel: AnkiPanel, modifier: Modifier = Modifier, showDeck: Boolean = false) {
    val texts = LocalAppTexts.current
    TextAction(
        onClick = panel.onSend,
        enabled = !panel.sending,
        modifier = modifier.testTag(ANKI_SEND_TAG),
    ) {
        Text(
            text = texts[TextKey.ANKI_SEND],
            style = MaterialTheme.typography.bodyMedium,
            color = if (panel.sending) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else {
                MaterialTheme.colorScheme.onSurface
            },
            textDecoration = TextDecoration.Underline,
        )
        if (showDeck) {
            Text(
                text = texts.message(AppMessage.of(TextKey.ANKI_DECK, panel.deckName)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * The transient outcome a send left inside its panel (ticket #350): added,
 * already there, the recognition fallback, or one line of failure. It is not its
 * own live region — the app's one polite region announces the same sentence
 * (issue #339) — and a failure says a reason the app wrote, never a provider's.
 */
@Composable
internal fun AnkiFeedbackLine(panel: AnkiPanel?, modifier: Modifier = Modifier) {
    val feedback = panel?.feedback ?: return
    Text(
        text = LocalAppTexts.current[feedback.key],
        style = MaterialTheme.typography.bodySmall,
        color = if (feedback.failed) {
            MaterialTheme.colorScheme.error
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        modifier = modifier.testTag(ANKI_FEEDBACK_TAG),
    )
}
