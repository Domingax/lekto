package app.lekto.reader

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.lekto.theme.LektoMotion
import app.lekto.theme.MotionPolicy

/**
 * One page turn the reader asked for: a chevron, a swipe, an arrow key or a
 * page-turn accessibility action. [sequence] rises on every turn so a repeated
 * turn at the same direction still animates, and [forward] says which way the
 * reader is travelling, which is also where the entering page comes from.
 *
 * It is set only by an explicit turn. The first paint, a resume, a reflow, a
 * panel opening and a chapter jump leave it `null`, so nothing animates on a
 * screen that was already there (`docs/design.md` §8; ADR-0053).
 */
internal data class PageTurn(val sequence: Int, val forward: Boolean)

/**
 * How the entering page is drawn partway through a turn: the [translation] it
 * still has to travel, from the direction of travel towards rest, and its
 * [alpha]. A turn at rest is [REST].
 */
internal data class PageTurnFrame(val translation: Dp, val alpha: Float) {
    companion object {
        /** The page at rest: no travel, fully opaque. */
        val REST = PageTurnFrame(translation = 0.dp, alpha = 1f)
    }
}

/**
 * The frame at [progress] (`0` entering, `1` at rest). A forward turn enters from
 * the trailing edge — a positive offset — and a backward turn from the leading
 * one; both settle at zero, so only the entering page moves and the page after it
 * never does (`docs/design.md` §8).
 */
internal fun pageTurnFrame(progress: Float, forward: Boolean): PageTurnFrame {
    val remaining = (1f - progress).coerceIn(0f, 1f)
    return PageTurnFrame(
        translation = if (forward) LektoMotion.PageSlide * remaining else -LektoMotion.PageSlide * remaining,
        alpha = progress.coerceIn(0f, 1f),
    )
}

/**
 * The frame a page draws for [turn] at [progress]. A move that is not a turn and
 * any turn under reduced motion draw [PageTurnFrame.REST], so the page is never
 * slid on a screen that was already there and never travels when the platform
 * asks for less motion (`docs/design.md` §8, §9; ADR-0053).
 */
internal fun pageTurnFrame(turn: PageTurn?, progress: Float, policy: MotionPolicy): PageTurnFrame =
    if (turn == null || !policy.travelEnabled) PageTurnFrame.REST else pageTurnFrame(progress, turn.forward)

/**
 * The entering page's turn as draw state. Only a new [turn] on the page that
 * actually holds [anchor] restarts it; a first composition, a turn whose page is
 * still being measured and any move that is not a turn resolve to
 * [PageTurnFrame.REST], so a stale page never slides in the entering one's place.
 * Under [policy] reduced motion the page does not travel: the turn resolves to
 * rest at once, while the word's still wash is untouched (ADR-0053).
 */
@Composable
internal fun rememberPageTurn(
    turn: PageTurn?,
    policy: MotionPolicy,
    page: ReaderPage?,
    anchor: Int,
): State<PageTurnFrame> {
    val entering = page != null && anchor in page.start until page.end
    val progress = remember { Animatable(1f) }
    LaunchedEffect(turn?.sequence, policy.travelEnabled, entering) {
        val turning = turn
        if (turning == null || !policy.travelEnabled || !entering) {
            progress.snapTo(1f)
            return@LaunchedEffect
        }
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = LektoMotion.Page.durationMillis,
                easing = LektoMotion.Page.easing,
            ),
        )
    }
    return remember(turn?.sequence, turn?.forward, policy.travelEnabled) {
        derivedStateOf { pageTurnFrame(turn, progress.value, policy) }
    }
}

/**
 * The page's two turns as accessibility actions beside the two chevrons, so a
 * screen-reader or switch user keeps a way through the book without hunting for
 * the bottom band (docs/design.md §9).
 */
internal fun Modifier.pageTurnActions(
    previous: String,
    next: String,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
): Modifier = semantics {
    customActions = listOf(
        CustomAccessibilityAction(previous) {
            onPrevious()
            true
        },
        CustomAccessibilityAction(next) {
            onNext()
            true
        },
    )
}
