package app.lekto

import app.lekto.anki.AnkiInstall
import app.lekto.anki.AnkiInstallLink
import app.lekto.anki.AnkiUnavailable
import app.lekto.integrations.anki.AnkiAvailability
import app.lekto.text.TextKey

/** Anki's official downloads, the first link the install box offers (ADR-0068). */
const val ANKI_DOWNLOAD_URL: String = "https://apps.ankiweb.net/"

/** The AnkiConnect add-on page; the box also prints its code as text (ADR-0068). */
const val ANKI_ANKICONNECT_URL: String = "https://ankiweb.net/shared/info/2055492159"

/**
 * The desktop wording for an unreachable Anki (tickets #433, #436; ADR-0068). A
 * closed Anki and a missing AnkiConnect add-on answer the same empty socket, so
 * one line covers both without claiming to know which it is. `API_DISABLED` is
 * AnkiDroid's alone and maps to the same honest line if a future desktop driver
 * ever reports it.
 *
 * The screen is the one place the add-on is explained, so the Settings row opens
 * it even before Anki answers. The install copy names AnkiDroid for the reader's
 * phone too: one box explains both clients without sending anyone to search. The
 * API-key line exists because the probe fails against a key-protected AnkiConnect
 * with the same empty socket: the reader who set one must be told Lekto sends
 * none rather than sent hunting for a missing add-on.
 */
val desktopAnkiUnavailable = AnkiUnavailable(
    row = { availability ->
        if (availability == AnkiAvailability.AVAILABLE) null else TextKey.ANKI_UNAVAILABLE
    },
    sendFailed = TextKey.ANKI_UNAVAILABLE,
    opensWhileUnavailable = true,
    install = AnkiInstall(
        title = TextKey.ANKI_INSTALL_TITLE,
        intro = TextKey.ANKI_INSTALL_INTRO,
        platforms = TextKey.ANKI_INSTALL_PLATFORMS,
        links = listOf(
            AnkiInstallLink(TextKey.ANKI_INSTALL_DOWNLOAD, ANKI_DOWNLOAD_URL),
            AnkiInstallLink(TextKey.ANKI_INSTALL_CONNECT, ANKI_ANKICONNECT_URL),
        ),
        apiKey = TextKey.ANKI_INSTALL_API_KEY,
    ),
)
