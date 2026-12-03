package app.lekto.core.offline

import app.lekto.core.http.withHttpResponse
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.DigestInputStream
import java.security.MessageDigest

/**
 * The platform [OfflineModelDownloader] (issue #370): it streams the model's raw
 * weights into a `.part` sibling, resumes a dropped transfer with `Range`, checks
 * the pinned SHA-256 over the bytes it is about to install, and renames the file
 * into place atomically. The whole model never sits on the heap.
 *
 * A transport failure keeps the partial file so the next tap resumes; a
 * fingerprint mismatch deletes it, because bytes the manifest did not vouch for
 * can never become the installed model. A disk that cannot hold the remaining
 * bytes is reported as [OfflineDownloadResult.NoSpace] before the request is made.
 */
class JvmOfflineModelDownloader : OfflineModelDownloader {

    @Suppress("TooGenericExceptionCaught") // A downloader reports every failure as an outcome, never a throw.
    override fun download(
        url: String,
        destination: String,
        sha256: String,
        expectedBytes: Long,
        onProgress: (OfflineDownloadProgress) -> Unit,
    ): OfflineDownloadResult {
        val target = File(destination)
        target.parentFile?.mkdirs()
        val part = File(target.parentFile, "${target.name}.part")
        return try {
            val already = part.length()
            val remaining = (expectedBytes - already).coerceAtLeast(0)
            val free = target.parentFile?.usableSpace ?: 0L
            if (free < remaining) return OfflineDownloadResult.NoSpace(free)
            transfer(url, part, already, expectedBytes, onProgress)
            verifyAndInstall(part, target, sha256, expectedBytes, onProgress)
        } catch (_: IOException) {
            // A transport failure leaves the partial in place, so the next attempt resumes.
            OfflineDownloadResult.Failed
        } catch (_: Exception) {
            OfflineDownloadResult.Failed
        }
    }

    /** One request, appending a `206`, restarting a `200` and accepting a `416` as already complete. */
    // A transfer's address, its partial file, its resume offset, its total and its listener.
    @Suppress("LongParameterList")
    private fun transfer(
        url: String,
        part: File,
        already: Long,
        expectedBytes: Long,
        onProgress: (OfflineDownloadProgress) -> Unit,
    ) {
        val range = if (already > 0) mapOf("Range" to "bytes=$already-") else emptyMap()
        withHttpResponse(url, headers = range) { response ->
            when (response.status) {
                HTTP_OK -> write(response.stream, part, append = false, expectedBytes, onProgress)
                HTTP_PARTIAL -> write(response.stream, part, append = true, expectedBytes, onProgress)
                HTTP_RANGE_NOT_SATISFIABLE -> Unit
                else -> throw IOException("the download failed with HTTP ${response.status}")
            }
        }
    }

    /** Copies the body into [part], reporting the bytes written out of the model's total. */
    // The body, its file, whether it appends, the total and the listener are one write.
    @Suppress("LongParameterList")
    private fun write(
        stream: InputStream,
        part: File,
        append: Boolean,
        expectedBytes: Long,
        onProgress: (OfflineDownloadProgress) -> Unit,
    ) {
        FileOutputStream(part, append).buffered().use { output ->
            var written = if (append) part.length() else 0L
            onProgress(OfflineDownloadProgress.Downloading(written, expectedBytes))
            val buffer = ByteArray(BUFFER_BYTES)
            while (true) {
                val read = stream.read(buffer)
                if (read < 0) return
                output.write(buffer, 0, read)
                written += read
                onProgress(OfflineDownloadProgress.Downloading(written, expectedBytes))
            }
        }
    }

    /** Hashes the complete part and installs it, or deletes a part the fingerprint refuses. */
    // Each branch is a refusal gate: a short part resumes, an overlong or foreign one is dropped.
    @Suppress("LongParameterList", "ReturnCount")
    private fun verifyAndInstall(
        part: File,
        target: File,
        sha256: String,
        expectedBytes: Long,
        onProgress: (OfflineDownloadProgress) -> Unit,
    ): OfflineDownloadResult {
        val length = part.length()
        if (length < expectedBytes) return OfflineDownloadResult.Failed
        if (length > expectedBytes) return refuse(part)
        onProgress(OfflineDownloadProgress.Verifying)
        if (!part.sha256().equals(sha256, ignoreCase = true)) return refuse(part)
        Files.move(
            part.toPath(),
            target.toPath(),
            StandardCopyOption.ATOMIC_MOVE,
            StandardCopyOption.REPLACE_EXISTING,
        )
        return OfflineDownloadResult.Installed
    }

    /**
     * Drops a partial whose bytes can never be installed, so a later attempt starts
     * clean. A filesystem that refuses the delete leaves the refused bytes in place;
     * the next attempt verifies and refuses them again, and either way nothing is
     * installed.
     */
    private fun refuse(part: File): OfflineDownloadResult {
        if (part.exists() && !part.delete()) {
            return OfflineDownloadResult.Failed
        }
        return OfflineDownloadResult.Failed
    }

    private companion object {
        const val HTTP_OK = 200
        const val HTTP_PARTIAL = 206
        const val HTTP_RANGE_NOT_SATISFIABLE = 416
    }
}

/** The SHA-256 of the file, streamed, so a 1.26 GB model is hashed without being loaded. */
private fun File.sha256(): String {
    val digest = MessageDigest.getInstance(SHA_256)
    inputStream().buffered().use { input ->
        DigestInputStream(input, digest).use { stream ->
            val buffer = ByteArray(BUFFER_BYTES)
            var read = stream.read(buffer)
            while (read >= 0) read = stream.read(buffer)
        }
    }
    return digest.digest().toHex()
}

/** The digest as the manifest writes it: lower-case hex, no separators. */
private fun ByteArray.toHex(): String = buildString(size * 2) {
    for (byte in this@toHex) {
        val value = byte.toInt() and BYTE_MASK
        append(HEX_DIGITS[value ushr NIBBLE_BITS])
        append(HEX_DIGITS[value and NIBBLE_MASK])
    }
}

private const val SHA_256 = "SHA-256"
private const val BUFFER_BYTES = 64 * 1024
private const val HEX_DIGITS = "0123456789abcdef"
private const val BYTE_MASK = 0xFF
private const val NIBBLE_MASK = 0x0F
private const val NIBBLE_BITS = 4
