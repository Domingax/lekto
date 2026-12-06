package app.lekto.core.book

import app.lekto.core.Seams
import app.lekto.core.catalogue.CatalogueOrigin
import app.lekto.core.sample.Sample
import app.lekto.core.sample.SampleCatalogContent
import app.lekto.core.sync.TombstoneStore
import app.lekto.core.text.BookTextParser
import app.lekto.core.vault.DerivedAssetStore
import app.lekto.core.vault.DeviceId
import app.lekto.core.vault.VaultChangeListener
import app.lekto.core.vault.VaultStore
import kotlin.time.Clock

/**
 * The **Library** module (CONTEXT.md, "Library"; issue #408): the one owner of
 * the shelf's read and write, over the **Vault**'s books and the one
 * **Sample book**.
 *
 * It lists the rows the screen shows, measures a **Reading progress** a cache
 * lost, imports a book, removes a book or the sample, materialises the sample
 * the **Guide** demonstrates, and answers the catalogue **Sample** before
 * anything is materialised. A caller never learns which owner holds a row: the
 * **Book owner** travels on the row, and an id carrying `sample:` is the
 * sample's for ever (ADR-0005).
 *
 * The reader's path stays separate ([LibraryServices.sessions]): opening a
 * session, saving a position and declaring a book **Finished** already have two
 * real adapters, so they keep their own [BookSessions] seam rather than widening
 * this one (issue #387).
 *
 * The module takes the [VaultChangeListener] at construction and raises a
 * content change on [import] and [remove] only: materialising or dismissing the
 * sample, and repairing a length, are **Derived asset** writes, which never wake
 * **Sync**.
 */
interface Library {

    /**
     * Every row, split the way the screen shows them: the sample and the few
     * **Last read** books first, then every other book by title (issue #188).
     * The read is cheap: a position, a tiny length and a chapter entry per book,
     * never the parsed text.
     */
    fun listing(): LibraryListing

    /**
     * Measures every positioned row whose rendered length is missing, once, and
     * returns the refreshed listing (issue #196).
     *
     * A book that cannot be parsed keeps `…` — no length is invented and the row
     * never falls back to `Not started` — and is not attempted again by this
     * module, so a permanent failure does not re-parse on every return to the
     * shelf. The write is a **Derived asset**, so it raises no sync signal.
     */
    fun repairProgress(): LibraryListing

    /**
     * Imports [bytes] as the file named [fileName] into the **Vault**, reporting
     * [onProgress] as it runs, and raises the sync signal.
     *
     * [origin] is the **Catalogue origin** of a downloaded book (ADR-0056); a
     * hand-picked import passes none.
     *
     * @throws ImportException when the format is unsupported, the file cannot be
     *   parsed, or it cannot be stored. Nothing is left in the vault on failure.
     */
    fun import(
        fileName: String,
        bytes: ByteArray,
        onProgress: (ImportProgress) -> Unit = {},
        origin: CatalogueOrigin? = null,
    ): Book

    /**
     * Removes the book with [bookId]: a **Vault** book with its original, its
     * **Derived assets**, its position and its declaration — each behind a
     * **Tombstone** so none resurrects on the next sync (ADR-0015, ADR-0038) —
     * or the **Sample book**, whose identity stays reserved (issue #278).
     *
     * An absent book or sample is a no-op. A vault refusal propagates; the
     * sample's dismissal is written first, so a failure part-way leaves the row
     * hidden rather than resurrected. Only the vault removal raises the sync
     * signal.
     */
    fun remove(bookId: String)

    /**
     * Materialises [language]'s **Sample book** and returns its row, or `null`
     * when there is nothing to write: the reader dismissed the sample, or this
     * build ships no such sample. A later call replaces the sample, so an
     * explicit replay's answer reaches the shelf; there is still exactly one.
     */
    fun materialise(language: String): LibraryRow?

    /**
     * The catalogue **Sample** for [language], whether or not this device has
     * materialised it: the **Guide** renders this before the shelf holds a row
     * (issue #277). `null` when this build ships no such sample.
     */
    fun sample(language: String): Sample?
}

/**
 * The **Vault** side a composition root wires: the store, the derived store, the
 * parsers, the tombstones and the two deterministic seams.
 *
 * It is one value so [bookLibrary]'s signature names three things — the vault,
 * the change signal and the sample — rather than restating the vault's own
 * constructor (issue #408).
 */
@Suppress("LongParameterList") // The vault's own collaborators, each named once here.
class VaultServices(
    val vault: VaultStore,
    val derived: DerivedAssetStore,
    val parsers: Map<BookFormat, BookTextParser>,
    val tombstones: TombstoneStore,
    val seams: Seams,
    val deviceId: DeviceId,
)

/**
 * What a build ships for its first launch: the **Sample catalogue** and where
 * the reader's dismissal of one is recorded.
 *
 * It is the one value a platform passes to [bookLibrary] for the sample side, so
 * the app never names the sample's own adapter (issue #408).
 */
class SampleServices(
    val catalogue: SampleCatalogContent,
    val dismissed: SampleDismissedStore,
    val clock: Clock = Clock.System,
)

/**
 * The two seams one composition root gets from the same owners: the shelf's
 * [library] and the reader's [sessions].
 *
 * They stay separate values rather than one interface (issue #408): the shelf has
 * six operations over both owners, the reader's path has three over the same
 * two adapters, and folding them together is the wide façade this change
 * removes.
 */
class LibraryServices(val library: Library, val sessions: BookSessions)

/**
 * The one real **Library**: a router over the vault's books and the one sample
 * (issue #408).
 *
 * The vault keeps its import, parse, derived and tombstone logic in
 * [VaultBookLibrary]; the sample keeps its materialisation in [SampleLibrary].
 * This value merges their rows, routes an id by its owner, and raises the sync
 * signal for a vault import or removal only.
 */
fun bookLibrary(vault: VaultServices, changes: VaultChangeListener, sample: SampleServices? = null): LibraryServices {
    val books = VaultBookLibrary(
        vault = vault.vault,
        derived = vault.derived,
        parsers = vault.parsers,
        tombstones = vault.tombstones,
        seams = vault.seams,
        deviceId = vault.deviceId,
    )
    val samples = sample?.let { services ->
        SampleLibrary(
            catalogue = services.catalogue,
            derived = vault.derived,
            dismissed = services.dismissed,
            clock = services.clock,
        )
    }
    return LibraryServices(
        library = ShelfLibrary(books, samples, changes),
        sessions = bookSessions(books, samples, changes),
    )
}

/** The router itself: private, so the only way to a library is [bookLibrary]. */
private class ShelfLibrary(
    private val vault: VaultBookLibrary,
    private val sample: SampleLibrary?,
    private val changes: VaultChangeListener,
) : Library {

    override fun listing(): LibraryListing = merged(vault.listing())

    override fun repairProgress(): LibraryListing = merged(vault.repairProgress())

    override fun import(
        fileName: String,
        bytes: ByteArray,
        onProgress: (ImportProgress) -> Unit,
        origin: CatalogueOrigin?,
    ): Book = vault.import(fileName, bytes, onProgress, origin).also { changes.contentChanged() }

    override fun remove(bookId: String) {
        if (Sample.isIdentity(bookId)) {
            sample?.dismiss(bookId)
        } else if (vault.remove(bookId)) {
            changes.contentChanged()
        }
    }

    override fun materialise(language: String): LibraryRow? = sample?.materialise(language)

    override fun sample(language: String): Sample? = sample?.sample(language)

    /**
     * The vault's listing with the sample row above it, when this device holds
     * one: the sample leads the shelf, and the vault's own groups stay exactly
     * as the vault split them.
     */
    private fun merged(listing: LibraryListing): LibraryListing {
        val row = sample?.row() ?: return listing
        return listing.copy(lastRead = listOf(row) + listing.lastRead)
    }
}
