package app.lekto.core.llm

import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * The outcome of a connection test against an **LLM provider** (issue #88): the
 * provider [Connected] and answered, or it [Failed] with an honest
 * [LlmFailure] the settings screen translates inline. A failure is a first-class
 * outcome, not an exception into the reading session (ADR-0022), and its kind
 * never carries the **API key** or any text the provider controls.
 */
sealed interface LlmConnectionResult {

    /** The provider accepted the request, so the base URL, model and key work together. */
    data object Connected : LlmConnectionResult

    /** The provider could not be reached or refused the request; [failure] names why. */
    data class Failed(val failure: LlmFailure) : LlmConnectionResult
}

/**
 * The provider adapter seam (issues #88, #89; ADR-0022): it reaches the user's
 * own **LLM provider** directly with their **API key** — no Lekto server in
 * between — to report whether it answers and to stream a phrase translation.
 * The OpenAI-compatible implementation lives in `jvmSharedMain`; a scripted
 * fake lives in `testkit`, so the settings controller and the reader are driven
 * without a network.
 *
 * The connection test blocks — it opens a socket — so the application runs it
 * off the UI thread, exactly as it runs a download or a vault write; the
 * translation is a cold [Flow] the caller collects on its own coroutine, so
 * cancelling the collection (the panel closing) stops the stream. Every failure
 * is a first-class outcome — [LlmConnectionResult.Failed] or
 * [LlmTranslationEvent.Failed] — never a thrown exception, so a dead provider
 * cannot interrupt the reading session.
 */
interface LlmClient {

    /** Tests [config] with [apiKey], reporting whether the provider answers. */
    fun testConnection(config: LlmProviderConfig, apiKey: String): LlmConnectionResult

    /**
     * Lists the models [config]'s provider offers, from the OpenAI-compatible
     * `GET {baseUrl}/models` (issue #93), with [apiKey] when the provider
     * authenticates the list. The call blocks — it opens a socket — so the
     * application runs it off the UI thread, as it does a connection test. An
     * unsupported or failed list is a first-class [LlmModelsResult.Failed], never
     * a thrown exception, so the reader is never blocked.
     */
    fun listModels(config: LlmProviderConfig, apiKey: String): LlmModelsResult

    /**
     * Streams the translation [request] asks for as it arrives, emitting each
     * [LlmTranslationEvent]. The flow is cold: collecting it opens the request,
     * and cancelling the collection stops it and closes the connection.
     */
    fun translate(request: LlmTranslationRequest): Flow<LlmTranslationEvent>
}

/**
 * The reader-facing outcome of a failed call (issue #88), from the HTTP
 * [statusCode] and an optional provider [errorIdentifier].
 *
 * The [errorIdentifier] is a short machine token the provider puts in its error
 * envelope — `MissingSessionID`, `invalid_api_key`, `model_not_found` — read by
 * [errorIdentifier]. It is used **only as a lookup key** into the fixed
 * [KNOWN_ERRORS] table and is **never rendered**: the provider's own free text is
 * untrusted (a Custom base URL is user-supplied and could echo the request), so
 * only our kinds ever reach the screen. An unknown identifier falls back to
 * the status-only mapping in [connectionResultFor].
 */
internal fun connectionResult(statusCode: Int, errorIdentifier: String?): LlmConnectionResult =
    if (statusCode in HTTP_OK until HTTP_REDIRECT) {
        LlmConnectionResult.Connected
    } else {
        LlmConnectionResult.Failed(failureKind(statusCode, errorIdentifier))
    }

/**
 * Maps an HTTP [statusCode] from the chat-completions call to the reader-facing
 * outcome (issue #88), used when the body names no error we recognise. It is pure
 * and lives in `commonMain`, so the two clients map a provider's answer the same
 * way and the mapping is tested without a socket. The response body is never
 * rendered — only its machine identifier, via [connectionResult] — so a provider
 * that echoes the request cannot echo a secret into a kind.
 */
fun connectionResultFor(statusCode: Int): LlmConnectionResult = if (statusCode in HTTP_OK until HTTP_REDIRECT) {
    LlmConnectionResult.Connected
} else {
    LlmConnectionResult.Failed(failureForStatus(statusCode))
}

/** The [LlmFailure] an unrecognised HTTP [statusCode] names (issue #88). */
internal fun failureForStatus(statusCode: Int): LlmFailure = when {
    statusCode == HTTP_UNAUTHORIZED || statusCode == HTTP_FORBIDDEN -> LlmFailure.RejectedKey
    statusCode == HTTP_NOT_FOUND -> LlmFailure.NotFound
    statusCode == HTTP_RATE_LIMITED -> LlmFailure.RateLimited
    statusCode in HTTP_BAD_REQUEST until HTTP_SERVER_ERROR -> LlmFailure.BadRequest
    else -> LlmFailure.ServerError
}

/**
 * The [LlmFailure] a failed call names, from its HTTP [statusCode] and optional
 * machine [errorIdentifier] (issues #88, #89, #93). Only the identifier is a
 * lookup key; the provider's free text never reaches a kind.
 */
internal fun failureKind(statusCode: Int, errorIdentifier: String?): LlmFailure =
    errorIdentifier?.lowercase()?.let(KNOWN_ERRORS::get) ?: failureForStatus(statusCode)

/**
 * The machine error identifier in a provider's error body, or `null` when the
 * body is not the JSON envelope we expect (issue #88). It reads the shape every
 * supported provider sends — an `error` object, with a specific `code` before a
 * general `type` — and never returns the provider's `message`, which is free text
 * we do not trust. A malformed, non-JSON or empty body yields `null`.
 */
internal fun errorIdentifier(body: String): String? {
    val root = runCatching { Json.parseToJsonElement(body) }.getOrNull() as? JsonObject
    val error = root?.get("error") as? JsonObject
    return error?.get("code").textOrNull() ?: error?.get("type").textOrNull()
}

private fun JsonElement?.textOrNull(): String? = (this as? JsonPrimitive)?.contentOrNull

/**
 * The identifiers whose meaning is known well enough to name precisely. Keys are
 * lowercase; a value the provider sends that is not here falls back to the HTTP
 * status, so an unrecognised or hostile identifier can only ever produce one of
 * our own constants.
 */
private val KNOWN_ERRORS: Map<String, LlmFailure> = mapOf(
    "autherror" to LlmFailure.RejectedKey,
    "invalid_api_key" to LlmFailure.RejectedKey,
    "authentication_error" to LlmFailure.RejectedKey,
    "modelerror" to LlmFailure.UnknownModel,
    "model_not_found" to LlmFailure.UnknownModel,
    "invalid_model" to LlmFailure.UnknownModel,
    "missingsessionid" to LlmFailure.MissingSession,
    "insufficient_quota" to LlmFailure.NoFunds,
    "insufficient_funds" to LlmFailure.NoFunds,
    "quota_exceeded" to LlmFailure.NoFunds,
    "ratelimiterror" to LlmFailure.RateLimited,
    "rate_limit_exceeded" to LlmFailure.RateLimited,
)

private const val HTTP_OK = 200
private const val HTTP_REDIRECT = 300
private const val HTTP_BAD_REQUEST = 400
private const val HTTP_UNAUTHORIZED = 401
private const val HTTP_FORBIDDEN = 403
private const val HTTP_NOT_FOUND = 404
private const val HTTP_RATE_LIMITED = 429
private const val HTTP_SERVER_ERROR = 500
