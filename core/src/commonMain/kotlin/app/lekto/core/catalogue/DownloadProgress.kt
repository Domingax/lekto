package app.lekto.core.catalogue

/**
 * How much of a Catalogue download has arrived: [bytesRead] of [totalBytes], the
 * length the source declared.
 *
 * Progress is reported as the body arrives, so the Catalogue can show a real
 * determinate bar rather than a spinner (issue #361). The sequence is monotonic
 * and its last step is the whole length, which also makes an empty or
 * Content-Length-less body a typed failure rather than a progress bar that
 * never fills.
 */
data class DownloadProgress(val bytesRead: Long, val totalBytes: Long) {
    init {
        require(totalBytes > 0) { "a download's total length must be positive, was $totalBytes" }
        require(bytesRead in 0..totalBytes) {
            "a download's progress must be within 0..$totalBytes, was $bytesRead"
        }
    }
}
