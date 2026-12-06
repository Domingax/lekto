package app.lekto.core.speech

/** Why the platform cannot pronounce a word, as a fact the app translates (ADR-0065). */
enum class SpeechFailure {

    /** The book carries no language, so no voice can be chosen. */
    UnknownLanguage,

    /** The device has no speech engine at all. */
    NoEngine,

    /** The engine could not start the utterance. */
    Failed,

    /** Android's engine is still starting up. */
    Starting,
}

/**
 * The honest outcomes of asking the platform to pronounce a word (issue #21).
 * Pronunciation is never stored — it is an action with a result — and a language
 * with no installed voice is a message, not a failure.
 */
sealed interface SpeechResult {

    /** The platform accepted [text] and is speaking it, or is about to. */
    data class Spoken(val text: String) : SpeechResult

    /** The platform has no voice for [language]; the reader is told, not shown an error. */
    data class NoVoice(val language: String?) : SpeechResult

    /** No speech engine is available, or the utterance could not start; [reason] names why. */
    data class Unavailable(val reason: SpeechFailure) : SpeechResult
}

/**
 * The speech seam (issue #21): speak [text] aloud in BCP-47 [language], reporting
 * an honest outcome when the platform has no engine or no voice for the language.
 *
 * Android backs it with `android.speech.tts.TextToSpeech`; desktop with a JVM
 * binding to the operating system's synthesizer (ADR-0019). The call is
 * **blocking** — on desktop it runs a process, on Android it may touch the
 * engine — so callers run it off the UI thread.
 */
fun interface Pronouncer {
    /** Speaks [text] in [language], or reports why it cannot. */
    fun speak(text: String, language: String?): SpeechResult
}
