package app.lekto.library

import androidx.compose.runtime.Composable
import app.lekto.core.book.Book
import app.lekto.text.AppMessage
import app.lekto.text.LocalAppTexts
import app.lekto.text.TextKey
import app.lekto.ui.ConfirmationDialog

/**
 * The delete confirmation, in the reader's app language (docs/design.md §8;
 * issue #131). Only the book's title identifies what goes: the file name is not
 * on the row any more (§7.1), and the title is the one name the reader knows.
 */
@Composable
internal fun BookDeleteDialog(target: Book, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val texts = LocalAppTexts.current
    ConfirmationDialog(
        title = texts.message(AppMessage.of(TextKey.DELETE_BOOK_TITLE, target.title)),
        confirmLabel = texts[TextKey.DELETE],
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    )
}

/**
 * The confirmation that removes the **Sample book** (issue #278; docs/design.md
 * §7.1, §8). Like the book's, it only asks until it is confirmed.
 */
@Composable
internal fun SampleDeleteDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val texts = LocalAppTexts.current
    ConfirmationDialog(
        title = texts[TextKey.SAMPLE_DELETE_TITLE],
        confirmLabel = texts[TextKey.REMOVE],
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    )
}

/** The one confirmation the shelf is asking about, or nothing when it asks about none. */
@Composable
internal fun DeleteConfirmation(pending: PendingDelete?, onConfirm: (PendingDelete) -> Unit, onDismiss: () -> Unit) {
    when (pending) {
        is PendingDelete.VaultBook -> BookDeleteDialog(
            target = pending.book,
            onConfirm = { onConfirm(pending) },
            onDismiss = onDismiss,
        )

        PendingDelete.Sample -> SampleDeleteDialog(
            onConfirm = { onConfirm(pending) },
            onDismiss = onDismiss,
        )

        null -> Unit
    }
}
