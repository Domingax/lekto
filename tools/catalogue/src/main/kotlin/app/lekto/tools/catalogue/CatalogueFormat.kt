package app.lekto.tools.catalogue

/**
 * The Catalogue asset's format handshake, declared on the producer side (ticket
 * #360).
 *
 * It is duplicated rather than imported because this tool depends on no Lekto
 * module (ADR-0013). `CatalogueFormatSynchronisationTest` in `architecture` keeps
 * it equal to `CatalogueFormatVersion.VERSION` in `core`; the app refuses a
 * version it does not read, never guesses past it.
 */
object CatalogueFormat {

    /** The catalogue format this producer writes. */
    const val VERSION: Int = 1
}
