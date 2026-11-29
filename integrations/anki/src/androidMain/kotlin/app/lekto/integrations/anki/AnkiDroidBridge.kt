package app.lekto.integrations.anki

/**
 * The Android driver's placeholder. The AnkiDroid `ContentProvider` client lands
 * in tickets #349/#350, which replace this object with the real bridge; until
 * then the module compiles for Android and reports the same inert state as the
 * desktop driver.
 */
object AnkiDroidBridge : AnkiBridge {

    override fun availability(): AnkiAvailability = AnkiAvailability.NOT_INSTALLED

    override suspend fun send(request: AnkiSendRequest): AnkiSendResult = AnkiSendResult.Failed(AnkiFailure.UNAVAILABLE)
}
