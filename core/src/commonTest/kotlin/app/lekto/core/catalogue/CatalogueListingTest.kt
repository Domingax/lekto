package app.lekto.core.catalogue

import app.lekto.core.book.Book
import app.lekto.core.book.BookFormat
import io.kotest.common.ExperimentalKotest
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.kotest.property.Arb
import io.kotest.property.PropTestConfig
import io.kotest.property.arbitrary.element
import io.kotest.property.arbitrary.list
import io.kotest.property.arbitrary.map
import io.kotest.property.forAll

/**
 * The **Catalogue**'s row rule (issue #359): offered languages, the **Library**'s
 * ownership, title-and-author search and the language chips, together, as the
 * one pure list the screen renders.
 */
@OptIn(ExperimentalKotest::class)
class CatalogueListingTest :
    FunSpec({

        test("offered languages are those with an entry, each once, in name order") {
            val entries = listOf(
                anEntry(language = "it", sourceId = "italian"),
                anEntry(language = "en", sourceId = "english"),
                anEntry(language = "it", sourceId = "another-italian"),
            )

            CatalogueListing.of(entries).offeredLanguages shouldContainExactly listOf("en", "it")
            CatalogueListing.of(emptyList()).offeredLanguages shouldBe emptyList()
        }

        test("an entry is owned when a book's origin names the same source and identity") {
            val entry = anEntry(source = "standard_ebooks", sourceId = "pride")

            val listing = CatalogueListing.of(
                listOf(entry),
                books = listOf(
                    aBook(CatalogueOrigin("standard_ebooks", "pride", "https://example.com/pride", "CC0-1.0")),
                ),
            )

            listing.rows.single() shouldBe CatalogueRow(entry, owned = true)
        }

        test("a different source or identity, or a hand-imported book, does not mark an entry owned") {
            val entry = anEntry(source = "standard_ebooks", sourceId = "pride")

            val differentSource = aBook(CatalogueOrigin("liber_liber", "pride", "https://example.com/pride", "CC0-1.0"))
            val differentId =
                aBook(CatalogueOrigin("standard_ebooks", "another", "https://example.com/another", "CC0-1.0"))
            val handImported = aBook(catalogue = null)

            listOf(differentSource, differentId, handImported).forEach { book ->
                CatalogueListing.of(listOf(entry), books = listOf(book)).rows.single().owned shouldBe false
            }
        }

        test("ownership answers for an entry the query or a chip hides") {
            val entry = anEntry(sourceId = "pride")
            val owned = aBook(CatalogueOrigin("standard_ebooks", "pride", "https://example.com/pride", "CC0-1.0"))

            val hiddenByQuery = CatalogueListing.of(listOf(entry), books = listOf(owned), query = "zzz")
            val hiddenByChip = CatalogueListing.of(
                listOf(entry),
                books = listOf(owned),
                selectedLanguages = setOf("it"),
            )

            hiddenByQuery.rows shouldBe emptyList()
            hiddenByQuery.owns(entry) shouldBe true
            hiddenByChip.owns(entry) shouldBe true
        }

        test("rows are ordered by title, ignoring case, whatever order the entries arrive in") {
            val entries = listOf(
                anEntry(title = "zebra", sourceId = "zebra"),
                anEntry(title = "Alpha", sourceId = "alpha"),
                anEntry(title = "bravo", sourceId = "bravo"),
            )

            CatalogueListing.of(entries).rows.map { row -> row.entry.title } shouldContainExactly
                listOf("Alpha", "bravo", "zebra")
        }

        test("a query matches the title and the author, ignoring case") {
            val entries = listOf(
                anEntry(title = "Les Misérables", author = "Victor Hugo", sourceId = "miserables"),
                anEntry(title = "Pride and Prejudice", author = "Jane Austen", sourceId = "pride"),
            )

            CatalogueListing.of(entries, query = "MISÉRABLES").rows.map { it.entry.title } shouldBe
                listOf("Les Misérables")
            CatalogueListing.of(entries, query = "AUSTEN").rows.map { it.entry.title } shouldBe
                listOf("Pride and Prejudice")
        }

        test("a query ignores accents on either side of the match") {
            val accented = listOf(anEntry(title = "Les Misérables", author = "Victor Hugo", sourceId = "miserables"))
            val plain = listOf(anEntry(title = "Les Miserables", author = "Victor Hugo", sourceId = "miserables"))

            CatalogueListing.of(accented, query = "miserables").rows.map { it.entry.title } shouldBe
                listOf("Les Misérables")
            CatalogueListing.of(plain, query = "misérables").rows.map { it.entry.title } shouldBe
                listOf("Les Miserables")
        }

        test("a blank query lists every entry, and a query that matches nothing lists none") {
            val entries = listOf(anEntry(title = "Alpha", sourceId = "a"), anEntry(title = "Bravo", sourceId = "b"))

            CatalogueListing.of(entries, query = "  ").rows.map { it.entry.title } shouldContainExactly
                listOf("Alpha", "Bravo")
            CatalogueListing.of(entries, query = "charlie").rows shouldBe emptyList()
        }

        test("a selected language narrows the rows, and the offered languages stay the whole asset's") {
            val entries = listOf(
                anEntry(language = "en", title = "English", sourceId = "en"),
                anEntry(language = "it", title = "Italian", sourceId = "it"),
            )

            val listing = CatalogueListing.of(entries, selectedLanguages = setOf("it"))

            listing.rows.map { it.entry.title } shouldBe listOf("Italian")
            listing.offeredLanguages shouldBe listOf("en", "it")
        }

        test("an empty or unoffered selection narrows nothing, so a selection cannot empty the list") {
            val entries = listOf(
                anEntry(language = "en", title = "English", sourceId = "en"),
                anEntry(language = "it", title = "Italian", sourceId = "it"),
            )

            listOf(emptySet(), setOf("fr"), setOf("fr", "de")).forEach { selection ->
                CatalogueListing.of(entries, selectedLanguages = selection).rows.map { it.entry.title }
                    .shouldContainExactly(listOf("English", "Italian"))
            }
        }

        test("a selection mixes offered and unoffered languages by keeping the offered ones") {
            val entries = listOf(
                anEntry(language = "en", title = "English", sourceId = "en"),
                anEntry(language = "it", title = "Italian", sourceId = "it"),
            )

            CatalogueListing.of(entries, selectedLanguages = setOf("it", "fr")).rows.map { it.entry.title } shouldBe
                listOf("Italian")
        }

        test("a query and a chip selection apply together") {
            val entries = listOf(
                anEntry(language = "en", title = "The Moonstone", author = "Wilkie Collins", sourceId = "moonstone"),
                anEntry(language = "en", title = "The Woman in White", author = "Wilkie Collins", sourceId = "woman"),
                anEntry(language = "it", title = "I Malavoglia", author = "Giovanni Verga", sourceId = "malavoglia"),
            )

            val listing = CatalogueListing.of(entries, query = "collins", selectedLanguages = setOf("en", "fr"))

            listing.rows.map { it.entry.title } shouldContainExactly listOf("The Moonstone", "The Woman in White")
        }

        test("a chip selection never removes every row from a non-empty catalogue") {
            val languages = Arb.list(Arb.element("en", "it", "fr"), 1..8)
            val selections = Arb.list(Arb.element("en", "it", "fr", "de"), 0..4).map { it.toSet() }

            forAll(
                PropTestConfig(seed = 20261130, iterations = 200),
                languages,
                selections,
            ) { entryLanguages, selection ->
                val entries = entryLanguages.mapIndexed { index, language ->
                    anEntry(language = language, title = "Book $index", sourceId = "book-$index")
                }

                CatalogueListing.of(entries, selectedLanguages = selection).rows.isNotEmpty()
            }
        }
    })

/** An entry shaped like a source's, with the fields this rule reads a test can vary. */
@Suppress("LongParameterList") // One parameter per field the rule reads; a bundle would hide it.
private fun anEntry(
    source: String = "standard_ebooks",
    sourceId: String = "book",
    title: String = "A Book",
    author: String? = "An Author",
    language: String = "en",
    description: String? = null,
): CatalogueEntry = CatalogueEntry(
    source = source,
    sourceId = sourceId,
    title = title,
    author = author,
    language = language,
    description = description,
    fileUrl = "https://example.com/$sourceId.epub",
    pageUrl = "https://example.com/$sourceId",
    fileName = "book.epub",
    licence = "CC0-1.0",
)

/** A book in the **Library**, optionally carrying where it came from. */
private fun aBook(catalogue: CatalogueOrigin?): Book = Book(
    id = "book",
    title = "A Book",
    language = "en",
    format = BookFormat.EPUB,
    fileName = "book.epub",
    catalogueSource = catalogue?.source,
    catalogueSourceId = catalogue?.sourceId,
    cataloguePageUrl = catalogue?.pageUrl,
    catalogueLicence = catalogue?.licence,
)
