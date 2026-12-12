package app.lekto

import app.lekto.platform.OfflineTranslationServices
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/**
 * The desktop composition (ticket #428): the **Offline translator** is wired on
 * the three OS/architecture pairs the desktop engine covers, and absent — not
 * half-wired with a null translator — on the two it does not. The probe is
 * injected, so the matrix is asserted on any host, and the app gets the same
 * rule the integration module's engine gate uses.
 *
 * The model root is structural: `desktopOfflineTranslation` builds its store over
 * `root/models`, a sibling of the vault's `root/vault`, and the vault export reads
 * records alone, so an export or sync cannot reach the weights (ADR-0005,
 * ADR-0067). The composition test does not assert the path through the installer:
 * its only observable path, `installedPath()`, requires a complete 1.26 GB file,
 * and inventing one would test the fixture rather than the wiring. Building the
 * services against a real directory proves the root is usable.
 */
class DesktopOfflineTranslationTest {

    @Test
    fun `Linux x86-64 is wired`() = assertWired("Linux", "amd64")

    @Test
    fun `Windows x86-64 is wired`() = assertWired("Windows 11", "x86_64")

    @Test
    fun `macOS arm64 is wired`() = assertWired("Mac OS X", "aarch64")

    @Test
    fun `macOS Intel is not wired`() = assertNotWired("Mac OS X", "x86_64")

    @Test
    fun `Linux arm64 is not wired`() = assertNotWired("Linux", "aarch64")

    /** Building the services against a real directory proves the model and settings roots are usable. */
    private fun assertWired(osName: String, osArch: String) = withRoot { root ->
        val services = assertNotNull(desktopOfflineTranslation(root = root, osName = osName, osArch = osArch))
        assertNotNull(services.translator, "a wired platform must have an engine, never a null translator")
    }

    private fun assertNotWired(osName: String, osArch: String) = withRoot { root ->
        val services: OfflineTranslationServices? =
            desktopOfflineTranslation(root = root, osName = osName, osArch = osArch)
        assertNull(services)
    }

    private fun withRoot(block: (File) -> Unit) {
        val root = Files.createTempDirectory("lekto-desktop-offline").toFile()
        try {
            block(root)
        } finally {
            root.deleteRecursively()
        }
    }
}
