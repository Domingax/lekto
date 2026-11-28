package app.lekto.reader

import androidx.compose.ui.unit.dp
import app.lekto.theme.MotionPolicy
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * A page turn's geometry (issue #338, `docs/design.md` §8): only the entering page
 * moves, 22 px from the direction of travel, and settles at rest. A move that is
 * not a turn — the first paint, a resume, a reflow, a panel or a chapter jump —
 * has no geometry to animate at all.
 */
@Suppress("MagicNumber") // The design's 22 px slide and the two progress ends.
class PageTurnTest {

    @Test
    fun theEnteringPageTravelsFromTheDirectionOfTravel() {
        assertEquals(
            22.dp,
            pageTurnFrame(progress = 0f, forward = true).translation,
            "a forward turn enters from the trailing edge",
        )
        assertEquals(
            -22.dp,
            pageTurnFrame(progress = 0f, forward = false).translation,
            "a backward turn enters from the leading edge",
        )
        assertEquals(0.dp, pageTurnFrame(progress = 1f, forward = true).translation, "the page settles at rest")
        assertEquals(0f, pageTurnFrame(progress = 0f, forward = true).alpha, "the entering page fades in")
        assertEquals(1f, pageTurnFrame(progress = 1f, forward = true).alpha)
    }

    @Test
    fun aFirstPaintHasNothingToAnimate() {
        assertEquals(
            PageTurnFrame.REST,
            pageTurnFrame(turn = null, progress = 0f, policy = MotionPolicy(reduceMotion = false)),
        )
    }

    @Test
    fun reducedMotionDropsTheTravelAndLeavesThePageAtRest() {
        val turn = PageTurn(sequence = 1, forward = true)

        assertEquals(
            PageTurnFrame.REST,
            pageTurnFrame(turn = turn, progress = 0f, policy = MotionPolicy(reduceMotion = true)),
            "reduced motion draws the entering page in its final frame",
        )
    }
}
