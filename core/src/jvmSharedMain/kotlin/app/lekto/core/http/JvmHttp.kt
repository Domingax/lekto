package app.lekto.core.http

import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URI

/**
 * Opens [url] over HTTP and hands the answer to [body] before disconnecting. It
 * is the one place the JVM wire rules live.
 *
 * [followRedirects] is the caller's decision, on purpose: the pack and manifest
 * callers follow one, because a GitHub release's stable
 * `releases/latest/download/…` alias answers with one, while the **Catalogue**'s
 * downloader refuses it — an HTTP redirect is a failure the app reports rather
 * than a second request it makes. The downloader's one same-path meta-refresh
 * handshake is a separate rule in the driver, not a redirect (ADR-0063).
 *
 * [userAgent], when given, is sent as the request's `User-Agent`; the pack and
 * manifest callers leave it out and keep the JVM's default. [headers] carries any
 * other request property a caller needs — a model download's `Range`, say — so
 * the wire rules stay in one place. It is blocking, and the caller runs it off
 * the UI thread. A transport failure throws [IOException]; the HTTP status and the
 * declared length are the caller's to interpret.
 */
@Suppress("LongParameterList") // The one wire seam keeps every request knob together on purpose.
internal fun <T> withHttpResponse(
    url: String,
    userAgent: String? = null,
    followRedirects: Boolean = true,
    headers: Map<String, String> = emptyMap(),
    body: (HttpGetResponse) -> T,
): T {
    val connection = (URI(url).toURL().openConnection() as HttpURLConnection).apply {
        instanceFollowRedirects = followRedirects
        connectTimeout = TIMEOUT_MILLIS
        readTimeout = TIMEOUT_MILLIS
        requestMethod = "GET"
        if (userAgent != null) setRequestProperty("User-Agent", userAgent)
        headers.forEach { (name, value) -> setRequestProperty(name, value) }
    }
    try {
        val status = connection.responseCode
        val contentLength = connection.contentLengthLong
        val contentType = connection.contentType
        if (status !in HTTP_OK until HTTP_REDIRECT) {
            return body(HttpGetResponse(status, contentLength, contentType, EMPTY_BODY))
        }
        return connection.inputStream.buffered().use { stream ->
            body(HttpGetResponse(status, contentLength, contentType, stream))
        }
    } finally {
        connection.disconnect()
    }
}

/**
 * [withHttpResponse] for the pack and manifest callers: a non-2xx answer throws
 * [IOException], exactly as it did before the response-aware variant existed,
 * and redirects are followed as they always were.
 */
internal fun <T> withHttpGet(url: String, body: (InputStream) -> T): T = withHttpResponse(url) { response ->
    if (response.status !in HTTP_OK until HTTP_REDIRECT) {
        throw IOException("the download failed with HTTP ${response.status}")
    }
    body(response.stream)
}

/** A whole-file read may be slow; the connect and read timeouts are generous but finite. */
private const val TIMEOUT_MILLIS = 30_000
private const val HTTP_OK = 200
private const val HTTP_REDIRECT = 300

/** The body handed to a caller that asked for a non-2xx answer it will not read. */
private val EMPTY_BODY: InputStream = ByteArrayInputStream(ByteArray(0))
