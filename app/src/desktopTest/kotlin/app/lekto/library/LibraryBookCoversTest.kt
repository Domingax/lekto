package app.lekto.library

import java.io.File
import java.util.Base64
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/**
 * The real [BookCoverLoader.Decoding] over a stored cover's address (issue #259,
 * #408): a valid image decodes through the desktop's Skia seam, and a row with no
 * address — or one that is not an image — keeps its language plaque. The UI
 * suite uses a stand-in loader; this one crosses the decode the app performs.
 */
class LibraryBookCoversTest {

    @Test
    fun aStoredCoverDecodesAndAnAbsentAddressStaysNull() {
        val cover = File.createTempFile("lekto-cover", ".bin")
        try {
            cover.writeBytes(ONE_PIXEL_PNG)

            assertNotNull(BookCoverLoader.Decoding.load(cover.absolutePath))
            assertNull(BookCoverLoader.Decoding.load(null))
            assertNull(BookCoverLoader.Decoding.load("${cover.absolutePath}.missing"))
        } finally {
            cover.delete()
        }
    }

    private companion object {
        /** A real 1 × 1 PNG: what an import stores, not a header stub. */
        val ONE_PIXEL_PNG: ByteArray = Base64.getDecoder().decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNk+M9QDwADhgGAWjR9awAAAABJRU5ErkJggg==",
        )
    }
}
