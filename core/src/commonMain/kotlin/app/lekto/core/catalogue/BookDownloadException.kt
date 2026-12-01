package app.lekto.core.catalogue

/**
 * Why a Catalogue download failed, in the cases a caller must tell apart
 * (issue #361). A download is an occasional action over a source the app does
 * not control, so each failure carries its own type rather than a bare
 * `IOException`: the Catalogue can say “the book is gone” for a 404, “the
 * connection dropped” for a transport failure, and “that was not an EPUB” for a
 * page that answered with HTML instead of the file.
 *
 * Cancellation is not represented here. Cancelling the coroutine is the caller's
 * choice and returns no bytes at all; a [kotlinx.coroutines.CancellationException]
 * propagates untouched.
 */
sealed class BookDownloadException(message: String, cause: Throwable? = null) : Exception(message, cause) {

    /**
     * The source answered with a non-2xx [status], e.g. a 404 for a removed book
     * or a 3xx redirect the seam refuses to follow.
     */
    class HttpStatus(val status: Int) : BookDownloadException("the download failed with HTTP $status")

    /**
     * The connection failed or closed before the whole declared body arrived.
     * A truncated body is this, never a book the importer could half-read.
     */
    class Transport(cause: Throwable? = null) :
        BookDownloadException("the connection failed before the whole EPUB arrived", cause)

    /**
     * The response did not declare a `Content-Length`, so there is no total to
     * report progress against and the transfer cannot be proved complete.
     */
    class MissingContentLength : BookDownloadException("the source did not declare the EPUB's length")

    /** The source declared and sent an empty body. */
    class EmptyBody : BookDownloadException("the source sent an empty body")

    /** The bytes do not begin with a ZIP local-file header, so they are not an EPUB. */
    class NotAnEpub : BookDownloadException("the body is not an EPUB")
}
