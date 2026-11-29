package app.lekto.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import app.lekto.navigation.BackStack
import app.lekto.navigation.Destination
import app.lekto.navigation.ShellSection
import app.lekto.theme.LektoSpacing
import app.lekto.theme.LektoTheme
import app.lekto.theme.LocalReduceMotion
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The screen host's contract (issue #336; docs/design.md §8, §9): a push slides a
 * screen in over an inert base and lands focus on its back control; a pop hands
 * focus back to the row that opened it, or to the section's title when that row
 * has gone; the first composition neither focuses nor animates; and reduced motion
 * changes the screen without travel but still moves focus.
 *
 * The frames themselves are pinned by `ScreenHostGoldenTest`; this suite is what a
 * keyboard and a screen reader meet.
 *
 * The Android twin is the same-named file under `androidUnitTest` (the parity
 * rule, issue #73).
 */
@OptIn(ExperimentalTestApi::class)
class ScreenHostSemanticsTest {

    @Test
    fun aPushLandsFocusOnTheBackControl() = runComposeUiTest {
        val host = HostState()
        val focus = FocusReturn()
        setContent { Harness(host, focus) }

        onNodeWithTag(ROW_TAG).performClick()
        waitForIdle()

        onNodeWithTag(BACK_TAG).assertIsFocused()
    }

    @Test
    fun aPopReturnsFocusToTheRowThatOpenedTheScreen() = runComposeUiTest {
        val host = HostState()
        val focus = FocusReturn()
        setContent { Harness(host, focus) }
        onNodeWithTag(ROW_TAG).performClick()
        waitForIdle()

        onNodeWithTag(BACK_TAG).performClick()
        waitForIdle()

        onNodeWithTag(ROW_TAG).assertIsFocused()
    }

    @Test
    fun aPopWithNoOriginLandsFocusOnTheSectionTitle() = runComposeUiTest {
        val host = HostState()
        val focus = FocusReturn()
        setContent { Harness(host, focus) }
        onNodeWithTag(ROW_TAG).performClick()
        waitForIdle()

        // Marking a book finished removes the card behind the reader; a pop then
        // has no row to return to and must not strand focus.
        onNodeWithTag(FINISH_TAG).performClick()
        onNodeWithTag(BACK_TAG).performClick()
        waitForIdle()

        onNodeWithTag(ROW_TAG).assertDoesNotExist()
        onNodeWithTag(TITLE_TAG).assertIsFocused()
    }

    @Test
    fun theBaseIsInertWhileTheScreenIsPushed() = runComposeUiTest {
        val host = HostState()
        val focus = FocusReturn()
        mainClock.autoAdvance = false
        setContent { Harness(host, focus) }

        onNodeWithTag(ROW_TAG).performClick()
        // One frame into the 300 ms: both layers are composed, and the base must
        // already be unreachable — no semantics, no focus, no pointer.
        mainClock.advanceTimeByFrame()

        onNodeWithTag(TITLE_TAG).assertDoesNotExist()
        onNodeWithTag(ROW_TAG).assertDoesNotExist()
        onNodeWithTag(BACK_TAG).assertIsFocused()
    }

    @Test
    fun theBaseTakesNoTapWhileTheScreenIsPushed() = runComposeUiTest {
        val host = HostState()
        val focus = FocusReturn()
        mainClock.autoAdvance = false
        setContent { Harness(host, focus) }
        mainClock.advanceTimeByFrame()
        val row = onNodeWithTag(ROW_TAG).fetchSemanticsNode().boundsInRoot

        onNodeWithTag(ROW_TAG).performClick()
        mainClock.advanceTimeByFrame()

        // One frame in, the incoming screen is still off the trailing edge, so a
        // tap lands on the base. The base is inert: the tap must not reach the row.
        onRoot().performTouchInput { click(row.center) }
        mainClock.advanceTimeBy(SETTLE_MILLIS)

        assertEquals(1, host.opens, "the base took no tap while the screen was pushed")
    }

    @Test
    fun theFirstFrameHasNoFocusAndNoAnimation() = runComposeUiTest {
        val host = HostState()
        val focus = FocusReturn()
        mainClock.autoAdvance = false
        setContent { Harness(host, focus) }
        mainClock.advanceTimeByFrame()

        val first = onNodeWithTag(TITLE_TAG).getUnclippedBoundsInRoot()
        focusedNodes().assertCountEquals(0)

        mainClock.advanceTimeBy(SETTLE_MILLIS)

        assertEquals(first, onNodeWithTag(TITLE_TAG).getUnclippedBoundsInRoot(), "the first frame is already at rest")
    }

    @Test
    fun reducedMotionChangesTheScreenWithoutTravelAndStillMovesFocus() = runComposeUiTest {
        val host = HostState()
        val focus = FocusReturn()
        mainClock.autoAdvance = false
        setContent { Harness(host, focus, reduceMotion = true) }
        mainClock.advanceTimeByFrame()

        onNodeWithTag(ROW_TAG).performClick()
        mainClock.advanceTimeByFrame()

        // No travel: the pushed screen is already where it will settle, and focus
        // has still moved to its back control.
        val back = onNodeWithTag(BACK_TAG).getUnclippedBoundsInRoot()
        onNodeWithTag(BACK_TAG).assertIsFocused()
        onNodeWithTag(TITLE_TAG).assertDoesNotExist()

        mainClock.advanceTimeBy(SETTLE_MILLIS)

        assertEquals(back, onNodeWithTag(BACK_TAG).getUnclippedBoundsInRoot(), "reduced motion drops the travel")
    }

    /** The one place in this suite where focus is asserted to be nowhere: the first frame. */
    private fun ComposeUiTest.focusedNodes() =
        onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.Focused, true))
}

/** The host's state: where it is, and whether the row that opened the screen still exists. */
private class HostState {
    var stack by mutableStateOf(BackStack.Root.select(ShellSection.SETTINGS))
    var rowPresent by mutableStateOf(true)
    var opens by mutableStateOf(0)
}

/** The host over a Library root and one pushed screen, driven by a real back stack. */
@Composable
private fun Harness(host: HostState, focus: FocusReturn, reduceMotion: Boolean = false) {
    CompositionLocalProvider(LocalFocusReturn provides focus, LocalReduceMotion provides reduceMotion) {
        LektoTheme {
            ScreenHost(host.stack) { destination ->
                when (destination) {
                    Destination.Settings -> Base(host)
                    else -> Pushed(host)
                }
            }
        }
    }
}

/** The root: a section title and the row that opens the screen. */
@Composable
private fun Base(host: HostState) {
    val focus = LocalFocusReturn.current
    Column(Modifier.fillMaxSize().padding(LektoSpacing.ScreenEdge)) {
        Text(
            text = "Settings",
            modifier = Modifier.testTag(TITLE_TAG).sectionTitle(ShellSection.SETTINGS),
        )
        if (host.rowPresent) {
            Pressable(
                onClick = {
                    focus?.opened(ROW_TAG)
                    host.opens++
                    host.stack = host.stack.push(Destination.Languages)
                },
                modifier = Modifier.testTag(ROW_TAG).focusReturnOrigin(ROW_TAG),
            ) {
                Text("The Lantern Keeper")
            }
        }
    }
}

/** The pushed screen: a header whose back button takes the focus, and a control that removes the origin. */
@Composable
private fun Pushed(host: HostState) {
    Column(Modifier.fillMaxSize()) {
        ScreenHeader(
            title = "Languages",
            backTag = BACK_TAG,
            titleTag = PUSHED_TITLE_TAG,
            onBack = { host.stack = host.stack.back() },
        )
        Pressable(
            onClick = { host.rowPresent = false },
            modifier = Modifier.testTag(FINISH_TAG).padding(LektoSpacing.ScreenEdge),
        ) {
            Text("Finish")
        }
    }
}

private const val TITLE_TAG = "host-title"
private const val ROW_TAG = "host-row"
private const val BACK_TAG = "host-back"
private const val PUSHED_TITLE_TAG = "host-pushed-title"
private const val FINISH_TAG = "host-finish"

/** Long enough that any transition in flight has finished. */
private const val SETTLE_MILLIS: Long = 1_000
