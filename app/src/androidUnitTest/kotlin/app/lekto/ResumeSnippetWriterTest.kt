package app.lekto

import app.lekto.core.book.Book
import app.lekto.core.book.BookFormat
import app.lekto.core.book.LibraryServices
import app.lekto.core.book.ReadingPosition
import app.lekto.core.book.VaultServices
import app.lekto.core.book.bookLibrary
import app.lekto.core.text.BLOCK_SEPARATOR
import app.lekto.core.text.TextBlock
import app.lekto.core.text.TxtParser
import app.lekto.core.vault.DerivedAssetStore
import app.lekto.core.vault.DeviceId
import app.lekto.testkit.InMemoryTombstoneStore
import app.lekto.testkit.InMemoryVaultFileSystem
import app.lekto.testkit.InMemoryVaultStore
import app.lekto.testkit.deterministicSeams
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The page-turn path that stores the **Resume snippet** on Android (issue #258;
 * the twin of the desktop lane, issue #73): the [ReadingProgressWriter] hands the
 * open session's blocks to the library with the position, so the paragraph the
 * reader landed in is written beside the book without a parse. A legacy save
 * carries no text and writes none.
 */
@Suppress("InjectDispatcher") // The test is the caller: Unconfined makes the save land before the assertion.
class ResumeSnippetWriterTest {

    private fun library(): Pair<LibraryServices, Book> {
        val services = bookLibrary(
            vault = VaultServices(
                vault = InMemoryVaultStore(),
                derived = DerivedAssetStore(InMemoryVaultFileSystem()),
                parsers = mapOf(BookFormat.TXT to TxtParser()),
                tombstones = InMemoryTombstoneStore(),
                seams = deterministicSeams(),
                deviceId = DeviceId("device-a"),
            ),
            changes = LocalChanges(),
        )
        val book = services.library.import("Lantern.txt", "First paragraph.\n\nSecond paragraph.".encodeToByteArray())
        return services to book
    }

    private fun writerOver(library: LibraryServices): ReadingProgressWriter {
        val save: suspend (ReadingPosition, List<TextBlock>) -> Unit = { position, blocks ->
            library.sessions.savePosition(position, blocks)
        }
        return ReadingProgressWriter(
            CoroutineScope(Dispatchers.Unconfined),
            Dispatchers.Unconfined,
            save,
        )
    }

    @Test
    fun aPositionSaveWritesTheParagraphTheReaderLandedIn() {
        val (services, book) = library()
        val blocks = requireNotNull(services.sessions.open(book.id)).text.blocks
        val second = blocks[0].text.length + BLOCK_SEPARATOR.length

        writerOver(services).record(ReadingPosition(book.id, second), blocks)

        assertEquals("Second paragraph.", services.library.listing().rowOf(book.id)?.snippet)
    }

    @Test
    fun aLegacySaveWithoutTextWritesNoSnippet() {
        val (services, book) = library()

        writerOver(services).record(ReadingPosition(book.id, 0))

        assertNull(services.library.listing().rowOf(book.id)?.snippet)
    }
}
