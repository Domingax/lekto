package app.lekto

import app.lekto.anki.AnkiUnavailable
import app.lekto.integrations.anki.AnkiAvailability
import app.lekto.text.TextKey

/**
 * The desktop wording for an unreachable Anki (ticket #433; ADR-0067). A closed
 * Anki and a missing AnkiConnect add-on answer the same empty socket, so one
 * line covers both without claiming to know which it is; #436 owns its final
 * copy. `API_DISABLED` is AnkiDroid's alone and maps to the same honest line if
 * a future desktop driver ever reports it.
 */
val desktopAnkiUnavailable = AnkiUnavailable(
    row = { availability ->
        if (availability == AnkiAvailability.AVAILABLE) null else TextKey.ANKI_UNAVAILABLE
    },
    sendFailed = TextKey.ANKI_UNAVAILABLE,
)
