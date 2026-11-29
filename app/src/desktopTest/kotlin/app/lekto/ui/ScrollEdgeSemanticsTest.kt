package app.lekto.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import app.lekto.navigation.BackStack
import app.lekto.navigation.Destination
import app.lekto.theme.LektoTheme
import app.lekto.theme.LocalReduceMotion
import kotlin.test.Test
import kotlin.test.assertFalse

/**
 * The scroll edge (issue #339; `docs/design.md` §8, §9): a 1 dp rule that appears
 * once the visible scroller is past two pixels, leaves at the top, re-reads on a
 * navigation and never carries itself to a screen that has not scrolled. It is
 * decorative — a screen reader meets nothing — and reduced motion only removes
 * its fade.
 */
@OptIn(ExperimentalTestApi::class)
class ScrollEdgeSemanticsTest {

    @Test
    fun onePixelOffTheTopShowsNoRule() = runComposeUiTest {
        setContent { ListScreen(offset = 1) }

        onNodeWithTag(SCROLL_EDGE_TAG).assertDoesNotExist()
    }

    @Test
    fun pastTwoPixelsTheRuleAppears() = runComposeUiTest {
        setContent { ListScreen(offset = 3) }

        onNodeWithTag(SCROLL_EDGE_TAG).assertIsDisplayed()
    }

    @Test
    fun theRuleLeavesAgainAtTheTop() = runComposeUiTest {
        var offset by mutableStateOf(SCROLLED_PX)
        setContent { ListScreen(offset = offset) }
        onNodeWithTag(SCROLL_EDGE_TAG).assertIsDisplayed()

        offset = 0
        waitForIdle()

        onNodeWithTag(SCROLL_EDGE_TAG).assertDoesNotExist()
    }

    @Test
    fun aScrolledGridShowsTheRuleToo() = runComposeUiTest {
        // The Library is a LazyVerticalGrid since issue #337, so its offset is the
        // grid's own.
        setContent { GridScreen(offset = SCROLLED_PX) }

        onNodeWithTag(SCROLL_EDGE_TAG).assertIsDisplayed()
    }

    @Test
    fun aScrolledColumnShowsTheRuleToo() = runComposeUiTest {
        // Settings scrolls a plain Column, so its offset is the ScrollState's value.
        setContent { ColumnScreen(offset = SCROLLED_PX) }

        onNodeWithTag(SCROLL_EDGE_TAG).assertIsDisplayed()
    }

    @Test
    fun reducedMotionStillShowsTheRule() = runComposeUiTest {
        // The setting drops the fade, not the rule (docs/design.md §8).
        setContent {
            CompositionLocalProvider(LocalReduceMotion provides true) {
                ListScreen(offset = SCROLLED_PX)
            }
        }

        onNodeWithTag(SCROLL_EDGE_TAG).assertIsDisplayed()
    }

    @Test
    fun theRuleIsDecorative() = runComposeUiTest {
        setContent { ListScreen(offset = SCROLLED_PX) }

        val properties = onNodeWithTag(SCROLL_EDGE_TAG).fetchSemanticsNode().config
        assertFalse(properties.contains(SemanticsProperties.ContentDescription), "the rule is not spoken")
        assertFalse(properties.contains(SemanticsProperties.Role), "the rule is not a control")
        assertFalse(properties.contains(SemanticsProperties.LiveRegion), "the rule does not announce")
    }

    @Test
    fun aNavigationReReadsTheEdge() = runComposeUiTest {
        // The acceptance (issue #339): a rule never survives a navigation it did
        // not earn. The Library arrives already scrolled and shows it; the
        // Vocabulary list arrives at the top and shows nothing; walking back to
        // the Library re-reads *its* scroller rather than carrying the list's.
        val host = EdgeHost()
        setContent {
            Box(Modifier.size(SCROLL_WIDTH, SCROLL_HEIGHT)) {
                ScreenHost(stack = host.stack) { destination ->
                    if (destination is Destination.Vocabulary) {
                        ListScreen(offset = 0)
                    } else {
                        ListScreen(offset = SCROLLED_PX)
                    }
                }
            }
        }
        onNodeWithTag(SCROLL_EDGE_TAG).assertIsDisplayed()

        host.stack = host.stack.push(Destination.Vocabulary())
        waitForIdle()
        onNodeWithTag(SCROLL_EDGE_TAG).assertDoesNotExist()

        host.stack = host.stack.back()
        waitForIdle()
        onNodeWithTag(SCROLL_EDGE_TAG).assertIsDisplayed()
    }
}

/** The stack the host is showing, so a test can drive a move. */
private class EdgeHost {
    var stack by mutableStateOf(BackStack.Root)
}

/** A list scrolled to [offset] pixels from the top, with the rule over it. */
@Composable
private fun ListScreen(offset: Int) {
    LektoTheme {
        Box(Modifier.size(SCROLL_WIDTH, SCROLL_HEIGHT)) {
            val state =
                remember(offset) { LazyListState(firstVisibleItemIndex = 0, firstVisibleItemScrollOffset = offset) }
            LazyColumn(state = state, modifier = Modifier.fillMaxSize()) {
                items(ROW_COUNT) { index -> RowBar(index) }
            }
            ScrollEdge(state, Modifier.align(Alignment.TopCenter))
        }
    }
}

/** A grid scrolled to [offset] pixels from the top, with the rule over it. */
@Composable
private fun GridScreen(offset: Int) {
    LektoTheme {
        Box(Modifier.size(SCROLL_WIDTH, SCROLL_HEIGHT)) {
            val state =
                remember(offset) { LazyGridState(firstVisibleItemIndex = 0, firstVisibleItemScrollOffset = offset) }
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                state = state,
                modifier = Modifier.fillMaxSize(),
            ) {
                items(ROW_COUNT) { index -> RowBar(index) }
            }
            ScrollEdge(state, Modifier.align(Alignment.TopCenter))
        }
    }
}

/** A scrolling column scrolled to [offset] pixels from the top, with the rule over it. */
@Composable
private fun ColumnScreen(offset: Int) {
    LektoTheme {
        Box(Modifier.size(SCROLL_WIDTH, SCROLL_HEIGHT)) {
            val state = remember(offset) { ScrollState(offset) }
            Column(Modifier.fillMaxSize().verticalScroll(state)) {
                repeat(ROW_COUNT) { index -> RowBar(index) }
            }
            ScrollEdge(state, Modifier.align(Alignment.TopCenter))
        }
    }
}

/** One row of the harness: a bar, so the test draws no text and needs no fonts. */
@Composable
private fun RowBar(index: Int) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(ROW_HEIGHT)
            .background(if (index % 2 == 0) Color.Gray else Color.LightGray),
    )
}

/** The harness window: narrower than a phone, tall enough for a handful of rows. */
private val SCROLL_WIDTH = 220.dp
private val SCROLL_HEIGHT = 180.dp
private val ROW_HEIGHT = 36.dp

/** How far past the threshold the harness scrolls, in pixels. */
private const val SCROLLED_PX = 24

/** Enough rows to scroll. */
private const val ROW_COUNT = 24
