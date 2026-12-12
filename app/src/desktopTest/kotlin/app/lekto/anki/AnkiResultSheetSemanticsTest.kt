package app.lekto.anki

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import app.lekto.integrations.anki.AnkiBatchResult
import app.lekto.integrations.anki.AnkiFailure
import app.lekto.integrations.anki.AnkiWordFailure
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * The bulk send's result sheet (issue #344; ticket #351; plate C4): the three
 * counts, every failure named with its word and the app's own localised reason,
 * and the footnote that existing notes are never modified. No toast and no
 * dialog: a sheet, with one close action.
 */
@OptIn(ExperimentalTestApi::class)
@Suppress("TooManyFunctions") // One case per fact the sheet can state to the reader.
class AnkiResultSheetSemanticsTest {

    @Test
    fun theSheetCountsAddedSkippedAndFailed() = runComposeUiTest {
        setContent { Sheet(AnkiBatchResult(added = 4, skipped = 2, failures = listOf(failure("lanterne")))) }

        onNodeWithTag(ANKI_RESULT_TAG).assertIsDisplayed()
        onNodeWithTag(ANKI_RESULT_ADDED_TAG).assertTextEquals("4 added")
        onNodeWithTag(ANKI_RESULT_SKIPPED_TAG).assertTextEquals("2 already there")
        onNodeWithTag(ANKI_RESULT_FAILED_TAG).assertTextEquals("1 failed")
    }

    @Test
    fun aFullSuccessSaysZeroFailuresRatherThanHidingThem() = runComposeUiTest {
        setContent { Sheet(AnkiBatchResult(added = 7, skipped = 1, failures = emptyList())) }

        onNodeWithTag(ANKI_RESULT_FAILED_TAG).assertTextEquals("0 failed")
        onNodeWithText("0 failed").assertIsDisplayed()
    }

    @Test
    fun aCountOfOneIsSingular() = runComposeUiTest {
        setContent { Sheet(AnkiBatchResult(added = 1, skipped = 1, failures = listOf(failure("lanterne")))) }

        onNodeWithTag(ANKI_RESULT_ADDED_TAG).assertTextEquals("1 added")
        onNodeWithTag(ANKI_RESULT_SKIPPED_TAG).assertTextEquals("1 already there")
        onNodeWithTag(ANKI_RESULT_FAILED_TAG).assertTextEquals("1 failed")
    }

    @Test
    fun everyFailureNamesItsWordAndTheAppsReason() = runComposeUiTest {
        // A partial batch keeps every failure in the order it happened, and the
        // reason is the same line the per-word panel writes — never a provider's
        // own message (ticket #350).
        setContent {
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

        onNodeWithTag(ankiResultFailureTag(0)).assertTextEquals("lanterne — Couldn't send to Anki.")
        onNodeWithTag(ankiResultFailureTag(1))
            .assertTextEquals("mécontentement — AnkiDroid access wasn't allowed.")
    }

    @Test
    fun aWholeBatchRefusalIsOneLineRatherThanOnePerWord() = runComposeUiTest {
        // A denied permission is the batch's condition, so the sheet says it once
        // and names no word it never tried (ticket #353).
        setContent {
            Sheet(
                AnkiBatchResult(
                    added = 1,
                    skipped = 0,
                    failures = emptyList(),
                    aborted = AnkiFailure.PERMISSION_DENIED,
                ),
            )
        }

        onNodeWithTag(ANKI_RESULT_ABORTED_TAG).assertTextEquals("AnkiDroid access wasn't allowed.")
        onNodeWithTag(ANKI_RESULT_FAILED_TAG).assertTextEquals("1 failed")
        onNodeWithTag(ankiResultFailureTag(0)).assertDoesNotExist()
    }

    @Test
    fun aWordWithoutAContextSaysItFellBackToRecognition() = runComposeUiTest {
        // A context-only setting without a context is a fact, not a failure: the
        // sheet states it once, in the muted ink, beside the counts (ticket #353).
        setContent {
            Sheet(
                AnkiBatchResult(
                    added = 2,
                    skipped = 0,
                    failures = emptyList(),
                    fallbacks = listOf("lanterne", "mécontentement"),
                ),
            )
        }

        onNodeWithTag(ANKI_RESULT_FALLBACK_TAG)
            .assertTextEquals("2 words had no context and used recognition cards.")
        onNodeWithText("2 words had no context and used recognition cards.").assertIsDisplayed()
    }

    @Test
    fun oneFallbackIsSingular() = runComposeUiTest {
        setContent {
            Sheet(
                AnkiBatchResult(
                    added = 1,
                    skipped = 0,
                    failures = emptyList(),
                    fallbacks = listOf("lanterne"),
                ),
            )
        }

        onNodeWithTag(ANKI_RESULT_FALLBACK_TAG)
            .assertTextEquals("1 word had no context and used a recognition card.")
    }

    @Test
    fun aBatchWhoseCardCouldNotBeSuspendedSaysItOnce() = runComposeUiTest {
        // The note landed and is still an addition; the card that could not be
        // suspended is stated once for the batch, not once per card (ticket #434).
        setContent {
            Sheet(
                AnkiBatchResult(
                    added = 3,
                    skipped = 0,
                    failures = emptyList(),
                    leftActive = listOf("lanterne", "mécontentement"),
                ),
            )
        }

        onNodeWithTag(ANKI_RESULT_LEFT_ACTIVE_TAG)
            .assertTextEquals("2 cards couldn't be suspended and are still active.")
        onAllNodesWithTag(ANKI_RESULT_LEFT_ACTIVE_TAG).assertCountEquals(1)
        onNodeWithTag(ANKI_RESULT_FAILED_TAG).assertTextEquals("0 failed")
    }

    @Test
    fun oneCardLeftActiveIsSingular() = runComposeUiTest {
        setContent {
            Sheet(
                AnkiBatchResult(
                    added = 1,
                    skipped = 0,
                    failures = emptyList(),
                    leftActive = listOf("lanterne"),
                ),
            )
        }

        onNodeWithTag(ANKI_RESULT_LEFT_ACTIVE_TAG)
            .assertTextEquals("1 card couldn't be suspended and is still active.")
    }

    @Test
    fun theCloseActionDismissesTheResult() = runComposeUiTest {
        var dismissed = false
        setContent {
            Sheet(AnkiBatchResult(added = 1, skipped = 0, failures = emptyList()), onDismiss = {
                dismissed =
                    true
            })
        }

        onNodeWithTag(ANKI_RESULT_CLOSE_TAG).performClick()

        assertTrue(dismissed, "the result has one close action, the way every sheet does")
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
