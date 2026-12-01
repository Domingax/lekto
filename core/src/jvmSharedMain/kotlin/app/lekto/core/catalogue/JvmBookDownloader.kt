package app.lekto.core.catalogue

import app.lekto.core.http.HttpGetResponse
import app.lekto.core.http.withHttpResponse
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ensureActive
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.coroutineContext

/**
 * The platform [BookDownloader]: it fetches the EPUB over the shared HTTP helper,
 * reports its declared length as progress, and returns the whole body only after
 * checking the ZIP signature (issue #361; ADR-0055).
 *
 * It sends [BookDownloader.USER_AGENT] so the source sees the app and a contact
 * address, and it downloads exactly the URL it is given — the Standard Ebooks
 * adapter resolves `?source=download` into `fileUrl`. One tap is one request: the
 * driver never retries, prefetches, follows a page or **follows a redirect**. A
 * 3xx answer is a [BookDownloadException.HttpStatus], because following it would
 * be the second request #361 forbids; the pack and manifest downloaders keep
 * following redirects through their own call to the helper.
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

    /** The blocking transfer, on the reader thread: request, status, length and body. */
    private fun fetch(url: String, context: CoroutineContext, onProgress: (DownloadProgress) -> Unit): ByteArray = try {
        withHttpResponse(url, BookDownloader.USER_AGENT, followRedirects = false) { response ->
            checkStatus(response)
            val total = response.contentLength
            if (total < 0) throw BookDownloadException.MissingContentLength()
            if (total == 0L) throw BookDownloadException.EmptyBody()
            readBody(response.stream, total, context, onProgress)
        }
    } catch (failure: IOException) {
        // A close that this download's own cancellation caused is the
        // cancellation, not a dropped connection the reader should be told about.
        context.ensureActive()
        throw BookDownloadException.Transport(failure)
    }

    private fun checkStatus(response: HttpGetResponse) {
        if (response.status !in HTTP_OK until HTTP_REDIRECT) {
            throw BookDownloadException.HttpStatus(response.status)
        }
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

    private companion object {
        const val CHUNK_BYTES = 64 * 1024
        const val HTTP_OK = 200
        const val HTTP_REDIRECT = 300
        const val READER_NAME = "lekto-catalogue-download"
    }
}
