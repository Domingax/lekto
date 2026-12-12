package app.lekto.integrations.anki

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.IOException
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.net.http.HttpTimeoutException

/**
 * The JVM's [AnkiConnectTransport] over `java.net.http`, dependency-free like
 * the WebDAV transport. Production always dials [ANKI_CONNECT_ENDPOINT]; the
 * endpoint is injectable so one test can put a real server on an ephemeral port
 * and pin the wire format (ticket #432).
 *
 * A failed exchange is a typed reply, not an exception: the driver only needs to
 * know which kind of failure to report, and connection errors carry no message
 * the reader could see. An interrupted call restores the interrupt flag.
 */
internal class JvmAnkiConnectTransport(private val endpoint: URI = URI.create(ANKI_CONNECT_ENDPOINT)) :
    AnkiConnectTransport {

    private val http: HttpClient = HttpClient.newBuilder()
        .version(HttpClient.Version.HTTP_1_1)
        .connectTimeout(ANKI_CONNECT_SEND_TIMEOUT)
        .followRedirects(HttpClient.Redirect.NEVER)
        .build()

    override fun execute(request: AnkiConnectRequest): AnkiConnectReply {
        val body = buildJsonObject {
            put("action", request.action)
            put("version", ANKI_CONNECT_PROTOCOL_VERSION)
            put("params", request.params)
        }.toString()
        val httpRequest = HttpRequest.newBuilder(endpoint)
            .timeout(request.timeout)
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(body))
            .build()
        return try {
            val response = http.send(httpRequest, HttpResponse.BodyHandlers.ofString())
            parse(response.statusCode(), response.body())
        } catch (_: HttpTimeoutException) {
            AnkiConnectReply.Failure(AnkiConnectFailure.TIMEOUT)
        } catch (_: IOException) {
            AnkiConnectReply.Failure(AnkiConnectFailure.UNREACHABLE)
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
            AnkiConnectReply.Failure(AnkiConnectFailure.UNREACHABLE)
        }
    }

    /**
     * The legacy v6 envelope: `error` null means `result` is the answer, and a
     * non-null `error` is an action failure even though the status is 200. A
     * non-200 status carries no usable envelope, so it is an ordinary bridge
     * failure rather than a note's failure (research §7.1).
     */
    private fun parse(status: Int, body: String): AnkiConnectReply =
        if (status == HTTP_OK) parseEnvelope(body) else AnkiConnectReply.Failure(AnkiConnectFailure.ERROR)

    private fun parseEnvelope(body: String): AnkiConnectReply {
        val envelope = runCatching { Json.parseToJsonElement(body) }.getOrNull() as? JsonObject
            ?: return AnkiConnectReply.Failure(AnkiConnectFailure.MALFORMED_ENVELOPE)
        val error = envelope["error"]
        return when {
            error != null && error != JsonNull -> AnkiConnectReply.Failure(AnkiConnectFailure.ERROR)
            !envelope.containsKey("result") -> AnkiConnectReply.Failure(AnkiConnectFailure.MALFORMED_ENVELOPE)
            else -> AnkiConnectReply.Success(envelope.getValue("result"))
        }
    }

    private companion object {
        const val HTTP_OK = 200
    }
}
