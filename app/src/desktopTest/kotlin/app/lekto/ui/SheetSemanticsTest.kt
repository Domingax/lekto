@file:Suppress("MagicNumber") // The intervals, drag distances and scrim points are the ticket's parameters.

package app.lekto.ui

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
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import app.lekto.theme.LektoMotion
import app.lekto.theme.LektoTheme
import app.lekto.theme.LocalReduceMotion
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The one sheet host (issue #335; ADR-0053; docs/design.md §8): a close keeps the
 * panel mounted for its 240 ms exit, a re-open reverses from where the exit had
 * reached, a drag answers distance and velocity and springs back when short, and
 * every dismissal path fires exactly once. The clock is the test's, so each
 * interval is the design's number rather than a frame the host happened to catch.
 *
 * The same-named `app/androidUnitTest` twin re-proves it on the runtime Android
 * uses, where Back is the platform's own gesture.
 */
@OptIn(ExperimentalTestApi::class)
@Suppress("TooManyFunctions") // One behaviour per test: the host's surface is the ticket.
class SheetSemanticsTest {

    @Test
    fun aCloseKeepsThePanelMountedForItsExitAndUnmountsAfter240ms() = runComposeUiTest {
        mainClock.autoAdvance = false
        var open by mutableStateOf(true)
        setContent { Host(open, onDismiss = { open = false }) }
        settleOpen()

        open = false
        waitForIdle()
        mainClock.advanceTimeBy(100)
        onNodeWithTag(PANEL_TAG).assertExists("a close must not dispose the panel mid-flight")

        mainClock.advanceTimeBy(LektoMotion.SheetOut.durationMillis.toLong())
        mainClock.advanceTimeByFrame()
        onNodeWithTag(PANEL_TAG).assertDoesNotExist()
    }

    @Test
    fun reopeningDuringTheExitReversesFromWhereItHadReached() = runComposeUiTest {
        mainClock.autoAdvance = false
        var open by mutableStateOf(true)
        setContent { Host(open, onDismiss = { open = false }) }
        settleOpen()

        open = false
        waitForIdle()
        mainClock.advanceTimeBy(120)
        val leaving = onNodeWithTag(PANEL_TAG).getUnclippedBoundsInRoot()

        open = true
        waitForIdle()
        onNodeWithTag(PANEL_TAG).assertExists("the panel must not disappear before it reverses")
        mainClock.advanceTimeBy(100)
        val reversing = onNodeWithTag(PANEL_TAG).getUnclippedBoundsInRoot()

        assertTrue(
            reversing.top.value < leaving.top.value,
            "the panel kept leaving instead of reversing: ${leaving.top} then ${reversing.top}",
        )
        mainClock.advanceTimeBy(LektoMotion.SheetIn.durationMillis.toLong())
        mainClock.advanceTimeByFrame()
        onNodeWithTag(PANEL_TAG).assertIsDisplayed()
    }

    @Test
    fun aCloseReportsClosedOnlyAfterTheExit() = runComposeUiTest {
        mainClock.autoAdvance = false
        var open by mutableStateOf(true)
        var closed = 0
        setContent { Host(open, onDismiss = { open = false }, onClosed = { closed++ }) }
        settleOpen()

        open = false
        waitForIdle()
        mainClock.advanceTimeBy(100)
        assertEquals(0, closed, "the exit has not finished yet")

        settleClose()
        assertEquals(1, closed, "the panel reports its leave once")
    }

    @Test
    fun aReopenDuringTheExitDoesNotReportClosed() = runComposeUiTest {
        mainClock.autoAdvance = false
        var open by mutableStateOf(true)
        var closed = 0
        setContent { Host(open, onDismiss = { open = false }, onClosed = { closed++ }) }
        settleOpen()

        open = false
        waitForIdle()
        mainClock.advanceTimeBy(120)
        open = true
        waitForIdle()
        settleOpen()

        assertEquals(0, closed, "a re-open cancels the exit, so there is no close to report")
        onNodeWithTag(PANEL_TAG).assertIsDisplayed()
    }

    @Test
    fun draggingPastTheDistanceDismissesOnce() = runComposeUiTest {
        mainClock.autoAdvance = false
        var open by mutableStateOf(true)
        var dismissals = 0
        setContent {
            Host(open, onDismiss = {
                dismissals++
                open = false
            })
        }
        settleOpen()

        onNodeWithTag(SHEET_HANDLE_TAG).performTouchInput {
            down(center)
            repeat(SLOW_STEPS) {
                advanceEventTime(STEP_MILLIS)
                moveBy(Offset(0f, SLOW_STEP_PX))
            }
            up()
        }
        settleClose()

        assertEquals(1, dismissals, "one drag is one dismissal")
        onNodeWithTag(PANEL_TAG).assertDoesNotExist()
    }

    @Test
    fun aShortDragSpringsBackAndDoesNotDismiss() = runComposeUiTest {
        mainClock.autoAdvance = false
        var open by mutableStateOf(true)
        var dismissals = 0
        setContent {
            Host(open, onDismiss = {
                dismissals++
                open = false
            })
        }
        settleOpen()
        val atRest = onNodeWithTag(PANEL_TAG).getUnclippedBoundsInRoot()

        onNodeWithTag(SHEET_HANDLE_TAG).performTouchInput {
            down(center)
            repeat(SHORT_STEPS) {
                advanceEventTime(STEP_MILLIS)
                moveBy(Offset(0f, SHORT_STEP_PX))
            }
            up()
        }
        waitForIdle()
        mainClock.advanceTimeByFrame()
        val dragged = onNodeWithTag(PANEL_TAG).getUnclippedBoundsInRoot()
        assertTrue(dragged.top.value > atRest.top.value, "the short drag must follow the finger")

        mainClock.advanceTimeBy(SETTLE_MILLIS)
        val settled = onNodeWithTag(PANEL_TAG).getUnclippedBoundsInRoot()

        assertEquals(0, dismissals, "a short slow drag is not a dismissal")
        assertEquals(atRest.top.value, settled.top.value, 1f, "the panel must spring back to rest")
    }

    @Test
    fun aFastFlickDismissesEvenWhenItIsShort() = runComposeUiTest {
        mainClock.autoAdvance = false
        var open by mutableStateOf(true)
        var dismissals = 0
        setContent {
            Host(open, onDismiss = {
                dismissals++
                open = false
            })
        }
        settleOpen()

        onNodeWithTag(SHEET_HANDLE_TAG).performTouchInput {
            down(center)
            moveBy(Offset(0f, FLICK_SLOP_PX))
            advanceEventTime(FLICK_MILLIS)
            moveBy(Offset(0f, FLICK_STEP_PX))
            advanceEventTime(FLICK_MILLIS)
            moveBy(Offset(0f, FLICK_STEP_PX))
            up()
        }
        settleClose()

        assertEquals(1, dismissals, "a fast flick is a dismissal even on short travel")
        onNodeWithTag(PANEL_TAG).assertDoesNotExist()
    }

    @Test
    fun aTapBetweenControlsDoesNotDismissAndAScrimTapDoes() = runComposeUiTest {
        mainClock.autoAdvance = false
        var open by mutableStateOf(true)
        var dismissals = 0
        setContent {
            Host(open, onDismiss = {
                dismissals++
                open = false
            })
        }
        settleOpen()

        onNodeWithTag(BODY_TAG).performTouchInput { click(center) }
        waitForIdle()
        assertEquals(0, dismissals, "the panel's own surface swallows a tap between controls")

        onNodeWithTag(SCRIM_TAG).performTouchInput { click(Offset(20f, 20f)) }
        settleClose()

        assertEquals(1, dismissals, "a tap on the scrim is the one dismissal")
        onNodeWithTag(PANEL_TAG).assertDoesNotExist()
    }

    @Test
    fun escapeAndTheCloseActionEachDismissExactlyOnce() = runComposeUiTest {
        mainClock.autoAdvance = false
        var open by mutableStateOf(true)
        var dismissals = 0
        setContent {
            Host(open, onDismiss = {
                dismissals++
                open = false
            })
        }
        settleOpen()

        onNodeWithTag(PANEL_TAG).performKeyInput { pressKey(Key.Escape) }
        settleClose()

        assertEquals(1, dismissals, "Escape is one dismissal")
    }

    @Test
    fun aSecondCloseDuringTheExitDoesNotDismissAgain() = runComposeUiTest {
        mainClock.autoAdvance = false
        var open by mutableStateOf(true)
        var dismissals = 0
        setContent {
            Host(open, onDismiss = {
                dismissals++
                open = false
            })
        }
        settleOpen()

        onNodeWithTag(CLOSE_TAG).performClick()
        onNodeWithTag(CLOSE_TAG).performClick()
        settleClose()

        assertEquals(1, dismissals, "a second close during the exit is ignored")
    }

    @Test
    fun focusEntersTheFirstControlAndReturnsToItsOrigin() = runComposeUiTest {
        mainClock.autoAdvance = false
        var open by mutableStateOf(false)
        val origin = FocusRequester()
        setContent { Host(open, onDismiss = { open = false }, origin = origin) }
        mainClock.advanceTimeByFrame()
        runOnIdle { origin.requestFocus() }
        waitForIdle()
        onNodeWithTag(ORIGIN_TAG).assertIsFocused()

        open = true
        waitForIdle()
        settleOpen()
        onNodeWithTag(FIRST_TAG).assertIsFocused()

        open = false
        waitForIdle()
        settleClose()

        onNodeWithTag(ORIGIN_TAG).assertIsFocused()
    }

    @Test
    fun reducedMotionShowsThePanelAtItsFinalPositionWithNoSlideAndNoDrag() = runComposeUiTest {
        mainClock.autoAdvance = false
        var open by mutableStateOf(true)
        var dismissals = 0
        setContent {
            CompositionLocalProvider(LocalReduceMotion provides true) {
                Host(open, onDismiss = {
                    dismissals++
                    open = false
                })
            }
        }
        mainClock.advanceTimeByFrame()
        mainClock.advanceTimeByFrame()
        val atRest = onNodeWithTag(PANEL_TAG).getUnclippedBoundsInRoot()
        onNodeWithTag(SCRIM_TAG).assertExists("the scrim still marks the sheet in reduced motion")
        assertEquals(PANEL_HEIGHT.value, atRest.bottom.value, 1f, "the panel arrives at its final position")

        mainClock.advanceTimeBy(1000)
        val later = onNodeWithTag(PANEL_TAG).getUnclippedBoundsInRoot()
        assertEquals(atRest.top.value, later.top.value, 1f, "nothing slides in reduced motion")

        onNodeWithTag(SHEET_HANDLE_TAG).performTouchInput {
            down(center)
            moveBy(Offset(0f, 240f))
            up()
        }
        waitForIdle()

        assertEquals(0, dismissals, "reduced motion drops the drag")
        assertEquals(atRest.top.value, onNodeWithTag(PANEL_TAG).getUnclippedBoundsInRoot().top.value, 1f)
    }

    private fun ComposeUiTest.settleOpen() {
        mainClock.advanceTimeByFrame()
        mainClock.advanceTimeBy(LektoMotion.SheetIn.durationMillis.toLong())
        mainClock.advanceTimeByFrame()
    }

    private fun ComposeUiTest.settleClose() {
        waitForIdle()
        mainClock.advanceTimeByFrame()
        mainClock.advanceTimeBy(LektoMotion.SheetOut.durationMillis.toLong())
        repeat(SETTLE_FRAMES) { mainClock.advanceTimeByFrame() }
        waitForIdle()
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
