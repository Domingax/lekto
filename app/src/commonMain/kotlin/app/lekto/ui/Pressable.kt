package app.lekto.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.lekto.theme.FeedbackInk
import app.lekto.theme.LektoMotion
import app.lekto.theme.LektoRadii
import app.lekto.theme.LektoSpacing
import app.lekto.theme.LocalReduceMotion
import app.lekto.theme.MotionPolicy
import kotlin.math.hypot
import kotlin.math.max

/** The size a surface takes while nothing presses it. */
private const val RESTING_SCALE = 1f

/** The ink a lifted surface's shadow takes: the design's `0 6dp 16dp` at 10 % ink (docs/design.md §4, §8). */
private const val LIFT_SHADOW_ALPHA = 0.10f

/** How far a lifted surface stands off its paper while the finger is down. */
internal val LIFT_ELEVATION: Dp = 6.dp

/** The stroke a keyboard's focus ring takes, drawn inside the surface's edge. */
private val FOCUS_RING_WIDTH: Dp = 2.dp

/** The first frame an ink wash runs from: no ink, no radius. */
private const val WASH_START = 0f

/** The frame an ink wash ends on: the farthest corner, no ink left. */
private const val WASH_END = 1f

/**
 * The one press primitive of the interaction layer (ADR-0053; docs/design.md §8):
 * a surface answers a press with an ink wash from the finger, a press-in to
 * [LektoMotion.PRESSED_SCALE] and, if it asks for one, a transient lift and the
 * platform's haptic tick.
 *
 * The wash is the paper's own ink at its measured share ([FeedbackInk]) and opens
 * from [PressInteraction.Press.pressPosition] to the farthest corner over
 * [LektoMotion.Ripple], fading as it arrives. It is drawn in the draw phase, so
 * no recomposition moves the text under the finger. [onInk] swaps it for white at
 * 28 %, because ink on ink is invisible on a filled control.
 *
 * [ripple] false keeps the press-in and the lift and paints no wash while motion
 * is allowed, for a surface whose own artwork must stay untouched under the
 * finger. Under reduced motion, where the press-in and the lift are dropped, it
 * still paints the ink as a still tint, so it is never silent. [lift] adds the
 * transient `0 6dp 16dp` shadow while the finger is down and nothing at rest.
 *
 * The target is never smaller than the 48 dp floor (§9), the pointer gets the
 * pointing hand, and a keyboard gets a focus ring — a thumb never paints one,
 * because [LocalInputModeManager] says which input is in charge. A disabled
 * surface never washes, scales, lifts or ticks; it keeps the arrow cursor and no
 * click semantics.
 *
 * The Material indication is always `null`: the ripple that starts at the centre
 * of a rectangle is the visual language ADR-0053 rejected. [haptic] is the native
 * tick a primary action may carry; rows do not ask for it.
 */
@Composable
@Suppress("LongParameterList") // A press's action, its shape, its three answers and its semantics are independent.
internal fun Pressable(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    role: Role? = Role.Button,
    onClickLabel: String? = null,
    shape: Shape = LektoRadii.Control,
    ripple: Boolean = true,
    lift: Boolean = false,
    onInk: Boolean = false,
    haptic: Boolean = false,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable () -> Unit,
) {
    val gesture = Modifier
        .handCursor(enabled)
        .clickable(
            interactionSource = interactionSource,
            // The ink below is this surface's answer; Material's centre-started
            // ripple is the second language ADR-0053 rejected.
            indication = null,
            enabled = enabled,
            role = role,
            onClickLabel = onClickLabel,
            onClick = onClick,
        )
    PressSurface(
        gesture = gesture,
        modifier = modifier,
        interactionSource = interactionSource,
        enabled = enabled,
        shape = shape,
        ripple = ripple,
        lift = lift,
        onInk = onInk,
        haptic = haptic,
        contentAlignment = contentAlignment,
        content = content,
    )
}

/**
 * The choosing variant of [Pressable] (a radio, a tab): the same answer, with the
 * `selected` state and the call site's role kept so a screen reader hears a
 * choice rather than a button. [onClick] reads the same as a `selectable`'s,
 * because the choice is the tap.
 */
@Composable
@Suppress("LongParameterList") // The same independent values [Pressable] takes, plus the state it keeps.
internal fun SelectablePressable(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    role: Role? = Role.RadioButton,
    shape: Shape = LektoRadii.Control,
    ripple: Boolean = true,
    lift: Boolean = false,
    onInk: Boolean = false,
    haptic: Boolean = false,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable () -> Unit,
) {
    val gesture = Modifier
        .handCursor(enabled)
        .selectable(
            selected = selected,
            interactionSource = interactionSource,
            // The ink below is this surface's answer; Material's centre-started
            // ripple is the second language ADR-0053 rejected.
            indication = null,
            enabled = enabled,
            role = role,
            onClick = onClick,
        )
    PressSurface(
        gesture = gesture,
        modifier = modifier,
        interactionSource = interactionSource,
        enabled = enabled,
        shape = shape,
        ripple = ripple,
        lift = lift,
        onInk = onInk,
        haptic = haptic,
        contentAlignment = contentAlignment,
        content = content,
    )
}

/**
 * The set variant of [Pressable] (a checkbox): [checked] and [onCheckedChange]
 * keep the `checked` state and the toggle role, so a filter chip still announces
 * whether it is on.
 */
@Composable
@Suppress("LongParameterList") // The same independent values [Pressable] takes, plus the state it keeps.
internal fun ToggleablePressable(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    role: Role? = Role.Checkbox,
    shape: Shape = LektoRadii.Control,
    ripple: Boolean = true,
    lift: Boolean = false,
    onInk: Boolean = false,
    haptic: Boolean = false,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable () -> Unit,
) {
    val gesture = Modifier
        .handCursor(enabled)
        .toggleable(
            value = checked,
            interactionSource = interactionSource,
            // The ink below is this surface's answer; Material's centre-started
            // ripple is the second language ADR-0053 rejected.
            indication = null,
            enabled = enabled,
            role = role,
            onValueChange = onCheckedChange,
        )
    PressSurface(
        gesture = gesture,
        modifier = modifier,
        interactionSource = interactionSource,
        enabled = enabled,
        shape = shape,
        ripple = ripple,
        lift = lift,
        onInk = onInk,
        haptic = haptic,
        contentAlignment = contentAlignment,
        content = content,
    )
}

/**
 * What all three variants share: the state a press drives, the draw it paints and
 * the layer that scales and lifts it. [gesture] is the call site's semantics —
 * a click, a choice or a toggle — already carrying the hand cursor.
 */
@Composable
@Suppress("LongParameterList") // One press's gesture, its state and its three answers; a bundle would hide them.
private fun PressSurface(
    gesture: Modifier,
    modifier: Modifier,
    interactionSource: MutableInteractionSource,
    enabled: Boolean,
    shape: Shape,
    ripple: Boolean,
    lift: Boolean,
    onInk: Boolean,
    haptic: Boolean,
    contentAlignment: Alignment,
    content: @Composable () -> Unit,
) {
    val policy = MotionPolicy(LocalReduceMotion.current)
    val theme = MaterialTheme.colorScheme
    val feedback = rememberPressFeedback(interactionSource, ripple, policy, enabled, haptic)
    val scale by animateFloatAsState(
        targetValue = pressScale(feedback.pressed, policy),
        animationSpec = pressSpec(feedback.pressed),
        label = "press-scale",
    )
    val elevation by animateDpAsState(
        targetValue = pressLift(feedback.pressed, lift, policy),
        animationSpec = pressSpec(feedback.pressed),
        label = "press-lift",
    )
    var focused by remember { mutableStateOf(false) }
    val ring = showFocusRing(focused, enabled, LocalInputModeManager.current.inputMode)
    val inks = pressInks(theme, onInk)
    Box(
        // The scale and the shadow wrap the caller's own decoration too — a
        // filled action's background has to press in with its label, not sit
        // still under a shrinking one. The clip then shapes both, and the wash is
        // drawn over the fill but under the content.
        modifier = Modifier
            .pressLayer(scale, elevation, shape, lift, theme)
            .clip(shape)
            .then(modifier)
            .defaultMinSize(minWidth = LektoSpacing.TouchTarget, minHeight = LektoSpacing.TouchTarget)
            .onFocusChanged { focused = it.isFocused }
            .then(gesture)
            .drawBehind { drawInk(feedback, policy, ripple, inks.wash) }
            .then(if (ring) Modifier.border(FOCUS_RING_WIDTH, inks.ring, shape) else Modifier),
        contentAlignment = contentAlignment,
        content = { content() },
    )
}

/**
 * The live state of one press: whether it is down, where it landed and how far its
 * wash has opened. It is one value so the surface reads it rather than repeating
 * three collectors, and every field is a state the draw phase observes.
 */
private class PressFeedback(val pressed: Boolean, val origin: Offset, val wash: Animatable<Float, *>)

/** Collects a press's three answers and fires the platform tick once for each press. */
@Composable
@Suppress("LongParameterList") // The source, the two answers it may carry, and the surface's own state.
private fun rememberPressFeedback(
    interactionSource: MutableInteractionSource,
    ripple: Boolean,
    policy: MotionPolicy,
    enabled: Boolean,
    haptic: Boolean,
): PressFeedback {
    val pressed by interactionSource.collectIsPressedAsState()
    val tick = rememberHapticTick()
    var origin by remember { mutableStateOf(Offset.Unspecified) }
    val wash = remember { Animatable(WASH_START) }
    // The finger's position reaches this collector; the draw phase reads it from
    // the state, so nothing between the two recomposes the content.
    LaunchedEffect(interactionSource, ripple, policy.rippleEnabled) {
        interactionSource.interactions.collect { interaction ->
            if (interaction is PressInteraction.Press) {
                origin = interaction.pressPosition
                if (ripple && policy.rippleEnabled) {
                    wash.snapTo(WASH_START)
                    wash.animateTo(
                        targetValue = WASH_END,
                        animationSpec = tween(
                            durationMillis = LektoMotion.Ripple.durationMillis,
                            easing = LektoMotion.Ripple.easing,
                        ),
                    )
                }
            }
        }
    }
    LaunchedEffect(pressed) {
        if (pressed && enabled && haptic) tick()
    }
    return PressFeedback(pressed, origin, wash)
}

/**
 * The layer that carries the press-in and, while the finger is down, the
 * transient shadow of a lifted surface. Its properties are the identity's at rest,
 * so no shadow is painted until a press asks for one.
 */
@Suppress("LongParameterList") // The layer's four moving values and the paper its shadow takes.
private fun Modifier.pressLayer(
    scale: Float,
    elevation: Dp,
    shape: Shape,
    lift: Boolean,
    theme: ColorScheme,
): Modifier = graphicsLayer {
    scaleX = scale
    scaleY = scale
    shadowElevation = elevation.toPx()
    this.shape = shape
    clip = false
    if (lift) {
        val shadow = theme.onBackground.copy(alpha = LIFT_SHADOW_ALPHA)
        ambientShadowColor = shadow
        spotShadowColor = shadow
    }
}

/**
 * The ink wash, in the draw phase: a circle from the finger to the farthest
 * corner, fading as it arrives. Reduced motion keeps the answer and drops the
 * travel, so the same ink is one still tint while the finger is down
 * (docs/design.md §8).
 */
private fun DrawScope.drawInk(feedback: PressFeedback, policy: MotionPolicy, ripple: Boolean, colour: Color) {
    val growing = policy.rippleEnabled
    val progress = inkProgress(feedback, ripple, growing)
    if (progress <= WASH_START) return
    val centre = inkCentre(feedback.origin, center)
    val geometry = WashGeometry(centre, size, progress, growing)
    drawCircle(
        color = colour.copy(alpha = colour.alpha * geometry.opacity),
        radius = geometry.radius,
        center = centre,
    )
}

/**
 * How far the wash has opened, or [WASH_START] when there is nothing to paint: a
 * surface that answers its press with a lift instead of a wash, or one whose
 * growing wash has already reached the far corner and faded out. Reduced motion
 * keeps the still tint at its full size — including on a surface that does not
 * ripple — because travel and shadow are what it drops, not the answer.
 */
private fun inkProgress(feedback: PressFeedback, ripple: Boolean, growing: Boolean): Float = when {
    // With motion allowed, a lift-only surface stays clean over its art.
    !ripple && growing -> WASH_START

    growing && feedback.wash.value >= WASH_END -> WASH_START

    growing -> feedback.wash.value

    feedback.pressed -> WASH_END

    else -> WASH_START
}

/** Where the wash starts: the finger, or the middle when the platform reported no position. */
private fun inkCentre(origin: Offset, fallback: Offset): Offset =
    if (origin.x.isFinite() && origin.y.isFinite()) origin else fallback

/** The reach and the ink left at one frame of the wash, from the origin to the farthest corner. */
private class WashGeometry(centre: Offset, size: Size, progress: Float, growing: Boolean) {
    private val farthest: Float = hypot(
        max(centre.x, size.width - centre.x),
        max(centre.y, size.height - centre.y),
    )

    /** The radius the wash has reached: to the farthest corner while growing, or all of it at once. */
    val radius: Float = if (growing) farthest * progress else farthest

    /** How much ink is left: the wash fades as it arrives, a still tint does not. */
    val opacity: Float = if (growing) WASH_END - progress else WASH_END
}

/** Whether a surface has to paint the keyboard's ring: only a keyboard draws one, never a thumb. */
private fun showFocusRing(focused: Boolean, enabled: Boolean, mode: InputMode): Boolean =
    focused && enabled && mode == InputMode.Keyboard

/**
 * The two colours a press paints: the wash — the paper's own ink at its measured
 * share, or white over a filled control — and the keyboard ring's ink, which is
 * the paper's ink except over that same fill.
 */
private class PressInks(val wash: Color, val ring: Color)

/** The colours a press paints on [theme], given whether its surface is already inked. */
private fun pressInks(theme: ColorScheme, onInk: Boolean): PressInks = if (onInk) {
    PressInks(wash = FeedbackInk.OnInk, ring = theme.onPrimary)
} else {
    PressInks(wash = FeedbackInk.of(theme).press(theme.onBackground), ring = theme.onBackground)
}

/** The size a press puts on a surface: only when the platform lets it move. */
internal fun pressScale(pressed: Boolean, policy: MotionPolicy): Float =
    if (pressed && policy.scaleEnabled) policy.pressedScale else RESTING_SCALE

/** The lift a press puts under a surface: only when it asked for one and motion is allowed. */
internal fun pressLift(pressed: Boolean, lift: Boolean, policy: MotionPolicy): Dp =
    if (pressed && lift && policy.scaleEnabled) LIFT_ELEVATION else 0.dp

/** The interval a press or its release runs over: in for the press, out with the overshoot for the release. */
private fun <T> pressSpec(pressed: Boolean) = tween<T>(
    durationMillis = if (pressed) LektoMotion.PressIn.durationMillis else LektoMotion.PressOut.durationMillis,
    easing = if (pressed) LektoMotion.PressIn.easing else LektoMotion.PressOut.easing,
)
