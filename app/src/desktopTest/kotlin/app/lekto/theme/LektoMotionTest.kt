package app.lekto.theme

import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The motion ledger (`docs/design.md` §8, §10; ADR-0053): one interval per
 * answer, named by what the screen does rather than by a raw millisecond. The
 * values are asserted exactly because a drift of 20 ms is a different product,
 * and because the screens must never choose their own duration.
 */
@Suppress("MagicNumber") // The ledger's intervals and curves are the design's own numbers.
class LektoMotionTest {

    @Test
    fun everyAnswerKeepsItsMeasuredInterval() {
        assertEquals(90, LektoMotion.PressIn.durationMillis)
        assertEquals(260, LektoMotion.PressOut.durationMillis)
        assertEquals(460, LektoMotion.Ripple.durationMillis)
        assertEquals(300, LektoMotion.Push.durationMillis)
        assertEquals(300, LektoMotion.Page.durationMillis)
        assertEquals(380, LektoMotion.SheetIn.durationMillis)
        assertEquals(240, LektoMotion.SheetOut.durationMillis)
        assertEquals(320, LektoMotion.Nav.durationMillis)
    }

    @Test
    fun everyIntervalKeepsItsMeasuredCurve() {
        assertEquals(MotionCurve(0.3f, 0f, 0f, 1f), LektoMotion.PressIn.easing)
        assertEquals(MotionCurve(0.34f, 1.4f, 0.5f, 1f), LektoMotion.PressOut.easing)
        assertEquals(MotionCurve(0.2f, 0.6f, 0.2f, 1f), LektoMotion.Ripple.easing)
        assertEquals(MotionCurve(0.2f, 0f, 0f, 1f), LektoMotion.Push.easing)
        assertEquals(MotionCurve(0.2f, 0f, 0f, 1f), LektoMotion.Page.easing)
        assertEquals(MotionCurve(0.22f, 1f, 0.36f, 1f), LektoMotion.SheetIn.easing)
        assertEquals(MotionCurve(0.4f, 0f, 0.2f, 1f), LektoMotion.SheetOut.easing)
        assertEquals(MotionCurve(0.2f, 0.9f, 0.2f, 1f), LektoMotion.Nav.easing)
    }

    @Test
    fun theReleaseOvershootsAboveRest() {
        assertTrue(LektoMotion.PressOut.easing.transform(0.5f) > 1f)
    }

    @Test
    fun thePushCarriesTheShelfParallax() {
        assertEquals(0.08f, LektoMotion.PUSH_PARALLAX)
    }

    @Test
    fun aPageTurnsByItsMeasuredSlide() {
        assertEquals(22.dp, LektoMotion.PageSlide)
    }

    @Test
    fun theShelfStaggersOneStepPerItem() {
        assertEquals(45, LektoMotion.STAGGER_STEP_MILLIS)
        assertEquals(320, LektoMotion.Stagger.durationMillis)
        assertEquals(MotionCurve(0.2f, 0f, 0f, 1f), LektoMotion.Stagger.easing)
    }

    @Test
    fun aPressScalesToItsPressedSize() {
        assertEquals(0.972f, LektoMotion.PRESSED_SCALE)
    }
}
