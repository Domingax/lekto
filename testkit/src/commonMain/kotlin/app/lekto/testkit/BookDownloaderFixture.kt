package app.lekto.testkit

import app.lekto.core.catalogue.BookDownloader

/** One request a [BookDownloader] made, so the contract can assert what reached the source. */
data class BookDownloadRequest(val url: String, val userAgent: String?)

/** A seam under test together with the URL that answers with its prepared response. */
class PreparedBookDownload(val downloader: BookDownloader, val url: String)

/**
 * What a [BookDownloaderFixture] serves for one download, in the vocabulary the
 * seam can observe. The real HTTP fixture and the in-memory fake both translate
 * this description into their own machinery, so the contract cases stay free of
 * sockets and threads.
 */
sealed interface BookDownloadResponse {

    /**
     * A complete body. [declaredLength] is the `Content-Length` the source
     * sends; `null` omits the header and must fail as a missing length.
     */
    data class Complete(val bytes: ByteArray, val declaredLength: Int? = bytes.size) : BookDownloadResponse

    /** A bare HTTP status, e.g. a 404 for a removed book. */
    data class Status(val code: Int) : BookDownloadResponse

    /**
     * A redirect to a complete body. The seam must **fail** on it rather than
     * follow it (issue #361): one tap is one request, so [target] is never asked
     * for.
     */
    data class Redirect(val target: Complete) : BookDownloadResponse

    /**
     * The source's own HTML download interstitial: a 200 page whose meta
     * refresh points back at the same address with a short-lived token, which
     * alone serves [target]. The seam must follow exactly that one handshake and
     * return [target]'s bytes (ADR-0063).
     */
    data class Interstitial(val target: Complete) : BookDownloadResponse

    /** A connection that closes after [delivered] of [declaredLength] bytes. */
    data class Truncated(val declaredLength: Int, val delivered: ByteArray) : BookDownloadResponse

    /**
     * A body that sends [firstChunk], then stalls until the test releases it, so
     * a cancellation can be observed while the transfer is in flight.
     */
    data class Slow(val firstChunk: ByteArray, val rest: ByteArray) : BookDownloadResponse
}

/**
 * The source behind a [BookDownloaderContract] case: it prepares one response,
 * names the URL that answers with it, and exposes what the seam asked for.
 *
 * The in-memory implementation lives in `testkit`; the real one lives beside the
 * JVM driver's test and answers over an in-process `HttpServer`. The contract
 * only needs these five operations, so neither implementation leaks a socket or
 * a thread into the cases.
 */
interface BookDownloaderFixture {

    /** Prepares a fresh seam and the URL whose response is [response]. */
    fun prepare(response: BookDownloadResponse): PreparedBookDownload

    /** Suspends until a [BookDownloadResponse.Slow] answer has sent its first chunk. */
    suspend fun awaitStarted()

    /** Lets a stalled [BookDownloadResponse.Slow] answer send the rest after a cancel. */
    fun release()

    /** Suspends until the source has seen a cancelled transfer stop reading. */
    suspend fun awaitStopped()

    /** Every request the seam made, in order. */
    fun requests(): List<BookDownloadRequest>
}

/** Bytes that begin with a ZIP local-file header, so the seam accepts them as an EPUB. */
val TEST_EPUB_BYTES: ByteArray = byteArrayOf(0x50, 0x4B, 0x03, 0x04) + "a catalogue EPUB".encodeToByteArray()

/** Bytes that are plainly not an EPUB, e.g. the Standard Ebooks interstitial page. */
val TEST_NOT_EPUB_BYTES: ByteArray = "<html>Your Download Has Started!</html>".encodeToByteArray()
