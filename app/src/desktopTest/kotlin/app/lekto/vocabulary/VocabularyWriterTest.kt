package app.lekto.vocabulary

import app.lekto.LocalChanges
import app.lekto.core.MasteryLevel
import app.lekto.core.readinglevel.ReaderLevels
import app.lekto.core.text.WordKey
import app.lekto.core.vault.DeviceId
import app.lekto.core.vault.JsonVaultStore
import app.lekto.core.vocabulary.VaultVocabulary
import app.lekto.core.vocabulary.Vocabulary
import app.lekto.core.vocabulary.VocabularyEntry
import app.lekto.reader.MasteryController
import app.lekto.testkit.FlakyVaultFileSystem
import app.lekto.testkit.InMemoryTombstoneStore
import app.lekto.testkit.deterministicSeams
import app.lekto.testkit.inMemoryVocabulary
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The one funnel every **Vocabulary entry** write goes through (issue #388): it
 * builds the entry, runs the blocking write on the injected dispatcher, and
 * returns the written entry, or `null` when nothing was written. The reader, the
 * Guide and the Vocabulary list all come through here, so the rules are proved
 * once instead of once per screen.
 */
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
@Suppress("TooManyFunctions") // One rule per test; splitting the funnel's contract hides it.
class VocabularyWriterTest {

    private val lantern = WordKey("en", "lantern")

    private fun masteryOver(
        vocabulary: Vocabulary = inMemoryVocabulary(),
        changes: LocalChanges = LocalChanges(),
    ): MasteryController = MasteryController(
        VocabularyController(vocabulary, changes),
        ReaderLevels.None,
        { null },
        changes,
    )

    private fun writerOver(
        vocabulary: Vocabulary = inMemoryVocabulary(),
        changes: LocalChanges = LocalChanges(),
        dispatcher: kotlinx.coroutines.CoroutineDispatcher = UnconfinedTestDispatcher(),
    ): Pair<VocabularyWriter, Vocabulary> = VocabularyWriter(masteryOver(vocabulary, changes), dispatcher) to vocabulary

    @Test
    fun aSaveStoresTheEntriesFactsAndTheBookItCameFrom() = runTest {
        val (writer, vocabulary) = writerOver()

        val saved = writer.save(
            key = lantern,
            surface = "lantern",
            translation = "lanterne",
            contextSentence = "The lantern burned all night.",
            level = MasteryLevel.LEARNED,
            bookId = "b1",
        )

        assertEquals(lantern, saved?.key)
        assertEquals("lantern", saved?.surface)
        assertEquals("lanterne", saved?.translation)
        assertEquals("The lantern burned all night.", saved?.contextSentence)
        assertEquals(MasteryLevel.LEARNED, saved?.mastery)
        assertEquals(listOf("b1"), saved?.bookIds)
        // The written record is the vault's, not a copy the caller kept.
        assertEquals(saved, vocabulary.entryFor(lantern))
    }

    @Test
    fun aSaveWithoutAStoreWritesNothingAndReturnsNull() = runTest {
        val writer = VocabularyWriter(mastery = null, dispatcher = UnconfinedTestDispatcher())

        val saved = writer.save(lantern, "lantern", "lanterne", null, MasteryLevel.FAMILIAR)

        assertNull(saved, "a build with no vocabulary store saves nothing")
    }

    @Test
    fun aRefusedVaultReturnsNullAndLeavesTheVocabularyEmpty() = runTest {
        val files = FlakyVaultFileSystem().apply { failOn = { path -> path.startsWith("vocabulary/") } }
        val vocabulary = VaultVocabulary(
            JsonVaultStore(files),
            InMemoryTombstoneStore(),
            deterministicSeams(),
            DeviceId("device-a"),
        )
        val (writer, _) = writerOver(vocabulary)

        val saved = writer.save(lantern, "lantern", "lanterne", null, MasteryLevel.FAMILIAR)

        assertNull(saved)
        assertTrue(vocabulary.all().isEmpty(), "the refused write must not leave an entry")
    }

    @Test
    fun raisingALevelStartsFromTheStoredEntryAndKeepsItsTranslation() = runTest {
        val vocabulary = inMemoryVocabulary()
        vocabulary.save(
            VocabularyEntry(
                key = lantern,
                surface = "lantern",
                translation = "lanterne",
                mastery = MasteryLevel.RECOGNIZED,
            ),
        )
        val (writer, _) = writerOver(vocabulary)

        val raised = writer.raise(lantern, MasteryLevel.KNOWN)

        assertEquals(MasteryLevel.KNOWN, raised?.mastery)
        assertEquals("lanterne", raised?.translation, "a derived translation never reaches the vault (ADR-0032)")
        assertEquals(1, vocabulary.all().size, "raising is not a second entry")
    }

    @Test
    fun raisingAnUnknownWordWritesNothing() = runTest {
        val (writer, vocabulary) = writerOver()

        val raised = writer.raise(lantern, MasteryLevel.KNOWN)

        assertNull(raised)
        assertTrue(vocabulary.all().isEmpty())
    }

    @Test
    fun aDeleteRemovesTheStoredEntry() = runTest {
        val vocabulary = inMemoryVocabulary()
        vocabulary.save(VocabularyEntry(lantern, "lantern", mastery = MasteryLevel.LEARNED))
        val (writer, _) = writerOver(vocabulary)

        writer.delete(lantern)

        assertTrue(vocabulary.all().isEmpty())
    }

    @Test
    fun theWriteRunsOnTheInjectedDispatcherNotTheCaller() = runTest {
        val vocabulary = inMemoryVocabulary()
        val (writer, _) = writerOver(vocabulary, dispatcher = StandardTestDispatcher(testScheduler))

        launch(UnconfinedTestDispatcher(testScheduler)) {
            writer.save(lantern, "lantern", "lanterne", null, MasteryLevel.FAMILIAR, bookId = "b1")
        }

        assertTrue(vocabulary.all().isEmpty(), "the vault write waits for the injected dispatcher")
        advanceUntilIdle()
        assertFalse(vocabulary.all().isEmpty(), "the vault write landed once the dispatcher ran")
    }

    @Test
    fun raisingWaitsForTheInjectedDispatcher() = runTest {
        val vocabulary = inMemoryVocabulary()
        vocabulary.save(VocabularyEntry(lantern, "lantern", mastery = MasteryLevel.RECOGNIZED))
        val (writer, _) = writerOver(vocabulary, dispatcher = StandardTestDispatcher(testScheduler))

        launch(UnconfinedTestDispatcher(testScheduler)) { writer.raise(lantern, MasteryLevel.KNOWN) }

        assertEquals(
            MasteryLevel.RECOGNIZED,
            vocabulary.entryFor(lantern)?.mastery,
            "the level write waits for the injected dispatcher",
        )
        advanceUntilIdle()
        assertEquals(MasteryLevel.KNOWN, vocabulary.entryFor(lantern)?.mastery)
    }

    @Test
    fun deletingWaitsForTheInjectedDispatcher() = runTest {
        val vocabulary = inMemoryVocabulary()
        vocabulary.save(VocabularyEntry(lantern, "lantern", mastery = MasteryLevel.LEARNED))
        val (writer, _) = writerOver(vocabulary, dispatcher = StandardTestDispatcher(testScheduler))

        launch(UnconfinedTestDispatcher(testScheduler)) { writer.delete(lantern) }

        assertEquals(1, vocabulary.all().size, "the delete waits for the injected dispatcher")
        advanceUntilIdle()
        assertTrue(vocabulary.all().isEmpty())
    }

    @Test
    fun aLandedSaveRaisesOneChangeSignal() = runTest {
        val changes = LocalChanges()
        val (writer, _) = writerOver(changes = changes)
        var signals = 0
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            changes.content.collect { signals++ }
        }

        writer.save(lantern, "lantern", "lanterne", null, MasteryLevel.FAMILIAR)

        assertEquals(1, signals, "one save is one content change, so sync pushes it once")
    }
}
