package app.lekto.core.book

import app.lekto.core.sample.Sample
import app.lekto.core.sample.SampleCatalogContent
import app.lekto.core.sync.TombstoneStore
import app.lekto.core.text.BookTextParser
import app.lekto.core.text.TxtParser
import app.lekto.core.vault.DerivedAssetStore
import app.lekto.core.vault.DeviceId
import app.lekto.core.vault.VaultChangeListener
import app.lekto.core.vault.VaultFileSystem
import app.lekto.core.vault.VaultStore
import app.lekto.testkit.FlakyVaultFileSystem
import app.lekto.testkit.InMemorySampleDismissedStore
import app.lekto.testkit.InMemoryTombstoneStore
import app.lekto.testkit.InMemoryVaultFileSystem
import app.lekto.testkit.InMemoryVaultStore
import app.lekto.testkit.deterministicSeams
import app.lekto.testkit.testSample
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe

/**
 * The **Library** module as a whole (issue #408): the real router over a real
 * [VaultBookLibrary], a real [SampleLibrary], the in-memory vault, derived store
 * and tombstone store, and the sample catalogue.
 *
 * The ownership seam used to be proved on each side separately — the vault's
 * suite faked the sample and the app's suite faked the vault. This suite wires
 * the two real owners together, so the rows' owners, the `sample:` routing and
 * the sync signal are prove as one behaviour.
 */
class LibraryTest :
    FunSpec({

        @Suppress("LongParameterList") // The composition root's stores and seams, each named once.
        fun library(
            vault: VaultStore = InMemoryVaultStore(),
            derivedFiles: VaultFileSystem = InMemoryVaultFileSystem(),
            tombstones: TombstoneStore = InMemoryTombstoneStore(),
            changes: VaultChangeListener = SignalRecorder(),
            dismissed: InMemorySampleDismissedStore = InMemorySampleDismissedStore(),
            parsers: Map<BookFormat, BookTextParser> = mapOf(BookFormat.TXT to TxtParser()),
        ): Library = bookLibrary(
            vault = vault,
            derived = DerivedAssetStore(derivedFiles),
            parsers = parsers,
            tombstones = tombstones,
            seams = deterministicSeams(),
            deviceId = DeviceId("device-a"),
            changes = changes,
            sample = SampleShelf(
                catalogue = SampleCatalogContent(
                    listOf(testSample(language = "en", paragraphs = listOf("0123456789"))),
                ),
                dismissed = dismissed,
            ),
        )

        test("the listing carries the sample above the vault's books, each row its owner") {
            val library = library()
            val book = library.import("Alpha.txt", "Text.".encodeToByteArray())

            library.materialise("en")

            val listing = library.listing()
            listing.lastRead.first().owner shouldBe BookOwner.Sample
            listing.lastRead.first().book.id shouldBe Sample.identityOf("en")
            val vaultRow = listing.rowOf(book.id)
            vaultRow?.owner shouldBe BookOwner.Vault
            listing.rows.count { row -> row.owner == BookOwner.Vault } shouldBe 1
            listing.rows.count { row -> row.owner == BookOwner.Sample } shouldBe 1
        }

        test("an empty device lists no row at all") {
            library().listing().rows.shouldBeEmpty()
        }

        test("a sample id routes open, save and finish to the sample, never the vault") {
            val vault = InMemoryVaultStore()
            val library = library(vault = vault)
            library.materialise("en")
            val id = Sample.identityOf("en")

            library.sessions.open(id)?.book?.id shouldBe id
            // 5 characters of 10 is 50 %: the sample's own progress moved.
            library.sessions.savePosition(ReadingPosition(id, 5))
            library.listing().rowOf(id)?.progress shouldBe BookProgress.Measured(50)

            library.sessions.setFinished(id, finished = true)
            library.listing().rowOf(id)?.state shouldBe ReadingState.FINISHED
            library.sessions.open(id)?.finished shouldNotBe null

            vault.all().shouldBeEmpty()
        }

        test("a sample write raises no sync signal") {
            val changes = SignalRecorder()
            val library = library(changes = changes)
            library.materialise("en")

            library.sessions.savePosition(ReadingPosition(Sample.identityOf("en"), 1))
            library.sessions.setFinished(Sample.identityOf("en"), finished = true)
            library.remove(Sample.identityOf("en"))

            changes.progress.shouldBeEmpty()
            changes.content.shouldBeEmpty()
        }

        test("an import and a vault removal each raise one content signal") {
            val changes = SignalRecorder()
            val library = library(changes = changes)

            val book = library.import("Alpha.txt", "Text.".encodeToByteArray())
            changes.content.size shouldBe 1

            library.remove(book.id)
            changes.content.size shouldBe 2
            changes.progress.shouldBeEmpty()
        }

        test("a vault page turn and a finished declaration raise their own signals once") {
            val changes = SignalRecorder()
            val library = library(changes = changes)
            val book = library.import("Alpha.txt", "Text.".encodeToByteArray())

            library.sessions.savePosition(ReadingPosition(book.id, 1))
            library.sessions.setFinished(book.id, finished = true)

            changes.progress.size shouldBe 1
            changes.content.size shouldBe 2 // the import, then the declaration
        }

        test("a vault removal leaves the book's tombstone behind") {
            val tombstones = InMemoryTombstoneStore()
            val library = library(tombstones = tombstones)
            val book = library.import("Alpha.txt", "Text.".encodeToByteArray())

            library.remove(book.id)

            library.listing().rowOf(book.id) shouldBe null
            tombstones.get(book.id) shouldNotBe null
        }

        test("the sample answers the catalogue before anything is materialised") {
            val library = library()

            library.sample("en")?.identity shouldBe Sample.identityOf("en")
            library.sample("fr") shouldBe null
            library.listing().rowOf(Sample.identityOf("en")) shouldBe null
        }

        test("removing the sample records its dismissal and reserves the identity") {
            val dismissed = InMemorySampleDismissedStore()
            val library = library(dismissed = dismissed)
            library.materialise("en")

            library.remove(Sample.identityOf("en"))

            dismissed.load() shouldBe SampleDismissed("en")
            library.listing().rowOf(Sample.identityOf("en")) shouldBe null
            library.materialise("en") shouldBe null
        }

        test("repairing a missing length measures once and remembers a failure") {
            val files = FlakyVaultFileSystem()
            val library = library(derivedFiles = files)
            val book = library.import("Alpha.txt", "0123456789".encodeToByteArray())
            library.sessions.savePosition(ReadingPosition(book.id, 5))
            // The length is the one fact the repair exists for; removing it makes
            // the row unmeasured with its parsed text still cached.
            val lengthPath = "books/${book.id}/length"
            files.delete(lengthPath)
            library.listing().rowOf(book.id)?.progress shouldBe BookProgress.Unmeasured

            files.failOn = { path -> path == lengthPath }
            library.repairProgress().rowOf(book.id)?.progress shouldBe BookProgress.Unmeasured

            // The failed book is not re-parsed: with the store healthy again a
            // second repair still leaves `…`, because the module remembers it.
            files.failOn = { false }
            library.repairProgress().rowOf(book.id)?.progress shouldBe BookProgress.Unmeasured
        }

        test("repairing a length raises no sync signal") {
            val changes = SignalRecorder()
            val files = FlakyVaultFileSystem()
            val library = library(changes = changes, derivedFiles = files)
            val book = library.import("Alpha.txt", "0123456789".encodeToByteArray())
            library.sessions.savePosition(ReadingPosition(book.id, 5))
            files.delete("books/${book.id}/length")
            changes.progress.clear()
            changes.content.clear()

            library.repairProgress()

            changes.progress.shouldBeEmpty()
            changes.content.shouldBeEmpty()
        }

        test("repairing a missing length moves a measurable row from `…` to its percentage") {
            val files = FlakyVaultFileSystem()
            val library = library(derivedFiles = files)
            val book = library.import("Alpha.txt", "0123456789".encodeToByteArray())
            library.sessions.savePosition(ReadingPosition(book.id, 5))
            files.delete("books/${book.id}/length")
            library.listing().rowOf(book.id)?.progress shouldBe BookProgress.Unmeasured

            library.repairProgress().rowOf(book.id)?.progress shouldBe BookProgress.Measured(50)
        }
    })

/** A listener that records every signal, so a test can prove which write woke sync. */
private class SignalRecorder : VaultChangeListener {

    val progress = mutableListOf<Unit>()
    val content = mutableListOf<Unit>()

    override fun progressChanged() {
        progress += Unit
    }

    override fun contentChanged() {
        content += Unit
    }
}
