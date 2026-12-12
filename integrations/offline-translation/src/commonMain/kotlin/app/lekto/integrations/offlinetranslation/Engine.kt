package app.lekto.integrations.offlinetranslation

/**
 * The engine behind the **Offline translator** port, reduced to the four calls
 * the adapter needs (ticket #369). It exists so the adapter's mapping — prompt,
 * event order, cancellation, release — is proved against a fake in `jvmTest`
 * without the 1.26 GB model; the production implementation is [LlamaBridgeEngine],
 * shared by the Android and desktop targets, and it is the only file that names
 * the engine.
 */
internal interface Engine {

    /** Loads the model at [path]; `false` means the engine could not load it. */
    fun load(path: String): Boolean

    /**
     * Generates from [prompt], handing each text chunk to [onDelta] and an engine
     * message to [onError]. Blocks until generation ends; `false` means it failed
     * without reporting one through [onError].
     */
    fun generate(prompt: String, onDelta: (String) -> Unit, onError: (String) -> Unit): Boolean

    /** Asks a running generation to stop. Safe when nothing is running. */
    fun cancel()

    /** Frees the loaded model. Idempotent. */
    fun unload()
}
