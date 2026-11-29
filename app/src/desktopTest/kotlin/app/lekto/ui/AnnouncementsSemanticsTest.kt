package app.lekto.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import app.lekto.theme.LektoTheme
import app.lekto.theme.LocalReduceMotion
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

/**
 * The app's one polite live region (issue #339; `docs/design.md` §8, §9): one
 * message at a time, a counter that moves on every announcement so identical words
 * re-announce, nothing visible, and nothing duplicated by the surface that changed.
 */
@OptIn(ExperimentalTestApi::class)
class AnnouncementsSemanticsTest {

    @Test
    fun nothingIsAnnouncedBeforeTheFirstMessage() = runComposeUiTest {
        setContent { Region(Announcer()) }

        onNodeWithTag(ANNOUNCEMENTS_TAG).assertDoesNotExist()
    }

    @Test
    fun oneMessageIsPoliteAndCarriesItsWords() = runComposeUiTest {
        val announcer = Announcer()
        setContent { Region(announcer) }

        announcer.announce("Reading The Lantern Keeper")
        waitForIdle()

        val node = announce().fetchSemanticsNode()
        assertEquals("Reading The Lantern Keeper", node.config[AnnouncementMessage])
        assertEquals(1, node.config[AnnouncementCount])
        assertEquals(LiveRegionMode.Polite, node.config[SemanticsProperties.LiveRegion])
    }

    @Test
    fun oneMessageAtATime() = runComposeUiTest {
        val announcer = Announcer()
        setContent { Region(announcer) }

        announcer.announce("Familiar")
        announcer.announce("Theme: Sepia")
        waitForIdle()

        // A single region: the later message replaces the earlier one, so a
        // screen reader never hears two announcements for one change.
        onAllNodesWithTag(ANNOUNCEMENTS_TAG).assertCountEquals(1)
        assertEquals("Theme: Sepia", announce().fetchSemanticsNode().config[AnnouncementMessage])
    }

    @Test
    fun theSameWordsTwiceAreAnnouncedTwice() = runComposeUiTest {
        // The acceptance (issue #339): two identical level writes are two
        // announcements. A live region is spoken when its content changes, so the
        // second message must change the node even though the words are the same.
        val announcer = Announcer()
        setContent { Region(announcer) }

        announcer.announce("Familiar")
        waitForIdle()
        val first = announce().spokenText()

        announcer.announce("Familiar")
        waitForIdle()
        val second = announce()

        assertEquals("Familiar", second.fetchSemanticsNode().config[AnnouncementMessage])
        assertEquals(2, second.fetchSemanticsNode().config[AnnouncementCount])
        assertNotEquals(first, second.spokenText(), "identical words must still change the region's text")
    }

    @Test
    fun aBlankTextIsNotAMessage() = runComposeUiTest {
        val announcer = Announcer()
        setContent { Region(announcer) }

        announcer.announce("   ")
        waitForIdle()

        onNodeWithTag(ANNOUNCEMENTS_TAG).assertDoesNotExist()
        assertEquals(0, announcer.count)
    }

    @Test
    fun reducedMotionLeavesTheRegionAlone() = runComposeUiTest {
        // The setting drops travel, not feedback (docs/design.md §8): the live
        // region still speaks the same sentence.
        val announcer = Announcer()
        setContent {
            CompositionLocalProvider(LocalReduceMotion provides true) { Region(announcer) }
        }

        announcer.announce("Finished")
        waitForIdle()

        assertEquals("Finished", announce().fetchSemanticsNode().config[AnnouncementMessage])
    }
}

/** The region alone, in the app's theme, the way the app's root composes it. */
@Composable
private fun Region(announcer: Announcer) {
    LektoTheme { Announcements(announcer) }
}

/** The one region's node. */
@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.announce(): SemanticsNodeInteraction = onNodeWithTag(ANNOUNCEMENTS_TAG)

/** What the region says, including its invisible nonce. */
@OptIn(ExperimentalTestApi::class)
private fun SemanticsNodeInteraction.spokenText(): String =
    fetchSemanticsNode().config[SemanticsProperties.Text].joinToString("") { line -> line.text }
