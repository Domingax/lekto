package app.lekto.core.http

import java.io.InputStream

/**
 * A 2xx-or-error answer from [withHttpResponse]: the [status] the source sent
 * (the final one when the caller asked for redirects to be followed), the
 * declared [contentLength] (`-1` when the source did not send one), the
 * [contentType] header (`null` when the source did not send one) and the body
 * [stream]. For a non-2xx answer [stream] is empty; the caller decides whether to
 * read the status or fail.
 */
internal class HttpGetResponse(
    val status: Int,
    val contentLength: Long,
    val contentType: String?,
    val stream: InputStream,
)
