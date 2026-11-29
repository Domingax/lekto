package app.lekto.theme

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The desktop's reduced-motion report (`docs/design.md` §8, §9; ADR-0053): a
 * window has no standard setting, so the app reads a system property and stays
 * on full motion unless someone sets it. The property is restored after the test
 * so no later composition inherits it.
 */
class ReduceMotionTest {

    @Test
    fun theDesktopFollowsItsSystemPropertyAndDefaultsToFullMotion() {
        val previous = System.getProperty(REDUCE_MOTION_PROPERTY)
        try {
            System.clearProperty(REDUCE_MOTION_PROPERTY)
            assertFalse(reduceMotionByOs())

            System.setProperty(REDUCE_MOTION_PROPERTY, "true")
            assertTrue(reduceMotionByOs())

            System.setProperty(REDUCE_MOTION_PROPERTY, "false")
            assertFalse(reduceMotionByOs())
        } finally {
            if (previous == null) {
                System.clearProperty(REDUCE_MOTION_PROPERTY)
            } else {
                System.setProperty(REDUCE_MOTION_PROPERTY, previous)
            }
        }
    }
}
