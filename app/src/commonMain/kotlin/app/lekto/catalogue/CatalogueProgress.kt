package app.lekto.catalogue

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.lekto.core.catalogue.CatalogueEntry
import app.lekto.text.AppMessage
import app.lekto.text.LocalAppTexts
import app.lekto.text.TextKey
import kotlin.math.floor

/** The rule under a downloading row (docs/design.md §7.1, §7.9): 3 dp, as a card's progress rule is. */
private val ROW_PROGRESS_HEIGHT = 3.dp

/** The action bar's 3 dp track sits in a 24 dp zone so a thin indicator is not its own tiny target (§7.9). */
private val ACTION_PROGRESS_HEIGHT = 24.dp
private val ACTION_TRACK_HEIGHT = 3.dp

/** The test tag on a downloading row's rule, so a test can read its value. */
internal fun catalogueRowProgressTag(entry: CatalogueEntry): String =
    "catalogue-row-progress-${catalogueRowTagSuffix(entry)}"

/** The test tag on the action bar's determinate track. */
internal const val CATALOGUE_ACTION_PROGRESS_TAG: String = "catalogue-action-progress"

/** The whole percentage the row's number and its rule both show: floored, never rounded up to 100 %. */
internal fun cataloguePercent(fraction: Float): Int = floor(fraction.coerceIn(0f, 1f) * WHOLE_PERCENT).toInt()

/** Percentages are whole numbers: the fraction is floored against this scale. */
private const val WHOLE_PERCENT = 100f

/**
 * A downloading row's rule (issue #363; docs/design.md §7.9): 3 dp across the
 * content, track in `outlineVariant` and fill in `primary`, replaced by the
 * row's hairline only when the transfer ends. It carries the determinate range,
 * so a screen reader hears the value the row's number shows.
 */
@Composable
internal fun CatalogueRowProgress(entry: CatalogueEntry, fraction: Float, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(ROW_PROGRESS_HEIGHT)
            .testTag(catalogueRowProgressTag(entry))
            .semantics { progressBarRangeInfo = ProgressBarRangeInfo(fraction.coerceIn(0f, 1f), 0f..1f, steps = 0) }
            .background(MaterialTheme.colorScheme.outlineVariant),
    ) {
        Box(
            Modifier
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .fillMaxHeight()
                .background(MaterialTheme.colorScheme.primary),
        )
    }
}

/**
 * The action bar's determinate track (issue #363; docs/design.md §7.9): the same
 * 3 dp stroke inside a 24 dp zone, with the book's own accessible name. The row
 * and the page derive the percentage from the same controller fraction.
 */
@Composable
internal fun CatalogueActionProgress(title: String, fraction: Float, modifier: Modifier = Modifier) {
    val texts = LocalAppTexts.current
    val share = fraction.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(ACTION_PROGRESS_HEIGHT)
            .testTag(CATALOGUE_ACTION_PROGRESS_TAG)
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(share, 0f..1f, steps = 0)
                contentDescription = texts.message(AppMessage.of(TextKey.CATALOGUE_DOWNLOAD_PROGRESS, title))
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.fillMaxWidth().height(ACTION_TRACK_HEIGHT).background(MaterialTheme.colorScheme.outlineVariant)) {
            Box(
                Modifier
                    .fillMaxWidth(share)
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.primary),
            )
        }
    }
}
