package app.lekto.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.lekto.text.LocalAppTexts
import app.lekto.text.TextKey
import app.lekto.theme.LektoRadii
import app.lekto.theme.LektoSpacing
import app.lekto.ui.icons.LektoIcons
import app.lekto.ui.icons.X
import kotlinx.coroutines.delay

/** The test tag on a snackbar's container, so a UI test can find the one that is showing. */
internal const val SNACKBAR_TAG: String = "snackbar"

/** The test tag on a snackbar's action, when the call site does not name its own. */
internal const val SNACKBAR_ACTION_TAG: String = "snackbar-action"

/** The test tag on a snackbar's visible close icon, when the call site does not name its own. */
internal const val SNACKBAR_CLOSE_TAG: String = "snackbar-close"

/** How long a snackbar without an action stays on a success (docs/design.md §8). */
internal const val SNACKBAR_AUTO_DISMISS_MILLIS: Long = 4_000L

/** The widest a snackbar grows on a wide window; the message stays one readable column. */
internal val SNACKBAR_MAX_WIDTH = 480.dp

/**
 * A transient message at the foot of a screen (docs/design.md §8; ADR-0059): the
 * identity's snackbar, built from the same press primitive as every other
 * control rather than Material's own `Snackbar`.
 *
 * It carries one message, an optional action and, on a pointer client, a visible
 * close. On a touch client the swipe is the dismissal and no close is drawn; the
 * same dismissal is exposed as an accessibility action, so a screen reader can
 * close it without the gesture. A pointer cannot swipe, so it gets the close.
 *
 * A snackbar with no action is a success: it leaves after
 * [SNACKBAR_AUTO_DISMISS_MILLIS]. A failure, and any snackbar that offers an
 * action, is shown with a `null` [autoDismissMillis] and stays until the reader
 * acts or dismisses it — a failure must not vanish before it is read. One
 * snackbar is shown at a time; the screen owns which one and the queue.
 *
 * The message is announced through the app's one live region, not a second one.
 * [actionTag] and [closeTag] let a screen keep the test tags its own controls
 * had before they moved into the bar.
 */
@Composable
@Suppress("LongParameterList") // The message, its optional action, its duration and its two tags are independent.
internal fun Snackbar(
    message: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    autoDismissMillis: Long? = null,
    tag: String = SNACKBAR_TAG,
    actionTag: String = SNACKBAR_ACTION_TAG,
    closeTag: String = SNACKBAR_CLOSE_TAG,
) {
    val texts = LocalAppTexts.current
    val announcer = LocalAnnouncer.current
    val closeLabel = texts[TextKey.CLOSE]
    var dismissed by remember(message) { mutableStateOf(false) }
    val dismiss = {
        if (!dismissed) {
            dismissed = true
            onDismiss()
        }
    }
    LaunchedEffect(message) { announcer?.announce(message) }
    LaunchedEffect(message, autoDismissMillis) {
        if (autoDismissMillis != null) {
            delay(autoDismissMillis)
            dismiss()
        }
    }
    val content: @Composable (Modifier) -> Unit = { layout ->
        SnackbarFrame(
            modifier = layout
                .testTag(tag)
                .semantics {
                    customActions = listOf(
                        CustomAccessibilityAction(closeLabel) {
                            dismiss()
                            true
                        },
                    )
                },
            message = {
                Text(
                    text = message,
                    color = MaterialTheme.colorScheme.inverseOnSurface,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            action = actionLabel?.let { label ->
                {
                    SnackbarAction(label, actionTag) { onAction?.invoke() }
                }
            },
            close = if (!touchClient) {
                {
                    SnackbarClose(closeLabel, closeTag, dismiss)
                }
            } else {
                null
            },
        )
    }
    if (touchClient) {
        val state = rememberSwipeToDismissBoxState()
        LaunchedEffect(state.currentValue) {
            if (state.currentValue != SwipeToDismissBoxValue.Settled) dismiss()
        }
        SwipeToDismissBox(
            state = state,
            backgroundContent = {},
            modifier = modifier,
        ) { content(Modifier.fillMaxWidth()) }
    } else {
        content(modifier)
    }
}

/**
 * The snackbar's container, separated from [Snackbar] so the screenshot lane can
 * record its shape with bars where the words would be (docs/design.md §8).
 */
@Composable
internal fun SnackbarFrame(
    modifier: Modifier = Modifier,
    message: @Composable () -> Unit,
    action: (@Composable () -> Unit)? = null,
    close: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.inverseSurface, LektoRadii.Control)
            .padding(
                start = LektoSpacing.InsidePanel,
                end = if (close != null) 4.dp else LektoSpacing.InsidePanel,
                top = 4.dp,
                bottom = 4.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f)) { message() }
        action?.invoke()
        close?.invoke()
    }
}

/** A snackbar's action: a quiet text control on the inverse surface, with the white ink wash. */
@Composable
private fun SnackbarAction(label: String, tag: String, onClick: () -> Unit) {
    Pressable(
        onClick = onClick,
        modifier = Modifier.testTag(tag),
        shape = LektoRadii.Control,
        onInk = true,
    ) {
        Text(
            text = label,
            color = MaterialTheme.colorScheme.inversePrimary,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(horizontal = LektoSpacing.BetweenRelatedLines),
        )
    }
}

/** The pointer client's close: the 48 dp circle the lookup sheet already uses. */
@Composable
private fun SnackbarClose(label: String, tag: String, onClick: () -> Unit) {
    Pressable(
        onClick = onClick,
        modifier = Modifier.size(LektoSpacing.TouchTarget).testTag(tag),
        shape = CircleShape,
        onInk = true,
    ) {
        Icon(
            imageVector = LektoIcons.X,
            contentDescription = label,
            tint = MaterialTheme.colorScheme.inverseOnSurface,
        )
    }
}
