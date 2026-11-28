package app.lekto.library

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.lekto.text.LocalAppTexts
import app.lekto.text.TextKey
import app.lekto.theme.LektoRadii
import app.lekto.theme.LektoSpacing
import app.lekto.ui.HAIRLINE_THICKNESS

/** The test tag on the cards a loading shelf shows instead of the empty message (issue #208). */
internal const val LIBRARY_SKELETONS_TAG: String = "library-skeletons"

/** How many skeleton cards a loading shelf shows: a shelf's worth, not its inventory (issue #208). */
internal const val SKELETON_CARD_COUNT: Int = 4

/** The skeleton's two bars: a title's share of the width and a second line's, and their heights. */
private const val SKELETON_TITLE_SHARE = 0.7f
private const val SKELETON_LINE_SHARE = 0.4f
private val TITLE_BAR_HEIGHT = 16.dp
private val LINE_BAR_HEIGHT = 12.dp

/**
 * The shelf while it is being read (docs/design.md §7.1, §8; issue #208): skeleton
 * cards in the same adaptive grid as the real shelf, in place of both the list and
 * the empty message. A screen shown for 40 ms is a flicker, so the wait has a
 * shape rather than a flash of "No books yet".
 *
 * The bars carry no text, so the grid names itself once for a screen reader
 * instead of reading four silent cards.
 */
@Composable
internal fun ColumnScope.LibrarySkeletons() {
    val texts = LocalAppTexts.current
    LazyVerticalGrid(
        columns = GridCells.Adaptive(LIBRARY_CARD_MIN_WIDTH),
        modifier = Modifier
            .fillMaxWidth()
            .weight(1f)
            .padding(top = LektoSpacing.BetweenRelatedLines)
            .testTag(LIBRARY_SKELETONS_TAG)
            .semantics { contentDescription = texts[TextKey.LIBRARY_LOADING] },
        verticalArrangement = Arrangement.spacedBy(LektoSpacing.BetweenRows),
        horizontalArrangement = Arrangement.spacedBy(LektoSpacing.BetweenRows),
        userScrollEnabled = false,
    ) {
        items(SKELETON_CARD_COUNT) { SkeletonCard() }
    }
}

/** One skeleton card: the card's surface, plate and two lines, drawn in the separator tone. */
@Composable
private fun SkeletonCard() {
    val skeleton = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(skeleton.surface, LektoRadii.Surface)
            .border(HAIRLINE_THICKNESS, skeleton.outline, LektoRadii.Surface)
            .padding(LektoSpacing.BetweenRows),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .width(BOOK_PLATE_WIDTH)
                .height(BOOK_PLATE_HEIGHT)
                .background(skeleton.outlineVariant, LektoRadii.Control),
        )
        Spacer(Modifier.width(LektoSpacing.BetweenRows))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(LektoSpacing.BetweenRelatedLines),
        ) {
            SkeletonBar(SKELETON_TITLE_SHARE, TITLE_BAR_HEIGHT)
            SkeletonBar(SKELETON_LINE_SHARE, LINE_BAR_HEIGHT)
        }
        Spacer(Modifier.width(LektoSpacing.TouchTarget))
    }
}

/** One skeleton bar: [share] of the column wide, [height] tall, in the theme's separator tone. */
@Composable
private fun SkeletonBar(share: Float, height: Dp) {
    Box(
        Modifier
            .fillMaxWidth(share)
            .height(height)
            .background(MaterialTheme.colorScheme.outlineVariant, LektoRadii.Control),
    )
}
