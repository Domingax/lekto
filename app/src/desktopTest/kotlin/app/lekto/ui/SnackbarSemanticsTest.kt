package app.lekto.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import app.lekto.text.LocalAppTexts
import app.lekto.text.appTextsFor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** How long the test waits for the one-second success timer to fire. */
private const val AUTO_DISMISS_WAIT_MILLIS = 2_000L

/** How long the test waits to prove an indefinite snackbar did not leave on its own. */
private const val SETTLE_MILLIS = 10_000L

/** The snackbar's behaviour through semantics (docs/design.md §8; ADR-0059). */
@OptIn(ExperimentalTestApi::class)
class SnackbarSemanticsTest {

    @Test
    fun theActionIsAButtonThatDismisses() = runComposeUiTest {
        var acted = false
        var dismissed = false
        setContent {
            Host(
                actionLabel = "Retry",
                onAction = { acted = true },
                onDismiss = { dismissed = true },
            )
        }

        onNodeWithTag(SNACKBAR_ACTION_TAG).assertIsDisplayed().performClick()

        assertTrue(acted)
        assertTrue(dismissed)
    }

    @Test
    fun anActionCanLeaveTheDismissalToTheCallSite() = runComposeUiTest {
        var acted = false
        var dismissed = false
        setContent {
            Host(
                actionLabel = "Retry",
                onAction = { acted = true },
                onDismiss = { dismissed = true },
                dismissOnAction = false,
            )
        }

        onNodeWithTag(SNACKBAR_ACTION_TAG).assertIsDisplayed().performClick()

        assertTrue(acted)
        assertFalse(dismissed)
    }

    @Test
    fun thePointerClientGetsACloseThatDismisses() = runComposeUiTest {
        var dismissed = false
        setContent { Host(onDismiss = { dismissed = true }) }

        onNodeWithTag(SNACKBAR_CLOSE_TAG).assertIsDisplayed().performClick()

        assertTrue(dismissed)
    }

    @Test
    fun aSuccessLeavesAfterItsDuration() = runComposeUiTest {
        var shown by mutableStateOf(true)
        var dismissed = false
        setContent {
            Host(
                shown = shown,
                autoDismissMillis = 1L,
                onDismiss = {
                    dismissed = true
                    shown = false
                },
            )
        }

        waitUntil(timeoutMillis = AUTO_DISMISS_WAIT_MILLIS) { dismissed }

        onNodeWithTag(SNACKBAR_TAG).assertDoesNotExist()
    }

    @Test
    fun aFailureWithoutADurationStays() = runComposeUiTest {
        mainClock.autoAdvance = false
        setContent { Host() }

        mainClock.advanceTimeBy(SETTLE_MILLIS)
        waitForIdle()

        onNodeWithTag(SNACKBAR_TAG).assertIsDisplayed()
    }

    @Test
    fun theMessageIsAnnouncedThroughTheOneLiveRegion() = runComposeUiTest {
        val announcer = Announcer()
        setContent {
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
