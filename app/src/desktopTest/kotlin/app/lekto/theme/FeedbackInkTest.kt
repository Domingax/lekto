package app.lekto.theme

import androidx.compose.ui.graphics.Color
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The feedback ink (`docs/design.md` §2.3, §8, §10; ADR-0053): a thumb's press,
 * a pointer's hover and the selected word are all the theme's own ink, but each
 * paper needs its own share. The values are asserted exactly because they are
 * measured, not chosen by eye, and the selected word's ceiling is what keeps its
 * level's colour reading through.
 */
@Suppress("MagicNumber") // The measured shares are the design's own numbers.
class FeedbackInkTest {

    @Test
    fun aPressCarriesThePapersMeasuredShare() {
        assertEquals(0.10f, FeedbackInk.Light.pressAlpha)
        assertEquals(0.12f, FeedbackInk.Sepia.pressAlpha)
        assertEquals(0.14f, FeedbackInk.Dark.pressAlpha)
    }

    @Test
    fun aHoverIsLighterThanAPress() {
        assertEquals(0.055f, FeedbackInk.Light.hoverAlpha)
        assertEquals(0.06f, FeedbackInk.Sepia.hoverAlpha)
        assertEquals(0.07f, FeedbackInk.Dark.hoverAlpha)
        assertTrue(FeedbackInk.Light.hoverAlpha < FeedbackInk.Light.pressAlpha)
        assertTrue(FeedbackInk.Sepia.hoverAlpha < FeedbackInk.Sepia.pressAlpha)
        assertTrue(FeedbackInk.Dark.hoverAlpha < FeedbackInk.Dark.pressAlpha)
    }

    @Test
    fun theSelectedWordKeepsItsPaperSpecificShare() {
        assertEquals(0.14f, FeedbackInk.Light.selectedAlpha)
        assertEquals(0.15f, FeedbackInk.Sepia.selectedAlpha)
        assertEquals(0.18f, FeedbackInk.Dark.selectedAlpha)
    }

    @Test
    fun everyWashIsTheThemeInkAtItsShare() {
        val ink = Color(0xFF1C1A17)
        assertEquals(ink.copy(alpha = 0.10f), FeedbackInk.Light.press(ink))
        assertEquals(ink.copy(alpha = 0.055f), FeedbackInk.Light.hover(ink))
        assertEquals(ink.copy(alpha = 0.14f), FeedbackInk.Light.selected(ink))
    }

    @Test
    fun eachThemeFindsItsOwnPaper() {
        assertEquals(FeedbackInk.Light, FeedbackInk.of(Light))
        assertEquals(FeedbackInk.Sepia, FeedbackInk.of(Sepia))
        assertEquals(FeedbackInk.Dark, FeedbackInk.of(Dark))
    }

    @Test
    fun anUnrecognisedPaperTakesTheWashItsLightnessNeeds() {
        assertEquals(FeedbackInk.Dark, FeedbackInk.ofPaper(Color(0xFF101010)))
        assertEquals(FeedbackInk.Light, FeedbackInk.ofPaper(Color(0xFFF0EDE8)))
    }

    @Test
    fun theSelectedWordStaysUnderItsCeiling() {
        listOf(FeedbackInk.Light, FeedbackInk.Sepia, FeedbackInk.Dark).forEach { paper ->
            assertTrue(paper.selectedAlpha <= FeedbackInk.MAXIMUM_SELECTED_ALPHA)
        }
    }

    @Test
    fun anOnInkWashIsWhiteAt28Percent() {
        assertEquals(Color.White.copy(alpha = 0.28f), FeedbackInk.OnInk)
    }
}
