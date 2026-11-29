package app.lekto.ui

import androidx.activity.ComponentActivity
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
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import app.lekto.navigation.BackStack
import app.lekto.navigation.Destination
import app.lekto.theme.LektoTheme
import app.lekto.theme.LocalReduceMotion
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The same-named twin of `app/desktopTest`'s `ScrollEdgeSemanticsTest` (the parity
 * rule, issue #73): the 1 dp rule's two-pixel threshold, its departure at the top,
 * its re-read on a navigation, its silence and its reduced-motion path, on the
 * runtime Android enforces.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h640dp")
class ScrollEdgeSemanticsTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun onePixelOffTheTopShowsNoRule() {
        compose.setContent { ListScreen(offset = 1) }

        compose.onNodeWithTag(SCROLL_EDGE_TAG).assertDoesNotExist()
    }

    @Test
    fun pastTwoPixelsTheRuleAppears() {
        compose.setContent { ListScreen(offset = 3) }

        compose.onNodeWithTag(SCROLL_EDGE_TAG).assertIsDisplayed()
    }

    @Test
    fun theRuleLeavesAgainAtTheTop() {
        var offset by mutableStateOf(SCROLLED_PX)
        compose.setContent { ListScreen(offset = offset) }
        compose.onNodeWithTag(SCROLL_EDGE_TAG).assertIsDisplayed()

        offset = 0
        compose.waitForIdle()

        compose.onNodeWithTag(SCROLL_EDGE_TAG).assertDoesNotExist()
    }

    @Test
    fun aScrolledGridShowsTheRuleToo() {
        compose.setContent { GridScreen(offset = SCROLLED_PX) }

        compose.onNodeWithTag(SCROLL_EDGE_TAG).assertIsDisplayed()
    }

    @Test
    fun aScrolledColumnShowsTheRuleToo() {
        compose.setContent { ColumnScreen(offset = SCROLLED_PX) }

        compose.onNodeWithTag(SCROLL_EDGE_TAG).assertIsDisplayed()
    }

    @Test
    fun reducedMotionStillShowsTheRule() {
        compose.setContent {
            CompositionLocalProvider(LocalReduceMotion provides true) {
                ListScreen(offset = SCROLLED_PX)
            }
        }

        compose.onNodeWithTag(SCROLL_EDGE_TAG).assertIsDisplayed()
    }

    @Test
    fun theRuleIsDecorative() {
        compose.setContent { ListScreen(offset = SCROLLED_PX) }

        val properties = compose.onNodeWithTag(SCROLL_EDGE_TAG).fetchSemanticsNode().config
        assertFalse(properties.contains(SemanticsProperties.ContentDescription))
        assertFalse(properties.contains(SemanticsProperties.Role))
        assertFalse(properties.contains(SemanticsProperties.LiveRegion))
    }

    @Test
    fun aNavigationReReadsTheEdge() {
        val host = EdgeHost()
        compose.setContent {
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
        compose.onNodeWithTag(SCROLL_EDGE_TAG).assertIsDisplayed()

        host.stack = host.stack.push(Destination.Vocabulary())
        compose.waitForIdle()
        compose.onNodeWithTag(SCROLL_EDGE_TAG).assertDoesNotExist()

        host.stack = host.stack.back()
        compose.waitForIdle()
        compose.onNodeWithTag(SCROLL_EDGE_TAG).assertIsDisplayed()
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
