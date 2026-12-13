package app.lekto.reader

import androidx.compose.ui.graphics.Color
import app.lekto.core.MasteryLevel
import app.lekto.core.theme.AppTheme
import app.lekto.core.theme.MasteryPaletteChoices
import app.lekto.theme.Dark
import app.lekto.theme.Light
import app.lekto.theme.Sepia
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The resolution of the reader's own **Mastery palette** (ADR-0068): a stored
 * choice wins for its own level and paper, every other level keeps that paper's
 * **Default ramp**, and a value this build cannot read falls back for that level
 * alone. Papers never contaminate each other, and no choice at all is exactly
 * what shipped.
 */
@Suppress("MagicNumber") // The colours under test are the test's own parameters.
class MasteryPaletteChoicesResolutionTest {

    @Test
    fun noChoicesIsExactlyTheShippedRamp() {
        listOf(Light, Dark, Sepia).forEach { paper ->
            assertEquals(MasteryPalette.of(paper), MasteryPalette.of(paper, MasteryPaletteChoices.None))
        }
    }

    @Test
    fun aStoredChoicePaintsItsLevelAndLeavesTheRestOnTheDefaultRamp() {
        val choices = MasteryPaletteChoices.None.choosing(AppTheme.LIGHT, MasteryLevel.UNKNOWN, "#123456")

        val ramp = MasteryPalette.of(Light, choices)

        assertEquals(Color(0xFF123456), ramp.unknown)
        assertEquals(MasteryPalette.Light.recognized, ramp.recognized)
        assertEquals(MasteryPalette.Light.familiar, ramp.familiar)
        assertEquals(MasteryPalette.Light.learned, ramp.learned)
    }

    @Test
    fun aChoiceBelongsToItsOwnPaper() {
        val choices = MasteryPaletteChoices.None
            .choosing(AppTheme.LIGHT, MasteryLevel.UNKNOWN, "#123456")
            .choosing(AppTheme.DARK, MasteryLevel.FAMILIAR, "#ABCDEF")

        assertEquals(Color(0xFF123456), MasteryPalette.of(Light, choices).unknown)
        assertEquals(MasteryPalette.Light.familiar, MasteryPalette.of(Light, choices).familiar)
        assertEquals(MasteryPalette.Dark.unknown, MasteryPalette.of(Dark, choices).unknown)
        assertEquals(Color(0xFFABCDEF), MasteryPalette.of(Dark, choices).familiar)
        assertEquals(MasteryPalette.Sepia.unknown, MasteryPalette.of(Sepia, choices).unknown)
    }

    @Test
    fun theStoredFormMayOmitTheHashOrVaryItsCase() {
        val choices = MasteryPaletteChoices.None
            .choosing(AppTheme.LIGHT, MasteryLevel.UNKNOWN, "123456")
            .choosing(AppTheme.LIGHT, MasteryLevel.RECOGNIZED, "#abcDEF")

        val ramp = MasteryPalette.of(Light, choices)

        assertEquals(Color(0xFF123456), ramp.unknown)
        assertEquals(Color(0xFFABCDEF), ramp.recognized)
    }

    @Test
    fun anUnreadableValueFallsBackForThatLevelOnly() {
        val choices = MasteryPaletteChoices.None
            .choosing(AppTheme.LIGHT, MasteryLevel.UNKNOWN, "#12345")
            .choosing(AppTheme.LIGHT, MasteryLevel.RECOGNIZED, "#12345678")
            .choosing(AppTheme.LIGHT, MasteryLevel.FAMILIAR, "not-a-colour")
            .choosing(AppTheme.LIGHT, MasteryLevel.LEARNED, "#GGGGGG")

        assertEquals(MasteryPalette.Light, MasteryPalette.of(Light, choices))
    }

    @Test
    fun knownStaysColourlessWhateverIsStored() {
        val choices = MasteryPaletteChoices.None.choosing(AppTheme.LIGHT, MasteryLevel.KNOWN, "#123456")

        assertEquals(Color.Unspecified, MasteryLevel.KNOWN.readerColor(MasteryPalette.of(Light, choices)))
    }
}
