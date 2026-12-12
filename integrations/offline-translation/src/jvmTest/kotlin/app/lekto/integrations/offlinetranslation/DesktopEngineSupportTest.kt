package app.lekto.integrations.offlinetranslation

import app.lekto.core.offline.OfflineAvailability
import app.lekto.core.offline.OfflineFailure
import kotlinx.coroutines.Dispatchers
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/**
 * The desktop gate (ticket #426): the JVM artefact ships natives for Linux
 * x86-64, Windows x86-64 and macOS arm64, and nothing else. The matrix is
 * asserted here on any host, so macOS Intel and Linux arm64 report
 * `EngineUnavailable` instead of a download that would fail to load.
 */
@Suppress("InjectDispatcher") // Availability never dispatches; the adapter needs a value.
class DesktopEngineSupportTest {

    @Test
    fun `covers Linux x86-64, Windows x86-64 and macOS arm64`() {
        val covered = listOf(
            "Linux" to "amd64",
            "Linux" to "x86_64",
            "Windows 11" to "amd64",
            "Windows 10" to "x86_64",
            "Mac OS X" to "aarch64",
            "Mac OS X" to "arm64",
        )

        covered.forEach { (osName, osArch) ->
            assertEquals(true, DesktopEngineSupport.isCovered(osName, osArch), "$osName/$osArch is covered")
        }
    }

    @Test
    fun `the public gate exposes the same matrix to the composition root`() {
        assertEquals(true, isOfflineTranslationSupported("Linux", "amd64"))
        assertEquals(true, isOfflineTranslationSupported("Windows 11", "amd64"))
        assertEquals(true, isOfflineTranslationSupported("Mac OS X", "aarch64"))
        assertEquals(false, isOfflineTranslationSupported("Mac OS X", "x86_64"))
        assertEquals(false, isOfflineTranslationSupported("Linux", "aarch64"))
    }

    @Test
    fun `reports macOS Intel unavailable`() {
        assertEquals(false, DesktopEngineSupport.isCovered("Mac OS X", "x86_64"))
        assertNull(DesktopEngineSupport.engineFor("Mac OS X", "x86_64"))
    }

    @Test
    fun `reports Linux arm64 unavailable`() {
        assertEquals(false, DesktopEngineSupport.isCovered("Linux", "aarch64"))
        assertNull(DesktopEngineSupport.engineFor("Linux", "aarch64"))
    }

    @Test
    fun `reports an unknown platform unavailable`() {
        assertEquals(false, DesktopEngineSupport.isCovered("FreeBSD", "amd64"))
        assertNull(DesktopEngineSupport.engineFor("FreeBSD", "amd64"))
    }

    @Test
    fun `a covered platform wires the engine without loading a model`() {
        val engine = assertNotNull(DesktopEngineSupport.engineFor("Linux", "amd64"))
        val translator = LlamatikOfflineTranslator(
            engine = engine,
            modelPath = { existingFile() },
            totalMemoryBytes = null,
            dispatcher = Dispatchers.Default,
        )

        assertEquals(OfflineAvailability.Ready, translator.availability())
    }

    @Test
    fun `an uncovered platform reports the engine unavailable`() {
        val translator = LlamatikOfflineTranslator(
            engine = DesktopEngineSupport.engineFor("Mac OS X", "x86_64"),
            modelPath = { existingFile() },
            totalMemoryBytes = null,
            dispatcher = Dispatchers.Default,
        )

        assertEquals(
            OfflineAvailability.Unusable(OfflineFailure.EngineUnavailable),
            translator.availability(),
        )
    }

    private fun existingFile(): String = Files.createTempFile("lekto-offline", ".gguf").toFile().apply {
        deleteOnExit()
    }.absolutePath
}
