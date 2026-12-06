package app.lekto.core.book

/**
 * Who owns a **Library** row (CONTEXT.md, "Book owner"): the **Vault** or the
 * one **Sample book**.
 *
 * The distinction is the reason the listing can carry both without a second row
 * shape: a surface that counts or syncs the reader's books keeps [Vault] rows,
 * and the sample stays a derived asset that is never one of them (ADR-0005).
 */
enum class BookOwner {

    /** An imported book: a **Vault** record whose facts sync. */
    Vault,

    /** The materialised **Sample book**: a **Derived asset**, never a vault record. */
    Sample,
}

/**
 * One row of the **Library** (issue #408): the book, who owns it, and every
 * derived fact its card and the **Resume block** state.
 *
 * The facts travel with the row rather than in parallel maps keyed by book id,
 * so a surface reads one value and cannot pair a book with another's progress.
 * [progress], [state], [chapterTitle], [snippet] and [coverPath] are all derived
 * beside the **Vault** (ADR-0005): a wiped derived store loses them and nothing
 * the reader authored.
 *
 * [coverPath] is the cover's app-private address, not its bytes: a surface
 * decodes it with its own platform (ADR-0017). `null` means the book has no
 * stored cover, so the row keeps its **Reading language** plaque. [snippet] is
 * the **Resume snippet** as a value, because a shelf already holds it.
 */
data class LibraryRow(
    val book: Book,
    val owner: BookOwner,
    val progress: BookProgress,
    val state: ReadingState,
    val chapterTitle: String? = null,
    val snippet: String? = null,
    val coverPath: String? = null,
)
