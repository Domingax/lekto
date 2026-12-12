package app.lekto.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import app.lekto.text.LocalAppTexts
import app.lekto.text.TextKey
import app.lekto.theme.LektoSpacing

/** The test tag on a confirmation dialog's destructive confirm button. */
internal const val CONFIRM_DIALOG_CONFIRM_TAG: String = "confirm-dialog-confirm"

/** The test tag on a confirmation dialog's cancel button. */
internal const val CONFIRM_DIALOG_CANCEL_TAG: String = "confirm-dialog-cancel"

/**
 * The confirmation dialog `docs/design.md` prescribes for irreversible actions —
 * book deletion, vault migration (§2.4, §8): a title, an optional message in plain
 * language, and a cancel / destructive-confirm pair.
 *
 * It carries no state of its own, so the caller decides what each choice does and
 * the dialog cannot act before the user confirms. The two choices follow the
 * app's action vocabulary (ADR-0059): an outlined `Cancel` beside a filled
 * confirm, which takes the error colour because the act it performs cannot be
 * undone. The pair is centred, so a short dialog does not read as a form whose
 * actions hang off its right edge.
 */
@Suppress("LongParameterList") // A dialog's labels and its two choices; a bundle would only hide them.
@Composable
fun ConfirmationDialog(
    title: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    message: String? = null,
    modifier: Modifier = Modifier,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        // The title names the book, so it can wrap over several lines; one step below
        // the dialog's headline size keeps it a heading rather than a wall of serif.
        title = { Text(title, style = MaterialTheme.typography.titleMedium) },
        text = message?.let { text -> @Composable { Text(text) } },
        confirmButton = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(
                    LektoSpacing.BetweenRelatedLines,
                    Alignment.CenterHorizontally,
                ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedAction(
                    onClick = onDismiss,
                    modifier = Modifier.testTag(CONFIRM_DIALOG_CANCEL_TAG),
                ) {
                    Text(LocalAppTexts.current[TextKey.CANCEL])
                }
                FilledAction(
                    onClick = onConfirm,
                    modifier = Modifier.testTag(CONFIRM_DIALOG_CONFIRM_TAG),
                    destructive = true,
                ) {
                    Text(confirmLabel)
                }
            }
        },
        modifier = modifier,
    )
}
