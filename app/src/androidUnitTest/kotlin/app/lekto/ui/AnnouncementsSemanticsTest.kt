package app.lekto.ui

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import app.lekto.theme.LektoTheme
import app.lekto.theme.LocalReduceMotion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The same-named twin of `app/desktopTest`'s `AnnouncementsSemanticsTest` (the
 * parity rule, issue #73): the app's one polite live region — one message, its
 * counter, its invisibility and its independence from reduced motion — on the
 * runtime Android enforces.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h640dp")
class AnnouncementsSemanticsTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun nothingIsAnnouncedBeforeTheFirstMessage() {
        compose.setContent { Region(Announcer()) }

        compose.onNodeWithTag(ANNOUNCEMENTS_TAG).assertDoesNotExist()
    }

    @Test
    fun oneMessageIsPoliteAndCarriesItsWords() {
        val announcer = Announcer()
        compose.setContent { Region(announcer) }

        announcer.announce("Reading The Lantern Keeper")
        compose.waitForIdle()

        val node = compose.onNodeWithTag(ANNOUNCEMENTS_TAG).fetchSemanticsNode()
        assertEquals("Reading The Lantern Keeper", node.config[AnnouncementMessage])
        assertEquals(1, node.config[AnnouncementCount])
        assertEquals(LiveRegionMode.Polite, node.config[SemanticsProperties.LiveRegion])
    }

    @Test
    fun oneMessageAtATime() {
        val announcer = Announcer()
        compose.setContent { Region(announcer) }

        announcer.announce("Familiar")
        announcer.announce("Theme: Sepia")
        compose.waitForIdle()

        compose.onAllNodesWithTag(ANNOUNCEMENTS_TAG).assertCountEquals(1)
        assertEquals("Theme: Sepia", compose.onNodeWithTag(ANNOUNCEMENTS_TAG).message())
    }

    @Test
    fun theSameWordsTwiceAreAnnouncedTwice() {
        val announcer = Announcer()
        compose.setContent { Region(announcer) }

        announcer.announce("Familiar")
        compose.waitForIdle()
        val first = compose.onNodeWithTag(ANNOUNCEMENTS_TAG).spokenText()

        announcer.announce("Familiar")
        compose.waitForIdle()
        val second = compose.onNodeWithTag(ANNOUNCEMENTS_TAG)

        assertEquals("Familiar", second.message())
        assertEquals(2, second.fetchSemanticsNode().config[AnnouncementCount])
        assertTrue(
            "identical words must still change the region's text",
            first != second.spokenText(),
        )
    }

    @Test
    fun aBlankTextIsNotAMessage() {
        val announcer = Announcer()
        compose.setContent { Region(announcer) }

        announcer.announce("   ")
        compose.waitForIdle()

        compose.onNodeWithTag(ANNOUNCEMENTS_TAG).assertDoesNotExist()
        assertEquals(0, announcer.count)
    }

    @Test
    fun reducedMotionLeavesTheRegionAlone() {
        val announcer = Announcer()
        compose.setContent {
            CompositionLocalProvider(LocalReduceMotion provides true) { Region(announcer) }
        }

        announcer.announce("Finished")
        compose.waitForIdle()

        assertEquals("Finished", compose.onNodeWithTag(ANNOUNCEMENTS_TAG).message())
    }
}

/** The region alone, in the app's theme, the way the app's root composes it. */
@Composable
private fun Region(announcer: Announcer) {
    LektoTheme { Announcements(announcer) }
}

/** The words the region last announced, without its invisible nonce. */
private fun SemanticsNodeInteraction.message(): String = fetchSemanticsNode().config[AnnouncementMessage]

/** What the region says, including its invisible nonce. */
private fun SemanticsNodeInteraction.spokenText(): String =
    fetchSemanticsNode().config[SemanticsProperties.Text].joinToString("") { line -> line.text }
