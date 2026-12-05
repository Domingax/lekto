package app.lekto.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import app.lekto.core.llm.LlmProvider
import app.lekto.text.LocalAppTexts
import app.lekto.text.TextKey
import app.lekto.theme.LektoSpacing
import app.lekto.ui.FilledAction
import app.lekto.ui.MenuAction
import app.lekto.ui.ScreenHeader
import app.lekto.ui.icons.ChevronRight
import app.lekto.ui.icons.LektoIcons

/** The test tags the LLM provider screen's controls carry, so a UI test can click exactly one. */
internal const val PROVIDER_PICKER_TAG: String = "settings-provider-picker"
internal const val MODEL_FIELD_TAG: String = "settings-provider-model"
internal const val BASE_URL_FIELD_TAG: String = "settings-provider-base-url"
internal const val API_KEY_FIELD_TAG: String = "settings-provider-api-key"
internal const val PROVIDER_CONNECT_TAG: String = "settings-provider-connect"
internal const val PROVIDER_PROGRESS_TAG: String = "settings-provider-progress"

/** The test tag on the way back to Settings, so a UI test can click exactly it. */
internal const val PROVIDER_BACK_TAG: String = "provider-settings-back"

/** The test tag on the screen's title, so a test can tell the screen from the shell's bar. */
internal const val PROVIDER_SETTINGS_TITLE_TAG: String = "provider-settings-title"

/**
 * The actions the **LLM provider** screen raises (issues #88, #93, #213, #391):
 * the provider preset, the model, the custom base URL, the model list, the one
 * **Connection** action and the key removal, then the way back. The screen never
 * sees another surface's actions.
 */
data class ProviderSettingsActions(
    val onSelectProvider: (LlmProvider) -> Unit = {},
    val onModelChange: (String) -> Unit = {},
    val onBaseUrlChange: (String) -> Unit = {},
    val onLoadModels: (String) -> Unit = {},
    val onConnectProvider: (String) -> Unit = {},
    val onRemoveProviderKey: () -> Unit = {},
    val onBack: () -> Unit = {},
)

/**
 * The **LLM provider** screen (issues #88, #93, #213; ADR-0022;
 * docs/design.md §7.5, §7.6): the provider preset, the **API key**, the model and
 * the actions, on a screen of their own rather than buried in Settings.
 *
 * Choosing a provider loads that provider's model list automatically, and
 * opening the model field refreshes it with the key now typed, so there is no
 * separate action to press. The model and a custom base URL apply on change; the
 * key is written only after **Connection** answers, and that same success stores
 * it. The key is handed to the controller only to be tested or stored — it never
 * enters this screen's state. The screen says where the key lives: the device's
 * keychain, never the vault.
 */
@Composable
// The fields read top to bottom; the nested content column is the header's bleed.
@Suppress("LongMethod", "CognitiveComplexMethod")
fun ProviderSettingsScreen(
    state: ProviderUiState,
    actions: ProviderSettingsActions,
    modifier: Modifier = Modifier,
) {
    val texts = LocalAppTexts.current
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(vertical = LektoSpacing.InsidePanel),
        verticalArrangement = Arrangement.spacedBy(LektoSpacing.ScreenEdge),
    ) {
        ScreenHeader(
            title = texts[TextKey.SECTION_LLM_PROVIDER],
            backTag = PROVIDER_BACK_TAG,
            titleTag = PROVIDER_SETTINGS_TITLE_TAG,
            onBack = actions.onBack,
        )
        Column(
            Modifier.fillMaxWidth().padding(horizontal = LektoSpacing.ScreenEdge),
            verticalArrangement = Arrangement.spacedBy(LektoSpacing.ScreenEdge),
        ) {
            Text(
                texts[TextKey.PROVIDER_SECTION_DESCRIPTION],
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
            if (!state.available) {
                Text(texts[TextKey.PROVIDER_UNAVAILABLE], style = MaterialTheme.typography.bodyMedium)
                return@Column
            }

            // The fields are one block: their labels and hairlines read as a form, not
            // as six unrelated blocks (docs/design.md §7.5; issue #213).
            Column(verticalArrangement = Arrangement.spacedBy(LektoSpacing.BetweenRows)) {
                ProviderPicker(state.providers, state.selectedProvider, actions.onSelectProvider)
                val chosen = state.selectedProvider ?: return@Column

                if (chosen == LlmProvider.CUSTOM) {
                    FormField(
                        value = state.config.customBaseUrl,
                        onValueChange = actions.onBaseUrlChange,
                        label = texts[TextKey.BASE_URL],
                        modifier = Modifier.fillMaxWidth().testTag(BASE_URL_FIELD_TAG),
                    )
                }
                // A key typed for one provider must not survive a switch to another, so the
                // field resets with the provider; a keyless Ollama shows no field at all.
                var apiKey by remember(state.config.provider) { mutableStateOf("") }
                if (chosen.requiresKey) {
                    SecretField(
                        value = apiKey,
                        onValueChange = { typed -> apiKey = typed },
                        label = texts[TextKey.API_KEY],
                        modifier = Modifier.fillMaxWidth().testTag(API_KEY_FIELD_TAG),
                        hasStoredSecret = state.hasStoredKey,
                    )
                }

                ModelField(state, apiKey, actions)
                // The action, its answer and the way to undo it are one group, so the
                // result and Remove key sit right under the button (issue #213).
                Column(verticalArrangement = Arrangement.spacedBy(LektoSpacing.BetweenRelatedLines)) {
                    StoredKey(state)
                    ProviderActions(state, apiKey, actions)
                    ProviderStatus(state)
                    RemoveKey(state, actions)
                }
            }
        }
    }
}

/**
 * The model, as an editable exposed dropdown (issue #93): the provider's list
 * drops straight out of the form row, and manual typing stays for a provider that
 * does not implement `/models`. Opening it refreshes the list with the key now
 * typed, so entering a key and then picking a model needs no separate action; a
 * failure or an unsupported list is reported inline through the shared status and
 * never blocks the reader.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
@Suppress("LongMethod") // The model field, its menu, its progress and its hint are one control.
private fun ModelField(state: ProviderUiState, apiKey: String, actions: ProviderSettingsActions) {
    val texts = LocalAppTexts.current
    var expanded by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(LektoSpacing.BetweenRelatedLines)) {
        ExposedDropdownMenuBox(
            expanded = expanded,
            onExpandedChange = { open ->
                expanded = open
                if (open) actions.onLoadModels(apiKey)
            },
        ) {
            FormField(
                value = state.config.model,
                onValueChange = actions.onModelChange,
                label = texts[TextKey.MODEL],
                modifier = Modifier
                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryEditable)
                    .testTag(MODEL_FIELD_TAG),
                trailing = {
                    Icon(
                        imageVector = LektoIcons.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
            )
            ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                state.models.forEach { option ->
                    MenuAction(
                        text = option,
                        onClick = {
                            expanded = false
                            actions.onModelChange(option)
                        },
                    )
                }
            }
        }
        if (state.loadingModels) LinearProgressIndicator(Modifier.fillMaxWidth())
        state.modelsHint?.let { hint -> Text(texts.message(hint), style = MaterialTheme.typography.bodyMedium) }
    }
}

/** The active provider's preset picker: the current choice, and the presets this platform can reach. */
@Composable
private fun ProviderPicker(providers: List<LlmProvider>, provider: LlmProvider?, onSelect: (LlmProvider) -> Unit) {
    val texts = LocalAppTexts.current
    var expanded by remember { mutableStateOf(false) }
    Box {
        FormRow(
            label = texts[TextKey.PROVIDER],
            value = provider?.label ?: texts[TextKey.CHOOSE_A_PROVIDER],
            tag = PROVIDER_PICKER_TAG,
            onClick = { expanded = true },
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            providers.forEach { option ->
                MenuAction(
                    text = option.label,
                    onClick = {
                        expanded = false
                        onSelect(option)
                    },
                )
            }
        }
    }
}

/** Whether a key is already stored for the active provider. */
@Composable
private fun StoredKey(state: ProviderUiState) {
    if (!state.hasStoredKey) return
    Text(
        LocalAppTexts.current[TextKey.KEY_STORED],
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium,
    )
}

/** The way to remove the stored key, under the action it belongs to. */
@Composable
private fun RemoveKey(state: ProviderUiState, actions: ProviderSettingsActions) {
    if (!state.hasStoredKey) return
    IrreversibleAction(
        text = LocalAppTexts.current[TextKey.REMOVE_KEY],
        onClick = actions.onRemoveProviderKey,
    )
}

/**
 * The screen's one action: **Connection** tests the provider and, when it
 * answers, stores the key. It is disabled while the test is in flight.
 */
@Composable
private fun ProviderActions(state: ProviderUiState, apiKey: String, actions: ProviderSettingsActions) {
    val texts = LocalAppTexts.current
    FilledAction(
        onClick = { actions.onConnectProvider(apiKey) },
        enabled = !state.testing,
        modifier = Modifier.fillMaxWidth().testTag(PROVIDER_CONNECT_TAG),
    ) { Text(texts[TextKey.CONNECTION]) }
    if (state.testing) {
        LinearProgressIndicator(Modifier.fillMaxWidth().testTag(PROVIDER_PROGRESS_TAG))
    }
}

/** The inline result under **Connection**; the next action clears it. */
@Composable
private fun ProviderStatus(state: ProviderUiState) {
    val result = state.result ?: return
    Text(
        LocalAppTexts.current.message(result.message),
        color = when (result) {
            is ProviderResult.Success -> MaterialTheme.colorScheme.onSurfaceVariant
            is ProviderResult.Failure -> MaterialTheme.colorScheme.error
        },
        style = MaterialTheme.typography.bodyMedium,
    )
}
