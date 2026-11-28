package app.lekto.ui

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import app.lekto.theme.LektoMotion
import app.lekto.theme.LektoTheme
import app.lekto.theme.MotionPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The same-named twin of `app/desktopTest`'s `PressableSemanticsTest` (the parity
 * rule, issue #73): the press primitive's roles, its selected and checked states,
 * its disabled surface and its 48 dp floor, on the runtime Android enforces.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h640dp")
class PressableSemanticsTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun aPlainPressKeepsTheButtonRoleAndRunsItsAction() {
        var clicks = 0
        compose.setContent {
            LektoTheme {
                Pressable(onClick = { clicks++ }, modifier = Modifier.testTag(TAG)) { Bar() }
            }
        }

        compose.onNodeWithTag(TAG).assert(role(Role.Button)).performClick()

        assertEquals(1, clicks)
    }

    @Test
    fun aSelectablePressKeepsItsChoiceAndItsRadioRole() {
        var chosen = 0
        compose.setContent {
            LektoTheme {
                SelectablePressable(
                    selected = true,
                    onClick = { chosen++ },
                    modifier = Modifier.testTag(TAG),
                ) { Bar() }
            }
        }

        compose.onNodeWithTag(TAG).assertIsSelected().assert(role(Role.RadioButton)).performClick()

        assertEquals(1, chosen)
    }

    @Test
    fun aToggleablePressKeepsItsCheckedStateAndItsCheckboxRole() {
        var checks = 0
        compose.setContent {
            LektoTheme {
                ToggleablePressable(
                    checked = true,
                    onCheckedChange = { checks++ },
                    modifier = Modifier.testTag(TAG),
                ) { Bar() }
            }
        }

        compose.onNodeWithTag(TAG).assertIsOn().assert(role(Role.Checkbox)).performClick()

        assertEquals(1, checks)
    }

    @Test
    fun anUncheckedToggleReadsAsOff() {
        compose.setContent {
            LektoTheme {
                ToggleablePressable(
                    checked = false,
                    onCheckedChange = {},
                    modifier = Modifier.testTag(TAG),
                ) { Bar() }
            }
        }

        compose.onNodeWithTag(TAG).assertIsOff()
    }

    @Test
    fun aDisabledPressIsInert() {
        var clicks = 0
        compose.setContent {
            LektoTheme {
                Pressable(
                    onClick = { clicks++ },
                    enabled = false,
                    modifier = Modifier.testTag(TAG),
                ) { Bar() }
            }
        }

        compose.onNodeWithTag(TAG).assertIsNotEnabled()
        compose.onNodeWithTag(TAG).performTouchInput { click(center) }

        assertEquals(0, clicks)
    }

    @Test
    fun everyPressTargetIsAFingerAcross() {
        compose.setContent {
            LektoTheme {
                Row {
                    Pressable(onClick = {}, modifier = Modifier.testTag(PLAIN)) { Bar() }
                    SelectablePressable(
                        selected = false,
                        onClick = {},
                        modifier = Modifier.testTag(SELECT),
                    ) { Bar() }
                    ToggleablePressable(
                        checked = false,
                        onCheckedChange = {},
                        modifier = Modifier.testTag(TOGGLE),
                    ) { Bar() }
                }
            }
        }

        listOf(PLAIN, SELECT, TOGGLE).forEach { tag ->
            val bounds = compose.onNodeWithTag(tag).getUnclippedBoundsInRoot()
            assertTrue("$tag is a finger wide: $bounds", bounds.right - bounds.left >= 48.dp)
            assertTrue("$tag is a finger high: $bounds", bounds.bottom - bounds.top >= 48.dp)
        }
    }

    @Test
    fun reducedMotionDropsThePressInAndTheLift() {
        val moving = MotionPolicy(reduceMotion = false)
        val still = MotionPolicy(reduceMotion = true)

        assertEquals(LektoMotion.PRESSED_SCALE, pressScale(pressed = true, policy = moving))
        assertEquals(1f, pressScale(pressed = true, policy = still))
        assertEquals(LIFT_ELEVATION, pressLift(pressed = true, lift = true, policy = moving))
        assertEquals(0.dp, pressLift(pressed = true, lift = true, policy = still))
    }

    @Test
    fun aSurfaceThatDidNotAskForALiftNeverLeavesThePaper() {
        assertEquals(0.dp, pressLift(pressed = true, lift = false, policy = MotionPolicy(reduceMotion = false)))
    }

    @Test
    fun theReleaseOvershootsThenSettlesExactlyAtRest() {
        var peak = 0f
        for (step in 0..SAMPLE_STEPS) {
            peak = maxOf(peak, LektoMotion.PressOut.easing.transform(step / SAMPLE_STEPS.toFloat()))
        }
        assertTrue("the release passes rest: $peak", peak > 1f)
        assertEquals(1f, LektoMotion.PressOut.easing.transform(1f))
        assertFalse("the press-in does not overshoot", LektoMotion.PressIn.easing.transform(1f) > 1f)
    }

    /** A text-free label, so the suite measures targets rather than glyphs. */
    @Composable
    private fun Bar() {
        Box(Modifier.size(width = 24.dp, height = 8.dp))
    }

    private companion object {
        const val TAG = "press"
        const val PLAIN = "plain"
        const val SELECT = "select"
        const val TOGGLE = "toggle"

        /** The samples the release's curve is walked at; a tenth of a millisecond is finer than a frame. */
        const val SAMPLE_STEPS = 100

        fun role(role: Role): SemanticsMatcher = SemanticsMatcher.expectValue(SemanticsProperties.Role, role)
    }
}
