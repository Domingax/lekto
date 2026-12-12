package app.lekto.integrations.offlinetranslation

import java.io.File

/**
 * The desktop engine: Llamatik's JVM artefact ships natives for Linux x86-64,
 * Windows x86-64 and macOS arm64 only, so the OS and architecture are probed
 * before the bridge is wired (ticket #426). Elsewhere the adapter reports
 * [app.lekto.core.offline.OfflineFailure.EngineUnavailable] instead of offering a
 * model download that could not load.
 */
internal actual fun platformEngine(): Engine? =
    DesktopEngineSupport.engineFor(System.getProperty("os.name"), System.getProperty("os.arch"))

/**
 * The composition root's gate: whether this OS/architecture pair is one the JVM
 * artefact covers. It is the same matrix [platformEngine] applies to the host, so
 * a build that reports the engine unavailable wires no offline services at all
 * rather than offering a download that could not load (ticket #428).
 */
fun isOfflineTranslationSupported(osName: String, osArch: String): Boolean =
    DesktopEngineSupport.isCovered(osName, osArch)

internal actual fun modelFileExists(path: String): Boolean = File(path).isFile

/**
 * The desktop platform gate, kept separate from the host so the matrix can be
 * tested without running on three machines. The names are the ones the JVM
 * reports in `os.name` and `os.arch`; both spellings each architecture appears
 * under are accepted.
 */
internal object DesktopEngineSupport {

    /** This OS/architecture pair's engine, or `null` when the artefact does not cover it. */
    fun engineFor(osName: String, osArch: String): Engine? =
        if (isCovered(osName, osArch)) LlamaBridgeEngine() else null

    /** Whether the JVM artefact ships a native for [osName] and [osArch]. */
    fun isCovered(osName: String, osArch: String): Boolean {
        val name = osName.lowercase()
        val architecture = osArch.lowercase()
        val x64 = architecture == "amd64" || architecture == "x86_64"
        val arm64 = architecture == "aarch64" || architecture == "arm64"
        return when {
            name.startsWith("linux") -> x64
            name.startsWith("windows") -> x64
            name.startsWith("mac") -> arm64
            else -> false
        }
    }
}
