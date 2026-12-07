package app.lekto.catalogue

import androidx.compose.ui.graphics.ImageBitmap
import app.lekto.core.catalogue.BookDownloader
import app.lekto.core.catalogue.JvmCatalogueCoverSource
import app.lekto.reader.decodeImageBitmap
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import java.net.InetSocketAddress
import java.nio.file.Files
import java.util.Base64
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame

/**
 * The desktop cover seam (docs/design.md §7.9): an in-process source serves one
 * tiny PNG, the two-platform byte source writes it to the app-private cache, Skia
 * decodes it, and a second loader over the same cache reads the bytes without
 * another request. A 404 and bytes that are not an image both answer `null`, so
 * the screen keeps the **Catalogue plate** rather than a hole.
 */
@Suppress("MagicNumber")
class CatalogueCoversTest {

    private val requests = AtomicInteger()
    private val agents = mutableListOf<String?>()
    private val cacheRoot = Files.createTempDirectory("lekto-catalogue-covers").toFile()
    private val server: HttpServer = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
        createContext("/cover.png") { exchange ->
            requests.incrementAndGet()
            agents += exchange.requestHeaders.getFirst("User-Agent")
            exchange.respond(200, TINY_PNG)
        }
        createContext("/not-an-image") { exchange ->
            requests.incrementAndGet()
            exchange.respond(200, "not an image".encodeToByteArray())
        }
        createContext("/missing") { exchange ->
            requests.incrementAndGet()
            exchange.respond(404, ByteArray(0))
        }
        start()
    }

    @AfterTest
    fun stop() {
        server.stop(0)
        cacheRoot.deleteRecursively()
    }

    @Test
    fun aCoverIsFetchedWithTheContactAgentDecodedAndServedFromDiskOnTheNextRun() = runBlocking {
        val url = "http://127.0.0.1:${server.address.port}/cover.png"
        val first = loader()
        val image = assertNotNull(first.load(url))

        assertEquals(1, requests.get())
        assertEquals(BookDownloader.USER_AGENT, agents.single())
        assertEquals(1, image.width)
        assertEquals(1, image.height)
        assertEquals(1, cacheRoot.resolve("catalogue-covers").listFiles()?.size)

        // A new loader keeps only the disk cache: the source is never asked again.
        val second = loader()
        assertNotNull(second.load(url))
        assertEquals(1, requests.get())
    }

    @Test
    fun theDecodedCoverCacheIsBounded() = runBlocking {
        var decodes = 0
        val loader = CachedCatalogueCoverLoader(
            bytes = { TINY_PNG },
            decode = {
                decodes++
                ImageBitmap(width = 1, height = 1)
            },
            capacity = 2,
        )

        listOf("a", "b", "c", "a").forEach { url -> loader.load(url) }
        assertEquals(4, decodes, "a cover evicted by a later one is decoded again")

        loader.load("c")
        assertEquals(4, decodes, "a cover still cached is not decoded again")

        loader.load("b")
        assertEquals(5, decodes, "the least recently used cover was the one evicted")
    }

    @Test
    fun concurrentLoadsOfOneCoverDecodeOnce() = runTest {
        val gate = CompletableDeferred<Unit>()
        var decodes = 0
        val loader = CachedCatalogueCoverLoader(
            bytes = {
                gate.await()
                TINY_PNG
            },
            decode = {
                decodes++
                ImageBitmap(width = 1, height = 1)
            },
            capacity = 2,
        )

        val first = async { loader.load("same") }
        val second = async { loader.load("same") }
        runCurrent()
        gate.complete(Unit)

        val cover = assertNotNull(first.await())
        assertSame(cover, second.await(), "both callers receive the one decoded cover")
        assertEquals(1, decodes, "one cover in flight is decoded once")
    }

    @Test
    fun aNon2xxAnswerIsNoCover() = runBlocking {
        val url = "http://127.0.0.1:${server.address.port}/missing"

        assertNull(loader().load(url))
    }

    @Test
    fun bytesThatAreNotAnImageAreNoCoverAndAreNotKept() = runBlocking {
        val url = "http://127.0.0.1:${server.address.port}/not-an-image"

        assertNull(loader().load(url))
        assertNull(
            cacheRoot.resolve("catalogue-covers").listFiles()?.firstOrNull { file ->
                file.name.endsWith(".img")
            },
        )
    }

    private fun loader(): CatalogueCoverLoader {
        val source = JvmCatalogueCoverSource(cacheRoot)
        return CachedCatalogueCoverLoader(
            bytes = source::bytes,
            decode = ::decodeImageBitmap,
            discard = source::discard,
        )
    }

    private fun HttpExchange.respond(status: Int, body: ByteArray) {
        sendResponseHeaders(status, body.size.toLong())
        responseBody.use { stream -> stream.write(body) }
    }

    private companion object {
        /** A 1 × 1 transparent PNG, enough for Skia to decode. */
        val TINY_PNG: ByteArray = Base64.getDecoder().decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAFgwJ/lK3c9QAAAABJRU5ErkJggg==",
        )
    }
}
