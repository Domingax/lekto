package app.lekto.catalogue

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import app.lekto.core.catalogue.CatalogueEntry
import app.lekto.text.AppMessage
import app.lekto.text.LocalAppTexts
import app.lekto.text.TextKey
import app.lekto.theme.LektoRadii
import app.lekto.theme.LektoSpacing
import app.lekto.ui.FilledAction
import app.lekto.ui.HAIRLINE_THICKNESS
import app.lekto.ui.TextAction
import app.lekto.ui.icons.Check
import app.lekto.ui.icons.LektoIcons

/** The test tag on the page's filled `Download`. */
internal const val CATALOGUE_DOWNLOAD_TAG: String = "catalogue-download"

/** The test tag on a running transfer's `Cancel`. */
internal const val CATALOGUE_CANCEL_TAG: String = "catalogue-cancel"

/** The test tag on a failed transfer's `Retry`. */
internal const val CATALOGUE_RETRY_TAG: String = "catalogue-retry"

/** The test tag on a failed transfer's `Dismiss`. */
internal const val CATALOGUE_DISMISS_TAG: String = "catalogue-dismiss"

/** The test tag on the failure block itself, so a test can prove it is there. */
internal const val CATALOGUE_FAILURE_TAG: String = "catalogue-failure"

/** The test tag on the done state's `Back to the catalogue`. */
internal const val CATALOGUE_BACK_TO_CATALOGUE_TAG: String = "catalogue-back-to-catalogue"

/** The test tag on the done state's check and words. */
internal const val CATALOGUE_PAGE_OWNED_TAG: String = "catalogue-page-owned"

/** The done check is the Library's finished mark, not a control. */
private val OWNED_CHECK_SIZE = 18.dp

/** The filled action's floor on the page: it reads as the page's one action, not a chip. */
private val DOWNLOAD_MIN_WIDTH = 176.dp

/** The action bar's one max width, shared by the tracking and the failure block (docs/design.md §7.9). */
private val ACTION_WIDTH = 340.dp

/** The failure block's padding: its sentence keeps air from the red border. */
private val FAILURE_PADDING_HORIZONTAL = 14.dp
private val FAILURE_PADDING_VERTICAL = 16.dp

/**
 * The book page's fixed action bar (issue #363; docs/design.md §7.9): exactly one
 * of the four states at a time, all on one centred axis.
 *
 * Idle is a filled `Download` with no sentence beneath it. A running transfer
 * shows `Downloading` and the tabular whole percentage over a 3 dp determinate
 * rule and `Cancel`; once the body is whole the entry is completing and `Cancel`
 * is gone. A book in the **Library** shows the bare check, `In your library` and
 * `Back to the catalogue`. A failure is a red-bordered block with one honest
 * sentence, `Retry` filled and `Dismiss` underlined.
 *
 * `Cancel` and `Download` can never coexist: the bar is one `when` over the one
 * controller state the row behind reads too, and a state where `Cancel` is shown
 * is a state where cancelling still prevents the write.
 */
@Composable
internal fun CatalogueActionBar(
    entry: CatalogueEntry,
    state: CatalogueEntryState,
    wide: Boolean,
    actions: CatalogueBookActions,
) {
    val texts = LocalAppTexts.current
    Column(Modifier.fillMaxWidth()) {
        HorizontalDivider(thickness = HAIRLINE_THICKNESS, color = MaterialTheme.colorScheme.outlineVariant)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = LektoSpacing.ScreenEdge,
                    end = LektoSpacing.ScreenEdge,
                    top = if (wide) 16.dp else 12.dp,
                    bottom = if (wide) 22.dp else 24.dp,
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(LektoSpacing.BetweenRelatedLines),
        ) {
            when (state) {
                CatalogueEntryState.NotDownloaded -> FilledAction(
                    onClick = actions.onDownload,
                    modifier = Modifier.widthIn(min = DOWNLOAD_MIN_WIDTH).testTag(CATALOGUE_DOWNLOAD_TAG),
                ) {
                    Text(texts[TextKey.DOWNLOAD])
                }

                is CatalogueEntryState.Downloading -> DownloadingState(entry, state, actions)

                CatalogueEntryState.InLibrary -> OwnedState(actions)

                CatalogueEntryState.Failed -> FailedState(actions)
            }
        }
    }
}

/**
 * The running state: the label and its percentage on one row, the rule, and
 * `Cancel` — until the body is whole. Then the entry is completing, the import
 * follows, and the bar drops `Cancel` rather than offer an action that cannot
 * stop the write.
 */
@Composable
private fun DownloadingState(
    entry: CatalogueEntry,
    state: CatalogueEntryState.Downloading,
    actions: CatalogueBookActions,
) {
    val texts = LocalAppTexts.current
    val fraction = state.fraction
    Column(
        modifier = Modifier.widthIn(max = ACTION_WIDTH).fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(LektoSpacing.BetweenRelatedLines),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(texts[TextKey.CATALOGUE_STATE_DOWNLOADING], style = MaterialTheme.typography.labelLarge)
            Text(
                text = texts.message(AppMessage.of(TextKey.CATALOGUE_PERCENT, cataloguePercent(fraction))),
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
            )
        }
        CatalogueActionProgress(entry.title, fraction)
        if (!state.completing) {
            UnderlinedAction(
                text = texts[TextKey.CANCEL],
                onClick = actions.onCancel,
                modifier = Modifier.align(Alignment.CenterHorizontally).testTag(CATALOGUE_CANCEL_TAG),
            )
        }
    }
}

/** The done state: the bare check and `In your library`, then the way back to the list. */
@Composable
private fun OwnedState(actions: CatalogueBookActions) {
    val texts = LocalAppTexts.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(LektoSpacing.BetweenRelatedLines),
    ) {
        Row(
            modifier = Modifier.testTag(CATALOGUE_PAGE_OWNED_TAG),
            horizontalArrangement = Arrangement.spacedBy(LektoSpacing.BetweenRelatedLines),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = LektoIcons.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(OWNED_CHECK_SIZE),
            )
            Text(texts[TextKey.CATALOGUE_STATE_IN_LIBRARY], style = MaterialTheme.typography.labelLarge)
        }
        UnderlinedAction(
            text = texts[TextKey.CATALOGUE_BACK_TO_CATALOGUE],
            onClick = actions.onBackToCatalogue,
            modifier = Modifier.testTag(CATALOGUE_BACK_TO_CATALOGUE_TAG),
        )
    }
}

/** The failed state: one sentence in a red-bordered block, `Retry` filled and `Dismiss` underlined. */
@Composable
private fun FailedState(actions: CatalogueBookActions) {
    val texts = LocalAppTexts.current
    Column(
        modifier = Modifier
            .widthIn(max = ACTION_WIDTH)
            .fillMaxWidth()
            .testTag(CATALOGUE_FAILURE_TAG)
            .border(1.dp, MaterialTheme.colorScheme.error, LektoRadii.Control)
            .padding(horizontal = FAILURE_PADDING_HORIZONTAL, vertical = FAILURE_PADDING_VERTICAL),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(LektoSpacing.BetweenRelatedLines),
    ) {
        Text(
            text = texts[TextKey.CATALOGUE_DOWNLOAD_FAILED],
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(LektoSpacing.BetweenRelatedLines),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilledAction(onClick = actions.onRetry, modifier = Modifier.testTag(CATALOGUE_RETRY_TAG)) {
                Text(texts[TextKey.RETRY])
            }
            UnderlinedAction(
                text = texts[TextKey.DISMISS],
                onClick = actions.onDismissFailure,
                modifier = Modifier.testTag(CATALOGUE_DISMISS_TAG),
            )
        }
    }
}

/** A quiet action in the identity's underlined look, still a 48 dp target. */
@Composable
private fun UnderlinedAction(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    TextAction(onClick = onClick, modifier = modifier) {
        Text(text, textDecoration = TextDecoration.Underline)
    }
}
