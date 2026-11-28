package app.lekto.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import app.lekto.theme.LektoMotion
import app.lekto.theme.LektoTheme
import app.lekto.theme.MotionPolicy
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The press primitive's contract (docs/design.md §8; ADR-0053): the three
 * variants keep the semantics they replace, a disabled surface answers nothing,
 * and every target is a finger across. The pixels — the wash, the press-in, the
 * focus ring, the disabled look — are pinned by `PressableGalleryTest`; this
 * suite covers what a screen reader and a keyboard meet.
 *
 * The Android twin is the same-named file under `androidUnitTest` (the parity
 * rule, issue #73).
 */
@OptIn(ExperimentalTestApi::class)
class PressableSemanticsTest {

    @Test
    fun aPlainPressKeepsTheButtonRoleAndRunsItsAction() = runComposeUiTest {
        var clicks = 0
        setContent {
            LektoTheme {
                Pressable(onClick = { clicks++ }, modifier = Modifier.testTag(TAG)) { Bar() }
            }
        }

        onNodeWithTag(TAG).assert(role(Role.Button)).performClick()

        assertEquals(1, clicks)
    }

    @Test
    fun aSelectablePressKeepsItsChoiceAndItsRadioRole() = runComposeUiTest {
        var chosen = 0
        setContent {
            LektoTheme {
                SelectablePressable(
                    selected = true,
                    onClick = { chosen++ },
                    modifier = Modifier.testTag(TAG),
                ) { Bar() }
            }
        }

        onNodeWithTag(TAG).assertIsSelected().assert(role(Role.RadioButton)).performClick()

        assertEquals(1, chosen)
    }

    @Test
    fun aToggleablePressKeepsItsCheckedStateAndItsCheckboxRole() = runComposeUiTest {
        var checks = 0
        setContent {
            LektoTheme {
                ToggleablePressable(
                    checked = true,
                    onCheckedChange = { checks++ },
                    modifier = Modifier.testTag(TAG),
                ) { Bar() }
            }
        }

        onNodeWithTag(TAG).assertIsOn().assert(role(Role.Checkbox)).performClick()

        assertEquals(1, checks)
    }

    @Test
    fun anUncheckedToggleReadsAsOff() = runComposeUiTest {
        setContent {
            LektoTheme {
                ToggleablePressable(
                    checked = false,
                    onCheckedChange = {},
                    modifier = Modifier.testTag(TAG),
                ) { Bar() }
            }
        }

        onNodeWithTag(TAG).assertIsOff()
    }

    @Test
    fun aDisabledPressIsInert() = runComposeUiTest {
        var clicks = 0
        setContent {
            LektoTheme {
                Pressable(
                    onClick = { clicks++ },
                    enabled = false,
                    modifier = Modifier.testTag(TAG),
                ) { Bar() }
            }
        }

        onNodeWithTag(TAG).assertIsNotEnabled()
        onNodeWithTag(TAG).performTouchInput { click(center) }

        assertEquals(0, clicks)
    }

    @Test
    fun everyPressTargetIsAFingerAcross() = runComposeUiTest {
        setContent {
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
            val bounds = onNodeWithTag(tag).getUnclippedBoundsInRoot()
            assertTrue(bounds.right - bounds.left >= 48.dp, "$tag is a finger wide: $bounds")
            assertTrue(bounds.bottom - bounds.top >= 48.dp, "$tag is a finger high: $bounds")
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
        assertTrue(peak > 1f, "the release passes rest: $peak")
        assertEquals(1f, LektoMotion.PressOut.easing.transform(1f))
        assertFalse(LektoMotion.PressIn.easing.transform(1f) > 1f, "the press-in does not overshoot")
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
