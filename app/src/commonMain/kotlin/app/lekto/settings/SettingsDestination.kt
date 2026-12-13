package app.lekto.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import app.lekto.anki.AnkiController
import app.lekto.artifact.ArtifactUiState
import app.lekto.core.artifact.ArtifactMetadata
import app.lekto.core.artifact.ArtifactState
import app.lekto.core.catalogue.CatalogueEntry
import app.lekto.core.language.OfferedLanguage
import app.lekto.core.theme.AppTheme
import app.lekto.core.theme.MasteryPaletteChoices
import app.lekto.language.LanguageSettingsController
import app.lekto.offline.OfflineTranslationController
import app.lekto.reader.MasteryPaletteController
import app.lekto.reader.ReadingPreferencesController
import app.lekto.text.AppMessage
import app.lekto.text.AppTexts
import app.lekto.text.LocalAppTexts
import app.lekto.text.TextKey
import app.lekto.theme.AppThemeController
import app.lekto.translation.RefreshTranslationOnOpen
import app.lekto.ui.Announcer
import app.lekto.ui.LocalAnnouncer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.time.Clock

/**
 * The Settings package's session (issue #392): the ten settings destinations share
 * one bundle, because they already share one [SettingsUiState] and the controllers
 * that write it. Splitting it into ten sessions would be ceremony over one state.
 *
 * A session holds the live dependencies and the values the root already read; it
 * writes nothing of its own. [offered] and [artifactStates] are what
 * the **Attribution** screen reads — the manifest's languages and the one
 * installation map (ADR-0060) — and [refreshLibrary] is the shelf's re-read after
 * an **Import**, an effect of the vault rather than a move.
 *
 * It does not carry the dictionary services: the reader used to borrow the
 * private bundle in `App.kt` for them, and now takes its own (issue #392).
 */
@Suppress("LongParameterList") // The ten settings screens' controllers and the state they share.
internal class SettingsSession(
    val vaultTransfer: VaultTransferController?,
    val provider: ProviderController?,
    val translation: OfflineTranslationController?,
    val sync: SyncController?,
    val languageSettings: LanguageSettingsController?,
    val appTheme: AppThemeController?,
    val masteryPalette: MasteryPaletteController?,
    val readingPreferences: ReadingPreferencesController?,
    val anki: AnkiController?,
    val state: SettingsUiState,
    val catalogue: List<CatalogueEntry>,
    val offered: List<OfferedLanguage>,
    val artifactStates: Map<String, ArtifactUiState>,
    val openUrl: (String) -> Unit,
    val refreshLibrary: () -> Unit,
    val scope: CoroutineScope,
)

/**
 * Where the settings screens lead. One bag for the package: the index pushes its
 * sections, and every section comes back the same way.
 */
@Suppress("LongParameterList") // Every push a settings screen raises, in one bag.
internal class SettingsNavigation(
    val onOpenAppearance: () -> Unit,
    val onOpenMasteryColours: () -> Unit,
    val onOpenAppLanguage: () -> Unit,
    val onOpenLanguages: () -> Unit,
    val onOpenGuide: () -> Unit,
    val onOpenTranslation: () -> Unit,
    val onOpenVault: () -> Unit,
    val onOpenAttribution: () -> Unit,
    val onOpenAbout: () -> Unit,
    val onOpenAnki: () -> Unit,
    val onOpenProvider: () -> Unit,
    val onOpenTranslationModel: () -> Unit,
    val onBack: () -> Unit,
)

/** Builds the Settings session once, above the router, over the controllers the root owns. */
@Suppress("LongParameterList") // The session's own inputs, each one a settings screen names.
@Composable
internal fun rememberSettingsSession(
    vaultTransfer: VaultTransferController?,
    provider: ProviderController?,
    translation: OfflineTranslationController?,
    sync: SyncController?,
    languageSettings: LanguageSettingsController?,
    appTheme: AppThemeController?,
    masteryPalette: MasteryPaletteController?,
    readingPreferences: ReadingPreferencesController?,
    anki: AnkiController?,
    state: SettingsUiState,
    catalogue: List<CatalogueEntry>,
    offered: List<OfferedLanguage>,
    artifactStates: Map<String, ArtifactUiState>,
    openUrl: (String) -> Unit,
    refreshLibrary: () -> Unit,
    scope: CoroutineScope,
): SettingsSession = remember(
    vaultTransfer,
    provider,
    translation,
    sync,
    languageSettings,
    appTheme,
    masteryPalette,
    readingPreferences,
    anki,
    state,
    catalogue,
    offered,
    artifactStates,
    openUrl,
    refreshLibrary,
    scope,
) {
    SettingsSession(
        vaultTransfer = vaultTransfer,
        provider = provider,
        translation = translation,
        sync = sync,
        languageSettings = languageSettings,
        appTheme = appTheme,
        masteryPalette = masteryPalette,
        readingPreferences = readingPreferences,
        anki = anki,
        state = state,
        catalogue = catalogue,
        offered = offered,
        artifactStates = artifactStates,
        openUrl = openUrl,
        refreshLibrary = refreshLibrary,
        scope = scope,
    )
}

/** The settings index: everything else, one row away. */
@Composable
internal fun SettingsDestination(session: SettingsSession, navigation: SettingsNavigation) {
    SettingsScreen(
        state = session.state,
        actions = SettingsActions(
            onOpenAppearance = navigation.onOpenAppearance,
            onOpenAppLanguage = navigation.onOpenAppLanguage,
            onOpenLanguages = navigation.onOpenLanguages,
            onOpenGuide = navigation.onOpenGuide,
            onOpenTranslation = navigation.onOpenTranslation,
            onOpenVault = navigation.onOpenVault,
            onOpenAttribution = navigation.onOpenAttribution,
            onOpenAbout = navigation.onOpenAbout,
            onOpenAnki = navigation.onOpenAnki,
        ),
        now = session.sync?.now ?: Clock.System.now(),
    )
}

/** The **App language** screen (ADR-0034): the languages the app ships, one of them chosen. */
@Composable
internal fun AppLanguageDestination(session: SettingsSession, navigation: SettingsNavigation) {
    AppLanguageScreen(
        current = session.state.appLanguage,
        actions = AppLanguageActions(
            onSelect = { code -> session.languageSettings?.chooseAppLanguage(code) },
            onBack = navigation.onBack,
        ),
    )
}

/** **About**: the source, the version and the licences. */
@Composable
internal fun AboutDestination(session: SettingsSession, navigation: SettingsNavigation) {
    AboutScreen(
        actions = AboutActions(
            onOpenSource = { session.openUrl(LEKTO_SOURCE_URL) },
            onBack = navigation.onBack,
        ),
    )
}

/** The **LLM provider** screen (issue #213): the endpoint, the model and the stored key. */
@Composable
internal fun ProviderSettingsDestination(session: SettingsSession, navigation: SettingsNavigation) {
    ProviderSettingsScreen(
        state = session.state.provider,
        actions = ProviderSettingsActions(
            onSelectProvider = { chosen -> session.provider?.selectProvider(chosen) },
            onModelChange = { model -> session.provider?.setModel(model) },
            onBaseUrlChange = { baseUrl -> session.provider?.setBaseUrl(baseUrl) },
            onLoadModels = { apiKey -> session.provider?.loadModels(apiKey) },
            onConnectProvider = { apiKey -> session.provider?.connect(apiKey) },
            onRemoveProviderKey = { session.provider?.removeKey() },
            onBack = navigation.onBack,
        ),
    )
}

/**
 * The **Translation** screen (issue #370; spec #367): opening it re-reads the
 * engine choice and the installed file, and fetches the published catalogue, so
 * the row's status is current even after a download in the reader's panel.
 */
@Composable
internal fun TranslationSettingsDestination(session: SettingsSession, navigation: SettingsNavigation) {
    RefreshTranslationOnOpen(session.translation)
    TranslationSettingsScreen(
        state = session.state.translation,
        actions = TranslationSettingsActions(
            onSelectTranslationEngine = { engine -> session.translation?.choose(engine) },
            onOpenProvider = navigation.onOpenProvider,
            onOpenTranslationModel = navigation.onOpenTranslationModel,
            onBack = navigation.onBack,
        ),
    )
}

/** The **Offline model** screen: the model's card, its install and its removal. */
@Composable
internal fun TranslationModelDestination(session: SettingsSession, navigation: SettingsNavigation) {
    RefreshTranslationOnOpen(session.translation)
    TranslationModelScreen(
        state = session.state.translation,
        actions = TranslationModelActions(
            onInstall = { session.translation?.install() },
            onDelete = { session.translation?.remove() },
            onBack = navigation.onBack,
        ),
    )
}

/** The **Vault** screen (issue #20): the export, the import and the **Sync** server it talks to. */
@Composable
internal fun VaultSettingsDestination(session: SettingsSession, navigation: SettingsNavigation) {
    VaultSettingsScreen(
        vault = session.state.vault,
        sync = session.state.sync,
        actions = VaultSettingsActions(
            onExportVault = { session.vaultTransfer?.export() },
            onImportVault = { session.vaultTransfer?.import(session.refreshLibrary) },
            onDismissVaultMessage = { session.vaultTransfer?.dismiss() },
            onSyncHostChange = { host -> session.sync?.setServerUrl(host) },
            onSyncUsernameChange = { username -> session.sync?.setUsername(username) },
            onConnectSync = { password -> session.sync?.connect(password) },
            onSyncNow = { session.sync?.syncNow() },
            onDisconnectSync = { session.sync?.disconnect() },
            onBack = navigation.onBack,
        ),
        now = session.sync?.now ?: Clock.System.now(),
    )
}

/** The **Anki** screen (ticket #352): which cards a send creates, and the deck each language targets. */
@Composable
internal fun AnkiSettingsDestination(session: SettingsSession, navigation: SettingsNavigation) {
    AnkiSettingsScreen(
        state = session.state.anki,
        actions = AnkiSettingsActions(
            onSelectCards = { cards -> session.scope.launch { session.anki?.chooseCards(cards) } },
            onOpenUrl = session.openUrl,
            onBack = navigation.onBack,
        ),
    )
}

/** The **Appearance** screen (ADR-0036): the four papers, each shown on itself, and the palette editor below. */
@Composable
internal fun AppearanceDestination(session: SettingsSession, navigation: SettingsNavigation) {
    val announce = LocalAnnouncer.current
    val texts = LocalAppTexts.current
    AppearanceScreen(
        current = session.appTheme?.theme ?: AppTheme.DEFAULT,
        hasMasteryColours = (session.masteryPalette?.choices ?: MasteryPaletteChoices.None)
            .hasChoices(activePaper()),
        actions = AppearanceActions(
            onSelect = { chosen -> chooseTheme(session.appTheme, chosen, announce, texts) },
            onOpenMasteryColours = navigation.onOpenMasteryColours,
            onBack = navigation.onBack,
        ),
    )
}

/**
 * The **Attribution** screen: the installed **Dictionary pack** and **Difficulty
 * table**, the **Catalogue**'s sources and the **Offline translator**'s model —
 * everything Lekto shows under a licence. It reads one installation map (ADR-0060)
 * and the manifest's offered languages, so a pack and a table are told apart by
 * what they are, not by which screen downloaded them.
 */
@Composable
internal fun AttributionDestination(session: SettingsSession, navigation: SettingsNavigation) {
    AttributionScreen(
        metadata = dictionaryAttribution(session.offered, session.artifactStates),
        difficulty = difficultyAttribution(session.offered, session.artifactStates),
        catalogue = session.catalogue,
        model = session.state.translation.model,
        onBack = navigation.onBack,
    )
}

/**
 * Chooses [theme] and speaks the change through the app's one live region (issue
 * #339): a reader who cannot see the paper change hears which one it became. An
 * unwired store stays silent, because nothing changed.
 */
private fun chooseTheme(controller: AppThemeController?, theme: AppTheme, announce: Announcer?, texts: AppTexts) {
    controller ?: return
    controller.choose(theme)
    announce?.announce(texts.message(AppMessage.of(TextKey.ANNOUNCE_THEME, texts.themeName(theme))))
}

/** The first installed **Dictionary pack**'s metadata, found through the offered pairs. */
private fun dictionaryAttribution(
    languages: List<OfferedLanguage>,
    states: Map<String, ArtifactUiState>,
): ArtifactMetadata? = languages.asSequence()
    .flatMap { offered -> offered.dictionaries.asSequence() }
    .mapNotNull { dictionary -> (states[dictionary.artifact.name]?.status as? ArtifactState.Ready)?.metadata }
    .firstOrNull()

/** The first installed **Difficulty table**'s metadata, found through the offered languages. */
private fun difficultyAttribution(
    languages: List<OfferedLanguage>,
    states: Map<String, ArtifactUiState>,
): ArtifactMetadata? = languages.asSequence()
    .mapNotNull(OfferedLanguage::difficulty)
    .mapNotNull { artifact -> (states[artifact.name]?.status as? ArtifactState.Ready)?.metadata }
    .firstOrNull()

/** Whether the reader has a usable provider: a stored key, or a complete keyless one such as Ollama. */
internal fun isProviderConfigured(state: ProviderUiState): Boolean =
    state.hasStoredKey || (state.selectedProvider?.requiresKey == false && state.config.isComplete)
