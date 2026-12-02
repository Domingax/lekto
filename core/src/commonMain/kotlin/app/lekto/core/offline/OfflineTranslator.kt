package app.lekto.core.offline

import kotlinx.coroutines.flow.Flow

/**
 * Whether an on-device model can answer, and why not when it cannot (spec #367).
 *
 * [Ready] means a model file is present and the device reports enough memory;
 * it does not mean the model is loaded. The settings card reads this on every
 * composition, so an implementation must never load the model to answer it.
 */
sealed interface OfflineAvailability {

    /** A model file is present and the device reports enough memory to run it. */
    data object Ready : OfflineAvailability

    /** No model file has been installed yet. */
    data object NotInstalled : OfflineAvailability

    /** The device reports less total memory than [requiredBytes] to run the model. */
    data class BelowMemoryFloor(val requiredBytes: Long) : OfflineAvailability

    /** A model file exists but the engine cannot use it, for [reason]. */
    data class Unusable(val reason: OfflineFailure) : OfflineAvailability
}

/**
 * Why the offline translator could not answer. The values are typed so the app
 * maps each to its own localised next step; an adapter never leaks an engine
 * message into the reading session.
 */
enum class OfflineFailure {
    /** The model file is absent, so there is nothing to load. */
    Missing,

    /** The engine could not load the model file, or generation failed. */
    LoadFailed,

    /** The process or the engine ran out of memory for the model. */
    OutOfMemory,

    /** The model file exists but is not a usable model. */
    Corrupt,

    /** The reader cancelled the translation. */
    Cancelled,

    /** This platform has no engine, so the feature is not available here. */
    EngineUnavailable,
}

/**
 * One streamed translation. [Delta] chunks arrive in order and are followed by
 * exactly one terminal event: [Completed] or [Failed]. A failure is a value,
 * never an exception into the reading session.
 */
sealed interface OfflineTranslationEvent {

    /** A piece of translated text, in the order the engine produced it. */
    data class Delta(val text: String) : OfflineTranslationEvent

    /** Generation finished; every delta has been emitted. */
    data object Completed : OfflineTranslationEvent

    /** Generation stopped without producing a usable answer, for [reason]. */
    data class Failed(val reason: OfflineFailure) : OfflineTranslationEvent
}

/**
 * The on-device translation seam (spec #367; ADR-0059): is a model available,
 * prepare it, translate a **containing sentence** as a stream, and release it.
 * The domain knows nothing about the engine, the filesystem or the platform;
 * the implementation lives in `:integrations:offline-translation`, and only the
 * app wires it (ARCHITECTURE.md).
 *
 * The offline translator is a first-class engine beside the **LLM provider**
 * (ADR-0022); it deliberately does not implement `LlmClient`, whose contract is
 * a base URL and an API key. The selected phrase is never sent: the panel shows
 * it, and this port receives the sentence that contains it, so ambiguous words
 * are disambiguated by context.
 *
 * Every failure is a first-class outcome. [prepare] returns an
 * [OfflineAvailability], [translate] emits [OfflineTranslationEvent.Failed],
 * and neither throws into the caller.
 */
interface OfflineTranslator {

    /** Answers from file presence and the reported memory floor; never loads the model. */
    fun availability(): OfflineAvailability

    /**
     * Loads the model if it is not already loaded. Blocking, so the caller runs
     * it off the UI thread; a load failure is an [OfflineAvailability], not an
     * exception.
     */
    fun prepare(): OfflineAvailability

    /**
     * Streams a translation of the **containing [sentence]** into the language
     * named by [targetLanguage] (an English name such as `French`). The flow is
     * cold: collecting it starts generation, and cancelling the collection stops
     * it.
     */
    fun translate(sentence: String, targetLanguage: String): Flow<OfflineTranslationEvent>

    /** Frees the model. Idempotent and safe from any state. */
    fun release()
}

/**
 * The prompt the prototype proved on the device (#368): the containing sentence
 * with Hy-MT3's instruction wrapper. The domain builds it so it is testable
 * without the engine, and the adapter only transports the result.
 *
 * [targetLanguage] is the **English language name** the measured prompt used
 * (`French`, not `fr`). No phrase, label or meta-instruction is added: the
 * labelled format leaked its labels and a meta-instruction was itself
 * translated.
 */
fun offlineTranslationPrompt(sentence: String, targetLanguage: String): String =
    "Translate the following text into $targetLanguage. " +
        "Note that you should only output the translated result without any " +
        "additional explanation:\n\n$sentence"

/** The total memory below which a model cannot be offered, about 5 GiB. */
const val OFFLINE_TRANSLATOR_MEMORY_FLOOR_BYTES: Long = 5_368_709_120L
