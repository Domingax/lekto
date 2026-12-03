package app.lekto.translation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import app.lekto.core.dictionary.TranslationShortcut
import app.lekto.core.offline.TranslationEngine
import app.lekto.text.AppMessage
import app.lekto.text.AppTexts
import app.lekto.text.LocalAppTexts
import app.lekto.text.TextKey
import app.lekto.theme.LektoSpacing
import app.lekto.ui.LOOKUP_SHEET_MAX_HEIGHT_FRACTION
import app.lekto.ui.LocalAnnouncer
import app.lekto.ui.LocalSheetDismiss
import app.lekto.ui.LookupCloseButton
import app.lekto.ui.LookupHeader
import app.lekto.ui.Sheet
import app.lekto.ui.SheetDivider
import app.lekto.ui.TextAction

/** The test tag on the phrase sheet itself, so a layout test can read how much of the screen it takes. */
internal const val PHRASE_PANEL_TAG: String = "phrase-lookup-panel"

/** The test tag on the phrase sheet's close action. */
internal const val PHRASE_CLOSE_TAG: String = "phrase-lookup-close"

/** The test tag on the translation shortcut, so a UI test can click exactly it. */
internal const val TRANSLATION_SHORTCUT_TAG: String = "lookup-translation-shortcut"

/** The test tag on the streamed translation (or its inline failure), so a test can watch it. */
internal const val TRANSLATION_RESULT_TAG: String = "lookup-translation-result"

/** The test tag on the no-engine prompt's link to settings. */
internal const val TRANSLATION_SETTINGS_TAG: String = "lookup-translation-settings"

/** The test tag on the engine's name, so a test can read which engine answered. */
internal const val TRANSLATION_ENGINE_TAG: String = "lookup-translation-engine"

/** The test tag on the answer's label, which says whether a sentence or a phrase was translated. */
internal const val TRANSLATION_ANSWER_LABEL_TAG: String = "lookup-translation-answer-label"

/** The test tag on the control that stops an in-flight translation. */
internal const val TRANSLATION_CANCEL_TAG: String = "lookup-translation-cancel"

/** The test tag on the fallback that answers with the configured provider instead. */
internal const val TRANSLATION_PROVIDER_TAG: String = "lookup-translation-provider"

/** The test tag on the action that replaces a damaged model. */
internal const val TRANSLATION_DOWNLOAD_TAG: String = "lookup-translation-download"

/** The test tag on the action that asks the engine for the same phrase again. */
internal const val TRANSLATION_RETRY_TAG: String = "lookup-translation-retry"

/**
 * The phrase panel's actions (issues #87, #371, #372): [onOpenShortcut] hands the
 * service's prefilled page to the platform browser, [onDismiss] closes the panel,
 * [onCancel] stops a translation in flight, [onUseProvider] answers with the
 * configured **LLM provider** when the **Offline translator** cannot,
 * [onDownloadModel] replaces a damaged model, and [onRetry] asks the engine for
 * the same phrase again.
 */
data class PhraseLookupActions(
    val onOpenShortcut: (TranslationShortcut) -> Unit,
    val onDismiss: () -> Unit,
    val onCancel: () -> Unit = {},
    val onUseProvider: () -> Unit = {},
    val onDownloadModel: () -> Unit = {},
    val onRetry: () -> Unit = {},
)

/**
 * The lookup panel in **phrase mode** (issues #87, #89, #211, #371): it opens on
 * the phrase the reader selected, streams a translation from the engine the
 * reader chose — the **Offline translator** or the connected **LLM provider** —
 * and always offers the zero-configuration **Translation shortcut**.
 *
 * It is the word panel's sibling on the same sheet shell (docs/design.md §7.3):
 * the phrase in the serif with the close icon, then the answer in the body size,
 * labelled for what it is — `The sentence, translated` when the offline engine
 * answers, `The phrase, translated` when a provider does. The panel names the
 * engine by name only, never "on this device" and never what is sent (§3, Copy).
 * The sheet is capped at [app.lekto.ui.LOOKUP_SHEET_MAX_HEIGHT_FRACTION] of the
 * screen and its body scrolls, so a long phrase or a long translation never
 * pushes the shortcut past the edge. A failure is an inline sentence that names
 * the engine and offers its own next step — install, download again, retry, or
 * the configured provider — so reading is never interrupted (ADR-0022, #372).
 */
@Suppress("LongParameterList") // The panel's inputs are independent; a bundle would only hide them.
@Composable
fun PhraseLookupPanel(
    phrase: String,
    shortcut: TranslationShortcut?,
    actions: PhraseLookupActions,
    translation: PhraseTranslationUiState = PhraseTranslationUiState(),
    onOpenSettings: () -> Unit = {},
    modifier: Modifier = Modifier,
    inColumn: Boolean = false,
    open: Boolean = true,
    origin: FocusRequester? = null,
    onClosed: () -> Unit = {},
) {
    // The completed answer speaks through the app's one live region, once, when it
    // lands — never per token and never as a second region inside the panel.
    val announcer = LocalAnnouncer.current
    val texts = LocalAppTexts.current
    LaunchedEffect(translation.engine, translation.state) {
        val done = translation.state as? PhraseTranslationState.Done ?: return@LaunchedEffect
        announcer?.announce(answerText(done.text, translation.engine, texts))
    }
    Sheet(
        open = open,
        onDismiss = actions.onDismiss,
        modifier = modifier,
        sheetModifier = Modifier.testTag(PHRASE_PANEL_TAG),
        inColumn = inColumn,
        maxHeightFraction = LOOKUP_SHEET_MAX_HEIGHT_FRACTION,
        origin = origin,
        onClosed = onClosed,
    ) {
        val dismiss = LocalSheetDismiss.current
        // The phrase and the answer share one scroll and sit under the sheet's
        // cap; the shortcut stays pinned below it, so the one answer that needs
        // nothing configured is always reachable.
        Column(
            Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState()),
        ) {
            PhraseHeader(phrase, dismiss)
            SheetDivider()
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = LektoSpacing.InsidePanel, vertical = LektoSpacing.BetweenRows),
                verticalArrangement = Arrangement.spacedBy(LektoSpacing.BetweenRelatedLines),
            ) {
                TranslationSection(translation, actions, onOpenSettings)
            }
        }
        ShortcutSection(shortcut, actions)
    }
}

/**
 * The phrase in the serif with the close as an icon (docs/design.md §3, §7.3):
 * the same header grammar as the word panel, so the two sheets cannot drift
 * apart. A long phrase wraps instead of clipping.
 */
@Composable
private fun PhraseHeader(phrase: String, onDismiss: () -> Unit) {
    val texts = LocalAppTexts.current
    LookupHeader {
        Text(
            text = texts.message(AppMessage.of(TextKey.QUOTED_PHRASE, phrase)),
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.weight(1f).padding(bottom = LektoSpacing.BetweenRelatedLines),
        )
        LookupCloseButton(onDismiss = onDismiss, tag = PHRASE_CLOSE_TAG)
    }
}

/** The panel's one answer branch: the engine's name, its answer, or its next step. */
@Composable
private fun TranslationSection(
    translation: PhraseTranslationUiState,
    actions: PhraseLookupActions,
    onOpenSettings: () -> Unit,
) {
    when (val state = translation.state) {
        PhraseTranslationState.NoEngine -> Prompt(translation, actions, onOpenSettings, message = null)

        PhraseTranslationState.NoModel -> Prompt(
            translation,
            actions,
            onOpenSettings,
            message = TextKey.OFFLINE_NOT_INSTALLED,
        )

        PhraseTranslationState.BelowMemoryFloor -> Prompt(
            translation,
            actions,
            onOpenSettings,
            message = TextKey.OFFLINE_BELOW_FLOOR,
        )

        PhraseTranslationState.Loading -> {
            EngineLine(translation)
            TranslationResult(LocalAppTexts.current[TextKey.LOADING_MODEL])
            CancelAction(actions.onCancel)
        }

        is PhraseTranslationState.Streaming -> {
            EngineLine(translation)
            AnswerLabel(translation.engine)
            StreamingResult(state.text)
            CancelAction(actions.onCancel)
        }

        is PhraseTranslationState.Done -> {
            EngineLine(translation)
            AnswerLabel(translation.engine)
            DoneResult(state.text, translation.engine)
        }

        else -> RestingSection(state, translation, actions)
    }
}

/** Every state that rests without an answer: stopped, a failed model, a sentence from the engine. */
@Composable
private fun RestingSection(
    state: PhraseTranslationState,
    translation: PhraseTranslationUiState,
    actions: PhraseLookupActions,
) {
    when (state) {
        PhraseTranslationState.Stopped -> {
            EngineLine(translation)
            TranslationResult(LocalAppTexts.current[TextKey.TRANSLATION_STOPPED])
        }

        PhraseTranslationState.Corrupt -> OfflineFailurePrompt(
            translation = translation,
            actions = actions,
            message = TextKey.OFFLINE_MODEL_DAMAGED,
            nextStep = { NextStepAction(TRANSLATION_DOWNLOAD_TAG, TextKey.DOWNLOAD_AGAIN, actions.onDownloadModel) },
        )

        PhraseTranslationState.LoadFailed -> OfflineFailurePrompt(
            translation = translation,
            actions = actions,
            message = TextKey.OFFLINE_LOAD_FAILED,
            nextStep = { NextStepAction(TRANSLATION_RETRY_TAG, TextKey.TRY_AGAIN, actions.onRetry) },
        )

        PhraseTranslationState.OutOfMemory -> OfflineFailurePrompt(
            translation = translation,
            actions = actions,
            message = TextKey.OFFLINE_OUT_OF_MEMORY,
            nextStep = { NextStepAction(TRANSLATION_RETRY_TAG, TextKey.TRY_AGAIN, actions.onRetry) },
        )

        PhraseTranslationState.Redownloading -> {
            EngineLine(translation)
            TranslationResult(LocalAppTexts.current[TextKey.OFFLINE_MODEL_DOWNLOADING])
        }

        is PhraseTranslationState.Failed -> {
            EngineLine(translation)
            TranslationResult(LocalAppTexts.current.message(state.message), error = true)
        }

        else -> Unit
    }
}

/** The engine that answered, named by name only (docs/design.md §3, §7.3). */
@Composable
private fun EngineLine(translation: PhraseTranslationUiState) {
    val engine = translation.engine ?: return
    val texts = LocalAppTexts.current
    val name = when (engine) {
        TranslationEngine.OFFLINE -> texts[TextKey.OFFLINE_TRANSLATOR]
        TranslationEngine.PROVIDER -> translation.providerName ?: texts[TextKey.YOUR_PROVIDER]
    }
    Text(
        name,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.testTag(TRANSLATION_ENGINE_TAG),
    )
}

/** The answer is a sentence in the offline case and a phrase in the provider case. */
@Composable
private fun AnswerLabel(engine: TranslationEngine?) {
    val key = when (engine) {
        TranslationEngine.OFFLINE -> TextKey.THE_SENTENCE_TRANSLATED
        TranslationEngine.PROVIDER -> TextKey.THE_PHRASE_TRANSLATED
        null -> return
    }
    Text(
        LocalAppTexts.current[key],
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.testTag(TRANSLATION_ANSWER_LABEL_TAG),
    )
}

/**
 * The non-blocking prompt shown when an engine cannot answer (issue #89, #371):
 * [message] states the offline case, a link to settings, the provider when one
 * is configured, and the pinned shortcut. With no message, neither engine is
 * wired at all.
 */
@Composable
private fun Prompt(
    translation: PhraseTranslationUiState,
    actions: PhraseLookupActions,
    onOpenSettings: () -> Unit,
    message: TextKey?,
) {
    if (message == null) {
        Text(
            LocalAppTexts.current[TextKey.NO_ENGINE_PROMPT],
            style = MaterialTheme.typography.bodyLarge,
        )
    } else {
        EngineLine(translation)
        TranslationResult(LocalAppTexts.current[message])
    }
    // A quiet link to where the engine choice and the model live.
    TextAction(
        onClick = onOpenSettings,
        modifier = Modifier.testTag(TRANSLATION_SETTINGS_TAG),
    ) {
        Text(LocalAppTexts.current[TextKey.SECTION_TRANSLATION])
    }
    ProviderAction(translation, actions)
}

/**
 * The offline engine failed with a reason of its own (issue #372): the sentence
 * says what happened, [nextStep] is the action that changes it, and the
 * configured provider is offered only when one exists, with the shortcut still
 * pinned below.
 */
@Composable
private fun OfflineFailurePrompt(
    translation: PhraseTranslationUiState,
    actions: PhraseLookupActions,
    message: TextKey,
    nextStep: @Composable () -> Unit,
) {
    EngineLine(translation)
    TranslationResult(LocalAppTexts.current[message], error = true)
    nextStep()
    ProviderAction(translation, actions)
}

/** The one quiet action a failure offers: replace a damaged model, or try the phrase again. */
@Composable
private fun NextStepAction(tag: String, label: TextKey, onClick: () -> Unit) {
    TextAction(
        onClick = onClick,
        modifier = Modifier.testTag(tag),
    ) {
        Text(LocalAppTexts.current[label])
    }
}

/** The answer the configured provider can give instead, or nothing when none is configured. */
@Composable
private fun ProviderAction(translation: PhraseTranslationUiState, actions: PhraseLookupActions) {
    if (translation.providerName == null) return
    TextAction(
        onClick = actions.onUseProvider,
        modifier = Modifier.testTag(TRANSLATION_PROVIDER_TAG),
    ) {
        Text(LocalAppTexts.current[TextKey.USE_PROVIDER])
    }
}

/** The in-progress translation, hidden from a screen reader until it is complete. */
@Composable
private fun StreamingResult(text: String) {
    if (text.isEmpty()) {
        Text(LocalAppTexts.current[TextKey.TRANSLATING], style = MaterialTheme.typography.bodyLarge)
    } else {
        // The answer changes on every token; a screen reader must not read it
        // piecemeal. The panel announces the full answer once it lands.
        Text(
            text,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.testTag(TRANSLATION_RESULT_TAG).clearAndSetSemantics { },
        )
    }
}

/** The finished translation, or the honest line a blank answer leaves. */
@Composable
private fun DoneResult(text: String, engine: TranslationEngine?) {
    TranslationResult(answerText(text, engine, LocalAppTexts.current))
}

/** The words the completed answer shows and the one live region speaks. */
private fun answerText(text: String, engine: TranslationEngine?, texts: AppTexts): String {
    if (text.isNotBlank()) return text
    val key = when (engine) {
        TranslationEngine.OFFLINE -> TextKey.OFFLINE_RETURNED_NO_TRANSLATION
        TranslationEngine.PROVIDER, null -> TextKey.PROVIDER_RETURNED_NO_TRANSLATION
    }
    return texts[key]
}

/** Stops the stream while the engine is still producing an answer. */
@Composable
private fun CancelAction(onCancel: () -> Unit) {
    TextAction(
        onClick = onCancel,
        modifier = Modifier.testTag(TRANSLATION_CANCEL_TAG),
    ) {
        Text(LocalAppTexts.current[TextKey.CANCEL])
    }
}

/** The translation text, tagged so a test can read it apart from the phrase title. */
@Composable
private fun TranslationResult(text: String, error: Boolean = false) {
    Text(
        text,
        color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
        style = MaterialTheme.typography.bodyLarge,
        modifier = Modifier.testTag(TRANSLATION_RESULT_TAG),
    )
}

/**
 * The pinned footer: the zero-configuration Translation shortcut, or an honest
 * message when the phrase cannot be addressed. It sits outside the body's scroll,
 * so a long translation never hides the answer that needs nothing configured.
 */
@Composable
private fun ShortcutSection(shortcut: TranslationShortcut?, actions: PhraseLookupActions) {
    val texts = LocalAppTexts.current
    SheetDivider()
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = LektoSpacing.InsidePanel, vertical = LektoSpacing.BetweenRows),
        verticalArrangement = Arrangement.spacedBy(LektoSpacing.InsideLabelPair),
    ) {
        if (shortcut == null) {
            Text(
                texts[TextKey.NO_TRANSLATION_SERVICE],
                style = MaterialTheme.typography.bodyLarge,
            )
        } else {
            Text(
                texts[TextKey.TRANSLATE_ONLINE],
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextAction(
                onClick = { actions.onOpenShortcut(shortcut) },
                modifier = Modifier.testTag(TRANSLATION_SHORTCUT_TAG),
            ) {
                Text(shortcut.source.label)
            }
        }
    }
}
