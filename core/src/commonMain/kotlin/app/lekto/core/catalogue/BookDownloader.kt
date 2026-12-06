package app.lekto.core.catalogue

/**
 * Downloads the EPUB a **Catalogue Entry** names (issue #361; ADR-0055,
 * ADR-0063). It is the **Catalogue**'s one HTTP seam: the screens call it on a
 * reader's tap, and it never prefetches, retries or walks links. One tap means
 * one request for a source that serves the file directly, because the sources
 * rate-limit downloads and one of them bans a client that follows an arbitrary
 * link. A redirect is therefore a failure, not a hop: it is reported as
 * [BookDownloadException.HttpStatus] with a 3xx status.
 *
 * The one exception is the source's own download interstitial: Standard Ebooks
 * now answers even the resolved `?source=download` address with an HTML page
 * whose meta refresh points back at the same path with a short-lived
 * `download-token`. The driver may follow exactly that one same-origin,
 * same-path refresh; it is not an arbitrary link, and a second page remains
 * [BookDownloadException.NotAnEpub] rather than a third request (ADR-0063).
 *
 * [download] returns the body's bytes and reports each transfer step to
 * [onProgress]; the last step carries the whole length. The call is suspend and
 * cancellable: cancelling the coroutine stops the read between chunks and closes
 * the response stream, so a source that stalls mid-body is abandoned at once
 * rather than at the read timeout, and the call returns nothing — a cancelled tap
 * leaves no partial book behind.
 *
 * A failure is a typed [BookDownloadException], not a bare `IOException`: an
 * HTTP status, a transport failure or closed connection, a response without a
 * `Content-Length`, an empty body, or bytes that are not an EPUB are each told
 * apart by the caller.
 *
 * The Standard Ebooks adapter writes the resolved `?source=download` URL into
 * `fileUrl` (the spike's finding); this seam downloads exactly the URL it is
 * given rather than rewriting it for one source. Since 2026-12-06 that address
 * answers with the source's own token handshake, which the driver follows once
 * as described above; the catalogue pipeline cannot embed the token because it
 * is minted per request.
 */
interface BookDownloader {

    /**
     * Downloads [url] and returns the whole body. [onProgress] receives the
     * running [DownloadProgress] after each chunk; its last step is the body's
     * whole length.
     */
    suspend fun download(url: String, onProgress: (DownloadProgress) -> Unit = {}): ByteArray

    companion object {
        /**
         * Names the app and a contact address, as the Standard Ebooks spike
         * requires. It deliberately carries none of the tokens (`bot`, `curl`,
         * `java`, …) the source classifies as a crawler.
         */
        const val USER_AGENT: String = "Lekto/0.1 (+https://github.com/Domingax/lekto; domingax@etik.com)"

        /**
         * Whether [bytes] start with a ZIP local-file header (`PK\u0003\u0004`),
         * the signature every EPUB carries. The downloader checks it before
         * handing bytes to the importer, so an HTML interstitial or an error
         * page fails here as [BookDownloadException.NotAnEpub].
         */
        fun isEpub(bytes: ByteArray): Boolean = bytes.size >= ZIP_LOCAL_HEADER.size &&
            ZIP_LOCAL_HEADER.indices.all { index -> bytes[index] == ZIP_LOCAL_HEADER[index] }

        private val ZIP_LOCAL_HEADER: ByteArray = byteArrayOf(0x50, 0x4B, 0x03, 0x04)
    }
}
