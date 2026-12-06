package app.lekto.artifact

import app.lekto.core.artifact.ArtifactInstaller
import app.lekto.core.artifact.ArtifactState
import app.lekto.core.artifact.PackDownloader
import app.lekto.core.dictionary.DictionaryPackFormat
import app.lekto.core.difficulty.DifficultyFormat
import app.lekto.core.language.OfferedArtifact
import app.lekto.core.language.OfferedDictionary
import app.lekto.core.vault.DerivedAssetStore
import app.lekto.dictionary.DictionaryServices
import app.lekto.difficulty.DifficultyServices
import app.lekto.testkit.FakeDictionaryPackFiles
import app.lekto.testkit.FakeDifficultyFiles
import app.lekto.testkit.InMemoryVaultFileSystem
import app.lekto.testkit.MISMATCHED_SHA256
import app.lekto.testkit.testOfferedArtifact
import app.lekto.testkit.testOfferedLanguage
import app.lekto.text.AppMessage
import app.lekto.text.TextKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The one artifact state holder (issue #386): the **Difficulty table** and the
 * **Dictionary pack** share one map, one install body and one callback, keyed by
 * the manifest's artifact name. The dispatcher is the test dispatcher, so the
 * asynchronous work is driven by virtual time rather than a wall clock.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@Suppress("TooManyFunctions", "MagicNumber") // One behaviour per test; the sizes and waits are parameters.
class ArtifactInstallControllerTest {

    private val derived = DerivedAssetStore(InMemoryVaultFileSystem())
    private val difficultyFiles = mutableMapOf<String, FakeDifficultyFiles>()
    private val dictionaryFiles = mutableMapOf<Pair<String, String>, FakeDictionaryPackFiles>()

    private val difficulty = DifficultyServices { language ->
        val files = FakeDifficultyFiles(derived, language)
        difficultyFiles[language] = files
        ArtifactInstaller(derived, files, DifficultyFormat(files, language))
    }

    private val dictionary = DictionaryServices { reading, translation ->
        val files = FakeDictionaryPackFiles(derived, reading, translation)
        dictionaryFiles[reading to translation] = files
        ArtifactInstaller(derived, files, DictionaryPackFormat(files, reading, translation))
    }

    /** The fake behind a language's table, building it first so its flags can be set. */
    private fun table(language: String): FakeDifficultyFiles {
        difficulty.installer(language)
        return difficultyFiles.getValue(language)
    }

    /** The fake behind a pair's pack, building it first so its flags can be set. */
    private fun pack(reading: String, translation: String): FakeDictionaryPackFiles {
        dictionary.installer(reading, translation)
        return dictionaryFiles.getValue(reading to translation)
    }

    private fun TestScope.controller(onInstalled: () -> Unit = {}): ArtifactInstallController =
        ArtifactInstallController(
            difficulty = difficulty,
            dictionary = dictionary,
            dispatcher = StandardTestDispatcher(testScheduler),
            scope = this,
            onInstalled = onInstalled,
        )

    @Test
    fun `refresh reads each published artifact's state, keyed by its manifest name`() = runTest {
        val controller = controller()
        controller.installDifficulty("en", difficultyArtifact("en"))
        controller.installDictionary("en", "fr", dictionaryArtifact("en", "fr"))
        advanceUntilIdle()

        controller.refresh(
            listOf(
                testOfferedLanguage(
                    "en",
                    difficulty = difficultyArtifact("en"),
                    dictionaries = listOf(OfferedDictionary("fr", dictionaryArtifact("en", "fr"))),
                ),
                testOfferedLanguage(
                    "fr",
                    difficulty = difficultyArtifact("fr"),
                    dictionaries = listOf(OfferedDictionary("en", dictionaryArtifact("fr", "en"))),
                ),
            ),
        )

        assertTrue(controller.states.value.getValue(difficultyArtifact("en").name).status is ArtifactState.Ready)
        assertTrue(controller.states.value.getValue(dictionaryArtifact("en", "fr").name).status is ArtifactState.Ready)
        assertEquals(ArtifactState.NotInstalled, controller.states.value.getValue(difficultyArtifact("fr").name).status)
        assertEquals(
            ArtifactState.NotInstalled,
            controller.states.value.getValue(dictionaryArtifact("fr", "en").name).status,
        )
    }

    @Test
    fun `an install downloads that artifact and reports it ready`() = runTest {
        val controller = controller()

        controller.installDifficulty("en", difficultyArtifact("en"))
        controller.installDictionary("en", "fr", dictionaryArtifact("en", "fr"))
        advanceUntilIdle()

        assertTrue(controller.states.value.getValue(difficultyArtifact("en").name).status is ArtifactState.Ready)
        assertTrue(controller.states.value.getValue(dictionaryArtifact("en", "fr").name).status is ArtifactState.Ready)
        assertEquals(1, difficultyFiles.getValue("en").downloads)
        assertEquals(1, dictionaryFiles.getValue("en" to "fr").downloads)
    }

    @Test
    fun `an install follows the manifest's own address for each kind`() = runTest {
        val controller = controller()
        val table = testOfferedArtifact(
            name = "lekto-difficulty-en.sqlite.gz",
            url = "https://data.test/lekto-difficulty-en.sqlite.gz",
        )
        val pack = testOfferedArtifact(
            name = "lekto-dictionary-en-fr.sqlite.gz",
            url = "https://data.test/lekto-dictionary-en-fr.sqlite.gz",
        )

        controller.installDifficulty("en", table)
        controller.installDictionary("en", "fr", pack)
        advanceUntilIdle()

        assertEquals(table.url, difficultyFiles.getValue("en").lastUrl)
        assertEquals(pack.url, dictionaryFiles.getValue("en" to "fr").lastUrl)
        assertTrue(controller.states.value.getValue(table.name).status is ArtifactState.Ready)
        assertTrue(controller.states.value.getValue(pack.name).status is ArtifactState.Ready)
    }

    @Test
    fun `an install refuses bytes whose digest is not the manifest's`() = runTest {
        table("en").servedSha256 = MISMATCHED_SHA256
        pack("en", "fr").servedSha256 = MISMATCHED_SHA256
        val controller = controller()

        controller.installDifficulty("en", difficultyArtifact("en"))
        controller.installDictionary("en", "fr", dictionaryArtifact("en", "fr"))
        advanceUntilIdle()

        assertTrue(controller.states.value.getValue(difficultyArtifact("en").name).status is ArtifactState.Corrupt)
        assertTrue(
            controller.states.value.getValue(dictionaryArtifact("en", "fr").name).status is ArtifactState.Corrupt,
        )
    }

    @Test
    fun `installing one artifact leaves another untouched`() = runTest {
        val controller = controller()
        controller.refresh(
            listOf(
                testOfferedLanguage(
                    "en",
                    difficulty = difficultyArtifact("en"),
                    dictionaries = listOf(OfferedDictionary("fr", dictionaryArtifact("en", "fr"))),
                ),
                testOfferedLanguage(
                    "fr",
                    difficulty = difficultyArtifact("fr"),
                    dictionaries = listOf(OfferedDictionary("en", dictionaryArtifact("fr", "en"))),
                ),
            ),
        )

        controller.installDifficulty("en", difficultyArtifact("en"))
        advanceUntilIdle()

        assertEquals(ArtifactState.NotInstalled, controller.states.value.getValue(difficultyArtifact("fr").name).status)
        assertEquals(0, table("fr").downloads, "no download for a language that was not installed")
    }

    @Test
    fun `a failed download becomes a message in that kind's own words and clears the installing flag`() = runTest {
        table("en").failure = IOException()
        pack("en", "fr").failure = IOException()
        val controller = controller()

        controller.installDifficulty("en", difficultyArtifact("en"))
        controller.installDictionary("en", "fr", dictionaryArtifact("en", "fr"))
        advanceUntilIdle()

        assertEquals(
            AppMessage.of(TextKey.MESSAGE_DIFFICULTY_DOWNLOAD_FAILED),
            controller.states.value.getValue(difficultyArtifact("en").name).error,
        )
        assertEquals(
            AppMessage.of(TextKey.MESSAGE_DICTIONARY_DOWNLOAD_FAILED),
            controller.states.value.getValue(dictionaryArtifact("en", "fr").name).error,
        )
        assertFalse(controller.states.value.getValue(difficultyArtifact("en").name).installing)
        assertFalse(controller.states.value.getValue(dictionaryArtifact("en", "fr").name).installing)
    }

    @Test
    fun `a dismissed error is gone for that artifact only`() = runTest {
        table("en").failure = IOException("offline")
        table("fr").failure = IOException("down")
        val controller = controller()
        controller.installDifficulty("en", difficultyArtifact("en"))
        controller.installDifficulty("fr", difficultyArtifact("fr"))
        advanceUntilIdle()

        controller.dismissError(difficultyArtifact("en").name)

        assertNull(controller.states.value.getValue(difficultyArtifact("en").name).error)
        assertEquals(AppMessage.external("down"), controller.states.value.getValue(difficultyArtifact("fr").name).error)
    }

    @Test
    fun `a successful install of either kind notifies so the reader recolours`() = runTest {
        val controller = controller(onInstalled = { notified++ })

        controller.installDifficulty("en", difficultyArtifact("en"))
        controller.installDictionary("en", "fr", dictionaryArtifact("en", "fr"))
        advanceUntilIdle()

        assertEquals(2, notified, "both kinds change what the reader sees, so both invalidate the composition")
    }

    @Test
    fun `a failed install does not notify`() = runTest {
        table("en").failure = IOException("offline")
        val controller = controller(onInstalled = { notified++ })

        controller.installDifficulty("en", difficultyArtifact("en"))
        advanceUntilIdle()

        assertEquals(0, notified, "a failed download changed nothing, so nothing recolours")
    }

    @Test
    fun `an install already in progress is not started again`() = runTest {
        val controller = controller()

        controller.installDictionary("en", "fr", dictionaryArtifact("en", "fr"))
        controller.installDictionary("en", "fr", dictionaryArtifact("en", "fr"))
        advanceUntilIdle()

        assertEquals(1, dictionaryFiles.getValue("en" to "fr").downloads)
    }

    @Suppress("InjectDispatcher") // The blocking download must run on a real thread, not the test's virtual one.
    @Test
    fun `stopping a download cancels it and clears the installing flag`() = runBlocking {
        val started = CountDownLatch(1)
        val release = CountDownLatch(1)
        val files = FakeDifficultyFiles(derived, "en")
        val services = DifficultyServices { language ->
            ArtifactInstaller(
                derived = derived,
                downloader = PackDownloader { _, _, _ ->
                    started.countDown()
                    release.await()
                },
                format = DifficultyFormat(files, language),
            )
        }
        val controller = ArtifactInstallController(
            difficulty = services,
            dictionary = null,
            dispatcher = Dispatchers.IO,
            scope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
        )
        val artifact = difficultyArtifact("en")

        controller.installDifficulty("en", artifact)
        assertTrue(started.await(5, TimeUnit.SECONDS), "the download did not start")
        controller.stop(artifact.name)
        release.countDown()

        assertFalse(
            controller.states.value.getValue(artifact.name).installing,
            "a stopped download is not still running",
        )
        assertTrue(controller.states.value.getValue(artifact.name).status is ArtifactState.NotInstalled)
    }

    @Test
    fun `a stopped download never reaches the reader`() = runTest {
        val controller = controller()
        val artifact = dictionaryArtifact("en", "fr")

        controller.installDictionary("en", "fr", artifact)
        controller.stop(artifact.name)
        advanceUntilIdle()

        assertEquals(
            0,
            dictionaryFiles.getValue("en" to "fr").downloads,
            "the cancelled work must not download after the stop",
        )
        assertFalse(controller.states.value.getValue(artifact.name).installing)
    }

    /** The asset the manifest publishes a language's table under. */
    private fun difficultyArtifact(language: String): OfferedArtifact =
        testOfferedArtifact("lekto-difficulty-$language.sqlite.gz")

    /** The asset the manifest publishes a pair's pack under. */
    private fun dictionaryArtifact(reading: String, translation: String): OfferedArtifact =
        testOfferedArtifact("lekto-dictionary-$reading-$translation.sqlite.gz")

    private var notified = 0
}
