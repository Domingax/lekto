package app.lekto.core.offline

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import java.io.File
import java.net.InetSocketAddress
import java.nio.file.Files
import java.security.MessageDigest

/**
 * The platform model downloader (issue #370): it streams raw weights, resumes a
 * dropped transfer, restarts when a server ignores `Range`, refuses bytes that do
 * not match the pinned fingerprint, and renames only a verified file into place.
 * A transport failure keeps the partial so the next tap resumes.
 */
class JvmOfflineModelDownloaderTest :
    FunSpec({

        val roots = mutableListOf<File>()
        val servers = mutableListOf<HttpServer>()

        afterSpec {
            roots.forEach(File::deleteRecursively)
            servers.forEach { server -> server.stop(0) }
        }

        fun target(): File {
            val dir = Files.createTempDirectory("lekto-model-download").toFile().also(roots::add)
            dir.mkdirs()
            return File(dir, "Hy-MT3-1.8B-Q4_K_M.gguf")
        }

        fun part(target: File): File = File(target.parentFile, "${target.name}.part")

        fun serve(handler: (HttpExchange) -> Unit): HttpServer {
            val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
            server.createContext("/model.gguf") { exchange -> handler(exchange) }
            server.start()
            servers += server
            return server
        }

        fun respond(exchange: HttpExchange, status: Int, body: ByteArray) {
            exchange.sendResponseHeaders(status, body.size.toLong())
            exchange.responseBody.use { it.write(body) }
        }

        fun url(server: HttpServer): String = "http://127.0.0.1:${server.address.port}/model.gguf"

        fun sha256(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes)
            .joinToString("") { byte -> (byte.toInt() and 0xFF).toString(16).padStart(2, '0') }

        test("a fresh download streams the model, verifies it and installs it atomically") {
            val body = ByteArray(16_384) { index -> index.toByte() }
            val server = serve { exchange -> respond(exchange, 200, body) }
            val destination = target()
            val progress = mutableListOf<OfflineDownloadProgress>()

            val result = JvmOfflineModelDownloader()
                .download(url(server), destination.path, sha256(body), body.size.toLong()) { progress += it }

            result shouldBe OfflineDownloadResult.Installed
            destination.readBytes() shouldBe body
            part(destination).exists() shouldBe false
            progress.first().shouldBeInstanceOf<OfflineDownloadProgress.Downloading>()
            progress.last() shouldBe OfflineDownloadProgress.Verifying
        }

        test("a dropped transfer resumes from the bytes already on disk with a Range request") {
            val body = ByteArray(8_192) { index -> index.toByte() }
            val half = body.size / 2
            val destination = target()
            part(destination).writeBytes(body.copyOfRange(0, half))
            var requestedRange: String? = null
            var requestedStatus = 0
            val server = serve { exchange ->
                requestedRange = exchange.requestHeaders.getFirst("Range")
                requestedStatus = 206
                respond(exchange, 206, body.copyOfRange(half, body.size))
            }

            val result = JvmOfflineModelDownloader()
                .download(url(server), destination.path, sha256(body), body.size.toLong()) {}

            result shouldBe OfflineDownloadResult.Installed
            requestedRange shouldBe "bytes=$half-"
            requestedStatus shouldBe 206
            destination.readBytes() shouldBe body
        }

        test("a server that ignores Range restarts the download at zero rather than appending") {
            val body = ByteArray(4_096) { index -> index.toByte() }
            val destination = target()
            part(destination).writeBytes(ByteArray(1_024) { 7 })
            val server = serve { exchange -> respond(exchange, 200, body) }

            val result = JvmOfflineModelDownloader()
                .download(url(server), destination.path, sha256(body), body.size.toLong()) {}

            result shouldBe OfflineDownloadResult.Installed
            destination.readBytes() shouldBe body
        }

        test("a 416 for a complete part verifies and installs it") {
            val body = ByteArray(4_096) { index -> index.toByte() }
            val destination = target()
            part(destination).writeBytes(body)
            val server = serve { exchange -> respond(exchange, 416, ByteArray(0)) }

            val result = JvmOfflineModelDownloader()
                .download(url(server), destination.path, sha256(body), body.size.toLong()) {}

            result shouldBe OfflineDownloadResult.Installed
            destination.readBytes() shouldBe body
        }

        test("bytes that do not match the fingerprint are refused and the partial is deleted") {
            val body = "tampered".encodeToByteArray()
            val server = serve { exchange -> respond(exchange, 200, body) }
            val destination = target()

            val result = JvmOfflineModelDownloader()
                .download(url(server), destination.path, "0".repeat(64), body.size.toLong()) {}

            result shouldBe OfflineDownloadResult.Failed
            destination.exists() shouldBe false
            part(destination).exists() shouldBe false
        }

        test("a download that cannot fit is refused before the request is made") {
            var requested = false
            val destination = target()
            val server = serve { exchange ->
                requested = true
                respond(exchange, 200, ByteArray(0))
            }

            val result = JvmOfflineModelDownloader()
                .download(url(server), destination.path, "0".repeat(64), Long.MAX_VALUE) {}

            result.shouldBeInstanceOf<OfflineDownloadResult.NoSpace>()
            requested shouldBe false
            destination.exists() shouldBe false
        }

        test("a failed response keeps the partial so the next attempt resumes") {
            val destination = target()
            val partial = ByteArray(1_024) { index -> index.toByte() }
            part(destination).writeBytes(partial)
            val server = serve { exchange -> respond(exchange, 500, ByteArray(0)) }

            val result = JvmOfflineModelDownloader()
                .download(url(server), destination.path, "0".repeat(64), 8_192) {}

            result shouldBe OfflineDownloadResult.Failed
            destination.exists() shouldBe false
            part(destination).readBytes() shouldBe partial
        }

        test("a successful install replaces an older file only after the new bytes verify") {
            val old = "old model".encodeToByteArray()
            val body = "new model".encodeToByteArray()
            val destination = target().apply { writeBytes(old) }
            val server = serve { exchange -> respond(exchange, 200, body) }

            JvmOfflineModelDownloader()
                .download(url(server), destination.path, sha256(body), body.size.toLong()) {}

            destination.readBytes() shouldBe body
        }

        test("a refused install leaves the previous file in place") {
            val old = "old model".encodeToByteArray()
            val destination = target().apply { writeBytes(old) }
            val server = serve { exchange -> respond(exchange, 200, "tampered".encodeToByteArray()) }

            val result = JvmOfflineModelDownloader()
                .download(url(server), destination.path, "0".repeat(64), "tampered".length.toLong()) {}

            result shouldBe OfflineDownloadResult.Failed
            destination.readBytes() shouldBe old
        }
    })
