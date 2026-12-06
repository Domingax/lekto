package app.lekto.text

import app.lekto.core.dictionary.DictionaryUnavailable
import app.lekto.core.llm.LlmFailure
import app.lekto.core.secret.SecretResult
import app.lekto.core.speech.SpeechFailure

// The one place a core failure becomes copy (ADR-0065): each seam's failure kind
// maps to the TextKey that names it, and nothing else may index a CORE_* key.
// The mapping is a key rather than a sentence, so a direct surface renders it
// with texts[failure.textKey()] and a deferred one stores it in an AppMessage.
// The compiler proves each `when` is total; FailureKeyTest pins each kind to its
// own phrase.

/** A **LLM provider** failure's line: the ten connection facts and the four model-list ones. */
@Suppress("CyclomaticComplexMethod") // One arm per kind; the exhaustive table is the point.
fun LlmFailure.textKey(): TextKey = when (this) {
    LlmFailure.Incomplete -> TextKey.CORE_LLM_INCOMPLETE
    LlmFailure.Unreachable -> TextKey.CORE_LLM_UNREACHABLE
    LlmFailure.RejectedKey -> TextKey.CORE_LLM_REJECTED_KEY
    LlmFailure.NotFound -> TextKey.CORE_LLM_NOT_FOUND
    LlmFailure.RateLimited -> TextKey.CORE_LLM_RATE_LIMITED
    LlmFailure.BadRequest -> TextKey.CORE_LLM_BAD_REQUEST
    LlmFailure.UnknownModel -> TextKey.CORE_LLM_UNKNOWN_MODEL
    LlmFailure.MissingSession -> TextKey.CORE_LLM_MISSING_SESSION
    LlmFailure.NoFunds -> TextKey.CORE_LLM_NO_FUNDS
    LlmFailure.ServerError -> TextKey.CORE_LLM_SERVER_ERROR
    LlmFailure.ModelsIncomplete -> TextKey.CORE_MODELS_INCOMPLETE
    LlmFailure.MissingKey -> TextKey.CORE_MODELS_MISSING_KEY
    LlmFailure.Unsupported -> TextKey.CORE_MODELS_UNSUPPORTED
    LlmFailure.Empty -> TextKey.CORE_MODELS_EMPTY
}

/** An offline dictionary failure's line. */
fun DictionaryUnavailable.textKey(): TextKey = when (this) {
    DictionaryUnavailable.NotInstalled -> TextKey.CORE_DICTIONARY_NOT_INSTALLED
    DictionaryUnavailable.UnknownLanguage -> TextKey.CORE_DICTIONARY_UNKNOWN_LANGUAGE
}

/** A pronunciation failure's line. */
fun SpeechFailure.textKey(): TextKey = when (this) {
    SpeechFailure.UnknownLanguage -> TextKey.CORE_SPEECH_UNKNOWN_LANGUAGE
    SpeechFailure.NoEngine -> TextKey.CORE_SPEECH_NO_ENGINE
    SpeechFailure.Failed -> TextKey.CORE_SPEECH_FAILED
    SpeechFailure.Starting -> TextKey.CORE_SPEECH_STARTING
}

/** An unavailable **Secret store**'s line; it has one reason, so it needs no enum. */
fun SecretResult.Unavailable.textKey(): TextKey = TextKey.CORE_SECRET_UNAVAILABLE
