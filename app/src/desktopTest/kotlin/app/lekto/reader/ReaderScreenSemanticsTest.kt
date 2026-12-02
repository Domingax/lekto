package app.lekto.reader

import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import app.lekto.core.MasteryLevel
import app.lekto.core.MasteryLookup
import app.lekto.core.reading.ReadingPreferences
import app.lekto.core.text.BlockKind
import app.lekto.core.text.TextBlock
import app.lekto.core.text.TextRun
import app.lekto.core.vocabulary.BookWords
import app.lekto.testkit.WhitespaceTextSegmenter
import app.lekto.theme.LektoMotion
import app.lekto.theme.LocalReduceMotion
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The reader screen's behaviour through semantics and injected gestures: it
 * renders the sample chapter, page navigation works in both directions (the two
 * chevrons and the horizontal swipe), a tap that misses a word does nothing, and
 * it opens at a saved position (issue #16, issue #243). A phone-sized viewport is
 * forced so the sample spans several pages deterministically and the chrome fits.
 */
@OptIn(ExperimentalTestApi::class)
@Suppress("MagicNumber", "TooManyFunctions") // The gesture coordinates, and one test per behaviour the reader owns.
class ReaderScreenSemanticsTest {

    private val renderer = ReaderRenderer(
        segmenter = WhitespaceTextSegmenter(),
        mastery = MasteryLookup { MasteryLevel.KNOWN },
    )

    private companion object {
        /** The back arrow, the **Aa** control and the two page chevrons: the screen's own controls. */
        const val CHROME_BUTTONS = 4

        /** A sheet covering the page's foot, in the pixels the reader measures its lift against. */
        const val LONG_LOOKUP_HEIGHT_PX = 500

        /** A sheet over the page's foot that a word on the first line already clears. */
        const val SHORT_LOOKUP_HEIGHT_PX = 420

        /** When the lift is sampled inside its entrance, to prove it travels rather than jumps. */
        const val LIFT_SAMPLE_MILLIS = 100L

        /** One short line, so the page has blank space below it for a centre tap. */
        val SHORT_CHAPTER = ReaderText(
            title = "Short",
            language = "en",
            blocks = listOf(TextBlock(BlockKind.PARAGRAPH, listOf(TextRun("Hello.")))),
        )
    }

    @Test
    fun rendersWordsOnTheFirstPage() = runComposeUiTest {
        setContent { Reader(renderer) }

        onNodeWithText("On the quiet evening", substring = true).assertIsDisplayed()
    }

    @Test
    fun aTapOnAWordAsksForThatWordLookup() = runComposeUiTest {
        var tapped: WordTap? = null
        setContent { Reader(renderer, onWordTap = { tap -> tapped = tap }) }

        // Words carry no link of their own (ADR-0007): the page hit-tests the tap
        // against its tokens, so a tap anywhere on a word finds it.
        onNodeWithTag(READER_PAGE_TAG).performTouchInput { click(firstWordTapPoint()) }

        val word = assertNotNull(tapped, "a tap on a word must ask for its lookup")
        assertEquals("The", word.token.surface)
        assertNotNull(word.contextSentence, "the tap carries the sentence it was found in")
    }

    /**
     * The word's state layer (issue #338; docs/design.md §2.3): a finger down on a
     * word draws the press ink and its ring behind the text, and the page does not
     * pay for it with a layout pass. The rects and the page index are read before
     * and after the down, so a repagination would fail this test.
     */
    @Test
    fun aDownOnAWordPaintsItsStateLayerWithoutMovingTheText() = runComposeUiTest {
        var tapped: WordTap? = null
        setContent { Reader(renderer, onWordTap = { tap -> tapped = tap }) }
        onNodeWithText("On the quiet evening", substring = true).assertIsDisplayed()
        val linesBefore = textLineBounds()
        val textBefore = onNodeWithTag(READER_PAGE_TEXT_TAG).fetchSemanticsNode().boundsInRoot
        val progressBefore = progressPercent()

        onNodeWithTag(READER_PAGE_TAG).performTouchInput { down(firstWordTapPoint()) }
        waitForIdle()

        onNodeWithTag(READER_WORD_PRESS_TAG).assertExists("the touched word answers with its state layer")
        assertEquals(linesBefore, textLineBounds(), "the state layer must not re-annotate or repaginate the page")
        assertEquals(textBefore, onNodeWithTag(READER_PAGE_TEXT_TAG).fetchSemanticsNode().boundsInRoot)
        assertEquals(progressBefore, progressPercent(), "the page index does not change under the finger")

        onNodeWithTag(READER_PAGE_TAG).performTouchInput { up() }
        waitForIdle()

        onNodeWithTag(READER_WORD_PRESS_TAG).assertDoesNotExist()
        val word = assertNotNull(tapped, "the same tap still opens its lookup")
        assertEquals("The", word.token.surface, "the same word is opened")
    }

    /**
     * A drag is not a press (issue #338): the moment the finger moves past touch
     * slop the state layer goes, no lookup opens, and the page does not turn. A
     * later swipe turns the page and leaves no wash behind.
     */
    @Test
    fun aDragPastTouchSlopTakesTheWashAwayAndTurnsNoPage() = runComposeUiTest {
        var tapped: WordTap? = null
        setContent { Reader(renderer, onWordTap = { tap -> tapped = tap }) }
        val start = firstWordTapPoint()

        onNodeWithTag(READER_PAGE_TAG).performTouchInput { down(start) }
        waitForIdle()
        onNodeWithTag(READER_WORD_PRESS_TAG).assertExists()

        onNodeWithTag(READER_PAGE_TAG).performTouchInput { moveTo(start + Offset(0f, 120f)) }
        waitForIdle()
        onNodeWithTag(READER_WORD_PRESS_TAG).assertDoesNotExist()

        onNodeWithTag(READER_PAGE_TAG).performTouchInput { up() }
        waitForIdle()
        assertNull(tapped, "a drag is not a tap")
        assertEquals(0, progressPercent(), "a vertical drag turns no page")

        onNodeWithTag(READER_PAGE_TAG).performTouchInput { swipeLeft() }
        waitForIdle()
        assertTrue(progressPercent() > 0, "the swipe still turns the page")
        onNodeWithTag(READER_WORD_PRESS_TAG).assertDoesNotExist()
    }

    @Test
    fun aTapThatMissesAWordPaintsNoStateLayer() = runComposeUiTest {
        setContent { Reader(renderer, chapter = SHORT_CHAPTER) }

        onNodeWithTag(READER_PAGE_TAG).performTouchInput { down(center) }
        waitForIdle()

        onNodeWithTag(READER_WORD_PRESS_TAG).assertDoesNotExist()
        onNodeWithTag(READER_PAGE_TAG).performTouchInput { up() }
    }

    /**
     * Reduced motion keeps the ink as a still tint — the press answer is feedback,
     * not movement (docs/design.md §8, §9).
     */
    @Test
    fun reducedMotionStillPaintsTheWordAsAStillTint() = runComposeUiTest {
        setContent {
            CompositionLocalProvider(LocalReduceMotion provides true) {
                Reader(renderer)
            }
        }
        val start = firstWordTapPoint()

        onNodeWithTag(READER_PAGE_TAG).performTouchInput { down(start) }
        waitForIdle()

        onNodeWithTag(READER_WORD_PRESS_TAG).assertExists("the ink stays as a still tint under the finger")
        onNodeWithTag(READER_PAGE_TAG).performTouchInput { up() }
        waitForIdle()
        onNodeWithTag(READER_WORD_PRESS_TAG).assertDoesNotExist()
    }

    /**
     * The reader's two bands (docs/design.md §7.2): the back arrow, the book's
     * title and the **Aa** control above; the two chevrons and the position below.
     * The chevrons are controls, disabled at a bound except the next one on the
     * last page, which raises the end of the book.
     */
    @Test
    fun theBandsCarryTheBackTitleAaAndThePosition() = runComposeUiTest {
        setContent { Reader(renderer) }

        onNodeWithTag(READER_BACK_TAG).assertIsDisplayed()
        onNodeWithTag(READER_TITLE_TAG).assertTextEquals(SampleChapter.chapter.title)
        onNodeWithTag(READING_PREFERENCES_TAG).assertIsDisplayed()
        assertEquals(0, progressPercent())
        onNodeWithTag(READER_PREVIOUS_PAGE_TAG).assertIsDisplayed().assertIsNotEnabled()
        onNodeWithTag(READER_NEXT_PAGE_TAG).assertIsDisplayed().assertIsEnabled()

        onNodeWithTag(READER_NEXT_PAGE_TAG).performClick()
        assertTrue(progressPercent() > 0, "page two is further through the book than page one")

        onNodeWithTag(READER_PREVIOUS_PAGE_TAG).performClick()
        assertEquals(0, progressPercent())
    }

    /**
     * The page carries the two turns as accessibility actions beside the two
     * chevrons, so a screen-reader or switch user has a way through the book
     * without hunting for the bottom band.
     */
    @Test
    fun thePageOffersTheTwoPageTurnsToAScreenReader() = runComposeUiTest {
        setContent { Reader(renderer) }

        val actions = onNodeWithText("On the quiet evening", substring = true)
            .fetchSemanticsNode()
            .config[SemanticsActions.CustomActions]

        assertEquals(listOf("Previous page", "Next page"), actions.map { action -> action.label })
    }

    @Test
    fun aLeftwardSwipeTurnsThePageAndARightwardOneTurnsItBack() = runComposeUiTest {
        setContent { Reader(renderer) }
        assertEquals(0, progressPercent())

        onNodeWithTag(READER_PAGE_TAG).performTouchInput { swipeLeft() }
        val second = progressPercent()
        assertTrue(second > 0, "a leftward swipe turns forward")

        onNodeWithTag(READER_PAGE_TAG).performTouchInput { swipeRight() }
        assertEquals(0, progressPercent())
    }

    @Test
    fun aTapThatMissesAWordChangesNothing() = runComposeUiTest {
        setContent { Reader(renderer, chapter = SHORT_CHAPTER) }
        assertEquals(0, progressPercent())
        onNodeWithTag(READER_POSITION_TAG).assertIsDisplayed()

        // The short chapter leaves the middle of the page free of glyphs. A tap
        // there used to recede the chrome or turn the page; now it does nothing.
        onNodeWithTag(READER_PAGE_TAG).performTouchInput { click(center) }

        assertEquals(0, progressPercent())
        onNodeWithTag(READER_POSITION_TAG).assertIsDisplayed()
        onNodeWithTag(READER_BACK_TAG).assertIsDisplayed()
    }

    @Test
    fun aSwipeIsIgnoredWhileTheTextPanelIsOpen() = runComposeUiTest {
        setContent { Reader(renderer) }
        onNodeWithTag(READING_PREFERENCES_TAG).performClick()
        val before = progressPercent()

        onNodeWithTag(READER_PAGE_TAG).performTouchInput { swipeLeft() }

        assertEquals(before, progressPercent(), "the page scrim owns the surface while the panel is open")
    }

    @Test
    fun aSwipeIsHorizontalAndCoversEnoughOfThePage() {
        val width = 400f
        assertEquals(PageSwipe.NEXT, pageSwipe(dx = -120f, dy = 8f, width = width))
        assertEquals(PageSwipe.PREVIOUS, pageSwipe(dx = 120f, dy = 8f, width = width))
        assertNull(pageSwipe(dx = -40f, dy = 8f, width = width), "a drag too short for a page turn")
        assertNull(pageSwipe(dx = -120f, dy = 200f, width = width), "a drag mostly down the page")
    }

    @Test
    fun opensAtTheSavedPosition() = runComposeUiTest {
        // A position at the far end of the text must open on the last page, not
        // the first: a resumed session is exactly where the user left it.
        setContent { Reader(renderer, initialOffset = Int.MAX_VALUE) }

        assertTrue(progressPercent() >= 90, "a session saved at the end opens near the end")
        onNodeWithTag(READER_POSITION_TAG).assertIsDisplayed()
        onNodeWithTag(READER_PREVIOUS_PAGE_TAG).assertIsEnabled()
        // The last page still offers a next action: it raises the end of the book.
        onNodeWithTag(READER_NEXT_PAGE_TAG).assertIsEnabled()
    }

    @Test
    fun reachingTheLastPageDoesNotOpenTheEndState() = runComposeUiTest {
        setContent { Reader(renderer, initialOffset = Int.MAX_VALUE) }

        onNodeWithTag(READER_END_PANEL_TAG).assertDoesNotExist()
    }

    @Test
    fun nextOnTheLastPageOpensTheEndState() = runComposeUiTest {
        setContent { Reader(renderer, initialOffset = Int.MAX_VALUE) }
        onNodeWithTag(READER_NEXT_PAGE_TAG).assertIsEnabled()

        onNodeWithTag(READER_NEXT_PAGE_TAG).performClick()

        onNodeWithTag(READER_END_PANEL_TAG).assertIsDisplayed()
        onNodeWithText("THE END").assertIsDisplayed()
        onNodeWithText(SampleChapter.chapter.title).assertIsDisplayed()
        onNodeWithTag(READER_MARK_FINISHED_TAG).assertIsDisplayed()
        onNodeWithTag(READER_BACK_TO_LIBRARY_TAG).assertIsDisplayed()
        // The state replaces the reader's chrome with its own panel.
        onNodeWithTag(READER_POSITION_TAG).assertDoesNotExist()
        onNodeWithTag(READER_BACK_TAG).assertDoesNotExist()
    }

    @Test
    fun markingFinishedKeepsThePanelOpenAndUndoFlipsItBack() = runComposeUiTest {
        var marked = 0
        var undone = 0
        setContent {
            Reader(
                renderer,
                initialOffset = Int.MAX_VALUE,
                onMarkFinished = { marked++ },
                onMarkUnfinished = { undone++ },
            )
        }
        openEndState()

        onNodeWithTag(READER_MARK_FINISHED_TAG).performClick()

        assertEquals(1, marked)
        onNodeWithTag(READER_END_PANEL_TAG).assertIsDisplayed()
        onNodeWithText("Finished").assertIsDisplayed()
        onNodeWithTag(READER_BACK_TO_LIBRARY_TAG).assertIsDisplayed()
        onNodeWithTag(READER_MARK_UNFINISHED_TAG).assertIsDisplayed()
        onNodeWithTag(READER_MARK_FINISHED_TAG).assertDoesNotExist()

        onNodeWithTag(READER_MARK_UNFINISHED_TAG).performClick()

        assertEquals(1, undone)
        onNodeWithTag(READER_MARK_FINISHED_TAG).assertIsDisplayed()
        onNodeWithTag(READER_MARK_UNFINISHED_TAG).assertDoesNotExist()
    }

    @Test
    fun aFinishedSessionOpensTheEndStateAlreadyMarked() = runComposeUiTest {
        setContent { Reader(renderer, initialOffset = Int.MAX_VALUE, initiallyFinished = true) }
        openEndState()

        onNodeWithText("Finished").assertIsDisplayed()
        onNodeWithTag(READER_MARK_UNFINISHED_TAG).assertIsDisplayed()
    }

    @Test
    fun markingFinishedNeverMovesThePosition() = runComposeUiTest {
        val reported = mutableListOf<Int>()
        setContent {
            Reader(
                renderer,
                initialOffset = Int.MAX_VALUE,
                onPositionChange = { offset -> reported += offset },
                onMarkFinished = {},
            )
        }
        openEndState()

        onNodeWithTag(READER_MARK_FINISHED_TAG).performClick()

        assertTrue(reported.isEmpty(), "declaring finished is not a page turn: $reported")
    }

    @Test
    fun backToLibraryLeavesTheReader() = runComposeUiTest {
        var left = false
        setContent { Reader(renderer, initialOffset = Int.MAX_VALUE, onBack = { left = true }) }
        openEndState()

        onNodeWithTag(READER_BACK_TO_LIBRARY_TAG).performClick()

        assertTrue(left, "Back to Library leaves for the Library")
    }

    @Test
    fun theEndStateReportsTheWordsTheBookGaveAndHowManyAreKnown() = runComposeUiTest {
        // The book's two true numbers, read from the vocabulary: how many words
        // it gave the reader, and how many of those are known (issue #280).
        setContent { Reader(renderer, initialOffset = Int.MAX_VALUE, bookWords = BookWords(total = 18, known = 5)) }
        openEndState()

        onNodeWithText("18 words from this book").assertIsDisplayed()
        onNodeWithText("5 now known").assertIsDisplayed()
        onNodeWithTag(READER_SEE_WORDS_TAG).assertIsDisplayed()
    }

    @Test
    fun theEndStateCountsOneWordInTheSingular() = runComposeUiTest {
        setContent { Reader(renderer, initialOffset = Int.MAX_VALUE, bookWords = BookWords(total = 1, known = 1)) }
        openEndState()

        onNodeWithText("1 word from this book").assertIsDisplayed()
        onNodeWithText("1 now known").assertIsDisplayed()
    }

    @Test
    fun aBookWithNoSavedWordDrawsNoWordsLine() = runComposeUiTest {
        // A book that gave the reader no word says nothing — never `0 words` —
        // and offers no way into an empty list (issue #280).
        setContent { Reader(renderer, initialOffset = Int.MAX_VALUE, bookWords = BookWords(total = 0, known = 0)) }
        openEndState()

        onNodeWithText("words from this book", substring = true).assertDoesNotExist()
        onNodeWithText("now known", substring = true).assertDoesNotExist()
        onNodeWithTag(READER_SEE_WORDS_TAG).assertDoesNotExist()
    }

    @Test
    fun seeTheWordsAsksToOpenTheVocabulary() = runComposeUiTest {
        var opened = false
        setContent {
            Reader(
                renderer,
                initialOffset = Int.MAX_VALUE,
                bookWords = BookWords(total = 2, known = 1),
                onSeeWords = { opened = true },
            )
        }
        openEndState()

        onNodeWithTag(READER_SEE_WORDS_TAG).performClick()

        assertTrue(opened, "the text action opens the book's words")
    }

    @Test
    fun aPageTurnReportsItsPosition() = runComposeUiTest {
        var reported = -1
        setContent { Reader(renderer, onPositionChange = { offset -> reported = offset }) }
        onNodeWithTag(READER_POSITION_TAG).assertIsDisplayed()

        onNodeWithTag(READER_NEXT_PAGE_TAG).performClick()

        assertTrue(reported > 0, "turning to page two must report a non-zero character offset")
    }

    /**
     * A page is a still sheet (docs/design.md §8; ADR-0058): the next page is
     * drawn in its final frame, so the first frame after a turn is the settled
     * frame. The old slide-and-fade would have drawn the entering page away from
     * its place and at zero alpha here.
     */
    @Test
    fun aPageTurnIsDrawnAtRestOnItsFirstFrame() = runComposeUiTest {
        setContent { Reader(renderer) }
        onNodeWithText("On the quiet evening", substring = true).assertIsDisplayed()

        mainClock.autoAdvance = false
        onNodeWithTag(READER_NEXT_PAGE_TAG).performClick()
        mainClock.advanceTimeByFrame()
        val first = onNodeWithTag(READER_PAGE_TAG).captureToImage()

        mainClock.advanceTimeBy(1_000)
        val settled = onNodeWithTag(READER_PAGE_TAG).captureToImage()

        assertTrue(first.samePixelsAs(settled), "a page turn draws its page at rest: no slide, no fade")
    }

    @Test
    fun selectingAPhraseByLongPressDragReportsIt() = runComposeUiTest {
        var selected: PhraseSelection? = null
        setContent { Reader(renderer, onPhraseSelected = { chosen -> selected = chosen }) }

        onNodeWithText("On the quiet evening", substring = true).assertIsDisplayed()
        val start = firstWordTapPoint()
        onNodeWithTag(READER_PAGE_TAG).performTouchInput {
            down(start)
            advanceEventTime(1000)
            moveTo(Offset(start.x + 160f, start.y))
            up()
        }

        val phrase = assertNotNull(selected, "a long-press drag must select a phrase")
        val chapter = SampleChapter.chapter.blocks.joinToString("\n\n") { block -> block.text }
        assertTrue(phrase.text.contains(" "), "a drag across the line must select more than one word: ${phrase.text}")
        assertTrue(chapter.contains(phrase.text), "the phrase must come from the chapter: ${phrase.text}")
    }

    @Test
    fun aLongLookupLiftsThePageOverItsEntranceWithoutRepaginating() = runComposeUiTest {
        var selected by mutableStateOf<IntRange?>(null)
        var overlay by mutableStateOf(0)
        setContent { Reader(renderer, selectedRange = selected, overlayHeightPx = overlay) }
        onNodeWithText("On the quiet evening", substring = true).assertIsDisplayed()
        val wordsBefore = pageWords()
        val progressBefore = progressPercent()
        val before = onNodeWithTag(READER_PAGE_TEXT_TAG).getUnclippedBoundsInRoot()

        // The last line's first word is under the sheet, so lifting the page is
        // the only way to keep it in view (docs/design.md §7.2).
        selected = wordRangeOnPage(lastLine = lastLineOfPage())
        overlay = LONG_LOOKUP_HEIGHT_PX
        mainClock.autoAdvance = false
        waitForIdle()
        mainClock.advanceTimeByFrame()
        mainClock.advanceTimeBy(LIFT_SAMPLE_MILLIS)
        val during = onNodeWithTag(READER_PAGE_TEXT_TAG).getUnclippedBoundsInRoot()
        mainClock.advanceTimeBy(LektoMotion.SheetIn.durationMillis.toLong() - LIFT_SAMPLE_MILLIS)
        mainClock.advanceTimeByFrame()
        val after = onNodeWithTag(READER_PAGE_TEXT_TAG).getUnclippedBoundsInRoot()

        assertTrue(during.top.value < before.top.value, "the page must start lifting, not jump")
        assertTrue(after.top.value < during.top.value, "the lift must finish over its entrance")
        assertEquals(wordsBefore, pageWords(), "the lifted page must keep its words")
        assertEquals(progressBefore, progressPercent(), "the lifted page must keep its Reading progress")
    }

    @Test
    fun aShortLookupDoesNotMoveThePage() = runComposeUiTest {
        var selected by mutableStateOf<IntRange?>(null)
        var overlay by mutableStateOf(0)
        setContent { Reader(renderer, selectedRange = selected, overlayHeightPx = overlay) }
        onNodeWithText("On the quiet evening", substring = true).assertIsDisplayed()
        val before = onNodeWithTag(READER_PAGE_TEXT_TAG).getUnclippedBoundsInRoot()

        // A word on the first line already clears a sheet that covers the page's
        // foot: the page does not move for it.
        selected = wordRangeOnPage(lastLine = 0)
        overlay = SHORT_LOOKUP_HEIGHT_PX
        waitForIdle()
        mainClock.advanceTimeBy(LektoMotion.SheetIn.durationMillis.toLong())
        mainClock.advanceTimeByFrame()

        assertEquals(before.top.value, onNodeWithTag(READER_PAGE_TEXT_TAG).getUnclippedBoundsInRoot().top.value, 1f)
    }

    @Composable
    @Suppress("LongParameterList") // The reader's inputs are the test's knobs; a bundle would only hide them.
    private fun Reader(
        renderer: ReaderRenderer,
        chapter: ReaderText = SampleChapter.chapter,
        initialOffset: Int = 0,
        initiallyFinished: Boolean = false,
        bookWords: BookWords? = null,
        selectedRange: IntRange? = null,
        overlayHeightPx: Int = 0,
        onBack: () -> Unit = {},
        onPositionChange: (Int) -> Unit = {},
        onWordTap: (WordTap) -> Unit = {},
        onPhraseSelected: (PhraseSelection) -> Unit = {},
        onMarkFinished: () -> Unit = {},
        onMarkUnfinished: () -> Unit = {},
        onSeeWords: () -> Unit = {},
    ) {
        MaterialTheme {
            ReaderScreen(
                document = ReaderDocument(chapter, renderer, initialOffset, selectedRange = selectedRange),
                modifier = Modifier.size(width = 360.dp, height = 640.dp),
                actions = ReaderActions(
                    onWordTap = onWordTap,
                    onPhraseSelected = onPhraseSelected,
                    onBack = onBack,
                    onPositionChange = onPositionChange,
                    onMarkFinished = onMarkFinished,
                    onMarkUnfinished = onMarkUnfinished,
                    onSeeWords = onSeeWords,
                ),
                overlayHeightPx = overlayHeightPx,
                initiallyFinished = initiallyFinished,
                bookWords = bookWords,
            )
        }
    }

    /** Raises the end state from the last page, the only way it opens. */
    private fun ComposeUiTest.openEndState() {
        onNodeWithTag(READER_NEXT_PAGE_TAG).performClick()
        onNodeWithTag(READER_END_PANEL_TAG).assertIsDisplayed()
    }
}

/** The page's last line index, so a lift test can pick a word under a sheet that
 * covers the foot of the page.
 */
@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.lastLineOfPage(): Int {
    val layout = textLayout()
    return (layout.lineCount - 1 downTo 0).first { line ->
        layout.getLineEnd(line) > layout.getLineStart(line)
    }
}

/** The words the page shows, so a lift cannot pass by repaginating it. */
@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.pageWords(): String = onNodeWithTag(READER_PAGE_TEXT_TAG).fetchSemanticsNode()
    .config[SemanticsProperties.Text]
    .joinToString(" ") { line -> line.text }

/**
 * The chapter range of the first word on [lastLine] of the page. The page's text
 * is a slice of the chapter's built text, so the slice's index names the page's
 * start and the word's local index becomes a chapter offset.
 */
@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.wordRangeOnPage(lastLine: Int): IntRange {
    val layout = textLayout()
    val shown = onNodeWithTag(READER_PAGE_TEXT_TAG).fetchSemanticsNode()
        .config[SemanticsProperties.Text]
        .joinToString("") { line -> line.text }
    val lineStart = layout.getLineStart(lastLine)
    val first = (lineStart until layout.getLineEnd(lastLine)).firstOrNull { index -> !shown[index].isWhitespace() }
    val word = layout.getWordBoundary(first ?: lineStart)
    val chapter = buildChapterText(
        SampleChapter.chapter,
        ReaderStyles.of(ReadingPreferences.DEFAULT, MasteryPalette.Light),
    ).text
    val pageStart = chapter.indexOf(shown)
    check(pageStart >= 0) { "the page's text is not a slice of the chapter" }
    return (pageStart + word.start)..(pageStart + word.end)
}

/** The page's measured text layout, through the semantics action the reader exposes. */
@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.textLayout(): TextLayoutResult {
    val results = mutableListOf<TextLayoutResult>()
    onNodeWithTag(READER_PAGE_TEXT_TAG).fetchSemanticsNode()
        .config[SemanticsActions.GetTextLayoutResult]
        .action
        ?.invoke(results)
    return results.firstOrNull() ?: error("the page's text has not been laid out")
}

/** The **Reading progress** the position line shows, as a whole percentage. */
@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.progressPercent(): Int {
    val text = onNodeWithTag(READER_POSITION_TAG).fetchSemanticsNode()
        .config[SemanticsProperties.Text]
        .joinToString(" ") { line -> line.text }
    return Regex("(\\d+)\\s*%").find(text)?.groupValues?.get(1)?.toIntOrNull()
        ?: error("no percentage in the position: $text")
}

/**
 * The first word's centre, in the reader page's coordinates: a few points inside
 * the text's first line, which starts with the first word.
 */
@OptIn(ExperimentalTestApi::class)
@Suppress("MagicNumber") // A few points into the text's first line.
private fun ComposeUiTest.firstWordTapPoint(): Offset {
    val page = onNodeWithTag(READER_PAGE_TAG).fetchSemanticsNode().boundsInRoot
    val text = onNodeWithTag(READER_PAGE_TEXT_TAG).fetchSemanticsNode().boundsInRoot
    return Offset(text.left - page.left + 8f, text.top - page.top + 8f)
}

/** Whether two captures are the same drawing, pixel for pixel. */
private fun ImageBitmap.samePixelsAs(other: ImageBitmap): Boolean {
    if (width != other.width || height != other.height) return false
    val first = toPixelMap()
    val second = other.toPixelMap()
    return (0 until width).all { x ->
        (0 until height).all { y -> first[x, y] == second[x, y] }
    }
}

/** Every line's bounds in the page's own text, so a test can prove the layout did not move. */
@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.textLineBounds(): List<Rect> {
    val results = mutableListOf<TextLayoutResult>()
    onNodeWithTag(READER_PAGE_TEXT_TAG).fetchSemanticsNode()
        .config[SemanticsActions.GetTextLayoutResult]
        .action
        ?.invoke(results)
    val layout = results.firstOrNull() ?: error("the page's text has not been laid out")
    return (0 until layout.lineCount).map { line ->
        Rect(
            left = layout.getLineLeft(line),
            top = layout.getLineTop(line),
            right = layout.getLineRight(line),
            bottom = layout.getLineBottom(line),
        )
    }
}
