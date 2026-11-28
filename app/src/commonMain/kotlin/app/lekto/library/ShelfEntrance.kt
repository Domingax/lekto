package app.lekto.library

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.lekto.theme.LektoMotion
import app.lekto.theme.MotionPolicy

/** How far an item rises as it enters the shelf: the prototype's `lk-rise` (docs/design.md §8). */
internal val SHELF_ENTRANCE_RISE = 10.dp

/** How many items stagger; every later item enters with the last one, so a long shelf is not slow. */
internal const val SHELF_STAGGER_LIMIT = 10

/** The whole staircase: the last item's delay and its own entrance. */
internal val SHELF_ENTRANCE_MILLIS: Int =
    LektoMotion.Stagger.durationMillis + LektoMotion.STAGGER_STEP_MILLIS * (SHELF_STAGGER_LIMIT - 1)

/**
 * One item's place in the shelf's entrance: its [alpha] and how far it still has
 * to [rise]. [REST] is an item that has arrived.
 */
internal data class ShelfEntranceFrame(val alpha: Float, val rise: Dp) {
    companion object {
        /** The item at rest: fully inked, on its own line. */
        val REST = ShelfEntranceFrame(alpha = 1f, rise = 0.dp)
    }
}

/**
 * The frame of item [index] at [timeline] (`0` is the first frame, `1` the end of
 * the staircase), with each item waiting its step and then entering over
 * [LektoMotion.Stagger]. The last item's frame is shared by every item after it,
 * so the cap only bounds the delay, never the number of cards.
 *
 * Under [policy] reduced motion the item simply is there: travel is dropped and
 * nothing fades (`docs/design.md` §8, §9; ADR-0053).
 */
internal fun shelfEntranceFrame(index: Int, timeline: Float, policy: MotionPolicy): ShelfEntranceFrame {
    if (!policy.travelEnabled) return ShelfEntranceFrame.REST
    val elapsed = timeline.coerceIn(0f, 1f) * SHELF_ENTRANCE_MILLIS
    val delay = index.coerceIn(0, SHELF_STAGGER_LIMIT - 1) * LektoMotion.STAGGER_STEP_MILLIS
    val local = ((elapsed - delay) / LektoMotion.Stagger.durationMillis).coerceIn(0f, 1f)
    val arrived = LektoMotion.Stagger.easing.transform(local)
    return ShelfEntranceFrame(alpha = arrived, rise = SHELF_ENTRANCE_RISE * (1f - arrived))
}

/**
 * The shelf's entrance, owned above the grid so it runs once when the screen is
 * first composed (`docs/design.md` §8; ADR-0053). A refresh, a search, a filter,
 * a scroll, or a card leaving and re-entering the lazy viewport must not replay
 * it: the timeline is remembered here rather than by each card.
 *
 * Under reduced motion the timeline is already at its end, so every item is at
 * rest on the first frame.
 */
@Composable
internal fun rememberShelfEntrance(policy: MotionPolicy): ShelfEntranceState {
    val timeline = remember { Animatable(if (policy.travelEnabled) 0f else 1f) }
    LaunchedEffect(policy.travelEnabled) {
        if (!policy.travelEnabled) {
            timeline.snapTo(1f)
            return@LaunchedEffect
        }
        timeline.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = SHELF_ENTRANCE_MILLIS, easing = LinearEasing),
        )
    }
    return remember(policy) { ShelfEntranceState(timeline, policy) }
}

/** The entrance's one timeline, read by each item's draw phase so no card recomposes per frame. */
internal class ShelfEntranceState(private val timeline: Animatable<Float, *>, private val policy: MotionPolicy) {
    /** This item's frame now; read it inside a draw or layer block, never in composition. */
    fun frame(index: Int): ShelfEntranceFrame = shelfEntranceFrame(index, timeline.value, policy)
}

/**
 * Places item [index] in the shelf's entrance: its alpha and its rise are drawn
 * by a layer, so the arrival never recomposes the card's text.
 */
internal fun Modifier.shelfEntrance(entrance: ShelfEntranceState, index: Int): Modifier = graphicsLayer {
    val frame = entrance.frame(index)
    alpha = frame.alpha
    translationY = frame.rise.toPx()
}
