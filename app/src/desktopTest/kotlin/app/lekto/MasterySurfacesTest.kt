package app.lekto

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import app.lekto.core.MasteryLevel
import app.lekto.core.dictionary.WordLookup
import app.lekto.core.sample.Sample
import app.lekto.core.theme.AppTheme
import app.lekto.core.theme.MasteryPaletteChoices
import app.lekto.core.vocabulary.VocabularyEntry
import app.lekto.dictionary.Pronunciation
import app.lekto.dictionary.WordLookupActions
import app.lekto.dictionary.WordLookupPanel
import app.lekto.dictionary.masteryTag
import app.lekto.guide.GUIDE_DEFAULT_BAND
import app.lekto.guide.GUIDE_PAGE_TAG
import app.lekto.guide.GuidePageBlock
import app.lekto.guide.GuideScreen
import app.lekto.guide.GuideStage
import app.lekto.guide.GuideUiState
import app.lekto.guide.guideDocument
import app.lekto.guide.guideNoteTag
import app.lekto.reader.LocalMasteryPalette
import app.lekto.reader.MasteryPalette
import app.lekto.reader.MasteryPaletteSource
import app.lekto.testkit.WhitespaceTextSegmenter
import app.lekto.testkit.guideSample
import app.lekto.testkit.testVocabularyEntry
import app.lekto.theme.LektoTheme
import app.lekto.vocabulary.VocabularyLevelSheet
import app.lekto.vocabulary.VocabularyScreen
import app.lekto.vocabulary.VocabularyUiState
import app.lekto.vocabulary.vocabularyFilterTag
import app.lekto.vocabulary.vocabularyLevelTag
import app.lekto.vocabulary.vocabularyRowTag
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Every **Mastery level** surface follows the **Mastery palette** in effect, not
 * only the reader's page (ADR-0068; ticket #443): the lookup panel's chips in the
 * sheet and the desktop column, the Vocabulary list's row dot, its filter chips
 * and its level sheet, and the guide's level notes and embedded sample page.
 *
 * Each test seeds the reader's own colour for **Unknown** and finds it painted on
 * the surface, so a screen that still names the shipped **Default ramp** fails
 * here even when it looks right for a reader who stored no choice.
 */
@OptIn(ExperimentalTestApi::class)
class MasterySurfacesTest {

    private val lantern = testVocabularyEntry(mastery = MasteryLevel.UNKNOWN)
    private val sample: Sample = guideSample()

    @Test
    fun theLookupSheetsLevelChipsUseTheReadersColour() = runComposeUiTest {
        showLookupPanel(inColumn = false)

        assertTrue(
            onNodeWithTag(masteryTag(MasteryLevel.UNKNOWN)).captureToImage().containsColour(SeedColour),
            "the sheet's unknown chip must be painted with the reader's colour",
        )
    }

    @Test
    fun theLookupColumnsLevelChipsUseTheReadersColour() = runComposeUiTest {
        showLookupPanel(inColumn = true)

        assertTrue(
            onNodeWithTag(masteryTag(MasteryLevel.UNKNOWN)).captureToImage().containsColour(SeedColour),
            "the column's unknown chip must be painted with the reader's colour",
        )
    }

    @Test
    fun theVocabularyRowsLevelDotUsesTheReadersColour() = runComposeUiTest {
        setContent { VocabularyList(lantern) }

        assertTrue(
            onNodeWithTag(vocabularyRowTag(lantern.key)).captureToImage().containsColour(SeedColour),
            "the row's level dot must be painted with the reader's colour",
        )
    }

    @Test
    fun theVocabularyFilterChipsUseTheReadersColour() = runComposeUiTest {
        setContent { VocabularyList(lantern) }

        assertTrue(
            onNodeWithTag(vocabularyFilterTag(MasteryLevel.UNKNOWN)).captureToImage().containsColour(SeedColour),
            "the unknown filter chip's dot must be painted with the reader's colour",
        )
    }

    @Test
    fun theVocabularyLevelSheetsChipsUseTheReadersColour() = runComposeUiTest {
        setContent { VocabularySheet(lantern) }

        assertTrue(
            onNodeWithTag(vocabularyLevelTag(MasteryLevel.UNKNOWN)).captureToImage().containsColour(SeedColour),
            "the level sheet's unknown chip must be painted with the reader's colour",
        )
    }

    @Test
    fun theGuidesLevelNotesUseTheReadersColour() = runComposeUiTest {
        setContent { GuidePageBeat(sample) }

        assertTrue(
            onNodeWithTag(guideNoteTag(MasteryLevel.UNKNOWN)).captureToImage().containsColour(SeedColour),
            "the unknown note's chip must be painted with the reader's colour",
        )
    }

    @Test
    fun theGuidesEmbeddedSamplePageUsesTheReadersColour() = runComposeUiTest {
        val document = guideDocument(sample, GUIDE_DEFAULT_BAND, plain = false, WhitespaceTextSegmenter())

        setContent {
            LektoTheme {
                WithSeededPalette(MasteryLevel.UNKNOWN) {
                    Box(Modifier.size(width = 360.dp, height = 320.dp)) {
                        GuidePageBlock(document, Modifier.fillMaxWidth())
                    }
                }
            }
        }

        assertTrue(
            onNodeWithTag(GUIDE_PAGE_TAG).captureToImage().containsColour(SeedColour),
            "the unknown word on the embedded page must be painted with the reader's colour",
        )
    }

    /** The lookup panel in [inColumn]'s shape, with the reader's colour seeded on **Unknown**. */
    private fun ComposeUiTest.showLookupPanel(inColumn: Boolean) {
        setContent {
            LektoTheme {
                WithSeededPalette(MasteryLevel.UNKNOWN) {
                    Box(Modifier.size(width = 360.dp, height = 640.dp)) {
                        WordLookupPanel(
                            result = WordLookup.NotInDictionary("zzzz", "en"),
                            term = "zzzz",
                            shortcuts = emptyList(),
                            actions = WordLookupActions(onOpenShortcut = {}, onDismiss = {}),
                            pronunciation = Pronunciation(onSpeak = {}),
                            inColumn = inColumn,
                        )
                    }
                }
            }
        }
    }

    /** The Vocabulary list over [entry], with the reader's colour seeded on **Unknown**. */
    @Composable
    private fun VocabularyList(entry: VocabularyEntry) {
        LektoTheme {
            WithSeededPalette(MasteryLevel.UNKNOWN) {
                Box(Modifier.size(width = 360.dp, height = 640.dp)) {
                    VocabularyScreen(VocabularyUiState.Results(listOf(entry), ""))
                }
            }
        }
    }

    /** The level sheet for [entry], with the reader's colour seeded on **Unknown**. */
    @Composable
    private fun VocabularySheet(entry: VocabularyEntry) {
        LektoTheme {
            WithSeededPalette(MasteryLevel.UNKNOWN) {
                Box(Modifier.size(width = 360.dp, height = 640.dp)) {
                    VocabularyLevelSheet(entry = entry, onSave = {}, onDismiss = {})
                }
            }
        }
    }

    /** The guide's coloured page beat, with the reader's colour seeded on **Unknown**. */
    @Composable
    private fun GuidePageBeat(sample: Sample) {
        LektoTheme {
            WithSeededPalette(MasteryLevel.UNKNOWN) {
                Box(Modifier.size(width = 360.dp, height = 900.dp)) {
                    GuideScreen(
                        state = GuideUiState(
                            stage = GuideStage.PAGE,
                            selectedLanguage = sample.language,
                            sample = sample,
                            plain = false,
                        ),
                        languages = emptyList(),
                        segmenter = WhitespaceTextSegmenter(),
                    )
                }
            }
        }
    }
}

/**
 * The reader's own colour the surfaces must show: a magenta no shipped ramp or
 * paper carries, so finding it in a capture proves the choice reached the surface.
 */
private val SeedColour = Color(0xFFC81E7A)

/** A palette in effect that paints [level] with [SeedColour] on the daylight paper, defaults elsewhere. */
private fun seededPalette(level: MasteryLevel): MasteryPaletteSource {
    val choices = MasteryPaletteChoices.None.choosing(AppTheme.LIGHT, level, "#C81E7A")
    return MasteryPaletteSource { paper -> MasteryPalette.of(paper, choices) }
}

/** Runs [content] under [level]'s seeded choice, on the daylight paper. */
@Composable
private fun WithSeededPalette(level: MasteryLevel, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalMasteryPalette provides seededPalette(level), content = content)
}

/** Whether [this] capture paints [colour] anywhere, within the capture's rounding. */
private fun ImageBitmap.containsColour(colour: Color): Boolean {
    val pixels = toPixelMap()
    return (0 until pixels.width).any { x ->
        (0 until pixels.height).any { y ->
            val pixel = pixels[x, y]
            abs(pixel.red - colour.red) <= COLOUR_TOLERANCE &&
                abs(pixel.green - colour.green) <= COLOUR_TOLERANCE &&
                abs(pixel.blue - colour.blue) <= COLOUR_TOLERANCE
        }
    }
}

/** Two 8-bit channels' worth of slack for the capture's rounding. */
private const val COLOUR_TOLERANCE = 2f / 255f
