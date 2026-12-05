package app.lekto.core.book

/**
 * The one place that knows where a book's derived assets live: one directory per
 * **Book**, so the set can be written, read and removed as a unit (issue #389).
 *
 * The layout is deliberately per book rather than per asset type: the directory
 * is the removal prefix, and a derived asset added later is removed with its
 * book without editing a caller. The paths stay app-private and never enter the
 * **Vault** (ADR-0005, ADR-0016).
 */
internal object BookDerivedPaths {

    /** The book's directory, with a trailing slash so it is also a safe removal prefix. */
    fun directory(bookId: String): String = "books/$bookId/"

    /** The parsed text's versioned envelope (ADR-0037). */
    fun text(bookId: String): String = "${directory(bookId)}text.json"

    /** The rendered length the Library reads without decoding the text (issue #196). */
    fun length(bookId: String): String = "${directory(bookId)}length"

    /** The chapter starts, indexed beside the text under the same version (ADR-0043). */
    fun chapters(bookId: String): String = "${directory(bookId)}chapters.json"

    /** The cover image the parser extracted (issue #259). */
    fun cover(bookId: String): String = "${directory(bookId)}cover"

    /** The resume snippet the last position save derived (issue #258). */
    fun snippet(bookId: String): String = "${directory(bookId)}snippet.txt"

    /** The directory holding every image the parse extracted, with its trailing slash. */
    fun images(bookId: String): String = "${directory(bookId)}images/"

    /** One extracted image, by the name the parsed text refers to (issue #263). */
    fun image(bookId: String, name: String): String = "${images(bookId)}$name"
}
