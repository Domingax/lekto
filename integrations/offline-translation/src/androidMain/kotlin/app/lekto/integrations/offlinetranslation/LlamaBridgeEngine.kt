package app.lekto.integrations.offlinetranslation

import com.llamatik.core.platform.GenStream
import com.llamatik.core.platform.LlamaBridge
import java.io.File

/**
 * The Android engine: the only file in the repository that names the Llamatik
 * runtime (MIT). Everything it exposes is behind [Engine], so the adapter and
 * its tests know nothing about the engine (ticket #369).
 *
 * Llamatik is process-global static state, so the adapter serialises calls and
 * cancels through [LlamaBridge.nativeCancelGenerate]. The generation parameters
 * are the ones the prototype measured on a 6 GB Pixel 6a (#368).
 */
internal actual fun platformEngine(): Engine? = LlamaBridgeEngine()

internal actual fun modelFileExists(path: String): Boolean = File(path).isFile

internal class LlamaBridgeEngine : Engine {

    override fun load(path: String): Boolean {
        // A previous model (or a failed load) must release its memory first.
        LlamaBridge.shutdown()
        LlamaBridge.updateGenerateParams(
            temperature = 0f,
            maxTokens = 128,
            topP = 0.9f,
            topK = 40,
            repeatPenalty = 1.1f,
            contextLength = 4096,
            numThreads = 4,
            useMmap = true,
            flashAttention = false,
            batchSize = 512,
            gpuLayers = 0,
        )
        return LlamaBridge.initGenerateModel(path)
    }

    override fun generate(prompt: String, onDelta: (String) -> Unit, onError: (String) -> Unit): Boolean {
        // Every generation starts from an empty session, as the prototype did.
        LlamaBridge.sessionReset()
        var failed = false
        LlamaBridge.generateStream(
            prompt,
            object : GenStream {
                override fun onDelta(text: String) = onDelta(text)

                override fun onComplete() = Unit

                override fun onError(message: String) {
                    failed = true
                    onError(message)
                }
            },
        )
        return !failed
    }

    override fun cancel() {
        LlamaBridge.nativeCancelGenerate()
    }

    override fun unload() {
        LlamaBridge.shutdown()
    }
}
