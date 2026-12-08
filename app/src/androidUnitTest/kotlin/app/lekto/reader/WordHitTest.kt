package app.lekto.reader

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import app.lekto.core.MasteryLevel
import app.lekto.core.MasteryLookup
import app.lekto.core.reading.ReadingPreferences
import app.lekto.core.text.BlockKind
import app.lekto.core.text.TextBlock
import app.lekto.core.text.TextRun
import app.lekto.core.text.WordToken
import app.lekto.testkit.WhitespaceTextSegmenter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The page's hit-test (ADR-0007, issue #251) must answer with the word the
 * finger is **on**, not the nearest text cursor: a tap in the whitespace after a
 * word used to open the next word, and a tap on a word's right edge used to miss
 * it, because both were resolved through `getOffsetForPosition`.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h640dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WordHitTest {

    private val styles: ReaderStyles = ReaderStyles.of(ReadingPreferences.DEFAULT, MasteryPalette.Light)
    private val chapter = ReaderText(
        title = "Hit test",
        language = "en",
        blocks = listOf(
            TextBlock(
                BlockKind.PARAGRAPH,
                listOf(
                    TextRun(
                        "On the quiet evening the keeper lit the lantern and waited for the boats " +
                            "while the harbour slept under a pale and patient moon.",
                    ),
                ),
            ),
        ),
    )

    private val page: Page = page()

    @Test
    fun aTapInTheGapAfterAWordOpensNoWord() {
        val (word, next) = page.pair()
        val gapStart = page.layout.getBoundingBox(word.end - 1).right
        val gapEnd = page.layout.getBoundingBox(next.start).left
        assertTrue("the fixture must leave a gap between its words", gapEnd > gapStart)
        val x = gapStart + (gapEnd - gapStart) * 3f / 4f

        val hit = page.wordAt(x)

        assertNull("a tap between two words is not a tap on the next word", hit)
    }

    @Test
    fun aTapOnAWordsRightEdgeOpensThatWord() {
        val word = page.pair().first
        val x = page.layout.getBoundingBox(word.end - 1).right - 1f

        val hit = page.wordAt(x)

        assertEquals("a tap on the word's own glyphs opens it", word, hit)
    }

    /**
     * The reported bug: on a justified line the page draws each word further
     * right than its layout box, by the extra space before it, so the drawn right
     * side of a word used to fall in the box of the word after it.
     */
    @Test
    fun aTapOnAWordsDrawnRightSideOpensThatWordNotTheNextOne() {
        val word = page.lastWordBeforeALineBreak() ?: return

        val hit = page.wordAt(page.drawnRightEdge(word) - 1f)

        assertEquals("the drawn right side of a word still belongs to it", word, hit)
    }

    private fun page(): Page {
        val density = Density(RuntimeEnvironment.getApplication().resources.displayMetrics.density)
        val width = RuntimeEnvironment.getApplication().resources.displayMetrics.widthPixels
        val marginPx = with(density) { styles.horizontalMargin.roundToPx() }
        val text: AnnotatedString = buildChapterText(chapter, styles)
        val layout: TextLayoutResult = TextMeasurer(
            defaultFontFamilyResolver = createFontFamilyResolver(RuntimeEnvironment.getApplication()),
            defaultDensity = density,
            defaultLayoutDirection = LayoutDirection.Ltr,
        ).measure(text, style = styles.body, constraints = Constraints(maxWidth = width - 2 * marginPx))
        val tokens = buildReaderTokens(
            chapter,
            ReaderRenderer(WhitespaceTextSegmenter(), MasteryLookup { MasteryLevel.KNOWN }),
            styles,
        )
        return Page(layout, tokens.words, marginPx)
    }

    private class Page(val layout: TextLayoutResult, val words: List<WordToken>, val marginPx: Int) {
        fun pair(): Pair<WordToken, WordToken> = words.withIndex()
            .firstOrNull { (index, word) ->
                val next = words.getOrNull(index + 1)
                next != null && layout.getLineForOffset(next.start) == layout.getLineForOffset(word.start)
            }
            ?.let { (index, word) -> word to words[index + 1] }
            ?: error("the fixture must have two words on one line")

        /**
         * The last word before a line break on the page's first line whose drawn
         * box reaches into the next word's layout box, or `null` on a platform
         * that places justified words at their layout positions.
         */
        fun lastWordBeforeALineBreak(): WordToken? {
            val line = layout.getLineForOffset(words.first().start)
            return words.withIndex().lastOrNull { (index, word) ->
                val next = words.getOrNull(index + 1)
                next != null &&
                    layout.getLineForOffset(word.start) == line &&
                    layout.getLineForOffset(next.start) == line &&
                    shiftBefore(word) > 0f &&
                    drawnRightEdge(word) > layout.getBoundingBox(next.start).left
            }?.value
        }

        /** [word]'s right edge where the page draws it, past the layout's own box. */
        fun drawnRightEdge(word: WordToken): Float = layout.getBoundingBox(word.end - 1).right + shiftBefore(word)

        /**
         * The horizontal shift justification adds before [word], computed here
         * from the line's spare width rather than through the reader's own helper,
         * so the test witnesses the mapping rather than trusting it.
         */
        @Suppress("ReturnCount") // Each miss returns before the next step of the mapping.
        private fun shiftBefore(word: WordToken): Float {
            val line = layout.getLineForOffset(word.start)
            val start = layout.getLineStart(line)
            val end = layout.getLineEnd(line)
            val text = layout.layoutInput.text.text
            var lastContent = end - 1
            while (lastContent >= start && text[lastContent].isWhitespace()) lastContent--
            if (lastContent < start) return 0f
            val naturalRight = layout.getBoundingBox(lastContent).right
            val spaces = (start..lastContent).count { text[it].isWhitespace() }
            if (spaces == 0) return 0f
            val extra = (layout.getLineRight(line) - naturalRight) / spaces
            if (extra <= 0f) return 0f
            return extra * (start until minOf(word.start, end)).count { text[it].isWhitespace() }
        }

        fun wordAt(x: Float): WordToken? {
            val line = layout.getLineForOffset(words.first().start)
            val y = (layout.getLineTop(line) + layout.getLineBottom(line)) / 2f
            val index = wordIndexAt(Offset(x + marginPx, y), marginPx, words, layout)
            return index?.let { words[it] }
        }
    }
}
