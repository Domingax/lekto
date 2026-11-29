@file:Suppress("MagicNumber") // The preview lays out a header and rows in fixed heights and tokens.

package app.lekto.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import androidx.compose.ui.unit.dp
import app.lekto.theme.Dark
import app.lekto.theme.LektoRadii
import app.lekto.theme.LektoSpacing
import app.lekto.theme.LektoTheme
import app.lekto.theme.Light
import app.lekto.theme.Sepia
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test

/**
 * The scroll edge's pixels, one sheet per **App theme** (issue #339;
 * `docs/design.md` §8): the header with no permanent divider, the 1 dp rule under
 * it once the list has moved, and the rows sliding beneath it.
 *
 * It is deliberately text-free, like every golden: glyphs are rendered with the
 * host's fonts and would not verify on another machine. The rule's colour is the
 * theme's own separator and its thickness the shared hairline, so a change to
 * either is caught here; the semantics suite covers the two-pixel threshold and
 * the re-read on a navigation.
 *
 * Record with
 * `scripts/gradlew-locked :app:recordRoborazziDesktop --tests "app.lekto.ui.ScrollEdgeGoldenTest"`;
 * verify with `scripts/gradlew-locked :app:desktopTest -Proborazzi.test.verify=true
 * --tests "app.lekto.ui.ScrollEdgeGoldenTest"`.
 */
@OptIn(ExperimentalTestApi::class)
class ScrollEdgeGoldenTest {

    @Test
    fun lightRule() = ruleGolden("light", Light)

    @Test
    fun darkRule() = ruleGolden("dark", Dark)

    @Test
    fun sepiaRule() = ruleGolden("sepia", Sepia)

    private fun ruleGolden(name: String, theme: ColorScheme) =
        runSkikoComposeUiTest(size = Size(PREVIEW_WIDTH.value, PREVIEW_HEIGHT.value)) {
            setContent { LektoTheme(theme = theme) { RulePreview() } }
            // The rule's fade has to be over before the frame is drawn: the golden
            // pins the settled rule, not a frame of its animation.
            mainClock.advanceTimeBy(FADE_SETTLED_MILLIS)
            onRoot().captureRoboImage("scroll-edge-$name.png")
        }
}

/**
 * The anatomy of a scrolled screen, in the production colours and tokens: the
 * screen's header as an ink bar, then a list already past the threshold with the
 * rule over its top edge. Every line is a bar, because glyphs do not verify.
 */
@Composable
private fun RulePreview() {
    val theme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().background(theme.background)) {
        Box(Modifier.fillMaxWidth().height(HEADER_HEIGHT).padding(LektoSpacing.ScreenEdge)) {
            Box(
                Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxWidth(TITLE_SHARE)
                    .height(TITLE_BAR_HEIGHT)
                    .background(theme.onBackground),
            )
        }
        Box(Modifier.fillMaxWidth().weight(1f)) {
            val state = LazyListState(
                firstVisibleItemIndex = 0,
                firstVisibleItemScrollOffset = SCROLLED_PX,
            )
            LazyColumn(
                state = state,
                modifier = Modifier.fillMaxSize().padding(LektoSpacing.ScreenEdge),
                verticalArrangement = Arrangement.spacedBy(LektoSpacing.BetweenRows),
            ) {
                items(ROW_COUNT) { index ->
                    RowBar(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(ROW_HEIGHT)
                            .background(theme.surface, LektoRadii.Surface),
                        index = index,
                    )
                }
            }
            ScrollEdge(state, Modifier.align(Alignment.TopCenter))
        }
    }
}

/** One row: the surface tone, with a line of ink and a shorter muted line, as bars. */
@Composable
private fun RowBar(modifier: Modifier, index: Int) {
    val theme = MaterialTheme.colorScheme
    Column(
        modifier.padding(LektoSpacing.InsidePanel),
        verticalArrangement = Arrangement.spacedBy(LektoSpacing.BetweenRelatedLines),
    ) {
        Box(
            Modifier
                .fillMaxWidth(if (index % 2 == 0) TITLE_SHARE else HALF_SHARE)
                .height(TITLE_BAR_HEIGHT)
                .background(theme.onSurface),
        )
        Box(
            Modifier.fillMaxWidth(THIRD_SHARE).height(MUTED_BAR_HEIGHT).background(theme.onSurfaceVariant),
        )
    }
}

/** The preview's window: a phone-width screen, taller than its content. */
private val PREVIEW_WIDTH = 360.dp
private val PREVIEW_HEIGHT = 320.dp

/** The header band and its title bar. */
private val HEADER_HEIGHT = 72.dp
private val TITLE_BAR_HEIGHT = 16.dp

/** A row's card and its two lines. */
private val ROW_HEIGHT = 72.dp
private val MUTED_BAR_HEIGHT = 8.dp

/** How much of the width each bar takes. */
private const val TITLE_SHARE = 0.5f
private const val HALF_SHARE = 0.35f
private const val THIRD_SHARE = 0.25f

/** How far the preview's list has moved, in pixels: past the two-pixel threshold. */
private const val SCROLLED_PX = 24

/** Enough rows to fill the list under the header. */
private const val ROW_COUNT = 8

/** Longer than the rule's fade, so the captured frame is the settled rule. */
private const val FADE_SETTLED_MILLIS = 1_000L
