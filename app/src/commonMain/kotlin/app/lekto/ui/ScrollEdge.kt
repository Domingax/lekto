package app.lekto.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import app.lekto.navigation.Destination
import app.lekto.theme.LektoMotion
import app.lekto.theme.LocalReduceMotion
import app.lekto.theme.MotionPolicy

/** The test tag on the scroll edge, so a test can tell whether the rule is drawn (issue #339). */
internal const val SCROLL_EDGE_TAG = "scroll-edge"

/**
 * How far the visible scroller must move before the rule appears, in pixels
 * (`docs/design.md` §8). Two pixels, not a screenful: the rule is the smallest
 * acknowledgement that content has slid under the header, and it leaves the
 * moment the top is back.
 */
internal const val SCROLL_EDGE_THRESHOLD = 2

/**
 * The place whose scroller a rule is reading (issue #339). The screen host
 * provides it per layer, so arriving at a destination re-reads the edge instead of
 * carrying the previous screen's rule across.
 */
internal val LocalScreenPlace = staticCompositionLocalOf<Destination?> { null }

/**
 * The Library's scroll edge (issue #339; `docs/design.md` §8, §9): a 1 dp rule
 * under the chrome, drawn once the visible grid is past [SCROLL_EDGE_THRESHOLD].
 * The Library is a `LazyVerticalGrid` (issue #337), so its offset is the grid's.
 */
@Composable
internal fun ScrollEdge(state: LazyGridState, modifier: Modifier = Modifier) {
    val scrolled by scrolledPastThreshold(state)
    ScrollEdgeRule(scrolled = scrolled, modifier = modifier)
}

/**
 * The Vocabulary list's scroll edge (issue #339): the same 1 dp rule, read from the
 * list's own offset.
 */
@Composable
internal fun ScrollEdge(state: LazyListState, modifier: Modifier = Modifier) {
    val scrolled by scrolledPastThreshold(state)
    ScrollEdgeRule(scrolled = scrolled, modifier = modifier)
}

/**
 * Settings' scroll edge (issue #339): Settings is a `verticalScroll` column, so its
 * offset is the [ScrollState]'s value directly.
 */
@Composable
internal fun ScrollEdge(state: ScrollState, modifier: Modifier = Modifier) {
    val scrolled by scrolledPastThreshold(state)
    ScrollEdgeRule(scrolled = scrolled, modifier = modifier)
}

/**
 * Whether the visible grid has moved past the threshold. The read is remembered
 * per place, which is what makes a navigation re-read the edge (issue #339): the
 * rule belongs to the scroller in front of the reader now, never to the one the
 * previous screen left behind.
 */
@Composable
private fun scrolledPastThreshold(state: LazyGridState) = remember(LocalScreenPlace.current, state) {
    derivedStateOf {
        state.firstVisibleItemIndex > 0 || state.firstVisibleItemScrollOffset > SCROLL_EDGE_THRESHOLD
    }
}

/** Whether the visible list has moved past the threshold; see the grid's overload. */
@Composable
private fun scrolledPastThreshold(state: LazyListState) = remember(LocalScreenPlace.current, state) {
    derivedStateOf {
        state.firstVisibleItemIndex > 0 || state.firstVisibleItemScrollOffset > SCROLL_EDGE_THRESHOLD
    }
}

/** Whether the scrolled column has moved past the threshold; see the grid's overload. */
@Composable
private fun scrolledPastThreshold(state: ScrollState) = remember(LocalScreenPlace.current, state) {
    derivedStateOf { state.value > SCROLL_EDGE_THRESHOLD }
}

/**
 * The rule itself: a hairline of the theme's separator tone that fades in over
 * [LektoMotion.SheetOut]'s interval and fades out again at the top. It is
 * decorative — no content description, no role, one test tag and nothing else for
 * a screen reader — and it draws nothing at all at rest, so a screen's layout does
 * not change because the header has no permanent divider.
 *
 * Under **Reduced motion** it appears and disappears without the fade, because the
 * design drops travel rather than feedback (`docs/design.md` §8). The live region
 * is untouched by the setting.
 */
@Composable
private fun ScrollEdgeRule(scrolled: Boolean, modifier: Modifier = Modifier) {
    val policy = MotionPolicy(LocalReduceMotion.current)
    val shown by animateFloatAsState(
        targetValue = if (scrolled) 1f else 0f,
        animationSpec = if (policy.travelEnabled) {
            tween(durationMillis = LektoMotion.SheetOut.durationMillis, easing = LektoMotion.SheetOut.easing)
        } else {
            snap()
        },
        label = "scroll-edge",
    )
    // Nothing at rest: the rule is not a divider that reserves a pixel, it is an
    // answer to content having moved.
    if (shown <= 0f) return
    Box(
        modifier
            .fillMaxWidth()
            .height(HAIRLINE_THICKNESS)
            .graphicsLayer { alpha = shown }
            .background(MaterialTheme.colorScheme.outline)
            .testTag(SCROLL_EDGE_TAG),
    )
}
