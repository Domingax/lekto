package app.lekto.anki

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import app.lekto.integrations.anki.AnkiBatchResult
import app.lekto.integrations.anki.AnkiFailure
import app.lekto.integrations.anki.AnkiSendResult
import app.lekto.integrations.anki.AnkiWordFailure
import app.lekto.text.AppTexts
import app.lekto.text.LocalAppTexts
import app.lekto.text.TextKey
import app.lekto.theme.LektoSpacing
import app.lekto.ui.HAIRLINE_THICKNESS
import app.lekto.ui.LookupHeader
import app.lekto.ui.PanelCloseButton
import app.lekto.ui.Sheet

/** The test tag on the result sheet, so a test can tell it from the list behind it. */
internal const val ANKI_RESULT_TAG: String = "anki-result"

/** The test tag on the result sheet's close action. */
internal const val ANKI_RESULT_CLOSE_TAG: String = "anki-result-close"

/** The test tag on each of the three counts, so a test reads them apart. */
internal const val ANKI_RESULT_ADDED_TAG: String = "anki-result-added"
internal const val ANKI_RESULT_SKIPPED_TAG: String = "anki-result-skipped"
internal const val ANKI_RESULT_FAILED_TAG: String = "anki-result-failed"

/** The test tag on the one line that says why a batch stopped early (ticket #353). */
internal const val ANKI_RESULT_ABORTED_TAG: String = "anki-result-aborted"

/** The test tag on the line that counts the words the context setting sent as recognition. */
internal const val ANKI_RESULT_FALLBACK_TAG: String = "anki-result-fallback"

/** The test tag on the one line that says how many cards could not be suspended (ticket #434). */
internal const val ANKI_RESULT_LEFT_ACTIVE_TAG: String = "anki-result-left-active"

/** The test tag on one named failure, in the batch's own order. */
internal fun ankiResultFailureTag(index: Int): String = "anki-result-failure-$index"

/** How much of the screen the result may take: the list's own level sheet takes the same ceiling. */
internal const val ANKI_RESULT_MAX_HEIGHT_FRACTION: Float = 0.8f

/**
 * The bulk send's result (issue #344; ticket #351; plate C4): three counts — added,
 * already there, failed — and every failure named `word — reason`. It is a sheet
 * on the shared [Sheet], not a toast and not a dialog: the counts are the receipt,
 * and the close action is the only way out.
 *
 * [result] is the caller's intent; the sheet keeps the last result while it leaves,
 * so the body never empties mid-flight and the exit has something to carry away.
 * A failure's reason is the same localised [AnkiFeedback] line the per-word panel
 * uses, so a provider's own words never reach the reader.
 *
 * When the batch stopped at a whole-batch condition — a denied permission, an
 * unreachable bridge — the sheet says that once, as one line, instead of naming
 * every word that was never attempted (ticket #353). A batch whose note landed
 * but whose unwanted card stayed active says that once too, in the muted ink,
 * because the word is in Anki and the addition is real (ticket #434).
 */
@Composable
internal fun AnkiResultSheet(result: AnkiBatchResult?, onDismiss: () -> Unit) {
    var shown by remember { mutableStateOf(result) }
    result?.let { shown = it }
    Sheet(
        open = result != null,
        onDismiss = onDismiss,
        modifier = Modifier.fillMaxSize(),
        sheetModifier = Modifier.testTag(ANKI_RESULT_TAG),
        maxHeightFraction = ANKI_RESULT_MAX_HEIGHT_FRACTION,
    ) {
        shown?.let { batch -> Body(batch, onDismiss) }
    }
}

/** The body: title and close, the counts, the two fact lines, the abort line, then each failure. */
@Composable
private fun ColumnScope.Body(result: AnkiBatchResult, onDismiss: () -> Unit) {
    val texts = LocalAppTexts.current
    LookupHeader {
        Text(
            text = texts[TextKey.ANKI_RESULT_TITLE],
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.weight(1f).padding(bottom = LektoSpacing.BetweenRelatedLines),
        )
        PanelCloseButton(onDismiss = onDismiss, tag = ANKI_RESULT_CLOSE_TAG)
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .weight(1f, fill = false)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = LektoSpacing.InsidePanel)
            .padding(bottom = LektoSpacing.BetweenRows),
    ) {
        Counts(result, texts)
        if (result.fallbacks.isNotEmpty()) FallbackLine(result.fallbacks.size, texts)
        if (result.leftActive.isNotEmpty()) LeftActiveLine(result.leftActive.size, texts)
        result.aborted?.let { reason -> AbortedLine(reason, texts) }
        result.failures.forEachIndexed { index, failure -> FailureLine(failure, index, texts) }
    }
}

/** The three counts, parted by hairlines: what the batch did, in the order the plate names them. */
@Composable
private fun Counts(result: AnkiBatchResult, texts: AppTexts) {
    Count(result.added, TextKey.ANKI_RESULT_ADDED_ONE, TextKey.ANKI_RESULT_ADDED, texts, ANKI_RESULT_ADDED_TAG)
    ResultHairline()
    Count(result.skipped, TextKey.ANKI_RESULT_SKIPPED_ONE, TextKey.ANKI_RESULT_SKIPPED, texts, ANKI_RESULT_SKIPPED_TAG)
    ResultHairline()
    Count(
        count = result.failed,
        one = TextKey.ANKI_RESULT_FAILED_ONE,
        many = TextKey.ANKI_RESULT_FAILED,
        texts = texts,
        tag = ANKI_RESULT_FAILED_TAG,
        failed = result.failed > 0,
    )
}

/** One count line, in the ink the identity gives it: red only when there is a failure to count. */
@Composable
@Suppress("LongParameterList") // A count, its two wordings, its table, its tag and its ink are independent.
private fun Count(
    count: Int,
    one: TextKey,
    many: TextKey,
    texts: AppTexts,
    tag: String,
    failed: Boolean = false,
) {
    Text(
        text = texts.count(count, one, many),
        style = MaterialTheme.typography.bodyLarge,
        color = if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.fillMaxWidth().padding(vertical = LektoSpacing.BetweenRelatedLines).testTag(tag),
    )
}

/** `1 word had no context and used a recognition card.`: the fallback is stated, not hidden. */
@Composable
private fun FallbackLine(count: Int, texts: AppTexts) {
    Text(
        text = texts.count(count, TextKey.ANKI_RESULT_FALLBACK_ONE, TextKey.ANKI_RESULT_FALLBACK),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = LektoSpacing.InsideLabelPair)
            .testTag(ANKI_RESULT_FALLBACK_TAG),
    )
}

/**
 * `1 card couldn't be suspended and is still active.`: the note landed, so the
 * batch states the fact once, in the muted ink, rather than failing the word or
 * repeating the line for each card (ticket #434).
 */
@Composable
private fun LeftActiveLine(count: Int, texts: AppTexts) {
    Text(
        text = texts.count(count, TextKey.ANKI_RESULT_LEFT_ACTIVE_ONE, TextKey.ANKI_RESULT_LEFT_ACTIVE),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = LektoSpacing.InsideLabelPair)
            .testTag(ANKI_RESULT_LEFT_ACTIVE_TAG),
    )
}

/** `mécontentement — AnkiDroid didn't answer`: the word the batch kept, then the reason the app wrote. */
@Composable
private fun FailureLine(failure: AnkiWordFailure, index: Int, texts: AppTexts) {
    val reason = AnkiFeedback.of(AnkiSendResult.Failed(failure.reason))
    Text(
        text = "${failure.word} — ${texts[reason.messageKey(LocalAnkiUnavailable.current)]}",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.error,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = LektoSpacing.InsideLabelPair)
            .testTag(ankiResultFailureTag(index)),
    )
}

/**
 * Why the batch stopped: one line, with no word in front of it, because the
 * refusal belonged to the whole batch and the words after it were never tried
 * (ticket #353).
 */
@Composable
private fun AbortedLine(reason: AnkiFailure, texts: AppTexts) {
    val feedback = AnkiFeedback.of(AnkiSendResult.Failed(reason))
    Text(
        text = texts[feedback.messageKey(LocalAnkiUnavailable.current)],
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.error,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = LektoSpacing.InsideLabelPair)
            .testTag(ANKI_RESULT_ABORTED_TAG),
    )
}

/** A hairline between two counts, inset to the body's own content. */
@Composable
private fun ResultHairline() {
    HorizontalDivider(thickness = HAIRLINE_THICKNESS, color = MaterialTheme.colorScheme.outlineVariant)
}
