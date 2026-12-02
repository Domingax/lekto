package app.lekto.theme

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * What the platform's reduced-motion setting leaves of the interaction layer
 * (`docs/design.md` §8, §9; ADR-0053).
 *
 * A thumb still gets an answer: the ink wash stays, as a still tint under the
 * finger, because the ink is feedback rather than movement. Travel, scale and the
 * growing ripple are dropped, so a pushed screen, a sheet lift and the 0.972
 * press-in all resolve to their final frame. Nothing becomes unreachable and
 * every panel still appears.
 *
 * The policy is a plain value computed from the flag, so a surface can read it
 * without reaching for the platform and a test can supply either answer.
 */
data class MotionPolicy(val reduceMotion: Boolean) {

    /** The size a pressed surface takes; apply it only when [scaleEnabled]. */
    val pressedScale: Float get() = LektoMotion.PRESSED_SCALE

    /** Whether a press may scale the surface. */
    val scaleEnabled: Boolean get() = !reduceMotion

    /** Whether the ink wash may open from the finger; a still tint replaces it. */
    val rippleEnabled: Boolean get() = !reduceMotion

    /** Whether a screen, sheet or page may travel. */
    val travelEnabled: Boolean get() = !reduceMotion

    /** Whether the ink stays as a still tint under the finger. */
    val washIsStatic: Boolean get() = reduceMotion
}

/**
 * Whether the platform asks for reduced motion, read by the composition so a
 * surface never queries the platform itself. A test provides this local to drive
 * either policy; the app's entry points leave it at the platform's report.
 */
val LocalReduceMotion = staticCompositionLocalOf { reduceMotionByOs() }

/**
 * The platform's reduced-motion report: Android's animator setting, and on
 * desktop a system property because a window has no standard setting of its own.
 */
internal expect fun reduceMotionByOs(): Boolean
