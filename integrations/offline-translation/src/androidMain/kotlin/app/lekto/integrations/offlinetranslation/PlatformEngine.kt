package app.lekto.integrations.offlinetranslation

import java.io.File

/**
 * The Android engine: the AAR ships natives for this platform's ABIs, so the
 * bridge is always wired (tickets #369, #426). The JVM target gates its engine
 * by OS and architecture instead.
 */
internal actual fun platformEngine(): Engine? = LlamaBridgeEngine()

internal actual fun modelFileExists(path: String): Boolean = File(path).isFile
