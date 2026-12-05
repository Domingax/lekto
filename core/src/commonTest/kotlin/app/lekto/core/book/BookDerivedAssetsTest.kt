package app.lekto.core.book

import app.lekto.core.text.BlockKind
import app.lekto.core.text.BookAsset
import app.lekto.core.text.ParsedBook
import app.lekto.core.text.StructuredText
import app.lekto.core.text.TextBlock
import app.lekto.core.text.TextRun
import app.lekto.core.vault.DerivedAssetStore
import app.lekto.testkit.InMemoryVaultFileSystem
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe

/**
 * A book's derived assets are one set under one directory (issue #389): a parse
 * writes them together, a later parse replaces the images it left, and a delete
 * removes the directory rather than enumerating the members.
 */
class BookDerivedAssetsTest :
    FunSpec({

        val text = StructuredText(
            title = "Book",
            language = "en",
            blocks = listOf(TextBlock(BlockKind.PARAGRAPH, listOf(TextRun("One.")))),
        )
        val picture = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47)
        val cover = byteArrayOf(1, 2, 3)

        fun assets(): Pair<BookDerivedAssets, DerivedAssetStore> {
            val derived = DerivedAssetStore(InMemoryVaultFileSystem())
            return BookDerivedAssets(derived) to derived
        }

        test("a parse writes the text, its length, its chapters, the images and the cover together") {
            val (assets, derived) = assets()

            assets.putParsed("book", ParsedBook(text, listOf(BookAsset("one.png", picture)), cover))

            derived.get("books/book/text.json") shouldNotBe null
            derived.get("books/book/length")?.decodeToString() shouldBe text.renderedLength().toString()
            derived.get("books/book/chapters.json") shouldNotBe null
            derived.get("books/book/cover") shouldBe cover
            derived.get("books/book/images/one.png") shouldBe picture
            assets.textOf("book") shouldBe text
        }

        test("a later parse replaces the images the previous one left") {
            val (assets, derived) = assets()
            assets.putParsed("book", ParsedBook(text, listOf(BookAsset("old.png", picture))))

            assets.putParsed("book", ParsedBook(text, listOf(BookAsset("new.png", picture))))

            derived.get("books/book/images/old.png") shouldBe null
            derived.get("books/book/images/new.png") shouldBe picture
        }

        test("removing a book removes its whole directory and leaves another book alone") {
            val (assets, derived) = assets()
            assets.putParsed("book", ParsedBook(text, listOf(BookAsset("one.png", picture)), cover))
            assets.putSnippet("book", "One.")
            assets.putParsed("other", ParsedBook(text))

            assets.remove("book")

            derived.paths().none { path -> path.startsWith("books/book/") } shouldBe true
            derived.paths().any { path -> path.startsWith("books/other/") } shouldBe true
        }

        test("a snippet is written and removed without touching the parse") {
            val (assets, derived) = assets()
            assets.putParsed("book", ParsedBook(text))

            assets.putSnippet("book", "One.")
            derived.get("books/book/snippet.txt")?.decodeToString() shouldBe "One."

            assets.putSnippet("book", null)
            derived.get("books/book/snippet.txt") shouldBe null
            assets.textOf("book") shouldBe text
        }

        test("an image path is the platform path under the book's directory") {
            val (assets, _) = assets()

            assets.imagePath("book", "one.png") shouldBe "books/book/images/one.png"
        }

        test("an image path a book id cannot carry is null") {
            val (assets, _) = assets()

            assets.imagePath("sample:en", "one.png") shouldBe null
        }
    })
