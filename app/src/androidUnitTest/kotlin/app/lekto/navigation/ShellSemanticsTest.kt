package app.lekto.navigation

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import app.lekto.theme.LektoTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The same-named twin of `app/desktopTest`'s `ShellSemanticsTest` (the parity
 * rule, issue #73): the shell's four sections in order, the current one marked,
 * and — on the runtime Android uses, a phone — the shape a phone gets, a bar under
 * the screen rather than a column beside it (issue #185; docs/design.md §6).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h640dp") // `android-compileSdk`; Robolectric 4.16 supports API 36.
class ShellSemanticsTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun theFourSectionsInOrderAndNoFifth() {
        compose.setContent { Shell(ShellSection.LIBRARY) }

        val sections = ShellSection.entries
        assertEquals(listOf("LIBRARY", "CATALOGUE", "VOCABULARY", "SETTINGS"), sections.map { it.name })
        sections.forEach { section ->
            compose.onNodeWithTag(shellSectionTag(section)).assertIsDisplayed()
        }
        // The bar lays the items out left to right in enum order.
        val lefts = sections.map { section ->
            compose.onNodeWithTag(shellSectionTag(section)).getUnclippedBoundsInRoot().left
        }
        assertTrue("the bar carries the sections in order: $lefts", lefts == lefts.sorted())
        // Import is the Library's action and Languages an entry inside Settings:
        // neither is a place the bar offers (docs/design.md §6).
        compose.onNodeWithText("Import").assertDoesNotExist()
        compose.onNodeWithText("Languages").assertDoesNotExist()
    }

    @Test
    fun theCurrentSectionIsMarkedAndTheOthersAreNot() {
        compose.setContent { Shell(ShellSection.VOCABULARY) }

        compose.onNodeWithTag(shellSectionTag(ShellSection.VOCABULARY)).assertIsSelected()
        compose.onNodeWithTag(shellSectionTag(ShellSection.LIBRARY)).assertIsNotSelected()
        compose.onNodeWithTag(shellSectionTag(ShellSection.CATALOGUE)).assertIsNotSelected()
        compose.onNodeWithTag(shellSectionTag(ShellSection.SETTINGS)).assertIsNotSelected()
    }

    @Test
    fun tappingASectionRaisesIt() {
        var chosen: ShellSection? = null
        compose.setContent { Shell(ShellSection.LIBRARY, onSelect = { section -> chosen = section }) }

        compose.onNodeWithTag(shellSectionTag(ShellSection.SETTINGS)).performClick()

        assertEquals(ShellSection.SETTINGS, chosen)
    }

    @Test
    fun theBarIsUnderTheScreenNotBesideIt() {
        compose.setContent { Shell(ShellSection.LIBRARY) }

        val root = compose.onRoot().getUnclippedBoundsInRoot()
        val nav = compose.onNodeWithTag(SHELL_NAV_TAG).getUnclippedBoundsInRoot()
        val screen = compose.onNodeWithTag(SHELL_SCREEN_TAG).getUnclippedBoundsInRoot()

        // A bar: the window's full width at its bottom edge, the screen above it.
        assertTrue(
            "the bar runs the window's width: $nav vs $root",
            nav.right - nav.left >= root.right - root.left,
        )
        assertTrue("the screen ends where the bar starts: $screen vs $nav", screen.bottom <= nav.top)
        // A touch target is never shorter than 48 dp (docs/design.md §9), measured
        // on an item rather than on the bar that holds it.
        val item = compose.onNodeWithTag(shellSectionTag(ShellSection.SETTINGS)).getUnclippedBoundsInRoot()
        assertTrue("a section is a finger high: $item", item.bottom - item.top >= 48.dp)
        assertTrue("a section is a finger wide: $item", item.right - item.left >= 48.dp)
    }

    @Test
    fun thePhoneBarCarriesThePillUnderTheCurrentSection() {
        compose.setContent { PhoneShell(ShellSection.VOCABULARY) }

        val pill = compose.onNodeWithTag(SHELL_PILL_TAG).getUnclippedBoundsInRoot()
        val item = compose.onNodeWithTag(shellSectionTag(ShellSection.VOCABULARY)).getUnclippedBoundsInRoot()

        // The design's 64 × 32 lozenge, sitting inside the current section's share
        // of the bar (docs/design.md §6).
        assertEquals(64.dp, pill.right - pill.left)
        assertEquals(32.dp, pill.bottom - pill.top)
        assertTrue("the pill starts inside the current item: $pill vs $item", pill.left >= item.left)
        assertTrue("the pill ends inside the current item: $pill vs $item", pill.right <= item.right)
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
