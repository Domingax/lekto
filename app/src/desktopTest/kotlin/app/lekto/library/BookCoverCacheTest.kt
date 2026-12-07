package app.lekto.library

import androidx.compose.ui.graphics.ImageBitmap
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/**
 * The shelf's bounded cover cache (issue #418): a cover is decoded once while it
 * stays cached, a long scroll evicts the least recently used covers, and a failed
 * decode is not remembered, so a later visit can try again.
 */
@Suppress("MagicNumber")
class BookCoverCacheTest {

    @Test
    fun theSameCoverIsDecodedOnce() = runBlocking {
        var decodes = 0
        val loader = CachedBookCoverLoader(decode = {
            decodes++
            aCover()
        }, capacity = 2)

        assertNotNull(loader.load("cover-a"))
        assertNotNull(loader.load("cover-a"))
        assertNull(loader.load(null))

        assertEquals(1, decodes, "a cover that stays cached is decoded once")
    }

    @Test
    fun theCacheEvictsTheLeastRecentlyUsedCover() = runBlocking {
        var decodes = 0
        val loader = CachedBookCoverLoader(decode = {
            decodes++
            aCover()
        }, capacity = 2)

        loader.load("a")
        loader.load("b")
        loader.load("a") // a is now the most recent
        loader.load("c") // evicts b
        loader.load("b") // b is decoded again
        assertEquals(4, decodes)

        loader.load("a") // evicts c, decodes a again
        assertEquals(5, decodes)

        loader.load("b") // b is still cached
        assertEquals(5, decodes, "a cache hit does not decode")
    }

    @Test
    fun aFailedDecodeIsNotCached() = runBlocking {
        var decodes = 0
        val loader = CachedBookCoverLoader(decode = {
            decodes++
            null
        }, capacity = 2)

        assertNull(loader.load("missing"))
        assertNull(loader.load("missing"))

        assertEquals(2, decodes, "a failure is retried rather than remembered")
    }

    private fun aCover(): ImageBitmap = ImageBitmap(width = 2, height = 3)
}
