package app.lekto.ui

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import app.lekto.text.LocalAppTexts
import app.lekto.text.appTextsFor
import app.lekto.theme.LektoTheme
import app.lekto.theme.Light
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The confirmation dialogue's action roles on the runtime the app ships on
 * (ADR-0059; docs/design.md §2.4, §8): both choices are buttons and each reaches
 * its own seam. The painted red is pinned by the desktop twin and the delete
 * golden, where pixels can be read.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ConfirmationDialogSemanticsTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun theCancelAndConfirmAreButtons() {
        compose.setContent { Dialog() }

        compose.onNodeWithTag(CONFIRM_DIALOG_CANCEL_TAG).assertHasClickAction()
        compose.onNodeWithTag(CONFIRM_DIALOG_CONFIRM_TAG).assertHasClickAction()
    }

    @Test
    fun theConfirmAndCancelReachTheirSeams() {
        var confirmed = false
        var dismissed = false
        compose.setContent { Dialog(onConfirm = { confirmed = true }, onDismiss = { dismissed = true }) }

        compose.onNodeWithTag(CONFIRM_DIALOG_CANCEL_TAG).performClick()
        assertTrue(dismissed)
        assertFalse("cancel must not confirm", confirmed)

        compose.onNodeWithTag(CONFIRM_DIALOG_CONFIRM_TAG).performClick()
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
