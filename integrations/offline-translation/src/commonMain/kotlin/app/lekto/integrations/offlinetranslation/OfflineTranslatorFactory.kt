package app.lekto.integrations.offlinetranslation

import app.lekto.core.offline.OfflineTranslator
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

/**
 * Creates the engine-backed [OfflineTranslator] the app wires (ticket #369).
 * [modelPath] resolves the hand-placed model file, [totalMemoryBytes] is the
 * device's reported total memory (or `null` when the platform cannot report it),
 * and [dispatcher] runs the blocking engine calls — the app passes a background
 * dispatcher, tests pass their own.
 *
 * On a platform with no engine the returned translator reports
 * [app.lekto.core.offline.OfflineFailure.EngineUnavailable]. Android is always
 * covered; the desktop targets are Linux x86-64, Windows x86-64 and macOS arm64,
 * and `PlatformEngine` gates the rest (ticket #426).
 */
fun offlineTranslator(
    modelPath: () -> String?,
    totalMemoryBytes: Long?,
    dispatcher: CoroutineDispatcher = Dispatchers.Default,
): OfflineTranslator = LlamatikOfflineTranslator(
    engine = platformEngine(),
    modelPath = modelPath,
    totalMemoryBytes = totalMemoryBytes,
    dispatcher = dispatcher,
)

/** This platform's engine, or `null` when its artefacts do not cover the host. */
internal expect fun platformEngine(): Engine?

/** Whether [path] names a model file; availability must never load it. */
internal expect fun modelFileExists(path: String): Boolean
