package app.lekto.reader

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import app.lekto.core.book.BookPictures
import app.lekto.core.text.IMAGE_PLACEHOLDER
import app.lekto.core.text.ImageRef
import app.lekto.core.text.blockOffsets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The decoded picture named [name], or `null` when it cannot be read.
 *
 * The reader never knows where a book's images live: the platform resolves the
 * name against the derived store and decodes it (ADR-0017, ADR-0005). A loader
 * that answers `null` is the honest "this build shows the alt instead".
 */
fun interface BookImageLoader {
    fun load(name: String): ImageBitmap?

    companion object {
        /** The loader of a reader that shows no picture: every image falls back to its alt. */
        val None: BookImageLoader = BookImageLoader { null }
    }
}

/**
 * The reader's [BookImageLoader] over the open session's pictures (issue #408):
 * the session carries the app-private address of each picture, and this app
 * decodes it with its own platform.
 */
internal fun BookPictures.loader(): BookImageLoader = BookImageLoader { name -> decodeStoredImage(path(name)) }

/**
 * Decodes the image at [path], or `null` when there is no path or the platform
 * cannot read it. The one decoding rule the reader's pictures and the shelf's
 * covers share (issue #408).
 */
internal fun decodeStoredImage(path: String?): ImageBitmap? =
    path?.let { stored -> runCatching { decodeImageBitmap(stored) }.getOrNull() }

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
 * Decodes the image at [path] with its width at most [maxWidth] pixels and its
 * height following the same ratio, or `null` when it is not an image this
 * platform can read (issue #418).
 *
 * It is the shelf's decode: a cover is shown on a 56 dp plate, so reading its
 * 1400 px source whole allocates ~11 MiB for a thumbnail. Android samples the
 * decode with [sampleSizeFor]; desktop decodes then scales with Skia.
 */
internal expect fun decodeImageBitmap(path: String, maxWidth: Int): ImageBitmap?

/**
 * The power-of-two factor a sampled decode uses to bring [width] down to at most
 * [targetWidth] (issue #418): the smallest `2^n` whose quotient fits the target,
 * so 1400 at 512 asks for 4 (350 px) and 768 asks for 2 (384 px). A non-positive
 * target, or an image already at or below it, needs no sampling.
 */
internal fun sampleSizeFor(width: Int, targetWidth: Int): Int {
    if (targetWidth <= 0 || width <= targetWidth) return 1
    var sample = 1
    while (width / sample > targetWidth) sample *= 2
    return sample
}

/**
 * Decodes [bytes] when they are an image this platform can read, or `null`
 * otherwise. The small, already-materialised counterpart of the file seam above,
 * used for a book's cover in the Library (issue #259).
 */
internal expect fun decodeImageBitmap(bytes: ByteArray): ImageBitmap?

/**
 * The room an image may take: the text column's width and the height one page
 * leaves. Both come from the viewport the page is measured against, so the
 * placeholder is exact before the picture is decoded.
 */
data class ImageLayout(val width: TextUnit, val height: TextUnit)

/**
 * What the page needs to draw the pictures it slices: the [layout] their
 * placeholders are sized by, the [loader] that decodes one, and the [refs] the
 * book's image blocks name, so a page can resolve an id back to its alt.
 */
data class ReaderImages(val layout: ImageLayout, val loader: BookImageLoader, val refs: Map<String, ImageRef>)

/**
 * The rectangle an image reserves: the column's width, its own ratio preserved,
 * and half the page's height as a ceiling. An image taller than that is scaled
 * down rather than cut — half a plate is unreadable — and the room it leaves
 * below is what lets its caption sit on the same page rather than alone on the
 * next (issue #263).
 */
fun ImageRef.placeholderIn(layout: ImageLayout): Placeholder {
    val width = layout.width.value.coerceAtLeast(0f)
    val natural = width / if (ratio > 0f) ratio else SQUARE
    val ceiling = layout.height.value * IMAGE_PAGE_SHARE
    val capped = if (ceiling > 0f) natural.coerceAtMost(ceiling) else natural
    return Placeholder(
        width = width.sp,
        height = (if (capped > 0f) capped else width).sp,
        // Top, not Center: a centred placeholder taller than the body line
        // overflows *above* its line box, so pagination under-counts its height
        // and the page clips both the picture and the text after it.
        placeholderVerticalAlign = PlaceholderVerticalAlign.Top,
    )
}

/**
 * The placeholder ranges a chapter's images occupy, in the rendered text: one
 * character each, at the block's own offset, which is what lets pagination
 * measure around a picture without decoding it.
 */
fun ReaderText.imagePlaceholders(layout: ImageLayout): List<AnnotatedString.Range<Placeholder>> {
    val starts = blocks.blockOffsets()
    return blocks.mapIndexedNotNull { index, block ->
        block.image?.let { image ->
            AnnotatedString.Range(
                item = image.placeholderIn(layout),
                start = starts[index],
                end = starts[index] + IMAGE_PLACEHOLDER.length,
            )
        }
    }
}

/**
 * The image blocks a page shows: the pictures whose placeholder falls inside the
 * page's character range. The page draws exactly these, so the inline content it
 * hands the text can never name a picture the slice does not carry.
 */
fun ReaderText.imagesIn(page: ReaderPage): List<ImageRef> {
    val starts = blocks.blockOffsets()
    return blocks.mapIndexedNotNull { index, block ->
        val image = block.image ?: return@mapIndexedNotNull null
        val start = starts[index]
        if (start < page.end && start + IMAGE_PLACEHOLDER.length > page.start) image else null
    }
}

/** The ratio a corrupt or missing header falls back to: square, never a division by zero. */
private const val SQUARE = 1f

/**
 * The share of the page a picture may fill. Half leaves room for the lines that
 * caption it, and keeps a plate from owning the screen it appears on.
 */
private const val IMAGE_PAGE_SHARE = 0.5f

/**
 * The page's pictures, ready to be placed in the text: one [InlineTextContent] per
 * image the slice carries, sized by the same placeholder the paginator measured.
 *
 * A picture is decoded off the main thread, so a page turn never waits on a JPEG;
 * until it arrives the alt text stands in its rectangle, which is also what a
 * reader sees when the bytes are missing or unreadable (issue #263).
 */
@Composable
fun rememberInlineImages(
    refs: List<ImageRef>,
    images: ReaderImages,
    styles: ReaderStyles,
): Map<String, InlineTextContent> {
    val inline = mutableMapOf<String, InlineTextContent>()
    refs.forEach { ref -> inline[ref.name] = inlineImage(ref.name, ref, images, styles) }
    return inline
}

/** One image as inline content: the decoded picture, or its alt while it loads or when it cannot be read. */
@Suppress("InjectDispatcher") // A picture decodes off the main thread; the reader's UI test drives the real one.
@Composable
private fun inlineImage(
    name: String,
    ref: ImageRef,
    images: ReaderImages,
    styles: ReaderStyles,
): InlineTextContent {
    val placeholder = ref.placeholderIn(images.layout)
    val picture by produceState<ImageBitmap?>(initialValue = null, name, images.loader) {
        value = withContext(Dispatchers.Default) { images.loader.load(name) }
    }
    return InlineTextContent(placeholder) { _ ->
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            val decoded = picture
            when {
                decoded != null -> Image(
                    bitmap = decoded,
                    contentDescription = ref.alt.ifEmpty { null },
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )

                ref.alt.isNotEmpty() -> Text(
                    text = ref.alt,
                    style = styles.body.copy(color = styles.body.color.copy(alpha = ALT_INK)),
                )
            }
        }
    }
}

/** How strongly an alt stands in for a missing picture: visible, and plainly not body text. */
private const val ALT_INK = 0.6f
