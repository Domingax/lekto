package app.lekto.core.book

import app.lekto.core.Seams
import app.lekto.core.epub.EpubParser
import app.lekto.core.sync.JsonTombstoneStore
import app.lekto.core.sync.TombstoneStore
import app.lekto.core.text.TxtParser
import app.lekto.core.vault.DerivedAssetStore
import app.lekto.core.vault.DeviceId
import app.lekto.core.vault.JsonVaultStore
import app.lekto.core.vault.JvmVaultFileSystem
import app.lekto.testkit.EpubFixtures
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.string.shouldContain
import java.io.File
import java.nio.file.Files

/**
 * The library over the real JVM pieces — the EPUB parser, the directory vault and
 * the derived store — so an import is proven to round-trip a genuinely awkward
 * EPUB to disk and back (issue #15).
 */
class JvmBookLibraryTest :
    FunSpec({

        val roots = mutableListOf<File>()

        fun newRoot(): File = Files.createTempDirectory("lekto-library").toFile().also(roots::add)

        /** The derived store is a sibling of the vault, never inside it (ADR-0010). */
        fun derivedBeside(root: File): DerivedAssetStore =
            DerivedAssetStore(JvmVaultFileSystem(File(root.parentFile, "${root.name}-derived")))

        /** The tombstone store is a sibling of the vault too, as the composition root wires it. */
        fun tombstonesBeside(root: File): TombstoneStore =
            JsonTombstoneStore(JvmVaultFileSystem(File(root.parentFile, "${root.name}-sync")))

        fun libraryOver(
            root: File,
            derived: DerivedAssetStore = derivedBeside(root),
            tombstones: TombstoneStore = tombstonesBeside(root),
        ) = VaultBookLibrary(
            vault = JsonVaultStore(JvmVaultFileSystem(root)),
            derived = derived,
            parsers = mapOf(BookFormat.EPUB to EpubParser(), BookFormat.TXT to TxtParser()),
            tombstones = tombstones,
            seams = Seams.system(),
            deviceId = DeviceId("device-test"),
        )

        afterSpec { roots.forEach(File::deleteRecursively) }

        test("a real EPUB imports, lists and opens with its parsed text") {
            val library = libraryOver(newRoot())

            val book = library.import("awkward.epub", EpubFixtures.awkward())

            library.listing().rows.map { row -> row.book }.map { it.id } shouldBe listOf(book.id)
            val session = library.open(book.id)
            session?.book shouldBe book
            session?.text?.blocks?.joinToString(" ") { it.text }.orEmpty() shouldContain "awkward"
        }

        test("a real EPUB's images land in the derived store, beside the text") {
            val root = newRoot()
            val derived = derivedBeside(root)
            val library = libraryOver(root, derived)

            val book = library.import("pictures.epub", EpubFixtures.figures())
            val images = derived.paths().filter { path -> path.startsWith("books/${book.id}/images/") }

            images.size shouldBe 1
            library.remove(book.id)
            derived.paths().none { path -> path.startsWith("books/${book.id}/images/") } shouldBe true
        }

        test("a real EPUB's cover lands in the derived store, beside the text") {
            val root = newRoot()
            val derived = derivedBeside(root)
            val library = libraryOver(root, derived)

            val book = library.import("covered.epub", EpubFixtures.coverImage())
            val cover = File(root.parentFile, "${root.name}-derived/books/${book.id}/cover")

            cover.isFile shouldBe true
            cover.readBytes().contentEquals(EpubFixtures.coverImageBytes()) shouldBe true

            library.remove(book.id)
            cover.exists() shouldBe false
        }

        test("a text file imports and opens with its paragraphs") {
            val library = libraryOver(newRoot())

            val book = library.import("article.txt", "Bonjour le monde.\n\nAu revoir.".encodeToByteArray())

            library.open(book.id)?.text?.plainText() shouldBe "Bonjour le monde.\nAu revoir."
            book.title shouldBe "article"
        }

        test("a book survives reopening after the derived cache is wiped") {
            val root = newRoot()
            val derived = derivedBeside(root)
            val library = libraryOver(root, derived)
            val book = library.import("awkward.epub", EpubFixtures.awkward())
            val before = library.open(book.id)?.text
            derived.clear()

            library.open(book.id)?.text shouldBe before
        }

        test("a JSON record and its binary attachment are both on disk") {
            val root = newRoot()
            val library = libraryOver(root)

            val book = library.import("awkward.epub", EpubFixtures.awkward())

            root.resolve("books/${book.id}.json").isFile shouldBe true
            root.resolve("_attachments/${book.id}").isFile shouldBe true
        }

        test("the rendered length lands beside the parsed text, outside the vault, and goes with it") {
            val root = newRoot()
            val library = libraryOver(root)
            val book = library.import("awkward.epub", EpubFixtures.awkward())
            val lengthFile = File(root.parentFile, "${root.name}-derived/books/${book.id}/length")

            lengthFile.isFile shouldBe true
            lengthFile.readText().toInt() shouldBe library.open(book.id)?.text?.renderedLength()
            root.resolve("books/${book.id}/length").exists() shouldBe false

            library.remove(book.id)

            lengthFile.isFile shouldBe false
        }

        test("the reading position round-trips through the directory vault") {
            val root = newRoot()
            val library = libraryOver(root)
            val book = library.import("awkward.epub", EpubFixtures.awkward())

            library.savePosition(ReadingPosition(book.id, offset = 987))

            root.resolve("progress/${ReadingPositionRecord.idOf(book.id)}.json").isFile shouldBe true
            library.position(book.id) shouldBe ReadingPosition(book.id, 987)
            library.open(book.id)?.position shouldBe ReadingPosition(book.id, 987)
        }

        test("a finished declaration lands in its own file under progress and round-trips") {
            val root = newRoot()
            val library = libraryOver(root)
            val book = library.import("awkward.epub", EpubFixtures.awkward())

            library.markFinished(book.id)

            root.resolve("progress/${FinishedBookRecord.idOf(book.id)}.json").isFile shouldBe true
            root.resolve("progress/${ReadingPositionRecord.idOf(book.id)}.json").isFile shouldBe false
            library.finished(book.id)?.bookId shouldBe book.id
            library.open(book.id)?.finished?.bookId shouldBe book.id
        }

        test("deleting a book removes its files on disk and writes both tombstones") {
            val root = newRoot()
            val tombstones = tombstonesBeside(root)
            val library = libraryOver(root, tombstones = tombstones)
            val book = library.import("awkward.epub", EpubFixtures.awkward())
            library.savePosition(ReadingPosition(book.id, offset = 12))
            library.markFinished(book.id)

            library.remove(book.id)

            root.resolve("books/${book.id}.json").isFile shouldBe false
            root.resolve("_attachments/${book.id}").isFile shouldBe false
            root.resolve("progress/${ReadingPositionRecord.idOf(book.id)}.json").isFile shouldBe false
            root.resolve("progress/${FinishedBookRecord.idOf(book.id)}.json").isFile shouldBe false
            File(root.parentFile, "${root.name}-derived/books/${book.id}/text.json").isFile shouldBe false
            library.listing().rows.map { row -> row.book } shouldBe emptyList()
            tombstones.get(book.id) shouldNotBe null
            tombstones.get(ReadingPositionRecord.idOf(book.id)) shouldNotBe null
            tombstones.get(FinishedBookRecord.idOf(book.id)) shouldNotBe null
        }
    })
