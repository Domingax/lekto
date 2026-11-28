package app.lekto.ui

import androidx.compose.foundation.clickable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role

/**
 * A click with no Material indication, for the surfaces the interaction layer has
 * not reached yet (ADR-0053; docs/design.md §8). A Material ripple starts at the
 * centre of the rectangle, not at the finger, and paints a second hover layer
 * where a row draws its own — so an unmigrated row is better still than a row
 * that ripples.
 *
 * [Pressable] is the surface that answers a press, and a screen moves to it as
 * its ticket lands; this modifier is retired with the last of them (#340). The
 * pointer still gets the pointing hand here, because the architecture suite
 * requires it of every clickable.
 *
 * [onClickLabel] names the action for a screen reader, so a row announces what
 * its tap does rather than an anonymous click.
 */
internal fun Modifier.plainClickable(
    enabled: Boolean = true,
    role: Role? = null,
    onClickLabel: String? = null,
    onClick: () -> Unit,
): Modifier = clickable(
    interactionSource = null,
    indication = null,
    enabled = enabled,
    role = role,
    onClickLabel = onClickLabel,
    onClick = onClick,
)
