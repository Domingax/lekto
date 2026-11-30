package app.lekto.tools.catalogue

import java.io.IOException
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration

/** One HTTP GET by URL, so the adapter can be tested without a network. */
fun interface Fetcher {

    /** Returns the response body for [url], or throws when it cannot be read. */
    fun get(url: String): String
}

/**
 * The live page fetcher: serial, at most one request per second, with the
 * contact User-Agent and a bounded back-off on `429` and `5xx` (tickets #360 and
 * #364).
 *
 * It sends the request only to the URL it is handed. The adapter decides which
 * URLs are documented; this class never follows a link found in a page.
 */
class HttpFetcher(
    private val userAgent: String = Contact.USER_AGENT,
    private val minimumIntervalMillis: Long = MINIMUM_INTERVAL_MILLIS,
    private val client: HttpClient = HttpClient.newBuilder()
        .followRedirects(HttpClient.Redirect.NORMAL)
        .connectTimeout(Duration.ofSeconds(CONNECT_TIMEOUT_SECONDS))
        .build(),
    private val clock: () -> Long = System::currentTimeMillis,
    private val sleeper: (Long) -> Unit = { millis -> Thread.sleep(millis) },
) : Fetcher {

    /** How many HTTP requests this fetcher has made, retries included. */
    var requestCount: Int = 0
        private set

    private var lastRequestAt: Long? = null

    override fun get(url: String): String {
        repeat(MAX_ATTEMPTS) { attempt ->
            awaitTurn()
            val response = sendOrBackOff(url, attempt) ?: return@repeat
            lastRequestAt = clock()
            if (response.statusCode() == HTTP_OK) return response.body()
            if (!response.statusCode().isRetryable()) {
                throw IOException("GET $url failed with HTTP ${response.statusCode()}")
            }
            if (attempt == MAX_ATTEMPTS - 1) {
                throw IOException("GET $url failed with HTTP ${response.statusCode()} after $MAX_ATTEMPTS attempts")
            }
            sleeper(backoffMillis(attempt))
        }
        error("the retry loop returned without a body or a failure")
    }

    /** The response, or null after a transport failure when another attempt may follow. */
    private fun sendOrBackOff(url: String, attempt: Int): HttpResponse<String>? = try {
        send(url)
    } catch (error: IOException) {
        lastRequestAt = clock()
        if (attempt == MAX_ATTEMPTS - 1) throw IOException("GET $url failed after $MAX_ATTEMPTS attempts", error)
        sleeper(backoffMillis(attempt))
        null
    }

    /** Waits until the minimum interval since the previous request has passed. */
    private fun awaitTurn() {
        val previous = lastRequestAt ?: return
        val elapsed = clock() - previous
        if (elapsed < minimumIntervalMillis) sleeper(minimumIntervalMillis - elapsed)
    }

    private fun send(url: String): HttpResponse<String> {
        val request = HttpRequest.newBuilder(URI.create(url))
            .header("User-Agent", userAgent)
            .timeout(Duration.ofSeconds(REQUEST_TIMEOUT_SECONDS))
            .GET()
            .build()
        requestCount += 1
        return client.send(request, HttpResponse.BodyHandlers.ofString())
    }
}

private const val MINIMUM_INTERVAL_MILLIS = 1_000L
private const val CONNECT_TIMEOUT_SECONDS = 30L
private const val REQUEST_TIMEOUT_SECONDS = 60L
private const val HTTP_OK = 200
private const val HTTP_TOO_MANY_REQUESTS = 429
private const val SERVER_ERROR_MIN = 500
private const val SERVER_ERROR_MAX = 599
private const val MAX_ATTEMPTS = 4
private const val INITIAL_BACKOFF_MILLIS = 5_000L

private fun Int.isRetryable(): Boolean = this == HTTP_TOO_MANY_REQUESTS || this in SERVER_ERROR_MIN..SERVER_ERROR_MAX

private fun backoffMillis(attempt: Int): Long = INITIAL_BACKOFF_MILLIS shl attempt
