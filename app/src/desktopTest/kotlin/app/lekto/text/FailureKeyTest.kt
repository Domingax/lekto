package app.lekto.text

import app.lekto.core.dictionary.DictionaryUnavailable
import app.lekto.core.llm.LlmFailure
import app.lekto.core.secret.SecretResult
import app.lekto.core.speech.SpeechFailure
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The typed failure mapping (ADR-0065): every kind of a core failure resolves to
 * its own copy, in the full table, so the compiler's totality cannot hide two
 * kinds that quietly share one phrase.
 */
class FailureKeyTest {

    @Test
    fun `every LLM failure maps to its own line`() {
        val expected = mapOf(
            LlmFailure.Incomplete to TextKey.CORE_LLM_INCOMPLETE,
            LlmFailure.Unreachable to TextKey.CORE_LLM_UNREACHABLE,
            LlmFailure.RejectedKey to TextKey.CORE_LLM_REJECTED_KEY,
            LlmFailure.NotFound to TextKey.CORE_LLM_NOT_FOUND,
            LlmFailure.RateLimited to TextKey.CORE_LLM_RATE_LIMITED,
            LlmFailure.BadRequest to TextKey.CORE_LLM_BAD_REQUEST,
            LlmFailure.UnknownModel to TextKey.CORE_LLM_UNKNOWN_MODEL,
            LlmFailure.MissingSession to TextKey.CORE_LLM_MISSING_SESSION,
            LlmFailure.NoFunds to TextKey.CORE_LLM_NO_FUNDS,
            LlmFailure.ServerError to TextKey.CORE_LLM_SERVER_ERROR,
            LlmFailure.ModelsIncomplete to TextKey.CORE_MODELS_INCOMPLETE,
            LlmFailure.MissingKey to TextKey.CORE_MODELS_MISSING_KEY,
            LlmFailure.Unsupported to TextKey.CORE_MODELS_UNSUPPORTED,
            LlmFailure.Empty to TextKey.CORE_MODELS_EMPTY,
        )

        assertEquals(expected, LlmFailure.entries.associateWith(LlmFailure::textKey))
        assertEachKindHasItsOwnKey(LlmFailure.entries.map(LlmFailure::textKey))
    }

    @Test
    fun `every dictionary failure maps to its own line`() {
        val expected = mapOf(
            DictionaryUnavailable.NotInstalled to TextKey.CORE_DICTIONARY_NOT_INSTALLED,
            DictionaryUnavailable.UnknownLanguage to TextKey.CORE_DICTIONARY_UNKNOWN_LANGUAGE,
        )

        assertEquals(expected, DictionaryUnavailable.entries.associateWith(DictionaryUnavailable::textKey))
        assertEachKindHasItsOwnKey(DictionaryUnavailable.entries.map(DictionaryUnavailable::textKey))
    }

    @Test
    fun `every speech failure maps to its own line`() {
        val expected = mapOf(
            SpeechFailure.UnknownLanguage to TextKey.CORE_SPEECH_UNKNOWN_LANGUAGE,
            SpeechFailure.NoEngine to TextKey.CORE_SPEECH_NO_ENGINE,
            SpeechFailure.Failed to TextKey.CORE_SPEECH_FAILED,
            SpeechFailure.Starting to TextKey.CORE_SPEECH_STARTING,
        )

        assertEquals(expected, SpeechFailure.entries.associateWith(SpeechFailure::textKey))
        assertEachKindHasItsOwnKey(SpeechFailure.entries.map(SpeechFailure::textKey))
    }

    @Test
    fun `the unavailable secret store maps to its one line`() {
        assertEquals(TextKey.CORE_SECRET_UNAVAILABLE, SecretResult.Unavailable.textKey())
    }

    private fun assertEachKindHasItsOwnKey(keys: List<TextKey>) {
        assertEquals(keys.size, keys.toSet().size, "two kinds of one failure share a phrase")
    }
}
