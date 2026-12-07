package app.lekto.catalogue

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import app.lekto.core.catalogue.CatalogueEntry
import app.lekto.theme.LektoRadii
import app.lekto.ui.BoundedCache
import app.lekto.ui.HAIRLINE_THICKNESS
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The **Catalogue**'s cover seam: one small portrait image per entry's
 * `coverUrl`, fetched and cached by the platform, or `null` when this build
 * wires none or the image cannot be had.
 *
 * It is deliberately weaker than a load: a cover is decoration, so every
 * failure answers `null` and the **Catalogue plate** that was already underneath
 * stays. The caller never waits on it and never blocks the UI thread.
 */
fun interface CatalogueCoverLoader {

    /** The decoded image at [url], or `null` when it is unavailable. */
    suspend fun load(url: String): ImageBitmap?

    companion object {
        /** The loader of a build that shows no source covers: every face keeps its plate. */
        val None: CatalogueCoverLoader = CatalogueCoverLoader { null }
    }
}

/** How many decoded covers the Catalogue keeps: a screenful and the pages just visited (~1.4 MiB each). */
internal const val CATALOGUE_COVER_CACHE_SIZE: Int = 32

/**
 * The production [CatalogueCoverLoader]: a bounded memory cache of decoded images,
 * over a platform byte source (an app-private disk cache plus one HTTPS read) and
 * the platform's own decoder.
 *
 * A cover stays in memory while it is among the [CATALOGUE_COVER_CACHE_SIZE] most
 * recently seen, so scrolling a row back costs no second request and no second
 * decode; the bound is what keeps a long catalogue scroll from retaining all
 * 1 549 covers (issue #418). A failure is not cached, so a later visit can try
 * again once the connection returns.
 */
@Suppress("InjectDispatcher") // Decoding never runs on the caller's UI thread.
class CachedCatalogueCoverLoader(
    private val bytes: suspend (String) -> ByteArray?,
    private val decode: (ByteArray) -> ImageBitmap?,
    private val discard: (String) -> Unit = {},
    capacity: Int = CATALOGUE_COVER_CACHE_SIZE,
) : CatalogueCoverLoader {

    private val decoded = BoundedCache<String, ImageBitmap>(capacity)

    override suspend fun load(url: String): ImageBitmap? = decoded.getOrPut(url) {
        val image = bytes(url)?.let { body -> withContext(Dispatchers.Default) { decode(body) } }
        if (image == null) discard(url)
        image
    }
}

/** The decoded cover for [url], or `null` while it loads, when this build has none, or on a failure. */
@Composable
internal fun rememberCatalogueCover(url: String?, covers: CatalogueCoverLoader?): ImageBitmap? {
    if (url == null || covers == null) return null
    val image by produceState<ImageBitmap?>(initialValue = null, url, covers) {
        value = runCatching { covers.load(url) }.getOrNull()
    }
    return image
}

/**
 * The face an **Entry** shows: its source cover over the **Catalogue plate**
 * while the image loads, on a failure, offline, or when the source publishes
 * none.
 *
 * The plate is always drawn first, so replacing it is a paint and never a hole;
 * the image carries the plate's radius and its 1 dp rule, and is decorative
 * because the title beside it names the book.
 */
@Composable
@Suppress("LongParameterList") // The face's frame and its two independent seams; a bundle would only hide them.
internal fun CatalogueFace(
    language: String,
    title: String,
    width: Dp,
    coverUrl: String?,
    covers: CatalogueCoverLoader?,
    modifier: Modifier = Modifier,
    coverTag: String? = null,
) {
    val cover = rememberCatalogueCover(coverUrl, covers)
    Box(modifier.width(width).height(width * CATALOGUE_PLATE_HEIGHT_RATIO)) {
        CataloguePlate(language = language, title = title, width = width)
        if (cover != null) {
            Image(
                bitmap = cover,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(LektoRadii.Control)
                    .border(HAIRLINE_THICKNESS, MaterialTheme.colorScheme.outline, LektoRadii.Control)
                    .then(if (coverTag != null) Modifier.testTag(coverTag) else Modifier),
            )
        }
    }
}

/** The test tag on a row's source cover. */
internal fun catalogueCoverTag(entry: CatalogueEntry): String = "catalogue-cover-${catalogueRowTagSuffix(entry)}"

/** The test tag on the book page's source cover. */
internal const val CATALOGUE_PAGE_COVER_TAG: String = "catalogue-page-cover"
