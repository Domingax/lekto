package app.lekto.translation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import app.lekto.core.secret.SecretStore
import app.lekto.language.LanguageSettingsController
import app.lekto.platform.LlmServices
import app.lekto.platform.OfflineTranslationServices
import app.lekto.reader.PhraseSelection
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope

/**
 * The phrase-translation state holder the reader owns, wired from the provider
 * and **Offline translator** services (issues #89, #371). It takes those services
 * explicitly rather than the whole [app.lekto.platform.AppEnvironment] (issue #392): a
 * screen module names what it consumes, and nothing below the composition root
 * depends on the platform's bundle.
 *
 * The [languageSettings]' **Translation language** (ADR-0034) is read at the
 * moment of a request, so the prompt asks for the language the reader wants.
 */
@Suppress("LongParameterList") // The provider and offline services, the dispatcher, the scope and the language.
@Composable
internal fun rememberTranslation(
    llm: LlmServices?,
    secrets: SecretStore?,
    offlineTranslation: OfflineTranslationServices?,
    dispatcher: CoroutineDispatcher,
    scope: CoroutineScope,
    languageSettings: LanguageSettingsController?,
    onEngineChanged: () -> Unit = {},
): Translation {
    val changed = rememberUpdatedState(onEngineChanged)
    val controller = remember(llm, secrets, offlineTranslation, dispatcher, scope) {
        if (llm != null || offlineTranslation != null) {
            PhraseTranslationController(
                settings = llm?.settings,
                secrets = secrets,
                client = llm?.client,
                engineSettings = offlineTranslation?.engineSettings,
                translator = offlineTranslation?.translator,
                installer = offlineTranslation?.let { services -> OfflineModelInstall { services.models.install() } },
                runMarker = offlineTranslation?.runMarker,
                onEngineChanged = { changed.value() },
                dispatcher = dispatcher,
                scope = scope,
            )
        } else {
            null
        }
    }
    val state = controller?.state?.collectAsState()?.value ?: PhraseTranslationUiState()
    return remember(controller, state, languageSettings) { Translation(controller, state, languageSettings) }
}

/**
 * The phrase panel's translation state and the transitions it drives (issues #89,
 * #371), bundled so the reader's lookup value carries one field rather than a
 * controller, its state and its callbacks.
 */
internal class Translation(
    private val controller: PhraseTranslationController?,
    val state: PhraseTranslationUiState,
    private val languageSettings: LanguageSettingsController?,
) {

    /** Starts translating [phrase] with the chosen engine, into the reader's translation language. */
    fun start(phrase: PhraseSelection) {
        controller?.translate(phrase.text, phrase.sentence, languageSettings?.translationLanguage)
    }

    /** Stops the stream and returns the panel to its resting state. */
    fun dismiss() {
        controller?.dismiss()
    }

    /** Stops the stream and leaves a neutral resting state. */
    fun cancel() {
        controller?.cancel()
    }

    /** Retries the phrase the panel last showed. */
    fun retry() {
        controller?.retry()
    }

    /** Downloads the damaged model again and retries the last phrase once it is installed. */
    fun redownload() {
        controller?.redownload()
    }

    /** Marks the reader opening, so a run that never finished is reported once. */
    fun readerOpened() {
        controller?.readerOpened()
    }

    /** Switches to the configured provider and retries the last phrase. */
    fun useProvider() {
        controller?.useProvider()
    }

    /** Unloads the offline model when the reader leaves the book. */
    fun release() {
        controller?.release()
    }
}
