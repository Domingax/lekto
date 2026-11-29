package app.lekto.theme

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The reduced-motion policy (`docs/design.md` §8, §9; ADR-0053): travel, scale
 * and the ripple are dropped while the ink wash stays as a still tint under the
 * finger, because the ink is feedback rather than movement. The policy is a
 * value, so every surface reads the same answer and a test supplies the flag.
 */
@Suppress("MagicNumber") // The pressed scale is the ledger's own number.
class MotionPolicyTest {

    @Test
    fun fullMotionEnablesEveryAnswer() {
        val policy = MotionPolicy(reduceMotion = false)

        assertTrue(policy.scaleEnabled)
        assertTrue(policy.rippleEnabled)
        assertTrue(policy.travelEnabled)
        assertFalse(policy.washIsStatic)
    }

    @Test
    fun reducedMotionDropsTravelScaleAndTheRipple() {
        val policy = MotionPolicy(reduceMotion = true)

        assertFalse(policy.scaleEnabled)
        assertFalse(policy.rippleEnabled)
        assertFalse(policy.travelEnabled)
        assertTrue(policy.washIsStatic)
    }

    @Test
    fun thePressedScaleIsTheTokenWhateverThePolicyDoesWithIt() {
        assertEquals(0.972f, MotionPolicy(reduceMotion = false).pressedScale)
        assertEquals(0.972f, MotionPolicy(reduceMotion = true).pressedScale)
    }
}
