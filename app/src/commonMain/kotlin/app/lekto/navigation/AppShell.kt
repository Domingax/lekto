package app.lekto.navigation

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import app.lekto.text.LocalAppTexts
import app.lekto.theme.FeedbackInk
import app.lekto.theme.LektoMotion
import app.lekto.theme.LektoSpacing
import app.lekto.theme.LocalReduceMotion
import app.lekto.theme.MotionPolicy
import app.lekto.ui.SelectablePressable
import app.lekto.ui.icons.BookOpen
import app.lekto.ui.icons.BookPlus
import app.lekto.ui.icons.Bookmark
import app.lekto.ui.icons.LektoIcons
import app.lekto.ui.icons.Settings

/** The test tag on the shell's navigation, whichever shape it takes, so a test can find it in both lanes. */
internal const val SHELL_NAV_TAG: String = "shell-nav"

/** The test tag on the area the current screen fills, so a test can tell where the navigation sits. */
internal const val SHELL_SCREEN_TAG: String = "shell-screen"

/** The test tag on the phone bar's sliding pill, so a test can see where the current section's ink sits. */
internal const val SHELL_PILL_TAG: String = "shell-pill"

/** The test tag on one section's navigation item, so a UI test can reach exactly one. */
internal fun shellSectionTag(section: ShellSection): String = "shell-section-${section.name.lowercase()}"

/**
 * The width at which the four sections stop being a bottom bar and become a
 * fixed left column (docs/design.md §6): a phone is narrower than this, a desktop
 * window is not. The same build serves both, so the shape follows the room the
 * window gives it rather than the platform it runs on.
 */
private val ShellRailBreakpoint = 600.dp

/** The left column's width: an icon and a word, with the screen's own edge padding. */
internal val ShellRailWidth = 200.dp

/** The bottom bar's height: a 24 dp icon over its label, well inside the 48 dp touch target. */
private val ShellBarHeight = 64.dp

/** The phone pill's frame: 64 × 32, the design's share of the bar under the current section (§6). */
private val ShellPillWidth = 64.dp
private val ShellPillHeight = 32.dp

/** The pill's corner: half its height, so the ink reads as one lozenge rather than a box. */
private val ShellPillShape = RoundedCornerShape(16.dp)

/** How far the pill sits below the bar's top edge, the prototype's 8 px (§6). */
private val ShellPillTop = 8.dp

/** The current section's icon lifts by this much and scales to [CURRENT_ICON_SCALE] (§6). */
private val CurrentIconLift = 1.dp
private const val CURRENT_ICON_SCALE = 1.04f

/**
 * The navigation shell (issue #185; docs/design.md §6): the four sections as a
 * bar under the screen on a phone, and as a fixed column beside it on desktop,
 * with the current one in ink and the others in the theme's muted ink.
 *
 * It is chrome only — the screen inside [content] owns its title and its actions —
 * and it is never shown over the reader, which leaves the shell and is
 * full-screen. The bar is the only way between sections, which is why importing
 * stays the Library's action and never a section of its own.
 *
 * Both shapes answer a press with the same [SelectablePressable]: the ink wash,
 * the press-in and the native tick. The phone bar also carries the **pill** —
 * a 64 × 32 wash sliding under the current section over [LektoMotion.Nav] — and
 * lifts and scales the current icon as it arrives. The desktop rail keeps its
 * selected ink rather than a pill.
 *
 * An item is a `selectable` with the tab role, so a screen reader announces the
 * current section and its label names the icon (docs/design.md §9).
 */
@Composable
@Suppress("LongParameterList") // The section, its tap, the frame, the base's travel and the screen are independent.
internal fun AppShell(
    current: ShellSection,
    onSelect: (ShellSection) -> Unit,
    modifier: Modifier = Modifier,
    contentOffset: () -> Float = { 0f },
    content: @Composable () -> Unit,
) {
    val navigation = ShellNavigation(current, onSelect)
    val screenModifier = Modifier.screenOffset(contentOffset)
    BoxWithConstraints(modifier.fillMaxSize()) {
        val width = maxWidth
        if (width >= ShellRailBreakpoint) {
            Row(Modifier.fillMaxSize()) {
                ShellRail(navigation)
                VerticalDivider(color = MaterialTheme.colorScheme.outline)
                Box(Modifier.fillMaxHeight().weight(1f).then(screenModifier).testTag(SHELL_SCREEN_TAG)) { content() }
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                // The screen is composed before the bar, so later siblings draw on
                // top of it — and on top of a sheet that is leaving the screen on
                // its way out, which is the vocabulary sheet passing behind the bar
                // (issue #331). Raising the screen's layer puts any overlay above
                // the bar; the two do not overlap at rest, so an idle phone and the
                // divider under it look exactly as they did.
                Box(
                    Modifier.zIndex(1f)
                        .fillMaxWidth()
                        .weight(1f)
                        .then(screenModifier)
                        .testTag(SHELL_SCREEN_TAG),
                ) { content() }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                ShellBar(navigation, width)
            }
        }
    }
}

/**
 * The base's travel behind a screen that covers the shell: a share of the screen
 * area's width, read in the layer phase so an animation never recomposes the
 * screen. The bar is not inside this area, so it keeps its place (issue #336).
 */
private fun Modifier.screenOffset(offset: () -> Float): Modifier = graphicsLayer {
    translationX = -offset() * size.width
}

/**
 * The shell's live state and its one tap, bundled so both shapes and their items
 * read one value rather than a pair of parameters.
 */
private class ShellNavigation(val current: ShellSection, val onSelect: (ShellSection) -> Unit) {

    /** The section's colour: ink while it is the section the reader is in, muted ink otherwise. */
    @Composable
    fun colour(section: ShellSection): Color =
        if (section == current) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant
}

/** The desktop shape: a fixed column at the left, its items stacked from the top. */
@Composable
private fun ShellRail(navigation: ShellNavigation) {
    Column(
        modifier = Modifier
            .fillMaxHeight()
            .width(ShellRailWidth)
            .testTag(SHELL_NAV_TAG)
            .padding(vertical = LektoSpacing.ScreenEdge),
        verticalArrangement = Arrangement.spacedBy(LektoSpacing.InsideLabelPair),
    ) {
        ShellSection.entries.forEach { section ->
            ShellRailItem(navigation, section)
        }
    }
}

/**
 * The phone shape: four items sharing one row at the bottom, each a finger wide,
 * with the current section's ink sliding to it under the row.
 */
@Composable
private fun ShellBar(navigation: ShellNavigation, barWidth: Dp) {
    val theme = MaterialTheme.colorScheme
    val policy = MotionPolicy(LocalReduceMotion.current)
    val slot = barWidth / ShellSection.entries.size.toFloat()
    val index = ShellSection.entries.indexOf(navigation.current).coerceAtLeast(0)
    val pill by animateDpAsState(
        targetValue = slot * index + (slot - ShellPillWidth) / 2,
        // Reduced motion drops the travel: the ink is already under the section
        // it belongs to (docs/design.md §8).
        animationSpec = if (policy.travelEnabled) {
            tween(LektoMotion.Nav.durationMillis, easing = LektoMotion.Nav.easing)
        } else {
            snap()
        },
        label = "shell-pill",
    )
    Box(Modifier.fillMaxWidth().height(ShellBarHeight).testTag(SHELL_NAV_TAG)) {
        // The pill is drawn behind the items and takes no pointer: the section's
        // own item is the target, the ink only says which one is current.
        Box(
            modifier = Modifier
                .offset(x = pill, y = ShellPillTop)
                .size(ShellPillWidth, ShellPillHeight)
                .background(FeedbackInk.of(theme).press(theme.onBackground), ShellPillShape)
                .testTag(SHELL_PILL_TAG),
        )
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ShellSection.entries.forEach { section ->
                ShellBarItem(navigation, section, Modifier.weight(1f))
            }
        }
    }
}

/** One item of the left column: its icon beside its word. */
@Composable
private fun ShellRailItem(navigation: ShellNavigation, section: ShellSection) {
    val colour = navigation.colour(section)
    SelectablePressable(
        selected = navigation.current == section,
        onClick = { navigation.onSelect(section) },
        modifier = Modifier.fillMaxWidth().testTag(shellSectionTag(section)),
        role = Role.Tab,
        haptic = true,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = LektoSpacing.ScreenEdge),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(LektoSpacing.BetweenRelatedLines),
        ) {
            ShellIcon(section, current = navigation.current == section, colour = colour)
            ShellLabel(section, current = navigation.current == section, colour = colour)
        }
    }
}

/** One item of the bottom bar: its icon over its word, centred. */
@Composable
private fun ShellBarItem(navigation: ShellNavigation, section: ShellSection, modifier: Modifier = Modifier) {
    val colour = navigation.colour(section)
    SelectablePressable(
        selected = navigation.current == section,
        onClick = { navigation.onSelect(section) },
        modifier = modifier.testTag(shellSectionTag(section)),
        role = Role.Tab,
        shape = ShellPillShape,
        haptic = true,
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.padding(vertical = LektoSpacing.BetweenRelatedLines),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(LektoSpacing.InsideLabelPair),
        ) {
            ShellIcon(section, current = navigation.current == section, colour = colour)
            ShellLabel(section, current = navigation.current == section, colour = colour)
        }
    }
}

/**
 * A section's icon at 24 dp, decorative: the label beside it names it
 * (docs/design.md §9). The current section's icon lifts by a pixel and scales to
 * 1.04 as it becomes current; reduced motion resolves both to the still icon.
 */
@Composable
private fun ShellIcon(section: ShellSection, current: Boolean, colour: Color) {
    val policy = MotionPolicy(LocalReduceMotion.current)
    val moving = current && policy.scaleEnabled
    val scale by animateFloatAsState(
        targetValue = if (moving) CURRENT_ICON_SCALE else 1f,
        animationSpec = tween(LektoMotion.PressOut.durationMillis, easing = LektoMotion.PressOut.easing),
        label = "shell-icon-scale",
    )
    val lift by animateDpAsState(
        targetValue = if (moving) CurrentIconLift else 0.dp,
        animationSpec = tween(LektoMotion.PressOut.durationMillis, easing = LektoMotion.PressOut.easing),
        label = "shell-icon-lift",
    )
    Icon(
        imageVector = section.icon,
        contentDescription = null,
        tint = colour,
        modifier = Modifier
            .offset(y = -lift)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
    )
}

/** A section's word: 11 sp, medium while it is the section the reader is in (docs/design.md §3). */
@Composable
private fun ShellLabel(section: ShellSection, current: Boolean, colour: Color) {
    Text(
        text = LocalAppTexts.current[section.label],
        style = MaterialTheme.typography.labelMedium.copy(
            fontWeight = if (current) FontWeight.Medium else FontWeight.Normal,
        ),
        color = colour,
        textAlign = TextAlign.Center,
    )
}

/** The Lucide icon each section is known by (docs/design.md §5, §6): recognisable at 24 dp. */
private val ShellSection.icon: ImageVector
    get() = when (this) {
        ShellSection.LIBRARY -> LektoIcons.BookOpen
        ShellSection.CATALOGUE -> LektoIcons.BookPlus
        ShellSection.VOCABULARY -> LektoIcons.Bookmark
        ShellSection.SETTINGS -> LektoIcons.Settings
    }
