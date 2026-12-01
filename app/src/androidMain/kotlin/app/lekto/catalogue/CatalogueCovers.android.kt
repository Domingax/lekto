package app.lekto.catalogue

import android.content.Context
import app.lekto.core.catalogue.JvmCatalogueCoverSource
import app.lekto.reader.decodeImageBitmap

/**
 * The Android **Catalogue** covers: the app's own cache directory and
 * `BitmapFactory`'s decoder. A missing image, an offline device or a failed
 * decode simply keeps the plate.
 */
fun androidCatalogueCovers(context: Context): CatalogueCoverLoader {
    val source = JvmCatalogueCoverSource(context.cacheDir)
    return CachedCatalogueCoverLoader(
        bytes = source::bytes,
        decode = ::decodeImageBitmap,
        discard = source::discard,
    )
}
