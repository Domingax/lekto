package app.lekto.reader

import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap

/** Android decodes the derived asset from its file, so a large plate is never held twice. */
internal actual fun decodeImageBitmap(path: String): ImageBitmap? =
    runCatching { BitmapFactory.decodeFile(path)?.asImageBitmap() }.getOrNull()

/**
 * Android decodes a cover sampled to the shelf's width (issue #418): the bounds
 * read first names the source size without allocating pixels, then
 * [BitmapFactory.Options.inSampleSize] brings a 1400 px image down to 350 px
 * instead of allocating ~11 MiB for a 56 dp plate.
 */
internal actual fun decodeImageBitmap(path: String, maxWidth: Int): ImageBitmap? = runCatching {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, bounds)
    val options = BitmapFactory.Options().apply {
        inSampleSize = sampleSizeFor(bounds.outWidth, maxWidth)
    }
    BitmapFactory.decodeFile(path, options)?.asImageBitmap()
}.getOrNull()

/** Android decodes an in-memory cover; the bytes come from the derived store as one small read. */
internal actual fun decodeImageBitmap(bytes: ByteArray): ImageBitmap? =
    runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() }.getOrNull()
