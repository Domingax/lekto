package app.lekto.library

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.ImageBitmap
import app.lekto.reader.decodeImageBitmap

/**
 * The app's book covers, decoded from the row's app-private cover address (issue
 * #408).
 *
 * A cover is a **Derived asset** (ADR-0005), so it never enters the **Vault**
 * and never syncs. The row carries its address, not its bytes, and the platform
 * decodes it in place (ADR-0017) — Skia on desktop, `BitmapFactory` on Android —
 * so no image library is added and the licence gate (ADR-0011) is untouched.
 */
fun interface BookCoverLoader {
    fun load(path: String?): ImageBitmap?

    companion object {
        /** The loader of a Library that shows no art: every row keeps its language plaque. */
        val None: BookCoverLoader = BookCoverLoader { null }

        /** The loader every real shelf uses: the platform decodes the row's stored cover path. */
        val Decoding: BookCoverLoader = BookCoverLoader { path ->
            path?.let { stored -> runCatching { decodeImageBitmap(stored) }.getOrNull() }
        }
    }
}

/**
 * The covers available to the Library's rows: the composition root provides the
 * real loader, and a test or a build with no derived store leaves its own, so
 * every row shows the language plaque rather than a hole.
 */
val LocalBookCovers = compositionLocalOf<BookCoverLoader> { BookCoverLoader.Decoding }
