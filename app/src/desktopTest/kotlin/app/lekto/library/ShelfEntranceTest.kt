package app.lekto.library

import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import app.lekto.core.book.Book
import app.lekto.core.book.BookFormat
import app.lekto.core.book.LibraryListing
import app.lekto.theme.LocalReduceMotion
import app.lekto.theme.MotionPolicy
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The shelf the entrance tests watch: two books, so the second can trail the first. */
private val FIRST_BOOK = Book(
    id = "b1",
    title = "The Lantern Keeper",
    language = "en",
    format = BookFormat.EPUB,
    fileName = "lantern.epub",
)

private val SECOND_BOOK = Book(
    id = "b2",
    title = "A Smaller Book",
    language = "fr",
    format = BookFormat.TXT,
    fileName = "smaller.txt",
)

/** How long the test waits for the whole staircase before it reads a settled card. */
private const val SETTLED_MILLIS = 1_000L

/** A moment inside the staircase, after the first item started and before the second arrived. */
private const val MID_STAGGER_MILLIS = 100L

/** A float comparison that tolerates the easing's arithmetic but not a wrong frame. */
private const val TOLERANCE = 0.001f

/** The ledger's two numbers, written independently of the token so the test can disagree with it. */
private const val EXPECTED_STEP_MILLIS = 45f
private const val EXPECTED_ITEM_MILLIS = 320f

/** The last delayed index, the first one sharing its delay, and a much later card. */
private const val LAST_STAGGERED_INDEX = 9
private const val FIRST_CAPPED_INDEX = 10
private const val A_LATER_CARD_INDEX = 42

/** An index past the cap, and two points on the shared timeline. */
private const val BEYOND_CAP_INDEX = 20
private const val EARLY_TIMELINE = 0.2f
private const val LATE_TIMELINE = 0.8f

/**
 * The shelf's entrance (issue #337; docs/design.md §8): 45 ms per item and 320 ms
 * each, capped at ten items, and off under reduced motion. It runs once per
 * screen entry — a refresh, a search, a filter or a scroll never replays it.
 *
 * The pure frame is proved first, because the visual result is a layer's alpha
 * and translation, and then the screen proves the timeline is owned above the
 * lazy grid rather than remembered by each card.
 */
@OptIn(ExperimentalTestApi::class)
@Suppress("TooManyFunctions") // One test per behaviour; the list is the staircase's.
class ShelfEntranceTest {

    private val full = MotionPolicy(reduceMotion = false)
    private val reduced = MotionPolicy(reduceMotion = true)

    @Test
    fun anItemWaitsItsStepThenRisesOverItsOwnDuration() {
        val start = shelfEntranceFrame(0, timeline = 0f, policy = full)
        assertEquals(0f, start.alpha, TOLERANCE)
        assertEquals(SHELF_ENTRANCE_RISE, start.rise)

        // The first item is under way at 45 ms while the second is still waiting.
        val oneStep = EXPECTED_STEP_MILLIS / SHELF_ENTRANCE_MILLIS
        assertTrue(shelfEntranceFrame(0, oneStep, full).alpha > 0f)
        assertEquals(0f, shelfEntranceFrame(1, oneStep, full).alpha, TOLERANCE)

        // Each item's own entrance is 320 ms: after that step plus a full entrance,
        // it has arrived.
        val arrived = (EXPECTED_STEP_MILLIS + EXPECTED_ITEM_MILLIS) / SHELF_ENTRANCE_MILLIS
        assertEquals(ShelfEntranceFrame.REST, shelfEntranceFrame(1, arrived, full))
    }

    @Test
    fun theStaggerIsCappedAtTenItems() {
        // The tenth item is the last with its own delay; every later item shares it.
        assertEquals(
            shelfEntranceFrame(LAST_STAGGERED_INDEX, EARLY_TIMELINE, full),
            shelfEntranceFrame(FIRST_CAPPED_INDEX, EARLY_TIMELINE, full),
        )
        assertEquals(
            shelfEntranceFrame(LAST_STAGGERED_INDEX, LATE_TIMELINE, full),
            shelfEntranceFrame(A_LATER_CARD_INDEX, LATE_TIMELINE, full),
        )
    }

    @Test
    fun reducedMotionPutsEveryItemAtRestImmediately() {
        for (index in 0..BEYOND_CAP_INDEX) {
            assertEquals(ShelfEntranceFrame.REST, shelfEntranceFrame(index, timeline = 0f, policy = reduced))
        }
    }

    @Test
    fun theEntranceRunsOnceAndDoesNotReplayOnARefresh() = runComposeUiTest {
        mainClock.autoAdvance = false
        var state by mutableStateOf(unreadShelf())
        setContent { Library(state, reduceMotion = false) }
        mainClock.advanceTimeByFrame()

        val firstEntering = cardTop(FIRST_BOOK.id)
        val secondEntering = cardTop(SECOND_BOOK.id)

        // The first item leads the second through the same staircase.
        mainClock.advanceTimeBy(MID_STAGGER_MILLIS)
        mainClock.advanceTimeByFrame()
        val firstTravel = firstEntering - cardTop(FIRST_BOOK.id)
        val secondTravel = secondEntering - cardTop(SECOND_BOOK.id)
        assertTrue(firstTravel > secondTravel, "the first card leads: $firstTravel vs $secondTravel")

        mainClock.advanceTimeBy(SETTLED_MILLIS)
        mainClock.advanceTimeByFrame()
        val settled = cardTop(FIRST_BOOK.id)
        assertTrue(settled < firstEntering, "a card enters from below: $firstEntering then $settled")

        // A refresh — a new state with a narrowing query — must leave the timeline
        // where it is, not start the entrance again.
        state = state.copy(query = FIRST_BOOK.title)
        mainClock.advanceTimeByFrame()
        assertEquals(settled, cardTop(FIRST_BOOK.id))
    }

    @Test
    fun reducedMotionShowsTheShelfAtRestOnTheFirstFrame() = runComposeUiTest {
        mainClock.autoAdvance = false
        setContent { Library(unreadShelf(), reduceMotion = true) }
        mainClock.advanceTimeByFrame()

        val first = cardTop(FIRST_BOOK.id)
        mainClock.advanceTimeBy(SETTLED_MILLIS)
        mainClock.advanceTimeByFrame()

        assertEquals(first, cardTop(FIRST_BOOK.id), "nothing travels under reduced motion")
    }

    private fun unreadShelf(): LibraryUiState =
        LibraryUiState(listing = LibraryListing(others = listOf(FIRST_BOOK, SECOND_BOOK)))

    private fun ComposeUiTest.cardTop(bookId: String) = onNodeWithTag(libraryRowTag(bookId)).getBoundsInRoot().top

    @Composable
    private fun Library(state: LibraryUiState, reduceMotion: Boolean) {
        CompositionLocalProvider(LocalReduceMotion provides reduceMotion) {
            MaterialTheme {
                LibraryScreen(
                    state = state,
                    actions = LibraryActions(),
                    modifier = Modifier.size(width = 360.dp, height = 640.dp),
                )
            }
        }
    }
}
