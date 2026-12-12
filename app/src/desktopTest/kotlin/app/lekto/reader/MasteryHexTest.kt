package app.lekto.reader

import androidx.compose.ui.graphics.Color
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * The hex contract of the reader's **Mastery palette** (ADR-0068): a colour is an
 * opaque `#RRGGBB`, input accepts either case and an optional hash, and anything
 * with an alpha component or a malformed shape is refused rather than saved.
 */
@Suppress("MagicNumber") // The hex values under test are the test's own parameters.
class MasteryHexTest {

    @Test
    fun acceptsTheCanonicalFormAndRendersItUppercase() {
        assertEquals("#123456", masteryHexOrNull("#123456"))
        assertEquals("#ABCDEF", masteryHexOrNull("#abcdef"))
        assertEquals("#ABCDEF", masteryHexOrNull("ABCDEF"))
    }

    @Test
    fun trimsTheWhitespaceAPasteMayCarry() {
        assertEquals("#123456", masteryHexOrNull("  #123456  "))
    }

    @Test
    fun refusesAnAlphaComponent() {
        assertNull(masteryHexOrNull("#12345678"))
        assertNull(masteryHexOrNull("#123456FF"))
    }

    @Test
    fun refusesAMalformedShape() {
        assertNull(masteryHexOrNull(""))
        assertNull(masteryHexOrNull("#12345"))
        assertNull(masteryHexOrNull("#1234567"))
        assertNull(masteryHexOrNull("#12345G"))
        assertNull(masteryHexOrNull("not-a-colour"))
    }

    @Test
    fun aColourRendersAsAnOpaqueUppercaseHex() {
        assertEquals("#123456", Color(0xFF123456).toMasteryHex())
        assertEquals("#ABCDEF", Color(0xFFABCDEF).toMasteryHex())
    }

    @Test
    fun theStoredColourIsTheCanonicalForm() {
        assertEquals(Color(0xFFABCDEF), masteryColourOrNull("#abcdef"))
        assertNull(masteryColourOrNull("#12345678"))
    }
}
