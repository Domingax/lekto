package app.lekto.library

import kotlinx.coroutines.runBlocking
import java.awt.image.BufferedImage
import java.io.File
import java.util.Base64
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The real [BookCoverLoader.Decoding] over a stored cover's address (issues #259,
 * #408, #418): a valid image decodes through the desktop's Skia seam, a row with
 * no address — or one that is not an image — keeps its language plaque, and a
 * large source is scaled to the shelf's target width instead of allocating its
 * full size.
 */
class LibraryBookCoversTest {

    @Test
    fun aStoredCoverDecodesAndAnAbsentAddressStaysNull() = runBlocking {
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

    @Test
    fun aLargeCoverIsScaledDownToTheShelfTarget() = runBlocking {
        val cover = File.createTempFile("lekto-cover-large", ".png")
        try {
            val source = BufferedImage(SOURCE_WIDTH, SOURCE_HEIGHT, BufferedImage.TYPE_INT_RGB)
            ImageIO.write(source, "png", cover)

            val decoded = assertNotNull(BookCoverLoader.Decoding.load(cover.absolutePath))

            assertTrue(
                decoded.width <= COVER_TARGET_WIDTH_PX,
                "a ${source.width} px cover decoded at ${decoded.width} px, wider than the shelf target",
            )
            assertTrue(decoded.height < SOURCE_HEIGHT, "the height follows the scaled width")
        } finally {
            cover.delete()
        }
    }

    private companion object {
        /** A real 1 × 1 PNG: what an import stores, not a header stub. */
        val ONE_PIXEL_PNG: ByteArray = Base64.getDecoder().decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNk+M9QDwADhgGAWjR9awAAAABJRU5ErkJggg==",
        )

        /** A source shaped like a real cover: the 1400 × 2100 an EPUB stores. */
        const val SOURCE_WIDTH = 1400
        const val SOURCE_HEIGHT = 2100
    }
}
