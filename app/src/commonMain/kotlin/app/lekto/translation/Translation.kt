package app.lekto.translation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import app.lekto.AppEnvironment
import app.lekto.language.LanguageSettingsController
import app.lekto.reader.PhraseSelection
import kotlinx.coroutines.CoroutineScope

/**
 * The phrase-translation state holder the reader owns, wired from the
 * [AppEnvironment]'s provider and **Offline translator** services (issues #89,
 * #371). Kept beside the controller so the reader destination only names the
 * bundle rather than rebuilding it. The [languageSettings]' **Translation
 * language** (ADR-0034) is read at the moment of a request, so the prompt asks for
 * the language the reader wants.
 */
@Composable
internal fun rememberTranslation(
    environment: AppEnvironment,
    scope: CoroutineScope,
    languageSettings: LanguageSettingsController?,
    onEngineChanged: () -> Unit = {},
): Translation {
    val changed = rememberUpdatedState(onEngineChanged)
    val controller = remember(
        environment.llm,
        environment.secrets,
        environment.offlineTranslation,
        environment.dispatcher,
        scope,
    ) {
        val llm = environment.llm
        val offline = environment.offlineTranslation
        if (llm != null || offline != null) {
            PhraseTranslationController(
                settings = llm?.settings,
                secrets = environment.secrets,
                client = llm?.client,
                engineSettings = offline?.engineSettings,
                translator = offline?.translator,
                installer = offline?.let { services -> OfflineModelInstall { services.models.install() } },
                runMarker = offline?.runMarker,
                onEngineChanged = { changed.value() },
                dispatcher = environment.dispatcher,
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
