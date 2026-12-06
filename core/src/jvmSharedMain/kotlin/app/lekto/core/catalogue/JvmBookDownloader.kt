package app.lekto.core.catalogue

import app.lekto.core.http.HttpGetResponse
import app.lekto.core.http.withHttpResponse
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ensureActive
import org.jsoup.Jsoup
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.URI
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.coroutineContext

/**
 * The platform [BookDownloader]: it fetches the EPUB over the shared HTTP helper,
 * reports its declared length as progress, and returns the whole body only after
 * checking the ZIP signature (issue #361; ADR-0055, ADR-0063).
 *
 * It sends [BookDownloader.USER_AGENT] so the source sees the app and a contact
 * address, and it downloads exactly the URL it is given — the Standard Ebooks
 * adapter resolves `?source=download` into `fileUrl`. It never retries,
 * prefetches or walks links, and it **refuses an HTTP redirect**: a 3xx answer is
 * a [BookDownloadException.HttpStatus], because following it would be a second
 * request the Catalogue did not ask for.
 *
 * **One source handshake is allowed.** Since 2026-12-06 Standard Ebooks answers
 * even the resolved `?source=download` address with a 200 XHTML “Your Download
 * Has Started!” page whose meta refresh points back at the *same* download path
 * with a short-lived `download-token`; only that tokened address serves the
 * EPUB. The driver reads that small page, follows **exactly one** refresh that
 * stays on the same scheme, host, port and path and carries a non-empty
 * `download-token`, and refuses anything else. That narrow rule is what keeps
 * the source's hidden `/honeypot` link — one request to which bans the address
 * for 24 hours — out of reach. A second page is
 * [BookDownloadException.NotAnEpub], never a third request. ADR-0063 records the
 * trade-off.
 *
 * **Cancellation reaches a blocked read.** The transfer runs on its own daemon
 * thread — a socket read is blocking, and `HttpURLConnection` cannot be closed
 * from another thread while it is blocked, because the stream's `close` waits
 * behind the read. Cancelling the coroutine therefore stops *waiting* at once:
 * the call returns nothing, and the thread sees the cancellation between chunks,
 * drops what it read and closes the connection, or does so at the read timeout if
 * the source never sends another byte. No partial book is ever returned.
 *
 * Every failure the contract names is a typed [BookDownloadException], including
 * a transport error the JDK reports as a bare [IOException]; a close or a
 * cancellation the caller asked for is not reported as a transport failure.
 */
class JvmBookDownloader : BookDownloader {

    override suspend fun download(url: String, onProgress: (DownloadProgress) -> Unit): ByteArray {
        val context = coroutineContext
        context.ensureActive()
        val outcome = CompletableDeferred<Result<ByteArray>>()
        val reader = Thread({ outcome.complete(runCatching { fetch(url, context, onProgress) }) }, READER_NAME)
        reader.isDaemon = true
        reader.start()
        return outcome.await().getOrThrow()
    }

    /** The blocking transfer, on the reader thread: request, status, then the file or one handshake. */
    private fun fetch(url: String, context: CoroutineContext, onProgress: (DownloadProgress) -> Unit): ByteArray = try {
        when (val first = firstAnswer(url, context, onProgress)) {
            is Answer.Epub -> first.bytes
            is Answer.Handshake -> follow(first.target, context, onProgress)
            Answer.MissingLength -> throw BookDownloadException.MissingContentLength()
            Answer.NotEpub -> throw BookDownloadException.NotAnEpub()
        }
    } catch (failure: IOException) {
        // A close that this download's own cancellation caused is the
        // cancellation, not a dropped connection the reader should be told about.
        context.ensureActive()
        throw BookDownloadException.Transport(failure)
    }

    /**
     * The first GET's answer, on the caller's connection: the EPUB itself, the
     * single meta-refresh target of the source's HTML interstitial, or the reason
     * it is neither. An HTML answer is probed up to a small cap, so a page that is
     * not a handshake never buffers an arbitrary body.
     */
    private fun firstAnswer(url: String, context: CoroutineContext, onProgress: (DownloadProgress) -> Unit): Answer =
        withHttpResponse(url, BookDownloader.USER_AGENT, followRedirects = false) { response ->
            checkStatus(response)
            when {
                DownloadHandshake.isHtml(response.contentType) -> {
                    DownloadHandshake.target(url, readProbe(response.stream, context))
                        ?.let { target -> Answer.Handshake(target) }
                        ?: Answer.NotEpub
                }

                // A source that forgot its Content-Type gets the same narrow look before
                // the missing length fails it, so one source's handshake is not lost to
                // a header it does not send.
                response.contentLength < 0 -> {
                    DownloadHandshake.target(url, readProbe(response.stream, context))
                        ?.let { target -> Answer.Handshake(target) }
                        ?: Answer.MissingLength
                }

                response.contentLength == 0L -> throw BookDownloadException.EmptyBody()

                else -> Answer.Epub(readBody(response.stream, response.contentLength, context, onProgress))
            }
        }

    /**
     * The one permitted second request: the interstitial's own same-path tokened
     * address. [firstAnswer] and [DownloadHandshake] have already validated it.
     */
    private fun follow(target: String, context: CoroutineContext, onProgress: (DownloadProgress) -> Unit): ByteArray =
        withHttpResponse(target, BookDownloader.USER_AGENT, followRedirects = false) { response ->
            checkStatus(response)
            when {
                // The one hop is spent: a page here is a second interstitial, not a
                // third request. A missing length is no EPUB either.
                DownloadHandshake.isHtml(response.contentType) || response.contentLength < 0 ->
                    throw BookDownloadException.NotAnEpub()

                response.contentLength == 0L -> throw BookDownloadException.EmptyBody()

                else -> readBody(response.stream, response.contentLength, context, onProgress)
            }
        }

    private fun checkStatus(response: HttpGetResponse) {
        if (response.status !in HTTP_OK until HTTP_REDIRECT) {
            throw BookDownloadException.HttpStatus(response.status)
        }
    }

    /** Reads an answer whose length is unknown or whose type is HTML, capped so a page cannot grow unbounded. */
    private fun readProbe(stream: InputStream, context: CoroutineContext): ByteArray {
        val body = ByteArrayOutputStream()
        val buffer = ByteArray(CHUNK_BYTES)
        while (body.size() < PROBE_MAX_BYTES) {
            context.ensureActive()
            val count = stream.read(buffer)
            if (count < 0) break
            body.write(buffer, 0, minOf(count, PROBE_MAX_BYTES - body.size()))
        }
        return body.toByteArray()
    }

    private fun readBody(
        stream: InputStream,
        total: Long,
        context: CoroutineContext,
        onProgress: (DownloadProgress) -> Unit,
    ): ByteArray {
        val body = ByteArrayOutputStream()
        val buffer = ByteArray(CHUNK_BYTES)
        var read = 0L
        while (read < total) {
            context.ensureActive()
            val count = stream.read(buffer)
            if (count < 0) break
            body.write(buffer, 0, count)
            read += count
            context.ensureActive()
            onProgress(DownloadProgress(read, total))
        }
        if (read != total) {
            throw BookDownloadException.Transport(
                IOException("the connection closed after $read of $total bytes"),
            )
        }
        val bytes = body.toByteArray()
        if (!BookDownloader.isEpub(bytes)) throw BookDownloadException.NotAnEpub()
        return bytes
    }

    /** The one answer the first request can give, before the transfer is complete. */
    private sealed interface Answer {
        class Epub(val bytes: ByteArray) : Answer
        class Handshake(val target: String) : Answer
        data object MissingLength : Answer
        data object NotEpub : Answer
    }

    private companion object {
        const val CHUNK_BYTES = 64 * 1024
        const val PROBE_MAX_BYTES = 64 * 1024
        const val HTTP_OK = 200
        const val HTTP_REDIRECT = 300
        const val READER_NAME = "lekto-catalogue-download"
    }
}

/**
 * The source's own download handshake (ADR-0063): a page's meta refresh is
 * followed only when it names the same scheme, host, port and path as the file
 * the reader asked for, with a non-empty `download-token`. Anything else — an
 * arbitrary link, `/honeypot`, another host or a second page — is refused.
 */
private object DownloadHandshake {

    /** The refresh target, or null when [page] is not such a handshake. */
    fun target(url: String, page: ByteArray): String? =
        interstitialTarget(page)?.let { reference -> resolve(url, reference) }?.takeIf { target ->
            isSameDownloadPath(url, target)
        }

    /** Whether [contentType] names an HTML document, the only answer that may be a handshake. */
    fun isHtml(contentType: String?): Boolean {
        val type = contentType?.substringBefore(';')?.trim()?.lowercase() ?: return false
        return type == HTML || type == XHTML
    }

    private fun interstitialTarget(html: ByteArray): String? {
        val refresh = Jsoup.parse(html.decodeToString(), "")
            .select("meta[http-equiv]")
            .firstOrNull { meta -> meta.attr("http-equiv").equals(REFRESH, ignoreCase = true) }
        val content = refresh?.attr("content").orEmpty()
        val marker = content.indexOf(URL_PREFIX, ignoreCase = true)
        return if (marker < 0) {
            null
        } else {
            content.substring(marker + URL_PREFIX.length).trim(' ', '\'', '"').ifBlank { null }
        }
    }

    private fun resolve(base: String, reference: String): String? = runCatching {
        URI(base).resolve(reference).toString()
    }.getOrNull()

    private fun isSameDownloadPath(original: String, target: String): Boolean = runCatching {
        val from = URI(original)
        val to = URI(target)
        val fromPath = from.rawPath ?: return@runCatching false
        val toPath = to.rawPath ?: return@runCatching false
        from.scheme.equals(to.scheme, ignoreCase = true) &&
            from.host.equals(to.host, ignoreCase = true) &&
            port(from) == port(to) &&
            fromPath == toPath &&
            hasDownloadToken(to)
    }.getOrDefault(false)

    private fun port(uri: URI): Int = when {
        uri.port >= 0 -> uri.port
        uri.scheme.equals("https", ignoreCase = true) -> HTTPS_PORT
        else -> HTTP_PORT
    }

    private fun hasDownloadToken(uri: URI): Boolean = uri.rawQuery
        ?.split('&')
        ?.any { pair ->
            pair.substringBefore('=').equals(DOWNLOAD_TOKEN, ignoreCase = true) &&
                pair.substringAfter('=', "").isNotEmpty()
        } == true

    private const val HTML = "text/html"
    private const val XHTML = "application/xhtml+xml"
    private const val REFRESH = "refresh"
    private const val DOWNLOAD_TOKEN = "download-token"
    private const val URL_PREFIX = "url="
    private const val HTTP_PORT = 80
    private const val HTTPS_PORT = 443
}
