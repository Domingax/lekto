@file:Suppress("MagicNumber") // The preview lays out bars in design tokens, as a planche does.

package app.lekto.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.lekto.navigation.BackStack
import app.lekto.navigation.Destination
import app.lekto.navigation.ShellSection
import app.lekto.theme.Dark
import app.lekto.theme.LektoRadii
import app.lekto.theme.LektoSpacing
import app.lekto.theme.LektoTheme
import app.lekto.theme.Light
import app.lekto.theme.Sepia
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test

/**
 * A pushed screen caught in flight (issue #336; docs/design.md §8): 150 ms into the
 * 300 ms push, one sheet per **App theme**. The bars pin the parallax the eye sees —
 * the incoming screen over most of the window with the base a little way out to the
 * trailing side — while the tokens (`LektoMotion.Push`, `PUSH_PARALLAX`) and the
 * host itself are the production ones.
 *
 * It is deliberately text-free, like the other goldens: glyphs are rendered with the
 * host's fonts and would not verify on another machine. Record with
 * `./gradlew :app:recordRoborazziDesktop`; verify with
 * `./gradlew :app:verifyRoborazziDesktop`.
 */
@OptIn(ExperimentalTestApi::class)
class ScreenHostGoldenTest {

    @Test
    fun lightPushInFlight() = pushGolden("light", Light)

    @Test
    fun darkPushInFlight() = pushGolden("dark", Dark)

    @Test
    fun sepiaPushInFlight() = pushGolden("sepia", Sepia)

    private fun pushGolden(name: String, theme: ColorScheme) = runSkikoComposeUiTest(size = Size(360f, 640f)) {
        val stack: MutableState<BackStack> = mutableStateOf(BackStack.Root.select(ShellSection.SETTINGS))
        mainClock.autoAdvance = false
        setContent {
            LektoTheme(theme = theme) {
                ScreenHost(stack.value) { destination ->
                    when (destination) {
                        Destination.Settings -> SettingsPreview()
                        else -> LanguagesPreview()
                    }
                }
            }
        }
        mainClock.advanceTimeByFrame()

        stack.value = stack.value.push(Destination.Languages)
        mainClock.advanceTimeByFrame()
        // Halfway through: the curve has eased the incoming screen over most of the
        // window, and the base sits at its share of the travel.
        mainClock.advanceTimeBy(150)

        onRoot().captureRoboImage("screen-host-push-$name.png")
    }
}

/** A bar where a line of text would be: its height and the share of the width it takes. */
private data class LineBar(val height: Dp, val share: Float)

private val TITLE_BAR = LineBar(height = 24.dp, share = 0.42f)
private val GROUP_BAR = LineBar(height = 11.dp, share = 0.24f)
private val ROW_TITLE_BAR = LineBar(height = 14.dp, share = 0.5f)
private val ROW_LINE_BAR = LineBar(height = 11.dp, share = 0.34f)
private val HEADER_TITLE_BAR = LineBar(height = 18.dp, share = 0.36f)

/** The base: the Settings index, as its title, two group labels and four rows. */
@Composable
private fun SettingsPreview() {
    val theme = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxSize().padding(LektoSpacing.ScreenEdge),
        verticalArrangement = Arrangement.spacedBy(LektoSpacing.BetweenRows),
    ) {
        Bar(TITLE_BAR, theme.onBackground)
        repeat(2) {
            Spacer(Modifier.height(LektoSpacing.BetweenBlocks))
            Bar(GROUP_BAR, theme.onSurfaceVariant)
            repeat(2) { PreviewRow(theme) }
        }
    }
}

/** The screen arriving: a header with its back circle, then four rows of its own. */
@Composable
private fun LanguagesPreview() {
    val theme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(LektoSpacing.BarInset),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(LektoSpacing.BetweenRelatedLines),
        ) {
            Box(Modifier.size(40.dp).background(theme.onBackground, CircleShape))
            Bar(HEADER_TITLE_BAR, theme.onBackground, Modifier.weight(1f))
        }
        Column(
            Modifier.fillMaxWidth().padding(LektoSpacing.ScreenEdge),
            verticalArrangement = Arrangement.spacedBy(LektoSpacing.BetweenRows),
        ) {
            repeat(4) { PreviewRow(theme) }
        }
    }
}

/** One row: a plate at the leading edge and two lines beside it. */
@Composable
private fun PreviewRow(theme: ColorScheme) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(width = 36.dp, height = 44.dp).background(theme.surface, LektoRadii.Control))
        Spacer(Modifier.width(LektoSpacing.BetweenRows))
        Column(verticalArrangement = Arrangement.spacedBy(LektoSpacing.InsideLabelPair)) {
            Bar(ROW_TITLE_BAR, theme.onBackground)
            Bar(ROW_LINE_BAR, theme.onSurfaceVariant)
        }
    }
}

/** A bar where a line of text would be. */
@Composable
private fun Bar(bar: LineBar, colour: Color, modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth(bar.share)
            .height(bar.height)
            .background(colour, RoundedCornerShape(2.dp)),
    )
}
