package app.lekto.reader

import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics

/**
 * One page turn the reader asked for: a chevron, a swipe, an arrow key or a
 * page-turn accessibility action. [sequence] rises on every turn so a repeated
 * turn still reports itself.
 *
 * A page is a still sheet: the turn carries no geometry and no interval, because
 * the next page is simply there (docs/design.md §8; ADR-0058). What it carries is
 * the fact that the reader moved, so the one live region can speak the new
 * **Reading progress**. It is set only by an explicit turn; the first paint, a
 * resume, a reflow, a panel and a chapter jump leave it `null`, so nothing is
 * announced for a page that was already there.
 */
internal data class PageTurn(val sequence: Int)

/**
 * The page's two turns as accessibility actions beside the two chevrons, so a
 * screen-reader or switch user keeps a way through the book without hunting for
 * the bottom band (docs/design.md §9).
 */
internal fun Modifier.pageTurnActions(
    previous: String,
    next: String,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
): Modifier = semantics {
    customActions = listOf(
        CustomAccessibilityAction(previous) {
            onPrevious()
            true
        },
        CustomAccessibilityAction(next) {
            onNext()
            true
        },
    )
}
