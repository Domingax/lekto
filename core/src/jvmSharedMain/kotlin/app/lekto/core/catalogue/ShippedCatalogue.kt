package app.lekto.core.catalogue

/**
 * Reads the **Catalogue** this build ships (issue #362): the committed asset
 * beside the domain's classes, decoded by the same [readCatalogue] the app uses.
 * It is the loader the desktop client wires; the Android client reads the same
 * bytes from its packaged assets, because an Android app's classloader does not
 * see a library's Kotlin resources.
 *
 * A build with no catalogue, or one this version refuses, reads as `null`: the
 * app then opens the section with no rows rather than failing to start.
 */
fun shippedCatalogue(): List<CatalogueEntry>? =
    CatalogueResource::class.java.getResourceAsStream(CATALOGUE_PATH)?.use { stream ->
        (readCatalogue(stream.readBytes()) as? CatalogueRead.Read)?.entries
    }

/** The classloader anchor for the catalogue, which ships beside the domain's classes. */
private object CatalogueResource

/** Where the catalogue sits, relative to the classpath root. */
private const val CATALOGUE_PATH: String = "/catalogue/catalogue.json"
