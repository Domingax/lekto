package app.lekto.integrations.anki

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import java.time.Duration

/**
 * One call to AnkiConnect's legacy action protocol: the action, its parameters
 * and the client-side ceiling attached to this exchange. [timeout] is per call
 * because a probe must never hold up composition while a write may legitimately
 * wait for an open editor or a running sync (ADR-0067).
 */
internal data class AnkiConnectRequest(
    val action: String,
    val params: JsonObject = JsonObject(emptyMap()),
    val timeout: Duration = ANKI_CONNECT_SEND_TIMEOUT,
)

/**
 * What one exchange produced: the parsed `result`, or the reason the exchange
 * failed. Failures are typed and never classified by the envelope's prose, so a
 * change to AnkiConnect's wording cannot change the driver's behaviour
 * (ADR-0065, ADR-0067).
 */
internal sealed interface AnkiConnectReply {

    /** The envelope's `error` was null; [value] is its `result`. */
    data class Success(val value: JsonElement) : AnkiConnectReply

    /** The exchange did not produce a usable legacy v6 envelope. */
    data class Failure(val reason: AnkiConnectFailure) : AnkiConnectReply
}

/** How one exchange failed, before the bridge maps it to an [AnkiFailure]. */
internal enum class AnkiConnectFailure {

    /** Nothing listens on the loopback port, or the connection broke. */
    UNREACHABLE,

    /** The connect or read ceiling expired before AnkiConnect answered. */
    TIMEOUT,

    /** AnkiConnect answered, but with an error payload or a non-200 status. */
    ERROR,

    /** The body was not the legacy `{"result", "error"}` envelope. */
    MALFORMED_ENVELOPE,
}

/**
 * The one platform call a send makes: post [request] to AnkiConnect and return
 * its parsed envelope, or the typed reason it failed. It mirrors the WebDAV
 * transport so the driver's protocol code is testable with a fake and only the
 * wire format needs a socket (ticket #432).
 */
internal fun interface AnkiConnectTransport {

    /** Performs [request]; connection failures are returned, never thrown. */
    fun execute(request: AnkiConnectRequest): AnkiConnectReply
}

/** The fixed listener AnkiConnect ships with; the socket is IPv4, so this is a literal. */
internal const val ANKI_CONNECT_ENDPOINT: String = "http://127.0.0.1:8765/"

/** The legacy protocol version sent on every request; omitting it would select the bare-result v4 envelope. */
internal const val ANKI_CONNECT_PROTOCOL_VERSION: Int = 6

/** The ceiling a probe waits for: long enough for a busy Anki, short enough not to hold a screen. */
internal val ANKI_CONNECT_PROBE_TIMEOUT: Duration = Duration.ofSeconds(2)

/** The ceiling a send waits for, matching AnkiConnect's own 30-second waits plus room for the write. */
internal val ANKI_CONNECT_SEND_TIMEOUT: Duration = Duration.ofSeconds(60)
