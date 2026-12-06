package app.lekto

import android.content.Context
import app.lekto.core.Seams
import app.lekto.core.book.BookFormat
import app.lekto.core.book.JsonSampleDismissedStore
import app.lekto.core.book.LibraryServices
import app.lekto.core.book.SampleServices
import app.lekto.core.book.VaultServices
import app.lekto.core.book.bookLibrary
import app.lekto.core.catalogue.CatalogueEntry
import app.lekto.core.catalogue.CatalogueRead
import app.lekto.core.catalogue.readCatalogue
import app.lekto.core.epub.EpubParser
import app.lekto.core.sample.SampleCatalogRead
import app.lekto.core.sample.readSampleCatalog
import app.lekto.core.sync.JsonTombstoneStore
import app.lekto.core.text.BookTextParser
import app.lekto.core.text.TxtParser
import app.lekto.core.vault.DerivedAssetStore
import app.lekto.core.vault.DeviceId
import app.lekto.core.vault.DeviceIdFile
import app.lekto.core.vault.JsonVaultStore
import app.lekto.core.vault.JvmVaultFileSystem
import app.lekto.core.vault.VaultChangeListener
import app.lekto.core.vocabulary.VaultVocabulary
import app.lekto.core.vocabulary.Vocabulary
import java.io.File

/**
 * The Android wiring of the reading loop (issue #408): the one **Library** over
 * the vault-backed books and the **Sample book** this build ships, plus the
 * user's vocabulary, over `Context.filesDir` (ADR-0010).
 *
 * The parser set and the stable device id are the pieces the domain cannot reach
 * for; the vault and derived stores sit in app-private storage, so nothing here
 * needs a permission or a user-chosen folder. The library's tombstones live
 * under the same `sync/` directory the engine uses (ADR-0015), so a deleted book
 * is propagated rather than resurrected.
 *
 * @param changes the one local-change signal the **Library** raises an import
 *   or a removal on, created by the entry point so the signal and the shelf hold
 *   the same instance.
 */
fun androidBookLibrary(context: Context, changes: VaultChangeListener): LibraryServices = bookLibrary(
    vault = VaultServices(
        vault = JsonVaultStore(JvmVaultFileSystem(androidVaultRoot(context))),
        derived = DerivedAssetStore(JvmVaultFileSystem(File(context.filesDir, "derived"))),
        parsers = androidParsers(),
        tombstones = JsonTombstoneStore(JvmVaultFileSystem(File(context.filesDir, "sync"))),
        seams = Seams.system(),
        deviceId = androidDeviceId(context),
    ),
    changes = changes,
    sample = androidSampleServices(context),
)

/**
 * The Android **Sample book**'s shelf (issue #278): the catalogue read from the
 * assets the build packages beside the app (`app/build.gradle.kts` points that
 * source at `core`'s committed resources, so there is one copy of the bytes) and
 * the reader's dismissal in `settings/`. `null` when the asset is missing or
 * this build's reader refuses it, so a stripped build simply has no sample.
 */
private fun androidSampleServices(context: Context): SampleServices? {
    val catalogue = runCatching {
        context.assets.open(SAMPLE_CATALOGUE_ASSET).use { stream ->
            (readSampleCatalog(stream.readBytes()) as? SampleCatalogRead.Read)?.catalogue
        }
    }.getOrNull() ?: return null
    return SampleServices(
        catalogue = catalogue,
        dismissed = JsonSampleDismissedStore(JvmVaultFileSystem(File(context.filesDir, "settings"))),
    )
}

/** Where the build packages the **Sample catalogue**: `core`'s committed resource, mirrored into the app's assets. */
private const val SAMPLE_CATALOGUE_ASSET: String = "samples/catalogue.json"

/**
 * The **Catalogue** this build ships (issue #362): the committed asset read from
 * the assets the build packages beside the app. The Android build points that
 * asset source at `core`'s committed resources, so this is the same file the
 * desktop client reads from its classpath.
 *
 * A missing asset, or one this build's reader refuses, reads as an empty list, so
 * the section stays reachable and the app stays usable.
 */
fun androidCatalogue(context: Context): List<CatalogueEntry> = runCatching {
    context.assets.open(CATALOGUE_ASSET).use { stream ->
        (readCatalogue(stream.readBytes()) as? CatalogueRead.Read)?.entries.orEmpty()
    }
}.getOrDefault(emptyList())

/** Where the build packages the **Catalogue**: `core`'s committed resource, mirrored into the app's assets. */
private const val CATALOGUE_ASSET: String = "catalogue/catalogue.json"

/**
 * The Android vocabulary (issue #22) over `Context.filesDir`. The manifest is
 * derived from the record files, so this store is the same vault
 * [androidBookLibrary] writes to even though each builds its own view of it. Its
 * tombstones live under the same `sync/` directory the engine uses (ADR-0015),
 * so a delete is propagated rather than resurrected.
 */
fun androidVocabulary(context: Context): Vocabulary = VaultVocabulary(
    vault = JsonVaultStore(JvmVaultFileSystem(androidVaultRoot(context))),
    tombstones = JsonTombstoneStore(JvmVaultFileSystem(File(context.filesDir, "sync"))),
    seams = Seams.system(),
    deviceId = androidDeviceId(context),
)

private fun androidDeviceId(context: Context): DeviceId = DeviceIdFile(File(context.filesDir, "device-id")).get()

private fun androidParsers(): Map<BookFormat, BookTextParser> = mapOf(
    BookFormat.EPUB to EpubParser(),
    BookFormat.TXT to TxtParser(),
)
