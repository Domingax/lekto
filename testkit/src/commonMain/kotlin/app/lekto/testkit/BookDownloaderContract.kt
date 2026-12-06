package app.lekto.testkit

import app.lekto.core.catalogue.BookDownloadException
import app.lekto.core.catalogue.BookDownloader
import app.lekto.core.catalogue.DownloadProgress
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/**
 * The specification of the [BookDownloader] seam, as executable cases
 * (issue #361; ADR-0055). It is framework-free, so the in-memory fake runs it in
 * `core/commonTest` and the JVM driver runs it over an in-process HTTP server in
 * `core/jvmTest` — the same behaviours, so a future source's driver cannot
 * silently differ.
 *
 * The cases pin the acceptance criteria the Catalogue depends on: the body's
 * bytes and a progress sequence ending at the whole length, one request that
 * names the app, a redirect that fails the download rather than becoming a
 * second request, the source's own same-path download interstitial that is
 * followed exactly once (ADR-0063), and a distinct failure for a 404, a missing
 * length, an empty body, a non-EPUB body and a closed connection. Cancellation
 * is observed through the seam alone: the coroutine is cancelled once the client
 * itself has reported progress — not merely once the source started writing —
 * the call returns nothing, and the source sees the read stop.
 *
 * Each case prepares a fresh seam and answer from [fixture], so cases cannot
 * leak state into one another.
 */
class BookDownloaderContract(private val fixture: BookDownloaderFixture) {

    /** Every behaviour the seam promises, as `(name, body)` pairs. */
    fun cases(): List<SuspendContractCase> = listOf(
        SuspendContractCase("the body's bytes are returned and progress ends at its length") { returnsBody() },
        SuspendContractCase("the request names the app and a contact address") { namesTheApp() },
        SuspendContractCase("a missing Content-Length fails as such") { requiresLength() },
        SuspendContractCase("an empty body fails as empty") { rejectsEmpty() },
        SuspendContractCase("a body that is not an EPUB is refused") { rejectsNonEpub() },
        SuspendContractCase("an HTTP error status fails as a status") { rejectsStatus() },
        SuspendContractCase("a redirect fails without a second request") { rejectsRedirect() },
        SuspendContractCase("the source's own download interstitial is followed once") { followsInterstitial() },
        SuspendContractCase("a closed connection fails as a transport failure") { rejectsClosed() },
        SuspendContractCase("cancelling stops the transfer and returns nothing") { cancels() },
    )

    private suspend fun returnsBody() {
        val prepared = fixture.prepare(BookDownloadResponse.Complete(TEST_EPUB_BYTES))
        val steps = mutableListOf<DownloadProgress>()

        val bytes = prepared.downloader.download(prepared.url) { progress -> steps += progress }

        expectTrue(bytes.contentEquals(TEST_EPUB_BYTES), "the downloaded bytes")
        expectTrue(steps.isNotEmpty(), "a completed download must report progress")
        expectTrue(
            steps.zipWithNext().all { (earlier, later) -> earlier.bytesRead <= later.bytesRead },
            "progress must not go backwards",
        )
        val whole = DownloadProgress(TEST_EPUB_BYTES.size.toLong(), TEST_EPUB_BYTES.size.toLong())
        expectEquals(whole, steps.last(), "the last progress step")
    }

    private suspend fun namesTheApp() {
        val prepared = fixture.prepare(BookDownloadResponse.Complete(TEST_EPUB_BYTES))

        prepared.downloader.download(prepared.url)

        val requests = fixture.requests().filter { request -> request.url == prepared.url }
        expectEquals(1, requests.size, "one request per tap")
        val userAgent = requests.single().userAgent.orEmpty()
        expectEquals(BookDownloader.USER_AGENT, userAgent, "the request's User-Agent")
        expectTrue(userAgent.contains("Lekto/"), "the User-Agent must name the app")
        expectTrue(userAgent.contains("@"), "the User-Agent must carry a contact address")
    }

    private suspend fun requiresLength() {
        val prepared = fixture.prepare(BookDownloadResponse.Complete(TEST_EPUB_BYTES, declaredLength = null))

        expectFails<BookDownloadException.MissingContentLength>("a response with no Content-Length") {
            prepared.downloader.download(prepared.url)
        }
    }

    private suspend fun rejectsEmpty() {
        val prepared = fixture.prepare(BookDownloadResponse.Complete(ByteArray(0)))

        expectFails<BookDownloadException.EmptyBody>("an empty body") {
            prepared.downloader.download(prepared.url)
        }
    }

    private suspend fun rejectsNonEpub() {
        val prepared = fixture.prepare(BookDownloadResponse.Complete(TEST_NOT_EPUB_BYTES))

        expectFails<BookDownloadException.NotAnEpub>("a body that is not an EPUB") {
            prepared.downloader.download(prepared.url)
        }
    }

    private suspend fun rejectsStatus() {
        val prepared = fixture.prepare(BookDownloadResponse.Status(NOT_FOUND))

        val failure = expectFails<BookDownloadException.HttpStatus>("a 404") {
            prepared.downloader.download(prepared.url)
        }
        expectEquals(NOT_FOUND, failure.status, "the HTTP status")
    }

    private suspend fun rejectsRedirect() {
        val prepared = fixture.prepare(BookDownloadResponse.Redirect(BookDownloadResponse.Complete(TEST_EPUB_BYTES)))
        val before = fixture.requests().size

        val failure = expectFails<BookDownloadException.HttpStatus>("a redirect") {
            prepared.downloader.download(prepared.url)
        }
        expectEquals(REDIRECT, failure.status, "the redirect's status")
        expectEquals(1, fixture.requests().size - before, "a redirect must not cost a second request")
    }

    private suspend fun followsInterstitial() {
        val prepared = fixture.prepare(
            BookDownloadResponse.Interstitial(BookDownloadResponse.Complete(TEST_EPUB_BYTES)),
        )
        val steps = mutableListOf<DownloadProgress>()

        val bytes = prepared.downloader.download(prepared.url) { progress -> steps += progress }

        expectTrue(bytes.contentEquals(TEST_EPUB_BYTES), "the downloaded bytes")
        val requests = fixture.requests().filter { request ->
            request.url == prepared.url || request.url.startsWith("${prepared.url}?")
        }
        expectEquals(2, requests.size, "the interstitial and the tokened file")
        expectTrue(requests[0].url == prepared.url, "the first request is the entry's address")
        expectTrue(requests[1].url != requests[0].url, "the follow must use the interstitial's own address")
        expectEquals(BookDownloader.USER_AGENT, requests[1].userAgent.orEmpty(), "the follow's User-Agent")
        expectTrue(steps.isNotEmpty(), "a completed handshake must report progress")
        expectTrue(
            steps.all { step -> step.bytesRead <= TEST_EPUB_BYTES.size },
            "progress must count the EPUB, never the interstitial page",
        )
        val whole = DownloadProgress(TEST_EPUB_BYTES.size.toLong(), TEST_EPUB_BYTES.size.toLong())
        expectEquals(whole, steps.last(), "the last progress step")
    }

    private suspend fun rejectsClosed() {
        val delivered = TEST_EPUB_BYTES.copyOfRange(0, TEST_EPUB_BYTES.size / 2)
        val prepared = fixture.prepare(
            BookDownloadResponse.Truncated(declaredLength = TEST_EPUB_BYTES.size, delivered = delivered),
        )

        expectFails<BookDownloadException.Transport>("a connection closed before the declared body") {
            prepared.downloader.download(prepared.url)
        }
    }

    private suspend fun cancels() {
        val body = TEST_EPUB_BYTES + ByteArray(SLOW_BODY_BYTES)
        val prepared = fixture.prepare(
            BookDownloadResponse.Slow(
                firstChunk = body.copyOfRange(0, body.size / 2),
                rest = body.copyOfRange(body.size / 2, body.size),
            ),
        )
        val steps = Channel<DownloadProgress>(Channel.UNLIMITED)
        val firstStep = CompletableDeferred<Unit>()
        var returned: ByteArray? = null

        coroutineScope {
            val transfer = launch {
                returned = prepared.downloader.download(prepared.url) { progress ->
                    steps.trySend(progress)
                    firstStep.complete(Unit)
                }
            }
            fixture.awaitStarted()
            // The source writing its first chunk is not the same instant as the
            // client delivering a progress callback. Wait for the client's own
            // step, so the cancel always lands inside a transfer that has reported
            // progress rather than in the gap before its first callback.
            firstStep.await()
            transfer.cancel()
            transfer.join()
            fixture.release()
        }
        fixture.awaitStopped()
        steps.close()

        val recorded = steps.recorded()
        expectTrue(returned == null, "a cancelled download must return nothing")
        expectTrue(recorded.isNotEmpty(), "a cancelled download must have started")
        expectTrue(
            recorded.last().bytesRead < recorded.last().totalBytes,
            "cancellation must stop before the whole body",
        )
    }

    private companion object {
        const val NOT_FOUND = 404

        /** The status a redirect answers with (temporary or permanent, both refused). */
        const val REDIRECT = 302

        /** A rest chunk large enough that a stalled transfer leaves no doubt about where it stopped. */
        const val SLOW_BODY_BYTES = 128 * 1024
    }
}

/**
 * Every step the channel buffered, in order. The channel makes the callback safe
 * on whichever thread the seam reports progress from, which a plain list is not.
 */
private fun Channel<DownloadProgress>.recorded(): List<DownloadProgress> {
    val drained = mutableListOf<DownloadProgress>()
    while (true) {
        val step = tryReceive().getOrNull() ?: return drained
        drained += step
    }
}
