package app.lekto.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.lekto.core.offline.OfflineModelState
import app.lekto.core.offline.TranslationEngine
import app.lekto.offline.TranslationUiState
import app.lekto.text.LocalAppTexts
import app.lekto.text.TextKey
import app.lekto.theme.LektoRadii
import app.lekto.theme.LektoSpacing
import app.lekto.ui.ScreenHeader
import app.lekto.ui.SelectablePressable

/** The test tag on the way back to Settings, so a UI test can click exactly it. */
internal const val TRANSLATION_BACK_TAG: String = "translation-back"

/** The test tag on the screen's title, so a test can tell the screen from the shell's bar. */
internal const val TRANSLATION_SETTINGS_TITLE_TAG: String = "translation-settings-title"

/** The test tags on the two engine segments. */
internal const val TRANSLATION_OFFLINE_TAG: String = "translation-offline"
internal const val TRANSLATION_PROVIDER_TAG: String = "translation-provider"

/** The test tag on the hairline that parts the two segments, so a test can see it is drawn. */
internal const val TRANSLATION_SEGMENT_DIVIDER_TAG: String = "translation-segment-divider"

/** The test tags on the two configuration rows, so a test can open each screen. */
internal const val TRANSLATION_OFFLINE_ROW_TAG: String = "translation-offline-row"
internal const val TRANSLATION_PROVIDER_ROW_TAG: String = "translation-provider-row"

/**
 * The actions the **Translation** screen raises (issues #370, #377, #391): pick
 * the answering engine, open the offline model's screen, open the provider's
 * screen, then the way back. The rows configure an engine; they never select one.
 */
data class TranslationSettingsActions(
    val onSelectTranslationEngine: (TranslationEngine) -> Unit = {},
    val onOpenProvider: () -> Unit = {},
    val onOpenTranslationModel: () -> Unit = {},
    val onBack: () -> Unit = {},
)

/**
 * The **Translation** screen (issues #370, #377; spec #367; docs/design.md §7.5,
 * §7.6): the segmented engine choice, then two index rows that configure each
 * engine — `Offline translator` and `Your provider`. The rows are always visible,
 * so an engine that cannot answer yet can still be set up; only a platform with
 * no offline services makes the first row inert.
 *
 * The segment selects the answering engine. The rows never select one: they open
 * the model sub-screen or the provider screen, where the configuration lives.
 * The model card and the provider form left this screen in issue #377's review;
 * the index is the map, and the screen one tap away is the form.
 */
@Composable
fun TranslationSettingsScreen(
    state: TranslationUiState,
    actions: TranslationSettingsActions,
    modifier: Modifier = Modifier,
) {
    val texts = LocalAppTexts.current
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(vertical = LektoSpacing.InsidePanel),
        verticalArrangement = Arrangement.spacedBy(LektoSpacing.ScreenEdge),
    ) {
        ScreenHeader(
            title = texts[TextKey.SECTION_TRANSLATION],
            backTag = TRANSLATION_BACK_TAG,
            titleTag = TRANSLATION_SETTINGS_TITLE_TAG,
            onBack = actions.onBack,
        )
        Column(
            Modifier.fillMaxWidth().padding(horizontal = LektoSpacing.ScreenEdge),
            verticalArrangement = Arrangement.spacedBy(LektoSpacing.ScreenEdge),
        ) {
            EngineSegments(state, actions)
            ConfigurationRows(state, actions)
        }
    }
}

/**
 * The two engines as one segmented choice under a small **Engine** label: the
 * **Offline translator** left, the reader's provider right. Each is inert until
 * its engine is usable, the chosen one is filled with ink, an available but
 * unchosen one is bare paper, and a disabled one fades to the muted ink over a
 * muted surface. A hairline parts the two so the control reads as two values.
 */
@Composable
private fun EngineSegments(state: TranslationUiState, actions: TranslationSettingsActions) {
    val texts = LocalAppTexts.current
    val offlineUsable = state.available && state.modelState == OfflineModelState.Installed
    Column(verticalArrangement = Arrangement.spacedBy(LektoSpacing.BetweenRelatedLines)) {
        FormGroupLabel(texts[TextKey.TRANSLATION_ENGINE_GROUP])
        Row(
            Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .clip(LektoRadii.Control)
                .border(1.dp, MaterialTheme.colorScheme.outline, LektoRadii.Control)
                .selectableGroup(),
        ) {
            EngineSegment(
                tag = TRANSLATION_OFFLINE_TAG,
                title = texts[TextKey.OFFLINE_TRANSLATOR],
                selected = offlineUsable && state.engine == TranslationEngine.OFFLINE,
                enabled = offlineUsable,
                onClick = { actions.onSelectTranslationEngine(TranslationEngine.OFFLINE) },
            )
            Box(
                Modifier
                    .width(SEGMENT_DIVIDER_WIDTH)
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.outline)
                    .testTag(TRANSLATION_SEGMENT_DIVIDER_TAG),
            )
            EngineSegment(
                tag = TRANSLATION_PROVIDER_TAG,
                title = texts[TextKey.YOUR_PROVIDER],
                selected = state.providerConfigured && state.engine == TranslationEngine.PROVIDER,
                enabled = state.providerConfigured,
                onClick = { actions.onSelectTranslationEngine(TranslationEngine.PROVIDER) },
            )
        }
    }
}

/**
 * One segment: filled ink with paper text when chosen, bare paper with ink text
 * when available, and a muted surface with faded ink when its engine cannot
 * answer. The disabled surface answers no press at all (the pressable and the
 * platform's semantics both refuse it), and its content is drawn at
 * [DISABLED_SEGMENT_ALPHA] so "not now" never reads as "available".
 */
@Composable
@Suppress("LongParameterList") // The segment's independent facts and its two paints.
private fun RowScope.EngineSegment(
    tag: String,
    title: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val background = when {
        selected -> MaterialTheme.colorScheme.onBackground
        !enabled -> MaterialTheme.colorScheme.surfaceVariant
        else -> Color.Transparent
    }
    val ink = when {
        selected -> MaterialTheme.colorScheme.background
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> MaterialTheme.colorScheme.onBackground
    }
    SelectablePressable(
        selected = selected,
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.weight(1f).heightIn(min = LektoSpacing.TouchTarget).testTag(tag),
        role = Role.RadioButton,
        shape = RectangleShape,
        onInk = selected,
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = LektoSpacing.TouchTarget)
                .background(background)
                .padding(horizontal = LektoSpacing.BetweenRelatedLines, vertical = LektoSpacing.BetweenRows),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                color = ink,
                modifier = if (enabled) Modifier else Modifier.alpha(DISABLED_SEGMENT_ALPHA),
            )
        }
    }
}

/**
 * The two configuration rows (docs/design.md §7.5, §7.6): the offline model's
 * current state and the configured provider's name and model, both in the main
 * index's own row style. Either row opens its configuration even when the engine
 * cannot answer, so the reader can make it usable from here; the offline row is
 * the only one the platform can take away, and only a build with no offline
 * services makes it inert.
 */
@Composable
private fun ConfigurationRows(state: TranslationUiState, actions: TranslationSettingsActions) {
    val texts = LocalAppTexts.current
    SettingsGroup(
        label = texts[TextKey.TRANSLATION_CONFIGURATION_GROUP],
        rows = listOf(
            IndexEntry(
                tag = TRANSLATION_OFFLINE_ROW_TAG,
                title = texts[TextKey.TRANSLATION_INDEX_OFFLINE],
                value = offlineStatus(state),
                onClick = actions.onOpenTranslationModel,
                enabled = state.available,
            ),
            IndexEntry(
                tag = TRANSLATION_PROVIDER_ROW_TAG,
                title = texts[TextKey.YOUR_PROVIDER],
                value = providerSummary(state),
                onClick = actions.onOpenProvider,
            ),
        ),
    )
}

/**
 * The offline row's value: the model's live status, short enough for a row. The
 * seven card states collapse to the few facts a reader chooses from — not
 * downloaded, arriving, being checked, installed, failed, out of room, or this
 * device cannot run it — and an installed older version reads `Update available`.
 */
@Composable
private fun offlineStatus(state: TranslationUiState): String {
    val texts = LocalAppTexts.current
    return when {
        !state.available -> texts[TextKey.TRANSLATION_INDEX_UNAVAILABLE]
        state.updateAvailable -> texts[TextKey.TRANSLATION_MODEL_STATUS_UPDATE]
        state.modelState is OfflineModelState.BelowMemoryFloor -> texts[TextKey.TRANSLATION_INDEX_BELOW_FLOOR]
        state.modelState == OfflineModelState.Installed -> texts[TextKey.MODEL_INSTALLED]
        state.modelState == OfflineModelState.Downloading -> texts[TextKey.TRANSLATION_MODEL_STATUS_DOWNLOADING]
        state.modelState == OfflineModelState.Checking -> texts[TextKey.TRANSLATION_MODEL_STATUS_CHECKING]
        state.modelState == OfflineModelState.Failed -> texts[TextKey.TRANSLATION_MODEL_STATUS_FAILED]
        state.modelState is OfflineModelState.NoSpace -> texts[TextKey.TRANSLATION_MODEL_STATUS_NO_SPACE]
        else -> texts[TextKey.MODEL_NOT_DOWNLOADED]
    }
}

/** The configured provider's name and model, or the setup line when none can answer. */
@Composable
private fun providerSummary(state: TranslationUiState): String {
    val texts = LocalAppTexts.current
    if (!state.providerConfigured) return texts[TextKey.TRANSLATION_PROVIDER_NOT_CONFIGURED]
    return listOfNotNull(state.providerLabel, state.providerModel)
        .joinToString(" · ")
        .ifEmpty { texts[TextKey.YOUR_PROVIDER] }
}

/** The faintness of a segment whose engine cannot answer. */
private const val DISABLED_SEGMENT_ALPHA = 0.38f

/** The hairline between the two segments, one device pixel at the design's 1 dp. */
private val SEGMENT_DIVIDER_WIDTH = 1.dp
