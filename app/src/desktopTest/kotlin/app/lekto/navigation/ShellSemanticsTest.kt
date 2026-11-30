package app.lekto.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import app.lekto.theme.LektoTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The ink a leaving sheet stands in with: a colour no theme paints, so the bar cannot be mistaken for it. */
private val SHEET_INK = Color(0xFFE11D48)

/** How far past the screen area the stand-in sheet paints: the bar's 64 dp and the divider, and then some. */
private val SHEET_OVERHANG = 100.dp

/** How far into the pill the sample reads, past its rounded cap and clear of the section's glyph. */
private val PILL_SAMPLE_INSET = 6.dp

/**
 * The navigation shell's shape and behaviour (issue #185; docs/design.md §6): the
 * four sections in order, the current one marked, and — on this lane — the
 * desktop shape, a fixed left column beside the screen rather than a bar under
 * it. The Android twin proves the bar; the same-named twin is the parity rule
 * (issue #73).
 *
 * The reader is not here: it leaves the shell, and `AppSemanticsTest` proves it
 * covers the bar.
 */
@OptIn(ExperimentalTestApi::class)
class ShellSemanticsTest {

    @Test
    fun theFourSectionsInOrderAndNoFifth() = runComposeUiTest {
        setContent { Shell(ShellSection.LIBRARY) }

        val sections = ShellSection.entries
        assertEquals(listOf("LIBRARY", "CATALOGUE", "VOCABULARY", "SETTINGS"), sections.map { it.name })
        sections.forEach { section ->
            onNodeWithTag(shellSectionTag(section)).assertIsDisplayed()
        }
        // The rail stacks in enum order: Library · Catalogue · Vocabulary · Settings.
        val tops = sections.map { section -> onNodeWithTag(shellSectionTag(section)).getUnclippedBoundsInRoot().top }
        assertEquals(tops.sorted(), tops, "the rail carries the sections in order: $tops")
        // Import is the Library's action and Languages an entry inside Settings:
        // neither is a place the bar offers (docs/design.md §6).
        onNodeWithText("Import").assertDoesNotExist()
        onNodeWithText("Languages").assertDoesNotExist()
    }

    @Test
    fun theCurrentSectionIsMarkedAndTheOthersAreNot() = runComposeUiTest {
        setContent { Shell(ShellSection.VOCABULARY) }

        onNodeWithTag(shellSectionTag(ShellSection.VOCABULARY)).assertIsSelected()
        onNodeWithTag(shellSectionTag(ShellSection.LIBRARY)).assertIsNotSelected()
        onNodeWithTag(shellSectionTag(ShellSection.CATALOGUE)).assertIsNotSelected()
        onNodeWithTag(shellSectionTag(ShellSection.SETTINGS)).assertIsNotSelected()
    }

    @Test
    fun tappingASectionRaisesIt() = runComposeUiTest {
        var chosen: ShellSection? = null
        setContent { Shell(ShellSection.LIBRARY, onSelect = { section -> chosen = section }) }

        onNodeWithTag(shellSectionTag(ShellSection.SETTINGS)).performClick()

        assertEquals(ShellSection.SETTINGS, chosen)
    }

    @Test
    fun theColumnIsBesideTheScreenNotUnderIt() = runComposeUiTest {
        setContent { Shell(ShellSection.LIBRARY) }

        val root = onRoot().getUnclippedBoundsInRoot()
        val nav = onNodeWithTag(SHELL_NAV_TAG).getUnclippedBoundsInRoot()
        val screen = onNodeWithTag(SHELL_SCREEN_TAG).getUnclippedBoundsInRoot()

        // A column: full height at the window's left edge, the screen to its right.
        assertTrue(nav.left == 0.dp, "the column starts at the window's edge: ${nav.left}")
        assertTrue(
            nav.bottom - nav.top >= root.bottom - root.top,
            "the column runs the window's height: $nav vs $root",
        )
        assertTrue(screen.left >= nav.right, "the screen starts after the column: $screen vs $nav")
        // A touch target is never shorter than 48 dp (docs/design.md §9), measured
        // on an item rather than on the column that holds it.
        val item = onNodeWithTag(shellSectionTag(ShellSection.SETTINGS)).getUnclippedBoundsInRoot()
        assertTrue(item.bottom - item.top >= 48.dp, "a section is a finger high: $item")
        assertTrue(item.right - item.left >= 48.dp, "a section is a finger wide: $item")
        // The rail keeps its selected ink rather than the phone's pill (docs/design.md §6).
        onNodeWithTag(SHELL_PILL_TAG).assertDoesNotExist()
    }

    @Test
    fun thePhoneBarCarriesThePillUnderTheCurrentSection() = runComposeUiTest {
        setContent { PhoneShell(ShellSection.VOCABULARY) }

        val pill = onNodeWithTag(SHELL_PILL_TAG).getUnclippedBoundsInRoot()
        val item = onNodeWithTag(shellSectionTag(ShellSection.VOCABULARY)).getUnclippedBoundsInRoot()

        // The design's 64 × 32 lozenge, sitting inside the current section's share
        // of the bar (docs/design.md §6).
        assertEquals(64.dp, pill.right - pill.left)
        assertEquals(32.dp, pill.bottom - pill.top)
        assertTrue(pill.left >= item.left, "the pill starts inside the current item: $pill vs $item")
        assertTrue(pill.right <= item.right, "the pill ends inside the current item: $pill vs $item")
    }

    @Test
    fun thePhoneScreenDrawsOverTheBarSoASheetRidesAboveIt() = runComposeUiTest {
        // The phone composes the screen before the bar, so later siblings would
        // draw on top of a sheet leaving the screen (issue #331). The stand-in
        // paints past the screen area's bottom edge, exactly as the vocabulary
        // sheet does, and must win over the bar's own ink where they overlap.
        setContent {
            LektoTheme {
                Box(Modifier.size(width = 360.dp, height = 640.dp)) {
                    AppShell(current = ShellSection.LIBRARY, onSelect = {}) {
                        Box(
                            Modifier.fillMaxSize().drawBehind {
                                drawRect(
                                    color = SHEET_INK,
                                    topLeft = Offset(0f, size.height),
                                    size = Size(size.width, SHEET_OVERHANG.toPx()),
                                )
                            },
                        )
                    }
                }
            }
        }

        val pill = onNodeWithTag(SHELL_PILL_TAG).getUnclippedBoundsInRoot()
        val root = onRoot().getUnclippedBoundsInRoot()
        val image = onRoot().captureToImage().toPixelMap()
        val scale = image.width / (root.right - root.left).value
        // Inside the pill's lozenge and clear of the section's icon and label: the
        // one opaque mark the bar paints where the sheet's corner lands.
        val x = ((pill.left.value + PILL_SAMPLE_INSET.value) * scale).toInt()
        val y = (((pill.top + pill.bottom).value / 2) * scale).toInt()

        assertEquals(SHEET_INK, image[x, y], "the sheet leaving the screen is in front of the bar")
    }
}

/** The shell over a placeholder screen, so its shape and its items are what the test measures. */
@Composable
private fun Shell(current: ShellSection, onSelect: (ShellSection) -> Unit = {}) {
    LektoTheme {
        AppShell(current = current, onSelect = onSelect) { Text("screen") }
    }
}

/** The same shell in a phone's window, where the bar carries the pill. */
@Composable
private fun PhoneShell(current: ShellSection, onSelect: (ShellSection) -> Unit = {}) {
    LektoTheme {
        Box(Modifier.size(width = 360.dp, height = 640.dp)) {
            AppShell(current = current, onSelect = onSelect) { Text("screen") }
        }
    }
}
