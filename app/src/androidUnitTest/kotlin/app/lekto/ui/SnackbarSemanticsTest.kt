package app.lekto.ui

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import app.lekto.text.LocalAppTexts
import app.lekto.text.appTextsFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** How long the test waits for the one-second success timer to fire. */
private const val AUTO_DISMISS_WAIT_MILLIS = 2_000L

/** How long the test waits to prove an indefinite snackbar did not leave on its own. */
private const val SETTLE_MILLIS = 10_000L

/**
 * The snackbar on a simulated Android runtime: the touch client's answer is the
 * swipe, with no visible close, and the same action, duration and announcement
 * as the desktop twin (docs/design.md §8; ADR-0059).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SnackbarSemanticsTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun theActionIsAButtonThatDismisses() {
        var acted = false
        var dismissed = false
        compose.setContent {
            Host(
                actionLabel = "Retry",
                onAction = { acted = true },
                onDismiss = { dismissed = true },
            )
        }

        compose.onNodeWithTag(SNACKBAR_ACTION_TAG).assertIsDisplayed().performClick()

        assertTrue(acted)
        assertTrue(dismissed)
    }

    @Test
    fun anActionCanLeaveTheDismissalToTheCallSite() {
        var acted = false
        var dismissed = false
        compose.setContent {
            Host(
                actionLabel = "Retry",
                onAction = { acted = true },
                onDismiss = { dismissed = true },
                dismissOnAction = false,
            )
        }

        compose.onNodeWithTag(SNACKBAR_ACTION_TAG).assertIsDisplayed().performClick()

        assertTrue(acted)
        assertFalse(dismissed)
    }

    @Test
    fun theTouchClientHasNoVisibleCloseAndTalksBackADismiss() {
        var dismissed = false
        compose.setContent { Host(onDismiss = { dismissed = true }) }

        compose.onNodeWithTag(SNACKBAR_CLOSE_TAG).assertDoesNotExist()
        val actions = compose.onNodeWithTag(SNACKBAR_TAG)
            .fetchSemanticsNode()
            .config[SemanticsActions.CustomActions]
        val close = actions.first { action -> action.label == "Close" }

        assertTrue(close.action())
        assertTrue(dismissed)
    }

    @Test
    fun theTouchClientSwipesTheSnackbarAway() {
        var dismissed = false
        compose.setContent { Host(onDismiss = { dismissed = true }) }

        compose.onNodeWithTag(SNACKBAR_TAG).performTouchInput { swipeLeft() }

        assertTrue(dismissed)
    }

    @Test
    fun aSuccessLeavesAfterItsDuration() {
        var shown by mutableStateOf(true)
        var dismissed = false
        compose.setContent {
            Host(
                shown = shown,
                autoDismissMillis = 1L,
                onDismiss = {
                    dismissed = true
                    shown = false
                },
            )
        }

        compose.waitUntil(timeoutMillis = AUTO_DISMISS_WAIT_MILLIS) { dismissed }

        compose.onNodeWithTag(SNACKBAR_TAG).assertDoesNotExist()
    }

    @Test
    fun aFailureWithoutADurationStays() {
        compose.mainClock.autoAdvance = false
        compose.setContent { Host() }

        compose.mainClock.advanceTimeBy(SETTLE_MILLIS)
        compose.waitForIdle()

        compose.onNodeWithTag(SNACKBAR_TAG).assertIsDisplayed()
    }

    @Test
    fun theMessageIsAnnouncedThroughTheOneLiveRegion() {
        val announcer = Announcer()
        compose.setContent {
            CompositionLocalProvider(LocalAnnouncer provides announcer) {
                Host()
            }
        }

        assertEquals("Download failed.", announcer.message)
    }

    @Composable
    @Suppress("LongParameterList") // The test drives every snackbar parameter from one place.
    private fun Host(
        shown: Boolean = true,
        actionLabel: String? = null,
        autoDismissMillis: Long? = null,
        onAction: () -> Unit = {},
        onDismiss: () -> Unit = {},
        dismissOnAction: Boolean = true,
    ) {
        if (!shown) return
        CompositionLocalProvider(LocalAppTexts provides appTextsFor("en")) {
            Snackbar(
                message = "Download failed.",
                onDismiss = onDismiss,
                actionLabel = actionLabel,
                onAction = onAction,
                dismissOnAction = dismissOnAction,
                autoDismissMillis = autoDismissMillis,
            )
        }
    }
}
