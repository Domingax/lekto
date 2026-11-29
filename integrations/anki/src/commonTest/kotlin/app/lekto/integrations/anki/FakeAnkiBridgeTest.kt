// The architecture suite requires every file in a test source set to end in
// `Test.kt`, while ktlint and detekt want a file named after its one class. The
// fake is a fixture, so the test-source-set rule wins and both name checks are
// suppressed.
@file:Suppress("ktlint:standard:filename", "MatchingDeclarationName")

package app.lekto.integrations.anki

/**
 * An in-memory [AnkiBridge] the app tests drive: every send is recorded, and the
 * results are scripted so a test can name what each word does. It lives in
 * `commonTest` so the JVM and Android lanes share one fake, and it depends on
 * nothing but the port.
 *
 * The file is named `*Test.kt` because the architecture suite requires every
 * file in a test source set to be (docs/development.md#naming-and-placement);
 * the type it holds is a fixture, not a test.
 */
class FakeAnkiBridge(
    var availability: AnkiAvailability = AnkiAvailability.AVAILABLE,
    var defaultResult: AnkiSendResult = AnkiSendResult.Added(
        recognition = true,
        context = true,
        fallbackToRecognition = false,
    ),
) : AnkiBridge {

    /** Every request [send] has seen, in call order. */
    val requests: MutableList<AnkiSendRequest> = mutableListOf()

    private val scripted: ArrayDeque<AnkiSendResult> = ArrayDeque()

    /** Answers the next sends with [results] in order, then falls back to [defaultResult]. */
    fun willAnswer(vararg results: AnkiSendResult) {
        scripted.addAll(results)
    }

    override fun availability(): AnkiAvailability = availability

    override suspend fun send(request: AnkiSendRequest): AnkiSendResult {
        requests += request
        return scripted.removeFirstOrNull() ?: defaultResult
    }
}
