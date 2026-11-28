@file:Suppress("MagicNumber") // The preview lays out fixed bands and bars, as a planche does.

package app.lekto.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.lekto.theme.Dark
import app.lekto.theme.LektoMotion
import app.lekto.theme.LektoRadii
import app.lekto.theme.LektoSpacing
import app.lekto.theme.LektoTheme
import app.lekto.theme.Light
import app.lekto.theme.LocalReduceMotion
import app.lekto.theme.Sepia
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test

/**
 * The sheet host's motion in the screenshot lane (issue #335; ADR-0053;
 * docs/design.md §8): **open** at rest, **mid-exit** 120 ms into the 240 ms
 * leave, and **reduced motion** at the panel's final position — one plate per
 * **App theme**.
 *
 * It is deliberately text-free, like the other goldens: glyphs are rendered with
 * the host's fonts and would not verify on another machine. The page behind, the
 * sheet's handle, its surface and hairline, the scrim's 28 % ink and the footer's
 * chip frames are the production host's own; only the words are bars.
 *
 * Record with `./gradlew :app:recordRoborazziDesktop`; verify with
 * `./gradlew :app:verifyRoborazziDesktop`.
 */
@OptIn(ExperimentalTestApi::class)
class SheetGoldenTest {

    @Test
    fun openMidExitAndReducedOnEveryPaper() {
        PAPERS.forEach { (name, theme) ->
            golden(SheetState.OPEN, name, theme)
            golden(SheetState.MID_EXIT, name, theme)
            golden(SheetState.REDUCED, name, theme)
        }
    }

    private fun golden(state: SheetState, name: String, theme: androidx.compose.material3.ColorScheme) =
        runComposeUiTest {
            mainClock.autoAdvance = false
            var open by mutableStateOf(true)
            setContent {
                LektoTheme(theme = theme) {
                    CompositionLocalProvider(LocalReduceMotion provides (state == SheetState.REDUCED)) {
                        SheetPreview(open = open, onDismiss = { open = false })
                    }
                }
            }
            settleOpen()
            if (state == SheetState.MID_EXIT) {
                open = false
                waitForIdle()
                repeat(2) { mainClock.advanceTimeByFrame() }
                repeat(MID_EXIT_FRAMES) { mainClock.advanceTimeByFrame() }
            }
            onRoot().captureRoboImage("sheet-${state.fileName}-$name.png")
        }

    private fun androidx.compose.ui.test.ComposeUiTest.settleOpen() {
        repeat(2) { mainClock.advanceTimeByFrame() }
        mainClock.advanceTimeBy(LektoMotion.SheetIn.durationMillis.toLong())
        repeat(2) { mainClock.advanceTimeByFrame() }
    }
}

/** The three plates the ticket asks for. */
private enum class SheetState(val fileName: String) {
    OPEN("open"),
    MID_EXIT("mid-exit"),
    REDUCED("reduced"),
}

private val PAPERS = listOf("light" to Light, "dark" to Dark, "sepia" to Sepia)

/** The preview's window, the size the planche draws a phone at. */
private val SHEET_WIDTH = 360.dp
private val SHEET_HEIGHT = 640.dp

/** Four 60 Hz frames after the exit starts, so the plate lands clearly mid-leave. */
private const val MID_EXIT_FRAMES = 4

/** A bar where a line of text would be: its height and the share of the width it takes. */
private data class SheetBar(val height: Dp, val share: Float)

private val PAGE_LINE_SHARES = listOf(
    0.94f, 0.9f, 0.52f, 0.96f, 0.88f, 0.94f, 0.62f, 0.9f, 0.93f, 0.48f,
    0.95f, 0.9f, 0.94f, 0.88f, 0.6f, 0.96f, 0.9f, 0.93f, 0.86f, 0.72f,
)

private val TITLE_BAR = SheetBar(height = 22.dp, share = 0.44f)
private val BODY_BAR = SheetBar(height = 10.dp, share = 0.82f)
private val SHORT_BODY_BAR = SheetBar(height = 10.dp, share = 0.6f)
private val LABEL_BAR = SheetBar(height = 8.dp, share = 0.14f)
private val CHIP_LABEL_BAR = SheetBar(height = 9.dp, share = 0.45f)

/** The page behind the sheet, then the production host over it. */
@Composable
private fun SheetPreview(open: Boolean, onDismiss: () -> Unit) {
    Box(Modifier.size(SHEET_WIDTH, SHEET_HEIGHT).background(MaterialTheme.colorScheme.background)) {
        PageBehind()
        Sheet(open = open, onDismiss = onDismiss, modifier = Modifier.size(SHEET_WIDTH, SHEET_HEIGHT)) {
            SheetBody()
        }
    }
}

/** The page's lines, as the reader draws them behind a raised sheet. */
@Composable
private fun PageBehind() {
    val theme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clipToBounds()
            .padding(horizontal = LektoSpacing.ScreenEdge, vertical = LektoSpacing.InsidePanel),
        verticalArrangement = Arrangement.spacedBy(LektoSpacing.BetweenRelatedLines),
    ) {
        PAGE_LINE_SHARES.forEach { share ->
            Bar(theme.onBackground, SheetBar(height = 10.dp, share = share))
        }
    }
}

/** The sheet's own content: a header, an answer and the pinned footer's chips. */
@Composable
private fun androidx.compose.foundation.layout.ColumnScope.SheetBody() {
    val theme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .weight(1f, fill = false)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = LektoSpacing.InsidePanel),
        verticalArrangement = Arrangement.spacedBy(LektoSpacing.BetweenRelatedLines),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Bar(theme.onBackground, TITLE_BAR)
                Spacer(Modifier.height(LektoSpacing.InsideLabelPair))
                Bar(theme.onSurfaceVariant, LABEL_BAR)
            }
        }
        Bar(theme.onBackground, BODY_BAR)
        Bar(theme.onBackground, BODY_BAR)
        Bar(theme.onBackground, SHORT_BODY_BAR)
        SheetDivider()
        Bar(theme.onSurfaceVariant, LABEL_BAR)
    }
    SheetDivider()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = LektoSpacing.InsidePanel, vertical = LektoSpacing.BetweenRows),
        horizontalArrangement = Arrangement.spacedBy(LektoSpacing.BetweenRelatedLines),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Spacer(Modifier.weight(1f))
        repeat(5) {
            Box(Modifier.size(LektoSpacing.TouchTarget), contentAlignment = Alignment.Center) {
                ChipFrame(selected = it == 3) { Bar(theme.onBackground, CHIP_LABEL_BAR, Modifier.width(12.dp)) }
            }
        }
    }
}

/** A bar where a line of text would be. */
@Composable
private fun Bar(colour: Color, bar: SheetBar, modifier: Modifier = Modifier) {
    Box((modifier.then(Modifier.fillMaxWidth(bar.share))).height(bar.height).background(colour, LektoRadii.Control))
}
