@file:Suppress("MagicNumber") // The preview lays out the screens' frames in design tokens and fixed heights.

package app.lekto.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.lekto.theme.LektoRadii
import app.lekto.theme.LektoSpacing
import app.lekto.theme.LektoTheme
import app.lekto.theme.Light
import app.lekto.ui.HAIRLINE_THICKNESS
import app.lekto.ui.icons.ChevronRight
import app.lekto.ui.icons.LektoIcons
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test

/**
 * The **Translation** screen and its **Offline model** sub-screen in the
 * screenshot lane (spec #367; docs/design.md §7.5, §7.6), one plate each in the
 * Light paper.
 *
 * They are deliberately text-free, like the other goldens: glyphs are rendered
 * with the host's fonts and would not verify on another machine. The
 * **Translation** plate records the screen's frame — the back arrow and serif
 * title as bars, the **Engine** label over the two segments with their 1 dp
 * hairline and the selected segment filled with ink, then the **Configuration**
 * label over two index rows with their values, hairlines and chevrons. The
 * **Offline model** plate records the card: its name, author,
 * `size · languages · licence` line, the installed state, the quiet update note
 * with its `Download again`, and the red **Delete** action. A spacing step, a
 * hairline, a chevron or a segment shape that moves is caught here; the
 * semantics suites cover the words.
 *
 * Record with `./gradlew :app:recordRoborazziDesktop`; verify with
 * `./gradlew :app:verifyRoborazziDesktop`.
 */
@OptIn(ExperimentalTestApi::class)
class TranslationGoldenTest {

    @Test
    fun lightTranslation() = runComposeUiTest {
        setContent { LektoTheme(theme = Light) { TranslationPreview() } }
        onRoot().captureRoboImage("translation-light.png")
    }

    @Test
    fun lightOfflineModel() = runComposeUiTest {
        setContent { LektoTheme(theme = Light) { OfflineModelPreview() } }
        onRoot().captureRoboImage("translation-model-light.png")
    }
}

/** The phone frame the planche draws every screen at. */
private val SCREEN_WIDTH = 360.dp
private val SCREEN_HEIGHT = 640.dp

/** The **Translation** frame: its header, the engine choice, then the two configuration rows. */
@Composable
private fun TranslationPreview() {
    Column(
        modifier = Modifier
            .width(SCREEN_WIDTH)
            .height(SCREEN_HEIGHT)
            .background(MaterialTheme.colorScheme.background)
            .padding(vertical = LektoSpacing.InsidePanel),
        verticalArrangement = Arrangement.spacedBy(LektoSpacing.ScreenEdge),
    ) {
        HeaderPreview()
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = LektoSpacing.ScreenEdge),
            verticalArrangement = Arrangement.spacedBy(LektoSpacing.ScreenEdge),
        ) {
            EngineSegmentsPreview()
            ConfigurationPreview()
        }
    }
}

/** The back arrow, then the serif title. */
@Composable
private fun HeaderPreview() {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = LektoSpacing.BarInset),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(LektoSpacing.BetweenRelatedLines),
    ) {
        Box(Modifier.size(18.dp).background(MaterialTheme.colorScheme.onBackground, CircleShape))
        Bar(width = 118.dp, height = 22.dp)
    }
}

/** The engine group label, then the two segments parted by a 1 dp hairline. */
@Composable
private fun EngineSegmentsPreview() {
    Column(verticalArrangement = Arrangement.spacedBy(LektoSpacing.BetweenRelatedLines)) {
        Bar(width = 52.dp, height = 11.dp, muted = true)
        Row(
            Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .clip(LektoRadii.Control)
                .border(1.dp, MaterialTheme.colorScheme.outline, LektoRadii.Control),
        ) {
            SegmentPreview(selected = true)
            Spacer(
                Modifier.width(1.dp).fillMaxHeight().background(MaterialTheme.colorScheme.outline),
            )
            SegmentPreview(selected = false)
        }
    }
}

/** One segment: an ink block for the chosen engine, a bare bar for the other. */
@Composable
private fun RowScope.SegmentPreview(selected: Boolean) {
    Box(
        Modifier
            .weight(1f)
            .heightIn(min = TouchTarget)
            .background(if (selected) MaterialTheme.colorScheme.onBackground else Color.Transparent)
            .padding(vertical = LektoSpacing.BetweenRows),
        contentAlignment = Alignment.Center,
    ) {
        Bar(
            width = 112.dp,
            height = 12.dp,
            ink = if (selected) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.onBackground,
        )
    }
}

/** The **Configuration** label, then the offline and provider rows with their chevrons. */
@Composable
private fun ConfigurationPreview() {
    Column(verticalArrangement = Arrangement.spacedBy(LektoSpacing.BetweenRelatedLines)) {
        Bar(width = 88.dp, height = 11.dp, muted = true)
        Column {
            ConfigRowPreview(title = 0.50f, value = 0.22f)
            Hairline()
            ConfigRowPreview(title = 0.42f, value = 0.36f)
        }
    }
}

/** One index row: its title, its value under it, and the chevron at the edge. */
@Composable
private fun ConfigRowPreview(title: Float, value: Float) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = TouchTarget)
            .padding(vertical = LektoSpacing.BetweenRows),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(LektoSpacing.InsideLabelPair),
        ) {
            Bar(width = TITLE_WIDTH * title, height = 15.dp)
            Bar(width = TITLE_WIDTH * value, height = 12.dp, muted = true)
        }
        ChevronPreview()
    }
}

/** The **Offline model** frame: its header, then the model card and its actions. */
@Composable
private fun OfflineModelPreview() {
    Column(
        modifier = Modifier
            .width(SCREEN_WIDTH)
            .height(SCREEN_HEIGHT)
            .background(MaterialTheme.colorScheme.background)
            .padding(vertical = LektoSpacing.InsidePanel),
        verticalArrangement = Arrangement.spacedBy(LektoSpacing.ScreenEdge),
    ) {
        HeaderPreview()
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = LektoSpacing.ScreenEdge),
            verticalArrangement = Arrangement.spacedBy(LektoSpacing.BetweenRelatedLines),
        ) {
            ModelCardPreview()
        }
    }
}

/** The card: identity and licence always, then the installed state and its actions. */
@Composable
private fun ModelCardPreview() {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(LektoSpacing.BetweenRelatedLines),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(LektoSpacing.InsideLabelPair)) {
            Bar(width = 112.dp, height = 20.dp)
            Bar(width = 92.dp, height = 10.dp, muted = true)
            Bar(width = 210.dp, height = 11.dp, muted = true)
        }
        Bar(width = 66.dp, height = 13.dp)
        Bar(width = 176.dp, height = 11.dp, muted = true)
        Bar(width = 104.dp, height = 11.dp)
        Hairline()
        Spacer(
            Modifier.width(42.dp).height(11.dp).background(MaterialTheme.colorScheme.error),
        )
    }
}

/** The hairline that parts two rows of one group. */
@Composable
private fun Hairline() {
    Spacer(
        Modifier.fillMaxWidth().height(HAIRLINE_THICKNESS).background(MaterialTheme.colorScheme.outline),
    )
}

/** The `chevron-right` the row ends with, drawn at its real size and muted tint. */
@Composable
private fun ChevronPreview() {
    Icon(
        imageVector = LektoIcons.ChevronRight,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(CHEVRON_SIZE),
    )
}

/** A bar where a line of text would be: its width, its height, its mutedness or its own ink. */
@Composable
private fun Bar(width: Dp, height: Dp, muted: Boolean = false, ink: Color? = null) {
    val colour = ink ?: if (muted) {
        MaterialTheme.colorScheme.onSurfaceVariant
    } else {
        MaterialTheme.colorScheme.onBackground
    }
    Spacer(Modifier.width(width).height(height).background(colour))
}

/** The 48 dp row floor, so the preview's segments and rows keep the screen's target. */
private val TouchTarget = LektoSpacing.TouchTarget

/** The width a row's title and value bars are measured against. */
private val TITLE_WIDTH = 212.dp

/** The chevron's frame, the size the icon draws at. */
private val CHEVRON_SIZE = 16.dp
