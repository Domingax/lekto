package app.lekto.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import app.lekto.text.LocalAppTexts
import app.lekto.text.appTextsFor
import app.lekto.theme.LektoTheme
import app.lekto.theme.Light
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** The row of the button sampled for its fill: near the top edge, clear of the label's ink. */
private const val FILL_SAMPLE_ROWS = 8

/**
 * The confirmation dialogue's action vocabulary (ADR-0059; docs/design.md §2.4, §8):
 * both choices are buttons, the cancel keeps the paper and the destructive confirm
 * fills with the error colour. The colour is read from the painted frame rather
 * than from the token, so a later refactor cannot quietly drop the fill.
 */
@OptIn(ExperimentalTestApi::class)
class ConfirmationDialogSemanticsTest {

    @Test
    fun theCancelAndConfirmAreButtons() = runComposeUiTest {
        setContent { Dialog() }

        onNodeWithTag(CONFIRM_DIALOG_CANCEL_TAG).assertHasClickAction()
        onNodeWithTag(CONFIRM_DIALOG_CONFIRM_TAG).assertHasClickAction()
    }

    @Test
    fun theDestructiveConfirmFillsWithTheErrorColour() = runComposeUiTest {
        setContent { Dialog() }

        val confirm = onNodeWithTag(CONFIRM_DIALOG_CONFIRM_TAG).captureToImage().toPixelMap()
        val cancel = onNodeWithTag(CONFIRM_DIALOG_CANCEL_TAG).captureToImage().toPixelMap()

        assertEquals(
            Light.error,
            confirm[confirm.width / 2, confirm.height / FILL_SAMPLE_ROWS],
            "the confirm takes the red the identity reserves for an irrevocable act",
        )
        assertNotEquals(
            Light.error,
            cancel[cancel.width / 2, cancel.height / FILL_SAMPLE_ROWS],
            "the cancel keeps the paper rather than taking the error fill",
        )
    }

    @Test
    fun theConfirmAndCancelReachTheirSeams() = runComposeUiTest {
        var confirmed = false
        var dismissed = false
        setContent { Dialog(onConfirm = { confirmed = true }, onDismiss = { dismissed = true }) }

        onNodeWithTag(CONFIRM_DIALOG_CANCEL_TAG).performClick()
        assertTrue(dismissed)
        assertFalse(confirmed, "cancel must not confirm")

        onNodeWithTag(CONFIRM_DIALOG_CONFIRM_TAG).performClick()
        assertTrue(confirmed)
    }

    @Composable
    private fun Dialog(onConfirm: () -> Unit = {}, onDismiss: () -> Unit = {}) {
        LektoTheme(theme = Light) {
            CompositionLocalProvider(LocalAppTexts provides appTextsFor("en")) {
                ConfirmationDialog(
                    title = "Delete “The Lantern Keeper”?",
                    message = "The file goes with it. Your other books and words stay.",
                    confirmLabel = "Delete",
                    onConfirm = onConfirm,
                    onDismiss = onDismiss,
                )
            }
        }
    }
}
