package app.lekto.integrations.anki

import com.sun.net.httpserver.HttpServer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.putJsonArray
import org.junit.jupiter.api.Test
import java.net.InetSocketAddress
import java.net.URI
import java.time.Duration
import kotlin.test.assertEquals

/**
 * The wire format AnkiConnect's legacy action protocol expects (ADR-0068): a
 * `POST` to the root carrying `"version": 6` explicitly, and the
 * `{"result", "error"}` envelope parsed into a typed reply. One test against a
 * real local server on an ephemeral port, so a protocol change breaks here
 * instead of in front of a reader (ticket #432).
 */
class JvmAnkiConnectTransportTest {

    @Test
    fun `the transport posts a versioned legacy request to the root and parses the envelope`() {
        val requests = mutableListOf<Pair<String, String>>()
        val server = serveEnvelopes(requests)
        server.start()
        try {
            val transport = JvmAnkiConnectTransport(
                URI.create("http://127.0.0.1:${server.address.port}/"),
            )

            val listed = transport.execute(
                AnkiConnectRequest(
                    action = "findModelsByName",
                    params = buildJsonObject { putJsonArray("modelNames") { add(JsonPrimitive("Lekto")) } },
                    timeout = Duration.ofSeconds(1),
                ),
            )
            val refused = transport.execute(AnkiConnectRequest(action = "deckNames", timeout = Duration.ofSeconds(1)))
            val malformed = transport.execute(AnkiConnectRequest(action = "version", timeout = Duration.ofSeconds(1)))

            assertEquals(3, requests.size)
            assertWireRequest(requests.first())
            val answer = listed as AnkiConnectReply.Success
            assertEquals("Lekto", answer.value.jsonArray.single().jsonObject["name"]?.jsonPrimitive?.content)
            assertEquals(AnkiConnectReply.Failure(AnkiConnectFailure.ERROR), refused)
            assertEquals(AnkiConnectReply.Failure(AnkiConnectFailure.MALFORMED_ENVELOPE), malformed)
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun `a refused port is an unreachable exchange, never an ordinary failure`() {
        // Nothing listens on the fixed port when Anki is closed: the reader's
        // failure is "unreachable", not a malformed envelope (ticket #438).
        val port = java.net.ServerSocket(0).use { socket -> socket.localPort }
        val transport = JvmAnkiConnectTransport(URI.create("http://127.0.0.1:$port/"))

        val reply = transport.execute(AnkiConnectRequest(action = "version", timeout = Duration.ofSeconds(1)))

        assertEquals(AnkiConnectReply.Failure(AnkiConnectFailure.UNREACHABLE), reply)
    }

    @Test
    fun `a request that outlives its ceiling is a timeout, not a refusal`() {
        // The probe attaches a short ceiling; AnkiConnect answering later than it
        // is TIMEOUT, so the bridge can tell a closed port from a busy collection.
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            Thread.sleep(500)
            runCatching {
                val bytes = """{"result":6,"error":null}""".encodeToByteArray()
                exchange.sendResponseHeaders(200, bytes.size.toLong())
                exchange.responseBody.use { body -> body.write(bytes) }
            }
        }
        server.start()
        try {
            val transport = JvmAnkiConnectTransport(URI.create("http://127.0.0.1:${server.address.port}/"))

            val reply = transport.execute(
                AnkiConnectRequest(action = "version", timeout = Duration.ofMillis(50)),
            )

            assertEquals(AnkiConnectReply.Failure(AnkiConnectFailure.TIMEOUT), reply)
        } finally {
            server.stop(0)
        }
    }
}

/** A real server whose reply is chosen by the action in the request body. */
private fun serveEnvelopes(requests: MutableList<Pair<String, String>>): HttpServer {
    val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    server.createContext("/") { exchange ->
        val body = exchange.requestBody.use { bytes -> bytes.readBytes().decodeToString() }
        requests += exchange.requestURI.path to body
        val action = Json.parseToJsonElement(body).jsonObject["action"]?.jsonPrimitive?.content
        val reply = when (action) {
            "findModelsByName" -> """{"result":[{"name":"Lekto"}],"error":null}"""
            "deckNames" -> """{"result":null,"error":"collection is not available"}"""
            else -> "not an envelope"
        }
        val bytes = reply.encodeToByteArray()
        exchange.responseHeaders.add("Content-Type", "application/json")
        exchange.sendResponseHeaders(200, bytes.size.toLong())
        exchange.responseBody.use { response -> response.write(bytes) }
    }
    return server
}

private fun assertWireRequest(request: Pair<String, String>) {
    assertEquals("/", request.first)
    val sent = Json.parseToJsonElement(request.second).jsonObject
    assertEquals("findModelsByName", sent["action"]?.jsonPrimitive?.content)
    assertEquals(6, sent["version"]?.jsonPrimitive?.int)
    assertEquals(
        "Lekto",
        sent["params"]?.jsonObject?.get("modelNames")?.jsonArray?.single()?.jsonPrimitive?.content,
    )
}
