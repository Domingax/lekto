@file:Suppress("TooManyFunctions") // The composition root: one function per destination and per seam it wires.

package app.lekto

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import app.lekto.anki.AnkiBulkSend
import app.lekto.anki.AnkiController
import app.lekto.anki.AnkiFeedback
import app.lekto.anki.AnkiLibrary
import app.lekto.anki.AnkiPanel
import app.lekto.anki.AnkiResultSheet
import app.lekto.anki.AnkiUiState
import app.lekto.anki.AnkiWordSend
import app.lekto.anki.languageFor
import app.lekto.artifact.ArtifactInstallController
import app.lekto.artifact.ArtifactUiState
import app.lekto.catalogue.CatalogueActions
import app.lekto.catalogue.CatalogueBookActions
import app.lekto.catalogue.CatalogueBookScreen
import app.lekto.catalogue.CatalogueController
import app.lekto.catalogue.CatalogueCoverLoader
import app.lekto.catalogue.CatalogueScreen
import app.lekto.core.MasteryLevel
import app.lekto.core.MasteryLookup
import app.lekto.core.artifact.ArtifactMetadata
import app.lekto.core.artifact.ArtifactState
import app.lekto.core.book.Book
import app.lekto.core.book.BookLibrary
import app.lekto.core.book.ReadingPosition
import app.lekto.core.book.ReadingSession
import app.lekto.core.book.SampleLibrary
import app.lekto.core.catalogue.BookDownloader
import app.lekto.core.catalogue.CatalogueEntry
import app.lekto.core.dictionary.DictionaryLookup
import app.lekto.core.dictionary.WordLookup
import app.lekto.core.dictionary.dictionaryShortcuts
import app.lekto.core.dictionary.firstGloss
import app.lekto.core.dictionary.translationShortcut
import app.lekto.core.guide.GuideProgressStore
import app.lekto.core.language.AppLanguages
import app.lekto.core.language.LanguageCatalog
import app.lekto.core.language.LanguageCatalogState
import app.lekto.core.language.LanguageSettingsStore
import app.lekto.core.language.OfferedLanguage
import app.lekto.core.language.offeredLanguages
import app.lekto.core.language.readingLanguagesOf
import app.lekto.core.language.sampleRosterLanguages
import app.lekto.core.llm.LlmClient
import app.lekto.core.llm.LlmProvider
import app.lekto.core.llm.LlmSettingsStore
import app.lekto.core.offline.OfflineModelCatalog
import app.lekto.core.offline.OfflineModelInstaller
import app.lekto.core.offline.OfflineRunMarker
import app.lekto.core.offline.OfflineTranslator
import app.lekto.core.offline.TranslationEngineStore
import app.lekto.core.reading.ReadingPreferences
import app.lekto.core.reading.ReadingPreferencesStore
import app.lekto.core.readinglevel.ReaderLevels
import app.lekto.core.secret.SecretStore
import app.lekto.core.speech.Pronouncer
import app.lekto.core.speech.SpeechResult
import app.lekto.core.text.LemmaLookup
import app.lekto.core.text.TextSegmenter
import app.lekto.core.text.WordKey
import app.lekto.core.text.baseLanguage
import app.lekto.core.theme.AppTheme
import app.lekto.core.theme.AppThemeStore
import app.lekto.core.vocabulary.BookWords
import app.lekto.core.vocabulary.Vocabulary
import app.lekto.core.vocabulary.VocabularyEntry
import app.lekto.dictionary.DictionaryServices
import app.lekto.dictionary.Pronunciation
import app.lekto.dictionary.VocabularyPanel
import app.lekto.dictionary.WordLookupActions
import app.lekto.dictionary.WordLookupPanel
import app.lekto.difficulty.DifficultyServices
import app.lekto.guide.GuideActions
import app.lekto.guide.GuideController
import app.lekto.guide.GuideDownloadController
import app.lekto.guide.GuideDownloadUiState
import app.lekto.guide.GuideProgressController
import app.lekto.guide.GuideScreen
import app.lekto.integrations.anki.AnkiBatchResult
import app.lekto.integrations.anki.AnkiBridge
import app.lekto.integrations.anki.AnkiSendResult
import app.lekto.integrations.anki.AnkiSettingsStore
import app.lekto.integrations.anki.ankiDeckName
import app.lekto.language.LanguageController
import app.lekto.language.LanguageSettingsController
import app.lekto.language.LanguagesDestination
import app.lekto.library.LibraryActions
import app.lekto.library.LibraryBookCovers
import app.lekto.library.LibraryBookSnippets
import app.lekto.library.LibraryController
import app.lekto.library.LibraryScreen
import app.lekto.library.LibraryUiState
import app.lekto.navigation.AppShell
import app.lekto.navigation.BackStack
import app.lekto.navigation.Destination
import app.lekto.navigation.PlatformBackHandler
import app.lekto.offline.OfflineTranslationController
import app.lekto.offline.TranslationProviderStatus
import app.lekto.offline.TranslationUiState
import app.lekto.reader.BookImageLoader
import app.lekto.reader.BookImageStore
import app.lekto.reader.MasteryController
import app.lekto.reader.PhraseSelection
import app.lekto.reader.ReaderActions
import app.lekto.reader.ReaderContext
import app.lekto.reader.ReaderDocument
import app.lekto.reader.ReaderRenderer
import app.lekto.reader.ReaderScreen
import app.lekto.reader.ReaderText
import app.lekto.reader.ReaderTitle
import app.lekto.reader.ReadingPreferencesController
import app.lekto.reader.WordTap
import app.lekto.settings.AboutActions
import app.lekto.settings.AboutScreen
import app.lekto.settings.AnkiSettingsActions
import app.lekto.settings.AnkiSettingsScreen
import app.lekto.settings.AppLanguageActions
import app.lekto.settings.AppLanguageScreen
import app.lekto.settings.AppearanceActions
import app.lekto.settings.AppearanceScreen
import app.lekto.settings.AttributionScreen
import app.lekto.settings.LEKTO_SOURCE_URL
import app.lekto.settings.ProviderController
import app.lekto.settings.ProviderSettingsActions
import app.lekto.settings.ProviderSettingsScreen
import app.lekto.settings.ProviderUiState
import app.lekto.settings.SettingsActions
import app.lekto.settings.SettingsScreen
import app.lekto.settings.SettingsUiState
import app.lekto.settings.SyncController
import app.lekto.settings.SyncServices
import app.lekto.settings.SyncUiState
import app.lekto.settings.TranslationModelActions
import app.lekto.settings.TranslationModelScreen
import app.lekto.settings.TranslationSettingsActions
import app.lekto.settings.TranslationSettingsScreen
import app.lekto.settings.VaultSettingsActions
import app.lekto.settings.VaultSettingsScreen
import app.lekto.settings.VaultTransfer
import app.lekto.settings.VaultTransferController
import app.lekto.settings.VaultUiState
import app.lekto.text.AppMessage
import app.lekto.text.AppTexts
import app.lekto.text.LocalAppTexts
import app.lekto.text.TextKey
import app.lekto.text.appTextsFor
import app.lekto.theme.AppThemeController
import app.lekto.theme.LektoRadii
import app.lekto.theme.LektoSpacing
import app.lekto.theme.LektoTheme
import app.lekto.theme.WIDE_WINDOW_BREAKPOINT
import app.lekto.theme.appThemeScheme
import app.lekto.translation.PhraseLookupActions
import app.lekto.translation.PhraseLookupPanel
import app.lekto.translation.PhraseTranslationUiState
import app.lekto.translation.rememberTranslation
import app.lekto.ui.Announcements
import app.lekto.ui.Announcer
import app.lekto.ui.FocusReturn
import app.lekto.ui.LocalAnnouncer
import app.lekto.ui.LocalFocusReturn
import app.lekto.ui.LocalScreenEntry
import app.lekto.ui.ReaderHost
import app.lekto.ui.ReaderPlace
import app.lekto.ui.ScreenHost
import app.lekto.vocabulary.SelectionMode
import app.lekto.vocabulary.VocabularyActions
import app.lekto.vocabulary.VocabularyBook
import app.lekto.vocabulary.VocabularyController
import app.lekto.vocabulary.VocabularyLevelColumn
import app.lekto.vocabulary.VocabularyLevelSheet
import app.lekto.vocabulary.VocabularyOrder
import app.lekto.vocabulary.VocabularyScreen
import app.lekto.vocabulary.VocabularySelectionView
import app.lekto.vocabulary.VocabularyUiState
import app.lekto.vocabulary.filterByBook
import app.lekto.vocabulary.filterByMastery
import app.lekto.vocabulary.packTranslations
import app.lekto.vocabulary.searchVocabulary
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.time.Clock

/**
 * The pieces a platform entry point supplies to the [App]: the [segmenter], the
 * vault-backed [library], the wording palette's [mastery], the file [pickFile],
 * the dictionary [dictionary] services (issue #18), the [pronouncer] the lookup
 * panel speaks through (issue #21), the [openUrl] the lookup panel's reference
 * shortcuts open in the platform browser (issue #19), the [vaultTransfer] that
 * exports and imports the vault (issue #20), the saved [vocabulary] the reader
 * colours by and the lookup panel saves into (issue #22), the [readerLevels] the
 * reader declares per language and the [difficulty] table its words are banded by
 * (issue #64), the [secrets] store an
 * API key is kept in and never in the vault (issue #24; ADR-0021), the [lemmas]
 * that give each word its identity, the [sync] services that reconcile the vault
 * with a WebDAV server (issue #28), and the [dispatcher] blocking work runs on.
 * Bundled so the root composable's signature stays small and grows in one named
 * place.
 */
data class AppEnvironment(
    val segmenter: TextSegmenter,
    val library: BookLibrary,
    val mastery: MasteryLookup = MasteryLookup.AllKnown,
    val lemmas: LemmaLookup = LemmaLookup.None,
    val vocabulary: Vocabulary? = null,
    val readerLevels: ReaderLevels? = null,
    /**
     * The build's **Sample book** seam (issue #278): the catalogue it ships and
     * the derived store the first launch materialises one entry into. `null` when
     * the platform wires none or ships no catalogue, so the shelf simply has no
     * sample and the app stays usable.
     */
    val samples: SampleLibrary? = null,
    /**
     * The **Catalogue** this build ships (issue #362; ADR-0055): the **Entries**
     * read from the committed asset, never fetched. Empty when the platform wires
     * none or the asset is missing or refused, so the section stays reachable and
     * the app stays usable; the list itself is view state over these entries.
     */
    val catalogue: List<CatalogueEntry> = emptyList(),
    /**
     * The **Catalogue**'s one HTTP seam (issue #361; ADR-0055): the driver a
     * reader's `Download` calls. `null` when the platform wires none, so the
     * action stays `Download` and fails honestly instead of crashing; nothing is
     * prefetched or queued, and the transfer dies with the app.
     */
    val bookDownloader: BookDownloader? = null,
    /**
     * The **Catalogue**'s cover seam: the platform's small source covers, fetched,
     * decoded and cached off the UI thread. `null` when the platform wires none,
     * so every face keeps its **Catalogue plate** and the app stays usable.
     */
    val catalogueCovers: CatalogueCoverLoader? = null,
    /**
     * The app-private first-launch progress (issue #277; ADR-0023's pattern): the
     * device-local fact that the reader has seen the guide. `null` when the
     * platform wires none, so the gate treats the guide as seen and the app opens
     * on its shell as before.
     */
    val guide: GuideProgressStore? = null,
    /**
     * The app-private language settings store (ADR-0034): the device-local
     * **app language** and **Translation language**, neither a **Vault** record.
     * `null` when the platform wires none, so the app behaves as "no pack" and
     * stays honest.
     */
    val languageSettings: LanguageSettingsStore? = null,
    /**
     * The app-private reading preference store (ADR-0035): the device-local
     * face, size and margin a book's text renders with, never a **Vault** record.
     * `null` when the platform wires none, so the reader renders the defaults.
     */
    val readingPreferences: ReadingPreferencesStore? = null,
    /**
     * The book's pictures, decoded from the derived assets the parser extracted
     * (issue #263): device-local, never a **Vault** record, so they never sync.
     * `null` when the platform wires none, and every picture shows its alt.
     */
    val bookImages: BookImageStore? = null,
    /**
     * The app-private **App theme** store (ADR-0036): the device-local paper the
     * whole app paints itself in — Light, Dark, Sepia, or System following the
     * platform — never a **Vault** record. `null` when the platform wires none, so
     * the app follows the platform.
     */
    val appTheme: AppThemeStore? = null,
    /**
     * The language the platform reports for this device (ADR-0034): the first-launch
     * suggestion for the **app language**. `null` when the platform reports none —
     * a case that defaults to English, like any language the app does not ship.
     */
    val systemLanguage: String? = null,
    val pickFile: (suspend () -> PickedFile?)? = null,
    val dictionary: DictionaryServices? = null,
    val difficulty: DifficultyServices? = null,
    /**
     * The published **Language manifest** the **Languages** surface lists the
     * offered **Reading language**s from, fetched and cached as a **Derived
     * asset** (issue #146). `null` when the platform wires none, so the surface
     * stays reachable and honest.
     */
    val languages: LanguageCatalog? = null,
    val pronouncer: Pronouncer? = null,
    val openUrl: (String) -> Unit = {},
    val vaultTransfer: VaultTransfer? = null,
    val secrets: SecretStore? = null,
    val llm: LlmServices? = null,
    /**
     * The **Offline translator**'s install surface (issue #370; spec #367): the
     * model's lifecycle and the reader's engine choice, both app-private. `null`
     * where the platform does not ship the model — desktop at launch — so the
     * screen stays reachable and says the feature is unavailable.
     */
    val offlineTranslation: OfflineTranslationServices? = null,
    val sync: SyncServices? = null,
    /**
     * The outbound Anki bridge (issue #344; ticket #350): `null` where the
     * platform wires no driver — desktop until AnkiConnect has its own spec, and
     * a build without the integration — so every send affordance stays hidden
     * and the app behaves as if Anki were not installed.
     */
    val anki: AnkiBridge? = null,
    /**
     * The app-private Anki card choice (issue #344; ticket #352): which cards a
     * new send creates, device-local and never a **Vault** record. `null` when
     * the platform wires none, so the choice lives in memory for this run.
     */
    val ankiSettings: AnkiSettingsStore? = null,
    /**
     * A signal the app returned to the foreground (issue #121): each emission asks
     * sync to run if it is on. Desktop raises it on window focus; a platform with
     * no lifecycle leaves it empty, and the bounded periodic run still applies.
     */
    val onResume: Flow<Unit> = emptyFlow(),
    val dispatcher: CoroutineDispatcher = Dispatchers.Default,
)

/**
 * The LLM provider pieces a platform entry point supplies (issue #88;
 * ADR-0022): the app-private [settings] store for the non-secret provider
 * configuration — preset, model, base URL — and the [client] the connection
 * test reaches the provider with. The **API key** is deliberately not here; it
 * lives in [AppEnvironment.secrets].
 */
data class LlmServices(
    val settings: LlmSettingsStore,
    val client: LlmClient,
    /**
     * The presets this platform can reach. Android omits `Ollama`, a local server
     * reachable only from a desktop (ADR-0022), so the picker never offers an
     * endpoint the client cannot call.
     */
    val providers: List<LlmProvider> = LlmProvider.entries,
)

/**
 * The **Offline translator** pieces a platform entry point supplies (issues #370,
 * #371; spec #367): the model's installer over a dedicated app-private root, the
 * app-private engine choice, the shipped catalogue a manifest can update, and the
 * engine-backed translator the phrase panel dispatches to. The translator is
 * `null` on a platform that ships no engine — desktop at launch — so the panel
 * stays honest and the provider remains the only engine there.
 */
data class OfflineTranslationServices(
    val models: OfflineModelInstaller,
    val engineSettings: TranslationEngineStore,
    /**
     * The model catalogue the card reads and a fetched `models.json` updates. It
     * is optional so a platform can wire the installer alone; a build with no
     * catalogue still renders and downloads the shipped entry.
     */
    val catalog: OfflineModelCatalog? = null,
    /** The engine-backed translator; `null` where the platform has no engine. */
    val translator: OfflineTranslator? = null,
    /**
     * The flag that records a model run the process did not finish (issue #372),
     * so the next reader open reports the memory state instead of retrying
     * blindly. `null` leaves the session unable to remember it.
     */
    val runMarker: OfflineRunMarker? = null,
)

/**
 * The application root and the composition root for the reading loop: it shows
 * the library, drives an import through the environment's library, and opens the
 * chosen book in the reader (issue #15). Since issue #18 it also reaches settings,
 * the attribution screen, and an offline word lookup, and since issue #20 the
 * settings screen exports and imports the whole vault.
 *
 * The host supplies the file picker as [AppEnvironment.pickFile], because
 * choosing a file is a platform action. When it is absent the Import button does
 * nothing, so the app still builds and stays usable where no picker is wired.
 *
 * Parsing, opening and downloading are blocking, so they run on
 * [AppEnvironment.dispatcher] rather than the composition thread; it is injected
 * because a hard-coded dispatcher cannot be driven by virtual time
 * (docs/development.md, "Deterministic seams").
 *
 * [windowInsets] is the space the window's system UI occupies — the status and
 * navigation bars and any display cutout on Android — and it is a parameter
 * rather than a direct read of [WindowInsets.safeDrawing] for the same reason:
 * it is a deterministic seam a test drives with a known inset, which on Android
 * a host test cannot otherwise supply. It defaults to [WindowInsets.safeDrawing]
 * so a platform entry point passes nothing.
 *
 * [systemInDarkTheme] is the platform's own light-or-dark report, injected so the
 * **App theme** resolves **System** in one place ([appThemeScheme]) and a test can
 * drive both answers (ADR-0036). [onWindowBackgroundChange] reports the active
 * paper to the host, so the platform's own window — the strip before the first
 * frame — is the theme's background rather than a white flash.
 */
@Suppress("LongMethod", "CyclomaticComplexMethod", "CognitiveComplexMethod") // The composition root.
@Composable
fun App(
    environment: AppEnvironment,
    windowInsets: WindowInsets = WindowInsets.safeDrawing,
    systemInDarkTheme: Boolean = isSystemInDarkTheme(),
    onWindowBackgroundChange: (Color) -> Unit = {},
) {
    // The one signal the local writers raise and sync subscribes to (issue #121):
    // a book imported, a word saved or deleted, a reading position moved.
    val changes = remember { LocalChanges() }
    val controller = remember(environment.library, environment.dispatcher, changes, environment.samples) {
        LibraryController(environment.library, changes, environment.dispatcher, samples = environment.samples)
    }
    val state by controller.state.collectAsState()
    val scope = rememberCoroutineScope()
    // The sample's page turns are kept beside the sample, never in the vault
    // (issue #278); anything else is the vault's own position as before.
    val samples = environment.samples
    val progress = remember(environment.library, environment.dispatcher, scope, changes, samples) {
        ReadingProgressWriter(scope, environment.dispatcher, changes) { position, blocks ->
            if (samples?.savePosition(position) != true) environment.library.savePosition(position, blocks)
        }
    }
    val vaultTransfer = remember(environment.vaultTransfer, environment.dispatcher, scope) {
        environment.vaultTransfer?.let { transfer -> VaultTransferController(transfer, environment.dispatcher, scope) }
    }
    val vaultState = vaultTransfer?.state?.collectAsState()?.value ?: VaultUiState()
    val vocabulary = remember(environment.vocabulary, changes) {
        environment.vocabulary?.let { store -> VocabularyController(store, changes) }
    }
    // The reader's single mastery composition (ADR-0030): saved vocabulary, the
    // reader level and the difficulty table, with one revision the reader keys
    // its word layer on. The difficulty accessor is a function because the table
    // is installed at runtime.
    val mastery = remember(vocabulary, environment.readerLevels, environment.difficulty, changes) {
        vocabulary?.let { store ->
            MasteryController(
                vocabulary = store,
                levels = environment.readerLevels ?: ReaderLevels.None,
                difficulty = { language -> environment.difficulty?.table(language) },
                changes = changes,
            )
        }
    }
    // The manifest-published artifacts' one state holder (issue #386): the
    // **Difficulty table** and the **Dictionary pack** share one map, keyed by the
    // manifest's artifact name, so the Languages surface and the Guide read the
    // same facts. A successful install recolours the open book through the same
    // mastery composition a save does (ADR-0030).
    val artifacts = remember(environment.dictionary, environment.difficulty, environment.dispatcher, mastery) {
        if (environment.dictionary == null && environment.difficulty == null) {
            null
        } else {
            ArtifactInstallController(
                difficulty = environment.difficulty,
                dictionary = environment.dictionary,
                dispatcher = environment.dispatcher,
                onInstalled = { mastery?.invalidate() },
            )
        }
    }
    val artifactStates = artifacts?.states?.collectAsState()?.value.orEmpty()
    // Inspect the cached manifest's languages at once — without fetching — so a
    // table or a pack already installed on this device is reported without the
    // reader having to open the Languages surface first (issues #148, #149).
    LaunchedEffect(artifacts, environment.languages) {
        val cached = (environment.languages?.status() as? LanguageCatalogState.Available)?.languages
        artifacts?.refresh(cached.orEmpty())
    }
    // The **Languages** surface's catalogue (issue #146): the Language manifest
    // cached as a derived asset, its offered languages ordered by the books the
    // library currently holds.
    val language = remember(environment.languages, environment.dispatcher) {
        environment.languages?.let { catalog -> LanguageController(catalog, { state.books }, environment.dispatcher) }
    }
    // The reader's language settings (ADR-0034): the app language, the language of
    // the app's texts, and the translation language every lookup, lemma index and
    // phrase prompt resolves into. Both are device-local; the first launch defaults
    // them, with no question.
    val languageSettings = remember(environment.languageSettings) {
        environment.languageSettings?.let { store -> LanguageSettingsController(store) }
    }
    LaunchedEffect(languageSettings) { languageSettings?.applyAppLanguageDefault(environment.systemLanguage) }
    // The reader's reading preference (ADR-0035): the device-local face, size and
    // margin the reader's own **Aa** panel changes, read once and observed as state.
    val readingPreferences = remember(environment.readingPreferences) {
        environment.readingPreferences?.let { store -> ReadingPreferencesController(store) }
    }
    // The **App theme** (ADR-0036): the device-local paper, read once and observed
    // as state, so choosing one repaints every screen at once. An unwired store
    // still follows the platform rather than pinning a paper.
    val appTheme = remember(environment.appTheme) {
        environment.appTheme?.let { store -> AppThemeController(store) }
    }
    val theme = appThemeScheme(appTheme?.theme ?: AppTheme.DEFAULT, systemInDarkTheme)
    // The window is the platform's, so it learns the paper from here: the strip
    // Android paints before the first frame and the desktop's own background.
    SideEffect { onWindowBackgroundChange(theme.background) }
    // The translation-language default needs the manifest, so it is filled from the
    // cached catalogue at launch and again when the Languages surface reads it; a
    // device whose language a pack serves needs no choice.
    LaunchedEffect(languageSettings, environment.languages) {
        val cached = (environment.languages?.status() as? LanguageCatalogState.Available)?.languages
        languageSettings?.applyTranslationLanguageDefault(environment.systemLanguage, cached.orEmpty())
    }
    // The lemma index resolves against the chosen **Translation language** — the
    // language a pack translates into — so a word's identity follows the pack that
    // translates it (ADR-0006); memoised on the choice so the reader's word layer is
    // rebuilt only when it moves. The unwired `environment.lemmas` is the fallback
    // for a build or a test that wires no dictionary.
    val lemmas = remember(environment.dictionary, environment.lemmas, languageSettings?.translationLanguage) {
        environment.dictionary?.lemmas(languageSettings?.translationLanguage) ?: environment.lemmas
    }
    val provider = remember(environment.llm, environment.secrets, environment.dispatcher, scope) {
        val llm = environment.llm
        val secrets = environment.secrets
        if (llm != null && secrets != null) {
            ProviderController(llm.settings, secrets, llm.client, llm.providers, environment.dispatcher, scope)
        } else {
            null
        }
    }
    val providerState = provider?.state?.collectAsState()?.value ?: ProviderUiState()
    val sync = rememberSyncController(environment, scope, changes, onSynced = {
        // Reload what the run moved, so a book, a word, a level or a mastery
        // change from another device shows without relaunching the app
        // (issues #116, #132).
        controller.refresh()
        scope.launch {
            withContext(environment.dispatcher) {
                mastery?.refresh() ?: vocabulary?.refresh()
            }
        }
    })
    val syncState = sync?.state?.collectAsState()?.value ?: SyncUiState()
    // The Anki bridge (issue #344; tickets #350, #352, #353): availability and the
    // card choice are read at composition, off the UI thread, so every send
    // affordance is hidden until the platform driver says Anki is reachable. A
    // null bridge leaves the default, unavailable state and no surface ever offers
    // a send. Availability is read again whenever the app resumes, because
    // AnkiDroid's API can be enabled or disabled while the app is in the
    // foreground — the affordances must follow it without a relaunch.
    val anki = remember(environment.anki, environment.ankiSettings, environment.dispatcher) {
        environment.anki?.let { bridge -> AnkiController(bridge, environment.dispatcher, environment.ankiSettings) }
    }
    val ankiState = anki?.state?.collectAsState()?.value ?: AnkiUiState()
    // The **Offline translator** install surface (issue #370): the model's state
    // and the reader's engine choice, read once and observed as state. The
    // provider answer is read through `rememberUpdatedState`, so the controller
    // kept by `remember` sees the latest configuration on a delete fallback.
    val providerStatusNow = rememberUpdatedState(
        TranslationProviderStatus(
            configured = isProviderConfigured(providerState),
            label = providerState.selectedProvider?.label,
            model = providerState.config.model.takeIf { it.isNotBlank() },
        ),
    )
    val offlineTranslation = remember(environment.offlineTranslation, environment.dispatcher, scope) {
        environment.offlineTranslation?.let { services ->
            OfflineTranslationController(
                services = services,
                providerConfigured = { providerStatusNow.value.configured },
                dispatcher = environment.dispatcher,
                scope = scope,
            )
        }
    }
    LaunchedEffect(environment.offlineTranslation, offlineTranslation) {
        // The launch read is the cheap one: the index row needs the installed
        // state, and the published manifest is fetched when its screen opens.
        offlineTranslation?.refresh()
    }
    LaunchedEffect(offlineTranslation, providerStatusNow.value) {
        offlineTranslation?.setProviderStatus(providerStatusNow.value)
    }
    val translationState = offlineTranslation?.state?.collectAsState()?.value ?: TranslationUiState(
        // Even where no offline services are wired, the screen still reaches the
        // provider: its summary and its door must be current (issue #377).
        loaded = true,
        providerConfigured = providerStatusNow.value.configured,
        providerLabel = providerStatusNow.value.label,
        providerModel = providerStatusNow.value.model,
    )
    LaunchedEffect(anki) {
        // The choice is read before availability, so the moment the Settings row
        // can be opened its value is the stored one: no flash of the default
        // (ticket #353).
        anki?.loadSettings()
        anki?.refreshAvailability()
    }
    LaunchedEffect(anki, environment.onResume) {
        environment.onResume.collect { anki?.refreshAvailability() }
    }
    // The first-launch guide (issue #277): its document's live state, the download
    // that starts after the language answer, and the flow over the sample #278
    // materialises. A build with no sample catalogue has no guide to show, so the
    // gate below stays shut and the app opens on its shell as before.
    val guideProgress = remember(environment.guide) {
        environment.guide?.let { store -> GuideProgressController(store) }
    }
    val guideDownload = remember(environment.samples, environment.languages, artifacts, scope) {
        if (environment.samples == null) {
            null
        } else {
            GuideDownloadController(
                catalog = environment.languages,
                artifacts = artifacts,
                translationLanguage = { languageSettings?.translationLanguage },
                onOffered = { offered ->
                    languageSettings?.applyTranslationLanguageDefault(environment.systemLanguage, offered)
                },
                dispatcher = environment.dispatcher,
                scope = scope,
            )
        }
    }
    // The roster, corrected by a cached manifest when one is already on the
    // device: the guide never fetches for its list, so a first launch shows every
    // language the build ships, and a later one shows what the manifest kept.
    val guideLanguages = remember(environment.languages) {
        val manifest = (environment.languages?.status() as? LanguageCatalogState.Available)?.languages
        offeredLanguages(sampleRosterLanguages(), manifest)
    }
    val guide = remember(environment.samples, environment.segmenter, guideDownload, mastery, guideLanguages) {
        environment.samples?.let { samples ->
            GuideController(
                languages = guideLanguages,
                sampleOf = samples::sample,
                materialise = controller::materialiseSample,
                startDownload = { language -> guideDownload?.start(language) },
                mastery = mastery,
                segmenter = environment.segmenter,
                translationLanguage = { languageSettings?.translationLanguage },
            )
        }
    }
    // The guide opens once: on a device that has not seen it and whose shelf is
    // empty. A reader who already has books never gets five screens over their
    // shelf; the Settings row below is their way in.
    var guideReopened by remember { mutableStateOf(false) }
    val guideOpen = guide != null && guideLanguages.isNotEmpty() &&
        (guideReopened || (!(guideProgress?.seen ?: true) && state.vaultEmpty))
    // Every way out of the guide — the last screen's action and Skip on any
    // screen — leaves the reader on the shelf with the fact recorded.
    val closeGuide = {
        guideProgress?.markSeen()
        guideReopened = false
        controller.refresh()
    }
    val activeGuide = guide?.takeIf { guideOpen }
    // Automatic sync (issue #121; ADR-0028): arm it once the app is composed —
    // an app-start run plus the periodic timer — and ask for a run whenever the
    // platform reports the app has resumed.
    LaunchedEffect(sync, environment.onResume) {
        sync?.start()
        environment.onResume.collect { sync?.onResumed() }
    }
    val readingLanguages = readingLanguagesOf(state.books)
    val settings = Settings(
        dictionary = environment.dictionary,
        vaultTransfer = vaultTransfer,
        provider = provider,
        translation = offlineTranslation,
        sync = sync,
        languageSettings = languageSettings,
        state = SettingsUiState(
            vault = vaultState,
            provider = providerState,
            translation = translationState,
            sync = syncState,
            appLanguage = languageSettings?.appLanguage ?: AppLanguages.ENGLISH,
            appTheme = appTheme?.theme ?: AppTheme.DEFAULT,
            readingLanguages = readingLanguages,
            // The target deck is derived, never stored (ticket #352): one deck
            // per **Reading language**, named the way the bridge will name it, so
            // the index, the Anki screen and the send cannot drift.
            anki = ankiState.copy(
                decks = readingLanguages.associateWith { language -> ankiDeckName(language) },
            ),
        ),
    )

    // The window's system UI — the status and navigation bars and any display
    // cutout — is kept out of every screen. An app targeting Android 15+ draws
    // edge to edge whether it asks to or not, so without this the chrome sits
    // under the status bar and the system, which owns that strip, eats its taps.
    //
    // The one live region belongs here, above the guide and the shell, so every
    // screen — and the guide — speaks through the same region (issue #339).
    val announcer = remember { Announcer() }
    LektoTheme(theme = theme) {
        Box(Modifier.fillMaxSize().windowInsetsPadding(windowInsets)) {
            CompositionLocalProvider(
                LocalAppTexts provides appTextsFor(languageSettings?.appLanguage),
                LocalAnnouncer provides announcer,
            ) {
                if (activeGuide != null) {
                    GuideDestination(
                        guide = activeGuide,
                        languages = guideLanguages,
                        download = guideDownload,
                        environment = environment,
                        translationLanguage = languageSettings?.translationLanguage,
                        onFinish = closeGuide,
                    )
                } else {
                    AppScreens(
                        environment,
                        controller,
                        changes,
                        state,
                        scope,
                        progress,
                        settings,
                        mastery,
                        language,
                        languageSettings,
                        readingPreferences,
                        appTheme,
                        lemmas,
                        artifacts,
                        artifactStates,
                        anki,
                        ankiState,
                        onOpenGuide = {
                            guide?.restart()
                            guideReopened = true
                        },
                    )
                }
                Announcements(announcer)
            }
        }
    }
}

/**
 * Opening **Translation** or its **Offline model** screen re-reads the choice and
 * the installed file, and is the one place that fetches the published catalogue:
 * the row's status and the card are current even after the reader changed the
 * engine, downloaded, or re-downloaded in the panel.
 */
@Composable
private fun RefreshTranslationOnOpen(destination: Destination, translation: OfflineTranslationController?) {
    LaunchedEffect(translation, destination) {
        if (destination == Destination.TranslationSettings || destination == Destination.TranslationModel) {
            translation?.refresh(reloadManifest = true)
        }
    }
}

/** The app's destinations, so [App] stays a wiring function and each screen is small. */
@Suppress("LongParameterList", "LongMethod", "CyclomaticComplexMethod") // The destinations' inputs and their `when`.
@Composable
private fun AppScreens(
    environment: AppEnvironment,
    controller: LibraryController,
    changes: LocalChanges,
    libraryState: LibraryUiState,
    scope: CoroutineScope,
    progress: ReadingProgressWriter,
    settings: Settings,
    mastery: MasteryController?,
    language: LanguageController?,
    languageSettings: LanguageSettingsController?,
    readingPreferences: ReadingPreferencesController?,
    appTheme: AppThemeController?,
    lemmas: LemmaLookup,
    artifacts: ArtifactInstallController?,
    artifactStates: Map<String, ArtifactUiState>,
    anki: AnkiController?,
    ankiState: AnkiUiState,
    onOpenGuide: () -> Unit,
) {
    // The real back stack (issue #185; docs/design.md §6): the bar and every
    // push move it, and Back walks it. It is a value in state, so a move is a
    // recomposition and not a history kept somewhere else.
    var stack by remember { mutableStateOf(BackStack.Root) }
    val destination = stack.current
    RefreshTranslationOnOpen(destination, settings.translation)
    // The app's one live region and its words (issue #339): a screen change is
    // spoken by the hosts, and the changes a screen causes — a level write, a
    // theme, a finished book — speak here, where the write is wired.
    val announce = LocalAnnouncer.current
    val texts = LocalAppTexts.current
    // The manifest's offered languages, read here so the attribution screen can
    // tell a pack's state from a table's in the one shared map (issue #386). The
    // cached catalogue is the fallback because Settings ▸ Attribution is reachable
    // without ever opening Languages, and the old per-kind maps were refreshed at
    // launch; without it an installed artifact would render as not installed.
    val liveLanguages = language?.state?.collectAsState()?.value?.languages.orEmpty()
    val cachedLanguages = remember(environment.languages) {
        (environment.languages?.status() as? LanguageCatalogState.Available)?.languages.orEmpty()
    }
    val offered = liveLanguages.ifEmpty { cachedLanguages }
    // The shell's own stack: a reader covers the shell and is not one of its
    // places, so the bar keeps the section the reader left (issue #336).
    val shell = stack.shell
    val shellDestination = shell.current
    val shellSection = checkNotNull(shellDestination.section) {
        "$shellDestination covers the shell; it is rendered above it"
    }
    val reading = destination as? Destination.Reading
    // The move the reader's host needs; the screen host reads the two stacks it
    // animates between itself. `previousStack` trails the composition, so the
    // recomposition that first shows a new stack still sees the old one here.
    var previousStack by remember { mutableStateOf<BackStack?>(null) }
    val move = stack.movementFrom(previousStack)
    SideEffect { previousStack = stack }
    // The book facts a send resolves against (ticket #350), taken from the
    // library the screen already holds rather than a second vault read.
    val ankiLibrary = remember(libraryState.books) { AnkiLibrary.of(libraryState.books) }
    // The Catalogue's one controller (issues #362, #363): it sits above the
    // screens, so a download keeps running while its page is closed and the row
    // behind keeps counting. Its own scope is not the composition's, so pushing
    // the book's page never cancels a transfer.
    val catalogueLanguages = readingLanguagesOf(libraryState.books)
    val catalogue =
        remember(
            environment.catalogue,
            environment.library,
            environment.bookDownloader,
            environment.dispatcher,
            changes,
        ) {
            CatalogueController(
                entries = environment.catalogue,
                library = environment.library,
                changes = changes,
                downloader = environment.bookDownloader,
                dispatcher = environment.dispatcher,
            )
        }
    LaunchedEffect(catalogue, catalogueLanguages) { catalogue.openOn(catalogueLanguages) }

    // The Library is re-read whenever it is shown, and again when a reading
    // position lands while it is shown: a page turned just before leaving must
    // still lead the list, even if its write had not reached the vault yet
    // (CONTEXT.md, "Last read"; issue #188).
    //
    // The search query goes the other way: it is view state that lives only as
    // long as the screen, so leaving clears it (issue #173).
    LaunchedEffect(destination) {
        if (destination is Destination.Library) controller.refresh() else controller.clearSearch()
    }
    LaunchedEffect(controller, changes) {
        changes.progress.collect { if (stack.current is Destination.Library) controller.refresh() }
    }
    // Android's back button walks the stack; at its root it is disabled, so the
    // platform leaves the app from the Library and only from there. A screen with
    // something open over it — the reader's panels — installs its own handler
    // deeper in the composition and closes that first.
    PlatformBackHandler(enabled = stack.canGoBack) { stack = stack.back() }

    val focus = remember { FocusReturn() }
    CompositionLocalProvider(LocalFocusReturn provides focus) {
        // The reader sits above the shell, because it leaves it and covers the bar
        // (docs/design.md §6). The host keeps the shell's screen area as its base,
        // so the reader's push travels the shell's page without moving the bar.
        ReaderHost(
            place = ReaderPlace(reading, shellDestination, move, stack.depth),
            modifier = Modifier.fillMaxSize(),
            shell = { parallax ->
                // The clock the two settings screens read "2 minutes ago" against,
                // taken once so the index and the vault screen cannot disagree
                // within a frame.
                val now = settings.sync?.now ?: Clock.System.now()
                // Each screen below owns its action type, so the composition builds
                // only what the shown screen can raise (issue #391). A screen keeps
                // only the secret a field is typing; every persisted value comes
                // from these actions.
                AppShell(
                    current = shellSection,
                    onSelect = { section -> stack = stack.select(section) },
                    contentOffset = parallax,
                ) {
                    ScreenHost(stack = shell) { target ->
                        when (target) {
                            is Destination.Attribution -> AttributionScreen(
                                metadata = dictionaryAttribution(offered, artifactStates),
                                difficulty = difficultyAttribution(offered, artifactStates),
                                catalogue = environment.catalogue,
                                model = settings.state.translation.model,
                                onBack = { stack = stack.back() },
                            )

                            Destination.Settings -> SettingsScreen(
                                state = settings.state,
                                actions = SettingsActions(
                                    onOpenAppearance = { stack = stack.push(Destination.Appearance) },
                                    onOpenAppLanguage = { stack = stack.push(Destination.AppLanguage) },
                                    onOpenLanguages = { stack = stack.push(Destination.Languages) },
                                    onOpenGuide = onOpenGuide,
                                    onOpenTranslation = { stack = stack.push(Destination.TranslationSettings) },
                                    onOpenVault = { stack = stack.push(Destination.VaultSettings) },
                                    onOpenAttribution = { stack = stack.push(Destination.Attribution) },
                                    onOpenAbout = { stack = stack.push(Destination.About) },
                                    onOpenAnki = { stack = stack.push(Destination.AnkiSettings) },
                                ),
                                now = now,
                            )

                            Destination.AppLanguage -> AppLanguageScreen(
                                current = settings.state.appLanguage,
                                actions = AppLanguageActions(
                                    onSelect = { code -> settings.languageSettings?.chooseAppLanguage(code) },
                                    onBack = { stack = stack.back() },
                                ),
                            )

                            Destination.About -> AboutScreen(
                                actions = AboutActions(
                                    onOpenSource = { environment.openUrl(LEKTO_SOURCE_URL) },
                                    onBack = { stack = stack.back() },
                                ),
                            )

                            Destination.ProviderSettings -> ProviderSettingsScreen(
                                state = settings.state.provider,
                                actions = ProviderSettingsActions(
                                    onSelectProvider = { provider -> settings.provider?.selectProvider(provider) },
                                    onModelChange = { model -> settings.provider?.setModel(model) },
                                    onBaseUrlChange = { baseUrl -> settings.provider?.setBaseUrl(baseUrl) },
                                    onLoadModels = { apiKey -> settings.provider?.loadModels(apiKey) },
                                    onConnectProvider = { apiKey -> settings.provider?.connect(apiKey) },
                                    onRemoveProviderKey = { settings.provider?.removeKey() },
                                    onBack = { stack = stack.back() },
                                ),
                            )

                            Destination.TranslationSettings -> TranslationSettingsScreen(
                                state = settings.state.translation,
                                actions = TranslationSettingsActions(
                                    onSelectTranslationEngine = { engine -> settings.translation?.choose(engine) },
                                    onOpenProvider = { stack = stack.push(Destination.ProviderSettings) },
                                    onOpenTranslationModel = { stack = stack.push(Destination.TranslationModel) },
                                    onBack = { stack = stack.back() },
                                ),
                            )

                            Destination.TranslationModel -> TranslationModelScreen(
                                state = settings.state.translation,
                                actions = TranslationModelActions(
                                    onInstall = { settings.translation?.install() },
                                    onDelete = { settings.translation?.remove() },
                                    onBack = { stack = stack.back() },
                                ),
                            )

                            Destination.VaultSettings -> VaultSettingsScreen(
                                vault = settings.state.vault,
                                sync = settings.state.sync,
                                actions = VaultSettingsActions(
                                    onExportVault = { settings.vaultTransfer?.export() },
                                    onImportVault = { settings.vaultTransfer?.import(controller::refresh) },
                                    onDismissVaultMessage = { settings.vaultTransfer?.dismiss() },
                                    onSyncHostChange = { host -> settings.sync?.setServerUrl(host) },
                                    onSyncUsernameChange = { username -> settings.sync?.setUsername(username) },
                                    onConnectSync = { password -> settings.sync?.connect(password) },
                                    onSyncNow = { settings.sync?.syncNow() },
                                    onDisconnectSync = { settings.sync?.disconnect() },
                                    onBack = { stack = stack.back() },
                                ),
                                now = now,
                            )

                            Destination.AnkiSettings -> AnkiSettingsScreen(
                                state = settings.state.anki,
                                actions = AnkiSettingsActions(
                                    onSelectCards = { cards -> scope.launch { anki?.chooseCards(cards) } },
                                    onBack = { stack = stack.back() },
                                ),
                            )

                            Destination.Appearance -> AppearanceScreen(
                                current = appTheme?.theme ?: AppTheme.DEFAULT,
                                actions = AppearanceActions(
                                    onSelect = { chosen -> chooseTheme(appTheme, chosen, announce, texts) },
                                    onBack = { stack = stack.back() },
                                ),
                            )

                            Destination.Languages -> LanguagesDestination(
                                language = language,
                                artifacts = artifacts,
                                mastery = mastery,
                                languageSettings = languageSettings,
                                systemLanguage = environment.systemLanguage,
                                onOpenAttribution = { stack = stack.push(Destination.Attribution) },
                                onBack = { stack = stack.back() },
                            )

                            Destination.Catalogue -> CatalogueDestination(
                                controller = catalogue,
                                books = libraryState.books,
                                covers = environment.catalogueCovers,
                                onOpen = { entry -> stack = stack.push(Destination.CatalogueBook(entry)) },
                            )

                            is Destination.CatalogueBook -> CatalogueBookDestination(
                                controller = catalogue,
                                entry = target.entry,
                                books = libraryState.books,
                                covers = environment.catalogueCovers,
                                openUrl = environment.openUrl,
                                onBack = { stack = stack.back() },
                                onRead = { book -> stack = stack.push(Destination.Reading(book)) },
                            )

                            is Destination.Vocabulary -> VocabularyDestination(
                                mastery = mastery,
                                environment = environment,
                                languageSettings = languageSettings,
                                scope = scope,
                                book = target.book,
                                onClearBook = { stack = stack.replace(Destination.Vocabulary()) },
                                anki = anki,
                                ankiState = ankiState,
                                ankiLibrary = ankiLibrary,
                            )

                            Destination.Library -> LibraryDestination(
                                environment,
                                controller,
                                scope,
                                libraryState,
                                levelLine = levelLine(libraryState, mastery),
                                onOpen = { book -> stack = stack.push(Destination.Reading(book)) },
                            )

                            // The shell's stack never holds the reader; it covers it.
                            is Destination.Reading -> Unit
                        }
                    }
                }
            },
            content = { active ->
                val bookId = active.book.id
                ReaderDestination(
                    active,
                    environment,
                    settings.dictionary,
                    scope,
                    progress,
                    mastery,
                    languageSettings,
                    readingPreferences,
                    lemmas,
                    anki,
                    ankiState,
                    ankiLibrary,
                    onTranslationChanged = { settings.translation?.refresh() },
                    onBack = { stack = stack.back() },
                    onOpenSettings = { stack = stack.replace(Destination.Settings) },
                    onMarkFinished = {
                        setFinished(environment, controller, changes, scope, bookId, finished = true)
                        // The end panel flips to its marked face; the one live
                        // region says the same fact to a screen reader (issue #339).
                        announce?.announce(texts[TextKey.READING_STATE_FINISHED])
                    },
                    onMarkUnfinished = {
                        setFinished(environment, controller, changes, scope, bookId, finished = false)
                    },
                    // The book does not stay behind the list: the reader leaves the book
                    // for its words, and Back lands on the Library (issue #280).
                    onSeeWords = {
                        stack = stack.replace(
                            Destination.Vocabulary(VocabularyBook(bookId, active.book.title)),
                        )
                    },
                )
            },
        )
    }
}

/**
 * The first-launch guide above the shell (issue #277): the real reader's page and
 * lookup sheet over the sample, with the guide's own frame. It sits inside the
 * app's theme and text provider, so it paints and reads exactly like every other
 * screen.
 *
 * The desktop keys are the guide's: `Escape` is `Skip` and the two arrows page the
 * screens (left back, right forward), through the same calls the controls make.
 * `Back` on Android is `Skip` too, so a phone reader can leave the guide the way
 * they leave any screen. The page's document is memoised on the band and the beat,
 * so a band choice repaints it at once with no transition.
 */
@Suppress("LongParameterList", "LongMethod") // The guide's independent inputs and its one wiring.
@Composable
private fun GuideDestination(
    guide: GuideController,
    languages: List<OfferedLanguage>,
    download: GuideDownloadController?,
    environment: AppEnvironment,
    translationLanguage: String?,
    onFinish: () -> Unit,
) {
    val state = guide.state
    val scope = rememberCoroutineScope()
    // The guide's demonstrated save is a level write like any other: it speaks the
    // saved level's name through the app's one live region (issue #339), and only
    // for a write that landed.
    val announce = LocalAnnouncer.current
    val texts = LocalAppTexts.current
    // The guide's speaker is a demonstration: a spoken word needs no receipt, and
    // the guide carries no line for a missing voice.
    val speak = speakHandler(environment.pronouncer, scope, environment.dispatcher) { }
    val keys = remember { FocusRequester() }
    LaunchedEffect(state.lookupOpen) { if (!state.lookupOpen) keys.requestFocus() }
    Box(
        Modifier
            .fillMaxSize()
            .focusRequester(keys)
            .focusable()
            .onPreviewKeyEvent { event -> guideKey(event, guide, onFinish) },
    ) {
        GuideScreen(
            state = state,
            languages = languages,
            segmenter = environment.segmenter,
            download = download?.state ?: GuideDownloadUiState(),
            translationLanguage = translationLanguage,
            actions = GuideActions(
                onSelectLanguage = guide::selectLanguage,
                onContinue = guide::advance,
                onTapWord = guide::tapWord,
                onDismissLookup = guide::dismissLookup,
                onSaveWord = { level ->
                    guide.save(level)
                    // `save` folds the outcome into its state: a landed write names
                    // the level, a refusal leaves the old one.
                    if (guide.state.savedLevel == level && !guide.state.saveFailed) {
                        announce?.announce(texts.masteryName(level))
                    }
                },
                onChooseBand = guide::chooseBand,
                onBack = guide::back,
                onSkip = onFinish,
                onFinish = {
                    guide.startReading()
                    onFinish()
                },
                onStopDownload = { download?.stop() },
                onRetryDownload = { download?.retry() },
                onResumeDownload = { download?.resume() },
                onOpenSettings = {},
                // The sheet speaks the word it shows: it hands over that word's
                // surface and language, so the demonstrated note is never spoken in
                // another word's place (issue #277's sixth review).
                onSpeakWord = speak,
            ),
        )
    }
    PlatformBackHandler(enabled = true) { onFinish() }
}

/** The guide's desktop keys: `Escape` leaves, the arrows page the screens (issue #277). */
private fun guideKey(event: KeyEvent, guide: GuideController, onFinish: () -> Unit): Boolean {
    if (event.type != KeyEventType.KeyDown) return false
    return when (event.key) {
        Key.Escape -> {
            onFinish()
            true
        }

        Key.DirectionRight -> {
            guide.advance()
            true
        }

        Key.DirectionLeft -> {
            guide.back()
            true
        }

        else -> false
    }
}

/** The word whose lookup panel is open: the tapped word and its offline result. */
internal data class WordSelection(val tap: WordTap, val result: WordLookup)

/**
 * The reader destination: its screen is already on its way when the shelf is
 * tapped, and the text arrives a moment later and fills the page, so the push is
 * never delayed by a vault read or a parse. A destination that already carries its
 * session — a test or a future restore — skips the load.
 */
@Suppress("LongParameterList") // The reader's independent pieces, passed through to its loaded screen.
@Composable
private fun ReaderDestination(
    reading: Destination.Reading,
    environment: AppEnvironment,
    dictionary: DictionaryServices?,
    scope: CoroutineScope,
    progress: ReadingProgressWriter,
    mastery: MasteryController?,
    languageSettings: LanguageSettingsController?,
    readingPreferences: ReadingPreferencesController?,
    lemmas: LemmaLookup,
    anki: AnkiController?,
    ankiState: AnkiUiState,
    ankiLibrary: AnkiLibrary,
    onTranslationChanged: () -> Unit,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onMarkFinished: () -> Unit,
    onMarkUnfinished: () -> Unit,
    onSeeWords: () -> Unit,
) {
    val book = reading.book
    var loaded by remember(book.id) { mutableStateOf(reading.session) }
    var failed by remember(book.id) { mutableStateOf(false) }
    LaunchedEffect(book.id, reading.session) {
        if (loaded == null) {
            val opened = withContext(environment.dispatcher) {
                environment.samples?.open(book.id) ?: environment.library.open(book.id)
            }
            if (opened == null) failed = true else loaded = opened
        }
    }
    val session = loaded
    if (session == null) {
        ReaderOpening(book, onBack = onBack, failed = failed)
    } else {
        ReaderLoaded(
            session = session,
            environment = environment,
            dictionary = dictionary,
            scope = scope,
            progress = progress,
            mastery = mastery,
            languageSettings = languageSettings,
            readingPreferences = readingPreferences,
            lemmas = lemmas,
            anki = anki,
            ankiState = ankiState,
            ankiLibrary = ankiLibrary,
            onTranslationChanged = onTranslationChanged,
            onBack = onBack,
            onOpenSettings = onOpenSettings,
            onMarkFinished = onMarkFinished,
            onMarkUnfinished = onMarkUnfinished,
            onSeeWords = onSeeWords,
        )
    }
}

/** The reader over an opened session, with the lookup panel it owns. */
@Suppress("LongParameterList", "LongMethod") // The reader's independent pieces.
@Composable
private fun ReaderLoaded(
    session: ReadingSession,
    environment: AppEnvironment,
    dictionary: DictionaryServices?,
    scope: CoroutineScope,
    progress: ReadingProgressWriter,
    mastery: MasteryController?,
    languageSettings: LanguageSettingsController?,
    readingPreferences: ReadingPreferencesController?,
    lemmas: LemmaLookup,
    anki: AnkiController?,
    ankiState: AnkiUiState,
    ankiLibrary: AnkiLibrary,
    onTranslationChanged: () -> Unit,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onMarkFinished: () -> Unit,
    onMarkUnfinished: () -> Unit,
    onSeeWords: () -> Unit,
) {
    // The reader's frame preceded this content while the text loaded; when the
    // page takes over, the push's focus request must land on the same back
    // control rather than being lost with the skeleton's title band.
    val entry = LocalScreenEntry.current
    LaunchedEffect(entry) { entry?.requestFocus() }
    var selection by remember { mutableStateOf<WordSelection?>(null) }
    var phrase by remember { mutableStateOf<PhraseSelection?>(null) }
    var speech by remember { mutableStateOf<SpeechResult?>(null) }
    // The last save's outcome (issue #279): a refused vault write is stated by the
    // footer instead of vanishing as an unhandled coroutine failure. Cleared when
    // another word is tapped and before each new attempt.
    var saveFailed by remember { mutableStateOf(false) }
    // The send's own transient state (ticket #350) lives in the AnkiWordSend
    // below, beside the save's: the word in flight and the one line the panel
    // shows afterwards both clear when another word is tapped or the sheet closes.
    // The one live region and its words: a landed level write speaks the saved
    // level's name, once per write (issue #339).
    val announce = LocalAnnouncer.current
    val texts = LocalAppTexts.current
    val speak = speakHandler(environment.pronouncer, scope, environment.dispatcher) { result -> speech = result }
    val wordMastery = mastery?.mastery ?: environment.mastery
    val translation = rememberTranslation(
        environment,
        scope,
        languageSettings,
        onEngineChanged = onTranslationChanged,
    )
    // A model run the process did not finish is reported now, once, rather than
    // reloaded blindly on the next answer (issue #372).
    LaunchedEffect(environment.offlineTranslation, environment.llm) { translation.readerOpened() }
    // The offline model is loaded lazily by the first translation and stays
    // resident while the reader is open; leaving the book unloads it (issue #371).
    DisposableEffect(environment.offlineTranslation, environment.llm) {
        onDispose { translation.release() }
    }
    val chosenLanguage = languageSettings?.translationLanguage
    // The reader's own book is part of the resolution even before the library
    // listing catches up (ticket #350).
    val sendLibrary = remember(ankiLibrary, session.book) { ankiLibrary.withBook(session.book) }
    val latestSendLibrary = rememberUpdatedState(sendLibrary)
    val send = remember(anki, scope, announce, texts) {
        AnkiWordSend(anki, { latestSendLibrary.value }, scope, announce, texts)
    }
    val lookup = Lookup(
        selection = selection,
        phrase = phrase,
        pronunciation = pronunciationFor(selection, speech, speak),
        vocabulary = VocabularyPanel(
            entry = selection?.let { selected -> mastery?.entryFor(selected.tap.token.key) },
            onSave = { level ->
                selection?.let { chosen ->
                    saveFailed = false
                    saveWord(mastery, scope, environment, chosen, level, session.book.id) { landed ->
                        saveFailed = !landed
                        // The footer states the fact; the one live region says the
                        // level, and only for a write that landed (issue #339).
                        if (landed) announce?.announce(texts.masteryName(level))
                    }
                }
            },
            suggestedLevel = selection?.let { selected -> mastery?.freshSaveLevel(selected.tap.token.key) },
            saveFailed = saveFailed,
            anki = selection?.let { selected ->
                val stored = mastery?.entryFor(selected.tap.token.key)
                stored?.let { entry ->
                    ankiPanel(ankiState, sendLibrary, entry, send.sending, send.feedback, send::invoke)
                }
            },
        ),
        translation = translation.state,
        translationLanguage = chosenLanguage,
        onTranslateCancel = translation::cancel,
        onTranslateRetry = translation::retry,
        onDownloadModel = translation::redownload,
        onUseProvider = translation::useProvider,
        onOpenSettings = onOpenSettings,
        onWordTap = wordTapHandler(dictionary, environment.dispatcher, scope, chosenLanguage) { tap, result ->
            phrase = null
            translation.dismiss()
            selection = WordSelection(tap, result)
            speech = null
            saveFailed = false
            send.clear()
        },
        onPhraseSelected = { chosen ->
            selection = null
            phrase = chosen
            translation.start(chosen)
            send.clear()
        },
        onDismiss = {
            selection = null
            phrase = null
            translation.dismiss()
            send.clear()
        },
    )
    // The sheet host owns Back while a lookup is open, so a lookup never costs
    // the reader their page (issue #185).
    ReaderSession(
        session = session,
        environment = environment,
        mastery = wordMastery,
        masteryRevision = mastery?.revision ?: 0,
        lemmas = lemmas,
        lookup = lookup,
        readingPreferences = readingPreferences,
        bookWords = mastery?.let { controller -> BookWords.of(controller.all(), session.book.id) },
        onBack = onBack,
        onMarkFinished = onMarkFinished,
        onMarkUnfinished = onMarkUnfinished,
        onSeeWords = onSeeWords,
        onPositionChange = { offset ->
            progress.record(ReadingPosition(session.book.id, offset), session.text.blocks)
        },
    )
}

/**
 * The reader's frame while its text is still being read from the vault: the same
 * top band as the reader, a skeleton page and the way back. It is not a second
 * screen — [ReaderDestination] swaps it out in place, so the push the shelf
 * started is the only transition the reader sees.
 */
@Composable
private fun ReaderOpening(book: Book, onBack: () -> Unit, failed: Boolean) {
    val texts = LocalAppTexts.current
    val theme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().background(theme.background)) {
        ReaderTitle(book.title, onBack = onBack, onPreferences = {}, showPreferences = false)
        if (failed) {
            Text(
                text = texts[TextKey.READER_OPEN_FAILED],
                style = MaterialTheme.typography.bodyMedium,
                color = theme.onSurfaceVariant,
                modifier = Modifier.padding(LektoSpacing.ScreenEdge),
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        start = LektoSpacing.ScreenEdge,
                        end = LektoSpacing.ScreenEdge,
                        top = LektoSpacing.InsidePanel,
                    ),
                verticalArrangement = Arrangement.spacedBy(LektoSpacing.BetweenRelatedLines),
            ) {
                repeat(OPENING_LINES) { line ->
                    Box(
                        Modifier
                            .fillMaxWidth(if (line == OPENING_LINES - 1) OPENING_LAST_LINE_FRACTION else 1f)
                            .height(10.dp)
                            .background(theme.outline.copy(alpha = OPENING_LINE_ALPHA), LektoRadii.Control),
                    )
                }
            }
        }
    }
}

/** How many skeleton lines stand in for the page while the book is read. */
private const val OPENING_LINES = 8

/** How faint the opening page's rules are: enough to say "page", not enough to read. */
private const val OPENING_LINE_ALPHA = 0.18f

/** The last skeleton line is shorter, the way a paragraph ends. */
private const val OPENING_LAST_LINE_FRACTION = 0.55f

/** The pronunciation control for the selected word, or a no-op when nothing is selected. */
private fun pronunciationFor(
    selection: WordSelection?,
    speech: SpeechResult?,
    speak: (String, String?) -> Unit,
): Pronunciation = Pronunciation(
    onSpeak = { selection?.tap?.token?.let { word -> speak(word.surface, word.key.language) } },
    result = speech,
)

/**
 * The send controls for [entry], or `null` when the bridge is not available —
 * the one condition a panel needs, and the reason a word that is not saved shows
 * nothing. The deck is derived from the resolved language the same way the
 * bridge will name it, so the hint and the actual send cannot drift (ticket
 * #350).
 */
@Suppress("LongParameterList") // The availability, the library, the word, its send and the line it left.
private fun ankiPanel(
    state: AnkiUiState,
    library: AnkiLibrary,
    entry: VocabularyEntry,
    sending: Boolean,
    feedback: AnkiFeedback?,
    send: (VocabularyEntry) -> Unit,
): AnkiPanel? = if (!state.available) {
    null
} else {
    AnkiPanel(
        deckName = ankiDeckName(library.languageFor(entry)),
        onSend = { send(entry) },
        sending = sending,
        feedback = feedback,
    )
}

/**
 * The one sentence the app's live region speaks for a finished batch (ticket
 * #351): the same three counts the sheet shows, so the sheet and the region
 * cannot drift — or, when the batch stopped at a whole-batch condition, that one
 * reason instead of counts that would hide why (ticket #353). A fallback the
 * sheet states is spoken too, so the two receipts say the same thing.
 */
private fun bulkAnnouncement(texts: AppTexts, result: AnkiBatchResult): String {
    val aborted = result.aborted
        ?: return if (result.fallbacks.isEmpty()) {
            texts.message(AppMessage.of(TextKey.ANKI_RESULT_ANNOUNCED, result.added, result.skipped, result.failed))
        } else {
            texts.message(
                AppMessage.of(
                    TextKey.ANKI_RESULT_FALLBACK_ANNOUNCED,
                    result.added,
                    result.skipped,
                    result.failed,
                    result.fallbacks.size,
                ),
            )
        }
    return texts[AnkiFeedback.of(AnkiSendResult.Failed(aborted)).key]
}

/**
 * Saves the word behind [selection] at [level] (issue #22): the entry carries the
 * token's identity — the lemma when the dictionary knew one — its translation
 * and context sentence, so an inflected form updates its lemma's entry. [bookId]
 * is the book being read, which the entry remembers as a book it was saved from
 * (issue #280; ADR-0050). The vault write is blocking, so it runs on the
 * environment's dispatcher, and its outcome reaches [onOutcome] on the
 * composition's thread so the footer can state a refusal (issue #279).
 */
@Suppress("LongParameterList") // The save's inputs are the reader's own pieces; a bundle would only hide that.
private fun saveWord(
    mastery: MasteryController?,
    scope: CoroutineScope,
    environment: AppEnvironment,
    selection: WordSelection,
    level: MasteryLevel,
    bookId: String,
    onOutcome: (Boolean) -> Unit,
) {
    mastery ?: return
    val entry = VocabularyEntry.saved(
        key = selection.tap.token.key,
        surface = selection.tap.token.surface,
        translation = selection.result.firstGloss(),
        contextSentence = selection.tap.contextSentence,
        mastery = level,
    )
    scope.launch {
        val landed = withContext(environment.dispatcher) { mastery.save(entry, bookId) }
        onOutcome(landed)
    }
}

/**
 * The lookup panel's live state and events, bundled so the reader's signature
 * stays small: the word or phrase whose panel is open, its pronunciation and
 * vocabulary controls, and the taps that open and close it (issues #19, #21, #22
 * and #87).
 */
@Suppress("LongParameterList") // The reader's own pieces, bundled as one value; a second bundle only hides them.
internal class Lookup(
    val selection: WordSelection?,
    val phrase: PhraseSelection?,
    val pronunciation: Pronunciation,
    val vocabulary: VocabularyPanel,
    val translation: PhraseTranslationUiState,
    val translationLanguage: String?,
    val onTranslateCancel: () -> Unit,
    val onTranslateRetry: () -> Unit = {},
    val onDownloadModel: () -> Unit = {},
    val onUseProvider: () -> Unit,
    val onOpenSettings: () -> Unit,
    val onWordTap: (WordTap) -> Unit,
    val onPhraseSelected: (PhraseSelection) -> Unit,
    val onDismiss: () -> Unit,
) {
    /** Whether a word or phrase panel is open above the reader, for the page's dismiss scrim. */
    val hasPanel: Boolean get() = selection != null || phrase != null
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

/**
 * The settings surface's live pieces, bundled so [AppScreens] stays within the
 * parameter bound: the controllers its screens drive and the state they render.
 */
@Suppress("LongParameterList") // The settings controllers; bundling a bundle adds a type, not clarity.
private class Settings(
    val dictionary: DictionaryServices?,
    val vaultTransfer: VaultTransferController?,
    val provider: ProviderController?,
    val translation: OfflineTranslationController?,
    val sync: SyncController?,
    val languageSettings: LanguageSettingsController?,
    val state: SettingsUiState,
)

/** Whether the reader has a usable provider: a stored key, or a complete keyless one such as Ollama. */
private fun isProviderConfigured(state: ProviderUiState): Boolean =
    state.hasStoredKey || (state.selectedProvider?.requiresKey == false && state.config.isComplete)

/** The library destination wrapped so its navigation bundle stays out of [AppScreens]. */
@Suppress("LongParameterList") // The composition's inputs; a bundle is [LibraryNavigation] already.
@Composable
private fun LibraryDestination(
    environment: AppEnvironment,
    controller: LibraryController,
    scope: CoroutineScope,
    state: LibraryUiState,
    levelLine: AppMessage?,
    onOpen: (Book) -> Unit,
) {
    LibraryScreen(
        state = state,
        actions = libraryActions(environment, controller, scope, LibraryNavigation(onOpen)),
        covers = remember(environment.library) { LibraryBookCovers(environment.library) },
        snippets = remember(environment.library) { LibraryBookSnippets(environment.library) },
        levelLine = levelLine,
        modifier = Modifier.fillMaxSize(),
    )
}

/**
 * The **Catalogue** destination (issues #362, #363): the list over the entries this
 * build ships, narrowed by the reader's query and language chips. The query and the
 * chip selection are the controller's view state; the books the **Library** holds
 * mark entries owned without a network call (ADR-0056). A row opens its book's page.
 */
@Composable
private fun CatalogueDestination(
    controller: CatalogueController,
    books: List<Book>,
    covers: CatalogueCoverLoader?,
    onOpen: (CatalogueEntry) -> Unit,
) {
    CatalogueScreen(
        state = controller.state(books),
        actions = CatalogueActions(
            onSearch = controller::search,
            onToggleLanguage = controller::toggleLanguage,
            onClearSearch = controller::clearSearch,
            onOpen = { row -> onOpen(row.entry) },
        ),
        covers = covers,
    )
}

/**
 * One **Catalogue Entry**'s page (issue #363): the fourth cover over the same
 * controller, so its action and the row behind read one word per state. Leaving
 * the page leaves the download running; `Cancel` lives here, so reopening the row
 * returns to the one control that can stop it. Once the **Library** holds the
 * book, `Read` resolves it by its **Catalogue origin** and opens the reader, so
 * Back returns to this page (docs/design.md §7.9).
 */
@Composable
@Suppress("LongParameterList") // The page's own inputs and the two navigation answers are independent.
private fun CatalogueBookDestination(
    controller: CatalogueController,
    entry: CatalogueEntry,
    books: List<Book>,
    covers: CatalogueCoverLoader?,
    openUrl: (String) -> Unit,
    onBack: () -> Unit,
    onRead: (Book) -> Unit,
) {
    CatalogueBookScreen(
        entry = entry,
        state = controller.stateOf(entry, books),
        actions = CatalogueBookActions(
            onBack = onBack,
            onDownload = { controller.download(entry) },
            onCancel = { controller.cancel(entry) },
            onRetry = { controller.retry(entry) },
            onDismissFailure = { controller.dismissFailure(entry) },
            onRead = { controller.bookFor(entry, books)?.let(onRead) },
            onBackToCatalogue = onBack,
            onOpenSourcePage = { openUrl(entry.pageUrl) },
        ),
        covers = covers,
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

/**
 * The shelf's "level not set" reminder (issue #277): after the guide, the sample
 * stays on the shelf with no **Reader level**, so the shelf says where the level
 * is set and the line goes when it exists. A shelf with no sample has no line:
 * there is no language whose level it could name.
 */
private fun levelLine(state: LibraryUiState, mastery: MasteryController?): AppMessage? {
    val language = state.sample?.book?.language ?: return null
    return if (mastery?.levelFor(language) == null) AppMessage.of(TextKey.GUIDE_LEVEL_NOT_SET) else null
}

/**
 * The vocabulary list destination (issue #23; the level sheet #178; the book
 * filter #280): the reader's live vocabulary, the search query the user has
 * typed, the entry whose level sheet is open, and the delete that removes an
 * entry from the vault. The query, the book and the open word are local to the
 * screen; the writes are blocking vault writes, so they run on the environment's
 * dispatcher, and the reader recolours through the controller's bumped revision.
 *
 * The order is the controller's recently-modified one, frozen when the screen
 * opens ([VocabularyOrder]): a level change rewrites the word's record but never
 * reorders the rows under the reader. [book] is the book `See the words` came
 * from; its narrowing is view state that never reaches the vault, and the count
 * beside the title stays the whole vocabulary.
 *
 * The translation each row shows is derived from the installed **Dictionary
 * packs** (issue #67; ADR-0032), not the one the entry froze at save time, so the
 * search matches the resolved translation — the list searches what it shows, and
 * nothing derived is written back to the vault.
 *
 * The open word is read from the **unfiltered** list, so a level the active filter
 * excludes lets the row leave while the panel stays open, and the write goes
 * through the **stored** entry (see [raiseLevel]).
 */
@Suppress("LongParameterList", "LongMethod") // The composition's inputs; a bundle would only hide that.
@Composable
private fun VocabularyDestination(
    mastery: MasteryController?,
    environment: AppEnvironment,
    languageSettings: LanguageSettingsController?,
    scope: CoroutineScope,
    book: VocabularyBook?,
    onClearBook: () -> Unit,
    anki: AnkiController?,
    ankiState: AnkiUiState,
    ankiLibrary: AnkiLibrary,
) {
    var query by remember { mutableStateOf("") }
    var masteryLevel by remember { mutableStateOf<MasteryLevel?>(null) }
    var openKey by remember { mutableStateOf<WordKey?>(null) }
    var openOrigin by remember { mutableStateOf<FocusRequester?>(null) }
    // The open word's send (ticket #350) lives in the AnkiWordSend below, and is
    // cleared when another word opens or the panel closes, never kept across
    // words.
    // The bulk send's selection (ticket #351): the mode and its picks in their own
    // holder, the batch in flight, and the result the sheet shows. View state only
    // — the Vault is never written — and it dies with the screen, so leaving the
    // list leaves selection too. A bridge that lands after the first frame
    // replaces the holder, empty.
    var bulkSending by remember { mutableStateOf(false) }
    var bulkResult by remember { mutableStateOf<AnkiBatchResult?>(null) }
    val selection = remember(ankiState.available) { SelectionMode(ankiState.available) }
    // The one live region and its words: a level write speaks the saved level's
    // name, once per write (issue #339).
    val announce = LocalAnnouncer.current
    val texts = LocalAppTexts.current
    val all = mastery?.all().orEmpty()
    // Taken once, when the screen opens: leaving and returning takes a new one.
    val openingOrder = remember { VocabularyOrder(all) }
    val recent = openingOrder.apply(all)
    val derived = derivedTranslations(recent, languageSettings?.translationLanguage, environment)
    val shown = recent.map { entry -> entry.copy(translation = derived[entry.key] ?: entry.translation) }
    // The open word is resolved from the whole list, not the narrowed one, so a
    // filter that excludes the chosen level cannot close the sheet.
    val open = openKey?.let { key -> shown.firstOrNull { entry -> entry.key == key } }
    val vanished = openKey != null && open == null
    // A word a sync removed, or the reader deleted, closes its own sheet rather
    // than leaving a stale one over the list.
    LaunchedEffect(openKey, vanished) { if (vanished) openKey = null }
    // Sends go through the Vault's own record, never the row's pack-derived copy
    // (ticket #350; the same trap `raiseLevel` avoids).
    val openStored = openKey?.let { key -> mastery?.entryFor(key) }
    val latestAnkiLibrary = rememberUpdatedState(ankiLibrary)
    val send = remember(anki, scope, announce, texts) {
        AnkiWordSend(anki, { latestAnkiLibrary.value }, scope, announce, texts)
    }
    val openAnki = openStored?.let { entry ->
        ankiPanel(ankiState, ankiLibrary, entry, send.sending, send.feedback, send::invoke)
    }

    val entries = filterByMastery(searchVocabulary(filterByBook(shown, book?.id), query), masteryLevel)
    val state = vocabularyState(
        entries = entries,
        query = query,
        masteryLevel = masteryLevel,
        total = all.size,
        book = book,
        selection = VocabularySelectionView(
            canSelect = ankiState.available,
            selecting = selection.selecting,
            selected = selection.selected,
            sending = bulkSending,
        ),
    )
    // The filters narrow what a send may take, so changing one drops the picks: a
    // hidden word must never ride along on a bar that still counts it. The mode
    // stays on, which leaves Send (0) disabled and in place (ticket #351).
    LaunchedEffect(query, masteryLevel, book?.id) { selection.clear() }
    // A word the list no longer shows is pruned from the picks rather than sent
    // blind, and a list with no row left leaves the mode so the empty and no-match
    // states keep their own shape.
    LaunchedEffect(entries) { selection.sync(entries) }
    val bulk = AnkiBulkSend(
        bridge = anki,
        library = ankiLibrary,
        cards = ankiState.cards,
        mastery = mastery,
        available = ankiState.available,
        scope = scope,
        onStarted = { bulkSending = true },
        onFinished = { result ->
            bulkSending = false
            bulkResult = result
            // The result is the receipt: leaving selection here means closing the
            // sheet lands on the ordinary list.
            selection.exit()
            announce?.announce(bulkAnnouncement(texts, result))
        },
    )
    val actions = VocabularyActions(
        onSearch = { text -> query = text },
        onFilter = { chosen -> masteryLevel = chosen },
        onClearSearch = { query = "" },
        onClearBook = onClearBook,
        onDelete = { entry ->
            scope.launch { withContext(environment.dispatcher) { mastery?.delete(entry.key) } }
        },
        onOpen = { entry, origin ->
            openKey = entry.key
            openOrigin = origin
            send.clear()
        },
        // The long press is the only way in: it takes the pressed row and closes
        // any open word, because the list is now a picking surface.
        onLongPress = { entry ->
            selection.longPress(entry) {
                openKey = null
                send.clear()
            }
        },
        onToggleSelection = selection::toggle,
        // The filtered list, never the whole Vault (issue #344).
        onSelectAll = { selection.selectAll(entries) },
        onClearSelection = selection::clear,
        onSendSelected = { bulk.send(entries, selection.selected, bulkSending) },
        onExitSelection = selection::exit,
    )
    val raise: (VocabularyEntry, MasteryLevel) -> Unit = { entry, level ->
        raiseLevel(mastery, environment, scope, entry, level) { saved ->
            // The row's dot and name change at once; the live region says the
            // level to a screen reader, once per write (issue #339).
            announce?.announce(texts.masteryName(saved))
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val list = VocabularyList(
            state = state,
            actions = actions,
            open = open,
            raise = raise,
            anki = openAnki,
            onDismiss = {
                openKey = null
                send.clear()
            },
            origin = openOrigin,
        )
        if (maxWidth >= WIDE_WINDOW_BREAKPOINT) WideVocabulary(list) else NarrowVocabulary(list)
        AnkiResultSheet(result = bulkResult, onDismiss = { bulkResult = null })
    }
}

/**
 * Saves [level] onto [entry]'s **stored** record (issue #178): the same save the
 * reader's panel makes, so the change signal fires and sync pushes it (ADR-0028),
 * and it starts from the stored entry, never the row's pack-derived copy, so a
 * derived translation never reaches the **Vault** (ADR-0032). [onSaved] runs only
 * for a write that landed, so the live region never announces a level the vault
 * refused (issue #339).
 */
@Suppress("LongParameterList") // The composition's inputs and the write's receipt; a bundle would only hide that.
private fun raiseLevel(
    mastery: MasteryController?,
    environment: AppEnvironment,
    scope: CoroutineScope,
    entry: VocabularyEntry,
    level: MasteryLevel,
    onSaved: (MasteryLevel) -> Unit = {},
) {
    val levelWriter = mastery ?: return
    val stored = levelWriter.entryFor(entry.key) ?: return
    scope.launch {
        val landed = withContext(environment.dispatcher) {
            levelWriter.save(stored.copy(mastery = level))
        }
        if (landed) onSaved(level)
    }
}

/**
 * The list's state: the entries the search, the level filter and the book leave,
 * and the vocabulary's own count beside the title — the count is not the narrowed
 * list's (docs/design.md §7.4). [book] is the book the list was reached from,
 * carried so the screen can name it and widen back.
 *
 * [selection] is ticket #351's view state: whether a long press may enter
 * selection at all, whether it has, which words it holds, and whether its batch
 * is in flight (ticket #353).
 */
@Suppress("LongParameterList") // The rows, the filters, the count, the book and the selection are independent.
private fun vocabularyState(
    entries: List<VocabularyEntry>,
    query: String,
    masteryLevel: MasteryLevel?,
    total: Int,
    book: VocabularyBook?,
    selection: VocabularySelectionView,
): VocabularyUiState = if (total == 0) {
    VocabularyUiState.Empty
} else {
    VocabularyUiState.Results(
        entries = entries,
        query = query,
        masteryLevel = masteryLevel,
        total = total,
        book = book,
        selection = selection,
    )
}

/**
 * The list's live pieces, so its two shapes take one input rather than five: the
 * state it renders, the taps it raises, the open word, the write that word's level
 * takes, and the dismissal. A plain class, not a data class: a composable lambda
 * has no value equality, so a `copy` would compare two different ones as different.
 */
@Suppress("LongParameterList") // The list's state, its actions, its open word, its write, its exit and its origin.
private class VocabularyList(
    val state: VocabularyUiState,
    val actions: VocabularyActions,
    val open: VocabularyEntry?,
    val raise: (VocabularyEntry, MasteryLevel) -> Unit,
    val anki: AnkiPanel?,
    val onDismiss: () -> Unit,
    val origin: FocusRequester?,
)

/**
 * The desktop shape of the list (issue #178; docs/design.md §6): the rows, and the
 * open word in the same reserved column the reader shows its lookup in, so opening
 * a word never narrows the list under the reader's eye.
 */
@Composable
private fun WideVocabulary(list: VocabularyList) {
    Row(Modifier.fillMaxSize()) {
        VocabularyScreen(
            state = list.state,
            actions = list.actions,
            modifier = Modifier.weight(1f).fillMaxHeight(),
        )
        VocabularyLevelColumn(
            entry = list.open,
            onSave = { level -> list.open?.let { entry -> list.raise(entry, level) } },
            onDismiss = list.onDismiss,
            origin = list.origin,
            anki = list.anki,
        )
    }
}

/** The phone shape: the sheet raised from the bottom edge over the rows. */
@Composable
private fun NarrowVocabulary(list: VocabularyList) {
    var lastEntry by remember { mutableStateOf(list.open) }
    list.open?.let { shown -> lastEntry = shown }
    Box(Modifier.fillMaxSize()) {
        VocabularyScreen(state = list.state, actions = list.actions)
        lastEntry?.let { entry ->
            VocabularyLevelSheet(
                entry = entry,
                onSave = { level -> list.open?.let { current -> list.raise(current, level) } },
                onDismiss = list.onDismiss,
                open = list.open != null,
                origin = list.origin,
                anki = list.anki,
            )
        }
    }
}

/**
 * The translation each row shows, derived from the installed **Dictionary packs**
 * (issue #67; ADR-0032): the whole list is queried once per entry set and
 * **Translation language**, off the UI thread because the pack read blocks, and an
 * entry no pack answers falls back to its stored translation.
 */
@Composable
private fun derivedTranslations(
    all: List<VocabularyEntry>,
    translationLanguage: String?,
    environment: AppEnvironment,
): Map<WordKey, String> {
    var derived by remember { mutableStateOf(emptyMap<WordKey, String>()) }
    // Keyed on what the query reads, not on the entries themselves: a level change
    // rewrites an entry, and re-querying every pack for the whole list to answer a
    // question whose answer did not change would make each save cost a list.
    val sources = all.map { entry -> entry.key to entry.translation }
    LaunchedEffect(sources, translationLanguage, environment.dictionary) {
        // Each Reading language's pack is resolved here, on the composition thread
        // where the reader resolves its own, so the services' per-pair installer
        // cache is only ever written from one thread; only the blocking query moves
        // off it (docs/development.md, "Deterministic seams").
        val dictionary = environment.dictionary
        val lookups = all.map { entry -> entry.key.language }.distinct()
            .associateWith { reading -> dictionary?.lookup(reading, translationLanguage) }
        derived = withContext(environment.dispatcher) {
            packTranslations(all) { reading, surface ->
                lookups[reading]?.lookup(surface, reading)
                    ?: WordLookup.Unavailable(DictionaryLookup.NOT_INSTALLED)
            }
        }
    }
    return derived
}

/**
 * The tap handler for a word: resolve it with the dictionary on a background
 * dispatcher, or report the offline dictionary unavailable when none is wired.
 * The tapped word is carried back so the panel knows the word it is showing, its
 * context sentence and the reader can keep it highlighted behind the panel
 * (issues #19 and #22).
 */
@Suppress("LongParameterList") // The services, the dispatcher, the scope, the language and the answer are independent.
internal fun wordTapHandler(
    dictionary: DictionaryServices?,
    dispatcher: CoroutineDispatcher,
    scope: CoroutineScope,
    translationLanguage: String?,
    onLookup: (WordTap, WordLookup) -> Unit,
): (WordTap) -> Unit = { tap ->
    if (dictionary == null) {
        onLookup(tap, WordLookup.Unavailable(DictionaryLookup.NOT_INSTALLED))
    } else {
        // The pair is resolved on the caller's (UI) thread, so the services'
        // per-pair installer cache is only ever written from one thread; only the
        // blocking query moves off it (docs/development.md, "Deterministic seams").
        val lookup = dictionary.lookup(tap.token.key.language, translationLanguage)
        scope.launch {
            onLookup(tap, withContext(dispatcher) { lookup.lookup(tap.token.surface, tap.token.key.language) })
        }
    }
}

/**
 * The pronunciation handler (issue #21): speak the word off the UI thread — the
 * platform call blocks — and report the honest [SpeechResult] back, or report
 * that no engine is wired. Returned as a function so the reader's action bundle
 * stays a plain value.
 */
internal fun speakHandler(
    pronouncer: Pronouncer?,
    scope: CoroutineScope,
    dispatcher: CoroutineDispatcher,
    onResult: (SpeechResult) -> Unit,
): (String, String?) -> Unit = { text, language ->
    if (pronouncer == null) {
        onResult(SpeechResult.Unavailable(Pronouncer.NO_ENGINE))
    } else {
        scope.launch { onResult(withContext(dispatcher) { pronouncer.speak(text, language) }) }
    }
}

/**
 * The library's actions: import through the platform picker, open a book or the
 * **Sample book**, dismiss a failure, remove the sample. Opening asks the sample
 * first (issue #278): its identity is not a vault record, so the vault library
 * cannot answer for it, and everything else is the vault's as before.
 */
private fun libraryActions(
    environment: AppEnvironment,
    controller: LibraryController,
    scope: CoroutineScope,
    navigation: LibraryNavigation,
): LibraryActions = LibraryActions(
    onImport = {
        environment.pickFile?.let { pick ->
            scope.launch {
                val file = pick() ?: return@launch
                controller.import(file.name, file.bytes)
            }
        }
    },
    // The reader's screen is pushed at once and loads the text itself, so the
    // shelf answers the tap without waiting for the vault and the parser.
    onOpen = navigation.onOpen,
    onDelete = { book -> controller.delete(book.id) },
    onDismissSample = controller::dismissSample,
    onDismissError = controller::dismissError,
    onSearch = controller::search,
    onClearSearch = controller::clearSearch,
    onToggleState = controller::toggleState,
    onShowAllBooks = controller::showAllBooks,
)

/** Where the library's taps lead, bundled so [libraryActions] stays within the parameter bound. */
private class LibraryNavigation(val onOpen: (Book) -> Unit)

/**
 * Declares or undoes a book's **Finished** fact from the reader (issue #200;
 * ADR-0038). The vault write is blocking, so it runs on the environment's
 * dispatcher; the record then raises the discrete local-change signal so sync
 * pushes it, and the Library is re-listed so its filter sees the new state on
 * return. A failed write is swallowed like a failed position save: losing one
 * declaration is better than bringing the reader down.
 *
 * The **Sample book** keeps its declaration beside itself (issue #278): it is a
 * derived fact, so no vault record is written and no sync signal is raised.
 */
@Suppress("LongParameterList") // The caller's wiring and the fact it records; a bundle would only hide them.
private fun setFinished(
    environment: AppEnvironment,
    controller: LibraryController,
    changes: LocalChanges,
    scope: CoroutineScope,
    bookId: String,
    finished: Boolean,
) {
    scope.launch {
        val sampleOwned = withContext(environment.dispatcher) {
            environment.samples?.markFinished(bookId, finished) == true
        }
        if (sampleOwned) {
            controller.refresh()
            return@launch
        }
        runCatching {
            withContext(environment.dispatcher) {
                if (finished) environment.library.markFinished(bookId) else environment.library.markUnfinished(bookId)
            }
        }.onSuccess {
            changes.contentChanged()
            controller.refresh()
        }
    }
}

/** The reader over an opened [session], with a way back to the library and the lookup panel. */
@Suppress("LongParameterList", "LongMethod") // The reader's independent inputs and its one wiring.
@Composable
private fun ReaderSession(
    session: ReadingSession,
    environment: AppEnvironment,
    mastery: MasteryLookup,
    masteryRevision: Int,
    lemmas: LemmaLookup,
    lookup: Lookup,
    readingPreferences: ReadingPreferencesController?,
    bookWords: BookWords?,
    onBack: () -> Unit,
    onMarkFinished: () -> Unit,
    onMarkUnfinished: () -> Unit,
    onSeeWords: () -> Unit,
    onPositionChange: (Int) -> Unit,
) {
    // The reader shows the whole book and its chapter list; the chrome carries
    // the book's title. It opens at the saved reading position, or the start for
    // a book never opened (ADR-0037).
    val text = ReaderText(
        title = session.book.title,
        language = session.book.language,
        blocks = session.text.blocks,
        chapters = session.text.chapters,
    )
    // The word sheet's measured height, so the page can lift under it and keep
    // the touched word visible without repaginating (issue #210).
    var wordPanelHeightPx by remember { mutableStateOf(0) }
    ReaderScreen(
        document = ReaderDocument(
            text = text,
            renderer = ReaderRenderer(
                segmenter = environment.segmenter,
                mastery = mastery,
                lemmas = lemmas,
            ),
            initialOffset = session.position?.offset ?: 0,
            selectedRange = lookup.selection?.let { selected ->
                selected.tap.token.start..selected.tap.token.end
            } ?: lookup.phrase?.range,
            masteryRevision = masteryRevision,
            preferences = readingPreferences?.preferences ?: ReadingPreferences.DEFAULT,
            images = environment.bookImages?.loaderFor(session.book.id) ?: BookImageLoader.None,
        ),
        actions = ReaderActions(
            onWordTap = lookup.onWordTap,
            onPhraseSelected = lookup.onPhraseSelected,
            onBack = onBack,
            onPositionChange = onPositionChange,
            onReadingPreferencesChange = { next -> readingPreferences?.update(next) },
            // A lookup sheet is open above the page on a phone: a tap on the page
            // outside it closes it, rather than looking a word up or turning the
            // page. In the context column the reader ignores this, because the
            // panel is beside the page rather than over it (issue #199).
            onDismissOverlay = if (lookup.hasPanel) lookup.onDismiss else null,
            onMarkFinished = onMarkFinished,
            onMarkUnfinished = onMarkUnfinished,
            onSeeWords = onSeeWords,
        ),
        overlayHeightPx = if (lookup.selection != null) wordPanelHeightPx else 0,
        initiallyFinished = session.finished != null,
        bookWords = bookWords,
        // The word or phrase panel is the reader's to place (issue #199): the
        // context column on desktop, the bottom sheet on a phone.
        context = ReaderContext(
            isLookupOpen = lookup.hasPanel,
            panel = { modifier, inColumn, origin ->
                LookupOverlays(
                    lookup = lookup,
                    language = session.book.language,
                    openUrl = environment.openUrl,
                    inColumn = inColumn,
                    modifier = modifier,
                    origin = origin,
                    onWordPanelHeight = { height -> wordPanelHeightPx = height },
                )
            },
        ),
    )
}

/**
 * The two lookup panels the reader may show, and the switch between them: one
 * kind leaves on its own 240 ms exit before the other mounts, so no panel is
 * disposed mid-flight and two are never open together (ADR-0053).
 */
private class LookupPanels(initialWord: WordSelection?, initialPhrase: PhraseSelection?) {
    var word by mutableStateOf(initialWord)
    var wordOpen by mutableStateOf(initialWord != null)
    var phrase by mutableStateOf(initialPhrase)
    var phraseOpen by mutableStateOf(initialPhrase != null)
    private var pendingWord by mutableStateOf<WordSelection?>(null)
    private var pendingPhrase by mutableStateOf<PhraseSelection?>(null)

    /** Follows the app's live lookup, keeping the outgoing panel until its exit reports. */
    fun sync(nextWord: WordSelection?, nextPhrase: PhraseSelection?) {
        when {
            nextWord != null -> showWord(nextWord)
            nextPhrase != null -> showPhrase(nextPhrase)
            else -> close()
        }
    }

    /** A word is live: replace it in place, or queue it behind a leaving phrase. */
    private fun showWord(next: WordSelection) {
        when {
            word != null -> {
                word = next
                wordOpen = true
                pendingWord = null
            }

            phrase != null || phraseOpen -> {
                pendingWord = next
                phraseOpen = false
            }

            else -> {
                word = next
                wordOpen = true
            }
        }
    }

    /** A phrase is live: replace it in place, or queue it behind a leaving word. */
    private fun showPhrase(next: PhraseSelection) {
        when {
            phrase != null -> {
                phrase = next
                phraseOpen = true
                pendingPhrase = null
            }

            word != null || wordOpen -> {
                pendingPhrase = next
                wordOpen = false
            }

            else -> {
                phrase = next
                phraseOpen = true
            }
        }
    }

    /** Nothing is live: let whichever panel is mounted leave, and forget what was queued. */
    private fun close() {
        wordOpen = false
        phraseOpen = false
        pendingWord = null
        pendingPhrase = null
    }

    /** The word sheet finished its exit; show the phrase that was waiting for it, if still live. */
    fun wordClosed(livePhrase: PhraseSelection?) {
        word = null
        wordOpen = false
        pendingPhrase?.let { next ->
            if (livePhrase == next) {
                phrase = next
                phraseOpen = true
            }
            pendingPhrase = null
        }
    }

    /** The phrase sheet finished its exit; show the word that was waiting for it, if still live. */
    fun phraseClosed(liveWord: WordSelection?) {
        phrase = null
        phraseOpen = false
        pendingWord?.let { next ->
            if (liveWord == next) {
                word = next
                wordOpen = true
            }
            pendingWord = null
        }
    }
}

/** The panel for the open word or phrase, in the context column or bottom-aligned over the reader. */
@Suppress("LongParameterList", "LongMethod") // The lookup, its host and its measured height; its two retained panels.
@Composable
internal fun LookupOverlays(
    lookup: Lookup,
    language: String?,
    openUrl: (String) -> Unit,
    inColumn: Boolean,
    modifier: Modifier,
    origin: FocusRequester,
    onWordPanelHeight: (Int) -> Unit,
) {
    // The sheet keeps the last word or phrase through its exit. A lookup of the
    // other kind waits in a pending slot until the outgoing sheet reports that its
    // exit finished, so neither panel is disposed mid-flight and two are never
    // open together.
    val panels = remember { LookupPanels(lookup.selection, lookup.phrase) }
    panels.sync(lookup.selection, lookup.phrase)
    panels.word?.let { selected ->
        LookupPanel(
            selected = selected,
            pronunciation = lookup.pronunciation,
            vocabulary = lookup.vocabulary,
            translationLanguage = lookup.translationLanguage,
            openUrl = openUrl,
            onOpenSettings = lookup.onOpenSettings,
            onDismiss = lookup.onDismiss,
            onPanelHeight = onWordPanelHeight,
            inColumn = inColumn,
            origin = origin,
            open = panels.wordOpen,
            modifier = modifier,
            onClosed = { panels.wordClosed(lookup.phrase) },
        )
    }
    panels.phrase?.let { selected ->
        PhrasePanel(
            phrase = selected,
            language = language,
            translationLanguage = lookup.translationLanguage,
            openUrl = openUrl,
            translation = lookup.translation,
            onOpenSettings = lookup.onOpenSettings,
            onCancel = lookup.onTranslateCancel,
            onRetry = lookup.onTranslateRetry,
            onDownloadModel = lookup.onDownloadModel,
            onUseProvider = lookup.onUseProvider,
            onDismiss = lookup.onDismiss,
            inColumn = inColumn,
            origin = origin,
            open = panels.phraseOpen,
            modifier = modifier,
            onClosed = { panels.phraseClosed(lookup.selection) },
        )
    }
}

/** The lookup panel for [selected], with the book's reference shortcuts built for its language. */
@Suppress("LongParameterList") // The panel's inputs are independent; a bundle would only hide that.
@Composable
private fun LookupPanel(
    selected: WordSelection,
    pronunciation: Pronunciation,
    vocabulary: VocabularyPanel,
    translationLanguage: String?,
    openUrl: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit,
    onPanelHeight: (Int) -> Unit,
    inColumn: Boolean,
    origin: FocusRequester,
    open: Boolean,
    modifier: Modifier = Modifier,
    onClosed: () -> Unit = {},
) {
    val token = selected.tap.token
    val language = token.key.language?.let { code -> baseLanguage(code) }
    val shortcuts = remember(token, language, translationLanguage) {
        dictionaryShortcuts(token.surface, language, translationLanguage)
    }
    WordLookupPanel(
        result = selected.result,
        term = token.surface,
        shortcuts = shortcuts,
        actions = WordLookupActions(
            onOpenShortcut = { shortcut -> openUrl(shortcut.url) },
            onDismiss = onDismiss,
        ),
        pronunciation = pronunciation,
        vocabulary = vocabulary,
        onOpenSettings = onOpenSettings,
        modifier = modifier,
        inColumn = inColumn,
        open = open,
        origin = origin,
        onHeight = onPanelHeight,
        onClosed = onClosed,
    )
}

/**
 * The phrase panel for [phrase] (issue #87): the book's zero-configuration
 * **Translation shortcut**, built from the book's language and the pack's target
 * language. It needs no provider and no key, so the panel always offers it.
 */
@Suppress("LongParameterList") // The panel's inputs are independent; a bundle would only hide that.
@Composable
private fun PhrasePanel(
    phrase: PhraseSelection,
    language: String?,
    translationLanguage: String?,
    openUrl: (String) -> Unit,
    translation: PhraseTranslationUiState,
    onOpenSettings: () -> Unit,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
    onDownloadModel: () -> Unit,
    onUseProvider: () -> Unit,
    onDismiss: () -> Unit,
    inColumn: Boolean,
    origin: FocusRequester,
    open: Boolean,
    modifier: Modifier = Modifier,
    onClosed: () -> Unit = {},
) {
    val shortcut = remember(phrase, language, translationLanguage) {
        translationShortcut(
            phrase.text,
            language?.let { code -> baseLanguage(code) },
            translationLanguage,
        )
    }
    PhraseLookupPanel(
        phrase = phrase.text,
        shortcut = shortcut,
        actions = PhraseLookupActions(
            onOpenShortcut = { chosen -> openUrl(chosen.url) },
            onDismiss = onDismiss,
            onCancel = onCancel,
            onUseProvider = onUseProvider,
            onDownloadModel = onDownloadModel,
            onRetry = onRetry,
        ),
        translation = translation,
        sentence = phrase.sentence,
        onOpenSettings = onOpenSettings,
        modifier = modifier,
        inColumn = inColumn,
        open = open,
        origin = origin,
        onClosed = onClosed,
    )
}

/** A platform-picked file: its name and bytes, read before it reaches the domain. */
class PickedFile(val name: String, val bytes: ByteArray) {
    override fun equals(other: Any?): Boolean =
        this === other || (other is PickedFile && name == other.name && bytes.contentEquals(other.bytes))

    override fun hashCode(): Int = 31 * name.hashCode() + bytes.contentHashCode()
}
