package app.lekto.ui

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.ui.unit.IntOffset
import app.lekto.theme.LektoMotion
import app.lekto.theme.MotionPolicy
import kotlin.math.roundToInt

/**
 * The move a screen makes when it is pushed onto the app (`docs/design.md` §8,
 * §9; ADR-0053): the arriving screen enters from the trailing edge while the
 * screen it covers travels [LektoMotion.PUSH_PARALLAX] behind it. The tokens are
 * the push's, so every surface that pages shares one interval and one curve.
 *
 * Shared by the shell's [ScreenHost] and the first-launch guide, which walks its
 * four screens the same way; neither surface chooses its own travel.
 */
internal fun pushTransform(policy: MotionPolicy): ContentTransform = when {
    !policy.travelEnabled -> stillTransform()

    else -> (
        slideInHorizontally(travel()) { width -> width } togetherWith
            slideOutHorizontally(travel()) { width -> -parallaxOf(width) }
        ).apply { targetContentZIndex = FOREGROUND }
}

/**
 * The reverse of [pushTransform]: the screen being uncovered enters from the
 * leading edge while the screen that covered it leaves towards the trailing one.
 */
internal fun popTransform(policy: MotionPolicy): ContentTransform = when {
    !policy.travelEnabled -> stillTransform()

    else -> (
        slideInHorizontally(travel()) { width -> -parallaxOf(width) } togetherWith
            slideOutHorizontally(travel()) { width -> width }
        ).apply { targetContentZIndex = BACKGROUND }
}

/** A section switch or a `replace`: the two screens cross over instead of travelling. */
internal fun crossOverTransform(policy: MotionPolicy): ContentTransform = when {
    !policy.travelEnabled -> stillTransform()

    else -> (
        fadeIn(fade()) togetherWith fadeOut(fade())
        ).apply { targetContentZIndex = FOREGROUND }
}

/** Reduced motion resolves a move to a still frame, so nothing travels but the screen still changes. */
internal fun stillTransform(): ContentTransform = EnterTransition.None togetherWith ExitTransition.None

/** The interval every pushed screen travels over. */
private fun travel() = tween<IntOffset>(
    durationMillis = LektoMotion.Push.durationMillis,
    easing = LektoMotion.Push.easing,
)

/** The interval a cross-over fades over. */
private fun fade() = tween<Float>(
    durationMillis = LektoMotion.Push.durationMillis,
    easing = LektoMotion.Push.easing,
)

/** The base's share of the push, as a pixel offset across [width]. */
private fun parallaxOf(width: Int): Int = (width * LektoMotion.PUSH_PARALLAX).roundToInt()

/**
 * The two depths a pushing layer can take: the arriving screen is in front; the
 * screen it covers is behind. They are not `0` and `1` because a layer keeps the
 * z-index it entered with, so a pushed screen is always recognised above any base.
 */
private const val FOREGROUND = 2f
private const val BACKGROUND = -2f
