package app.lekto.catalogue

import app.lekto.appDataDirectory
import app.lekto.core.catalogue.JvmCatalogueCoverSource
import app.lekto.reader.decodeImageBitmap
import java.io.File

/**
 * The desktop **Catalogue** covers: the same app-private data directory as the
 * vault, under `cache/`, and Skia's own decoder. A build that fails to fetch or
 * decode simply keeps the plate.
 */
fun desktopCatalogueCovers(cacheRoot: File = File(appDataDirectory("lekto"), "cache")): CatalogueCoverLoader {
    val source = JvmCatalogueCoverSource(cacheRoot)
    return CachedCatalogueCoverLoader(
        bytes = source::bytes,
        decode = ::decodeImageBitmap,
        discard = source::discard,
    )
}
