package app.lekto

import app.lekto.integrations.anki.AnkiAvailability
import app.lekto.integrations.anki.AnkiCards
import app.lekto.integrations.anki.AnkiSettings
import app.lekto.text.TextKey
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * The desktop wiring of Anki (ticket #433): the card choice is an app-private
 * document under the same settings root as the other device settings, so it
 * survives a restart, and the desktop names an unreachable Anki in its own terms
 * rather than AnkiDroid's.
 */
class DesktopAnkiTest {

    @Test
    fun theCardChoiceRoundTripsToDisk() {
        val root = Files.createTempDirectory("lekto-desktop-anki").toFile()
        try {
            desktopAnkiSettings(root).save(AnkiSettings(cards = AnkiCards.CONTEXT))

            // A fresh store over the same root reads the choice back: a relaunch
            // does not reset it.
            assertEquals(AnkiSettings(cards = AnkiCards.CONTEXT), desktopAnkiSettings(root).load())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun theDesktopNamesAnUnreachableAnkiWithoutClaimingWhy() {
        assertEquals(TextKey.ANKI_UNAVAILABLE, desktopAnkiUnavailable.row(AnkiAvailability.UNAVAILABLE))
        assertEquals(TextKey.ANKI_UNAVAILABLE, desktopAnkiUnavailable.row(AnkiAvailability.API_DISABLED))
        assertNull(desktopAnkiUnavailable.row(AnkiAvailability.AVAILABLE))
        assertEquals(TextKey.ANKI_UNAVAILABLE, desktopAnkiUnavailable.sendFailed)
    }
}
