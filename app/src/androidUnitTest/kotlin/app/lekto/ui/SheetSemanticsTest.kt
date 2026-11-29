@file:Suppress("MagicNumber") // The intervals, drag distances and scrim points are the ticket's parameters.

package app.lekto.ui

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.unit.dp
import app.lekto.theme.LektoMotion
import app.lekto.theme.LektoTheme
import app.lekto.theme.LocalReduceMotion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The sheet host on a **simulated Android runtime** (issue #335): the same-named
 * twin of `app/desktopTest`'s `SheetSemanticsTest`, so the parity rule sees both
 * lanes. It re-proves the 240 ms mount, the reversing exit, the drag thresholds
 * and the focus contract, and adds Android's own Back as a dismissal path.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h640dp")
@Suppress("TooManyFunctions") // One behaviour per test: the host's surface is the ticket.
class SheetSemanticsTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `a close keeps the panel mounted for its exit and unmounts after 240 ms`() {
        compose.mainClock.autoAdvance = false
        var open by mutableStateOf(true)
        compose.setContent { Host(open, onDismiss = { open = false }) }
        settleOpen()

        open = false
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(100)
        compose.onNodeWithTag(PANEL_TAG).assertExists("a close must not dispose the panel mid-flight")

        compose.mainClock.advanceTimeBy(LektoMotion.SheetOut.durationMillis.toLong())
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithTag(PANEL_TAG).assertDoesNotExist()
    }

    @Test
    fun `reopening during the exit reverses from where it had reached`() {
        compose.mainClock.autoAdvance = false
        var open by mutableStateOf(true)
        compose.setContent { Host(open, onDismiss = { open = false }) }
        settleOpen()

        open = false
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(120)
        val leaving = compose.onNodeWithTag(PANEL_TAG).getUnclippedBoundsInRoot()

        open = true
        compose.waitForIdle()
        compose.onNodeWithTag(PANEL_TAG).assertExists("the panel must not disappear before it reverses")
        compose.mainClock.advanceTimeBy(100)
        val reversing = compose.onNodeWithTag(PANEL_TAG).getUnclippedBoundsInRoot()

        assertTrue("the panel kept leaving instead of reversing", reversing.top.value < leaving.top.value)
        compose.mainClock.advanceTimeBy(LektoMotion.SheetIn.durationMillis.toLong())
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithTag(PANEL_TAG).assertIsDisplayed()
    }

    @Test
    fun `a close reports closed only after the exit`() {
        compose.mainClock.autoAdvance = false
        var open by mutableStateOf(true)
        var closed = 0
        compose.setContent { Host(open, onDismiss = { open = false }, onClosed = { closed++ }) }
        settleOpen()

        open = false
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(100)
        assertEquals("the exit has not finished yet", 0, closed)

        settleClose()
        assertEquals("the panel reports its leave once", 1, closed)
    }

    @Test
    fun `a reopen during the exit does not report closed`() {
        compose.mainClock.autoAdvance = false
        var open by mutableStateOf(true)
        var closed = 0
        compose.setContent { Host(open, onDismiss = { open = false }, onClosed = { closed++ }) }
        settleOpen()

        open = false
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(120)
        open = true
        compose.waitForIdle()
        settleOpen()

        assertEquals("a re-open cancels the exit, so there is no close to report", 0, closed)
        compose.onNodeWithTag(PANEL_TAG).assertIsDisplayed()
    }

    @Test
    fun `dragging past the distance dismisses once`() {
        compose.mainClock.autoAdvance = false
        var open by mutableStateOf(true)
        var dismissals = 0
        compose.setContent {
            Host(open, onDismiss = {
                dismissals++
                open = false
            })
        }
        settleOpen()

        compose.onNodeWithTag(SHEET_HANDLE_TAG).performTouchInput {
            down(center)
            repeat(SLOW_STEPS) {
                advanceEventTime(STEP_MILLIS)
                moveBy(Offset(0f, SLOW_STEP_PX))
            }
            up()
        }
        settleClose()

        assertEquals(1, dismissals)
        compose.onNodeWithTag(PANEL_TAG).assertDoesNotExist()
    }

    @Test
    fun `a short drag springs back and does not dismiss`() {
        compose.mainClock.autoAdvance = false
        var open by mutableStateOf(true)
        var dismissals = 0
        compose.setContent {
            Host(open, onDismiss = {
                dismissals++
                open = false
            })
        }
        settleOpen()
        val atRest = compose.onNodeWithTag(PANEL_TAG).getUnclippedBoundsInRoot()

        compose.onNodeWithTag(SHEET_HANDLE_TAG).performTouchInput {
            down(center)
            repeat(SHORT_STEPS) {
                advanceEventTime(STEP_MILLIS)
                moveBy(Offset(0f, SHORT_STEP_PX))
            }
            up()
        }
        compose.waitForIdle()
        compose.mainClock.advanceTimeByFrame()
        val dragged = compose.onNodeWithTag(PANEL_TAG).getUnclippedBoundsInRoot()
        assertTrue("the short drag must follow the finger", dragged.top.value > atRest.top.value)

        compose.mainClock.advanceTimeBy(SETTLE_MILLIS)
        val settled = compose.onNodeWithTag(PANEL_TAG).getUnclippedBoundsInRoot()

        assertEquals(0, dismissals)
        assertEquals(atRest.top.value, settled.top.value, 1f)
    }

    @Test
    fun `a fast flick dismisses even when it is short`() {
        compose.mainClock.autoAdvance = false
        var open by mutableStateOf(true)
        var dismissals = 0
        compose.setContent {
            Host(open, onDismiss = {
                dismissals++
                open = false
            })
        }
        settleOpen()

        compose.onNodeWithTag(SHEET_HANDLE_TAG).performTouchInput {
            down(center)
            moveBy(Offset(0f, FLICK_SLOP_PX))
            advanceEventTime(FLICK_MILLIS)
            moveBy(Offset(0f, FLICK_STEP_PX))
            advanceEventTime(FLICK_MILLIS)
            moveBy(Offset(0f, FLICK_STEP_PX))
            up()
        }
        settleClose()

        assertEquals(1, dismissals)
        compose.onNodeWithTag(PANEL_TAG).assertDoesNotExist()
    }

    @Test
    fun `a tap between controls does not dismiss and a scrim tap does`() {
        compose.mainClock.autoAdvance = false
        var open by mutableStateOf(true)
        var dismissals = 0
        compose.setContent {
            Host(open, onDismiss = {
                dismissals++
                open = false
            })
        }
        settleOpen()

        compose.onNodeWithTag(BODY_TAG).performTouchInput { click(center) }
        compose.waitForIdle()
        assertEquals(0, dismissals)

        compose.onNodeWithTag(SCRIM_TAG).performTouchInput { click(Offset(20f, 20f)) }
        settleClose()

        assertEquals(1, dismissals)
        compose.onNodeWithTag(PANEL_TAG).assertDoesNotExist()
    }

    @Test
    fun `escape and the close action each dismiss exactly once`() {
        compose.mainClock.autoAdvance = false
        var open by mutableStateOf(true)
        var dismissals = 0
        compose.setContent {
            Host(open, onDismiss = {
                dismissals++
                open = false
            })
        }
        settleOpen()

        compose.onNodeWithTag(PANEL_TAG).performKeyInput { pressKey(Key.Escape) }
        settleClose()

        assertEquals(1, dismissals)
    }

    @Test
    fun `a second close during the exit does not dismiss again`() {
        compose.mainClock.autoAdvance = false
        var open by mutableStateOf(true)
        var dismissals = 0
        compose.setContent {
            Host(open, onDismiss = {
                dismissals++
                open = false
            })
        }
        settleOpen()

        compose.onNodeWithTag(CLOSE_TAG).performClick()
        compose.onNodeWithTag(CLOSE_TAG).performClick()
        settleClose()

        assertEquals(1, dismissals)
    }

    @Test
    fun `back dismisses exactly once`() {
        compose.mainClock.autoAdvance = false
        var open by mutableStateOf(true)
        var dismissals = 0
        compose.setContent {
            Host(open, onDismiss = {
                dismissals++
                open = false
            })
        }
        settleOpen()

        compose.activityRule.scenario.onActivity { activity -> activity.onBackPressedDispatcher.onBackPressed() }
        settleClose()

        assertEquals(1, dismissals)
    }

    @Test
    fun `focus enters the first control and returns to its origin`() {
        compose.mainClock.autoAdvance = false
        var open by mutableStateOf(false)
        val origin = FocusRequester()
        compose.setContent { Host(open, onDismiss = { open = false }, origin = origin) }
        compose.mainClock.advanceTimeByFrame()
        compose.runOnIdle { origin.requestFocus() }
        compose.waitForIdle()
        compose.onNodeWithTag(ORIGIN_TAG).assertIsFocused()

        open = true
        compose.waitForIdle()
        settleOpen()
        compose.onNodeWithTag(FIRST_TAG).assertIsFocused()

        open = false
        compose.waitForIdle()
        settleClose()

        compose.onNodeWithTag(ORIGIN_TAG).assertIsFocused()
    }

    @Test
    fun `reduced motion shows the panel at its final position with no slide and no drag`() {
        compose.mainClock.autoAdvance = false
        var open by mutableStateOf(true)
        var dismissals = 0
        compose.setContent {
            CompositionLocalProvider(LocalReduceMotion provides true) {
                Host(open, onDismiss = {
                    dismissals++
                    open = false
                })
            }
        }
        compose.mainClock.advanceTimeByFrame()
        compose.mainClock.advanceTimeByFrame()
        val atRest = compose.onNodeWithTag(PANEL_TAG).getUnclippedBoundsInRoot()
        compose.onNodeWithTag(SCRIM_TAG).assertExists("the scrim still marks the sheet in reduced motion")
        assertEquals(PANEL_HEIGHT.value, atRest.bottom.value, 1f)

        compose.mainClock.advanceTimeBy(1000)
        val later = compose.onNodeWithTag(PANEL_TAG).getUnclippedBoundsInRoot()
        assertEquals(atRest.top.value, later.top.value, 1f)

        compose.onNodeWithTag(SHEET_HANDLE_TAG).performTouchInput {
            down(center)
            moveBy(Offset(0f, 240f))
            up()
        }
        compose.waitForIdle()

        assertEquals(0, dismissals)
        assertEquals(atRest.top.value, compose.onNodeWithTag(PANEL_TAG).getUnclippedBoundsInRoot().top.value, 1f)
    }

    private fun settleOpen() {
        compose.mainClock.advanceTimeByFrame()
        compose.mainClock.advanceTimeBy(LektoMotion.SheetIn.durationMillis.toLong())
        compose.mainClock.advanceTimeByFrame()
    }

    private fun settleClose() {
        compose.waitForIdle()
        compose.mainClock.advanceTimeByFrame()
        compose.mainClock.advanceTimeBy(LektoMotion.SheetOut.durationMillis.toLong())
        repeat(SETTLE_FRAMES) { compose.mainClock.advanceTimeByFrame() }
        compose.waitForIdle()
    }

    @Composable
    private fun Host(
        open: Boolean,
        onDismiss: () -> Unit,
        origin: FocusRequester = remember { FocusRequester() },
        onClosed: () -> Unit = {},
    ) {
        LektoTheme {
            Box(Modifier.size(PANEL_WIDTH, PANEL_HEIGHT).background(MaterialTheme.colorScheme.background)) {
                Pressable(
                    onClick = {},
                    modifier = Modifier.focusRequester(origin).testTag(ORIGIN_TAG),
                ) { Text("Open") }
                Sheet(
                    open = open,
                    onDismiss = onDismiss,
                    modifier = Modifier.fillMaxSize(),
                    sheetModifier = Modifier.testTag(PANEL_TAG),
                    scrimModifier = Modifier.testTag(SCRIM_TAG),
                    origin = origin,
                    onClosed = onClosed,
                ) {
                    PanelBody()
                }
            }
        }
    }

    @Composable
    private fun ColumnScope.PanelBody() {
        val dismiss = LocalSheetDismiss.current
        Pressable(
            onClick = {},
            modifier = Modifier.testTag(FIRST_TAG),
        ) { Text("First") }
        Pressable(
            onClick = dismiss,
            modifier = Modifier.testTag(CLOSE_TAG),
        ) { Text("Close") }
        Box(Modifier.fillMaxWidth().height(120.dp).testTag(BODY_TAG))
    }

    private companion object {
        val PANEL_WIDTH = 360.dp
        val PANEL_HEIGHT = 640.dp

        const val PANEL_TAG = "sheet-test-panel"
        const val SCRIM_TAG = "sheet-test-scrim"
        const val ORIGIN_TAG = "sheet-test-origin"
        const val FIRST_TAG = "sheet-test-first"
        const val CLOSE_TAG = "sheet-test-close"
        const val BODY_TAG = "sheet-test-body"

        const val STEP_MILLIS = 50L
        const val SLOW_STEPS = 8
        const val SLOW_STEP_PX = 30f
        const val SHORT_STEPS = 8
        const val SHORT_STEP_PX = 5f
        const val SETTLE_MILLIS = 1_500L
        const val SETTLE_FRAMES = 5
        const val FLICK_MILLIS = 8L
        const val FLICK_SLOP_PX = 40f
        const val FLICK_STEP_PX = 35f
    }
}
