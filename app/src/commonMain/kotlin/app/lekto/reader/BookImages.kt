package app.lekto.reader

import androidx.compose.ui.graphics.ImageBitmap
import app.lekto.core.book.BookLibrary

/**
 * The app's images, resolved per **Book**: a reader asks for its book's loader
 * and the loader decodes one **Derived asset** by name.
 *
 * The pictures are written by the library, never in the **Vault** (ADR-0005), so
 * a device decodes its own copy in place rather than reading a file into memory
 * (ADR-0017). `null` from the loader is the honest "this build has no images",
 * and every picture then shows its alt.
 */
fun interface BookImageStore {
    fun loaderFor(bookId: String): BookImageLoader
}

/** The [BookImageStore] over the app-private image paths the library owns. */
class DerivedBookImages(private val library: BookLibrary) : BookImageStore {

    override fun loaderFor(bookId: String): BookImageLoader = BookImageLoader { name ->
        library.imagePath(bookId, name)?.let { path ->
            runCatching { decodeImageBitmap(path) }.getOrNull()
        }
    }
}

/**
 * Decodes the picture at the app-private [path], or `null` when it is not an
 * image this platform can read.
 *
 * It is a platform seam rather than a library: Android has `BitmapFactory` and
 * the desktop client already carries Skia through Compose, so no dependency is
 * added and the licence gate (ADR-0011) is untouched.
 */
internal expect fun decodeImageBitmap(path: String): ImageBitmap?

/**
 * Decodes [bytes] when they are an image this platform can read, or `null`
 * otherwise. The small, already-materialised counterpart of the file seam above,
 * used for a book's cover in the Library (issue #259).
 */
internal expect fun decodeImageBitmap(bytes: ByteArray): ImageBitmap?
