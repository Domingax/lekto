package app.lekto.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.lekto.theme.LektoRadii
import app.lekto.theme.LektoSpacing

/** The air inside a filled or outlined action: wide enough for a label, inside the 48 dp floor. */
private val ActionPaddingHorizontal = 20.dp
private val ActionPaddingVertical = 10.dp

/** The size an icon takes inside a control label, so a button's icon and its word share one line. */
internal val ACTION_ICON_SIZE = 18.dp

/** A header action's visible frame: close to the title's 32 dp line, inside the 48 dp touch target. */
private val CompactActionHeight = 36.dp
private val CompactActionPaddingHorizontal = 12.dp
private val CompactActionPaddingVertical = 6.dp

/** The container a disabled action paints, matching Material's own disabled tonal share. */
private const val DISABLED_CONTAINER_ALPHA = 0.12f

/** The ink a disabled action's label takes, matching Material's own content share. */
private const val DISABLED_CONTENT_ALPHA = 0.38f

/** The stroke of an outlined action's frame. */
private val OUTLINE_WIDTH = 1.dp

/**
 * The filled counterpart of [TextAction] (ADR-0053; docs/design.md §8): the one
 * primary action of a block — `Continue`, `Start reading`, `Sync now`, `Resume`.
 *
 * Material's own `Button` carries a ripple that starts at the centre of the
 * rectangle and cannot be configured per call, so the wrapper is the seam: the
 * press answers with the shared [Pressable] instead — the ink wash in white at
 * 28 % over the fill, the press-in, and the transient `0 6dp 16dp` shadow that
 * makes a primary control stand off the paper only while it is held. It is a
 * primary action, so it also carries the platform's haptic tick.
 *
 * [onClickLabel] names the action when the visible label is short; the role stays
 * a button, and a disabled action keeps the 48 dp target but answers nothing.
 *
 * [destructive] paints the act in the error colour (docs/design.md §2.4): the red
 * belongs to an irreversible choice, and a dialog's confirm is where it is
 * allowed to fill rather than tint the words.
 */
@Composable
@Suppress("LongParameterList") // A primary action's word, its state, its spoken name and its tick are independent.
internal fun FilledAction(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClickLabel: String? = null,
    haptic: Boolean = true,
    destructive: Boolean = false,
    content: @Composable RowScope.() -> Unit,
) {
    val theme = MaterialTheme.colorScheme
    val container = when {
        !enabled -> theme.onSurface.copy(alpha = DISABLED_CONTAINER_ALPHA)
        destructive -> theme.error
        else -> theme.primary
    }
    val ink = when {
        !enabled -> theme.onSurface.copy(alpha = DISABLED_CONTENT_ALPHA)
        destructive -> theme.onError
        else -> theme.onPrimary
    }
    Pressable(
        onClick = onClick,
        modifier = modifier.background(container, LektoRadii.Control),
        enabled = enabled,
        role = Role.Button,
        onClickLabel = onClickLabel,
        shape = LektoRadii.Control,
        lift = true,
        onInk = true,
        haptic = haptic,
    ) {
        ActionRow(ink = ink, content = content)
    }
}

/**
 * The outlined sibling of [FilledAction]: a secondary decision — the vault's
 * export and import, a connection test — that keeps the paper rather than taking
 * the ink. It shares the press answer, the 48 dp target and the radius, and it
 * takes no haptic tick because it is not the primary act.
 *
 * [compact] draws the frame at [CompactActionHeight] instead of the 48 dp target:
 * the header's Import and **Reload list** sit beside a 26 sp title, and a full
 * 48 dp frame reads as a second bar. The touch target stays 48 dp around the
 * smaller frame, so the thumb still gets its floor; only the visible border
 * shrinks (docs/design.md §7.1, §7.6, §9).
 */
@Composable
@Suppress("LongParameterList") // The same independent values [FilledAction] takes, without the tick.
internal fun OutlinedAction(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClickLabel: String? = null,
    compact: Boolean = false,
    content: @Composable RowScope.() -> Unit,
) {
    val theme = MaterialTheme.colorScheme
    val ink = if (enabled) theme.primary else theme.onSurface.copy(alpha = DISABLED_CONTENT_ALPHA)
    val outline = if (enabled) theme.outline else theme.onSurface.copy(alpha = DISABLED_CONTAINER_ALPHA)
    if (compact) {
        Pressable(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            role = Role.Button,
            onClickLabel = onClickLabel,
            shape = LektoRadii.Control,
        ) {
            ActionRow(
                ink = ink,
                modifier = Modifier
                    .heightIn(min = CompactActionHeight)
                    .border(OUTLINE_WIDTH, outline, LektoRadii.Control),
                horizontal = CompactActionPaddingHorizontal,
                vertical = CompactActionPaddingVertical,
                content = content,
            )
        }
    } else {
        Pressable(
            onClick = onClick,
            modifier = modifier.border(OUTLINE_WIDTH, outline, LektoRadii.Control),
            enabled = enabled,
            role = Role.Button,
            onClickLabel = onClickLabel,
            shape = LektoRadii.Control,
        ) {
            ActionRow(ink = ink, content = content)
        }
    }
}

/** An action's label row, in the ink its container calls for, with the air the identity gives a control. */
@Composable
@Suppress("LongParameterList") // A label's ink, frame, two paddings and content are one row's independent facts.
private fun ActionRow(
    ink: Color,
    modifier: Modifier = Modifier,
    horizontal: Dp = ActionPaddingHorizontal,
    vertical: Dp = ActionPaddingVertical,
    content: @Composable RowScope.() -> Unit,
) {
    CompositionLocalProvider(LocalContentColor provides ink) {
        Row(
            modifier = modifier.padding(horizontal = horizontal, vertical = vertical),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(LektoSpacing.BetweenRelatedLines),
            content = content,
        )
    }
}
