package app.lekto.anki

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import app.lekto.integrations.anki.AnkiBatchResult
import app.lekto.integrations.anki.AnkiFailure
import app.lekto.integrations.anki.AnkiWordFailure
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The bulk send's result sheet on a **simulated Android runtime** (issue #344;
 * ticket #351): the same-named twin of `app/desktopTest`'s
 * `AnkiResultSheetSemanticsTest`. It proves the three counts, each named failure
 * and the footnote on the runtime the phone ships.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36]) // `android-compileSdk`; Robolectric 4.16 supports API 36.
@Suppress("TooManyFunctions") // One case per fact the sheet can state to the reader.
class AnkiResultSheetSemanticsTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun theSheetCountsAddedSkippedAndFailed() {
        compose.setContent { Sheet(AnkiBatchResult(added = 4, skipped = 2, failures = listOf(failure("lanterne")))) }

        compose.onNodeWithTag(ANKI_RESULT_TAG).assertIsDisplayed()
        compose.onNodeWithTag(ANKI_RESULT_ADDED_TAG).assertTextEquals("4 added")
        compose.onNodeWithTag(ANKI_RESULT_SKIPPED_TAG).assertTextEquals("2 already there")
        compose.onNodeWithTag(ANKI_RESULT_FAILED_TAG).assertTextEquals("1 failed")
    }

    @Test
    fun aFullSuccessSaysZeroFailuresRatherThanHidingThem() {
        compose.setContent { Sheet(AnkiBatchResult(added = 7, skipped = 1, failures = emptyList())) }

        compose.onNodeWithTag(ANKI_RESULT_FAILED_TAG).assertTextEquals("0 failed")
        compose.onNodeWithText("0 failed").assertIsDisplayed()
    }

    @Test
    fun aCountOfOneIsSingular() {
        compose.setContent {
            Sheet(AnkiBatchResult(added = 1, skipped = 1, failures = listOf(failure("lanterne"))))
        }

        compose.onNodeWithTag(ANKI_RESULT_ADDED_TAG).assertTextEquals("1 added")
        compose.onNodeWithTag(ANKI_RESULT_SKIPPED_TAG).assertTextEquals("1 already there")
        compose.onNodeWithTag(ANKI_RESULT_FAILED_TAG).assertTextEquals("1 failed")
    }

    @Test
    fun everyFailureNamesItsWordAndTheAppsReason() {
        compose.setContent {
            Sheet(
                AnkiBatchResult(
                    added = 2,
                    skipped = 0,
                    failures = listOf(
                        AnkiWordFailure("lanterne", AnkiFailure.FAILED),
                        AnkiWordFailure("mécontentement", AnkiFailure.PERMISSION_DENIED),
                    ),
                ),
            )
        }

        compose.onNodeWithTag(ankiResultFailureTag(0)).assertTextEquals("lanterne — Couldn't send to Anki.")
        compose.onNodeWithTag(ankiResultFailureTag(1))
            .assertTextEquals("mécontentement — AnkiDroid access wasn't allowed.")
    }

    @Test
    fun aWholeBatchRefusalIsOneLineRatherThanOnePerWord() {
        // A denied permission is the batch's condition, so the sheet says it once
        // and names no word it never tried (ticket #353).
        compose.setContent {
            Sheet(
                AnkiBatchResult(
                    added = 1,
                    skipped = 0,
                    failures = emptyList(),
                    aborted = AnkiFailure.PERMISSION_DENIED,
                ),
            )
        }

        compose.onNodeWithTag(ANKI_RESULT_ABORTED_TAG).assertTextEquals("AnkiDroid access wasn't allowed.")
        compose.onNodeWithTag(ANKI_RESULT_FAILED_TAG).assertTextEquals("1 failed")
        compose.onNodeWithTag(ankiResultFailureTag(0)).assertDoesNotExist()
    }

    @Test
    fun aWordWithoutAContextSaysItFellBackToRecognition() {
        compose.setContent {
            Sheet(
                AnkiBatchResult(
                    added = 2,
                    skipped = 0,
                    failures = emptyList(),
                    fallbacks = listOf("lanterne", "mécontentement"),
                ),
            )
        }

        compose.onNodeWithTag(ANKI_RESULT_FALLBACK_TAG)
            .assertTextEquals("2 words had no context and used recognition cards.")
        compose.onNodeWithText("2 words had no context and used recognition cards.").assertIsDisplayed()
    }

    @Test
    fun oneFallbackIsSingular() {
        compose.setContent {
            Sheet(
                AnkiBatchResult(
                    added = 1,
                    skipped = 0,
                    failures = emptyList(),
                    fallbacks = listOf("lanterne"),
                ),
            )
        }

        compose.onNodeWithTag(ANKI_RESULT_FALLBACK_TAG)
            .assertTextEquals("1 word had no context and used a recognition card.")
    }

    @Test
    fun aBatchWhoseCardCouldNotBeSuspendedSaysItOnce() {
        // The note landed and is still an addition; the card that could not be
        // suspended is stated once for the batch, not once per card (ticket #434).
        compose.setContent {
            Sheet(
                AnkiBatchResult(
                    added = 3,
                    skipped = 0,
                    failures = emptyList(),
                    leftActive = listOf("lanterne", "mécontentement"),
                ),
            )
        }

        compose.onNodeWithTag(ANKI_RESULT_LEFT_ACTIVE_TAG)
            .assertTextEquals("2 cards couldn't be suspended and are still active.")
        compose.onAllNodesWithTag(ANKI_RESULT_LEFT_ACTIVE_TAG).assertCountEquals(1)
        compose.onNodeWithTag(ANKI_RESULT_FAILED_TAG).assertTextEquals("0 failed")
    }

    @Test
    fun oneCardLeftActiveIsSingular() {
        compose.setContent {
            Sheet(
                AnkiBatchResult(
                    added = 1,
                    skipped = 0,
                    failures = emptyList(),
                    leftActive = listOf("lanterne"),
                ),
            )
        }

        compose.onNodeWithTag(ANKI_RESULT_LEFT_ACTIVE_TAG)
            .assertTextEquals("1 card couldn't be suspended and is still active.")
    }

    @Test
    fun theCloseActionDismissesTheResult() {
        var dismissed = false
        compose.setContent {
            Sheet(AnkiBatchResult(added = 1, skipped = 0, failures = emptyList()), onDismiss = { dismissed = true })
        }

        compose.onNodeWithTag(ANKI_RESULT_CLOSE_TAG).performClick()

        assertTrue("the result has one close action, the way every sheet does", dismissed)
    }

    /** The result sheet over a phone-sized paper, as the list would raise it. */
    @Composable
    private fun Sheet(result: AnkiBatchResult, onDismiss: () -> Unit = {}) {
        MaterialTheme {
            Box(Modifier.size(width = 360.dp, height = 640.dp)) {
                AnkiResultSheet(result = result, onDismiss = onDismiss)
            }
        }
    }

    /** One word the batch could not send. */
    private fun failure(word: String, reason: AnkiFailure = AnkiFailure.FAILED): AnkiWordFailure =
        AnkiWordFailure(word, reason)
}
