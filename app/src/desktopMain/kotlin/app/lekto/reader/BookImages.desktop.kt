package app.lekto.reader

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import org.jetbrains.skia.Image
import org.jetbrains.skia.Rect
import org.jetbrains.skia.SamplingMode
import org.jetbrains.skia.Surface
import java.io.File

/** Skia decodes the derived asset the desktop client already links through Compose. */
internal actual fun decodeImageBitmap(path: String): ImageBitmap? =
    runCatching { Image.makeFromEncoded(File(path).readBytes()).toComposeImageBitmap() }.getOrNull()

/**
 * Skia decodes then scales a cover to the shelf's width (issue #418): a 1400 px
 * source would otherwise allocate ~11 MiB to fill a 56 dp plate.
 *
 * A scaled source and its surface are released here because the snapshot is a
 * copy; a source already within the target is returned as-is, owned by the
 * bitmap the caller receives.
 */
internal actual fun decodeImageBitmap(path: String, maxWidth: Int): ImageBitmap? = runCatching {
    val image = Image.makeFromEncoded(File(path).readBytes())
    if (image.width <= maxWidth) return@runCatching image.toComposeImageBitmap()
    val height = (image.height.toLong() * maxWidth / image.width).toInt().coerceAtLeast(1)
    val surface = Surface.makeRasterN32Premul(maxWidth, height)
    try {
        surface.canvas.drawImageRect(
            image,
            Rect.makeWH(image.width.toFloat(), image.height.toFloat()),
            Rect.makeWH(maxWidth.toFloat(), height.toFloat()),
            SamplingMode.LINEAR,
            null,
            true,
        )
        surface.makeImageSnapshot().toComposeImageBitmap()
    } finally {
        image.close()
        surface.close()
    }
}.getOrNull()

/** Skia decodes an in-memory cover the same way; the bytes are already small. */
internal actual fun decodeImageBitmap(bytes: ByteArray): ImageBitmap? =
    runCatching { Image.makeFromEncoded(bytes).toComposeImageBitmap() }.getOrNull()
