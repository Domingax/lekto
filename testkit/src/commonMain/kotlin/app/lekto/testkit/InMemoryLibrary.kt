package app.lekto.testkit

import app.lekto.core.book.Book
import app.lekto.core.book.BookFormat
import app.lekto.core.book.BookOwner
import app.lekto.core.book.BookProgress
import app.lekto.core.book.BookSessions
import app.lekto.core.book.FinishedBook
import app.lekto.core.book.ImportProgress
import app.lekto.core.book.Library
import app.lekto.core.book.LibraryListing
import app.lekto.core.book.LibraryRow
import app.lekto.core.book.ReadingPosition
import app.lekto.core.book.ReadingProgress
import app.lekto.core.book.ReadingSession
import app.lekto.core.book.ReadingState
import app.lekto.core.book.paragraphAt
import app.lekto.core.catalogue.CatalogueOrigin
import app.lekto.core.sample.Sample
import app.lekto.core.sample.SampleCatalogContent
import app.lekto.core.text.BlockKind
import app.lekto.core.text.Chapter
import app.lekto.core.text.StructuredText
import app.lekto.core.text.TextBlock
import app.lekto.core.text.TextRun
import app.lekto.core.text.chapterStarts
import app.lekto.core.text.chapterTitleAt
import kotlin.time.Instant

/** How many paragraphs the fake's books hold: enough to span several pages at any test viewport. */
private const val PARAGRAPHS = 40

/** The test book's title, so a shelf test names the same book the fake imported. */
private const val TEST_TITLE = "The Lantern Keeper"

/** The rendered length the fake reports for a book whose length a test does not set (issue #196). */
private const val DEFAULT_LENGTH = 1000

/**
 * The one shared in-memory [Library] (issue #408): a shelf held in memory, over
 * no vault and no derived store, with the reader's [BookSessions] beside it.
 *
 * Before issue #408 each app test file wrote its own `BookLibrary` double, so an
 * interface change was felt four times. This fake replaces them: it imports a
 * canned book, opens it, moves its position, declares it **Finished**, and can
 * stand in for the device's one **Sample book** from a [SampleCatalogContent].
 *
 * The hooks a test needs — a position to open at, a mark that a book was read
 * last, a failure to inject — are methods rather than constructor copies of the
 * production seams, so a case reads as the fact it means.
 */
@Suppress("TooManyFunctions", "LongParameterList") // One function per member, plus the knobs a case varies.
class InMemoryLibrary(
    private val chapters: Boolean = false,
    /** The books whose cover the fake reports, by book id; the value is the row's cover bytes. */
    private val covers: Map<String, ByteArray> = emptyMap(),
    /** The sample catalogue this fake ships, so a guide test needs no derived store (issue #278). */
    private var samples: SampleCatalogContent? = null,
    private val failure: Exception? = null,
    private val deleteFailure: Exception? = null,
    private val measureFailure: Boolean = false,
    private val progress: Float = 0f,
) : Library,
    BookSessions {

    private var stored: List<Book> = emptyList()
    private val positions = mutableMapOf<String, Int>()
    private val lengths = mutableMapOf<String, Int>()
    private val lastRead = mutableMapOf<String, Long>()
    private val finishedBooks = mutableMapOf<String, FinishedBook>()
    private val snippets = mutableMapOf<String, String>()
    private var reads = 0L

    /** The sample's own reading facts, kept beside the vault's books (issue #278). */
    private var sampleRow: LibraryRow? = null
    private var samplePosition: Int? = null
    private var sampleFinished: FinishedBook? = null
    private var sampleLanguage: String? = null

    /** What each [import] handed the shelf, so a test can pin the name, the bytes and the origin. */
    val imports: MutableList<Imported> = mutableListOf()

    /** The books whose length the shelf asked to repair, so a test can pin the background work. */
    val measured: MutableList<String> = mutableListOf()

    /** The books a repair already attempted, so a permanent failure is not retried (issue #196). */
    private val attempted = mutableSetOf<String>()

    /** One import the fake recorded. */
    data class Imported(val fileName: String, val bytes: ByteArray, val origin: CatalogueOrigin?)

    /** A test hook: the caller's loading flag, read at the moment the shelf is listed. */
    var isLoading: () -> Boolean = { false }

    /** Whether the shelf was read while the caller's state said a list was loading. */
    var readWhileLoading: Boolean = false
        private set

    override val sessions: BookSessions get() = this

    @Synchronized
    override fun listing(): LibraryListing {
        readWhileLoading = isLoading()
        val rows = stored.map(::rowOf)
        val listing = LibraryListing.of(
            rows = rows,
            lastReadByBook = lastRead.mapValues { (_, order) -> Instant.fromEpochMilliseconds(order) },
        )
        val sample = sampleRow ?: return listing
        return listing.copy(lastRead = listOf(sample) + listing.lastRead)
    }

    @Synchronized
    override fun repairProgress(): LibraryListing {
        val pending = stored.filter { book ->
            positions.containsKey(book.id) && book.id !in lengths && book.id !in attempted
        }
        measured += pending.map { book -> book.id }
        attempted += pending.map { book -> book.id }
        if (!measureFailure) pending.forEach { book -> lengths.putIfAbsent(book.id, DEFAULT_LENGTH) }
        return listing()
    }

    /** Imports a canned book, so a test needs no parser and no bytes it can read. */
    fun import(fileName: String, bytes: ByteArray): Book = import(fileName, bytes, {}, null)

    /** Imports a canned book, reporting [onProgress] once, as the production shelf does. */
    fun import(fileName: String, bytes: ByteArray, onProgress: (ImportProgress) -> Unit): Book =
        import(fileName, bytes, onProgress, null)

    @Synchronized
    override fun import(
        fileName: String,
        bytes: ByteArray,
        onProgress: (ImportProgress) -> Unit,
        origin: CatalogueOrigin?,
    ): Book {
        onProgress(ImportProgress(app.lekto.core.book.ImportStage.PARSING, progress))
        failure?.let { throw it }
        imports += Imported(fileName, bytes.copyOf(), origin)
        val book = Book(
            id = "b${stored.size + 1}",
            title = TEST_TITLE,
            language = "en",
            format = BookFormat.ofFileName(fileName) ?: BookFormat.TXT,
            fileName = fileName,
            catalogueSource = origin?.source,
            catalogueSourceId = origin?.sourceId,
            cataloguePageUrl = origin?.pageUrl,
            catalogueLicence = origin?.licence,
        )
        stored = stored + book
        return book
    }

    @Synchronized
    override fun remove(bookId: String) {
        if (Sample.isIdentity(bookId)) {
            if (sampleRow?.book?.id == bookId) {
                sampleRow = null
                samplePosition = null
                sampleFinished = null
                sampleLanguage = null
            }
            return
        }
        deleteFailure?.let { throw it }
        stored = stored.filterNot { book -> book.id == bookId }
        positions.remove(bookId)
        lengths.remove(bookId)
        lastRead.remove(bookId)
        finishedBooks.remove(bookId)
        snippets.remove(bookId)
    }

    @Synchronized
    override fun materialise(language: String): LibraryRow? {
        val sample = samples?.sampleOf(language) ?: return null
        sampleLanguage = language
        samplePosition = null
        sampleFinished = null
        sampleRow = sampleRowOf(sample)
        return sampleRow
    }

    override fun sample(language: String): Sample? = samples?.sampleOf(language)

    @Synchronized
    @Suppress("ReturnCount") // A sample id and a vault id are two owners; each answers or declines.
    override fun open(id: String): ReadingSession? {
        if (Sample.isIdentity(id)) return sampleSession(id)
        val book = stored.firstOrNull { it.id == id } ?: return null
        return ReadingSession(
            book = book,
            text = longText(book),
            position = positions[book.id]?.let { offset -> ReadingPosition(book.id, offset) },
            finished = finishedBooks[book.id],
        )
    }

    @Synchronized
    override fun savePosition(position: ReadingPosition, blocks: List<TextBlock>) {
        if (Sample.isIdentity(position.bookId)) {
            if (sampleRow?.book?.id == position.bookId) samplePosition = position.offset
            return
        }
        positions[position.bookId] = position.offset
        lastRead[position.bookId] = ++reads
        if (blocks.isEmpty()) return
        val snippet = blocks.paragraphAt(position.offset)?.text
        if (snippet == null) snippets.remove(position.bookId) else snippets[position.bookId] = snippet
    }

    @Synchronized
    override fun setFinished(bookId: String, finished: Boolean) {
        if (Sample.isIdentity(bookId)) {
            if (sampleRow?.book?.id == bookId) sampleFinished = if (finished) sampleFinishedAt(bookId) else null
            return
        }
        if (finished) {
            if (stored.none { book -> book.id == bookId }) return
            finishedBooks[bookId] = sampleFinishedAt(bookId)
        } else {
            finishedBooks.remove(bookId)
        }
    }

    /** The books the shelf holds, in the order it lists them; a convenience over [listing]. */
    @Synchronized fun books(): List<Book> = listing().rows.map { row -> row.book }

    /** The **Finished** declaration for [bookId], so a test can wait for the asynchronous write. */
    @Synchronized fun finished(bookId: String): FinishedBook? = finishedBooks[bookId]

    /** The last snippet written, so a test can wait for the asynchronous save. */
    @Synchronized fun savedSnippet(): String? = snippets.values.firstOrNull()

    /** The last offset written, so a test can wait for the asynchronous save. */
    @Synchronized fun savedOffset(): Int? = positions.values.firstOrNull()

    /** Test hook: opens [bookId] at [offset], and optionally pretends its length is cached. */
    @Synchronized fun readAt(bookId: String, offset: Int, length: Int? = null) {
        positions[bookId] = offset
        if (length != null) lengths[bookId] = length
    }

    /** Test hook: pretends the book's **Reading position** last moved after the others. */
    @Synchronized fun markRead(bookId: String) {
        lastRead[bookId] = ++reads
    }

    /** Test hook: pretends the vault now holds [book], as a restored import would. */
    @Synchronized fun recognize(book: Book) {
        stored = stored + book
    }

    /** Test hook: ships [catalogue], so a library built earlier can still carry the guide's sample. */
    @Synchronized
    fun shipSamples(catalogue: SampleCatalogContent) {
        samples = catalogue
    }

    /** The cover bytes the fake reports for [bookId], when a test set any. */
    fun coverBytes(bookId: String): ByteArray? = covers[bookId]

    /** The row the shelf shows for [book], with every derived fact the fake knows. */
    private fun rowOf(book: Book): LibraryRow {
        val offset = positions[book.id]
        return LibraryRow(
            book = book,
            owner = BookOwner.Vault,
            progress = offset
                ?.let { position -> BookProgress.forPosition(ReadingPosition(book.id, position), lengths[book.id]) }
                ?: BookProgress.NotStarted,
            state = ReadingState.of(hasPosition = offset != null, finished = book.id in finishedBooks),
            chapterTitle = offset?.let { position -> chapterTitleAt(book, position) },
            snippet = snippets[book.id],
            coverPath = book.id.takeIf { id -> id in covers }?.let { id -> "covers/$id" },
        )
    }

    /** The sample's row, from the catalogue entry and its own reading facts. */
    private fun sampleRowOf(sample: Sample): LibraryRow {
        val length = sampleText(sample).renderedLength()
        val position = samplePosition
        return LibraryRow(
            book = sampleBook(sample),
            owner = BookOwner.Sample,
            progress = position
                ?.let { offset -> BookProgress.Measured(ReadingProgress(offset, length).percent) }
                ?: BookProgress.NotStarted,
            state = ReadingState.of(hasPosition = position != null, finished = sampleFinished != null),
        )
    }

    /** The sample's reading session, when it is the one this device holds. */
    @Suppress("ReturnCount") // Three guards name the ways there is no sample to open.
    private fun sampleSession(id: String): ReadingSession? {
        val sample = samples?.samples?.firstOrNull { entry -> entry.identity == id } ?: return null
        if (sampleRow?.book?.id != id || sampleLanguage != sample.language) return null
        return ReadingSession(
            book = sampleBook(sample),
            text = sampleText(sample),
            position = samplePosition?.let { offset -> ReadingPosition(id, offset) },
            finished = sampleFinished,
        )
    }

    private fun sampleBook(sample: Sample): Book = Book(
        id = sample.identity,
        title = sample.title,
        language = sample.language,
        format = BookFormat.TXT,
        fileName = "sample-${sample.language}.txt",
        author = sample.author,
    )

    private fun sampleText(sample: Sample): StructuredText = StructuredText(
        title = sample.title,
        language = sample.language,
        author = sample.author,
        blocks = sample.paragraphs.map { paragraph -> TextBlock(BlockKind.PARAGRAPH, listOf(TextRun(paragraph))) },
    )

    private fun sampleFinishedAt(bookId: String): FinishedBook =
        FinishedBook(bookId, Instant.fromEpochMilliseconds(++reads))

    /** The chapter the position sits in, when the fake ships chapters. */
    private fun chapterTitleAt(book: Book, offset: Int): String? {
        if (!chapters) return null
        return longText(book).chapterStarts().chapterTitleAt(offset)
    }

    /** A long page of canned prose, so the reader and the shelf have something to show. */
    private fun longText(book: Book): StructuredText = StructuredText(
        title = book.title,
        language = book.language,
        chapters = if (chapters) {
            listOf(Chapter("First", startBlock = 0), Chapter("Second", startBlock = PARAGRAPHS / 2))
        } else {
            emptyList()
        },
        blocks = List(PARAGRAPHS) {
            TextBlock(
                BlockKind.PARAGRAPH,
                listOf(
                    TextRun("On the quiet evening."),
                ),
            )
        },
    )

    /** A measured length a test reads back, so the controller's percentage case is exact. */
    fun measuredLength(): Int = DEFAULT_LENGTH

    /** The position a row reports, so a test can pin the percentage arithmetic. */
    fun progressOf(bookId: String): ReadingProgress? = positions[bookId]?.let { offset ->
        ReadingProgress(offset, lengths[bookId] ?: DEFAULT_LENGTH)
    }
}
