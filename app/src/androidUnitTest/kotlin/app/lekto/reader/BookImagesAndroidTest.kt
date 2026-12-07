package app.lekto.reader

import android.graphics.Bitmap
import app.lekto.library.COVER_TARGET_WIDTH_PX
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileOutputStream

/**
 * Android's sampled cover decode (issue #418): a 1400 px stored cover is read at
 * the shelf's target width instead of allocating its full size. The desktop
 * counterpart is `LibraryBookCoversTest`; this one crosses the Android actual.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h640dp")
class BookImagesAndroidTest {

    @Test
    fun aLargeCoverIsDecodedAtTheShelfTarget() {
        val cover = File.createTempFile("lekto-cover", ".jpg")
        try {
            val source = Bitmap.createBitmap(SOURCE_WIDTH, SOURCE_HEIGHT, Bitmap.Config.ARGB_8888)
            FileOutputStream(cover).use { stream -> source.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, stream) }

            val decoded = decodeImageBitmap(cover.absolutePath, COVER_TARGET_WIDTH_PX)
            assertNotNull(decoded)

            assertTrue(
                "a $SOURCE_WIDTH px cover decoded at ${decoded!!.width} px",
                decoded.width <= COVER_TARGET_WIDTH_PX,
            )
            assertTrue("the height follows the scaled width", decoded.height < SOURCE_HEIGHT)
        } finally {
            cover.delete()
        }
    }

    private companion object {
        /** A source shaped like the covers the vault stores. */
        const val SOURCE_WIDTH = 1400
        const val SOURCE_HEIGHT = 2100

        const val JPEG_QUALITY = 90
    }
}
