package app.lekto.settings

import androidx.compose.ui.graphics.Color
import app.lekto.reader.masteryColourOrNull
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The pure hue/saturation/value model under the **Mastery colours** picker
 * (ADR-0068; issue #442): the hex contract on one side, an opaque [Color] on the
 * other, and a round trip that never picks up an alpha component.
 */
@Suppress("MagicNumber") // The colours and tolerances under test are the test's own parameters.
class MasteryHsvTest {

    @Test
    fun thePrimariesAndTheEndsOfTheRampMapToTheirHues() {
        assertHsv(MasteryHsv(0f, 1f, 1f), Color(0xFFFF0000).toMasteryHsv())
        assertHsv(MasteryHsv(120f, 1f, 1f), Color(0xFF00FF00).toMasteryHsv())
        assertHsv(MasteryHsv(240f, 1f, 1f), Color(0xFF0000FF).toMasteryHsv())
        assertHsv(MasteryHsv(0f, 0f, 1f), Color(0xFFFFFFFF).toMasteryHsv())
        assertHsv(MasteryHsv(0f, 0f, 0f), Color(0xFF000000).toMasteryHsv())
        assertHsv(MasteryHsv(60f, 1f, 1f), Color(0xFFFFFF00).toMasteryHsv())
    }

    @Test
    fun aShippedRampColourMapsToItsHueSaturationAndValue() {
        assertHsv(MasteryHsv(217.565f, 0.927f, 0.486f), Color(0xFF09347C).toMasteryHsv())
        assertHsv(MasteryHsv(47.391f, 1f, 0.541f), Color(0xFF8A6D00).toMasteryHsv())
    }

    @Test
    fun everyColourSurvivesTheRoundTripThroughHsv() {
        val colours = listOf(
            "#09347C", "#8A6D00", "#941818", "#006B3C",
            "#2B7FFF", "#E0AB00", "#FF6D60", "#73E19A",
            "#FFFFFF", "#000000", "#FF0000", "#00FF00", "#0000FF",
            "#123456", "#ABCDEF", "#010203", "#FEFDFC",
        )

        colours.forEach { hex ->
            val colour = assertNotNull(masteryColourOrNull(hex))
            assertEquals(hex, colour.toMasteryHsv().toMasteryHex(), "round trip for $hex")
        }
    }

    @Test
    fun theHsvModelAlwaysProducesAnOpaqueUppercaseHex() {
        val colours = listOf(
            MasteryHsv(0f, 1f, 1f),
            MasteryHsv(217.565f, 0.927f, 0.486f),
            MasteryHsv(359f, 0.01f, 0.99f),
            MasteryHsv(180f, 0f, 0f),
        )

        colours.forEach { hsv ->
            val hex = hsv.toMasteryHex()
            assertTrue(OPAQUE_HEX.matches(hex), "$hex is an opaque uppercase #RRGGBB")
            assertEquals(1f, hsv.toMasteryColour().alpha)
        }
    }

    @Test
    fun theHueWrapsAndTheSaturationAndValueClamp() {
        assertEquals("#FF0000", MasteryHsv(360f, 1f, 1f).toMasteryHex())
        assertEquals("#FF0000", MasteryHsv(-360f, 1f, 1f).toMasteryHex())
        assertEquals("#FF00FF", MasteryHsv(-60f, 1f, 1f).toMasteryHex())
        assertEquals("#FF0000", MasteryHsv(0f, 2f, 2f).toMasteryHex())
        assertEquals("#FFFFFF", MasteryHsv(0f, -1f, 1f).toMasteryHex())
        assertEquals("#000000", MasteryHsv(0f, 1f, -1f).toMasteryHex())
    }

    @Test
    fun theHexContractFeedsTheModelAndRefusesUnreadableInput() {
        assertHsv(MasteryHsv(217.565f, 0.927f, 0.486f), assertNotNull(masteryHsvOf("#09347C")))
        assertHsv(MasteryHsv(217.565f, 0.927f, 0.486f), assertNotNull(masteryHsvOf("#09347c")))
        assertHsv(MasteryHsv(217.565f, 0.927f, 0.486f), assertNotNull(masteryHsvOf("09347C")))

        assertNull(masteryHsvOf("#09347CFF"))
        assertNull(masteryHsvOf("#09347"))
        assertNull(masteryHsvOf(""))
        assertNull(masteryHsvOf("not-a-colour"))
    }

    private fun assertHsv(expected: MasteryHsv, actual: MasteryHsv) {
        assertEquals(expected.hue, actual.hue, HUE_TOLERANCE, "hue")
        assertEquals(expected.saturation, actual.saturation, COMPONENT_TOLERANCE, "saturation")
        assertEquals(expected.value, actual.value, COMPONENT_TOLERANCE, "value")
    }

    private companion object {
        val OPAQUE_HEX = Regex("^#[0-9A-F]{6}$")
        const val HUE_TOLERANCE = 0.01f
        const val COMPONENT_TOLERANCE = 0.001f
    }
}
