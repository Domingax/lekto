package app.lekto.testkit

import app.lekto.core.catalogue.BookDownloadException
import app.lekto.core.catalogue.BookDownloader
import app.lekto.core.catalogue.DownloadProgress
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.yield

/**
 * The in-memory [BookDownloader]: a scripted source the Catalogue's screens and
 * the shared [BookDownloaderContract] run against without a socket. It records
 * each request, feeds a configured body's bytes and progress, answers each
 * failure with the matching [BookDownloadException] — a redirect included, which
 * is never followed — follows the source's own one-hop interstitial as the seam
 * promises (ADR-0063), and stalls a [Slow] response so a test can cancel while
 * it is in flight and observe the read stop.
 *
 * It is a test double of the seam, not a copy of the JVM driver's wire logic:
 * [BookDownloadResponse] says what the source answers, and the fake turns that
 * into the seam's observable behaviour. The real driver runs the same contract
 * over an in-process HTTP server, so the two cannot drift.
 */
class InMemoryBookDownloader(private val response: BookDownloadResponse) : BookDownloader {

    /** Every request this fake received, in order. */
    val requests: MutableList<BookDownloadRequest> = mutableListOf()

    private val started = CompletableDeferred<Unit>()
    private val stopped = CompletableDeferred<Unit>()

    override suspend fun download(url: String, onProgress: (DownloadProgress) -> Unit): ByteArray {
        requests += BookDownloadRequest(url, BookDownloader.USER_AGENT)
        refusal(response)?.let { failure -> throw failure }
        return when (response) {
            is BookDownloadResponse.Complete -> complete(response, onProgress)
            is BookDownloadResponse.Slow -> slow(response, onProgress)
            is BookDownloadResponse.Interstitial -> interstitial(url, response, onProgress)
            else -> error("a refused answer must not reach the transfer")
        }
    }

    /** The typed failure a bare answer stands for, or `null` for one that carries a body. */
    private fun refusal(answer: BookDownloadResponse): BookDownloadException? = when (answer) {
        is BookDownloadResponse.Status -> BookDownloadException.HttpStatus(answer.code)
        is BookDownloadResponse.Redirect -> BookDownloadException.HttpStatus(REDIRECT)
        is BookDownloadResponse.Truncated -> BookDownloadException.Transport()
        is BookDownloadResponse.Complete, is BookDownloadResponse.Slow, is BookDownloadResponse.Interstitial -> null
    }

    /** Suspends until a [BookDownloadResponse.Slow] answer has reported its first chunk. */
    suspend fun awaitStarted() {
        started.await()
    }

    /** Suspends until a cancelled [BookDownloadResponse.Slow] answer has stopped. */
    suspend fun awaitStopped() {
        stopped.await()
    }

    private suspend fun complete(
        answer: BookDownloadResponse.Complete,
        onProgress: (DownloadProgress) -> Unit,
    ): ByteArray {
        val total = answer.declaredLength ?: throw BookDownloadException.MissingContentLength()
        val failure = when {
            answer.bytes.isEmpty() -> BookDownloadException.EmptyBody()
            total != answer.bytes.size -> BookDownloadException.Transport()
            !BookDownloader.isEpub(answer.bytes) -> BookDownloadException.NotAnEpub()
            else -> null
        }
        if (failure != null) throw failure
        reportProgress(answer.bytes.size, total.toLong(), onProgress)
        return answer.bytes.copyOf()
    }

    private suspend fun reportProgress(total: Int, declared: Long, onProgress: (DownloadProgress) -> Unit) {
        var read = 0
        while (read < total) {
            currentCoroutineContext().ensureActive()
            read = minOf(read + CHUNK_BYTES, total)
            onProgress(DownloadProgress(read.toLong(), declared))
            yield()
        }
    }

    private suspend fun slow(answer: BookDownloadResponse.Slow, onProgress: (DownloadProgress) -> Unit): ByteArray {
        val total = (answer.firstChunk.size + answer.rest.size).toLong()
        onProgress(DownloadProgress(answer.firstChunk.size.toLong(), total))
        started.complete(Unit)
        try {
            awaitCancellation()
        } finally {
            stopped.complete(Unit)
        }
    }

    /** The one permitted second request: the fake names it as the same address with a token. */
    private suspend fun interstitial(
        url: String,
        answer: BookDownloadResponse.Interstitial,
        onProgress: (DownloadProgress) -> Unit,
    ): ByteArray {
        requests += BookDownloadRequest("$url$TOKEN_QUERY", BookDownloader.USER_AGENT)
        return complete(answer.target, onProgress)
    }

    private companion object {
        const val CHUNK_BYTES = 64 * 1024

        /** The status a redirect answers with; the fake never follows it. */
        const val REDIRECT = 302

        /** The tokened query the source's interstitial points at; the fake never parses HTML. */
        const val TOKEN_QUERY = "?download-token=test"
    }
}

/**
 * The in-memory [BookDownloaderFixture]: it builds a fresh [InMemoryBookDownloader]
 * for each prepared response, so the contract's cases cannot leak state.
 */
class InMemoryBookDownloaderFixture : BookDownloaderFixture {

    private var downloader: InMemoryBookDownloader? = null
    private var prepared = 0

    override fun prepare(response: BookDownloadResponse): PreparedBookDownload {
        val fresh = InMemoryBookDownloader(response)
        downloader = fresh
        prepared++
        return PreparedBookDownload(fresh, "https://catalogue.test/book-$prepared.epub")
    }

    override suspend fun awaitStarted() {
        latest().awaitStarted()
    }

    override fun release() {
        // The fake stalls on cancellation rather than a gate, so there is nothing to release.
    }

    override suspend fun awaitStopped() {
        latest().awaitStopped()
    }

    override fun requests(): List<BookDownloadRequest> = downloader?.requests.orEmpty()

    private fun latest(): InMemoryBookDownloader =
        checkNotNull(downloader) { "prepare a download before awaiting the fixture" }
}
