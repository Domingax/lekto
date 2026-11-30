package app.lekto.core.catalogue

import app.lekto.core.http.HttpGetResponse
import app.lekto.core.http.withHttpResponse
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import kotlin.coroutines.CoroutineContext

/**
 * The platform [BookDownloader]: it fetches the EPUB over the shared HTTP helper
 * on a background dispatcher, reports its declared length as progress, and
 * returns the whole body only after checking the ZIP signature (issue #361;
 * ADR-0054).
 *
 * It sends [BookDownloader.USER_AGENT] so the source sees the app and a contact
 * address, and it downloads exactly the URL it is given — the Standard Ebooks
 * adapter resolves `?source=download` into `fileUrl`. One tap is one request; the
 * driver never retries, prefetches or follows a page.
 *
 * Cancellation is the coroutine's: the read checks the caller's job between
 * chunks, the helper's `finally` closes the connection, and the bytes read so
 * far are dropped. Every failure the contract names is a typed
 * [BookDownloadException], including a transport error the JDK reports as a bare
 * [IOException].
 */
class JvmBookDownloader(private val dispatcher: CoroutineDispatcher = Dispatchers.IO) : BookDownloader {

    override suspend fun download(url: String, onProgress: (DownloadProgress) -> Unit): ByteArray =
        withContext(dispatcher) {
            val context = coroutineContext
            try {
                withHttpResponse(url, BookDownloader.USER_AGENT) { response ->
                    checkStatus(response)
                    val total = response.contentLength
                    if (total < 0) throw BookDownloadException.MissingContentLength()
                    if (total == 0L) throw BookDownloadException.EmptyBody()
                    readBody(response.stream, total, context, onProgress)
                }
            } catch (failure: IOException) {
                throw BookDownloadException.Transport(failure)
            }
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
    }
}
