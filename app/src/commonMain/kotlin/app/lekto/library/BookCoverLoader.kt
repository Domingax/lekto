package app.lekto.library

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.ImageBitmap
import app.lekto.reader.decodeImageBitmap
import app.lekto.ui.BoundedCache

/**
 * The width a shelf cover is decoded at (issue #418): 512 px covers the 56 dp
 * card plate and the 64 dp **Resume block** plate at more than 2× density, while
 * a 1400 px source would allocate ~11 MiB for a thumbnail.
 */
internal const val COVER_TARGET_WIDTH_PX: Int = 512

/** How many decoded covers the shelf keeps: a screenful plus the one just left, at ~0.7 MiB each. */
internal const val COVER_CACHE_SIZE: Int = 24

/**
 * The app's book covers, decoded from the row's app-private cover address (issue
 * #408).
 *
 * A cover is a **Derived asset** (ADR-0005), so it never enters the **Vault**
 * and never syncs. The row carries its address, not its bytes, and the platform
 * decodes it in place (ADR-0017) — Skia on desktop, `BitmapFactory` on Android —
 * so no image library is added and the licence gate (ADR-0011) is untouched.
 *
 * The load is `suspend` because the production loader keeps a bounded cache
 * (issue #418), and a scroll reads it from several coroutines at once.
 */
fun interface BookCoverLoader {
    suspend fun load(path: String?): ImageBitmap?

    companion object {
        /** The loader of a Library that shows no art: every row keeps its language plaque. */
        val None: BookCoverLoader = BookCoverLoader { null }

        /** The loader every real shelf uses: the platform decodes the row's cover at shelf size, once. */
        val Decoding: BookCoverLoader = CachedBookCoverLoader(
            decode = { path -> decodeImageBitmap(path, COVER_TARGET_WIDTH_PX) },
        )
    }
}

/**
 * The production [BookCoverLoader] (issue #418): a cover is decoded at most once
 * while it stays in the [BoundedCache], so scrolling a card out and back in is a
 * cache hit rather than a second full-resolution decode. The cache is bounded so
 * a long shelf cannot retain every cover the reader has passed.
 */
internal class CachedBookCoverLoader(private val decode: (String) -> ImageBitmap?, capacity: Int = COVER_CACHE_SIZE) :
    BookCoverLoader {

    private val covers = BoundedCache<String, ImageBitmap>(capacity)

    override suspend fun load(path: String?): ImageBitmap? {
        if (path == null) return null
        return covers.getOrPut(path) { decode(path) }
    }
}

/**
 * The covers available to the Library's rows: the composition root provides the
 * real loader, and a test or a build with no derived store leaves its own, so
 * every row shows the language plaque rather than a hole.
 */
val LocalBookCovers = compositionLocalOf<BookCoverLoader> { BookCoverLoader.Decoding }
