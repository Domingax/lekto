package app.lekto.ui

import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp
import app.lekto.theme.FeedbackInk
import app.lekto.theme.LektoRadii

/** The radius of a row's wash: soft enough that the band reads as a target, not a cell (§8). */
private val HOVER_CORNER = 8.dp

/** How far the wash reaches past the row's content, so the text is never flush with its edge (§8). */
internal val HOVER_INSET = 10.dp

/** How far the band stops short of the row's top and bottom, so it never touches its neighbours. */
private val HOVER_VERTICAL_INSET = 4.dp

/**
 * The wash a row carries while the pointer rests on it (`docs/design.md` §8): the
 * paper's own ink at its measured hover share ([FeedbackInk]) — 5.5 % on Light,
 * 6 % on Sepia and 7 % on Dark — drawn as a rounded band wider than the row's
 * content.
 *
 * The band is drawn behind the row rather than as its background, so the inset
 * costs no alignment: a title still lines up with the screen's other rows and
 * with the hairline under it, while the wash gives the pointer a calm target
 * instead of a full-width rectangle cut flush against the text. Its 8 dp corners
 * and 10 dp overhang are the design's, so the band reads as the target under the
 * pointer rather than a highlighted table cell.
 *
 * The ink is the theme's, the only thing the wash is made of; nothing new enters
 * the screen.
 */
@Composable
internal fun Modifier.rowHover(hovered: Boolean): Modifier {
    val theme = MaterialTheme.colorScheme
    val wash = FeedbackInk.of(theme).hover(theme.onBackground)
    return drawBehind {
        if (!hovered) return@drawBehind
        val inset = HOVER_INSET.toPx()
        val verticalInset = HOVER_VERTICAL_INSET.toPx()
        drawRoundRect(
            color = wash,
            topLeft = Offset(-inset, verticalInset),
            size = Size(size.width + inset * 2, size.height - verticalInset * 2),
            cornerRadius = CornerRadius(HOVER_CORNER.toPx()),
        )
    }
}

/**
 * The wash a **card** carries while the pointer rests on it: the card's own
 * surface and radius, not the row's inset band. A card already has a border and a
 * 12 dp shape, so an inner rectangle would read as a second, mismatched surface;
 * tinting the whole card keeps the border as its edge and lets the corner trash
 * appear on the same shape.
 */
@Composable
internal fun Modifier.cardHover(hovered: Boolean): Modifier {
    val theme = MaterialTheme.colorScheme
    val wash = FeedbackInk.of(theme).hover(theme.onBackground)
    return if (hovered) background(wash, LektoRadii.Surface) else this
}
