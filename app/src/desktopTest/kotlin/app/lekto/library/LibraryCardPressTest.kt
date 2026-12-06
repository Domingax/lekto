package app.lekto.library

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import app.lekto.core.book.Book
import app.lekto.core.book.BookFormat
import app.lekto.core.book.BookOwner
import app.lekto.core.book.BookProgress
import app.lekto.core.book.LibraryRow
import app.lekto.core.book.ReadingState
import app.lekto.theme.LektoTheme
import app.lekto.theme.Light
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * The Library's two cards answer a press with the interaction layer's ink wash,
 * not only with the transient lift (issue #331; docs/design.md §8; ADR-0053).
 * `PressableGalleryTest` pins the primitive; this suite pins the cards' call to
 * it, because they were the pair that asked for the shadow alone and a reader saw
 * no answer at all.
 *
 * The wash is drawn in `Pressable`'s draw phase, under the caller's content, so it
 * tints the card's surface and must leave the cover's pixels untouched — the one
 * thing the change could plausibly break.
 *
 * Both samples are solid colour: the air the layout always leaves at the card's
 * bottom-trailing corner, and the middle of the plate. The press-in's 2.8 % scale
 * therefore cannot move a pixel's value; only the wash can. That is why this is a
 * measured image rather than a golden: it needs no committed baseline, and it
 * fails only when the press answer itself moves.
 */
@OptIn(ExperimentalTestApi::class)
@Suppress("TooManyFunctions") // One helper per measured patch; splitting them would hide the two samples.
class LibraryCardPressTest {

    @Test
    fun aPressedCardWashesItsSurfaceButNotItsCover() {
        val rest = cardPicture(pressed = false)
        val pressed = cardPicture(pressed = true)

        assertTrue(pressed.surface < rest.surface - WASH_FLOOR, "a pressed card washes its surface: $pressed vs $rest")
        assertTrue(
            abs(pressed.cover - rest.cover) < COVER_FLOOR,
            "the wash stays under the plate, not over the cover: $pressed vs $rest",
        )
    }

    @Test
    fun aPressedResumeBlockWashesItsSurfaceButNotItsCover() {
        val rest = blockPicture(pressed = false)
        val pressed = blockPicture(pressed = true)

        assertTrue(
            pressed.surface < rest.surface - WASH_FLOOR,
            "a pressed resume block washes its surface: $pressed vs $rest",
        )
        assertTrue(
            abs(pressed.cover - rest.cover) < COVER_FLOOR,
            "the wash stays under the block's cover: $pressed vs $rest",
        )
    }

    /** One card's answer: the luminance of its bare surface, and of its cover's middle. */
    private data class Picture(val surface: Float, val cover: Float)

    /** Renders the card at rest or with a finger down, and measures its two patches. */
    private fun cardPicture(pressed: Boolean): Picture {
        var picture: Picture? = null
        runComposeUiTest {
            setContent {
                LektoTheme(theme = Light) {
                    Box(Modifier.size(CARD_WIDTH, CARD_HEIGHT).background(Light.background)) {
                        BookCard(
                            row = LibraryRow(
                                book = book,
                                owner = BookOwner.Vault,
                                progress = BookProgress.Measured(PERCENT),
                                state = ReadingState.IN_PROGRESS,
                            ),
                            actions = BookCardActions(onOpen = {}, onDelete = {}),
                            modifier = Modifier.testTag(CARD_TAG),
                            covers = BookCoverLoader { COVER },
                        )
                    }
                }
            }
            val card = onNodeWithTag(CARD_TAG)
            awaitCover()
            mainClock.autoAdvance = false
            val cardBounds = card.getUnclippedBoundsInRoot()
            val coverBounds = onNodeWithTag(libraryCoverTag(book.id), useUnmergedTree = true).getUnclippedBoundsInRoot()
            if (pressed) pressBottomTrailingCorner()
            val image = card.captureToImage()
            val scale = image.width / (cardBounds.right - cardBounds.left).value
            picture = Picture(
                surface = image.average(surfacePatch(cardBounds).scaled(scale)),
                cover = image.average(coverBounds.localTo(cardBounds).insetBy(COVER_INSET).scaled(scale)),
            )
        }
        return picture ?: error("the card was not captured")
    }

    /** Renders the resume block at rest or with a finger down, and measures its two patches. */
    private fun blockPicture(pressed: Boolean): Picture {
        var picture: Picture? = null
        runComposeUiTest {
            setContent {
                LektoTheme(theme = Light) {
                    CompositionLocalProvider(LocalBookCovers provides BookCoverLoader { COVER }) {
                        Box(Modifier.size(CARD_WIDTH, BLOCK_HEIGHT).background(Light.background)) {
                            ResumeBlock(
                                row = LibraryRow(
                                    book = book,
                                    owner = BookOwner.Vault,
                                    progress = BookProgress.Measured(PERCENT),
                                    state = ReadingState.IN_PROGRESS,
                                ),
                                actions = BookCardActions(onOpen = {}, onDelete = {}),
                            )
                        }
                    }
                }
            }
            val root = onRoot()
            awaitCover()
            mainClock.autoAdvance = false
            val rootBounds = root.getUnclippedBoundsInRoot()
            val facts = onNodeWithTag(libraryResumeBlockTag(book.id), useUnmergedTree = true).getUnclippedBoundsInRoot()
            val coverBounds = onNodeWithTag(libraryCoverTag(book.id), useUnmergedTree = true).getUnclippedBoundsInRoot()
            if (pressed) pressBelowTheButton()
            val image = root.captureToImage()
            val scale = image.width / (rootBounds.right - rootBounds.left).value
            picture = Picture(
                surface = image.average(belowTheButton(facts, rootBounds).scaled(scale)),
                cover = image.average(coverBounds.localTo(rootBounds).insetBy(COVER_INSET).scaled(scale)),
            )
        }
        return picture ?: error("the block was not captured")
    }

    /** A cover decodes on a real dispatcher, so a pixel test waits for the plate to be art. */
    private fun ComposeUiTest.awaitCover() {
        waitUntil(timeoutMillis = COVER_TIMEOUT_MILLIS) {
            onAllNodesWithTag(libraryCoverTag(book.id), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
    }

    /** A finger on the card's bottom-trailing corner, where the surface sample sits. */
    private fun ComposeUiTest.pressBottomTrailingCorner() {
        onNodeWithTag(CARD_TAG).performTouchInput {
            down(Offset(width - CORNER_INSET.toPx(), height - CORNER_INSET.toPx()))
        }
        waitForIdle()
        mainClock.advanceTimeBy(PRESS_SAMPLE_MILLIS)
    }

    /** A finger under the block's facts, where the surface sample sits. */
    private fun ComposeUiTest.pressBelowTheButton() {
        val facts = onNodeWithTag(libraryResumeBlockTag(book.id), useUnmergedTree = true).getUnclippedBoundsInRoot()
        onRoot().performTouchInput {
            down(Offset(facts.left.toPx() + BLOCK_PRESS_INSET.toPx(), facts.bottom.toPx() + BLOCK_PRESS_INSET.toPx()))
        }
        waitForIdle()
        mainClock.advanceTimeBy(PRESS_SAMPLE_MILLIS)
    }

    /** The square at the card's bottom-trailing corner that no text, plate or chevron claims. */
    private fun surfacePatch(card: DpRect): Rect = Rect(
        left = (card.right - card.left).value - SURFACE_SAMPLE_OUTER.value,
        top = (card.bottom - card.top).value - SURFACE_SAMPLE_OUTER.value,
        right = (card.right - card.left).value - SURFACE_SAMPLE_INNER.value,
        bottom = (card.bottom - card.top).value - SURFACE_SAMPLE_INNER.value,
    )

    /** The band under the block's facts: the card's own bottom air, once the button ends. */
    private fun belowTheButton(facts: DpRect, root: DpRect): Rect = Rect(
        left = facts.left.value - root.left.value + BLOCK_SAMPLE_INNER.value,
        top = facts.bottom.value - root.top.value + BLOCK_SAMPLE_INNER.value,
        right = facts.left.value - root.left.value + BLOCK_SAMPLE_OUTER.value,
        bottom = facts.bottom.value - root.top.value + BLOCK_SAMPLE_OUTER.value,
    )

    private fun ImageBitmap.average(rect: Rect): Float {
        val pixels = toPixelMap()
        var total = 0f
        var count = 0
        for (y in rect.top.toInt() until rect.bottom.toInt()) {
            for (x in rect.left.toInt() until rect.right.toInt()) {
                total += pixels[x, y].luminance()
                count++
            }
        }
        check(count > 0) { "the sample sits inside the captured image: $rect" }
        return total / count
    }

    /** A node's bounds relative to the image that contains it, in the image's own pixels. */
    private fun DpRect.localTo(root: DpRect): Rect = Rect(
        left = left.value - root.left.value,
        top = top.value - root.top.value,
        right = right.value - root.left.value,
        bottom = bottom.value - root.top.value,
    )

    private fun Rect.insetBy(share: Float): Rect {
        val insetX = width * share
        val insetY = height * share
        return Rect(left + insetX, top + insetY, right - insetX, bottom - insetY)
    }

    private fun Rect.scaled(scale: Float): Rect = Rect(left * scale, top * scale, right * scale, bottom * scale)

    /** The book both cards carry: a cover, an author and a measured progress. */
    private val book = Book(
        id = "b1",
        title = "The Lantern Keeper",
        language = "en",
        format = BookFormat.EPUB,
        fileName = "lantern.epub",
        author = "Ada Lovelace",
    )

    private companion object {
        val CARD_WIDTH = 360.dp
        val CARD_HEIGHT = 160.dp
        val BLOCK_HEIGHT = 320.dp

        /** The moment the press sample reads: the press-in has landed and the wash is opening. */
        const val PRESS_SAMPLE_MILLIS = 90L

        /** A cover decodes off the main dispatcher, so the measurement waits for it. */
        const val COVER_TIMEOUT_MILLIS = 5_000L

        /** The whole percentage the cards carry, so the measured line and its rule are drawn. */
        const val PERCENT = 28

        /** The tag on the card under test, so the press and the capture land on the same node. */
        const val CARD_TAG = "press-card"

        /** How far inside the card's edge the finger lands, in the air the sample reads. */
        val CORNER_INSET = 20.dp

        /** The card's bottom-trailing air, clear of its plate, its text and its trailing slot. */
        val SURFACE_SAMPLE_OUTER = 24.dp
        val SURFACE_SAMPLE_INNER = 16.dp

        /** The band under the block's facts, inside the card's 16 dp bottom air. */
        val BLOCK_SAMPLE_INNER = 4.dp
        val BLOCK_SAMPLE_OUTER = 12.dp

        /** Where the finger lands in that band, so the sample is under the wash's origin. */
        val BLOCK_PRESS_INSET = 8.dp

        /** How far into the plate's own rectangle the cover sample reads, as a share of its side. */
        const val COVER_INSET = 0.25f

        /** A drop a pressed surface must show, and the wobble a cover may not show. */
        const val WASH_FLOOR = 0.005f
        const val COVER_FLOOR = 0.001f

        /** A solid stand-in for a cover: the golden lane's own trick, so no real art enters a pixel test. */
        val COVER: ImageBitmap = ImageBitmap(width = 56, height = 92).also { bitmap ->
            Canvas(bitmap).drawRect(
                Rect(0f, 0f, bitmap.width.toFloat(), bitmap.height.toFloat()),
                Paint().apply { color = Color(0xFF5C6B52) },
            )
        }
    }
}
