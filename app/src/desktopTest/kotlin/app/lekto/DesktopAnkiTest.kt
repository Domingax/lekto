package app.lekto

import app.lekto.anki.AnkiInstallLink
import app.lekto.integrations.anki.AnkiAvailability
import app.lekto.integrations.anki.AnkiCards
import app.lekto.integrations.anki.AnkiSettings
import app.lekto.text.TextKey
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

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
    fun theDesktopPointsAtTheOfficialDownloadsAndTheAnkiConnectPage() {
        val install = assertNotNull(desktopAnkiUnavailable.install)

        assertEquals(TextKey.ANKI_INSTALL_TITLE, install.title)
        assertEquals(TextKey.ANKI_INSTALL_INTRO, install.intro)
        assertEquals(TextKey.ANKI_INSTALL_PLATFORMS, install.platforms)
        assertEquals(TextKey.ANKI_INSTALL_API_KEY, install.apiKey)
        // The add-on page's code is in its URL; the copy names it as text too.
        assertEquals(
            listOf(
                AnkiInstallLink(TextKey.ANKI_INSTALL_DOWNLOAD, "https://apps.ankiweb.net/"),
                AnkiInstallLink(TextKey.ANKI_INSTALL_CONNECT, "https://ankiweb.net/shared/info/2055492159"),
            ),
            install.links,
        )
    }

    @Test
    fun theDesktopNamesAnUnreachableAnkiWithoutClaimingWhy() {
        assertEquals(TextKey.ANKI_UNAVAILABLE, desktopAnkiUnavailable.row(AnkiAvailability.UNAVAILABLE))
        assertEquals(TextKey.ANKI_UNAVAILABLE, desktopAnkiUnavailable.row(AnkiAvailability.API_DISABLED))
        assertNull(desktopAnkiUnavailable.row(AnkiAvailability.AVAILABLE))
        assertEquals(TextKey.ANKI_UNAVAILABLE, desktopAnkiUnavailable.sendFailed)
        // The screen explains what to install, so the row must open before Anki
        // answers (ticket #436).
        assertTrue(desktopAnkiUnavailable.opensWhileUnavailable)
    }
}
