package app.lekto.settings

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.style.TextDecoration
import app.lekto.reader.MasteryPalette
import app.lekto.text.EnglishTexts
import app.lekto.text.FrenchTexts
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The **Mastery colours** preview (ADR-0068; docs/design.md §7.6): one sample
 * sentence paints all four highlighted levels with the ramp in effect and the
 * known word with the paper's normal text, so a colour is judged as a word.
 */
class MasteryColoursPreviewTest {

    private val ink = Color(0xFF1C1A17)

    @Test
    fun theKnownWordTakesThePapersNormalText() {
        val sentence = masteryPreviewSentence(EnglishTexts, MasteryPalette.Light, ink)

        val known = sentence.spanFor("evening")
        assertEquals(ink, known.item.color)
        assertEquals(TextDecoration.None, known.item.textDecoration)
    }

    @Test
    fun eachHighlightedLevelTakesItsResolvedColour() {
        val sentence = masteryPreviewSentence(EnglishTexts, MasteryPalette.Light, ink)

        assertEquals(MasteryPalette.Light.unknown, sentence.spanFor("glimmer").item.color)
        assertEquals(MasteryPalette.Light.recognized, sentence.spanFor("lantern").item.color)
        assertEquals(MasteryPalette.Light.familiar, sentence.spanFor("harbour").item.color)
        assertEquals(MasteryPalette.Light.learned, sentence.spanFor("meadow").item.color)
    }

    @Test
    fun theSentenceIsTheAppLanguagesOwnWords() {
        val french = masteryPreviewSentence(FrenchTexts, MasteryPalette.Dark, ink)

        assertTrue(french.text.contains("lueur"), "the French sample uses its own words: ${french.text}")
        assertTrue(french.text.contains("lanterne"), "the French sample uses its own words: ${french.text}")
    }

    private fun AnnotatedString.spanFor(word: String): AnnotatedString.Range<SpanStyle> =
        spanStyles.single { span -> text.substring(span.start, span.end) == word }
}
