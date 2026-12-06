package app.lekto.core.book

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlin.time.Instant

/**
 * The Library's ordering rule (issue #188): the three books whose reading
 * position moved most recently lead, then every other book by title.
 */
class LibraryListingTest :
    FunSpec({

        @Suppress("LongParameterList") // A row fixture names each fact a case varies.
        fun row(
            title: String,
            owner: BookOwner = BookOwner.Vault,
            state: ReadingState = ReadingState.UNREAD,
            progress: BookProgress = BookProgress.NotStarted,
            chapterTitle: String? = null,
        ): LibraryRow = LibraryRow(
            book = Book(
                id = title.lowercase(),
                title = title,
                language = "en",
                format = BookFormat.TXT,
                fileName = "$title.txt",
            ),
            owner = owner,
            progress = progress,
            state = state,
            chapterTitle = chapterTitle,
        )

        /** A distinct last-read instant per reading order, so ties are explicit. */
        fun moment(minute: Int): Instant = Instant.fromEpochMilliseconds(minute * 60_000L)

        test("the three most recently read books lead, most recent first") {
            val alpha = row("Alpha")
            val bravo = row("Bravo")
            val charlie = row("Charlie")
            val delta = row("Delta")
            val echo = row("Echo")

            val listing = LibraryListing.of(
                rows = listOf(charlie, alpha, echo, bravo, delta),
                lastReadByBook = mapOf(
                    alpha.book.id to moment(4),
                    echo.book.id to moment(3),
                    bravo.book.id to moment(2),
                    delta.book.id to moment(1),
                ),
            )

            listing.lastRead.map { it.book.title } shouldBe listOf("Alpha", "Echo", "Bravo")
            listing.others.map { it.book.title } shouldBe listOf("Charlie", "Delta")
        }

        test("the rest keep title order, whatever order the rows arrive in") {
            val alpha = row("Alpha")
            val charlie = row("Charlie")
            val echo = row("Echo")

            val listing = LibraryListing.of(listOf(echo, alpha, charlie), emptyMap())

            listing.lastRead shouldBe emptyList()
            listing.others.map { it.book.title } shouldBe listOf("Alpha", "Charlie", "Echo")
        }

        test("books read at the same moment order by title, including the third place") {
            val alpha = row("Alpha")
            val bravo = row("Bravo")
            val charlie = row("Charlie")
            val delta = row("Delta")
            val readTogether = listOf(alpha, bravo, charlie, delta).associate { it.book.id to moment(1) }

            val listing = LibraryListing.of(listOf(delta, charlie, bravo, alpha), readTogether)

            listing.lastRead.map { it.book.title } shouldBe listOf("Alpha", "Bravo", "Charlie")
            listing.others.map { it.book.title } shouldBe listOf("Delta")
        }

        test("an empty vault lists nothing") {
            LibraryListing.of(emptyList(), emptyMap()) shouldBe LibraryListing()
        }

        test("a finished book falls into the title-ordered rest and never leads") {
            val alpha = row("Alpha", state = ReadingState.IN_PROGRESS)
            val bravo = row("Bravo")
            val charlie = row("Charlie", state = ReadingState.FINISHED)

            val listing = LibraryListing.of(
                rows = listOf(alpha, bravo, charlie),
                lastReadByBook = mapOf(
                    alpha.book.id to moment(2),
                    charlie.book.id to moment(3),
                ),
            )

            listing.lastRead.map { it.book.title } shouldBe listOf("Alpha")
            listing.others.map { it.book.title } shouldBe listOf("Bravo", "Charlie")
            listing.rowOf(charlie.book.id)?.state shouldBe ReadingState.FINISHED
        }

        test("a row carries its owner and its derived facts") {
            val alpha = row(
                "Alpha",
                owner = BookOwner.Vault,
                state = ReadingState.IN_PROGRESS,
                progress = BookProgress.Measured(10),
                chapterTitle = "XI",
            )
            val sample = row("Sample", owner = BookOwner.Sample)

            val listing = LibraryListing.of(listOf(alpha), mapOf(alpha.book.id to moment(1)))
                .copy(lastRead = listOf(sample) + listOf(alpha))

            listing.lastRead.first().owner shouldBe BookOwner.Sample
            listing.rowOf(alpha.book.id)?.owner shouldBe BookOwner.Vault
            listing.rowOf(alpha.book.id)?.chapterTitle shouldBe "XI"
            listing.rowOf(alpha.book.id)?.progress shouldBe BookProgress.Measured(10)
        }

        test("a book names its current chapter only when its row carries one") {
            val alpha = row("Alpha")

            LibraryListing.of(listOf(alpha), emptyMap()).rowOf(alpha.book.id)?.chapterTitle shouldBe null

            LibraryListing.of(
                rows = listOf(alpha.copy(chapterTitle = "XI")),
                lastReadByBook = mapOf(alpha.book.id to moment(1)),
            ).rowOf(alpha.book.id)?.chapterTitle shouldBe "XI"
        }
    })
