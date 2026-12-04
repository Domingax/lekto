package app.lekto.integrations.offlinetranslation

import java.io.File

/**
 * The desktop engine: desktop has no engine at launch (spec #367), so the
 * adapter reports `EngineUnavailable` and this module compiles without the
 * Android AAR. Never add Llamatik to `jvmMain`.
 */
internal actual fun platformEngine(): Engine? = null

internal actual fun modelFileExists(path: String): Boolean = File(path).isFile
