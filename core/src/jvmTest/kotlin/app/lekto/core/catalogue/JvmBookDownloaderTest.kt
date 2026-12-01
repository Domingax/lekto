package app.lekto.core.catalogue

import app.lekto.testkit.BookDownloadRequest
import app.lekto.testkit.BookDownloadResponse
import app.lekto.testkit.BookDownloaderContract
import app.lekto.testkit.BookDownloaderFixture
import app.lekto.testkit.PreparedBookDownload
import app.lekto.testkit.TEST_EPUB_BYTES
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import java.io.IOException
import java.net.InetSocketAddress
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors

/**
 * The JVM [BookDownloader] against an in-process HTTP server: the shared
 * [BookDownloaderContract] every future source's driver must pass, plus the real
 * socket behaviour the fake cannot show — a redirect that fails without a second
 * request, a truncated connection, a stalled read that cancellation stops before
 * its timeout, the request's User-Agent, and a cancellation that stops the
 * server's writes (issue #361).
 */
class JvmBookDownloaderTest :
    FunSpec({

        val fixture = HttpBookDownloaderFixture()

        beforeSpec { fixture.start() }
        afterSpec { fixture.stop() }

        BookDownloaderContract(fixture).cases().forEach { case ->
            test(case.name) {
                withTimeout(TEST_TIMEOUT_MILLIS) { case.body() }
            }
        }

        test("the body arrives byte for byte from a real socket") {
            val body = TEST_EPUB_BYTES + ByteArray(256 * 1024) { index -> index.toByte() }
            val prepared = fixture.prepare(BookDownloadResponse.Complete(body))

            val downloaded = prepared.downloader.download(prepared.url)

            downloaded.contentEquals(body) shouldBe true
        }

        test("a stalled read is stopped by cancellation, well inside the read timeout") {
            val prepared = fixture.prepareStalled(declaredLength = TEST_EPUB_BYTES.size + STALLED_REST_BYTES)
            var returned: ByteArray? = null

            coroutineScope {
                val transfer = launch { returned = prepared.downloader.download(prepared.url) }
                fixture.awaitStarted()
                transfer.cancel()
                // A read left to its own 30 s timeout cannot meet this budget; one
                // whose stream is closed on cancellation meets it at once.
                withTimeout(CANCEL_BUDGET_MILLIS) { transfer.join() }
                fixture.release()
            }
            fixture.awaitStopped()

            returned shouldBe null
        }
    })

/** A real HTTP source for the contract cases: one server, a fresh path per prepared answer. */
private class HttpBookDownloaderFixture : BookDownloaderFixture {

    private val workers = Executors.newCachedThreadPool()
    private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
        // One thread per request: a handler that a cancelled transfer has left
        // stalled must not hold up the next case's answer.
        executor = workers
    }
    private val requests = Collections.synchronizedList(mutableListOf<BookDownloadRequest>())
    private var prepared = 0
    private var latest: Deferreds? = null

    fun start() {
        server.start()
    }

    fun stop() {
        server.stop(0)
        workers.shutdownNow()
    }

    override fun prepare(response: BookDownloadResponse): PreparedBookDownload {
        val name = "download-${++prepared}"
        val deferreds = Deferreds(
            started = CompletableDeferred(),
            release = CountDownLatch(1),
            stopped = CompletableDeferred(),
        )
        when (response) {
            is BookDownloadResponse.Complete -> serveComplete(name, response)
            is BookDownloadResponse.Status -> serveStatus(name, response.code)
            is BookDownloadResponse.Redirect -> serveRedirect(name, response.target)
            is BookDownloadResponse.Truncated -> serveTruncated(name, response)
            is BookDownloadResponse.Slow -> serveSlow(name, response, deferreds)
        }
        latest = deferreds
        return PreparedBookDownload(JvmBookDownloader(), url(name))
    }

    /**
     * A source that sends the headers and a few bytes of the declared body, then
     * stalls: the reader's next read blocks on the socket until the test releases
     * the handler or the download's cancellation closes the stream.
     */
    fun prepareStalled(declaredLength: Int): PreparedBookDownload {
        val name = "stalled-${++prepared}"
        val deferreds = Deferreds(
            started = CompletableDeferred(),
            release = CountDownLatch(1),
            stopped = CompletableDeferred(),
        )
        context(name) { exchange ->
            exchange.sendResponseHeaders(HTTP_OK, declaredLength.toLong())
            val body = exchange.responseBody
            try {
                body.write(ZIP_HEAD)
                body.flush()
                deferreds.started.complete(Unit)
                deferreds.release.await()
                body.write(ByteArray(declaredLength - ZIP_HEAD.size))
                body.flush()
            } catch (_: IOException) {
                // The cancelled reader closed the connection; this is the proof the read stopped.
            } finally {
                deferreds.stopped.complete(Unit)
            }
        }
        latest = deferreds
        return PreparedBookDownload(JvmBookDownloader(), url(name))
    }

    override suspend fun awaitStarted() {
        latest().started.await()
    }

    override fun release() {
        latest().release.countDown()
    }

    override suspend fun awaitStopped() {
        withTimeout(TEST_TIMEOUT_MILLIS) { latest().stopped.await() }
    }

    override fun requests(): List<BookDownloadRequest> = requests.toList()

    private fun serveComplete(name: String, answer: BookDownloadResponse.Complete) {
        context(name) { exchange ->
            val length = answer.declaredLength
            when {
                length == null -> {
                    exchange.sendResponseHeaders(HTTP_OK, CHUNKED)
                    exchange.responseBody.use { body -> body.write(answer.bytes) }
                }

                length == 0 -> exchange.sendResponseHeaders(HTTP_OK, NO_BODY)

                else -> {
                    exchange.sendResponseHeaders(HTTP_OK, length.toLong())
                    exchange.responseBody.use { body -> body.write(answer.bytes) }
                }
            }
        }
    }

    private fun serveStatus(name: String, status: Int) {
        context(name) { exchange -> exchange.sendResponseHeaders(status, NO_BODY) }
    }

    private fun serveRedirect(name: String, target: BookDownloadResponse.Complete) {
        val targetName = "$name-target"
        serveComplete(targetName, target)
        context(name) { exchange ->
            exchange.responseHeaders.add("Location", url(targetName))
            exchange.sendResponseHeaders(FOUND, NO_BODY)
        }
    }

    private fun serveTruncated(name: String, answer: BookDownloadResponse.Truncated) {
        context(name) { exchange ->
            exchange.sendResponseHeaders(HTTP_OK, answer.declaredLength.toLong())
            exchange.responseBody.use { body -> body.write(answer.delivered) }
        }
    }

    private fun serveSlow(name: String, answer: BookDownloadResponse.Slow, deferreds: Deferreds) {
        context(name) { exchange ->
            val chunk = answer.rest
            val total = answer.firstChunk.size.toLong() + chunk.size.toLong() * SLOW_COPIES
            exchange.sendResponseHeaders(HTTP_OK, total)
            val body = exchange.responseBody
            try {
                body.write(answer.firstChunk)
                body.flush()
                deferreds.started.complete(Unit)
                deferreds.release.await()
                var written = answer.firstChunk.size.toLong()
                while (written < total) {
                    body.write(chunk)
                    body.flush()
                    written += chunk.size
                }
            } catch (_: IOException) {
                // The cancelled reader closed the connection; this is the proof the read stopped.
            } finally {
                // Do not close the body here: after a broken pipe the JDK's close can
                // wait on the failed exchange. The handler wrapper closes it instead.
                deferreds.stopped.complete(Unit)
            }
        }
    }

    private fun context(name: String, handler: (HttpExchange) -> Unit) {
        val fullUrl = url(name)
        server.createContext("/$name") { exchange ->
            requests += BookDownloadRequest(fullUrl, exchange.requestHeaders.getFirst("User-Agent"))
            try {
                handler(exchange)
            } finally {
                exchange.close()
            }
        }
    }

    private fun url(name: String): String = "http://127.0.0.1:${server.address.port}/$name"

    private fun latest(): Deferreds = checkNotNull(latest) { "prepare a download before awaiting the fixture" }

    private class Deferreds(
        val started: CompletableDeferred<Unit>,
        val release: CountDownLatch,
        val stopped: CompletableDeferred<Unit>,
    )
}

private const val HTTP_OK = 200
private const val FOUND = 302
private const val NO_BODY = -1L
private const val CHUNKED = 0L
private const val SLOW_COPIES = 512
private const val TEST_TIMEOUT_MILLIS = 15_000L

/** The stalled answer's first bytes: a ZIP local-file header, then nothing for a long time. */
private val ZIP_HEAD = byteArrayOf(0x50, 0x4B, 0x03, 0x04)

/** Enough body left unwritten that a read left to its timeout is obvious. */
private const val STALLED_REST_BYTES = 64 * 1024

/** A cancellation must return in this budget; the read timeout it replaces is 30 s. */
private const val CANCEL_BUDGET_MILLIS = 5_000L
