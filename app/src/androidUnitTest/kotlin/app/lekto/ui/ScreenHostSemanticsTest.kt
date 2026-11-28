package app.lekto.ui

import androidx.activity.ComponentActivity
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
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import app.lekto.navigation.BackStack
import app.lekto.navigation.Destination
import app.lekto.navigation.ShellSection
import app.lekto.theme.LektoSpacing
import app.lekto.theme.LektoTheme
import app.lekto.theme.LocalReduceMotion
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The same-named twin of `app/desktopTest`'s `ScreenHostSemanticsTest` (the parity
 * rule, issue #73): the screen host's focus return, its inert base, its still
 * first frame and its reduced-motion path, on the runtime Android enforces.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h640dp")
class ScreenHostSemanticsTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun aPushLandsFocusOnTheBackControl() {
        val host = HostState()
        val focus = FocusReturn()
        compose.setContent { Harness(host, focus) }

        compose.onNodeWithTag(ROW_TAG).performClick()
        compose.waitForIdle()

        compose.onNodeWithTag(BACK_TAG).assertIsFocused()
    }

    @Test
    fun aPopReturnsFocusToTheRowThatOpenedTheScreen() {
        val host = HostState()
        val focus = FocusReturn()
        compose.setContent { Harness(host, focus) }
        compose.onNodeWithTag(ROW_TAG).performClick()
        compose.waitForIdle()

        compose.onNodeWithTag(BACK_TAG).performClick()
        compose.waitForIdle()

        compose.onNodeWithTag(ROW_TAG).assertIsFocused()
    }

    @Test
    fun aPopWithNoOriginLandsFocusOnTheSectionTitle() {
        val host = HostState()
        val focus = FocusReturn()
        compose.setContent { Harness(host, focus) }
        compose.onNodeWithTag(ROW_TAG).performClick()
        compose.waitForIdle()

        compose.onNodeWithTag(FINISH_TAG).performClick()
        compose.onNodeWithTag(BACK_TAG).performClick()
        compose.waitForIdle()

        compose.onNodeWithTag(ROW_TAG).assertDoesNotExist()
        compose.onNodeWithTag(TITLE_TAG).assertIsFocused()
    }

    @Test
    fun theBaseIsInertWhileTheScreenIsPushed() {
        val host = HostState()
        val focus = FocusReturn()
        compose.mainClock.autoAdvance = false
        compose.setContent { Harness(host, focus) }

        compose.onNodeWithTag(ROW_TAG).performClick()
        compose.mainClock.advanceTimeByFrame()

        compose.onNodeWithTag(TITLE_TAG).assertDoesNotExist()
        compose.onNodeWithTag(ROW_TAG).assertDoesNotExist()
        compose.onNodeWithTag(BACK_TAG).assertIsFocused()
    }

    @Test
    fun theBaseTakesNoTapWhileTheScreenIsPushed() {
        val host = HostState()
        val focus = FocusReturn()
        compose.mainClock.autoAdvance = false
        compose.setContent { Harness(host, focus) }
        compose.mainClock.advanceTimeByFrame()
        val row = compose.onNodeWithTag(ROW_TAG).fetchSemanticsNode().boundsInRoot

        compose.onNodeWithTag(ROW_TAG).performClick()
        compose.mainClock.advanceTimeByFrame()

        // One frame in, the incoming screen is still off the trailing edge, so a
        // tap lands on the base. The base is inert: the tap must not reach the row.
        compose.onRoot().performTouchInput { click(row.center) }
        compose.mainClock.advanceTimeBy(SETTLE_MILLIS)

        assertEquals("the base took no tap while the screen was pushed", 1, host.opens)
    }

    @Test
    fun theFirstFrameHasNoFocusAndNoAnimation() {
        val host = HostState()
        val focus = FocusReturn()
        compose.mainClock.autoAdvance = false
        compose.setContent { Harness(host, focus) }
        compose.mainClock.advanceTimeByFrame()

        val first = compose.onNodeWithTag(TITLE_TAG).getUnclippedBoundsInRoot()
        compose.onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.Focused, true))
            .assertCountEquals(0)

        compose.mainClock.advanceTimeBy(SETTLE_MILLIS)

        assertEquals(
            "the first frame is already at rest",
            first,
            compose.onNodeWithTag(TITLE_TAG).getUnclippedBoundsInRoot(),
        )
    }

    @Test
    fun reducedMotionChangesTheScreenWithoutTravelAndStillMovesFocus() {
        val host = HostState()
        val focus = FocusReturn()
        compose.mainClock.autoAdvance = false
        compose.setContent { Harness(host, focus, reduceMotion = true) }
        compose.mainClock.advanceTimeByFrame()

        compose.onNodeWithTag(ROW_TAG).performClick()
        compose.mainClock.advanceTimeByFrame()

        val back = compose.onNodeWithTag(BACK_TAG).getUnclippedBoundsInRoot()
        compose.onNodeWithTag(BACK_TAG).assertIsFocused()
        compose.onNodeWithTag(TITLE_TAG).assertDoesNotExist()

        compose.mainClock.advanceTimeBy(SETTLE_MILLIS)

        assertEquals(
            "reduced motion drops the travel",
            back,
            compose.onNodeWithTag(BACK_TAG).getUnclippedBoundsInRoot(),
        )
    }
}

/** The host's state: where it is, and whether the row that opened the screen still exists. */
private class HostState {
    var stack by mutableStateOf(BackStack.Root.select(ShellSection.SETTINGS))
    var rowPresent by mutableStateOf(true)
    var opens by mutableStateOf(0)
}

/** The host over a Settings root and one pushed screen, driven by a real back stack. */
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
