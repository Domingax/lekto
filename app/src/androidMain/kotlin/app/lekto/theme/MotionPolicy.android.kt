package app.lekto.theme

import android.animation.ValueAnimator

/**
 * Android's animator setting is the platform's reduced-motion report: turning
 * animations off makes [ValueAnimator.areAnimatorsEnabled] false, so the app
 * drops travel, scale and the growing ripple but keeps the ink as a still tint
 * (`docs/design.md` §8, §9; ADR-0053).
 */
internal actual fun reduceMotionByOs(): Boolean = !ValueAnimator.areAnimatorsEnabled()
