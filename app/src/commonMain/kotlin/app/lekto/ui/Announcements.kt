package app.lekto.ui

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics

/** The test tag on the app's one polite live region, so a test can read what a screen reader hears (issue #339). */
internal const val ANNOUNCEMENTS_TAG = "announcements"

/**
 * How many messages the region has spoken. It is the counter that makes identical
 * words re-announce, and it is carried in the semantics so a test can prove the
 * second announcement happened (issue #339).
 */
internal val AnnouncementCount = SemanticsPropertyKey<Int>("LektoAnnouncementCount")

/** The exact words last announced, without the invisible nonce, so a test reads the sentence a reader hears. */
internal val AnnouncementMessage = SemanticsPropertyKey<String>("LektoAnnouncementMessage")

/**
 * The app's one polite live region (issue #339; `docs/design.md` §8, §9; ADR-0053):
 * a screen change, a level write, a theme change, a page turn and a finished book
 * each write one short sentence to it, and nothing else in the app announces
 * state. It is not a toast and it draws nothing — the visible receipt stays where
 * the change happened.
 *
 * The region carries a counter as well as the words, so the same sentence twice
 * still reaches a screen reader: a live region is announced when its content
 * changes, and two identical saves would otherwise be one message. [spoken] adds
 * an invisible nonce to the sentence for that reason.
 *
 * Screens reach it through [LocalAnnouncer] and call [Announcer.announce]; outside
 * the app — a preview, a golden or a screen rendered on its own — the local is
 * `null` and the calls are no-ops, like [LocalFocusReturn].
 */
@Stable
internal class Announcer {

    /** The last sentence announced, or `""` before the first. */
    var message by mutableStateOf("")
        private set

    /** How many messages the region has spoken; every call to [announce] moves it, even a repeat. */
    var count by mutableStateOf(0)
        private set

    /**
     * Announces [text], replacing the previous message: one message at a time. A
     * blank text is not a message and is ignored.
     */
    fun announce(text: String) {
        if (text.isBlank()) return
        message = text
        count += 1
    }

    /**
     * What the region says: the message with a zero-width nonce that alternates on
     * every announcement, so the same words twice still change the node a screen
     * reader watches and are spoken twice.
     */
    internal val spoken: String get() = message + NONCE_MARKS[count % NONCE_MARKS.size]
}

/**
 * The region itself: one invisible line of the last message, a polite live region
 * and the counter. It is rendered once, by the app's root, inside the text
 * provider, so every screen speaks the language the interface is in.
 */
@Composable
internal fun Announcements(announcer: Announcer, modifier: Modifier = Modifier) {
    if (announcer.count == 0) return
    val spoken = announcer.spoken
    val message = announcer.message
    val count = announcer.count
    Text(
        text = spoken,
        modifier = modifier
            // The region is for a screen reader only: the receipt is the visible
            // state line or the finished mark, never a second copy of the words.
            .alpha(0f)
            .testTag(ANNOUNCEMENTS_TAG)
            .semantics {
                liveRegion = LiveRegionMode.Polite
                this[AnnouncementCount] = count
                this[AnnouncementMessage] = message
            },
    )
}

/**
 * The app's announcer, provided once around every screen. `null` outside the app
 * leaves [Announcer.announce] unreachable, so a screen composed for a test or a
 * golden needs no wiring and announces nothing.
 */
internal val LocalAnnouncer = staticCompositionLocalOf<Announcer?> { null }

/** The two zero-width marks the region alternates, so a repeated sentence is still a change. */
private val NONCE_MARKS = listOf("\u200B", "\u200C")
