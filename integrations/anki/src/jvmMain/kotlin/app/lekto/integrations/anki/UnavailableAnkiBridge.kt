package app.lekto.integrations.anki

/**
 * The desktop driver until AnkiConnect has its own spec: the module compiles for
 * the JVM and the app wires this bridge, so `AppEnvironment.anki` is a real
 * value on every platform and no screen needs a platform-specific null check.
 *
 * It reports [AnkiAvailability.NOT_INSTALLED], which the product renders as
 * "no send affordances, an inert Settings row", so desktop behaves exactly like
 * a phone without AnkiDroid.
 */
object UnavailableAnkiBridge : AnkiBridge {

    override fun availability(): AnkiAvailability = AnkiAvailability.NOT_INSTALLED

    override suspend fun send(request: AnkiSendRequest): AnkiSendResult = AnkiSendResult.Failed(AnkiFailure.UNAVAILABLE)
}
