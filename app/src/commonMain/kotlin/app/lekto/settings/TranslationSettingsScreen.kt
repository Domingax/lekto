package app.lekto.settings

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import app.lekto.core.offline.OfflineDownloadProgress
import app.lekto.core.offline.OfflineModel
import app.lekto.core.offline.OfflineModelState
import app.lekto.core.offline.TranslationEngine
import app.lekto.language.artifactSizeText
import app.lekto.offline.TranslationUiState
import app.lekto.text.AppMessage
import app.lekto.text.LocalAppTexts
import app.lekto.text.TextKey
import app.lekto.theme.LektoSpacing
import app.lekto.ui.ConfirmationDialog
import app.lekto.ui.ScreenHeader
import app.lekto.ui.SelectablePressable
import app.lekto.ui.TextAction
import app.lekto.ui.rowHover

/** The test tag on the way back to Settings, so a UI test can click exactly it. */
internal const val TRANSLATION_BACK_TAG: String = "translation-back"

/** The test tag on the screen's title, so a test can tell the screen from the shell's bar. */
internal const val TRANSLATION_SETTINGS_TITLE_TAG: String = "translation-settings-title"

/** The test tags on the two engine choices. */
internal const val TRANSLATION_OFFLINE_TAG: String = "translation-offline"
internal const val TRANSLATION_PROVIDER_TAG: String = "translation-provider"

/** The test tags on the model card and its actions, so a test can pin each of its seven states. */
internal const val MODEL_CARD_TAG: String = "translation-model-card"
internal const val MODEL_STATE_TAG: String = "translation-model-state"
internal const val MODEL_PROGRESS_TAG: String = "translation-model-progress"
internal const val MODEL_DOWNLOAD_TAG: String = "translation-model-download"
internal const val MODEL_RETRY_TAG: String = "translation-model-retry"
internal const val MODEL_DELETE_TAG: String = "translation-model-delete"
internal const val MODEL_UPDATE_TAG: String = "translation-model-update"

/**
 * The **Translation** screen (issue #370; spec #367; docs/design.md §7.5, §7.6):
 * the engine that answers, and the **Offline translator**'s model card. It is an
 * entry inside **Settings**, reached from the index, so the reader chooses an
 * engine where its cost and state are explained.
 *
 * The card has exactly seven states and no pause, update or lifecycle sentence.
 * Its copy states only what changes the reader's choice — the model's size,
 * languages and licence, the room a download needs, and the phone's memory
 * requirement — never how the download or the model works. A failed download is
 * "interrupted or damaged", never a fingerprint mismatch the reader cannot act
 * on; below the memory floor the card names the 6 GB phone the reader knows,
 * never a total they cannot see.
 */
@Composable
fun TranslationSettingsScreen(
    state: TranslationUiState,
    actions: SettingsActions = SettingsActions(),
    onBack: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val texts = LocalAppTexts.current
    var askingToDelete by remember { mutableStateOf(false) }
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(vertical = LektoSpacing.InsidePanel),
        verticalArrangement = Arrangement.spacedBy(LektoSpacing.ScreenEdge),
    ) {
        ScreenHeader(
            title = texts[TextKey.SECTION_TRANSLATION],
            backTag = TRANSLATION_BACK_TAG,
            titleTag = TRANSLATION_SETTINGS_TITLE_TAG,
            onBack = onBack,
        )
        TranslationBody(
            state = state,
            actions = actions,
            onDelete = { askingToDelete = true },
        )
    }
    if (askingToDelete) {
        DeleteModelDialog(
            providerConfigured = state.providerConfigured,
            onConfirm = {
                askingToDelete = false
                actions.onDeleteModel()
            },
            onDismiss = { askingToDelete = false },
        )
    }
}

/** The screen's content under its header: the engine choices and the model's card. */
@Composable
private fun TranslationBody(state: TranslationUiState, actions: SettingsActions, onDelete: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = LektoSpacing.ScreenEdge),
        verticalArrangement = Arrangement.spacedBy(LektoSpacing.ScreenEdge),
    ) {
        if (!state.available) {
            Text(
                LocalAppTexts.current[TextKey.TRANSLATION_UNAVAILABLE],
                style = MaterialTheme.typography.bodyMedium,
            )
            return@Column
        }
        EngineChoices(state, actions)
        ModelCard(
            state = state,
            onDownload = actions.onDownloadModel,
            onRetry = actions.onRetryModelDownload,
            onDelete = onDelete,
        )
    }
}

/**
 * The two engines, as one choosing group: the **Offline translator** with its
 * model and size underneath, and the reader's provider. The offline row waits for
 * an installed model — selecting an engine that cannot answer would be a promise
 * the screen cannot keep — and the provider row is inert until one is configured.
 */
@Composable
private fun EngineChoices(state: TranslationUiState, actions: SettingsActions) {
    val texts = LocalAppTexts.current
    Column(verticalArrangement = Arrangement.spacedBy(LektoSpacing.BetweenRelatedLines)) {
        FormGroupLabel(texts[TextKey.TRANSLATION_ENGINE])
        Column(Modifier.selectableGroup()) {
            EngineEntry(
                tag = TRANSLATION_OFFLINE_TAG,
                title = texts[TextKey.OFFLINE_TRANSLATOR],
                detail = offlineDetail(state),
                selected = state.engine == TranslationEngine.OFFLINE,
                enabled = state.modelState == OfflineModelState.Installed,
                onClick = { actions.onSelectTranslationEngine(TranslationEngine.OFFLINE) },
            )
            FormHairline()
            EngineEntry(
                tag = TRANSLATION_PROVIDER_TAG,
                title = texts[TextKey.YOUR_PROVIDER],
                detail = null,
                selected = state.engine == TranslationEngine.PROVIDER,
                enabled = state.providerConfigured,
                onClick = { actions.onSelectTranslationEngine(TranslationEngine.PROVIDER) },
            )
        }
    }
}

/** The offline row's line: below the floor it names the phone the feature needs, not a model it cannot run. */
@Composable
private fun offlineDetail(state: TranslationUiState): String {
    val texts = LocalAppTexts.current
    return if (state.modelState is OfflineModelState.BelowMemoryFloor) {
        texts[TextKey.MODEL_BELOW_FLOOR_DETAIL]
    } else {
        texts.message(AppMessage.of(TextKey.OFFLINE_ENGINE_DETAIL, state.model.name, state.model.sizeLabel))
    }
}

/** One engine: its name, its model or nothing underneath, and the check that marks the chosen one. */
@Composable
@Suppress("LongParameterList") // The row's independent pieces; a bundle would hide them.
private fun EngineEntry(
    tag: String,
    title: String,
    detail: String?,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    SelectablePressable(
        selected = selected,
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .fillMaxWidth()
            .rowHover(hovered && enabled)
            .testTag(tag),
        role = Role.RadioButton,
        interactionSource = interaction,
    ) {
        EngineEntryContent(title = title, detail = detail, selected = selected, enabled = enabled)
    }
}

/** The row's two lines and its check, so the pressable above stays a wrapper. */
@Composable
private fun EngineEntryContent(title: String, detail: String?, selected: Boolean, enabled: Boolean) {
    Row(
        Modifier.padding(vertical = LektoSpacing.BetweenRows),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(LektoSpacing.BetweenRelatedLines),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(LektoSpacing.InsideLabelPair)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                color = if (enabled) {
                    MaterialTheme.colorScheme.onBackground
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
            detail?.let { line ->
                Text(
                    text = line,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (selected) ChoiceCheck()
    }
}

/** The model's card: its identity and licence always, then exactly one of the seven states. */
@Composable
private fun ModelCard(state: TranslationUiState, onDownload: () -> Unit, onRetry: () -> Unit, onDelete: () -> Unit) {
    val model = state.model
    Column(
        Modifier.fillMaxWidth().testTag(MODEL_CARD_TAG),
        verticalArrangement = Arrangement.spacedBy(LektoSpacing.BetweenRelatedLines),
    ) {
        Text(model.name, style = MaterialTheme.typography.titleMedium)
        Text(
            text = model.author,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = metaLine(model),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        ModelStateBlock(state = state, onDownload = onDownload, onRetry = onRetry, onDelete = onDelete)
    }
}

/** The card's state line, its honest reason and the one action that state offers. */
@Composable
private fun ModelStateBlock(
    state: TranslationUiState,
    onDownload: () -> Unit,
    onRetry: () -> Unit,
    onDelete: () -> Unit,
) {
    val texts = LocalAppTexts.current
    Text(
        text = headline(state),
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.testTag(MODEL_STATE_TAG),
    )
    detail(state)?.let { line ->
        Text(
            text = line,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    when (state.modelState) {
        OfflineModelState.Downloading -> DownloadProgress(state.progress)

        OfflineModelState.Checking -> LinearProgressIndicator(
            Modifier.fillMaxWidth().testTag(MODEL_PROGRESS_TAG),
        )

        OfflineModelState.NotDownloaded -> DownloadAction(
            tag = MODEL_DOWNLOAD_TAG,
            onClick = onDownload,
            label = texts.message(AppMessage.of(TextKey.DOWNLOAD_SIZE, state.model.sizeLabel)),
        )

        OfflineModelState.Failed, is OfflineModelState.NoSpace -> DownloadAction(
            tag = MODEL_RETRY_TAG,
            onClick = onRetry,
            label = texts[TextKey.TRY_AGAIN],
        )

        OfflineModelState.Installed -> InstalledActions(state, onDownload, onDelete)

        // Defensive: an installed file can be refused later by a changed memory report or floor.
        is OfflineModelState.BelowMemoryFloor -> Unit
    }
}

/** The installed card's quiet update note and download, then the red delete. */
@Composable
private fun InstalledActions(state: TranslationUiState, onDownload: () -> Unit, onDelete: () -> Unit) {
    val texts = LocalAppTexts.current
    if (state.updateAvailable) {
        Text(
            text = texts[TextKey.MODEL_UPDATE_AVAILABLE],
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        DownloadAction(
            tag = MODEL_UPDATE_TAG,
            onClick = onDownload,
            label = texts[TextKey.DOWNLOAD_AGAIN],
        )
    }
    IrreversibleAction(
        text = texts[TextKey.DELETE],
        onClick = onDelete,
        modifier = Modifier.testTag(MODEL_DELETE_TAG),
    )
}

/** The state's one line, in the reader's language. */
@Composable
private fun headline(state: TranslationUiState): String {
    val texts = LocalAppTexts.current
    return when (state.modelState) {
        OfflineModelState.NotDownloaded -> texts[TextKey.MODEL_NOT_DOWNLOADED]

        OfflineModelState.Downloading ->
            texts.message(AppMessage.of(TextKey.MODEL_DOWNLOADING_PERCENT, percent(state.progress)))

        OfflineModelState.Checking -> texts[TextKey.MODEL_CHECKING]

        OfflineModelState.Installed -> texts[TextKey.MODEL_INSTALLED]

        OfflineModelState.Failed -> texts[TextKey.MODEL_DOWNLOAD_FAILED]

        is OfflineModelState.NoSpace -> texts[TextKey.MODEL_NO_SPACE]

        is OfflineModelState.BelowMemoryFloor -> texts[TextKey.MODEL_BELOW_FLOOR]
    }
}

/** The honest reason under the state, and nothing where the headline is the whole answer. */
@Composable
private fun detail(state: TranslationUiState): String? {
    val texts = LocalAppTexts.current
    return when (val modelState = state.modelState) {
        OfflineModelState.Downloading -> state.progress?.let { progress ->
            when (progress) {
                is OfflineDownloadProgress.Downloading -> texts.message(
                    AppMessage.of(
                        TextKey.MODEL_DOWNLOAD_PROGRESS_DETAIL,
                        artifactSizeText(texts, progress.downloadedBytes),
                        state.model.sizeLabel,
                    ),
                )

                OfflineDownloadProgress.Verifying -> null
            }
        }

        OfflineModelState.Failed -> texts[TextKey.MODEL_DOWNLOAD_FAILED_DETAIL]

        is OfflineModelState.NoSpace -> texts.message(
            AppMessage.of(
                TextKey.MODEL_NO_SPACE_DETAIL,
                state.model.sizeLabel,
                artifactSizeText(texts, modelState.freeBytes),
            ),
        )

        is OfflineModelState.BelowMemoryFloor -> texts[TextKey.MODEL_BELOW_FLOOR_DETAIL]

        else -> null
    }
}

/** A determinate rule while bytes arrive; the percentage is in the headline above it. */
@Composable
private fun DownloadProgress(progress: OfflineDownloadProgress?) {
    val fraction = when (progress) {
        is OfflineDownloadProgress.Downloading -> {
            if (progress.totalBytes <= 0) {
                0f
            } else {
                (progress.downloadedBytes.toFloat() / progress.totalBytes.toFloat()).coerceIn(0f, 1f)
            }
        }

        OfflineDownloadProgress.Verifying, null -> 0f
    }
    LinearProgressIndicator(
        progress = { fraction },
        modifier = Modifier.fillMaxWidth().testTag(MODEL_PROGRESS_TAG),
    )
}

/** A download or retry as a quiet text action, never a filled button (docs/design.md §7.5). */
@Composable
private fun DownloadAction(tag: String, onClick: () -> Unit, label: String) {
    TextAction(onClick = onClick, modifier = Modifier.testTag(tag)) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onBackground)
    }
}

/** The model's identity at a glance: its size, its language coverage and its licence. */
@Composable
private fun metaLine(model: OfflineModel): String {
    val texts = LocalAppTexts.current
    return listOf(
        model.sizeLabel,
        texts.message(AppMessage.of(TextKey.MODEL_LANGUAGES, model.languages)),
        model.license,
    ).joinToString(" · ")
}

/** The percentage the card shows, clamped so a resumed or overlong count cannot exceed 100. */
private fun percent(progress: OfflineDownloadProgress?): Int = when (progress) {
    is OfflineDownloadProgress.Downloading ->
        if (progress.totalBytes <= NO_BYTES) {
            NO_PROGRESS
        } else {
            (progress.downloadedBytes * WHOLE_PERCENT / progress.totalBytes).toInt().coerceIn(
                NO_PROGRESS,
                WHOLE_PERCENT,
            )
        }

    OfflineDownloadProgress.Verifying, null -> NO_PROGRESS
}

/** The scale a percentage is reported on. */
private const val WHOLE_PERCENT = 100
private const val NO_PROGRESS = 0
private const val NO_BYTES = 0L

/**
 * The delete confirmation (issue #370; docs/design.md §8): the provider answers
 * only when one is configured, and with no key the model is simply something the
 * reader can download again.
 */
@Composable
private fun DeleteModelDialog(providerConfigured: Boolean, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val texts = LocalAppTexts.current
    ConfirmationDialog(
        title = texts[TextKey.MODEL_DELETE_TITLE],
        message = if (providerConfigured) {
            texts[TextKey.MODEL_DELETE_MESSAGE_PROVIDER]
        } else {
            texts[TextKey.MODEL_DELETE_MESSAGE_NO_PROVIDER]
        },
        confirmLabel = texts[TextKey.DELETE],
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    )
}
