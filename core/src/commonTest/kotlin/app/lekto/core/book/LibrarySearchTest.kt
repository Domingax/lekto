package app.lekto.core.book

import io.kotest.common.ExperimentalKotest
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.property.Arb
import io.kotest.property.PropTestConfig
import io.kotest.property.arbitrary.element
import io.kotest.property.arbitrary.list
import io.kotest.property.arbitrary.map
import io.kotest.property.forAll
import kotlin.time.Instant

/** A row whose book's id and file name are derived from its title, so a case is short to write. */
private fun row(title: String, language: String = "en", fileName: String = "$title.txt"): LibraryRow = LibraryRow(
    book = Book(
        id = "$title/$fileName",
        title = title,
        language = language,
        format = BookFormat.TXT,
        fileName = fileName,
    ),
    owner = BookOwner.Vault,
    progress = BookProgress.NotStarted,
    state = ReadingState.UNREAD,
)

/** Titles built from ASCII pieces, so the property's independent filter and the folded one agree. */
private val asciiTitles: Arb<String> = Arb.list(
    Arb.element("Alpha", "beta ", "Gemma", "delta", "-", " "),
    0..4,
).map { pieces -> pieces.joinToString("") }

/** Queries over that alphabet: substrings, full titles, case variants, blanks and misses. */
private val queries: Arb<String> = Arb.element("a", "ALPHA", "lph", "Gemma", "delta", " ", "-", "zz")

/**
 * The Library's search (issue #173): a title query, matched as a case- and
 * accent-insensitive substring, flattening the `Continue reading` split into one
 * title-ordered list.
 */
@OptIn(ExperimentalKotest::class)
class LibrarySearchTest :
    FunSpec({

        test("a blank query lists every row in the order the screen shows them") {
            val read = row("Zebra")
            val other = row("Alpha")

            LibraryListing(lastRead = listOf(read), others = listOf(other)).matching("")
                .map { it.book.title } shouldBe listOf("Zebra", "Alpha")
        }

        test("a query matches a substring of the title anywhere in it") {
            val listing = LibraryListing(others = listOf(row("The Lantern Keeper")))

            listing.matching("lant").map { it.book.title } shouldBe listOf("The Lantern Keeper")
        }

        test("a query ignores case") {
            val listing = LibraryListing(others = listOf(row("The Lantern Keeper")))

            listing.matching("LANTERN").map { it.book.title } shouldBe listOf("The Lantern Keeper")
        }

        test("a query ignores accents, whichever side carries them") {
            val accented = LibraryListing(others = listOf(row("Émile")))
            val plain = LibraryListing(others = listOf(row("Emile")))

            accented.matching("emile").map { it.book.title } shouldBe listOf("Émile")
            accented.matching("EMILE").map { it.book.title } shouldBe listOf("Émile")
            plain.matching("émile").map { it.book.title } shouldBe listOf("Emile")
        }

        test("a query never matches the file name or the language") {
            val listing = LibraryListing(
                others = listOf(row("Lantern Keeper", language = "fr", fileName = "proust.epub")),
            )

            listing.matching("proust") shouldBe emptyList()
            listing.matching("fr") shouldBe emptyList()
        }

        test("a query flattens the two groups into title order") {
            val listing = LibraryListing(
                lastRead = listOf(row("Zebra")),
                others = listOf(row("Alpha"), row("Bravo")),
            )

            listing.matching("a").map { it.book.title } shouldBe listOf("Alpha", "Bravo", "Zebra")
        }

        test("a query trims its outer whitespace, and a blank one behaves as no query") {
            val listing = LibraryListing(others = listOf(row("The Lantern Keeper")))

            listing.matching("  lantern  ").map { it.book.title } shouldBe listOf("The Lantern Keeper")
            listing.matching("   ").map { it.book.title } shouldBe listOf("The Lantern Keeper")
        }

        test("a query keeps exactly the rows whose title contains it, whatever order the vault returns") {
            forAll(
                PropTestConfig(seed = 20261020, iterations = 300),
                Arb.list(asciiTitles, 0..8),
                queries,
            ) { titles, query ->
                val rows = titles.mapIndexed { index, title ->
                    LibraryRow(
                        book = Book("b$index", title, "en", BookFormat.TXT, "f$index.txt"),
                        owner = BookOwner.Vault,
                        progress = BookProgress.NotStarted,
                        state = ReadingState.UNREAD,
                    )
                }
                val read = rows
                    .filterIndexed { index, _ -> index % 2 == 0 }
                    .associate { row ->
                        row.book.id to
                            Instant.fromEpochMilliseconds(row.book.id.removePrefix("b").toLong())
                    }
                val listing = LibraryListing.of(rows, read)
                // A blank query keeps the screen order; a real one flattens it into
                // title order (issue #173).
                val shown = listing.lastRead + listing.others
                val expected = if (query.trim().isEmpty()) {
                    shown
                } else {
                    shown
                        .filter { row -> row.book.title.contains(query.trim(), ignoreCase = true) }
                        .sortedBy { row -> row.book.title.lowercase() }
                }

                listing.matching(query).map { row -> row.book.id } == expected.map { row -> row.book.id }
            }
        }
    })
