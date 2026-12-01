package app.lekto.core.catalogue

import app.lekto.core.http.withHttpResponse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.util.Locale

/**
 * The **Catalogue**'s cover bytes on the JVM: an app-private disk cache and one
 * HTTPS read per URL that is not cached yet.
 *
 * A cover is decoration, so every failure — offline, a non-2xx answer, a body
 * that is not an image, a cache that cannot be written — answers `null` rather
 * than surfacing on the reader's screen. The app then keeps the **Catalogue
 * plate** that was already underneath.
 *
 * The cache lives under [cacheRoot], app-private and never the **Vault**, so a
 * cover never syncs and clearing the platform's cache costs only a second
 * download. The request carries [BookDownloader.USER_AGENT], the same contact
 * address every other source request uses, and it reads only the URL it was
 * given.
 */
@Suppress("InjectDispatcher") // This adapter moves the blocking read off its caller; no test drives it in virtual time.
class JvmCatalogueCoverSource(private val cacheRoot: File) {

    /** The bytes at [url], from the cache when present and otherwise from the source. */
    suspend fun bytes(url: String): ByteArray? = withContext(Dispatchers.IO) {
        val file = cacheFile(url)
        val cached = read(file)
        if (cached != null) return@withContext cached
        val fetched = fetch(url) ?: return@withContext null
        write(file, fetched)
        fetched
    }

    /** The cached bytes at [file], or `null` when it is absent or unreadable. */
    private fun read(file: File): ByteArray? = runCatching {
        file.takeIf(File::isFile)?.readBytes()?.takeIf { bytes -> bytes.isNotEmpty() }
    }.getOrNull()

    /** Removes [url]'s cached bytes when the platform cannot decode them. */
    fun discard(url: String) {
        runCatching { cacheFile(url).delete() }
    }

    /** The source's bytes, or `null` on any status, transport or size failure. */
    private fun fetch(url: String): ByteArray? = runCatching {
        withHttpResponse(url, BookDownloader.USER_AGENT) { response ->
            if (response.status !in HTTP_OK until HTTP_REDIRECT) return@withHttpResponse null
            response.stream.readBytes().takeIf { bytes -> bytes.size in 1..MAX_COVER_BYTES }
        }
    }.getOrNull()

    /** Writes [bytes] at [file] through a sibling temp file, so a reader never opens half an image. */
    private fun write(file: File, bytes: ByteArray) {
        runCatching {
            file.parentFile?.mkdirs()
            val temp = File(file.parentFile, "${file.name}.part")
            temp.writeBytes(bytes)
            Files.move(
                temp.toPath(),
                file.toPath(),
                StandardCopyOption.REPLACE_EXISTING,
                StandardCopyOption.ATOMIC_MOVE,
            )
        }.onFailure { runCatching { file.parentFile?.resolve("${file.name}.part")?.delete() } }
    }

    /** A stable, filesystem-safe name for [url] under the cover cache. */
    private fun cacheFile(url: String): File = File(File(cacheRoot, DIRECTORY), "${digest(url)}.img")

    private fun digest(url: String): String = MessageDigest.getInstance("SHA-256")
        .digest(url.encodeToByteArray())
        .joinToString("") { byte -> "%02x".format(Locale.ROOT, byte.toInt() and BYTE_MASK) }

    private companion object {
        const val DIRECTORY = "catalogue-covers"
        const val HTTP_OK = 200
        const val HTTP_REDIRECT = 300
        const val BYTE_MASK = 0xFF

        /** A 2x portrait cover is well under 100 KB; anything near this is not one. */
        const val MAX_COVER_BYTES = 2 * 1024 * 1024
    }
}
