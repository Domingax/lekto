package app.lekto.reader

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import app.lekto.core.MasteryLevel
import app.lekto.core.MasteryLookup
import app.lekto.core.reading.ReadingFace
import app.lekto.core.reading.ReadingMargin
import app.lekto.core.reading.ReadingPreferences
import app.lekto.core.text.BlockKind
import app.lekto.core.text.TextBlock
import app.lekto.core.text.TextRun
import app.lekto.testkit.WhitespaceTextSegmenter
import app.lekto.theme.LektoMotion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The reader's **Aa** panel on a **simulated Android runtime** (ADR-0035): the
 * same-named twin of `app/desktopTest`'s `ReadingPreferencesPanelSemanticsTest`, so
 * the parity rule (issue #73) can see the two lanes together. Robolectric lays
 * glyphs out far more tightly than a device font, so the repagination case uses a
 * chapter long enough to span pages under its metrics.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h640dp") // `android-compileSdk`; Robolectric 4.16 supports API 36.
@Suppress("MagicNumber") // The five size steps and the viewport are the test's parameters.
class ReadingPreferencesPanelSemanticsTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val renderer = ReaderRenderer(
        segmenter = WhitespaceTextSegmenter(),
        mastery = MasteryLookup { MasteryLevel.KNOWN },
    )

    @Test
    fun thePanelShowsTheCurrentChoiceAndRaisesANewFace() {
        var changed: ReadingPreferences? = null
        compose.setContent {
            MaterialTheme {
                ReadingPreferencesPanel(
                    ReadingPreferences.DEFAULT,
                    onChange = { next -> changed = next },
                    onDismiss = {},
                )
            }
        }

        compose.onNodeWithTag(readerFaceTag(ReadingFace.SERIF)).assertIsSelected()
        compose.onNodeWithTag(readerFaceTag(ReadingFace.SANS_SERIF)).performClick()

        assertEquals(ReadingFace.SANS_SERIF, changed?.face)
    }

    @Test
    fun thePanelRaisesANewMargin() {
        var changed: ReadingPreferences? = null
        compose.setContent {
            MaterialTheme {
                ReadingPreferencesPanel(
                    ReadingPreferences.DEFAULT,
                    onChange = { next -> changed = next },
                    onDismiss = {},
                )
            }
        }

        compose.onNodeWithTag(readerMarginTag(ReadingMargin.COMFORTABLE)).assertIsSelected()
        compose.onNodeWithTag(readerMarginTag(ReadingMargin.WIDE)).performClick()

        assertEquals(ReadingMargin.WIDE, changed?.margin)
    }

    @Test
    fun thePanelRaisesADismiss() {
        var dismissed = false
        compose.setContent {
            MaterialTheme {
                ReadingPreferencesPanel(
                    ReadingPreferences.DEFAULT,
                    onChange = {},
                    onDismiss = { dismissed = true },
                )
            }
        }

        compose.onNodeWithTag(READING_PREFERENCES_CLOSE_TAG)
            .assertHasClickAction()
            .assertContentDescriptionEquals("Close")
            .performClick()

        assertTrue("the panel's Close must dismiss it", dismissed)
    }

    @Test
    fun theSizeStepsAndIsDisabledAtItsBounds() {
        var changed: ReadingPreferences? = null
        compose.setContent {
            MaterialTheme {
                ReadingPreferencesPanel(
                    ReadingPreferences(size = ReadingPreferences.MAX_SIZE),
                    onChange = { next -> changed = next },
                    onDismiss = {},
                )
            }
        }

        compose.onNodeWithTag(READING_LARGER_TAG).assertIsNotEnabled()
        compose.onNodeWithTag(READING_SMALLER_TAG).performClick()

        assertEquals(ReadingPreferences.MAX_SIZE - ReadingPreferences.SIZE_STEP, changed?.size)
    }

    @Test
    fun thePanelLeavesOnTheSame240msTimerAsTheSheets() {
        compose.mainClock.autoAdvance = false
        var open by mutableStateOf(true)
        compose.setContent {
            MaterialTheme {
                ReadingPreferencesPanel(
                    ReadingPreferences.DEFAULT,
                    onChange = {},
                    onDismiss = {},
                    open = open,
                )
            }
        }
        compose.mainClock.advanceTimeByFrame()
        compose.mainClock.advanceTimeBy(LektoMotion.SheetIn.durationMillis.toLong())
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithTag(READING_PREFERENCES_PANEL_TAG).assertIsDisplayed()

        open = false
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(100)
        compose.onNodeWithTag(READING_PREFERENCES_PANEL_TAG).assertExists()

        compose.mainClock.advanceTimeBy(LektoMotion.SheetOut.durationMillis.toLong())
        repeat(5) { compose.mainClock.advanceTimeByFrame() }
        compose.onNodeWithTag(READING_PREFERENCES_PANEL_TAG).assertDoesNotExist()
    }

    @Test
    fun theAaControlRevealsThePanel() {
        compose.setContent { PreferencesReader(renderer) }

        compose.onNodeWithText("Text face").assertDoesNotExist()

        compose.onNodeWithTag(READING_PREFERENCES_TAG).performClick()

        compose.onNodeWithText("Text face").assertIsDisplayed()
    }

    /**
     * The panel is a temporary display: opening it must not repaginate the book,
     * so the page keeps the same words (issue #209 review).
     */
    @Test
    fun openingThePanelDoesNotRepaginateTheBook() {
        compose.setContent { PreferencesReader(renderer) }
        val before = compose.pageWords()

        compose.onNodeWithTag(READING_PREFERENCES_TAG).performClick()

        compose.onNodeWithTag(READING_PREFERENCES_PANEL_TAG).assertIsDisplayed()
        assertEquals("the panel must not change the page's words", before, compose.pageWords())
    }

    /**
     * The panel joins the column under the bottom band, so it pushes the page and
     * the position line up rather than covering them (docs/design.md §7.2).
     */
    @Test
    fun thePanelPushesTheBandUpInsteadOfCoveringThePage() {
        compose.setContent { PreferencesReader(renderer) }
        compose.onNodeWithTag(READING_PREFERENCES_TAG).performClick()

        val page = compose.onNodeWithTag(READER_PAGE_TAG).fetchSemanticsNode().boundsInRoot
        val position = compose.onNodeWithTag(READER_POSITION_TAG).fetchSemanticsNode().boundsInRoot
        val panel = compose.onNodeWithTag(READING_PREFERENCES_PANEL_TAG).fetchSemanticsNode().boundsInRoot

        assertTrue("the position must stay above the panel", position.bottom <= panel.top)
        assertTrue("the page must end above the position band", page.bottom <= position.top)
    }

    @Test
    fun tappingOutsideThePanelDismissesItWithoutTappingAWord() {
        var tappedWord = false
        compose.setContent { PreferencesReader(renderer, onWordTap = { tappedWord = true }) }

        compose.onNodeWithTag(READING_PREFERENCES_TAG).performClick()
        compose.onNodeWithText("Text face").assertIsDisplayed()

        // A tap on the page, well above the panel, is outside it: it dismisses
        // rather than opening the lookup on a word or turning the page.
        compose.onNodeWithTag(READER_PAGE_TAG).performTouchInput { click(Offset(center.x, 4f)) }

        compose.onNodeWithText("Text face").assertDoesNotExist()
        assertTrue("a tap that dismisses the panel must not tap a word", !tappedWord)
    }

    /**
     * The page above the sheet is the preview (ADR-0035): a face or margin choice
     * reaches the reader the moment it is tapped, the sheet stays open, and there
     * is no separate step to confirm it.
     */
    @Test
    fun aFaceOrMarginChangeAppliesAtOnceWithNoConfirmationStep() {
        var changed: ReadingPreferences? = null
        compose.setContent { PreferencesReader(renderer) { next -> changed = next } }

        compose.onNodeWithTag(READING_PREFERENCES_TAG).performClick()
        compose.onNodeWithTag(readerFaceTag(ReadingFace.SANS_SERIF)).performClick()

        val face = changed
        assertNotNull("the panel must raise a change", face)
        assertEquals(ReadingFace.SANS_SERIF, face!!.face)
        compose.onNodeWithTag(readerFaceTag(ReadingFace.SANS_SERIF)).assertIsSelected()

        compose.onNodeWithTag(readerMarginTag(ReadingMargin.WIDE)).performClick()

        val margin = changed
        assertNotNull("the panel must raise a change", margin)
        assertEquals(ReadingMargin.WIDE, margin!!.margin)
        compose.onNodeWithTag(readerMarginTag(ReadingMargin.WIDE)).assertIsSelected()

        compose.onNodeWithTag(READING_SMALLER_TAG).performClick()

        val size = changed
        assertNotNull("the panel must raise a change", size)
        assertEquals(ReadingPreferences.DEFAULT_SIZE - ReadingPreferences.SIZE_STEP, size!!.size)
        // The sheet is still the one open surface: the change applied above it.
        compose.onNodeWithText("Text face").assertIsDisplayed()
    }

    @Test
    fun aSizeChangeRepaginatesTheOpenBook() {
        var changed: ReadingPreferences? = null
        compose.setContent { PreferencesReader(renderer) { next -> changed = next } }

        compose.onNodeWithTag(READER_POSITION_TAG).assertIsDisplayed()
        val before = compose.pageWords()

        compose.onNodeWithTag(READING_PREFERENCES_TAG).performClick()
        repeat(5) { compose.onNodeWithTag(READING_LARGER_TAG).performClick() }

        val chosen = changed
        assertNotNull("the panel must raise a change", chosen)
        assertEquals(ReadingPreferences.MAX_SIZE, chosen!!.size)
        assertNotEquals("a bigger text must repaginate into fewer words", before, compose.pageWords())
    }
}

/** Sixty paragraphs of one sentence, so the chapter spans pages under Robolectric's tighter metrics. */
private val LONG_CHAPTER = ReaderText(
    title = "The Lantern Keeper",
    language = "en",
    blocks = List(60) {
        TextBlock(
            BlockKind.PARAGRAPH,
            listOf(TextRun("On the quiet evening the keeper lit the lantern and waited for the boats.")),
        )
    },
)

/**
 * The reader over [renderer], with the preference held as state the panel changes,
 * exactly as the app wires it (ADR-0035).
 */
@Composable
private fun PreferencesReader(
    renderer: ReaderRenderer,
    onWordTap: (WordTap) -> Unit = {},
    onChange: (ReadingPreferences) -> Unit = {},
) {
    var preferences by remember { mutableStateOf(ReadingPreferences.DEFAULT) }
    MaterialTheme {
        ReaderScreen(
            document = ReaderDocument(LONG_CHAPTER, renderer, preferences = preferences),
            modifier = Modifier.size(width = 360.dp, height = 640.dp),
            actions = ReaderActions(
                onWordTap = onWordTap,
                onBack = {},
                onReadingPreferencesChange = { next ->
                    preferences = next
                    onChange(next)
                },
            ),
        )
    }
}

/** The words the page shows, so a test can tell one pagination from another. */
private fun ComposeTestRule.pageWords(): String = onNodeWithTag(READER_PAGE_TEXT_TAG).fetchSemanticsNode()
    .config[SemanticsProperties.Text]
    .joinToString(" ") { line -> line.text }
