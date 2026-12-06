package app.lekto

import app.lekto.core.Seams
import app.lekto.core.book.BookFormat
import app.lekto.core.book.JsonSampleDismissedStore
import app.lekto.core.book.LibraryServices
import app.lekto.core.book.SampleServices
import app.lekto.core.book.VaultServices
import app.lekto.core.book.bookLibrary
import app.lekto.core.epub.EpubParser
import app.lekto.core.sample.shippedSampleCatalogue
import app.lekto.core.sync.JsonTombstoneStore
import app.lekto.core.text.BookTextParser
import app.lekto.core.text.TxtParser
import app.lekto.core.vault.DerivedAssetStore
import app.lekto.core.vault.DeviceIdFile
import app.lekto.core.vault.JsonVaultStore
import app.lekto.core.vault.JvmVaultFileSystem
import app.lekto.core.vault.VaultChangeListener
import app.lekto.core.vocabulary.VaultVocabulary
import app.lekto.core.vocabulary.Vocabulary
import java.io.File

/**
 * The desktop wiring of the reading loop (issue #408): the one **Library** over
 * the vault-backed books and the **Sample book** this build ships, plus the
 * user's vocabulary.
 *
 * The vault and derived stores sit under the app-private data directory
 * (ADR-0010); the parser set and the device id are the two pieces the domain
 * cannot reach for. The library's tombstones live under the same `sync/`
 * directory the engine uses (ADR-0015), so a deleted book is propagated rather
 * than resurrected. The file picker lives in `DesktopFilePicker.kt`, kept apart
 * so this testable wiring carries no Swing dependency.
 *
 * @param root the vault root, defaulting to [desktopVaultRoot]; the parameter is
 *   the test seam, so production never passes one.
 * @param changes the one local-change signal the **Library** raises an import or
 *   a removal on, created by the entry point so the signal and the shelf hold the
 *   same instance.
 */
fun desktopBookLibrary(root: File = desktopVaultRoot(), changes: VaultChangeListener): LibraryServices = bookLibrary(
    vault = VaultServices(
        vault = JsonVaultStore(JvmVaultFileSystem(root)),
        derived = DerivedAssetStore(JvmVaultFileSystem(File(root.parentFile, "derived"))),
        parsers = desktopParsers(),
        tombstones = JsonTombstoneStore(JvmVaultFileSystem(File(root.parentFile, "sync"))),
        seams = Seams.system(),
        deviceId = DeviceIdFile(File(root.parentFile, "device-id")).get(),
    ),
    changes = changes,
    sample = desktopSampleServices(root),
)

/**
 * The desktop **Sample book**'s shelf (issue #278): the catalogue read from the
 * committed resource beside `core`'s classes and the reader's dismissal in
 * `settings/`. `null` when this build ships no readable catalogue, so a stripped
 * build simply has no sample.
 */
private fun desktopSampleServices(root: File): SampleServices? {
    val catalogue = shippedSampleCatalogue() ?: return null
    return SampleServices(
        catalogue = catalogue,
        dismissed = JsonSampleDismissedStore(JvmVaultFileSystem(File(root.parentFile, "settings"))),
    )
}

/**
 * The desktop vocabulary (issue #22) over [root], defaulting to
 * [desktopVaultRoot]. The manifest is derived from the record files, so this
 * store is the same vault [desktopBookLibrary] writes to even though each builds
 * its own view of it. Its tombstones live under the same `sync/` directory the
 * engine uses (ADR-0015), so a delete is propagated rather than resurrected.
 */
fun desktopVocabulary(root: File = desktopVaultRoot()): Vocabulary = VaultVocabulary(
    vault = JsonVaultStore(JvmVaultFileSystem(root)),
    tombstones = JsonTombstoneStore(JvmVaultFileSystem(File(root.parentFile, "sync"))),
    seams = Seams.system(),
    deviceId = DeviceIdFile(File(root.parentFile, "device-id")).get(),
)

private fun desktopParsers(): Map<BookFormat, BookTextParser> = mapOf(
    BookFormat.EPUB to EpubParser(),
    BookFormat.TXT to TxtParser(),
)
