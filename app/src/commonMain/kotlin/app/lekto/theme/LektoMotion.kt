package app.lekto.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * One cubic Bézier curve with its control points kept, so a motion token is
 * exact and a test can assert the design's numbers rather than approximate them
 * through the curve's output.
 */
data class MotionCurve(val x1: Float, val y1: Float, val x2: Float, val y2: Float) : Easing {

    private val curve: Easing = CubicBezierEasing(x1, y1, x2, y2)

    override fun transform(fraction: Float): Float = curve.transform(fraction)
}

/** One interval's length and curve: what a surface hands to an animation spec. */
data class MotionSpec(val durationMillis: Int, val easing: MotionCurve)

/**
 * The motion ledger of `docs/design.md` §8 and ADR-0053, named by the answer it
 * belongs to rather than by a raw millisecond, so no screen chooses its own
 * duration or curve. This is a token object, not a Compose theme slot.
 *
 * Motion only answers an action: nothing here runs at rest. The word is the one
 * exception and takes the 140 ms state layer of §2.3 rather than the [Ripple].
 */
@Suppress("MagicNumber") // The ledger's intervals and curves are the design's own numbers.
object LektoMotion {

    /** A surface presses in to [PRESSED_SCALE]. */
    val PressIn = MotionSpec(durationMillis = 90, easing = MotionCurve(0.3f, 0f, 0f, 1f))

    /** The release, with a slight overshoot above rest. */
    val PressOut = MotionSpec(durationMillis = 260, easing = MotionCurve(0.34f, 1.4f, 0.5f, 1f))

    /** The ink wash opening from the point touched to the far corner. */
    val Ripple = MotionSpec(durationMillis = 460, easing = MotionCurve(0.2f, 0.6f, 0.2f, 1f))

    /** A pushed screen enters from the trailing edge; its base travels [PUSH_PARALLAX]. */
    val Push = MotionSpec(durationMillis = 300, easing = MotionCurve(0.2f, 0f, 0f, 1f))

    /** A page turns, sliding by [PageSlide]. */
    val Page = MotionSpec(durationMillis = 300, easing = MotionCurve(0.2f, 0f, 0f, 1f))

    /**
     * The word's state layer: the wash and its 2 dp ring open under the finger
     * (`docs/design.md` §2.3). It is the one surface that does not take [Ripple]:
     * a ripple inside a line of prose reads as a defect.
     */
    val Word = MotionSpec(durationMillis = 140, easing = MotionCurve(0.25f, 0.1f, 0.25f, 1f))

    /** A sheet or panel rises. Its unmount waits for [SheetOut]. */
    val SheetIn = MotionSpec(durationMillis = 380, easing = MotionCurve(0.22f, 1f, 0.36f, 1f))

    /** A sheet or panel leaves. */
    val SheetOut = MotionSpec(durationMillis = 240, easing = MotionCurve(0.4f, 0f, 0.2f, 1f))

    /** The navigation indicator follows the chosen section. */
    val Nav = MotionSpec(durationMillis = 320, easing = MotionCurve(0.2f, 0.9f, 0.2f, 1f))

    /** One item of a shelf's entrance; each starts [STAGGER_STEP_MILLIS] after the last. */
    val Stagger = MotionSpec(durationMillis = 320, easing = MotionCurve(0.2f, 0f, 0f, 1f))

    /** The delay between two staggered items. */
    const val STAGGER_STEP_MILLIS: Int = 45

    /** How far the base layer travels behind a pushed screen, as a share of the push. */
    const val PUSH_PARALLAX: Float = 0.08f

    /** How far the entering page slides, in dp (the design's 22 px). */
    val PageSlide: Dp = 22.dp

    /** The size a pressed surface takes while the finger is down. */
    const val PRESSED_SCALE: Float = 0.972f

    /**
     * A primary press also answers with the platform's own haptic tick. It is an
     * event, not a duration: the prototype's 8 ms vibration is a browser idiom,
     * and the native client uses the platform's tick instead.
     */
    const val HAPTIC_TICK: Boolean = true
}
